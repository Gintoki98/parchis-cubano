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

    List<Movimiento> obtenerMovimientosLegales();
}
