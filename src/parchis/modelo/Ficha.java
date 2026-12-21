package parchis.modelo;

/**
 * Ficha de un jugador.
 * <ul>
 *   <li>En CASA: progreso = -1, casilla = null.</li>
 *   <li>EN_TABLERO: progreso entre 0 (casilla de inicio) y 70 (ultima casilla del pasillo).</li>
 *   <li>CORONADA: progreso = 71, casilla = null.</li>
 * </ul>
 * El progreso es la distancia recorrida desde la casilla de inicio, comun a
 * todas las fichas de un mismo color.
 */
public class Ficha {
    private final ColorJugador color;
    private final int id;
    private EstadoFicha estado = EstadoFicha.CASA;
    private int progreso = -1;
    private Casilla casilla;

    public Ficha(ColorJugador color, int id) {
        if (color == null) {
            throw new IllegalArgumentException("El color es obligatorio");
        }
        if (id < 0) {
            throw new IllegalArgumentException("El id de ficha no puede ser negativo");
        }
        this.color = color;
        this.id = id;
    }

    public ColorJugador getColor() {
        return color;
    }

    public int getId() {
        return id;
    }

    public EstadoFicha getEstado() {
        return estado;
    }

    /** Progreso desde la salida: -1 en casa, 0..70 en tablero, 71 coronada. */
    public int getProgreso() {
        return progreso;
    }

    /** Casilla que ocupa, o null si esta en casa o coronada. */
    public Casilla getCasilla() {
        return casilla;
    }

    public boolean estaEnCasa() {
        return estado == EstadoFicha.CASA;
    }

    public boolean estaEnTablero() {
        return estado == EstadoFicha.EN_TABLERO;
    }

    public boolean estaCoronada() {
        return estado == EstadoFicha.CORONADA;
    }

    /** Coloca la ficha en tablero. La gestion de listas de casas/casillas la hace el controlador. */
    public void colocarEnCasilla(Casilla casilla, int progreso) {
        if (casilla == null) {
            throw new IllegalArgumentException("La casilla es obligatoria");
        }
        if (progreso < 0 || progreso >= Reglas.PROGRESO_CORONA) {
            throw new IllegalArgumentException("Progreso de tablero invalido: " + progreso);
        }
        this.estado = EstadoFicha.EN_TABLERO;
        this.progreso = progreso;
        this.casilla = casilla;
    }

    public void enviarACasa() {
        this.estado = EstadoFicha.CASA;
        this.progreso = -1;
        this.casilla = null;
    }

    public void coronar() {
        this.estado = EstadoFicha.CORONADA;
        this.progreso = Reglas.PROGRESO_CORONA;
        this.casilla = null;
    }

    @Override
    public String toString() {
        return color.getNombre() + "-" + id;
    }
}
