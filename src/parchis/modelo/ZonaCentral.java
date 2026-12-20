package parchis.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Zona central (meta): fichas coronadas. */
public class ZonaCentral {
    private final List<Ficha> fichas = new ArrayList<Ficha>();

    public void agregarFicha(Ficha ficha) {
        if (ficha == null) {
            throw new IllegalArgumentException("La ficha no puede ser null");
        }
        if (fichas.contains(ficha)) {
            throw new IllegalStateException("La ficha ya esta coronada");
        }
        fichas.add(ficha);
    }

    public boolean retirarFicha(Ficha ficha) {
        return fichas.remove(ficha);
    }

    public List<Ficha> getFichas() {
        return Collections.unmodifiableList(new ArrayList<Ficha>(fichas));
    }

    public int cantidadFichas() {
        return fichas.size();
    }

    public int contarFichasDe(ColorJugador color) {
        int total = 0;
        for (Ficha f : fichas) {
            if (f.getColor() == color) {
                total++;
            }
        }
        return total;
    }
}
