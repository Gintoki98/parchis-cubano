package parchis.modelo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Piscina de movimientos del turno: cada dado aporta su valor individual y
 * las capturas/coronaciones agregan bonus de +10/+20 pasos. Los bonus
 * recuerdan la ficha que los origino para aplicar la regla de "otra ficha".
 */
public class PiscinaMovimientos {

    public enum TipoEntrada {
        DADO,
        BONUS_CAPTURA,
        BONUS_CORONACION
    }

    /** Entrada individual de la piscina (inmutable). */
    public static final class Entrada {
        private final int id;
        private final TipoEntrada tipo;
        private final int valor;
        private final Ficha origen;

        private Entrada(int id, TipoEntrada tipo, int valor, Ficha origen) {
            this.id = id;
            this.tipo = tipo;
            this.valor = valor;
            this.origen = origen;
        }

        public int getId() {
            return id;
        }

        public TipoEntrada getTipo() {
            return tipo;
        }

        public int getValor() {
            return valor;
        }

        /** Ficha que capturo/corono y origino el bonus; null para dados. */
        public Ficha getOrigen() {
            return origen;
        }

        public boolean esDado() {
            return tipo == TipoEntrada.DADO;
        }

        public boolean esBonus() {
            return tipo == TipoEntrada.BONUS_CAPTURA || tipo == TipoEntrada.BONUS_CORONACION;
        }

        public boolean esBonusCaptura() {
            return tipo == TipoEntrada.BONUS_CAPTURA;
        }

        public boolean esBonusCoronacion() {
            return tipo == TipoEntrada.BONUS_CORONACION;
        }

        /** Dado natural con valor 5: unico que permite sacar ficha de casa. */
        public boolean esNatural5() {
            return tipo == TipoEntrada.DADO && valor == Reglas.VALOR_SALIDA;
        }

        /** Crea una entrada con id explicito (espejo remoto de la piscina del host). */
        public static Entrada crearConId(int id, TipoEntrada tipo, int valor, Ficha origen) {
            if (id <= 0) {
                throw new IllegalArgumentException("El id de entrada debe ser positivo");
            }
            if (tipo == null) {
                throw new IllegalArgumentException("El tipo de entrada es obligatorio");
            }
            if (tipo != TipoEntrada.DADO && origen == null) {
                throw new IllegalArgumentException("Un bonus necesita su ficha de origen");
            }
            return new Entrada(id, tipo, valor, origen);
        }

        @Override
        public String toString() {
            switch (tipo) {
                case DADO:
                    return "dado(" + valor + ")#" + id;
                case BONUS_CAPTURA:
                    return "bonus+captura(" + valor + ")#" + id + " de " + origen;
                case BONUS_CORONACION:
                    return "bonus+coronacion(" + valor + ")#" + id + " de " + origen;
                default:
                    return tipo + "(" + valor + ")#" + id;
            }
        }
    }

    private final List<Entrada> entradas = new ArrayList<Entrada>();
    private int siguienteId = 1;

    public Entrada agregarDado(int valor) {
        if (valor < 1 || valor > Reglas.CARAS_DADO) {
            throw new IllegalArgumentException("Valor de dado invalido: " + valor);
        }
        return agregar(TipoEntrada.DADO, valor, null);
    }

    /** Agrega +10 pasos por captura, ligado a la ficha que capturo. */
    public Entrada agregarBonusCaptura(Ficha origen) {
        if (origen == null) {
            throw new IllegalArgumentException("La ficha de origen es obligatoria");
        }
        return agregar(TipoEntrada.BONUS_CAPTURA, Reglas.PASOS_CAPTURA, origen);
    }

    /** Agrega +20 pasos por coronacion, ligado a la ficha que corono. */
    public Entrada agregarBonusCoronacion(Ficha origen) {
        if (origen == null) {
            throw new IllegalArgumentException("La ficha de origen es obligatoria");
        }
        return agregar(TipoEntrada.BONUS_CORONACION, Reglas.PASOS_CORONACION, origen);
    }

    private Entrada agregar(TipoEntrada tipo, int valor, Ficha origen) {
        Entrada entrada = new Entrada(siguienteId++, tipo, valor, origen);
        entradas.add(entrada);
        return entrada;
    }

    public List<Entrada> getEntradas() {
        return Collections.unmodifiableList(new ArrayList<Entrada>(entradas));
    }

    /** Valores individuales de la piscina, en orden de insercion. */
    public List<Integer> getValores() {
        List<Integer> valores = new ArrayList<Integer>(entradas.size());
        for (Entrada e : entradas) {
            valores.add(e.getValor());
        }
        return Collections.unmodifiableList(valores);
    }

    public List<Entrada> getEntradasDados() {
        List<Entrada> dados = new ArrayList<Entrada>();
        for (Entrada e : entradas) {
            if (e.esDado()) {
                dados.add(e);
            }
        }
        return dados;
    }

    public List<Entrada> getBonuses() {
        List<Entrada> bonuses = new ArrayList<Entrada>();
        for (Entrada e : entradas) {
            if (e.esBonus()) {
                bonuses.add(e);
            }
        }
        return bonuses;
    }

    public boolean contiene(Entrada entrada) {
        if (entrada == null) {
            return false;
        }
        for (Entrada e : entradas) {
            if (e.getId() == entrada.getId()) {
                return true;
            }
        }
        return false;
    }

    public boolean eliminar(Entrada entrada) {
        if (entrada == null) {
            return false;
        }
        for (int i = 0; i < entradas.size(); i++) {
            if (entradas.get(i).getId() == entrada.getId()) {
                entradas.remove(i);
                return true;
            }
        }
        return false;
    }

    public void limpiar() {
        entradas.clear();
    }

    /** Restaura una lista de entradas previa (deshacer), conservando sus ids. */
    public void restaurarEntradas(List<Entrada> nuevas) {
        if (nuevas == null) {
            throw new IllegalArgumentException("Las entradas a restaurar son obligatorias");
        }
        entradas.clear();
        int maxId = 0;
        for (Entrada entrada : nuevas) {
            entradas.add(entrada);
            if (entrada.getId() > maxId) {
                maxId = entrada.getId();
            }
        }
        siguienteId = maxId + 1;
    }

    public boolean estaVacia() {
        return entradas.isEmpty();
    }

    public int tamano() {
        return entradas.size();
    }

    @Override
    public String toString() {
        return "Piscina" + entradas;
    }
}
