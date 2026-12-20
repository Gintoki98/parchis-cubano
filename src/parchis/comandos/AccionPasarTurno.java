package parchis.comandos;

import parchis.modelo.Reglas;

/** AccionPasarTurno(jugadorId): pase manual cuando no hay movimientos legales. */
public final class AccionPasarTurno implements ComandoAccion {
    private final int jugadorId;

    public AccionPasarTurno(int jugadorId) {
        AccionTirar.validarJugador(jugadorId);
        this.jugadorId = jugadorId;
    }

    @Override
    public int getJugadorId() {
        return jugadorId;
    }

    @Override
    public String toString() {
        return "AccionPasarTurno(jugadorId=" + jugadorId + ")";
    }
}
