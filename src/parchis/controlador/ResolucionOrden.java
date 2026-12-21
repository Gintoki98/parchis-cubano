package parchis.controlador;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import parchis.modelo.ColorJugador;

/**
 * Resolucion interactiva del orden de turno por tirada de un dado por color:
 * cada jugador tira, se ordena de mayor a menor (el mayor sale primero) y
 * los empatados vuelven a tirar solo entre ellos hasta desempatar su tramo.
 * Sin aleatoriedad propia: los valores llegan de fuera (host en red, vista en local).
 */
public class ResolucionOrden {
    private final Deque<Object> pila = new ArrayDeque<Object>();
    private final List<ColorJugador> resuelto = new ArrayList<ColorJugador>();
    private List<ColorJugador> grupoActual;
    private final Set<ColorJugador> yaTiraron = new HashSet<ColorJugador>();
    private final Map<ColorJugador, Integer> valores = new EnumMap<ColorJugador, Integer>(ColorJugador.class);

    public ResolucionOrden(List<ColorJugador> colores) {
        if (colores == null || colores.size() < 2 || colores.size() > ColorJugador.values().length) {
            throw new IllegalArgumentException("Se requieren entre 2 y 4 colores para ordenar por dados");
        }
        Set<ColorJugador> vistos = new HashSet<ColorJugador>();
        for (ColorJugador color : colores) {
            if (color == null || !vistos.add(color)) {
                throw new IllegalArgumentException("Colores invalidos o repetidos en el orden por dados");
            }
        }
        pila.push(new ArrayList<ColorJugador>(colores));
    }

    public boolean terminada() {
        return grupoActual == null && pila.isEmpty();
    }

    /** Siguiente color que debe tirar, o null si ya quedo resuelto el orden. */
    public ColorJugador siguienteEnTirar() {
        if (grupoActual == null) {
            Object tarea = pila.peek();
            if (tarea == null) {
                return null;
            }
            if (tarea instanceof ColorJugador) {
                resuelto.add((ColorJugador) pila.pop());
                return siguienteEnTirar();
            }
            @SuppressWarnings("unchecked")
            List<ColorJugador> grupo = (List<ColorJugador>) pila.pop();
            grupoActual = grupo;
            yaTiraron.clear();
            valores.clear();
        }
        for (ColorJugador color : grupoActual) {
            if (!yaTiraron.contains(color)) {
                return color;
            }
        }
        return null;
    }

    /** Registra la tirada del color esperado. */
    public void registrarTirada(ColorJugador color, int valor) {
        if (color == null) {
            throw new IllegalArgumentException("El color es obligatorio");
        }
        if (valor < 1 || valor > 6) {
            throw new IllegalArgumentException("Valor de dado invalido: " + valor);
        }
        ColorJugador esperado = siguienteEnTirar();
        if (esperado != color) {
            throw new IllegalStateException("No es el turno de tirada de " + color
                    + " (esperado: " + esperado + ")");
        }
        yaTiraron.add(color);
        valores.put(color, Integer.valueOf(valor));
        if (yaTiraron.size() == grupoActual.size()) {
            cerrarRonda();
        }
    }

    private void cerrarRonda() {
        List<ColorJugador> ordenados = new ArrayList<ColorJugador>(grupoActual);
        Collections.sort(ordenados, new Comparator<ColorJugador>() {
            @Override
            public int compare(ColorJugador a, ColorJugador b) {
                return Integer.compare(valores.get(b).intValue(), valores.get(a).intValue());
            }
        });
        // Particiones por valor empatado, de mayor a menor.
        List<List<ColorJugador>> segmentos = new ArrayList<List<ColorJugador>>();
        for (ColorJugador color : ordenados) {
            if (!segmentos.isEmpty()
                    && valores.get(segmentos.get(segmentos.size() - 1).get(0)).equals(valores.get(color))) {
                segmentos.get(segmentos.size() - 1).add(color);
            } else {
                List<ColorJugador> segmento = new ArrayList<ColorJugador>();
                segmento.add(color);
                segmentos.add(segmento);
            }
        }
        grupoActual = null;
        yaTiraron.clear();
        valores.clear();
        // Apilar en orden inverso: primero se resuelve el tramo mas alto.
        for (int i = segmentos.size() - 1; i >= 0; i--) {
            List<ColorJugador> segmento = segmentos.get(i);
            if (segmento.size() == 1) {
                pila.push(segmento.get(0));
            } else {
                pila.push(segmento);
            }
        }
        while (pila.peek() instanceof ColorJugador) {
            resuelto.add((ColorJugador) pila.pop());
        }
    }

    /** Orden resuelto hasta el momento (completo solo si {@link #terminada()}). */
    public List<ColorJugador> getOrdenResuelto() {
        return Collections.unmodifiableList(new ArrayList<ColorJugador>(resuelto));
    }
}
