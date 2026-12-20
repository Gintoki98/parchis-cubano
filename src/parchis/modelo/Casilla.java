package parchis.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Casilla del anillo o de un pasillo. Mantiene la lista de fichas que la
 * ocupan; las fichas en casa o coronadas no pertenecen a ninguna casilla.
 */
public class Casilla {
    private final int indice;
    private final TipoCasilla tipo;
    private final ColorJugador colorPropietario;
    private final ZonaCasilla zona;
    private final List<Ficha> fichas = new ArrayList<Ficha>();

    public Casilla(int indice, TipoCasilla tipo, ColorJugador colorPropietario, ZonaCasilla zona) {
        if (indice < 0) {
            throw new IllegalArgumentException("El indice de casilla no puede ser negativo");
        }
        if (tipo == null || zona == null) {
            throw new IllegalArgumentException("Tipo y zona son obligatorios");
        }
        if (tipo == TipoCasilla.COLOR_CASA && colorPropietario == null) {
            throw new IllegalArgumentException("Una casilla de color requiere propietario");
        }
        this.indice = indice;
        this.tipo = tipo;
        this.colorPropietario = colorPropietario;
        this.zona = zona;
    }

    public int getIndice() {
        return indice;
    }

    public TipoCasilla getTipo() {
        return tipo;
    }

    /** Color de casa para COLOR_CASA (inicio o pasillo); null en otros tipos. */
    public ColorJugador getColorPropietario() {
        return colorPropietario;
    }

    public ZonaCasilla getZona() {
        return zona;
    }

    public boolean esDelAnillo() {
        return zona == ZonaCasilla.ANILLO;
    }

    public boolean esPasillo() {
        return zona == ZonaCasilla.PASILLO;
    }

    public boolean esBlanca() {
        return tipo == TipoCasilla.BLANCA;
    }

    public boolean esGris() {
        return tipo == TipoCasilla.GRIS;
    }

    /** Casilla de inicio (color de casa) del anillo. */
    public boolean esInicio() {
        return zona == ZonaCasilla.ANILLO && tipo == TipoCasilla.COLOR_CASA;
    }

    /** Gris o color del anillo: zona donde dos fichas iguales forman barrera. */
    public boolean admiteBarrera() {
        return zona == ZonaCasilla.ANILLO && tipo != TipoCasilla.BLANCA;
    }

    public void agregarFicha(Ficha ficha) {
        if (ficha == null) {
            throw new IllegalArgumentException("La ficha no puede ser null");
        }
        if (fichas.contains(ficha)) {
            throw new IllegalStateException("La ficha ya esta en la casilla " + this);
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

    public int contarFichasDe(ColorJugador color) {
        int total = 0;
        for (Ficha f : fichas) {
            if (f.getColor() == color) {
                total++;
            }
        }
        return total;
    }

    public List<Ficha> getFichasRivales(ColorJugador color) {
        List<Ficha> rivales = new ArrayList<Ficha>();
        for (Ficha f : fichas) {
            if (f.getColor() != color) {
                rivales.add(f);
            }
        }
        return rivales;
    }

    @Override
    public String toString() {
        return (zona == ZonaCasilla.ANILLO ? "Anillo[" : "Pasillo[") + indice + " " + tipo
                + (colorPropietario != null ? " " + colorPropietario : "") + "]";
    }
}
