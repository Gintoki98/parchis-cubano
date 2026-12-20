package parchis.modelo;

/**
 * Colores de los cuatro jugadores. El orden del enum define el orden de
 * turnos por defecto y el tramo del anillo asociado a cada color.
 */
public enum ColorJugador {
    ROJO("Rojo"),
    AZUL("Azul"),
    AMARILLO("Amarillo"),
    VERDE("Verde");

    private final String nombre;

    ColorJugador(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
