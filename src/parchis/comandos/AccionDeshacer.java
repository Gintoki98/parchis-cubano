package parchis.comandos;

/** AccionDeshacer(jugadorId): deshace el ultimo movimiento propio de la tirada actual. */
public final class AccionDeshacer implements ComandoAccion {
    private final int jugadorId;

    public AccionDeshacer(int jugadorId) {
        AccionTirar.validarJugador(jugadorId);
        this.jugadorId = jugadorId;
    }

    @Override
    public int getJugadorId() {
        return jugadorId;
    }

    @Override
    public String toString() {
        return "AccionDeshacer(jugadorId=" + jugadorId + ")";
    }
}
