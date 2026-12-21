package parchis.red;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

import parchis.comandos.ComandoAccion;
import parchis.comandos.SerializadorComandos;
import parchis.controlador.EventoPartida;
import parchis.controlador.ResultadoComando;

/**
 * Cliente TCP de la partida: envia comandos (seccion 9) al host autoritativo
 * y mantiene actualizado el espejo {@link FachadaRemota} con lobby, eventos
 * y snapshots. Sin libGDX: reutilizable en Android.
 */
public class ClienteRed {
    private Socket socket;
    private DataInputStream entrada;
    private DataOutputStream salida;
    private Thread hiloLectura;
    private final Object lockEnvio = new Object();
    private final Object lockPendiente = new Object();
    private CompletableFuture<ResultadoComando> pendiente;
    private final ConcurrentLinkedQueue<EventoPartida> eventosPendientes =
            new ConcurrentLinkedQueue<EventoPartida>();
    private volatile ProtocoloRed.LobbyRed lobby;
    private volatile int miConexionId = -1;
    private volatile int ultimaTiradaOrdenColor = -1;
    private volatile int ultimaTiradaOrdenValor;
    private volatile int ultimaTiradaOrdenSecuencia;
    private volatile String ultimoErrorLobby;
    private volatile boolean conectado;
    private final FachadaRemota fachada;

    public ClienteRed() {
        this.fachada = new FachadaRemota(this);
    }

    public FachadaRemota getFachada() {
        return fachada;
    }

    public boolean conectar(String ip, int puerto, String nombre) {
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(ip, puerto), 5000);
            socket.setTcpNoDelay(true);
            entrada = new DataInputStream(socket.getInputStream());
            salida = new DataOutputStream(socket.getOutputStream());
            conectado = true;
            enviarUnirse(nombre);
            hiloLectura = new Thread(new Runnable() {
                @Override
                public void run() {
                    leerMensajes();
                }
            }, "cliente-red-lectura");
            hiloLectura.setDaemon(true);
            hiloLectura.start();
            return true;
        } catch (IOException e) {
            ultimoErrorLobby = "No se pudo conectar con " + ip + ":" + puerto + " (" + e.getMessage() + ")";
            cerrar();
            return false;
        }
    }

    public boolean isConectado() {
        return conectado && socket != null && !socket.isClosed();
    }

    public int getMiConexionId() {
        return miConexionId;
    }

    public ProtocoloRed.LobbyRed getLobby() {
        return lobby;
    }

    public String getUltimoErrorLobby() {
        return ultimoErrorLobby;
    }

    public List<Integer> getMisColores() {
        ProtocoloRed.LobbyRed actual = lobby;
        if (actual == null || miConexionId < 0) {
            return Collections.emptyList();
        }
        for (ProtocoloRed.ConexionInfo conexion : actual.conexiones) {
            if (conexion.id == miConexionId) {
                return new ArrayList<Integer>(conexion.colores);
            }
        }
        return Collections.emptyList();
    }

    public List<EventoPartida> drenarEventos() {
        List<EventoPartida> resultado = new ArrayList<EventoPartida>();
        EventoPartida evento;
        while ((evento = eventosPendientes.poll()) != null) {
            resultado.add(evento);
        }
        return resultado;
    }

    public void reclamarColor(int colorId) {
        enviarLobby(ProtocoloRed.C_RECLAMAR_COLOR, colorId);
    }

    public void liberarColor(int colorId) {
        enviarLobby(ProtocoloRed.C_LIBERAR_COLOR, colorId);
    }

    public void enviarOpcionOrden(boolean activa) {
        synchronized (lockEnvio) {
            if (!isConectado()) {
                return;
            }
            try {
                salida.writeByte(ProtocoloRed.C_OPCION_ORDEN);
                salida.writeBoolean(activa);
                salida.flush();
            } catch (IOException e) {
                ultimoErrorLobby = "Error de red: " + e.getMessage();
            }
        }
    }

    public void enviarTiradaOrden(int colorId, int valor) {
        synchronized (lockEnvio) {
            if (!isConectado()) {
                return;
            }
            try {
                salida.writeByte(ProtocoloRed.C_TIRADA_ORDEN_VALOR);
                salida.writeInt(colorId);
                salida.writeInt(valor);
                salida.flush();
            } catch (IOException e) {
                ultimoErrorLobby = "Error de red: " + e.getMessage();
            }
        }
    }

    public int getUltimaTiradaOrdenColor() {
        return ultimaTiradaOrdenColor;
    }

    public int getUltimaTiradaOrdenValor() {
        return ultimaTiradaOrdenValor;
    }

    public int getUltimaTiradaOrdenSecuencia() {
        return ultimaTiradaOrdenSecuencia;
    }

    public void enviarOpcionPuentes(boolean todas) {
        synchronized (lockEnvio) {
            if (!isConectado()) {
                return;
            }
            try {
                salida.writeByte(ProtocoloRed.C_OPCION_PUENTES);
                salida.writeBoolean(todas);
                salida.flush();
            } catch (IOException e) {
                ultimoErrorLobby = "Error de red: " + e.getMessage();
            }
        }
    }

    public void iniciarPartida() {
        synchronized (lockEnvio) {
            if (!isConectado()) {
                return;
            }
            try {
                salida.writeByte(ProtocoloRed.C_INICIAR);
                salida.flush();
            } catch (IOException e) {
                ultimoErrorLobby = "Error al iniciar: " + e.getMessage();
            }
        }
    }

    /** Envia un comando y espera su resultado del host (bloqueante, hilo de la vista). */
    public ResultadoComando enviarAccion(ComandoAccion comando) {
        if (!isConectado()) {
            return ResultadoComando.error("Sin conexion con el host.");
        }
        CompletableFuture<ResultadoComando> futuro = new CompletableFuture<ResultadoComando>();
        synchronized (lockPendiente) {
            pendiente = futuro;
        }
        try {
            synchronized (lockEnvio) {
                salida.writeByte(ProtocoloRed.C_ACCION);
                SerializadorComandos.escribir(comando, salida);
                salida.flush();
            }
            return futuro.get(15, TimeUnit.SECONDS);
        } catch (Exception e) {
            synchronized (lockPendiente) {
                if (pendiente == futuro) {
                    pendiente = null;
                }
            }
            return ResultadoComando.error("Sin respuesta del host (" + e.getMessage() + ").");
        }
    }

    private void enviarUnirse(String nombre) throws IOException {
        synchronized (lockEnvio) {
            salida.writeByte(ProtocoloRed.C_UNIRSE);
            salida.writeUTF(nombre == null ? "" : nombre);
            salida.flush();
        }
    }

    private void enviarLobby(byte tipo, int colorId) {
        synchronized (lockEnvio) {
            if (!isConectado()) {
                return;
            }
            try {
                salida.writeByte(tipo);
                salida.writeInt(colorId);
                salida.flush();
            } catch (IOException e) {
                ultimoErrorLobby = "Error de red: " + e.getMessage();
            }
        }
    }

    private void leerMensajes() {
        try {
            while (isConectado()) {
                byte tipo = entrada.readByte();
                switch (tipo) {
                    case ProtocoloRed.S_ID_CONEXION:
                        miConexionId = entrada.readInt();
                        break;
                    case ProtocoloRed.S_LOBBY:
                        lobby = ProtocoloRed.leerLobby(entrada);
                        break;
                    case ProtocoloRed.S_ESTADO:
                        fachada.aplicarEstado(ProtocoloRed.leerEstado(entrada));
                        break;
                    case ProtocoloRed.S_EVENTO:
                        eventosPendientes.add(ProtocoloRed.leerEvento(entrada));
                        break;
                    case ProtocoloRed.S_RESULTADO: {
                        ResultadoComando resultado = ProtocoloRed.leerResultado(entrada);
                        CompletableFuture<ResultadoComando> futuro;
                        synchronized (lockPendiente) {
                            futuro = pendiente;
                            pendiente = null;
                        }
                        if (futuro != null) {
                            futuro.complete(resultado);
                        }
                        break;
                    }
                    case ProtocoloRed.S_ERROR:
                        ultimoErrorLobby = entrada.readUTF();
                        break;
                    case ProtocoloRed.S_TIRADA_ORDEN:
                        ultimaTiradaOrdenColor = entrada.readInt();
                        ultimaTiradaOrdenValor = entrada.readInt();
                        ultimaTiradaOrdenSecuencia = entrada.readInt();
                        break;
                    default:
                        throw new IOException("Tipo de mensaje desconocido: " + tipo);
                }
            }
        } catch (IOException e) {
            // Cierre de socket o fin de flujo: se completa lo pendiente como error.
        } finally {
            conectado = false;
            CompletableFuture<ResultadoComando> futuro;
            synchronized (lockPendiente) {
                futuro = pendiente;
                pendiente = null;
            }
            if (futuro != null) {
                futuro.complete(ResultadoComando.error("Conexion perdida con el host."));
            }
        }
    }

    public void cerrar() {
        conectado = false;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // Cierre best-effort.
            }
            socket = null;
        }
    }
}
