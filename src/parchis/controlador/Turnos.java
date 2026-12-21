package parchis.controlador;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import parchis.modelo.ColorJugador;
import parchis.modelo.Reglas;

/**
 * Orden ciclico de turnos entre colores activos (2..4). Por defecto (hot-seat):
 * ROJO -> AZUL -> AMARILLO -> VERDE -> ROJO.
 */
public class Turnos {
    private final ColorJugador[] orden;
    private int indiceActual;

    public Turnos() {
        this(ColorJugador.values());
    }

    public Turnos(ColorJugador... orden) {
        if (orden == null || orden.length < 2 || orden.length > Reglas.JUGADORES) {
            throw new IllegalArgumentException(
                    "Se requieren entre 2 y " + Reglas.JUGADORES + " colores activos");
        }
        boolean[] vistos = new boolean[ColorJugador.values().length];
        for (ColorJugador color : orden) {
            if (color == null) {
                throw new IllegalArgumentException("El orden de turnos no admite null");
            }
            if (vistos[color.ordinal()]) {
                throw new IllegalArgumentException("Color repetido en el orden de turnos: " + color);
            }
            vistos[color.ordinal()] = true;
        }
        this.orden = orden.clone();
        this.indiceActual = 0;
    }

    public ColorJugador getActual() {
        return orden[indiceActual];
    }

    public int getIndiceActual() {
        return indiceActual;
    }

    /** Pasa el turno al siguiente jugador en el orden ciclico. */
    public void avanzar() {
        indiceActual = (indiceActual + 1) % orden.length;
    }

    public List<ColorJugador> getOrden() {
        List<ColorJugador> copia = new ArrayList<ColorJugador>(orden.length);
        for (ColorJugador color : orden) {
            copia.add(color);
        }
        return Collections.unmodifiableList(copia);
    }

    public int indiceDe(ColorJugador color) {
        for (int i = 0; i < orden.length; i++) {
            if (orden[i] == color) {
                return i;
            }
        }
        throw new IllegalArgumentException("El color no esta en el orden de turnos: " + color);
    }

    /**
     * Entre los colores candidatos, devuelve el que aparece primero en el
     * orden de turnos ciclico despues de {@code origen}. Es la regla de
     * "jugador siguiente mas proximo" para la casilla de inicio.
     */
    public ColorJugador masProximoDespuesDe(ColorJugador origen, Collection<ColorJugador> candidatos) {
        if (origen == null) {
            throw new IllegalArgumentException("El color de origen es obligatorio");
        }
        int indiceOrigen = indiceDe(origen);
        if (candidatos == null || candidatos.isEmpty()) {
            return null;
        }
        for (int salto = 1; salto < orden.length; salto++) {
            ColorJugador candidato = orden[(indiceOrigen + salto) % orden.length];
            if (candidatos.contains(candidato)) {
                return candidato;
            }
        }
        return null;
    }
}
