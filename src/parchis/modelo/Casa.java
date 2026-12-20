package parchis.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Casa de un jugador: contiene las fichas que estan en estado CASA
 * (al inicio y cada vez que son capturadas o devueltas por penalizacion).
 */
public class Casa {
    private final ColorJugador propietario;
    private final List<Ficha> fichas = new ArrayList<Ficha>();

    public Casa(ColorJugador propietario) {
        if (propietario == null) {
            throw new IllegalArgumentException("El propietario es obligatorio");
        }
        this.propietario = propietario;
    }

    public ColorJugador getPropietario() {
        return propietario;
    }

    public void agregarFicha(Ficha ficha) {
        if (ficha == null) {
            throw new IllegalArgumentException("La ficha no puede ser null");
        }
        if (ficha.getColor() != propietario) {
            throw new IllegalArgumentException("La casa " + propietario + " no admite fichas " + ficha.getColor());
        }
        if (fichas.contains(ficha)) {
            throw new IllegalStateException("La ficha ya esta en la casa");
        }
        fichas.add(ficha);
    }

    public boolean retirarFicha(Ficha ficha) {
        return fichas.remove(ficha);
    }

    public boolean contieneFicha(Ficha ficha) {
        return fichas.contains(ficha);
    }

    public List<Ficha> getFichas() {
        return Collections.unmodifiableList(new ArrayList<Ficha>(fichas));
    }

    public int cantidadFichas() {
        return fichas.size();
    }

    @Override
    public String toString() {
        return "Casa[" + propietario + "]";
    }
}
