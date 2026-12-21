package parchis.modelo;

/**
 * Tablero de Parchis cubano:
 * <ul>
 *   <li>68 casillas en anillo (indices 0..67).</li>
 *   <li>4 casas (una por color).</li>
 *   <li>4 pasillos privados de 7 casillas cada uno.</li>
 *   <li>1 zona central (meta).</li>
 * </ul>
 *
 * Disposicion del anillo: recorrido antihorario (sentido contrario a las
 * manecillas del reloj). Cada color tiene un tramo de 17 casillas que empieza
 * en su casilla de inicio (COLOR_CASA). Dentro del tramo son GRIS solo los
 * desplazamientos 7 y 12 (8 casillas grises en total; numeros mostrados
 * 1, 13, 18, 30, 35, 47, 52 y 64); el resto son BLANCA. Con la numeracion
 * mostrada en la vista (indice + 1), las salidas son 6 (ROJO), 23 (VERDE),
 * 40 (AMARILLO) y 57 (AZUL): el orden de recorrido antihorario desde ROJO es
 * VERDE, AMARILLO y AZUL.
 *
 * Progreso de una ficha EN_TABLERO (distancia desde su casilla de inicio):
 * <ul>
 *   <li>0..63: anillo, indice (inicio + progreso) mod 68. El progreso 63 es la
 *       casilla gris previa a la salida (numeros 1/18/35/52): ahi gira al pasillo.</li>
 *   <li>64..70: pasillo propio, casilla (progreso - 64).</li>
 *   <li>71: zona central (coronada).</li>
 * </ul>
 */
public class Tablero {
    private static final int CASILLAS_POR_TRAMO = Reglas.CASILLAS_ANILLO / Reglas.JUGADORES; // 17

    private final Casilla[] anillo;
    private final Casa[] casas;
    private final Pasillo[] pasillos;
    private final ZonaCentral zonaCentral;

    public Tablero() {
        anillo = new Casilla[Reglas.CASILLAS_ANILLO];
        for (int i = 0; i < Reglas.CASILLAS_ANILLO; i++) {
            ColorJugador propietario = null;
            int desplazamiento = -1;
            for (ColorJugador color : ColorJugador.values()) {
                int d = (i - getIndiceInicio(color) + Reglas.CASILLAS_ANILLO) % Reglas.CASILLAS_ANILLO;
                if (d < CASILLAS_POR_TRAMO) {
                    propietario = color;
                    desplazamiento = d;
                    break;
                }
            }
            if (propietario == null) {
                throw new IllegalStateException("Casilla sin tramo asignado: " + i);
            }
            if (desplazamiento == 0) {
                anillo[i] = new Casilla(i, TipoCasilla.COLOR_CASA, propietario, ZonaCasilla.ANILLO);
            } else if (desplazamiento == 7 || desplazamiento == 12) {
                anillo[i] = new Casilla(i, TipoCasilla.GRIS, null, ZonaCasilla.ANILLO);
            } else {
                anillo[i] = new Casilla(i, TipoCasilla.BLANCA, null, ZonaCasilla.ANILLO);
            }
        }

        casas = new Casa[Reglas.JUGADORES];
        pasillos = new Pasillo[Reglas.JUGADORES];
        for (ColorJugador color : ColorJugador.values()) {
            int idx = color.ordinal();
            casas[idx] = new Casa(color);
            pasillos[idx] = new Pasillo(color, Reglas.CASILLAS_PASILLO);
        }
        zonaCentral = new ZonaCentral();
    }

    public int getCantidadCasillasAnillo() {
        return anillo.length;
    }

    public Casilla getCasillaAnillo(int indice) {
        if (indice < 0 || indice >= anillo.length) {
            throw new IllegalArgumentException("Indice de anillo invalido: " + indice);
        }
        return anillo[indice];
    }

    /**
     * Indice de anillo de la casilla de inicio (salida) de un color.
     * ROJO=5 (numero 6), AZUL=56 (57), AMARILLO=39 (40), VERDE=22 (23).
     */
    public int getIndiceInicio(ColorJugador color) {
        validarColor(color);
        int indice = (5 - color.ordinal() * CASILLAS_POR_TRAMO) % Reglas.CASILLAS_ANILLO;
        if (indice < 0) {
            indice += Reglas.CASILLAS_ANILLO;
        }
        return indice;
    }

    /** Casilla de inicio (color de casa) del jugador indicado. */
    public Casilla getInicio(ColorJugador color) {
        validarColor(color);
        return anillo[getIndiceInicio(color)];
    }

    public Casa getCasa(ColorJugador color) {
        validarColor(color);
        return casas[color.ordinal()];
    }

    public Pasillo getPasillo(ColorJugador color) {
        validarColor(color);
        return pasillos[color.ordinal()];
    }

    public ZonaCentral getZonaCentral() {
        return zonaCentral;
    }

    /**
     * Casilla que ocupa una ficha de {@code color} con el progreso dado.
     * Acepta progresos 0..70 (en tablero); el 71 es la zona central.
     */
    public Casilla getCasillaPorProgreso(ColorJugador color, int progreso) {
        validarColor(color);
        if (progreso < 0 || progreso >= Reglas.PROGRESO_CORONA) {
            throw new IllegalArgumentException("Progreso fuera del tablero: " + progreso);
        }
        if (progreso < Reglas.PROGRESO_ENTRADA_PASILLO) {
            int indice = (getInicio(color).getIndice() + progreso) % Reglas.CASILLAS_ANILLO;
            return anillo[indice];
        }
        return pasillos[color.ordinal()].getCasilla(progreso - Reglas.PROGRESO_ENTRADA_PASILLO);
    }

    /** Progreso (0..67) de una ficha de {@code color} que pisa una casilla del anillo. */
    public int progresoEnAnillo(ColorJugador color, int indiceAnillo) {
        validarColor(color);
        if (indiceAnillo < 0 || indiceAnillo >= anillo.length) {
            throw new IllegalArgumentException("Indice de anillo invalido: " + indiceAnillo);
        }
        int inicio = getInicio(color).getIndice();
        return (indiceAnillo - inicio + Reglas.CASILLAS_ANILLO) % Reglas.CASILLAS_ANILLO;
    }

    private static void validarColor(ColorJugador color) {
        if (color == null) {
            throw new IllegalArgumentException("El color es obligatorio");
        }
    }
}
