package parchis.controlador;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import parchis.comandos.AccionDeshacer;
import parchis.comandos.AccionMoverFicha;
import parchis.comandos.AccionPasarTurno;
import parchis.comandos.AccionSacarFicha;
import parchis.comandos.AccionTirar;
import parchis.comandos.ComandoAccion;
import parchis.modelo.ColorJugador;
import parchis.modelo.EstadoFicha;
import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;

/**
 * Despachador local (host autoritativo en hot-seat) que valida los comandos
 * de la seccion 9 de AGENTS.md contra {@link GestorPartida} y devuelve
 * eventos de dominio para el HUD. No implementa reglas: delega en el gestor.
 */
public class DespachadorLocal implements FachadaPartida {
    private final GestorPartida gestor;

    public DespachadorLocal() {
        this(new GestorPartida());
    }

    public DespachadorLocal(GestorPartida gestor) {
        this.gestor = Objects.requireNonNull(gestor, "gestor");
    }

    public GestorPartida getGestor() {
        return gestor;
    }

    // ------------------------------------------------------------------
    // Fachada de lectura
    // ------------------------------------------------------------------

    @Override
    public FaseTurno getFase() {
        return gestor.getFase();
    }

    @Override
    public boolean isTerminada() {
        return gestor.isTerminada();
    }

    @Override
    public int getJugadorActualId() {
        return gestor.getColorActual().ordinal();
    }

    @Override
    public Jugador getJugador(int jugadorId) {
        return gestor.getJugador(colorDe(jugadorId));
    }

    @Override
    public Jugador getJugadorActual() {
        return gestor.getJugadorActual();
    }

    @Override
    public int getGanadorId() {
        return gestor.getGanador() == null ? -1 : gestor.getGanador().getColor().ordinal();
    }

    @Override
    public Turnos getTurnos() {
        return gestor.getTurnos();
    }

    @Override
    public Tablero getTablero() {
        return gestor.getTablero();
    }

    @Override
    public PiscinaMovimientos getPiscina() {
        return gestor.getPiscina();
    }

    @Override
    public ResultadoDados getUltimaTirada() {
        return gestor.getUltimaTirada();
    }

    @Override
    public int getDoblesConsecutivos() {
        return gestor.getDoblesConsecutivos();
    }

    @Override
    public boolean puedePasarTurno() {
        return gestor.puedePasarTurno();
    }

    @Override
    public boolean puedeDeshacer() {
        return gestor.puedeDeshacer();
    }

    @Override
    public Ficha getFichaInmovilizada() {
        return gestor.getFichaInmovilizada();
    }

    @Override
    public boolean esTurnoPropio() {
        return true; // hot-seat local: la sesion controla todos los colores activos
    }

    @Override
    public java.util.List<Integer> getMisColores() {
        return java.util.Arrays.asList(0, 1, 2, 3);
    }

    @Override
    public java.util.List<EventoPartida> drenarEventosPendientes() {
        return java.util.Collections.emptyList();
    }

    @Override
    public int getSecuenciaTirada() {
        return 0;
    }

    @Override
    public int getUltimaTiradaJugadorId() {
        return gestor.getColorActual().ordinal();
    }

    @Override
    public List<Movimiento> obtenerMovimientosLegales() {
        return gestor.obtenerMovimientosLegales();
    }

    // ------------------------------------------------------------------
    // Despacho de comandos
    // ------------------------------------------------------------------

    @Override
    public ResultadoComando despachar(ComandoAccion comando) {
        if (comando == null) {
            return ResultadoComando.error("Comando nulo.");
        }
        int jugadorId = comando.getJugadorId();
        if (jugadorId < 0 || jugadorId >= Reglas.JUGADORES) {
            return ResultadoComando.error("Jugador invalido: " + jugadorId);
        }
        if (gestor.isTerminada()) {
            return ResultadoComando.error("La partida ya ha terminado.");
        }
        int actualId = gestor.getColorActual().ordinal();
        if (jugadorId != actualId) {
            return ResultadoComando.error("No es el turno de " + etiquetaJugador(jugadorId)
                    + "; es el turno de " + etiquetaJugador(actualId) + ".");
        }

        if (comando instanceof AccionTirar) {
            return despacharTirar(jugadorId);
        }
        if (comando instanceof AccionMoverFicha) {
            return despacharMover((AccionMoverFicha) comando);
        }
        if (comando instanceof AccionSacarFicha) {
            return despacharSacar((AccionSacarFicha) comando);
        }
        if (comando instanceof AccionPasarTurno) {
            return despacharPasar(jugadorId);
        }
        if (comando instanceof AccionDeshacer) {
            return despacharDeshacer(jugadorId);
        }
        return ResultadoComando.error("Comando no soportado: " + comando.getClass().getSimpleName());
    }

    private ResultadoComando despacharTirar(int jugadorId) {
        if (gestor.getFase() != FaseTurno.ESPERANDO_TIRADA) {
            return ResultadoComando.error("No se pueden tirar los dados en la fase " + gestor.getFase() + ".");
        }
        int doblesAntes = gestor.getDoblesConsecutivos();
        EstadoFichas antes = capturarEstadoFichas();

        ResultadoDados resultado = gestor.tirarDados();
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        eventos.add(new EventoPartida(EventoPartida.Tipo.TIRADA, jugadorId, -1,
                resultado.esUnicoDado()
                        ? etiquetaJugador(jugadorId) + " tira un solo dado (" + resultado.getDado1() + ")."
                        : etiquetaJugador(jugadorId) + " tira (" + resultado.getDado1() + ", "
                                + resultado.getDado2() + ")."));

        if (resultado.esDoble() && doblesAntes == Reglas.MAX_DOBLES_CONSECUTIVOS - 1) {
            // El gestor ya devolvio la ficha mas adelantada y paso turno.
            List<int[]> devueltas = diferencias(antes, capturarEstadoFichas(),
                    EstadoFicha.EN_TABLERO, EstadoFicha.CASA);
            String detalle;
            if (devueltas.isEmpty()) {
                detalle = " no habia fichas en tablero; pasa turno.";
            } else {
                int[] d = devueltas.get(0);
                detalle = " la ficha " + d[1] + " de " + etiquetaJugador(d[0])
                        + " vuelve a casa y pasa turno.";
            }
            eventos.add(new EventoPartida(EventoPartida.Tipo.TERCER_DOBLE, jugadorId, -1,
                    "Tercer doble de " + etiquetaJugador(jugadorId) + ":" + detalle));
            return ResultadoComando.ok(eventos);
        }

        if (gestor.getFase() == FaseTurno.ESPERANDO_PASO_MANUAL) {
            eventos.add(new EventoPartida(EventoPartida.Tipo.SIN_MOVIMIENTOS, jugadorId, -1,
                    "Sin movimientos legales: pulsa Pasar turno."));
        } else if (resultado.esDoble() && gestor.getFase() == FaseTurno.ESPERANDO_TIRADA
                && gestor.getJugadorActual().getFichasEnTablero().isEmpty()) {
            eventos.add(new EventoPartida(EventoPartida.Tipo.REPITE_TIRADA, jugadorId, -1,
                    "Dobles sin fichas en tablero: " + etiquetaJugador(jugadorId)
                            + " vuelve a tirar (dobles seguidos: "
                            + gestor.getDoblesConsecutivos() + ")."));
        }
        return ResultadoComando.ok(eventos);
    }

    private ResultadoComando despacharSacar(AccionSacarFicha comando) {
        Movimiento elegido = null;
        for (Movimiento m : gestor.obtenerMovimientosLegales()) {
            if (m.getTipo() == Movimiento.Tipo.SALIDA
                    && m.getFicha().getId() == comando.getFichaId()) {
                elegido = m;
                break;
            }
        }
        if (elegido == null) {
            return ResultadoComando.error("No se puede sacar la ficha " + comando.getFichaId()
                    + " con la piscina actual.");
        }

        EstadoFichas antes = capturarEstadoFichas();
        gestor.ejecutarMovimiento(elegido);
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        int jugadorId = comando.getJugadorId();
        eventos.add(new EventoPartida(EventoPartida.Tipo.SALIDA, jugadorId, comando.getFichaId(),
                etiquetaJugador(jugadorId) + " saca la ficha " + comando.getFichaId() + " de casa."));
        agregarCapturasYCoronaciones(antes, eventos, jugadorId);
        if (!agregarVictoria(eventos)) {
            agregarFinDeResolucion(eventos, jugadorId);
        }
        return ResultadoComando.ok(eventos);
    }

    private ResultadoComando despacharMover(AccionMoverFicha comando) {
        Movimiento elegido = null;
        boolean conIds = !comando.getEntradaIds().isEmpty();
        for (Movimiento m : gestor.obtenerMovimientosLegales()) {
            if ((m.getTipo() == Movimiento.Tipo.MOVER || m.getTipo() == Movimiento.Tipo.MOVER_RECORTADO)
                    && m.getFicha().getId() == comando.getFichaId()
                    && m.getValor() == comando.getValorMovimiento()
                    && (!conIds || contieneExactamenteEntradas(m, comando.getEntradaIds()))) {
                elegido = m;
                break;
            }
        }
        if (elegido == null) {
            return ResultadoComando.error("Movimiento no legal para la ficha " + comando.getFichaId()
                    + " con valor " + comando.getValorMovimiento() + ".");
        }

        EstadoFichas antes = capturarEstadoFichas();
        gestor.ejecutarMovimiento(elegido);
        int jugadorId = comando.getJugadorId();
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        eventos.add(new EventoPartida(EventoPartida.Tipo.MOVIMIENTO, jugadorId, comando.getFichaId(),
                describirMovimiento(jugadorId, elegido)));
        agregarCapturasYCoronaciones(antes, eventos, jugadorId);
        if (!agregarVictoria(eventos)) {
            agregarFinDeResolucion(eventos, jugadorId);
        }
        return ResultadoComando.ok(eventos);
    }

    private static boolean contieneExactamenteEntradas(Movimiento movimiento, java.util.List<Integer> ids) {
        if (movimiento.getEntradas().size() != ids.size()) {
            return false;
        }
        java.util.HashSet<Integer> restantes = new java.util.HashSet<Integer>(ids);
        for (PiscinaMovimientos.Entrada entrada : movimiento.getEntradas()) {
            if (!restantes.remove(Integer.valueOf(entrada.getId()))) {
                return false;
            }
        }
        return restantes.isEmpty();
    }

    private ResultadoComando despacharDeshacer(int jugadorId) {
        if (!gestor.puedeDeshacer()) {
            return ResultadoComando.error(
                    "No hay movimientos propios que deshacer en esta tirada.");
        }
        gestor.deshacerUltimoMovimiento();
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        eventos.add(new EventoPartida(EventoPartida.Tipo.DESHACER, jugadorId, -1,
                etiquetaJugador(jugadorId) + " deshace su ultimo movimiento."));
        return ResultadoComando.ok(eventos);
    }

    private ResultadoComando despacharPasar(int jugadorId) {
        if (!gestor.puedePasarTurno()) {
            return ResultadoComando.error(
                    "Solo se puede pasar turno cuando no hay movimientos legales.");
        }
        gestor.pasarTurno();
        List<EventoPartida> eventos = new ArrayList<EventoPartida>();
        eventos.add(new EventoPartida(EventoPartida.Tipo.PASO_TURNO, jugadorId, -1,
                etiquetaJugador(jugadorId) + " pasa turno. Turno de "
                        + etiquetaJugador(gestor.getColorActual().ordinal()) + "."));
        return ResultadoComando.ok(eventos);
    }

    // ------------------------------------------------------------------
    // Eventos derivados del estado antes/despues
    // ------------------------------------------------------------------

    private void agregarCapturasYCoronaciones(EstadoFichas antes, List<EventoPartida> eventos, int actorId) {
        EstadoFichas despues = capturarEstadoFichas();
        for (int[] capturada : diferencias(antes, despues, EstadoFicha.EN_TABLERO, EstadoFicha.CASA)) {
            int colorVictima = capturada[0];
            int fichaVictima = capturada[1];
            eventos.add(new EventoPartida(EventoPartida.Tipo.CAPTURA, actorId, fichaVictima,
                    "Captura: " + etiquetaJugador(actorId) + " captura la ficha " + fichaVictima
                            + " de " + etiquetaJugador(colorVictima) + " (+10 a la piscina)."));
        }
        for (int[] coronada : diferencias(antes, despues, EstadoFicha.EN_TABLERO, EstadoFicha.CORONADA)) {
            int ficha = coronada[1];
            eventos.add(new EventoPartida(EventoPartida.Tipo.CORONACION, actorId, ficha,
                    "Coronacion: " + etiquetaJugador(actorId) + " corona la ficha " + ficha + "."));
        }
    }

    private boolean agregarVictoria(List<EventoPartida> eventos) {
        if (gestor.isTerminada() && gestor.getGanador() != null) {
            int ganadorId = gestor.getGanador().getColor().ordinal();
            eventos.add(new EventoPartida(EventoPartida.Tipo.VICTORIA, ganadorId, -1,
                    "Victoria: " + etiquetaJugador(ganadorId) + " corona sus 4 fichas!"));
            return true;
        }
        return false;
    }

    private void agregarFinDeResolucion(List<EventoPartida> eventos, int actorId) {
        if (gestor.getFase() != FaseTurno.ESPERANDO_TIRADA) {
            return;
        }
        int actual = gestor.getColorActual().ordinal();
        if (actual == actorId) {
            eventos.add(new EventoPartida(EventoPartida.Tipo.REPITE_TIRADA, actorId, -1,
                    "Dobles: " + etiquetaJugador(actorId) + " vuelve a tirar."));
        } else {
            eventos.add(new EventoPartida(EventoPartida.Tipo.PASO_TURNO, actual, -1,
                    "Turno de " + etiquetaJugador(actual) + "."));
        }
    }

    private String describirMovimiento(int jugadorId, Movimiento movimiento) {
        String base = etiquetaJugador(jugadorId) + " mueve la ficha " + movimiento.getFicha().getId()
                + ": " + movimiento.getValor() + " pasos";
        if (movimiento.getTipo() == Movimiento.Tipo.MOVER_RECORTADO) {
            return base + " (recorte; resto descartado).";
        }
        if (movimiento.getEntradas().size() > 1) {
            return base + " (dados combinados).";
        }
        if (movimiento.getEntradas().get(0).esBonus()) {
            return base + " (bonus).";
        }
        return base + ".";
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private static final class EstadoFichas {
        final EstadoFicha[][] estados = new EstadoFicha[Reglas.JUGADORES][Reglas.FICHAS_POR_JUGADOR];
    }

    private EstadoFichas capturarEstadoFichas() {
        EstadoFichas snapshot = new EstadoFichas();
        for (int c = 0; c < Reglas.JUGADORES; c++) {
            Jugador jugador = gestor.getJugador(ColorJugador.values()[c]);
            for (int f = 0; f < Reglas.FICHAS_POR_JUGADOR; f++) {
                Ficha ficha = jugador.getFicha(f);
                snapshot.estados[c][f] = ficha.getEstado();
            }
        }
        return snapshot;
    }

    private static List<int[]> diferencias(EstadoFichas antes, EstadoFichas despues,
            EstadoFicha de, EstadoFicha a) {
        List<int[]> resultado = new ArrayList<int[]>();
        for (int c = 0; c < Reglas.JUGADORES; c++) {
            for (int f = 0; f < Reglas.FICHAS_POR_JUGADOR; f++) {
                if (antes.estados[c][f] == de && despues.estados[c][f] == a) {
                    resultado.add(new int[] { c, f });
                }
            }
        }
        return resultado;
    }

    public static ColorJugador colorDe(int jugadorId) {
        if (jugadorId < 0 || jugadorId >= Reglas.JUGADORES) {
            throw new IllegalArgumentException("jugadorId fuera de rango 0..3: " + jugadorId);
        }
        return ColorJugador.values()[jugadorId];
    }

    public static String etiquetaJugador(int jugadorId) {
        ColorJugador color = colorDe(jugadorId);
        return "J" + (jugadorId + 1) + " (" + color.getNombre() + ")";
    }
}
