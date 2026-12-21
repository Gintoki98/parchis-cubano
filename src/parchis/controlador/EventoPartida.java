package parchis.controlador;

/**
 * Evento de dominio producido al aplicar un comando. En Fase 2 alimenta los
 * mensajes del HUD; en Fase 3 el host los reenviara a los clientes.
 */
public final class EventoPartida {

    public enum Tipo {
        TIRADA,
        SIN_MOVIMIENTOS,
        SALIDA,
        MOVIMIENTO,
        DESHACER,
        CAPTURA,
        CORONACION,
        TERCER_DOBLE,
        PASO_TURNO,
        REPITE_TIRADA,
        VICTORIA
    }

    private final Tipo tipo;
    private final int jugadorId;
    private final int fichaId;
    private final String mensaje;

    public EventoPartida(Tipo tipo, int jugadorId, int fichaId, String mensaje) {
        if (tipo == null || mensaje == null) {
            throw new IllegalArgumentException("Tipo y mensaje son obligatorios");
        }
        this.tipo = tipo;
        this.jugadorId = jugadorId;
        this.fichaId = fichaId;
        this.mensaje = mensaje;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public int getJugadorId() {
        return jugadorId;
    }

    public int getFichaId() {
        return fichaId;
    }

    public String getMensaje() {
        return mensaje;
    }

    @Override
    public String toString() {
        return tipo + ": " + mensaje;
    }
}
