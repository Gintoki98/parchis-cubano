package parchis.controlador;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import parchis.modelo.Ficha;
import parchis.modelo.PiscinaMovimientos;

/**
 * Movimiento legal concreto ofrecido por {@link GestorPartida}. El jugador
 * elige uno de la lista de movimientos legales y lo ejecuta.
 */
public final class Movimiento {

    public enum Tipo {
        /** Sacar una ficha de casa usando un 5 natural. */
        SALIDA,
        /** Mover una ficha usando una o varias entradas de la piscina. */
        MOVER,
        /**
         * Unica ficha en juego y destino bloqueado por pila llena en casilla
         * blanca: se usa un dado individual y se descarta el resto de dados.
         */
        MOVER_RECORTADO
    }

    private final Tipo tipo;
    private final Ficha ficha;
    private final int valor;
    private final List<PiscinaMovimientos.Entrada> entradas;

    public Movimiento(Tipo tipo, Ficha ficha, int valor, List<PiscinaMovimientos.Entrada> entradas) {
        if (tipo == null || ficha == null || entradas == null || entradas.isEmpty()) {
            throw new IllegalArgumentException("Movimiento incompleto");
        }
        if (valor < 0) {
            throw new IllegalArgumentException("Valor negativo");
        }
        this.tipo = tipo;
        this.ficha = ficha;
        this.valor = valor;
        this.entradas = Collections.unmodifiableList(new ArrayList<PiscinaMovimientos.Entrada>(entradas));
    }

    public Tipo getTipo() {
        return tipo;
    }

    public Ficha getFicha() {
        return ficha;
    }

    /** Pasos del movimiento (0 para SALIDA). */
    public int getValor() {
        return valor;
    }

    public List<PiscinaMovimientos.Entrada> getEntradas() {
        return entradas;
    }

    public boolean contieneEntrada(PiscinaMovimientos.Entrada entrada) {
        if (entrada == null) {
            return false;
        }
        for (PiscinaMovimientos.Entrada e : entradas) {
            if (e.getId() == entrada.getId()) {
                return true;
            }
        }
        return false;
    }

    /** Compara identidad de tipo, ficha, valor y entradas (por id). */
    public boolean mismoQue(Movimiento otro) {
        if (otro == null) {
            return false;
        }
        if (tipo != otro.tipo || ficha != otro.ficha || valor != otro.valor) {
            return false;
        }
        if (entradas.size() != otro.entradas.size()) {
            return false;
        }
        boolean[] usadas = new boolean[otro.entradas.size()];
        for (PiscinaMovimientos.Entrada propia : entradas) {
            boolean encontrada = false;
            for (int i = 0; i < otro.entradas.size(); i++) {
                if (!usadas[i] && otro.entradas.get(i).getId() == propia.getId()) {
                    usadas[i] = true;
                    encontrada = true;
                    break;
                }
            }
            if (!encontrada) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(tipo).append(" ficha ").append(ficha);
        if (tipo != Tipo.SALIDA) {
            sb.append(" (").append(valor).append(" pasos)");
        }
        sb.append(" entradas=").append(entradas);
        return sb.toString();
    }
}
