package parchis.controlador;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

import parchis.modelo.Casa;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;

/**
 * Controlador puro de una partida de Parchis cubano. No contiene nada de
 * Swing/AWT. Gestiona tiradas, piscina de movimientos, capturas, coronacion,
 * dobles, penalizacion de 3er doble, paso manual de turno y victoria.
 */
public class GestorPartida {
    private final Tablero tablero;
    private final Jugador[] jugadoresPorColor;
    private final Turnos turnos;
    private final Dados dados;
    private final PiscinaMovimientos piscina;

    private FaseTurno fase;
    private ResultadoDados ultimaTirada;
    private int doblesConsecutivos;
    private boolean tiradaActualEsDoble;
    private Jugador ganador;
    /** Ficha que capturo/corono en esta resolucion y no puede volver a moverse (null si ninguna). */
    private Ficha fichaInmovilizada;
    /** Historial para deshacer movimientos propios dentro de la tirada actual. */
    private final Deque<EstadoPartida> pilaDeshacer = new ArrayDeque<EstadoPartida>();

    public GestorPartida() {
        this(new Dados());
    }

    public GestorPartida(Dados dados) {
        this(dados, ColorJugador.values());
    }

    public GestorPartida(Dados dados, ColorJugador... orden) {
        this.dados = Objects.requireNonNull(dados, "dados");
        this.turnos = new Turnos(orden);
        this.tablero = new Tablero();
        this.jugadoresPorColor = new Jugador[Reglas.JUGADORES];
        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = new Jugador(color);
            jugadoresPorColor[color.ordinal()] = jugador;
            Casa casa = tablero.getCasa(color);
            for (Ficha ficha : jugador.getFichas()) {
                casa.agregarFicha(ficha);
            }
        }
        this.piscina = new PiscinaMovimientos();
        this.fase = FaseTurno.ESPERANDO_TIRADA;
    }

    // ------------------------------------------------------------------
    // Consultas
    // ------------------------------------------------------------------

    public Tablero getTablero() {
        return tablero;
    }

    public Jugador getJugador(ColorJugador color) {
        if (color == null) {
            throw new IllegalArgumentException("El color es obligatorio");
        }
        return jugadoresPorColor[color.ordinal()];
    }

    public Jugador getJugadorActual() {
        return getJugador(turnos.getActual());
    }

    public ColorJugador getColorActual() {
        return turnos.getActual();
    }

    public Turnos getTurnos() {
        return turnos;
    }

    public PiscinaMovimientos getPiscina() {
        return piscina;
    }

    public FaseTurno getFase() {
        return fase;
    }

    public ResultadoDados getUltimaTirada() {
        return ultimaTirada;
    }

    public int getDoblesConsecutivos() {
        return doblesConsecutivos;
    }

    /** Jugador ganador o null si la partida sigue. */
    public Jugador getGanador() {
        return ganador;
    }

    public boolean isTerminada() {
        return fase == FaseTurno.TERMINADA;
    }

    /** Movimientos legales en la fase actual (vacia si no es ESPERANDO_MOVIMIENTO). */
    public List<Movimiento> obtenerMovimientosLegales() {
        if (fase != FaseTurno.ESPERANDO_MOVIMIENTO) {
            return Collections.emptyList();
        }
        return calcularMovimientosLegales();
    }

    public boolean hayMovimientosLegales() {
        return !obtenerMovimientosLegales().isEmpty();
    }

    /** True si la fase actual es la de pulsar el boton manual "Pasar turno". */
    public boolean puedePasarTurno() {
        return fase == FaseTurno.ESPERANDO_PASO_MANUAL;
    }

    /** Ficha inmovilizada por su captura/coronacion en esta tirada, o null si ninguna. */
    public Ficha getFichaInmovilizada() {
        return fichaInmovilizada;
    }

    /** True si quedan movimientos propios deshacibles en la tirada actual. */
    public boolean puedeDeshacer() {
        return fase == FaseTurno.ESPERANDO_MOVIMIENTO && !pilaDeshacer.isEmpty();
    }

    /** Deshace el ultimo movimiento propio de la tirada actual, si lo hay. */
    public boolean deshacerUltimoMovimiento() {
        if (!puedeDeshacer()) {
            return false;
        }
        restaurarEstadoPartida(pilaDeshacer.pop());
        return true;
    }

    // ------------------------------------------------------------------
    // Tirada de dados
    // ------------------------------------------------------------------

    /**
     * Tira los dos dados para el jugador actual.
     * <ul>
     *   <li>Si es el 3er doble consecutivo: la ficha mas adelantada del
     *       jugador vuelve a casa y se pasa turno sin mover.</li>
     *   <li>Si no, llena la piscina con los valores individuales de los dados.</li>
     *   <li>Si no hay ningun movimiento legal, pasa a ESPERANDO_PASO_MANUAL
     *       (no se pasa el turno automaticamente), salvo el caso especial de
     *       dobles sin fichas en tablero: vuelve a tirar conservando la racha
     *       hasta el 3er doble, que pasa turno sin devolver ninguna ficha.</li>
     * </ul>
     */
    public ResultadoDados tirarDados() {
        if (fase != FaseTurno.ESPERANDO_TIRADA) {
            throw new IllegalStateException("No se pueden tirar los dados en la fase " + fase);
        }
        ResultadoDados resultado = esUltimaFichaEnPasillo(getJugadorActual())
                ? dados.tirarUnico() : dados.tirar();
        ultimaTirada = resultado;
        if (resultado.esDoble()) {
            doblesConsecutivos++;
        } else {
            doblesConsecutivos = 0;
        }

        if (resultado.esDoble() && doblesConsecutivos >= Reglas.MAX_DOBLES_CONSECUTIVOS) {
            // Si el jugador tiene fichas en tablero, devuelve la mas adelantada a casa.
            // Si NO tiene fichas en tablero (todas en casa o coronadas), simplemente pasa el turno.
            Jugador j = getJugadorActual();
            boolean tieneFichasEnTablero = !j.getFichasEnTablero().isEmpty();
            if (tieneFichasEnTablero) {
                devolverMasAdelantadaACasa(j);
            }
            piscina.limpiar();
            doblesConsecutivos = 0;
            tiradaActualEsDoble = false;
            fichaInmovilizada = null;
            pilaDeshacer.clear();
            turnos.avanzar();
            fase = FaseTurno.ESPERANDO_TIRADA;
            return resultado;
        }

        piscina.limpiar();
        piscina.agregarDado(resultado.getDado1());
        if (resultado.getDado2() > 0) {
            piscina.agregarDado(resultado.getDado2());
        }
        tiradaActualEsDoble = resultado.esDoble();
        fichaInmovilizada = null;
        pilaDeshacer.clear();

        if (calcularMovimientosLegales().isEmpty()) {
            if (resultado.esDoble() && getJugadorActual().getFichasEnTablero().isEmpty()) {
                // Dobles sin fichas fuera (sin 5 para sacar): vuelve a tirar
                // conservando la racha; al 3er doble se aplica la penalizacion
                // de arriba (sin fichas que devolver, simplemente pasa turno).
                fase = FaseTurno.ESPERANDO_TIRADA;
            } else {
                fase = FaseTurno.ESPERANDO_PASO_MANUAL;
            }
        } else {
            fase = FaseTurno.ESPERANDO_MOVIMIENTO;
        }
        return resultado;
    }

    /**
     * Ultima ficha en juego dentro del pasillo final: solo tira un dado.
     * (Conteo exacto para coronar: con dos dados combinados casi siempre
     * se pasaria de la meta y la ficha seguiria dando vueltas.)
     */
    private static boolean esUltimaFichaEnPasillo(Jugador jugador) {
        List<Ficha> enTablero = jugador.getFichasEnTablero();
        return enTablero.size() == 1
                && enTablero.get(0).getProgreso() >= Reglas.PROGRESO_ENTRADA_PASILLO
                && enTablero.get(0).getProgreso() < Reglas.PROGRESO_CORONA;
    }

    // ------------------------------------------------------------------
    // Ejecucion de movimientos
    // ------------------------------------------------------------------

    /**
     * Ejecuta un movimiento que debe pertenecer a la lista actual de
     * movimientos legales. Tras aplicarlo, agrega bonus y descarta los que no
     * tengan ficha valida. Si la piscina queda sin movimientos legales, se
     * descartan los bloqueados y termina la resolucion (nuevo turno o
     * nueva tirada si fue dobles).
     */
    public void ejecutarMovimiento(Movimiento movimiento) {
        if (fase != FaseTurno.ESPERANDO_MOVIMIENTO) {
            throw new IllegalStateException("No se pueden ejecutar movimientos en la fase " + fase);
        }
        if (movimiento == null) {
            throw new IllegalArgumentException("El movimiento no puede ser null");
        }
        Movimiento elegido = buscarMovimientoLegal(movimiento);
        if (elegido == null) {
            throw new IllegalArgumentException("Movimiento no legal: " + movimiento);
        }
        Jugador jugador = getJugadorActual();
        pilaDeshacer.push(capturarEstadoPartida());

        // Consumir entradas de la piscina.
        if (elegido.getTipo() == Movimiento.Tipo.MOVER_RECORTADO) {
            // Se descarta el resto de dados; los bonus se conservan.
            for (PiscinaMovimientos.Entrada entrada : piscina.getEntradas()) {
                if (entrada.esDado() && !elegido.contieneEntrada(entrada)) {
                    piscina.eliminar(entrada);
                }
            }
        }
        for (PiscinaMovimientos.Entrada entrada : elegido.getEntradas()) {
            piscina.eliminar(entrada);
        }

        // Aplicar el efecto en el tablero.
        switch (elegido.getTipo()) {
            case SALIDA:
                aplicarSalida(jugador, elegido.getFicha());
                break;
            case MOVER:
            case MOVER_RECORTADO:
                aplicarMovimiento(jugador, elegido.getFicha(), elegido.getValor());
                break;
            default:
                throw new IllegalStateException("Tipo de movimiento desconocido: " + elegido.getTipo());
        }

        if (fase == FaseTurno.TERMINADA) {
            piscina.limpiar();
            fichaInmovilizada = null;
            pilaDeshacer.clear();
            return;
        }

        // Bonus sin ficha valida se descartan (reglas 4 y 5).
        purgarBonusesSinUso(jugador);

        if (calcularMovimientosLegales().isEmpty()) {
            // Movimientos restantes bloqueados: se descartan y termina la resolucion.
            piscina.limpiar();
            finalizarResolucion();
        }
    }

    private Movimiento buscarMovimientoLegal(Movimiento solicitado) {
        for (Movimiento legal : calcularMovimientosLegales()) {
            if (legal.mismoQue(solicitado)) {
                return legal;
            }
        }
        return null;
    }

    /**
     * Pasa turno manualmente. Solo permitido cuando la tirada no produjo
     * movimientos legales (fase ESPERANDO_PASO_MANUAL); nunca es automatico.
     * Si la tirada habia sido dobles, el pase manual termina el turno y
     * reinicia la racha de dobles (no hubo movimiento).
     */
    public void pasarTurno() {
        if (fase != FaseTurno.ESPERANDO_PASO_MANUAL) {
            throw new IllegalStateException(
                    "Solo se puede pasar turno manualmente sin movimientos legales; fase actual: " + fase);
        }
        piscina.limpiar();
        doblesConsecutivos = 0;
        tiradaActualEsDoble = false;
        fichaInmovilizada = null;
        pilaDeshacer.clear();
        turnos.avanzar();
        fase = FaseTurno.ESPERANDO_TIRADA;
    }

    // ------------------------------------------------------------------
    // Calculo de movimientos legales
    // ------------------------------------------------------------------

    private List<Movimiento> calcularMovimientosLegales() {
        List<Movimiento> movimientos = new ArrayList<Movimiento>();
        Jugador jugador = getJugadorActual();
        List<PiscinaMovimientos.Entrada> entradas = piscina.getEntradas();
        if (entradas.isEmpty()) {
            return movimientos;
        }

        // 1) Salidas con 5 natural (tambien disponibles con una sola ficha en juego).
        for (PiscinaMovimientos.Entrada entrada : entradas) {
            if (entrada.esNatural5()) {
                for (Ficha ficha : jugador.getFichasEnCasa()) {
                    if (Reglas.salidaLegal(tablero, ficha)) {
                        movimientos.add(new Movimiento(Movimiento.Tipo.SALIDA, ficha, 0,
                                Collections.singletonList(entrada)));
                    }
                }
            }
        }

        List<Ficha> enTablero = jugador.getFichasEnTablero();
        if (enTablero.isEmpty()) {
            return movimientos;
        }

        if (enTablero.size() == 1) {
            Ficha unica = enTablero.get(0);

            // Dados: con una sola ficha en juego se combinan todos los dados
            // en un solo movimiento (no se puede partir la tirada).
            List<PiscinaMovimientos.Entrada> dados = new ArrayList<PiscinaMovimientos.Entrada>();
            int suma = 0;
            for (PiscinaMovimientos.Entrada entrada : entradas) {
                if (entrada.esDado()) {
                    dados.add(entrada);
                    suma += entrada.getValor();
                }
            }
            if (!dados.isEmpty()) {
                if (Reglas.movimientoLegal(tablero, unica, suma)) {
                    movimientos.add(new Movimiento(Movimiento.Tipo.MOVER, unica, suma, dados));
                } else {
                    // Recorte: si el combinado no cabe (barrera, pila llena o
                    // exceso sobre la meta), se usa un dado individual que
                    // quepa y se descarta el resto.
                    for (PiscinaMovimientos.Entrada dado : dados) {
                        if (Reglas.movimientoLegal(tablero, unica, dado.getValor())) {
                            movimientos.add(new Movimiento(Movimiento.Tipo.MOVER_RECORTADO, unica,
                                    dado.getValor(), Collections.singletonList(dado)));
                        }
                    }
                }
            }

            // Bonus: con una sola ficha en juego puede usarlos ella misma
            // (individuales o combinados entre si), si son legales.
            List<PiscinaMovimientos.Entrada> bonuses = new ArrayList<PiscinaMovimientos.Entrada>();
            for (PiscinaMovimientos.Entrada entrada : entradas) {
                if (entrada.esBonus()) {
                    bonuses.add(entrada);
                }
            }
            agregarMovimientosPorSubconjuntos(movimientos, unica, bonuses);

            // Mixtos dados+bonus: todos los dados junto con un subconjunto de
            // bonus en un solo movimiento (p. ej. tras coronar con otra ficha
            // queda como unica en juego y puede hacer dado+20 de una vez).
            if (!dados.isEmpty()) {
                for (List<PiscinaMovimientos.Entrada> subconjuntoBonus : subconjuntos(bonuses)) {
                    List<PiscinaMovimientos.Entrada> mixta = new ArrayList<PiscinaMovimientos.Entrada>(dados);
                    int sumaMixta = suma;
                    for (PiscinaMovimientos.Entrada entrada : subconjuntoBonus) {
                        mixta.add(entrada);
                        sumaMixta += entrada.getValor();
                    }
                    if (Reglas.movimientoLegal(tablero, unica, sumaMixta)) {
                        movimientos.add(new Movimiento(Movimiento.Tipo.MOVER, unica, sumaMixta, mixta));
                    }
                }
            }
        } else {
            // Varias fichas en juego: cualquier subconjunto de la piscina
            // (dados individuales, combinados y/o bonus) puede mover una
            // ficha en un solo movimiento, salvo la ficha inmovilizada por
            // su captura/coronacion anterior en esta misma tirada.
            for (Ficha ficha : enTablero) {
                if (puedeMoverse(ficha, enTablero)) {
                    agregarMovimientosPorSubconjuntos(movimientos, ficha, entradas);
                }
            }
        }
        return movimientos;
    }

    /**
     * Con una sola ficha en juego no hay inmovilidad (excepcion de la regla 4:
     * si capturo con todos los dados puede usar su +10). Con varias, la ficha
     * inmovilizada no puede volver a moverse hasta que otra capture y le
     * transfiera la inmovilidad.
     */
    private boolean puedeMoverse(Ficha ficha, List<Ficha> enTablero) {
        return enTablero.size() == 1 || ficha != fichaInmovilizada;
    }

    private void agregarMovimientosPorSubconjuntos(List<Movimiento> destino, Ficha ficha,
            List<PiscinaMovimientos.Entrada> universo) {
        for (List<PiscinaMovimientos.Entrada> subconjunto : subconjuntos(universo)) {
            int suma = 0;
            for (PiscinaMovimientos.Entrada entrada : subconjunto) {
                suma += entrada.getValor();
            }
            if (Reglas.movimientoLegal(tablero, ficha, suma)) {
                destino.add(new Movimiento(Movimiento.Tipo.MOVER, ficha, suma, subconjunto));
            }
        }
    }

    /** Subconjuntos no vacios, de mayor a menor tamano (defensa ante piscinas grandes). */
    private static List<List<PiscinaMovimientos.Entrada>> subconjuntos(
            List<PiscinaMovimientos.Entrada> entradas) {
        List<List<PiscinaMovimientos.Entrada>> resultado = new ArrayList<List<PiscinaMovimientos.Entrada>>();
        int n = entradas.size();
        if (n == 0) {
            return resultado;
        }
        if (n > 12) {
            for (PiscinaMovimientos.Entrada entrada : entradas) {
                resultado.add(Collections.singletonList(entrada));
            }
            resultado.add(new ArrayList<PiscinaMovimientos.Entrada>(entradas));
            return resultado;
        }
        for (int mascara = 1; mascara < (1 << n); mascara++) {
            List<PiscinaMovimientos.Entrada> subconjunto = new ArrayList<PiscinaMovimientos.Entrada>();
            for (int i = 0; i < n; i++) {
                if ((mascara & (1 << i)) != 0) {
                    subconjunto.add(entradas.get(i));
                }
            }
            resultado.add(subconjunto);
        }
        Collections.sort(resultado, (a, b) -> Integer.compare(b.size(), a.size()));
        return resultado;
    }

    // ------------------------------------------------------------------
    // Aplicacion de movimientos en el tablero
    // ------------------------------------------------------------------

    private void aplicarSalida(Jugador jugador, Ficha ficha) {
        Casa casa = tablero.getCasa(jugador.getColor());
        if (!casa.retirarFicha(ficha)) {
            throw new IllegalStateException("La ficha no estaba en su casa: " + ficha);
        }
        Casilla inicio = tablero.getInicio(jugador.getColor());
        List<Ficha> rivales = inicio.getFichasRivales(jugador.getColor());

        ficha.colocarEnCasilla(inicio, 0);
        inicio.agregarFicha(ficha);

        // Casilla de inicio: con 1 rival cohabitan; con 2 rivales de jugadores
        // distintos se captura al del jugador siguiente mas proximo.
        if (rivales.size() >= 2) {
            Ficha capturada = elegirCapturaEnInicio(jugador.getColor(), rivales);
            capturarFicha(capturada);
            piscina.agregarBonusCaptura(ficha);
            // Con otra ficha ya en juego, la que sale y captura queda inmovilizada.
            if (jugador.getFichasEnTablero().size() >= 2) {
                fichaInmovilizada = ficha;
            }
        }
    }

    private void aplicarMovimiento(Jugador jugador, Ficha ficha, int pasos) {
        int enJuegoAntes = jugador.getFichasEnTablero().size();
        int progresoOrigen = ficha.getProgreso();
        int progresoDestino = progresoOrigen + pasos;

        Casilla casillaOrigen = ficha.getCasilla();
        if (casillaOrigen == null || !casillaOrigen.retirarFicha(ficha)) {
            throw new IllegalStateException("La ficha no estaba en su casilla: " + ficha);
        }

        if (progresoDestino == Reglas.PROGRESO_CORONA) {
            ficha.coronar();
            tablero.getZonaCentral().agregarFicha(ficha);
            // +20 solo si no era la unica ficha en juego (si lo era, se descarta).
            if (enJuegoAntes > 1) {
                piscina.agregarBonusCoronacion(ficha);
                fichaInmovilizada = ficha;
            }
            if (jugador.haGanado()) {
                ganador = jugador;
                fase = FaseTurno.TERMINADA;
                piscina.limpiar();
            }
            return;
        }

        Casilla destino = tablero.getCasillaPorProgreso(jugador.getColor(), progresoDestino);
        ficha.colocarEnCasilla(destino, progresoDestino);
        destino.agregarFicha(ficha);

        if (!destino.esDelAnillo()) {
            return; // pasillo privado: sin captura
        }
        if (destino.esBlanca()) {
            // Captura normal: todas las rivales presentes (1 o 2; con 3 no se podia aterrizar).
            List<Ficha> rivales = destino.getFichasRivales(jugador.getColor());
            for (Ficha rival : rivales) {
                capturarFicha(rival);
                piscina.agregarBonusCaptura(ficha);
            }
            if (!rivales.isEmpty() && enJuegoAntes >= 2) {
                fichaInmovilizada = ficha;
            }
        } else if (destino.esInicio()) {
            List<Ficha> rivales = destino.getFichasRivales(jugador.getColor());
            if (rivales.size() >= 2) {
                Ficha capturada = elegirCapturaEnInicio(jugador.getColor(), rivales);
                capturarFicha(capturada);
                piscina.agregarBonusCaptura(ficha);
                if (enJuegoAntes >= 2) {
                    fichaInmovilizada = ficha;
                }
            }
        }
        // GRIS: no capturable.
    }

    private Ficha elegirCapturaEnInicio(ColorJugador jugadorQueLlega, List<Ficha> rivales) {
        List<ColorJugador> colores = new ArrayList<ColorJugador>();
        for (Ficha rival : rivales) {
            if (!colores.contains(rival.getColor())) {
                colores.add(rival.getColor());
            }
        }
        ColorJugador elegido = turnos.masProximoDespuesDe(jugadorQueLlega, colores);
        if (elegido == null) {
            throw new IllegalStateException("No se pudo determinar el jugador siguiente mas proximo");
        }
        for (Ficha rival : rivales) {
            if (rival.getColor() == elegido) {
                return rival;
            }
        }
        throw new IllegalStateException("Inconsistencia al elegir la ficha capturada");
    }

    private void capturarFicha(Ficha victima) {
        Casilla casilla = victima.getCasilla();
        if (casilla != null) {
            casilla.retirarFicha(victima);
        }
        Casa casa = tablero.getCasa(victima.getColor());
        if (casa.contieneFicha(victima)) {
            throw new IllegalStateException("La ficha ya estaba en casa: " + victima);
        }
        victima.enviarACasa();
        casa.agregarFicha(victima);
    }

    /** Descarta bonus que ninguna ficha habilitada puede usar en ningun subconjunto legal. */
    private void purgarBonusesSinUso(Jugador jugador) {
        if (piscina.getBonuses().isEmpty()) {
            return;
        }
        List<Ficha> enTablero = jugador.getFichasEnTablero();
        List<List<PiscinaMovimientos.Entrada>> subconjuntos = subconjuntos(piscina.getEntradas());
        for (PiscinaMovimientos.Entrada bonus : piscina.getBonuses()) {
            boolean usable = false;
            for (Ficha ficha : enTablero) {
                if (!puedeMoverse(ficha, enTablero)) {
                    continue;
                }
                for (List<PiscinaMovimientos.Entrada> subconjunto : subconjuntos) {
                    boolean contiene = false;
                    int suma = 0;
                    for (PiscinaMovimientos.Entrada entrada : subconjunto) {
                        suma += entrada.getValor();
                        if (entrada.getId() == bonus.getId()) {
                            contiene = true;
                        }
                    }
                    if (contiene && Reglas.movimientoLegal(tablero, ficha, suma)) {
                        usable = true;
                        break;
                    }
                }
                if (usable) {
                    break;
                }
            }
            if (!usable) {
                piscina.eliminar(bonus);
            }
        }
    }

    /** Penalizacion del 3er doble: la ficha mas adelantada vuelve a casa. */
    private void devolverMasAdelantadaACasa(Jugador jugador) {
        Ficha masAdelantada = null;
        for (Ficha ficha : jugador.getFichasEnTablero()) {
            if (masAdelantada == null
                    || ficha.getProgreso() > masAdelantada.getProgreso()
                    || (ficha.getProgreso() == masAdelantada.getProgreso()
                            && ficha.getId() < masAdelantada.getId())) {
                masAdelantada = ficha;
            }
        }
        if (masAdelantada != null) {
            devolverFichaACasa(masAdelantada);
        }
    }

    private void devolverFichaACasa(Ficha ficha) {
        Casilla casilla = ficha.getCasilla();
        if (casilla != null) {
            casilla.retirarFicha(ficha);
        }
        Casa casa = tablero.getCasa(ficha.getColor());
        if (casa.contieneFicha(ficha)) {
            throw new IllegalStateException("La ficha ya estaba en casa: " + ficha);
        }
        ficha.enviarACasa();
        casa.agregarFicha(ficha);
    }

    // ------------------------------------------------------------------
    // Deshacer: snapshot completo del estado en un momento de la tirada
    // ------------------------------------------------------------------

    private static final class EstadoPartida {
        FaseTurno fase;
        ResultadoDados ultimaTirada;
        int doblesConsecutivos;
        boolean tiradaActualEsDoble;
        Jugador ganador;
        Ficha fichaInmovilizada;
        List<PiscinaMovimientos.Entrada> entradasPiscina;
        final parchis.modelo.EstadoFicha[][] estados =
                new parchis.modelo.EstadoFicha[Reglas.JUGADORES][Reglas.FICHAS_POR_JUGADOR];
        final int[][] progresos = new int[Reglas.JUGADORES][Reglas.FICHAS_POR_JUGADOR];
        final Casilla[][] casillas = new Casilla[Reglas.JUGADORES][Reglas.FICHAS_POR_JUGADOR];
    }

    private EstadoPartida capturarEstadoPartida() {
        EstadoPartida estado = new EstadoPartida();
        estado.fase = fase;
        estado.ultimaTirada = ultimaTirada;
        estado.doblesConsecutivos = doblesConsecutivos;
        estado.tiradaActualEsDoble = tiradaActualEsDoble;
        estado.ganador = ganador;
        estado.fichaInmovilizada = fichaInmovilizada;
        estado.entradasPiscina = piscina.getEntradas();
        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = jugadoresPorColor[color.ordinal()];
            for (Ficha ficha : jugador.getFichas()) {
                estado.estados[color.ordinal()][ficha.getId()] = ficha.getEstado();
                estado.progresos[color.ordinal()][ficha.getId()] = ficha.getProgreso();
                estado.casillas[color.ordinal()][ficha.getId()] = ficha.getCasilla();
            }
        }
        return estado;
    }

    private void restaurarEstadoPartida(EstadoPartida estado) {
        // Vaciar todos los contenedores.
        for (int i = 0; i < tablero.getCantidadCasillasAnillo(); i++) {
            vaciarCasilla(tablero.getCasillaAnillo(i));
        }
        for (ColorJugador color : ColorJugador.values()) {
            for (int i = 0; i < tablero.getPasillo(color).getLongitud(); i++) {
                vaciarCasilla(tablero.getPasillo(color).getCasilla(i));
            }
            Casa casa = tablero.getCasa(color);
            for (Ficha ficha : new ArrayList<Ficha>(casa.getFichas())) {
                casa.retirarFicha(ficha);
            }
        }
        for (Ficha ficha : new ArrayList<Ficha>(tablero.getZonaCentral().getFichas())) {
            tablero.getZonaCentral().retirarFicha(ficha);
        }
        // Reubicar cada ficha segun el snapshot.
        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = jugadoresPorColor[color.ordinal()];
            for (Ficha ficha : jugador.getFichas()) {
                parchis.modelo.EstadoFicha estadoFicha = estado.estados[color.ordinal()][ficha.getId()];
                int progreso = estado.progresos[color.ordinal()][ficha.getId()];
                Casilla casilla = estado.casillas[color.ordinal()][ficha.getId()];
                switch (estadoFicha) {
                    case CASA:
                        ficha.enviarACasa();
                        tablero.getCasa(color).agregarFicha(ficha);
                        break;
                    case EN_TABLERO:
                        ficha.colocarEnCasilla(casilla, progreso);
                        casilla.agregarFicha(ficha);
                        break;
                    case CORONADA:
                    default:
                        ficha.coronar();
                        tablero.getZonaCentral().agregarFicha(ficha);
                        break;
                }
            }
        }
        piscina.restaurarEntradas(estado.entradasPiscina);
        fase = estado.fase;
        ultimaTirada = estado.ultimaTirada;
        doblesConsecutivos = estado.doblesConsecutivos;
        tiradaActualEsDoble = estado.tiradaActualEsDoble;
        ganador = estado.ganador;
        fichaInmovilizada = estado.fichaInmovilizada;
    }

    private static void vaciarCasilla(Casilla casilla) {
        for (Ficha ficha : new ArrayList<Ficha>(casilla.getFichas())) {
            casilla.retirarFicha(ficha);
        }
    }

    /**
     * Termina la resolucion de la tirada actual: si fue dobles, el mismo
     * jugador vuelve a tirar; si no, pasa el turno y se reinicia la racha.
     */
    private void finalizarResolucion() {
        boolean repetirTirada = tiradaActualEsDoble;
        tiradaActualEsDoble = false;
        fichaInmovilizada = null;
        pilaDeshacer.clear();
        fase = FaseTurno.ESPERANDO_TIRADA;
        if (!repetirTirada) {
            doblesConsecutivos = 0;
            turnos.avanzar();
        }
    }
}
