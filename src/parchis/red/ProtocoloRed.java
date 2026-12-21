package parchis.red;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import parchis.controlador.EventoPartida;
import parchis.controlador.GestorPartida;
import parchis.controlador.Movimiento;
import parchis.controlador.ResultadoComando;
import parchis.controlador.ResultadoDados;
import parchis.modelo.ColorJugador;
import parchis.modelo.Ficha;
import parchis.modelo.PiscinaMovimientos;

/**
 * Protocolo de mensajes LAN (TCP, Data streams de Java puro).
 * Sin libGDX ni Swing/AWT: reutilizable en Android.
 *
 * <p>Cliente → host: {@link #C_UNIRSE}, {@link #C_RECLAMAR_COLOR},
 * {@link #C_LIBERAR_COLOR}, {@link #C_INICIAR}, {@link #C_ACCION} (con un
 * comando de la seccion 9 serializado por {@code SerializadorComandos}).</p>
 * <p>Host → cliente: {@link #S_ID_CONEXION}, {@link #S_LOBBY},
 * {@link #S_ESTADO} (snapshot completo), {@link #S_EVENTO} (incremental),
 * {@link #S_RESULTADO} (respuesta a la accion del propio cliente) y
 * {@link #S_ERROR} (errores de lobby).</p>
 */
public final class ProtocoloRed {

    // Cliente -> Host
    public static final byte C_UNIRSE = 1;
    public static final byte C_RECLAMAR_COLOR = 2;
    public static final byte C_LIBERAR_COLOR = 3;
    public static final byte C_INICIAR = 4;
    public static final byte C_ACCION = 5;
    public static final byte C_OPCION_PUENTES = 6;
    public static final byte C_OPCION_ORDEN = 7;
    public static final byte C_TIRADA_ORDEN_VALOR = 8;

    // Host -> Cliente
    public static final byte S_ID_CONEXION = 10;
    public static final byte S_LOBBY = 11;
    public static final byte S_ESTADO = 12;
    public static final byte S_EVENTO = 13;
    public static final byte S_RESULTADO = 14;
    public static final byte S_ERROR = 15;
    public static final byte S_TIRADA_ORDEN = 16;

    private ProtocoloRed() {
    }

    // ------------------------------------------------------------------
    // Datos transferibles (POJOs puros)
    // ------------------------------------------------------------------

    public static final class ConexionInfo {
        public int id;
        public String nombre = "";
        public final List<Integer> colores = new ArrayList<Integer>();
        public boolean conectado;
    }

    public static final class LobbyRed {
        public boolean iniciado;
        public boolean puentesEnTodas;
        public boolean ordenPorDados;
        public boolean ordenEnCurso;
        public int colorEsperandoOrden = -1;
        public final int[] ultimosValoresOrden = { -1, -1, -1, -1 };
        public final List<ConexionInfo> conexiones = new ArrayList<ConexionInfo>();
        public final List<Integer> coloresActivos = new ArrayList<Integer>();
    }

    public static final class FichaRed {
        public int estado; // ordinal EstadoFicha
        public int progreso;
    }

    public static final class EntradaRed {
        public int id;
        public int tipo; // ordinal TipoEntrada
        public int valor;
        public int origenColor = -1;
        public int origenFicha = -1;
    }

    public static final class MovimientoRed {
        public int tipo; // ordinal Movimiento.Tipo
        public int fichaColor;
        public int fichaId;
        public int valor;
        public final List<Integer> entradaIds = new ArrayList<Integer>();
    }

    public static final class EstadoRed {
        public int fase;
        public int jugadorActualId;
        public int ganadorId = -1;
        public int doblesConsecutivos;
        public boolean hayTirada;
        public int dado1;
        public int dado2;
        public int tiradaJugadorId = -1;
        public int secuenciaTirada;
        public boolean hayInmovilizada;
        public int inmovColor = -1;
        public int inmovFicha = -1;
        public boolean puedeDeshacer;
        public boolean puentesEnTodas;
        public final List<Integer> coloresActivos = new ArrayList<Integer>();
        public final FichaRed[][] fichas = new FichaRed[4][4];
        public final List<EntradaRed> piscina = new ArrayList<EntradaRed>();
        public final List<MovimientoRed> legales = new ArrayList<MovimientoRed>();
    }

    // ------------------------------------------------------------------
    // Construccion de snapshot desde el gestor del host
    // ------------------------------------------------------------------

    public static EstadoRed desdeGestor(GestorPartida gestor, int secuenciaTirada,
            int tiradaJugadorId, List<Integer> coloresActivos, boolean puentesEnTodas) {
        EstadoRed estado = new EstadoRed();
        estado.fase = gestor.getFase().ordinal();
        estado.jugadorActualId = gestor.getColorActual().ordinal();
        estado.ganadorId = gestor.getGanador() == null ? -1 : gestor.getGanador().getColor().ordinal();
        estado.doblesConsecutivos = gestor.getDoblesConsecutivos();
        ResultadoDados tirada = gestor.getUltimaTirada();
        estado.hayTirada = tirada != null;
        if (tirada != null) {
            estado.dado1 = tirada.getDado1();
            estado.dado2 = tirada.getDado2();
        }
        estado.tiradaJugadorId = tiradaJugadorId;
        estado.secuenciaTirada = secuenciaTirada;
        Ficha inmovilizada = gestor.getFichaInmovilizada();
        estado.hayInmovilizada = inmovilizada != null;
        if (inmovilizada != null) {
            estado.inmovColor = inmovilizada.getColor().ordinal();
            estado.inmovFicha = inmovilizada.getId();
        }
        estado.puedeDeshacer = gestor.puedeDeshacer();
        estado.puentesEnTodas = puentesEnTodas;
        if (coloresActivos != null) {
            estado.coloresActivos.addAll(coloresActivos);
        }
        for (ColorJugador color : ColorJugador.values()) {
            for (Ficha ficha : gestor.getJugador(color).getFichas()) {
                FichaRed fr = new FichaRed();
                fr.estado = ficha.getEstado().ordinal();
                fr.progreso = ficha.getProgreso();
                estado.fichas[color.ordinal()][ficha.getId()] = fr;
            }
        }
        for (PiscinaMovimientos.Entrada entrada : gestor.getPiscina().getEntradas()) {
            EntradaRed er = new EntradaRed();
            er.id = entrada.getId();
            er.tipo = entrada.getTipo().ordinal();
            er.valor = entrada.getValor();
            if (entrada.getOrigen() != null) {
                er.origenColor = entrada.getOrigen().getColor().ordinal();
                er.origenFicha = entrada.getOrigen().getId();
            }
            estado.piscina.add(er);
        }
        for (Movimiento m : gestor.obtenerMovimientosLegales()) {
            MovimientoRed mr = new MovimientoRed();
            mr.tipo = m.getTipo().ordinal();
            mr.fichaColor = m.getFicha().getColor().ordinal();
            mr.fichaId = m.getFicha().getId();
            mr.valor = m.getValor();
            for (PiscinaMovimientos.Entrada entrada : m.getEntradas()) {
                mr.entradaIds.add(Integer.valueOf(entrada.getId()));
            }
            estado.legales.add(mr);
        }
        return estado;
    }

    // ------------------------------------------------------------------
    // Serializacion lobby
    // ------------------------------------------------------------------

    public static void escribirLobby(DataOutput salida, LobbyRed lobby) throws IOException {
        salida.writeBoolean(lobby.iniciado);
        salida.writeInt(lobby.conexiones.size());
        for (ConexionInfo conexion : lobby.conexiones) {
            salida.writeInt(conexion.id);
            salida.writeUTF(conexion.nombre == null ? "" : conexion.nombre);
            salida.writeBoolean(conexion.conectado);
            salida.writeInt(conexion.colores.size());
            for (Integer color : conexion.colores) {
                salida.writeInt(color.intValue());
            }
        }
        salida.writeInt(lobby.coloresActivos.size());
        for (Integer color : lobby.coloresActivos) {
            salida.writeInt(color.intValue());
        }
        salida.writeBoolean(lobby.puentesEnTodas);
        salida.writeBoolean(lobby.ordenPorDados);
        salida.writeBoolean(lobby.ordenEnCurso);
        salida.writeInt(lobby.colorEsperandoOrden);
        for (int i = 0; i < 4; i++) {
            salida.writeInt(lobby.ultimosValoresOrden[i]);
        }
    }

    public static LobbyRed leerLobby(DataInput entrada) throws IOException {
        LobbyRed lobby = new LobbyRed();
        lobby.iniciado = entrada.readBoolean();
        int cantidad = entrada.readInt();
        for (int i = 0; i < cantidad; i++) {
            ConexionInfo conexion = new ConexionInfo();
            conexion.id = entrada.readInt();
            conexion.nombre = entrada.readUTF();
            conexion.conectado = entrada.readBoolean();
            int colores = entrada.readInt();
            for (int j = 0; j < colores; j++) {
                conexion.colores.add(Integer.valueOf(entrada.readInt()));
            }
            lobby.conexiones.add(conexion);
        }
        int activos = entrada.readInt();
        for (int i = 0; i < activos; i++) {
            lobby.coloresActivos.add(Integer.valueOf(entrada.readInt()));
        }
        lobby.puentesEnTodas = entrada.readBoolean();
        lobby.ordenPorDados = entrada.readBoolean();
        lobby.ordenEnCurso = entrada.readBoolean();
        lobby.colorEsperandoOrden = entrada.readInt();
        for (int i = 0; i < 4; i++) {
            lobby.ultimosValoresOrden[i] = entrada.readInt();
        }
        return lobby;
    }

    // ------------------------------------------------------------------
    // Serializacion estado completo
    // ------------------------------------------------------------------

    public static void escribirEstado(DataOutput salida, EstadoRed estado) throws IOException {
        salida.writeInt(estado.fase);
        salida.writeInt(estado.jugadorActualId);
        salida.writeInt(estado.ganadorId);
        salida.writeInt(estado.doblesConsecutivos);
        salida.writeBoolean(estado.hayTirada);
        salida.writeInt(estado.dado1);
        salida.writeInt(estado.dado2);
        salida.writeInt(estado.tiradaJugadorId);
        salida.writeInt(estado.secuenciaTirada);
        salida.writeBoolean(estado.hayInmovilizada);
        salida.writeInt(estado.inmovColor);
        salida.writeInt(estado.inmovFicha);
        salida.writeBoolean(estado.puedeDeshacer);
        salida.writeInt(estado.coloresActivos.size());
        for (Integer color : estado.coloresActivos) {
            salida.writeInt(color.intValue());
        }
        for (int c = 0; c < 4; c++) {
            for (int f = 0; f < 4; f++) {
                FichaRed fr = estado.fichas[c][f];
                salida.writeInt(fr.estado);
                salida.writeInt(fr.progreso);
            }
        }
        salida.writeInt(estado.piscina.size());
        for (EntradaRed entrada : estado.piscina) {
            salida.writeInt(entrada.id);
            salida.writeInt(entrada.tipo);
            salida.writeInt(entrada.valor);
            salida.writeInt(entrada.origenColor);
            salida.writeInt(entrada.origenFicha);
        }
        salida.writeInt(estado.legales.size());
        for (MovimientoRed movimiento : estado.legales) {
            salida.writeInt(movimiento.tipo);
            salida.writeInt(movimiento.fichaColor);
            salida.writeInt(movimiento.fichaId);
            salida.writeInt(movimiento.valor);
            salida.writeInt(movimiento.entradaIds.size());
            for (Integer id : movimiento.entradaIds) {
                salida.writeInt(id.intValue());
            }
        }
        salida.writeBoolean(estado.puentesEnTodas);
    }

    public static EstadoRed leerEstado(DataInput entrada) throws IOException {
        EstadoRed estado = new EstadoRed();
        estado.fase = entrada.readInt();
        estado.jugadorActualId = entrada.readInt();
        estado.ganadorId = entrada.readInt();
        estado.doblesConsecutivos = entrada.readInt();
        estado.hayTirada = entrada.readBoolean();
        estado.dado1 = entrada.readInt();
        estado.dado2 = entrada.readInt();
        estado.tiradaJugadorId = entrada.readInt();
        estado.secuenciaTirada = entrada.readInt();
        estado.hayInmovilizada = entrada.readBoolean();
        estado.inmovColor = entrada.readInt();
        estado.inmovFicha = entrada.readInt();
        estado.puedeDeshacer = entrada.readBoolean();
        int activos = entrada.readInt();
        for (int i = 0; i < activos; i++) {
            estado.coloresActivos.add(Integer.valueOf(entrada.readInt()));
        }
        for (int c = 0; c < 4; c++) {
            for (int f = 0; f < 4; f++) {
                FichaRed fr = new FichaRed();
                fr.estado = entrada.readInt();
                fr.progreso = entrada.readInt();
                estado.fichas[c][f] = fr;
            }
        }
        int piscinaTamano = entrada.readInt();
        for (int i = 0; i < piscinaTamano; i++) {
            EntradaRed er = new EntradaRed();
            er.id = entrada.readInt();
            er.tipo = entrada.readInt();
            er.valor = entrada.readInt();
            er.origenColor = entrada.readInt();
            er.origenFicha = entrada.readInt();
            estado.piscina.add(er);
        }
        int legalesTamano = entrada.readInt();
        for (int i = 0; i < legalesTamano; i++) {
            MovimientoRed mr = new MovimientoRed();
            mr.tipo = entrada.readInt();
            mr.fichaColor = entrada.readInt();
            mr.fichaId = entrada.readInt();
            mr.valor = entrada.readInt();
            int cantidadIds = entrada.readInt();
            for (int j = 0; j < cantidadIds; j++) {
                mr.entradaIds.add(Integer.valueOf(entrada.readInt()));
            }
            estado.legales.add(mr);
        }
        estado.puentesEnTodas = entrada.readBoolean();
        return estado;
    }

    // ------------------------------------------------------------------
    // Serializacion eventos y resultados
    // ------------------------------------------------------------------

    public static void escribirEvento(DataOutput salida, EventoPartida evento) throws IOException {
        salida.writeInt(evento.getTipo().ordinal());
        salida.writeInt(evento.getJugadorId());
        salida.writeInt(evento.getFichaId());
        salida.writeUTF(evento.getMensaje());
    }

    public static EventoPartida leerEvento(DataInput entrada) throws IOException {
        EventoPartida.Tipo tipo = EventoPartida.Tipo.values()[entrada.readInt()];
        int jugadorId = entrada.readInt();
        int fichaId = entrada.readInt();
        String mensaje = entrada.readUTF();
        return new EventoPartida(tipo, jugadorId, fichaId, mensaje);
    }

    public static void escribirResultado(DataOutput salida, ResultadoComando resultado) throws IOException {
        salida.writeBoolean(resultado.isExito());
        salida.writeBoolean(resultado.getError() != null);
        if (resultado.getError() != null) {
            salida.writeUTF(resultado.getError());
        }
        salida.writeInt(resultado.getEventos().size());
        for (EventoPartida evento : resultado.getEventos()) {
            escribirEvento(salida, evento);
        }
    }

    public static ResultadoComando leerResultado(DataInput entrada) throws IOException {
        boolean exito = entrada.readBoolean();
        boolean hayError = entrada.readBoolean();
        String error = hayError ? entrada.readUTF() : null;
        int cantidad = entrada.readInt();
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        for (int i = 0; i < cantidad; i++) {
            eventos.add(leerEvento(entrada));
        }
        return exito ? ResultadoComando.ok(eventos) : ResultadoComando.error(error);
    }
}
