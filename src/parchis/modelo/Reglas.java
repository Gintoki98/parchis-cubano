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
    /**
     * Progreso donde empieza el pasillo propio: la vuelta recorre 64 casillas
     * de anillo desde la salida hasta la casilla gris previa a la salida
     * (numeros 1/18/35/52 segun color) y ahi gira al pasillo.
     */
    public static final int PROGRESO_ENTRADA_PASILLO = 64;
    /** Progreso que representa la zona central (coronacion): 64 + 7 = 71. */
    public static final int PROGRESO_CORONA = PROGRESO_ENTRADA_PASILLO + CASILLAS_PASILLO; // 71
    public static final int PASOS_CAPTURA = 10;
    public static final int PASOS_CORONACION = 20;
    public static final int MAX_DOBLES_CONSECUTIVOS = 3;
    /** Maximo de fichas que pueden habitar una casilla (sea del color que sea). */
    public static final int MAX_FICHAS_POR_CASILLA = 2;
    public static final int MAX_PILA_BLANCA = MAX_FICHAS_POR_CASILLA;
    public static final int MIN_DOBLE = 1;

    /**
     * Variante de puentes elegida en el menu de opciones de la sesion:
     * false (por defecto) = puentes solo en casillas seguras (gris/de color);
     * true = puentes tambien en blancas. En ambos casos nunca se puede
     * aterrizar en una casilla con 2 fichas (maximo de ocupacion).
     */
    private static boolean puentesEnTodas;

    public static boolean isPuentesEnTodas() {
        return puentesEnTodas;
    }

    public static void setPuentesEnTodas(boolean valor) {
        puentesEnTodas = valor;
    }

    private Reglas() {
    }

    /**
     * Dos fichas del mismo color forman barrera si la casilla admite barrera
     * (gris/de color, anillo o pasillo) o, con la variante de puentes en todas
     * las casillas, en cualquier casilla (tambien blancas).
     */
    public static boolean formanBarrera(Casilla casilla, ColorJugador color) {
        return (puentesEnTodas || casilla.admiteBarrera()) && casilla.contarFichasDe(color) >= 2;
    }

    /** Hay barrera en la casilla si algun color tiene 2 o mas fichas en ella. */
    public static boolean hayBarrera(Casilla casilla) {
        if (!puentesEnTodas && !casilla.admiteBarrera()) {
            return false;
        }
        for (ColorJugador color : ColorJugador.values()) {
            if (casilla.contarFichasDe(color) >= 2) {
                return true;
            }
        }
        return false;
    }

    /** Casilla blanca del anillo con 2 fichas (llena: no admite otra ficha). */
    public static boolean esPilaBlancaLlena(Casilla casilla) {
        return casilla.esDelAnillo() && casilla.esBlanca()
                && casilla.cantidadFichas() >= MAX_PILA_BLANCA;
    }

    /**
     * Legalidad de aterrizar (o salir) en una casilla del anillo. No resuelve
     * capturas; solo comprueba si la ficha puede ocupar la casilla:
     * <ul>
     *   <li>Maximo 2 fichas por casilla, sean del color que sean: aterrizar
     *       sobre una casilla con 2 fichas es ilegal (nunca detenerse ahi),
     *       salvo la captura especial de inicio (ver abajo).</li>
     *   <li>Barrera (2+ fichas de un color en casilla que admite puente):
     *       prohibido aterrizar y cruzar, para todos.</li>
     *   <li>Blanca con 1 rival: captura normal. Gris: cohabita sin captura.</li>
     *   <li>Inicio con 2 rivales de dos jugadores distintos: permitido solo
     *       para capturarlos al siguiente mas proximo (vuelve a quedar en 2).</li>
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
        if (destino.cantidadFichas() >= MAX_FICHAS_POR_CASILLA) {
            return esCapturaEnInicioPermitida(destino, jugador);
        }
        return true;
    }

    /**
     * Unico aterrizaje permitido sobre una casilla con 2 fichas: la casilla
     * de inicio ocupada por dos rivales de dos jugadores distintos (sin
     * fichas propias), donde se captura al siguiente mas proximo.
     */
    public static boolean esCapturaEnInicioPermitida(Casilla destino, ColorJugador jugador) {
        if (destino == null || jugador == null || !destino.esInicio()
                || destino.cantidadFichas() != MAX_FICHAS_POR_CASILLA
                || destino.contarFichasDe(jugador) != 0) {
            return false;
        }
        ColorJugador primero = null;
        for (Ficha ficha : destino.getFichas()) {
            if (primero == null) {
                primero = ficha.getColor();
            } else if (ficha.getColor() != primero) {
                return true;
            }
        }
        return false;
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
        if (destino == PROGRESO_CORONA) {
            return true;
        }
        if (destino >= PROGRESO_ENTRADA_PASILLO) {
            // Pasillo privado del color: sin captura, pero maximo 2 por casilla
            // y un puente (2+ fichas en la casilla de color) tampoco se ocupa.
            Casilla casillaDestino = tablero.getCasillaPorProgreso(color, destino);
            return casillaDestino.cantidadFichas() < MAX_FICHAS_POR_CASILLA
                    && !hayBarrera(casillaDestino);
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
        if (destino >= PROGRESO_ENTRADA_PASILLO) {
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
        return false;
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
        if (!ficha.estaEnCasa()) {
            return false;
        }
        Casilla inicio = tablero.getInicio(ficha.getColor());
        if (hayBarrera(inicio)) {
            return false;
        }
        if (inicio.cantidadFichas() >= MAX_FICHAS_POR_CASILLA) {
            return esCapturaEnInicioPermitida(inicio, ficha.getColor());
        }
        return true;
    }

    public static boolean esDoble(int dado1, int dado2) {
        return dado1 == dado2;
    }

    public static List<Ficha> rivalesEnCasilla(Casilla casilla, ColorJugador color) {
        return casilla.getFichasRivales(color);
    }
}
