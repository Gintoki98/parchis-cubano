package parchis.controlador;

import parchis.modelo.Reglas;

/** Resultado inmutable de una tirada de dos dados d6. */
public final class ResultadoDados {
    private final int dado1;
    private final int dado2;

    public ResultadoDados(int dado1, int dado2) {
        if (dado1 < 1 || dado1 > Reglas.CARAS_DADO || dado2 < 1 || dado2 > Reglas.CARAS_DADO) {
            throw new IllegalArgumentException("Dados fuera de rango 1..6: " + dado1 + ", " + dado2);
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
        return Reglas.esDoble(dado1, dado2);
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
