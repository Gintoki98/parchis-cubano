package parchis.comandos;

import parchis.modelo.Reglas;

/** AccionTirar(jugadorId): pide tirar los dos dados para el jugador. */
public final class AccionTirar implements ComandoAccion {
    private final int jugadorId;

    public AccionTirar(int jugadorId) {
        validarJugador(jugadorId);
        this.jugadorId = jugadorId;
    }

    @Override
    public int getJugadorId() {
        return jugadorId;
    }

    static void validarJugador(int jugadorId) {
        if (jugadorId < 0 || jugadorId >= Reglas.JUGADORES) {
            throw new IllegalArgumentException("jugadorId fuera de rango 0..3: " + jugadorId);
        }
    }

    @Override
    public String toString() {
        return "AccionTirar(jugadorId=" + jugadorId + ")";
    }
}
