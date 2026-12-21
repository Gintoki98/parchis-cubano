package parchis.controlador;

import parchis.modelo.Reglas;

/** Resultado inmutable de una tirada: dos dados d6, o uno solo (dado2 = 0) para la ultima ficha en el pasillo. */
public final class ResultadoDados {
    private final int dado1;
    private final int dado2;

    public ResultadoDados(int dado1, int dado2) {
        if (dado1 < 1 || dado1 > Reglas.CARAS_DADO || dado2 < 0 || dado2 > Reglas.CARAS_DADO) {
            throw new IllegalArgumentException("Dados fuera de rango (dado2=0 = tirada de un solo dado): "
                    + dado1 + ", " + dado2);
        }
        this.dado1 = dado1;
        this.dado2 = dado2;
    }

    public int getDado1() {
        return dado1;
    }

    public int getDado2() {
        return dado2;
    }

    public int getSuma() {
        return dado1 + dado2;
    }

    public boolean esDoble() {
        return dado2 > 0 && Reglas.esDoble(dado1, dado2);
    }

    /** True si la tirada fue de un solo dado (ultima ficha en el pasillo). */
    public boolean esUnicoDado() {
        return dado2 == 0;
    }

    /** Doble 5: permite sacar hasta 2 fichas y vuelve a tirar. */
    public boolean esDobleCinco() {
        return dado1 == Reglas.VALOR_SALIDA && dado2 == Reglas.VALOR_SALIDA;
    }

    @Override
    public String toString() {
        return "(" + dado1 + ", " + dado2 + ")";
    }
}
