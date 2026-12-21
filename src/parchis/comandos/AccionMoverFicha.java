package parchis.comandos;

import parchis.modelo.Reglas;

/**
 * AccionMoverFicha(jugadorId, fichaId, movimiento): mueve una ficha usando un
 * subconjunto de la piscina (dado individual, combinacion de varios valores,
 * recorte o bonus +10/+20). Opcionalmente lleva los ids de las entradas
 * consumidas para desambiguar combinaciones con el mismo total.
 */
public final class AccionMoverFicha implements ComandoAccion {
    private final int jugadorId;
    private final int fichaId;
    private final int valorMovimiento;
    private final java.util.List<Integer> entradaIds;

    public AccionMoverFicha(int jugadorId, int fichaId, int valorMovimiento) {
        this(jugadorId, fichaId, valorMovimiento, null);
    }

    public AccionMoverFicha(int jugadorId, int fichaId, int valorMovimiento,
            java.util.List<Integer> entradaIds) {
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
        this.entradaIds = entradaIds == null
                ? java.util.Collections.<Integer>emptyList()
                : java.util.Collections.unmodifiableList(new java.util.ArrayList<Integer>(entradaIds));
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

    /** Ids de entradas de la piscina a consumir; vacia si no se especifican. */
    public java.util.List<Integer> getEntradaIds() {
        return entradaIds;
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
                && valorMovimiento == c.valorMovimiento && entradaIds.equals(c.entradaIds);
    }

    @Override
    public int hashCode() {
        int r = jugadorId;
        r = 31 * r + fichaId;
        r = 31 * r + valorMovimiento;
        r = 31 * r + entradaIds.hashCode();
        return r;
    }

    @Override
    public String toString() {
        return "AccionMoverFicha(jugadorId=" + jugadorId + ", fichaId=" + fichaId
                + ", movimiento=" + valorMovimiento
                + (entradaIds.isEmpty() ? "" : ", entradas=" + entradaIds) + ")";
    }
}
