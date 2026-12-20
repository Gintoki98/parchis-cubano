package parchis.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Jugador: color y sus 4 fichas. */
public class Jugador {
    private final ColorJugador color;
    private final List<Ficha> fichas;

    public Jugador(ColorJugador color) {
        if (color == null) {
            throw new IllegalArgumentException("El color es obligatorio");
        }
        this.color = color;
        this.fichas = new ArrayList<Ficha>(Reglas.FICHAS_POR_JUGADOR);
        for (int i = 0; i < Reglas.FICHAS_POR_JUGADOR; i++) {
            fichas.add(new Ficha(color, i));
        }
    }

    public ColorJugador getColor() {
        return color;
    }

    public List<Ficha> getFichas() {
        return Collections.unmodifiableList(new ArrayList<Ficha>(fichas));
    }

    public Ficha getFicha(int id) {
        if (id < 0 || id >= fichas.size()) {
            throw new IllegalArgumentException("Id de ficha invalido: " + id);
        }
        return fichas.get(id);
    }

    public List<Ficha> getFichasEnCasa() {
        return filtrar(EstadoFicha.CASA);
    }

    public List<Ficha> getFichasEnTablero() {
        return filtrar(EstadoFicha.EN_TABLERO);
    }

    public List<Ficha> getFichasCoronadas() {
        return filtrar(EstadoFicha.CORONADA);
    }

    private List<Ficha> filtrar(EstadoFicha estado) {
        List<Ficha> resultado = new ArrayList<Ficha>();
        for (Ficha f : fichas) {
            if (f.getEstado() == estado) {
                resultado.add(f);
            }
        }
        return resultado;
    }

    /** Victoria: las 4 fichas coronadas. */
    public boolean haGanado() {
        return getFichasCoronadas().size() == Reglas.FICHAS_POR_JUGADOR;
    }

    @Override
    public String toString() {
        return "Jugador " + color.getNombre();
    }
}
