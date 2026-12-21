package parchis.pruebas;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import parchis.comandos.AccionDeshacer;
import parchis.comandos.AccionMoverFicha;
import parchis.comandos.AccionPasarTurno;
import parchis.comandos.AccionSacarFicha;
import parchis.comandos.AccionTirar;
import parchis.comandos.ComandoAccion;
import parchis.comandos.SerializadorComandos;
import parchis.controlador.Dados;
import parchis.controlador.DespachadorLocal;
import parchis.controlador.EventoPartida;
import parchis.controlador.FaseTurno;
import parchis.controlador.GestorPartida;
import parchis.controlador.ResultadoComando;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.EstadoFicha;
import parchis.modelo.Ficha;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;

/**
 * Pruebas de la Fase 2: comandos (contrato AGENTS.md seccion 9),
 * serializacion Java puro y validacion en el despachador local.
 *
 * <p>Se ejecuta con:
 * {@code java -cp "build:libs/*" parchis.pruebas.PruebasFase2}</p>
 */
public class PruebasFase2 {

    private static final ColorJugador ROJO = ColorJugador.ROJO;
    private static final ColorJugador AZUL = ColorJugador.AZUL;
    private static final ColorJugador AMARILLO = ColorJugador.AMARILLO;
    private static final ColorJugador VERDE = ColorJugador.VERDE;

    private interface Caso {
        void ejecutar() throws Exception;
    }

    private interface Accion {
        void ejecutar() throws Throwable;
    }

    private static int total = 0;
    private static int fallos = 0;
    private static final List<String> errores = new ArrayList<String>();

    public static void main(String[] args) {
        System.out.println("=== Pruebas Fase 2 - Comandos, despachador y serializacion ===");

        caso("serializacion Data streams: ida y vuelta de los 4 comandos", () -> {
            ComandoAccion[] comandos = {
                    new AccionTirar(0),
                    new AccionMoverFicha(1, 2, 10),
                    new AccionMoverFicha(1, 2, 14, java.util.Arrays.asList(3, 5)),
                    new AccionPasarTurno(3),
                    new AccionSacarFicha(2, 3),
                    new parchis.comandos.AccionDeshacer(2)
            };
            for (ComandoAccion original : comandos) {
                byte[] bytes = SerializadorComandos.aBytes(original);
                ComandoAccion leido = SerializadorComandos.desdeBytes(bytes);
                afirmar(original.getClass() == leido.getClass(),
                        "Clase distinta tras serializar: " + original + " -> " + leido);
                igual(original.toString(), leido.toString(), "Comando reconstruido");
                if (original instanceof AccionMoverFicha) {
                    AccionMoverFicha a = (AccionMoverFicha) original;
                    AccionMoverFicha b = (AccionMoverFicha) leido;
                    igual(a.getFichaId(), b.getFichaId(), "fichaId");
                    igual(a.getValorMovimiento(), b.getValorMovimiento(), "valorMovimiento");
                }
                if (original instanceof AccionSacarFicha) {
                    igual(((AccionSacarFicha) original).getFichaId(),
                            ((AccionSacarFicha) leido).getFichaId(), "fichaId");
                }
            }
            lanza(IOException.class, () -> SerializadorComandos.desdeBytes(new byte[] { 99 }),
                    "Tipo desconocido debe lanzar IOException");
            lanza(IllegalArgumentException.class, () -> new AccionTirar(4),
                    "jugadorId fuera de rango");
            lanza(IllegalArgumentException.class, () -> new AccionMoverFicha(0, 0, 0),
                    "movimiento no positivo");
        });

        caso("despachador valida turno, fase y acciones legales", () -> {
            DespachadorLocal d = despachador(5, 3);
            afirmar(d.getGanadorId() == -1, "Sin ganador al inicio");
            afirmar(!d.puedePasarTurno(), "No hay pase manual antes de tirar");

            ResultadoComando r = d.despachar(new AccionTirar(1));
            afirmar(!r.isExito(), "Jugador equivocado no puede tirar");
            afirmar(d.getFase() == FaseTurno.ESPERANDO_TIRADA, "La fase no cambia con error");

            r = d.despachar(new AccionMoverFicha(0, 0, 3));
            afirmar(!r.isExito(), "No se puede mover antes de tirar");
            r = d.despachar(new AccionPasarTurno(0));
            afirmar(!r.isExito(), "No se puede pasar antes de tirar");

            r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "J1 tira: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.TIRADA), "Evento TIRADA");
            igual(FaseTurno.ESPERANDO_MOVIMIENTO, d.getFase(), "Fase tras tirada con 5");
            igual(5, d.getUltimaTirada().getDado1(), "dado 1");
            igual(3, d.getUltimaTirada().getDado2(), "dado 2");

            r = d.despachar(new AccionTirar(0));
            afirmar(!r.isExito(), "No se puede tirar dos veces en la misma fase");
            r = d.despachar(new AccionPasarTurno(0));
            afirmar(!r.isExito(), "No se puede pasar con movimientos legales");
            r = d.despachar(new AccionMoverFicha(0, 0, 99));
            afirmar(!r.isExito(), "Movimiento inexistente rechazado");

            r = d.despachar(new AccionSacarFicha(0, 0));
            afirmar(r.isExito(), "Sacar ficha 0 con el 5: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.SALIDA), "Evento SALIDA");
            Ficha f0 = d.getJugador(0).getFicha(0);
            igual(EstadoFicha.EN_TABLERO, f0.getEstado(), "Ficha 0 en tablero");
            igual(0, f0.getProgreso(), "Ficha 0 en inicio");
            afirmar(!contieneValor(d.getPiscina().getValores(), 5), "El 5 se consumio");
            afirmar(contieneValor(d.getPiscina().getValores(), 3), "Queda el dado 3");
            igual(FaseTurno.ESPERANDO_MOVIMIENTO, d.getFase(), "Fase aun de movimientos");

            r = d.despachar(new AccionMoverFicha(0, 0, 3));
            afirmar(r.isExito(), "Mover ficha 0 con el 3: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.MOVIMIENTO), "Evento MOVIMIENTO");
            afirmar(contieneEvento(r, EventoPartida.Tipo.PASO_TURNO), "Evento PASO_TURNO");
            igual(3, f0.getProgreso(), "Ficha 0 avanzo 3");
            igual(FaseTurno.ESPERANDO_TIRADA, d.getFase(), "Turno pasa");
            igual(1, d.getJugadorActualId(), "Turno de J2 (Azul)");

            r = d.despachar(new AccionSacarFicha(0, 1));
            afirmar(!r.isExito(), "J1 ya no puede actuar: es turno de J2");
        });

        caso("captura y bonus +10 mediante comandos", () -> {
            DespachadorLocal d = despachador(3, 4);
            colocar(d, ROJO, 0, 10);
            colocar(d, ROJO, 1, 20);
            colocarEnAnillo(d, AZUL, 0, 18);

            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tirar 3,4");
            r = d.despachar(new AccionMoverFicha(0, 0, 3));
            afirmar(r.isExito(), "Mover ficha 0 con 3 y capturar: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.MOVIMIENTO), "Evento MOVIMIENTO");
            afirmar(contieneEvento(r, EventoPartida.Tipo.CAPTURA), "Evento CAPTURA");
            afirmar(d.getJugador(1).getFicha(0).estaEnCasa(), "Victima azul en casa");
            igual(13, d.getJugador(0).getFicha(0).getProgreso(), "Capturadora en 13");

            r = d.despachar(new AccionMoverFicha(0, 0, 10));
            afirmar(!r.isExito(), "La ficha capturadora queda inmovilizada: no puede usar su +10");
            r = d.despachar(new AccionMoverFicha(0, 0, 4));
            afirmar(!r.isExito(), "La capturadora inmovilizada tampoco puede mover el dado 4");
            r = d.despachar(new AccionMoverFicha(0, 1, 10));
            afirmar(r.isExito(), "La otra ficha usa el +10: " + r.getError());
            igual(30, d.getJugador(0).getFicha(1).getProgreso(), "f1 en 30");
            r = d.despachar(new AccionMoverFicha(0, 1, 4));
            afirmar(r.isExito(), "La otra ficha usa el dado 4: " + r.getError());
            igual(34, d.getJugador(0).getFicha(1).getProgreso(), "f1 en 34");
            igual(13, d.getJugador(0).getFicha(0).getProgreso(), "La capturadora no se movio mas");
            igual(1, d.getJugadorActualId(), "Turno de J2");
        });

        caso("pase manual: solo aparece sin movimientos legales", () -> {
            DespachadorLocal d = despachador(2, 3); // sin 5, todas en casa
            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tirar 2,3");
            afirmar(contieneEvento(r, EventoPartida.Tipo.SIN_MOVIMIENTOS),
                    "Evento SIN_MOVIMIENTOS");
            igual(FaseTurno.ESPERANDO_PASO_MANUAL, d.getFase(), "Fase de pase manual");
            afirmar(d.puedePasarTurno(), "Pase manual habilitado");
            r = d.despachar(new AccionMoverFicha(0, 0, 2));
            afirmar(!r.isExito(), "No hay movimientos que ejecutar");
            r = d.despachar(new AccionSacarFicha(0, 0));
            afirmar(!r.isExito(), "No se puede sacar sin 5");
            r = d.despachar(new AccionPasarTurno(1));
            afirmar(!r.isExito(), "Solo el jugador actual puede pasar");
            r = d.despachar(new AccionPasarTurno(0));
            afirmar(r.isExito(), "Pasar turno manual: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.PASO_TURNO), "Evento PASO_TURNO");
            igual(1, d.getJugadorActualId(), "Turno de J2");
            igual(FaseTurno.ESPERANDO_TIRADA, d.getFase(), "Listo para tirar");
        });

        caso("tercer doble consecutivo: evento TERCER_DOBLE y ficha a casa", () -> {
            DespachadorLocal d = despachador(2, 2, 3, 3, 4, 4);
            colocar(d, ROJO, 0, 30);
            colocar(d, ROJO, 1, 10);

            afirmar(d.despachar(new AccionTirar(0)).isExito(), "Primer doble");
            afirmar(d.despachar(new AccionMoverFicha(0, 0, 2)).isExito(), "Mover 2 (a)");
            afirmar(d.despachar(new AccionMoverFicha(0, 0, 2)).isExito(), "Mover 2 (b)");
            igual(34, d.getJugador(0).getFicha(0).getProgreso(), "f0 en 34");
            igual(FaseTurno.ESPERANDO_TIRADA, d.getFase(), "Doble deja tirar de nuevo");
            igual(0, d.getJugadorActualId(), "Sigue J1");

            afirmar(d.despachar(new AccionTirar(0)).isExito(), "Segundo doble");
            afirmar(d.despachar(new AccionMoverFicha(0, 0, 3)).isExito(), "Mover 3 (a)");
            afirmar(d.despachar(new AccionMoverFicha(0, 0, 3)).isExito(), "Mover 3 (b)");
            igual(40, d.getJugador(0).getFicha(0).getProgreso(), "f0 en 40");

            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tercer doble (4,4)");
            afirmar(contieneEvento(r, EventoPartida.Tipo.TERCER_DOBLE), "Evento TERCER_DOBLE");
            afirmar(d.getJugador(0).getFicha(0).estaEnCasa(), "f0 (mas adelantada) vuelve a casa");
            igual(EstadoFicha.EN_TABLERO, d.getJugador(0).getFicha(1).getEstado(), "f1 no se mueve");
            igual(1, d.getJugadorActualId(), "Pasa turno a J2");
            igual(0, d.getDoblesConsecutivos(), "Racha reiniciada");
        });

        caso("dobles sin fichas fuera: REPITE_TIRADA hasta el 3er doble, que pasa turno", () -> {
            DespachadorLocal d = despachador(2, 2, 4, 4, 6, 6);
            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Primer doble sin fichas fuera");
            afirmar(contieneEvento(r, EventoPartida.Tipo.REPITE_TIRADA), "Evento REPITE_TIRADA (1er doble)");
            afirmar(!contieneEvento(r, EventoPartida.Tipo.SIN_MOVIMIENTOS), "Sin evento de pase manual");
            igual(FaseTurno.ESPERANDO_TIRADA, d.getFase(), "Vuelve a tirar");
            igual(0, d.getJugadorActualId(), "Sigue J1");
            afirmar(!d.puedePasarTurno(), "Sin boton Pasar turno");

            r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Segundo doble sin fichas fuera");
            afirmar(contieneEvento(r, EventoPartida.Tipo.REPITE_TIRADA), "Evento REPITE_TIRADA (2o doble)");
            igual(2, d.getDoblesConsecutivos(), "Racha = 2");

            r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tercer doble sin fichas fuera");
            afirmar(contieneEvento(r, EventoPartida.Tipo.TERCER_DOBLE), "Evento TERCER_DOBLE");
            igual(1, d.getJugadorActualId(), "Pasa turno a J2 sin devolver fichas");
            igual(4, d.getTablero().getCasa(ROJO).cantidadFichas(), "Las 4 rojas siguen en casa");
            igual(0, d.getDoblesConsecutivos(), "Racha reiniciada");
        });

        caso("deshacer y combinado mediante comandos (con ids de piscina)", () -> {
            DespachadorLocal d = despachador(3, 6);
            colocar(d, ROJO, 0, 10);
            colocar(d, ROJO, 1, 20);
            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tirar 3,6: " + r.getError());
            afirmar(!d.puedeDeshacer(), "Sin historial tras la tirada");
            r = d.despachar(new AccionDeshacer(1));
            afirmar(!r.isExito(), "Otro jugador no puede deshacer");
            r = d.despachar(new AccionDeshacer(0));
            afirmar(!r.isExito(), "Sin movimientos propios que deshacer aun");

            // Movimiento parcial deshacible (queda el otro dado en la piscina).
            r = d.despachar(new AccionMoverFicha(0, 0, 3));
            afirmar(r.isExito(), "Mover ficha 0 con el 3: " + r.getError());
            igual(13, d.getJugador(0).getFicha(0).getProgreso(), "f0 en 13");
            afirmar(d.puedeDeshacer(), "El movimiento parcial es deshacible");

            r = d.despachar(new AccionDeshacer(0));
            afirmar(r.isExito(), "Deshacer el movimiento parcial: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.DESHACER), "Evento DESHACER");
            igual(10, d.getJugador(0).getFicha(0).getProgreso(), "f0 vuelve a su origen");
            igual(2, d.getPiscina().tamano(), "Piscina restaurada");
            igual(FaseTurno.ESPERANDO_MOVIMIENTO, d.getFase(), "Sigue la tirada");

            // Combinado 9 en una sola ficha, identificando las entradas consumidas.
            java.util.List<Integer> ids = new java.util.ArrayList<Integer>();
            for (parchis.modelo.PiscinaMovimientos.Entrada e : d.getPiscina().getEntradas()) {
                ids.add(Integer.valueOf(e.getId()));
            }
            igual(2, ids.size(), "Dos entradas de dados en la piscina");
            r = d.despachar(new AccionMoverFicha(0, 0, 9, ids));
            afirmar(r.isExito(), "Combinado 9 con ids: " + r.getError());
            igual(19, d.getJugador(0).getFicha(0).getProgreso(), "f0 movio el combinado 9");
            igual(FaseTurno.ESPERANDO_TIRADA, d.getFase(), "Al agotar la piscina termina la resolucion");
            afirmar(!d.puedeDeshacer(), "Sin deshacer tras terminar la tirada");
        });

        caso("coronacion y victoria mediante comandos; partida bloqueada despues", () -> {
            DespachadorLocal d = despachador(3, 1);
            coronarDirecto(d, ROJO, 0);
            coronarDirecto(d, ROJO, 1);
            coronarDirecto(d, ROJO, 2);
            colocar(d, ROJO, 3, 68); // ultima ficha en el pasillo: dado unico 3 corona exacto

            ResultadoComando r = d.despachar(new AccionTirar(0));
            afirmar(r.isExito(), "Tirar dado unico 3");
            r = d.despachar(new AccionMoverFicha(0, 3, 3));
            afirmar(r.isExito(), "Coronar con el dado unico: " + r.getError());
            afirmar(contieneEvento(r, EventoPartida.Tipo.CORONACION), "Evento CORONACION");
            afirmar(contieneEvento(r, EventoPartida.Tipo.VICTORIA), "Evento VICTORIA");
            afirmar(d.isTerminada(), "Partida terminada");
            igual(0, d.getGanadorId(), "Ganador J1");
            igual(4, d.getJugador(0).getFichasCoronadas().size(), "4 fichas coronadas");

            r = d.despachar(new AccionTirar(1));
            afirmar(!r.isExito(), "No se puede tirar con partida terminada");
            r = d.despachar(new AccionPasarTurno(1));
            afirmar(!r.isExito(), "No se puede pasar con partida terminada");
        });

        System.out.println();
        System.out.println("Resultado: " + (total - fallos) + "/" + total
                + " pruebas superadas, " + fallos + " fallidas.");
        if (fallos > 0) {
            for (String error : errores) {
                System.out.println("  - " + error);
            }
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // Infraestructura
    // ------------------------------------------------------------------

    private static void caso(String nombre, Caso caso) {
        total++;
        try {
            caso.ejecutar();
            System.out.println("[OK]    " + nombre);
        } catch (Throwable t) {
            fallos++;
            System.out.println("[FALLO] " + nombre + " -> " + t);
            errores.add(nombre + ": " + t);
            t.printStackTrace(System.out);
        }
    }

    private static void afirmar(boolean condicion, String mensaje) {
        if (!condicion) {
            throw new AssertionError(mensaje);
        }
    }

    private static void igual(int esperado, int real, String mensaje) {
        if (esperado != real) {
            throw new AssertionError(mensaje + " (esperado " + esperado + ", real " + real + ")");
        }
    }

    private static void igual(Object esperado, Object real, String mensaje) {
        if (esperado == null ? real != null : !esperado.equals(real)) {
            throw new AssertionError(mensaje + " (esperado " + esperado + ", real " + real + ")");
        }
    }

    private static void lanza(Class<? extends Throwable> tipo, Accion accion, String mensaje) {
        try {
            accion.ejecutar();
        } catch (Throwable t) {
            if (tipo.isInstance(t)) {
                return;
            }
            throw new AssertionError(mensaje + " (excepcion inesperada: " + t + ")");
        }
        throw new AssertionError(mensaje + " (no se lanzo " + tipo.getSimpleName() + ")");
    }

    private static boolean contieneEvento(ResultadoComando r, EventoPartida.Tipo tipo) {
        for (EventoPartida e : r.getEventos()) {
            if (e.getTipo() == tipo) {
                return true;
            }
        }
        return false;
    }

    private static boolean contieneValor(List<Integer> valores, int valor) {
        for (Integer v : valores) {
            if (v.intValue() == valor) {
                return true;
            }
        }
        return false;
    }

    private static final class RandomFijo extends Random {
        private static final long serialVersionUID = 1L;
        private final int[] valores;
        private int posicion;

        RandomFijo(int... valores) {
            this.valores = valores.clone();
        }

        @Override
        public int nextInt(int bound) {
            if (bound != Reglas.CARAS_DADO) {
                throw new IllegalArgumentException("Solo se espera nextInt(6)");
            }
            if (posicion >= valores.length) {
                throw new IllegalStateException("Sin mas valores de dados programados");
            }
            int valor = valores[posicion++];
            if (valor < 1 || valor > Reglas.CARAS_DADO) {
                throw new IllegalArgumentException("Valor de dado invalido: " + valor);
            }
            return valor - 1;
        }
    }

    private static DespachadorLocal despachador(int... tiradas) {
        return new DespachadorLocal(new GestorPartida(new Dados(new RandomFijo(tiradas))));
    }

    // ------------------------------------------------------------------
    // Montaje directo de escenarios (modelo)
    // ------------------------------------------------------------------

    private static void colocar(DespachadorLocal d, ColorJugador color, int fichaId, int progreso) {
        Tablero t = d.getTablero();
        Ficha f = d.getJugador(color.ordinal()).getFicha(fichaId);
        if (f.getCasilla() != null) {
            f.getCasilla().retirarFicha(f);
        }
        if (f.estaEnCasa()) {
            t.getCasa(color).retirarFicha(f);
        }
        if (f.estaCoronada()) {
            t.getZonaCentral().retirarFicha(f);
        }
        Casilla destino = t.getCasillaPorProgreso(color, progreso);
        f.colocarEnCasilla(destino, progreso);
        destino.agregarFicha(f);
    }

    private static void colocarEnAnillo(DespachadorLocal d, ColorJugador color, int fichaId, int indiceAnillo) {
        int progreso = d.getTablero().progresoEnAnillo(color, indiceAnillo);
        colocar(d, color, fichaId, progreso);
    }

    private static void coronarDirecto(DespachadorLocal d, ColorJugador color, int fichaId) {
        Tablero t = d.getTablero();
        Ficha f = d.getJugador(color.ordinal()).getFicha(fichaId);
        if (f.getCasilla() != null) {
            f.getCasilla().retirarFicha(f);
        }
        if (f.estaEnCasa()) {
            t.getCasa(color).retirarFicha(f);
        }
        if (f.estaCoronada()) {
            t.getZonaCentral().retirarFicha(f);
        }
        f.coronar();
        t.getZonaCentral().agregarFicha(f);
    }
}
