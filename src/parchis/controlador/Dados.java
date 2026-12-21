package parchis.controlador;

import java.util.Objects;
import java.util.Random;

import parchis.modelo.Reglas;

/** Dos dados d6 con fuente de aleatoriedad inyectable para pruebas. */
public class Dados {
    private final Random random;

    public Dados() {
        this(new Random());
    }

    public Dados(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public ResultadoDados tirar() {
        int dado1 = random.nextInt(Reglas.CARAS_DADO) + 1;
        int dado2 = random.nextInt(Reglas.CARAS_DADO) + 1;
        return new ResultadoDados(dado1, dado2);
    }

    /** Tirada de un solo dado (ultima ficha en el pasillo): devuelve (valor, 0). */
    public ResultadoDados tirarUnico() {
        return new ResultadoDados(random.nextInt(Reglas.CARAS_DADO) + 1, 0);
    }
}
