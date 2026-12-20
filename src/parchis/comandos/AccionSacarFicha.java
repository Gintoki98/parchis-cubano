package parchis.comandos;

import parchis.modelo.Reglas;

/** AccionSacarFicha(jugadorId, fichaId): saca una ficha de casa con un 5 natural. */
public final class AccionSacarFicha implements ComandoAccion {
    private final int jugadorId;
    private final int fichaId;

    public AccionSacarFicha(int jugadorId, int fichaId) {
        AccionTirar.validarJugador(jugadorId);
        if (fichaId < 0 || fichaId >= Reglas.FICHAS_POR_JUGADOR) {
            throw new IllegalArgumentException("fichaId fuera de rango 0..3: " + fichaId);
        }
        this.jugadorId = jugadorId;
        this.fichaId = fichaId;
    }

    @Override
    public int getJugadorId() {
        return jugadorId;
    }

    public int getFichaId() {
        return fichaId;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof AccionSacarFicha)) {
            return false;
        }
        AccionSacarFicha c = (AccionSacarFicha) otro;
        return jugadorId == c.jugadorId && fichaId == c.fichaId;
    }

    @Override
    public int hashCode() {
        return 31 * jugadorId + fichaId;
    }

    @Override
    public String toString() {
        return "AccionSacarFicha(jugadorId=" + jugadorId + ", fichaId=" + fichaId + ")";
    }
}
