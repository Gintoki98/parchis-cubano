package parchis.comandos;

/**
 * Comando de accion de un jugador (AGENTS.md seccion 9). Es la intencion que
 * envia la vista (Fase 2, hot-seat) o un cliente por red (Fase 3). El host /
 * controlador es quien la valida y aplica.
 */
public interface ComandoAccion {

    /** Id de jugador 0..3 (orden de ColorJugador: 0=Rojo, 1=Azul, 2=Amarillo, 3=Verde). */
    int getJugadorId();
}
