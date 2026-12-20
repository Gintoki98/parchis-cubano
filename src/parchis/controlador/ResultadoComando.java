package parchis.controlador;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Resultado de validar y aplicar un comando en el controlador. */
public final class ResultadoComando {
    private final boolean exito;
    private final String error;
    private final List<EventoPartida> eventos;

    private ResultadoComando(boolean exito, String error, List<EventoPartida> eventos) {
        this.exito = exito;
        this.error = error;
        this.eventos = Collections.unmodifiableList(new ArrayList<EventoPartida>(eventos));
    }

    public static ResultadoComando ok(List<EventoPartida> eventos) {
        return new ResultadoComando(true, null, eventos == null ? new ArrayList<EventoPartida>() : eventos);
    }

    public static ResultadoComando error(String mensaje) {
        return new ResultadoComando(false, mensaje, new ArrayList<EventoPartida>());
    }

    public boolean isExito() {
        return exito;
    }

    /** Motivo del rechazo cuando {@code !isExito()}; null si tuvo exito. */
    public String getError() {
        return error;
    }

    public List<EventoPartida> getEventos() {
        return eventos;
    }
}
