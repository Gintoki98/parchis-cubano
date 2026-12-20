package parchis.comandos;

import parchis.modelo.Reglas;

/**
 * AccionMoverFicha(jugadorId, fichaId, movimiento): mueve una ficha usando un
 * valor de la piscina (dado individual, combinacion de dados de ficha unica,
 * recorte o bonus +10/+20).
 */
public final class AccionMoverFicha implements ComandoAccion {
    private final int jugadorId;
    private final int fichaId;
    private final int valorMovimiento;

    public AccionMoverFicha(int jugadorId, int fichaId, int valorMovimiento) {
        AccionTirar.validarJugador(jugadorId);
        if (fichaId < 0 || fichaId >= Reglas.FICHAS_POR_JUGADOR) {
            throw new IllegalArgumentException("fichaId fuera de rango 0..3: " + fichaId);
        }
        if (valorMovimiento <= 0) {
            throw new IllegalArgumentException("valorMovimiento debe ser positivo: " + valorMovimiento);
        }
        this.jugadorId = jugadorId;
        this.fichaId = fichaId;
        this.valorMovimiento = valorMovimiento;
    }

    @Override
    public int getJugadorId() {
        return jugadorId;
    }

    public int getFichaId() {
        return fichaId;
    }

    /** Valor de movimiento de la piscina (p. ej. 3, 6, 9 combinado, 10, 20). */
    public int getValorMovimiento() {
        return valorMovimiento;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof AccionMoverFicha)) {
            return false;
        }
        AccionMoverFicha c = (AccionMoverFicha) otro;
        return jugadorId == c.jugadorId && fichaId == c.fichaId
                && valorMovimiento == c.valorMovimiento;
    }

    @Override
    public int hashCode() {
        int r = jugadorId;
        r = 31 * r + fichaId;
        r = 31 * r + valorMovimiento;
        return r;
    }

    @Override
    public String toString() {
        return "AccionMoverFicha(jugadorId=" + jugadorId + ", fichaId=" + fichaId
                + ", movimiento=" + valorMovimiento + ")";
    }
}
