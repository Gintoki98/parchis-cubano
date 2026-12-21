package parchis.controlador;

import java.util.List;

import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Tablero;

/**
 * Contrato de solo lectura + despacho de comandos que consume la vista.
 * En Fase 2 se implementa con {@link DespachadorLocal}; en Fase 3 podra
 * respaldarse en un estado sincronizado recibido del host.
 */
public interface FachadaPartida extends DespachadorComandos {
    FaseTurno getFase();

    boolean isTerminada();

    int getJugadorActualId();

    Jugador getJugador(int jugadorId);

    Jugador getJugadorActual();

    /** Id 0..3 del ganador, o -1 si la partida sigue. */
    int getGanadorId();

    Turnos getTurnos();

    Tablero getTablero();

    PiscinaMovimientos getPiscina();

    ResultadoDados getUltimaTirada();

    int getDoblesConsecutivos();

    boolean puedePasarTurno();

    boolean puedeDeshacer();

    Ficha getFichaInmovilizada();

    /** True si el color en turno pertenece a esta sesion (local: siempre true). */
    boolean esTurnoPropio();

    /** Colores que controla esta sesion/vista (local hot-seat: los 4). */
    java.util.List<Integer> getMisColores();

    /** Eventos remotos pendientes de mostrar en el log (local: siempre vacia). */
    java.util.List<EventoPartida> drenarEventosPendientes();

    /** Secuencia de tiradas del host para animar dados remotos (local: 0). */
    int getSecuenciaTirada();

    /** Jugador que hizo la ultima tirada, o -1 (local: el actual). */
    int getUltimaTiradaJugadorId();

    List<Movimiento> obtenerMovimientosLegales();
}
