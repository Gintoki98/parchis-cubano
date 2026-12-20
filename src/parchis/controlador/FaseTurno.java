package parchis.controlador;

/** Fase del turno actual de la partida. */
public enum FaseTurno {
    /** El jugador actual debe tirar los dados. */
    ESPERANDO_TIRADA,
    /** Hay movimientos legales en la piscina y deben resolverse (obligatorio salvo bloqueo). */
    ESPERANDO_MOVIMIENTO,
    /** La tirada no produjo movimientos legales: se requiere "Pasar turno" manual. */
    ESPERANDO_PASO_MANUAL,
    /** La partida termino: algun jugador corono sus 4 fichas. */
    TERMINADA
}
