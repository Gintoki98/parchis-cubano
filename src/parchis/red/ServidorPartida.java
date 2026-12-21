package parchis.red;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import parchis.comandos.AccionTirar;
import parchis.comandos.ComandoAccion;
import parchis.comandos.SerializadorComandos;
import parchis.controlador.Dados;
import parchis.controlador.DespachadorLocal;
import parchis.controlador.EventoPartida;
import parchis.controlador.GestorPartida;
import parchis.controlador.ResolucionOrden;
import parchis.controlador.ResultadoComando;
import parchis.modelo.ColorJugador;

/**
 * Host autoritativo LAN: acepta conexiones TCP, mantiene el lobby
 * (conexiones y colores reclamados), crea el {@link GestorPartida} al
 * iniciar y es la unica autoridad de dados/reglas. Difunde eventos y
 * snapshots de estado a todos los clientes.
 *
 * <p>Desconexion: en lobby se liberan los colores de la conexion caida; en
 * partida la conexion queda marcada desconectada conservando sus colores,
 * y otra conexion (incluido el host) puede reclamarlos (reconocimiento /
 * takeover basico). La partida continua.</p>
 */
public class ServidorPartida {

    /** Fabrica del gestor autoritativo segun los colores activos (enum order). */
    public interface FabricaGestor {
        GestorPartida crear(List<Integer> coloresActivos);
    }

    private static final class Conexion {
        int id;
        String nombre = "";
        Socket socket;
        DataOutputStream salida;
        final Object lockEnvio = new Object();
        final Set<Integer> colores = new LinkedHashSet<Integer>();
        boolean conectado = true;
    }

    private interface AccionEnvio {
        void escribir(DataOutputStream salidaStream) throws IOException;
    }

    private final int puertoSolicitado;
    private final FabricaGestor fabrica;
    private ServerSocket servidor;
    private Thread hiloAceptar;
    private volatile boolean activo;
    private final List<Conexion> conexiones = new ArrayList<Conexion>();
    private final Object lockLobby = new Object();
    private int siguienteId = 1;
    private boolean iniciado;
    private boolean puentesEnTodas;
    private boolean ordenPorDados;
    private boolean ordenEnCurso;
    private ResolucionOrden resolucionOrden;
    private int secuenciaOrden;
    private final int[] ultimosValoresOrden = { -1, -1, -1, -1 };
    private GestorPartida gestor;
    private DespachadorLocal despachador;
    private List<Integer> coloresActivos = new ArrayList<Integer>();
    private int secuenciaTiradas;
    private int tiradaJugadorId = -1;

    public ServidorPartida(int puerto) {
        this(puerto, new FabricaGestor() {
            @Override
            public GestorPartida crear(List<Integer> activos) {
                ColorJugador[] orden = new ColorJugador[activos.size()];
                for (int i = 0; i < activos.size(); i++) {
                    orden[i] = ColorJugador.values()[activos.get(i).intValue()];
                }
                return new GestorPartida(new Dados(), orden);
            }
        });
    }

    public ServidorPartida(int puerto, FabricaGestor fabrica) {
        this.puertoSolicitado = puerto;
        this.fabrica = fabrica;
    }

    public synchronized boolean start() {
        if (activo) {
            return true;
        }
        try {
            servidor = new ServerSocket(puertoSolicitado);
            activo = true;
            hiloAceptar = new Thread(new Runnable() {
                @Override
                public void run() {
                    aceptar();
                }
            }, "servidor-partida-aceptar");
            hiloAceptar.setDaemon(true);
            hiloAceptar.start();
            return true;
        } catch (IOException e) {
            activo = false;
            return false;
        }
    }

    public int getPuerto() {
        return servidor == null ? puertoSolicitado : servidor.getLocalPort();
    }

    public boolean isIniciada() {
        synchronized (lockLobby) {
            return iniciado;
        }
    }

    public ProtocoloRed.LobbyRed getLobby() {
        synchronized (lockLobby) {
            return construirLobby();
        }
    }

    public synchronized void stop() {
        activo = false;
        if (servidor != null) {
            try {
                servidor.close();
            } catch (IOException ignored) {
                // Cierre best-effort.
            }
        }
        List<Conexion> copia;
        synchronized (lockLobby) {
            copia = new ArrayList<Conexion>(conexiones);
        }
        for (Conexion conexion : copia) {
            try {
                conexion.socket.close();
            } catch (IOException ignored) {
                // Cierre best-effort.
            }
        }
    }

    private ProtocoloRed.LobbyRed construirLobby() {
        ProtocoloRed.LobbyRed lobby = new ProtocoloRed.LobbyRed();
        lobby.iniciado = iniciado;
        lobby.puentesEnTodas = puentesEnTodas;
        lobby.ordenPorDados = ordenPorDados;
        lobby.ordenEnCurso = ordenEnCurso;
        lobby.colorEsperandoOrden = ordenEnCurso && resolucionOrden != null
                && resolucionOrden.siguienteEnTirar() != null
                ? resolucionOrden.siguienteEnTirar().ordinal() : -1;
        for (int i = 0; i < 4; i++) {
            lobby.ultimosValoresOrden[i] = ultimosValoresOrden[i];
        }
        for (Conexion conexion : conexiones) {
            ProtocoloRed.ConexionInfo info = new ProtocoloRed.ConexionInfo();
            info.id = conexion.id;
            info.nombre = conexion.nombre;
            info.conectado = conexion.conectado;
            List<Integer> colores = new ArrayList<Integer>(conexion.colores);
            Collections.sort(colores);
            info.colores.addAll(colores);
            lobby.conexiones.add(info);
        }
        lobby.coloresActivos.addAll(coloresActivos);
        return lobby;
    }

    private void aceptar() {
        while (activo) {
            try {
                final Socket socket = servidor.accept();
                final Conexion conexion = new Conexion();
                synchronized (lockLobby) {
                    conexion.id = siguienteId++;
                    conexion.socket = socket;
                    conexion.salida = new DataOutputStream(socket.getOutputStream());
                    conexiones.add(conexion);
                }
                enviar(conexion, ProtocoloRed.S_ID_CONEXION, new AccionEnvio() {
                    @Override
                    public void escribir(DataOutputStream salidaStream) throws IOException {
                        salidaStream.writeInt(conexion.id);
                    }
                });
                broadcastLobby();
                Thread hilo = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        atender(conexion);
                    }
                }, "servidor-partida-conexion-" + conexion.id);
                hilo.setDaemon(true);
                hilo.start();
            } catch (IOException e) {
                if (activo) {
                    // Error puntual de accept: seguir aceptando.
                    continue;
                }
                break;
            }
        }
    }

    private void atender(Conexion conexion) {
        DataInputStream entradaStream;
        try {
            entradaStream = new DataInputStream(conexion.socket.getInputStream());
        } catch (IOException e) {
            marcarDesconectada(conexion);
            return;
        }
        try {
            while (activo) {
                byte tipo = entradaStream.readByte();
                switch (tipo) {
                    case ProtocoloRed.C_UNIRSE: {
                        String nombre = entradaStream.readUTF();
                        synchronized (lockLobby) {
                            conexion.nombre = nombre;
                        }
                        broadcastLobby();
                        break;
                    }
                    case ProtocoloRed.C_RECLAMAR_COLOR:
                        reclamarColor(conexion, entradaStream.readInt());
                        break;
                    case ProtocoloRed.C_LIBERAR_COLOR:
                        liberarColor(conexion, entradaStream.readInt());
                        break;
                    case ProtocoloRed.C_INICIAR:
                        iniciarPartida(conexion);
                        break;
                    case ProtocoloRed.C_OPCION_PUENTES: {
                        boolean valor = entradaStream.readBoolean();
                        String errorOpcion = null;
                        synchronized (lockLobby) {
                            if (iniciado) {
                                errorOpcion = "La opcion de puentes solo se cambia en el lobby.";
                            } else {
                                puentesEnTodas = valor;
                            }
                        }
                        if (errorOpcion != null) {
                            enviarError(conexion, errorOpcion);
                        } else {
                            broadcastLobby();
                        }
                        break;
                    }
                    case ProtocoloRed.C_OPCION_ORDEN: {
                        boolean valorOrden = entradaStream.readBoolean();
                        String errorOrden = null;
                        synchronized (lockLobby) {
                            if (iniciado || ordenEnCurso) {
                                errorOrden = "El orden por dados solo se cambia en el lobby.";
                            } else {
                                ordenPorDados = valorOrden;
                            }
                        }
                        if (errorOrden != null) {
                            enviarError(conexion, errorOrden);
                        } else {
                            broadcastLobby();
                        }
                        break;
                    }
                    case ProtocoloRed.C_TIRADA_ORDEN_VALOR: {
                        int colorTirada = entradaStream.readInt();
                        int valorTirada = entradaStream.readInt();
                        procesarTiradaOrden(conexion, colorTirada, valorTirada);
                        break;
                    }
                    case ProtocoloRed.C_ACCION: {
                        ComandoAccion comando = SerializadorComandos.leer(entradaStream);
                        procesarAccion(conexion, comando);
                        break;
                    }
                    default:
                        throw new IOException("Tipo desconocido: " + tipo);
                }
            }
        } catch (IOException e) {
            // Cierre o fin de flujo del cliente.
        } finally {
            marcarDesconectada(conexion);
        }
    }

    private void reclamarColor(Conexion conexion, int colorId) {
        String error = null;
        synchronized (lockLobby) {
            if (colorId < 0 || colorId >= ColorJugador.values().length) {
                error = "Color invalido: " + colorId;
            } else {
                Conexion dueno = null;
                for (Conexion otra : conexiones) {
                    if (otra.colores.contains(Integer.valueOf(colorId))) {
                        dueno = otra;
                        break;
                    }
                }
                if (dueno != null && dueno != conexion && dueno.conectado) {
                    error = "El color J" + (colorId + 1) + " ya esta ocupado por la conexion "
                            + dueno.id + ".";
                } else if (dueno != null && dueno != conexion) {
                    // Toma de posesion de un color desconectado (reconocimiento basico).
                    dueno.colores.remove(Integer.valueOf(colorId));
                    conexion.colores.add(Integer.valueOf(colorId));
                } else if (dueno == null) {
                    if (iniciado) {
                        error = "La partida ya inicio: ese color quedo inactivo.";
                    } else {
                        conexion.colores.add(Integer.valueOf(colorId));
                    }
                } else {
                    conexion.colores.add(Integer.valueOf(colorId));
                }
            }
        }
        if (error != null) {
            enviarError(conexion, error);
        } else {
            broadcastLobby();
        }
    }

    private void liberarColor(Conexion conexion, int colorId) {
        String error = null;
        synchronized (lockLobby) {
            if (iniciado) {
                error = "La partida ya inicio: no se pueden liberar colores.";
            } else if (!conexion.colores.remove(Integer.valueOf(colorId))) {
                error = "No controlas el color J" + (colorId + 1) + ".";
            }
        }
        if (error != null) {
            enviarError(conexion, error);
        } else {
            broadcastLobby();
        }
    }

    private void iniciarPartida(Conexion conexion) {
        String error = null;
        synchronized (lockLobby) {
            if (iniciado) {
                error = "La partida ya inicio.";
            } else {
                List<Integer> activos = new ArrayList<Integer>();
                for (ColorJugador color : ColorJugador.values()) {
                    for (Conexion otra : conexiones) {
                        if (otra.colores.contains(Integer.valueOf(color.ordinal()))) {
                            activos.add(Integer.valueOf(color.ordinal()));
                            break;
                        }
                    }
                }
                if (activos.size() < 2) {
                    error = "Se requieren al menos 2 colores activos para iniciar.";
                } else if (ordenPorDados) {
                    List<ColorJugador> coloresOrden = new ArrayList<ColorJugador>();
                    for (Integer activo : activos) {
                        coloresOrden.add(ColorJugador.values()[activo.intValue()]);
                    }
                    resolucionOrden = new ResolucionOrden(coloresOrden);
                    ordenEnCurso = true;
                    secuenciaOrden = 0;
                    for (int i = 0; i < ultimosValoresOrden.length; i++) {
                        ultimosValoresOrden[i] = -1;
                    }
                } else {
                    coloresActivos = activos;
                    parchis.modelo.Reglas.setPuentesEnTodas(puentesEnTodas);
                    gestor = fabrica.crear(new ArrayList<Integer>(activos));
                    despachador = new DespachadorLocal(gestor);
                    secuenciaTiradas = 0;
                    tiradaJugadorId = -1;
                    iniciado = true;
                }
            }
        }
        if (error != null) {
            enviarError(conexion, error);
            return;
        }
        broadcastLobby();
        if (iniciado) {
            broadcastEstado(null);
        }
    }

    private void procesarTiradaOrden(Conexion conexion, int colorId, int valor) {
        String error = null;
        boolean terminadaAhora = false;
        int secuencia = -1;
        synchronized (lockLobby) {
            if (!ordenEnCurso || resolucionOrden == null || resolucionOrden.terminada()) {
                error = "No hay resolucion de orden en curso.";
            } else if (colorId < 0 || colorId >= ColorJugador.values().length) {
                error = "Color invalido: " + colorId;
            } else if (!conexion.colores.contains(Integer.valueOf(colorId))) {
                error = "No controlas el color J" + (colorId + 1) + "; no puedes tirar por el.";
            } else if (resolucionOrden.siguienteEnTirar() == null
                    || resolucionOrden.siguienteEnTirar().ordinal() != colorId) {
                error = "No es el turno de tirada de orden de J" + (colorId + 1) + ".";
            } else if (valor < 1 || valor > 6) {
                error = "Valor de dado invalido: " + valor;
            } else {
                resolucionOrden.registrarTirada(ColorJugador.values()[colorId], valor);
                ultimosValoresOrden[colorId] = valor;
                secuenciaOrden++;
                secuencia = secuenciaOrden;
                if (resolucionOrden.terminada()) {
                    List<ColorJugador> ordenFinal = resolucionOrden.getOrdenResuelto();
                    List<Integer> idsOrden = new ArrayList<Integer>();
                    for (ColorJugador color : ordenFinal) {
                        idsOrden.add(Integer.valueOf(color.ordinal()));
                    }
                    coloresActivos = idsOrden;
                    parchis.modelo.Reglas.setPuentesEnTodas(puentesEnTodas);
                    gestor = fabrica.crear(new ArrayList<Integer>(idsOrden));
                    despachador = new DespachadorLocal(gestor);
                    secuenciaTiradas = 0;
                    tiradaJugadorId = -1;
                    iniciado = true;
                    ordenEnCurso = false;
                    terminadaAhora = true;
                }
            }
        }
        if (error != null) {
            enviarError(conexion, error);
            return;
        }
        broadcastTiradaOrden(colorId, valor, secuencia);
        broadcastLobby();
        if (terminadaAhora) {
            broadcastEstado(null);
        }
    }

    private void broadcastTiradaOrden(final int colorId, final int valor, final int secuencia) {
        List<Conexion> copia;
        synchronized (lockLobby) {
            copia = new ArrayList<Conexion>(conexiones);
        }
        for (Conexion conexion : copia) {
            if (conexion.conectado) {
                enviar(conexion, ProtocoloRed.S_TIRADA_ORDEN, new AccionEnvio() {
                    @Override
                    public void escribir(DataOutputStream salidaStream) throws IOException {
                        salidaStream.writeInt(colorId);
                        salidaStream.writeInt(valor);
                        salidaStream.writeInt(secuencia);
                    }
                });
            }
        }
    }

    private void procesarAccion(Conexion conexion, ComandoAccion comando) {
        int jugadorId = comando.getJugadorId();
        ResultadoComando resultado;
        synchronized (lockLobby) {
            if (!iniciado || despachador == null) {
                resultado = ResultadoComando.error("La partida aun no ha iniciado.");
                enviarResultado(conexion, resultado);
                return;
            }
            if (!conexion.colores.contains(Integer.valueOf(jugadorId))) {
                resultado = ResultadoComando.error("No controlas el color J" + (jugadorId + 1)
                        + "; no puedes actuar por el.");
                enviarResultado(conexion, resultado);
                return;
            }
        }
        resultado = despachador.despachar(comando);
        if (resultado.isExito()) {
            if (comando instanceof AccionTirar) {
                synchronized (lockLobby) {
                    secuenciaTiradas++;
                    tiradaJugadorId = jugadorId;
                }
            }
            for (EventoPartida evento : resultado.getEventos()) {
                broadcastEvento(evento, conexion);
            }
            broadcastEstado(null);
        }
        enviarResultado(conexion, resultado);
    }

    private void marcarDesconectada(Conexion conexion) {
        synchronized (lockLobby) {
            if (!conexion.conectado) {
                return;
            }
            conexion.conectado = false;
            if (!iniciado) {
                conexion.colores.clear();
                conexiones.remove(conexion);
            }
            // En partida: conserva colores (reconocimiento por takeover).
        }
        try {
            conexion.socket.close();
        } catch (IOException ignored) {
            // Cierre best-effort.
        }
        broadcastLobby();
    }

    private boolean enviar(final Conexion conexion, byte tipo, final AccionEnvio accion) {
        synchronized (conexion.lockEnvio) {
            try {
                conexion.salida.writeByte(tipo);
                accion.escribir(conexion.salida);
                conexion.salida.flush();
                return true;
            } catch (IOException e) {
                return false;
            }
        }
    }

    private void enviarError(Conexion conexion, final String mensaje) {
        enviar(conexion, ProtocoloRed.S_ERROR, new AccionEnvio() {
            @Override
            public void escribir(DataOutputStream salidaStream) throws IOException {
                salidaStream.writeUTF(mensaje);
            }
        });
    }

    private void enviarResultado(Conexion conexion, final ResultadoComando resultado) {
        enviar(conexion, ProtocoloRed.S_RESULTADO, new AccionEnvio() {
            @Override
            public void escribir(DataOutputStream salidaStream) throws IOException {
                ProtocoloRed.escribirResultado(salidaStream, resultado);
            }
        });
    }

    private void broadcastLobby() {
        final ProtocoloRed.LobbyRed lobby;
        synchronized (lockLobby) {
            lobby = construirLobby();
        }
        List<Conexion> copia;
        synchronized (lockLobby) {
            copia = new ArrayList<Conexion>(conexiones);
        }
        for (Conexion conexion : copia) {
            if (conexion.conectado) {
                enviar(conexion, ProtocoloRed.S_LOBBY, new AccionEnvio() {
                    @Override
                    public void escribir(DataOutputStream salidaStream) throws IOException {
                        ProtocoloRed.escribirLobby(salidaStream, lobby);
                    }
                });
            }
        }
    }

    private void broadcastEstado(Conexion excluir) {
        final ProtocoloRed.EstadoRed estado;
        synchronized (lockLobby) {
            if (!iniciado || gestor == null) {
                return;
            }
            estado = ProtocoloRed.desdeGestor(gestor, secuenciaTiradas, tiradaJugadorId,
                    new ArrayList<Integer>(coloresActivos), puentesEnTodas);
        }
        List<Conexion> copia;
        synchronized (lockLobby) {
            copia = new ArrayList<Conexion>(conexiones);
        }
        for (Conexion conexion : copia) {
            if (conexion.conectado && conexion != excluir) {
                enviar(conexion, ProtocoloRed.S_ESTADO, new AccionEnvio() {
                    @Override
                    public void escribir(DataOutputStream salidaStream) throws IOException {
                        ProtocoloRed.escribirEstado(salidaStream, estado);
                    }
                });
            }
        }
    }

    private void broadcastEvento(final EventoPartida evento, Conexion excluir) {
        List<Conexion> copia;
        synchronized (lockLobby) {
            copia = new ArrayList<Conexion>(conexiones);
        }
        for (Conexion conexion : copia) {
            if (conexion.conectado && conexion != excluir) {
                enviar(conexion, ProtocoloRed.S_EVENTO, new AccionEnvio() {
                    @Override
                    public void escribir(DataOutputStream salidaStream) throws IOException {
                        ProtocoloRed.escribirEvento(salidaStream, evento);
                    }
                });
            }
        }
    }
}
