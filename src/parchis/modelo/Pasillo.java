package parchis.modelo;

/**
 * Pasillo privado de un jugador: 7 casillas de color de casa que solo
 * recorre ese jugador antes de entrar a la zona central.
 */
public class Pasillo {
    private final ColorJugador propietario;
    private final Casilla[] casillas;

    public Pasillo(ColorJugador propietario, int longitud) {
        if (propietario == null) {
            throw new IllegalArgumentException("El propietario es obligatorio");
        }
        if (longitud <= 0) {
            throw new IllegalArgumentException("La longitud debe ser positiva");
        }
        this.propietario = propietario;
        this.casillas = new Casilla[longitud];
        for (int i = 0; i < longitud; i++) {
            casillas[i] = new Casilla(i, TipoCasilla.COLOR_CASA, propietario, ZonaCasilla.PASILLO);
        }
    }

    public ColorJugador getPropietario() {
        return propietario;
    }

    public int getLongitud() {
        return casillas.length;
    }

    public Casilla getCasilla(int indice) {
        if (indice < 0 || indice >= casillas.length) {
            throw new IllegalArgumentException("Indice de pasillo invalido: " + indice);
        }
        return casillas[indice];
    }

    @Override
    public String toString() {
        return "Pasillo[" + propietario + "]";
    }
}
