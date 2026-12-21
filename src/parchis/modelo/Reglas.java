package parchis.modelo;

import java.util.List;

/**
 * Constantes y reglas puras del Parchis cubano (AGENTS.md seccion 4).
 * Sin dependencias de interfaz grafica.
 */
public final class Reglas {
    public static final int JUGADORES = 4;
    public static final int FICHAS_POR_JUGADOR = 4;
    public static final int CARAS_DADO = 6;
    public static final int VALOR_SALIDA = 5;
    public static final int CASILLAS_ANILLO = 68;
    public static final int CASILLAS_PASILLO = 7;
    /** Progreso que representa la zona central (coronacion). */
    public static final int PROGRESO_CORONA = CASILLAS_ANILLO + CASILLAS_PASILLO; // 75
    public static final int PASOS_CAPTURA = 10;
    public static final int PASOS_CORONACION = 20;
    public static final int MAX_DOBLES_CONSECUTIVOS = 3;
    public static final int MAX_PILA_BLANCA = 3;
    public static final int MIN_DOBLE = 1;

    private Reglas() {
    }

    /**
     * Dos fichas del mismo color en casilla gris o de color del anillo
     * (nunca en blanca, nunca en pasillo) forman barrera.
     */
    public static boolean formanBarrera(Casilla casilla, ColorJugador color) {
        return casilla.admiteBarrera() && casilla.contarFichasDe(color) >= 2;
    }

    /** Hay barrera en la casilla si algun color tiene 2 o mas fichas en ella. */
    public static boolean hayBarrera(Casilla casilla) {
        if (!casilla.admiteBarrera()) {
            return false;
        }
        for (ColorJugador color : ColorJugador.values()) {
            if (casilla.contarFichasDe(color) >= 2) {
                return true;
            }
        }
        return false;
    }

    /** Casilla blanca del anillo con 3 fichas (pila llena: no admite otra ficha). */
    public static boolean esPilaBlancaLlena(Casilla casilla) {
        return casilla.esDelAnillo() && casilla.esBlanca()
                && casilla.cantidadFichas() >= MAX_PILA_BLANCA;
    }

    /**
     * Legalidad de aterrizar (o salir) en una casilla del anillo. No resuelve
     * capturas; solo comprueba si la ficha puede ocupar la casilla:
     * <ul>
     *   <li>Barrera (2+ fichas de un color en gris/color): prohibido para todos.</li>
     *   <li>Blanca: captura normal si hay 1 o 2 rivales; prohibido si hay 3
     *       rivales (pila llena) o si ya hay 3 fichas propias (maximo 3).</li>
     *   <li>Gris: no capturable, sin limite salvo barrera.</li>
     *   <li>Color casa (inicio): sin limite salvo barrera; la captura especial
     *       de inicio se resuelve aparte.</li>
     * </ul>
     */
    public static boolean puedeAterrizarEnAnillo(Casilla destino, ColorJugador jugador) {
        if (destino == null || jugador == null) {
            throw new IllegalArgumentException("Casilla y jugador son obligatorios");
        }
        if (!destino.esDelAnillo()) {
            throw new IllegalArgumentException("La casilla no pertenece al anillo: " + destino);
        }
        if (hayBarrera(destino)) {
            return false;
        }
        switch (destino.getTipo()) {
            case BLANCA:
                int propias = destino.contarFichasDe(jugador);
                int rivales = destino.cantidadFichas() - propias;
                if (rivales >= MAX_PILA_BLANCA) {
                    return false;
                }
                return propias + 1 <= MAX_PILA_BLANCA;
            case GRIS:
            case COLOR_CASA:
                return true;
            default:
                throw new IllegalStateException("Tipo de casilla desconocido: " + destino.getTipo());
        }
    }

    /**
     * Legalidad de mover una ficha EN_TABLERO exactamente {@code pasos} pasos
     * por su recorrido (anillo -> pasillo -> corona). Comprueba:
     * <ul>
     *   <li>No pasarse de la zona central (se requiere conteo exacto).</li>
     *   <li>Ninguna barrera en casillas del anillo intermedias ni en el destino.</li>
     *   <li>Reglas de aterrizaje en el anillo (blancas, grises, inicio).</li>
     *   <li>Pasillo propio: sin captura ni barrera; se permite apilar.</li>
     * </ul>
     * Las casillas blancas llenas (3 fichas) no bloquean el paso, solo el
     * aparcamiento en ellas.
     */
    public static boolean movimientoLegal(Tablero tablero, Ficha ficha, int pasos) {
        if (tablero == null || ficha == null) {
            throw new IllegalArgumentException("Tablero y ficha son obligatorios");
        }
        if (!ficha.estaEnTablero() || pasos <= 0) {
            return false;
        }
        ColorJugador color = ficha.getColor();
        int origen = ficha.getProgreso();
        int destino = origen + pasos;
        if (destino > PROGRESO_CORONA) {
            return false;
        }
        // Casillas estrictamente intermedias (anillo y pasillo): ninguna barrera,
        // ni siquiera un puente propio.
        for (int k = 1; k < pasos; k++) {
            int progreso = origen + k;
            Casilla intermedia = tablero.getCasillaPorProgreso(color, progreso);
            if (hayBarrera(intermedia)) {
                return false;
            }
        }
        // Un puente en la casilla de salida bloquea la entrada al pasillo/meta.
        if (origen < CASILLAS_ANILLO && destino >= CASILLAS_ANILLO
                && hayBarrera(tablero.getInicio(color))) {
            return false;
        }
        if (destino == PROGRESO_CORONA) {
            return true;
        }
        if (destino >= CASILLAS_ANILLO) {
            // Pasillo privado del color: sin captura, pero un puente (2+ fichas
            // en la casilla de color) tampoco se puede ocupar.
            return !hayBarrera(tablero.getCasillaPorProgreso(color, destino));
        }
        Casilla casillaDestino = tablero.getCasillaPorProgreso(color, destino);
        return puedeAterrizarEnAnillo(casillaDestino, color);
    }

    /**
     * Indica si el movimiento de {@code pasos} falla precisamente porque la
     * casilla blanca de destino esta llena (3 fichas). En tal caso, si la
     * ficha es la unica en juego, la regla 10 permite recortar a un dado
     * individual y descartar el resto. Si el fallo es por barrera, pasillo o
     * exceso de pasos, devuelve false.
     */
    public static boolean bloqueoPorPilaBlanca(Tablero tablero, Ficha ficha, int pasos) {
        if (tablero == null || ficha == null) {
            throw new IllegalArgumentException("Tablero y ficha son obligatorios");
        }
        if (!ficha.estaEnTablero() || pasos <= 0) {
            return false;
        }
        ColorJugador color = ficha.getColor();
        int origen = ficha.getProgreso();
        int destino = origen + pasos;
        if (destino >= CASILLAS_ANILLO) {
            return false;
        }
        // Si hay barrera en el camino, el bloqueo no es por pila blanca.
        for (int k = 1; k < pasos; k++) {
            int progreso = origen + k;
            if (progreso < CASILLAS_ANILLO
                    && hayBarrera(tablero.getCasillaPorProgreso(color, progreso))) {
                return false;
            }
        }
        Casilla casillaDestino = tablero.getCasillaPorProgreso(color, destino);
        if (!casillaDestino.esBlanca()) {
            return false;
        }
        return !puedeAterrizarEnAnillo(casillaDestino, color);
    }

    /**
     * Indica si el movimiento de {@code pasos} se bloquea por una barrera
     * (puente de 2+ fichas de un color en gris/de color) en alguna casilla
     * del anillo del camino, destino incluido. Con ficha unica permite
     * recortar al dado individual que quepa antes del puente.
     */
    public static boolean bloqueoPorBarrera(Tablero tablero, Ficha ficha, int pasos) {
        if (tablero == null || ficha == null) {
            throw new IllegalArgumentException("Tablero y ficha son obligatorios");
        }
        if (!ficha.estaEnTablero() || pasos <= 0) {
            return false;
        }
        ColorJugador color = ficha.getColor();
        int origen = ficha.getProgreso();
        int hasta = Math.min(origen + pasos, PROGRESO_CORONA);
        for (int progreso = origen + 1; progreso <= hasta && progreso < PROGRESO_CORONA; progreso++) {
            if (hayBarrera(tablero.getCasillaPorProgreso(color, progreso))) {
                return true;
            }
        }
        return origen < CASILLAS_ANILLO && origen + pasos >= CASILLAS_ANILLO
                && hayBarrera(tablero.getInicio(color));
    }

    /**
     * Salida legal con un 5 natural: la ficha debe estar en casa y la casilla
     * de inicio no puede tener una barrera (2+ fichas de un mismo color).
     * La captura especial de inicio se resuelve al ejecutar la salida.
     */
    public static boolean salidaLegal(Tablero tablero, Ficha ficha) {
        if (tablero == null || ficha == null) {
            throw new IllegalArgumentException("Tablero y ficha son obligatorios");
        }
        return ficha.estaEnCasa() && !hayBarrera(tablero.getInicio(ficha.getColor()));
    }

    public static boolean esDoble(int dado1, int dado2) {
        return dado1 == dado2;
    }

    public static List<Ficha> rivalesEnCasilla(Casilla casilla, ColorJugador color) {
        return casilla.getFichasRivales(color);
    }
}
