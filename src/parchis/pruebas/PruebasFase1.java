package parchis.pruebas;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import parchis.controlador.Dados;
import parchis.controlador.FaseTurno;
import parchis.controlador.GestorPartida;
import parchis.controlador.Movimiento;
import parchis.modelo.Casa;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.EstadoFicha;
import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;

/**
 * Pruebas unitarias de la Fase 1 (logica pura). Se ejecutan con:
 *   java -cp build parchis.pruebas.PruebasFase1
 */
public class PruebasFase1 {

    private static final ColorJugador ROJO = ColorJugador.ROJO;
    private static final ColorJugador AZUL = ColorJugador.AZUL;
    private static final ColorJugador AMARILLO = ColorJugador.AMARILLO;
    private static final ColorJugador VERDE = ColorJugador.VERDE;

    private interface Caso {
        void ejecutar();
    }

    private static int total = 0;
    private static int fallos = 0;
    private static final List<String> errores = new ArrayList<String>();

    public static void main(String[] args) {
        System.out.println("=== Pruebas Fase 1 - Parchis cubano ===");

        caso("5 natural simple: sacar ficha con el 5 y mover con el otro dado", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 4);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                Ficha f2 = rojo.getFicha(2);
                colocar(g, ROJO, 0, 20);
                colocar(g, ROJO, 1, 30);

                g.tirarDados();
                igual(FaseTurno.ESPERANDO_MOVIMIENTO, g.getFase(), "Fase tras tirada con movimientos");
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(haySalida(ms, f2), "Debe poder sacar ficha de casa con el 5 natural");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 5), "La ficha en tablero puede mover 5");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4), "La ficha en tablero puede mover 4");

                g.ejecutarMovimiento(buscar(ms, f2, Movimiento.Tipo.SALIDA, 0));
                igual(EstadoFicha.EN_TABLERO, f2.getEstado(), "La ficha sacada esta en tablero");
                igual(0, f2.getProgreso(), "La ficha sacada queda en la casilla de inicio");
                igual(1, g.getTablero().getInicio(ROJO).cantidadFichas(), "Inicio con la ficha sacada");
                igual(1, g.getTablero().getCasa(ROJO).cantidadFichas(), "Casa roja con 1 ficha");

                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4), "La ficha 0 puede usar el 4");
                afirmar(hayMovimiento(ms, f2, Movimiento.Tipo.MOVER, 4), "La ficha 2 puede usar el 4");
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 4));

                igual(24, f0.getProgreso(), "Ficha 0 avanzo de 20 a 24");
                igual(30, f1.getProgreso(), "Ficha 1 no se movio");
                igual(0, f2.getProgreso(), "Ficha 2 permanece en inicio");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Fase esperando tirada del siguiente jugador");
                igual(AZUL, g.getColorActual(), "Pasa el turno a AZUL");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia al terminar la resolucion");
            }
        });

        caso("sin 5 natural y todas en casa: sin movimientos y Pasar turno manual", new Caso() {
            public void ejecutar() {
                final GestorPartida g = partida(2, 3);
                g.tirarDados();
                igual(FaseTurno.ESPERANDO_PASO_MANUAL, g.getFase(), "No debe pasar turno automaticamente");
                igual(ROJO, g.getColorActual(), "Sigue siendo turno de ROJO");
                afirmar(g.puedePasarTurno(), "El boton Pasar turno esta disponible");
                afirmar(g.obtenerMovimientosLegales().isEmpty(), "No hay movimientos legales");
                lanza(IllegalStateException.class, new Runnable() {
                    public void run() {
                        g.tirarDados();
                    }
                }, "No se puede tirar de nuevo sin resolver el turno");
                g.pasarTurno();
                igual(AZUL, g.getColorActual(), "Tras Pasar turno pasa a AZUL");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Listo para tirar");
                afirmar(!g.puedePasarTurno(), "Tras pasar turno el boton se deshabilita");
                afirmar(g.getPiscina().estaVacia(), "Piscina limpia tras pasar turno");
            }
        });

        caso("doble 5: sacar hasta 2 fichas y volver a tirar", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 5, 2, 3);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);

                g.tirarDados();
                afirmar(g.getUltimaTirada().esDobleCinco(), "La tirada es doble 5");
                igual(1, g.getDoblesConsecutivos(), "Racha de dobles = 1");
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                int salidas = 0;
                for (Movimiento m : ms) {
                    if (m.getTipo() == Movimiento.Tipo.SALIDA) {
                        salidas++;
                    }
                }
                igual(8, salidas, "4 fichas x 2 cincos: 8 salidas legales");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10),
                        "Sin fichas en tablero no hay movimiento combinado 10");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.SALIDA, 0));
                igual(1, rojo.getFichasEnTablero().size(), "Una ficha en tablero");
                ms = g.obtenerMovimientosLegales();
                afirmar(haySalida(ms, f1), "Con el segundo 5 puede sacar otra ficha");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 5),
                        "O puede mover la ficha unica 5 pasos");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.SALIDA, 0));

                igual(2, rojo.getFichasEnTablero().size(), "Dos fichas en tablero");
                igual(0, f0.getProgreso(), "Ficha 0 en inicio");
                igual(0, f1.getProgreso(), "Ficha 1 en inicio");
                afirmar(g.getPiscina().estaVacia(), "No se pueden sacar mas de 2 con doble 5");
                igual(ROJO, g.getColorActual(), "Doble: vuelve a tirar el mismo jugador");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Fase de tirada para ROJO");
                igual(1, g.getDoblesConsecutivos(), "Se conserva la racha de dobles");

                g.tirarDados(); // 2 y 3
                igual(0, g.getDoblesConsecutivos(), "Tirada no doble reinicia la racha");
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 2), "Ficha 0 puede mover 2");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3), "Ficha 0 puede mover 3");
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 3));
                igual(2, f0.getProgreso(), "Ficha 0 avanzo 2");
                igual(3, f1.getProgreso(), "Ficha 1 avanzo 3");
                igual(AZUL, g.getColorActual(), "Tras la tirada no doble pasa el turno");
            }
        });

        caso("movimiento compuesto: 3 y 6 usados en dos fichas", new Caso() {
            public void ejecutar() {
                final GestorPartida g = partida(3, 6);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 5);
                colocar(g, ROJO, 1, 10);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3), "Ficha 0 puede mover 3");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 6), "Ficha 0 puede mover 6");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 3), "Ficha 1 puede mover 3");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 6), "Ficha 1 puede mover 6");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 9),
                        "Con varias fichas tambien puede combinarse 3+6=9 en una sola ficha");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 9),
                        "La otra ficha tambien puede mover el combinado 9");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                igual(8, f0.getProgreso(), "Ficha 0 movio 3");
                // La piscina es obligatoria mientras queden movimientos legales.
                lanza(IllegalStateException.class, new Runnable() {
                    public void run() {
                        g.pasarTurno();
                    }
                }, "No se puede pasar turno con movimientos legales pendientes");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 6));
                igual(16, f1.getProgreso(), "Ficha 1 movio 6");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia");
            }
        });

        caso("captura con +10 usado por otra ficha distinta a la que capturo", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                Ficha victima = azul.getFicha(0);
                colocar(g, ROJO, 0, 10);
                colocar(g, ROJO, 1, 20);
                colocarEnAnillo(g, AZUL, 0, 18); // destino de f0 + 3

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));

                afirmar(victima.estaEnCasa(), "La ficha azul fue capturada y vuelve a casa");
                igual(4, g.getTablero().getCasa(AZUL).cantidadFichas(), "Casa azul con 4 fichas");
                igual(13, f0.getProgreso(), "Ficha capturadora en el destino");
                afirmar(contieneValor(g.getPiscina(), 10), "Bonus +10 en la piscina");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus de captura");
                igual(10, bonus[1], "Valor del bonus = 10");

                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 10),
                        "La otra ficha puede usar los +10");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10),
                        "La ficha que capturo queda inmovilizada: no puede usar su +10");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "La ficha que capturo tampoco puede mover el dado 4 restante");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 4),
                        "La otra ficha puede usar el dado 4");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 14),
                        "La otra ficha puede combinar 4+10=14 en un solo movimiento");

                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 10));
                igual(30, f1.getProgreso(), "La otra ficha uso los +10");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 4));
                igual(34, f1.getProgreso(), "La otra ficha uso el dado 4");
                igual(13, f0.getProgreso(), "La capturadora no se movio mas");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia");
            }
        });

        caso("captura sin ficha valida para +10: el bonus se descarta", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 10);
                colocar(g, ROJO, 1, 66); // a 5 pasos de la meta: +10 se pasaria
                colocarEnAnillo(g, AZUL, 0, 18);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));

                afirmar(azul.getFicha(0).estaEnCasa(), "Captura realizada");
                afirmar(!contieneValor(g.getPiscina(), 3), "El dado 3 se consumio en la captura");
                // La piscina debe tener solo el dado 4; el +10 se descarto.
                igual(1, g.getPiscina().tamano(), "Solo queda una entrada en la piscina");
                igual(4, (int) g.getPiscina().getValores().get(0), "La entrada restante es el dado 4");
                ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10), "Sin +10 para f0 (inmovilizada)");
                afirmar(!hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 10), "Sin +10 valido para f1");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 4));
                igual(70, f1.getProgreso(), "La otra ficha uso el dado 4");
                igual(13, f0.getProgreso(), "La capturadora no se movio mas");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("captura con unica ficha: movimiento combinado y +10 en ella misma", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 6);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 5); // unica ficha roja en tablero
                colocarEnAnillo(g, AZUL, 0, 19); // destino de 5 + (3+6) = progreso 14 (anillo 19)

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo debe ofrecerse el movimiento combinado 3+6=9");
                igual(Movimiento.Tipo.MOVER, ms.get(0).getTipo(), "Tipo MOVER");
                igual(9, ms.get(0).getValor(), "Valor combinado 9");
                igual(2, ms.get(0).getEntradas().size(), "Consume los dos dados");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3), "No puede partir la tirada (3)");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 6), "No puede partir la tirada (6)");

                g.ejecutarMovimiento(ms.get(0));
                afirmar(azul.getFicha(0).estaEnCasa(), "Capturo con los 9 pasos");
                igual(14, f0.getProgreso(), "Ficha unica en el destino de la captura");
                afirmar(contieneValor(g.getPiscina(), 10), "El +10 no se descarta: la unica ficha puede usarlo");

                ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo queda el movimiento de +10");
                igual(10, ms.get(0).getValor(), "Movimiento de 10 pasos");
                g.ejecutarMovimiento(ms.get(0));
                igual(24, f0.getProgreso(), "La misma ficha uso los +10");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia");
            }
        });

        caso("cadena de bonus: el +10 de una captura pasa a la otra ficha y alterna", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 10);
                colocar(g, ROJO, 1, 22);
                colocarEnAnillo(g, AZUL, 0, 18); // f0 + 3 captura (progreso 13)
                colocarEnAnillo(g, AZUL, 1, 37); // f1 + 10 captura (progreso 32)

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 10), "f1 usa el primer +10");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10), "f0 no puede usar su propio +10");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 10));

                afirmar(azul.getFicha(0).estaEnCasa() && azul.getFicha(1).estaEnCasa(),
                        "Ambas fichas azules capturadas");
                igual(32, f1.getProgreso(), "f1 capturo al llegar a 32");
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10),
                        "El nuevo +10 (de f1) lo usa f0");
                afirmar(!hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 10),
                        "f1 no puede usar el +10 que ella misma genero");
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 10));
                igual(23, f0.getProgreso(), "f0 uso el +10 de f1");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 4));
                igual(27, f0.getProgreso(), "f0 uso el dado 4");
                igual(4, g.getTablero().getCasa(AZUL).cantidadFichas(), "Casa azul completa");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("coronacion con +20 usado por otra ficha", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 3);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 69); // a 2 pasos de la zona central
                colocar(g, ROJO, 1, 20);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 2), "f0 puede coronar con el 2");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3),
                        "Conteo exacto: no se puede pasar de la meta");
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));

                afirmar(f0.estaCoronada(), "f0 coronada");
                igual(71, f0.getProgreso(), "Progreso de coronacion = 71");
                afirmar(f0.getCasilla() == null, "Ficha coronada sin casilla");
                igual(1, g.getTablero().getZonaCentral().contarFichasDe(ROJO), "Zona central con 1 roja");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus de coronacion en la piscina");
                igual(20, bonus[1], "Valor +20");

                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 20), "La otra ficha puede usar +20");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 20), "La coronada no se mueve");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 20));
                igual(40, f1.getProgreso(), "f1 uso los +20");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 3));
                igual(43, f1.getProgreso(), "f1 uso el dado 3");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia");
            }
        });

        caso("coronacion con unica ficha: los +20 se descartan", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 2);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 68); // unica ficha en el pasillo: tira un solo dado (3) y corona exacto

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo el movimiento con el dado unico");
                igual(3, ms.get(0).getValor(), "Valor 3 exacto hasta la meta");
                g.ejecutarMovimiento(ms.get(0));

                afirmar(f0.estaCoronada(), "f0 coronada");
                igual(1, g.getTablero().getZonaCentral().contarFichasDe(ROJO), "Una roja en zona central");
                afirmar(g.getPiscina().estaVacia(), "Los +20 se descartan (ya esta en meta)");
                igual(0, contarBonuses(g.getPiscina())[0], "Sin bonus en piscina");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Fase de tirada para AZUL");
            }
        });

        caso("coronacion con +20 sin ficha valida: el bonus se descarta", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 3);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 69);
                colocar(g, ROJO, 1, 66); // +20 se pasaria de la meta

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));

                afirmar(f0.estaCoronada(), "f0 coronada");
                igual(0, contarBonuses(g.getPiscina())[0], "El +20 sin ficha valida se descarta");
                igual(1, g.getPiscina().tamano(), "Solo queda el dado 3");
                ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 20), "f1 no puede usar +20");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 3));
                igual(69, f1.getProgreso(), "f1 avanzo 3");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("coronacion con bonus: la otra ficha puede combinar dado+20 en una sola sugerencia", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 4);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 69); // a 2 pasos de coronar
                colocar(g, ROJO, 1, 20);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));
                afirmar(f0.estaCoronada(), "f0 corono y dejo el +20 en la piscina");
                igual(2, g.getPiscina().tamano(), "Quedan el dado 4 y el bonus +20");

                // Ahora f1 es la unica ficha en juego: debe mostrar 4, 20 y el combinado 24.
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 4), "Sugerencia del dado suelto 4");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 20), "Sugerencia del bonus suelto 20");
                Movimiento combinado = buscar(ms, f1, Movimiento.Tipo.MOVER, 24);
                igual(2, combinado.getEntradas().size(), "El combinado 24 consume dado y bonus a la vez");

                g.ejecutarMovimiento(combinado);
                igual(44, f1.getProgreso(), "La otra ficha camino los 24 de una vez");
                afirmar(g.getPiscina().estaVacia(), "Piscina agotada tras el combinado");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("3 dobles consecutivos: ficha mas adelantada vuelve a casa y pasa turno", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 2, 3, 3, 4, 4);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 30);
                colocar(g, ROJO, 1, 10);

                // Primer doble (2,2)
                g.tirarDados();
                igual(1, g.getDoblesConsecutivos(), "Primer doble");
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));
                igual(34, f0.getProgreso(), "f0 uso el primer doble 2+2");
                igual(ROJO, g.getColorActual(), "Doble: repite ROJO");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "ROJO debe volver a tirar");

                // Segundo doble (3,3)
                g.tirarDados();
                igual(2, g.getDoblesConsecutivos(), "Segundo doble consecutivo");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                igual(40, f0.getProgreso(), "f0 uso el segundo doble 3+3");
                igual(ROJO, g.getColorActual(), "Doble: repite ROJO");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "ROJO debe volver a tirar");

                // Tercer doble (4,4): penalizacion inmediata, sin mover
                g.tirarDados();
                igual(0, g.getDoblesConsecutivos(), "Racha reiniciada tras el castigo");
                afirmar(f0.estaEnCasa(), "La ficha mas adelantada (f0, progreso 40) vuelve a casa");
                igual(EstadoFicha.EN_TABLERO, f1.getEstado(), "f1 no se mueve en el 3er doble");
                igual(10, f1.getProgreso(), "f1 conserva su progreso");
                igual(3, g.getTablero().getCasa(ROJO).cantidadFichas(), "Casa roja recupera f0");
                igual(AZUL, g.getColorActual(), "Se pasa turno sin mover");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "AZUL debe tirar");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia tras el castigo");
            }
        });

        caso("barrera en gris: bloquea paso y destino para cualquier ficha", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 4);
                colocar(g, ROJO, 1, 20);
                colocarEnAnillo(g, AZUL, 0, 12); // dos azules en gris (anillo 12, progreso rojo 7)
                colocarEnAnillo(g, AZUL, 1, 12);
                afirmar(Reglas.hayBarrera(g.getTablero().getCasillaAnillo(12)), "Hay barrera en gris (anillo 12)");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3),
                        "No puede aterrizar sobre la barrera (4+3=7)");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "No puede cruzar la barrera (4+4=8 pasa por 7)");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 3), "La otra ficha si puede mover");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 3));
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 4));
                igual(4, f0.getProgreso(), "f0 no se movio");
                igual(27, f1.getProgreso(), "f1 movio 3 y 4");
                igual(2, g.getTablero().getCasillaAnillo(12).cantidadFichas(), "Barrera intacta");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("barrera propia en gris: bloquea a la tercera ficha pero sus integrantes pueden salir", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                Ficha f2 = rojo.getFicha(2);
                colocar(g, ROJO, 0, 4);
                colocar(g, ROJO, 1, 7); // dos rojas en gris (anillo 12, progreso 7)
                colocar(g, ROJO, 2, 7);
                afirmar(Reglas.formanBarrera(g.getTablero().getCasillaAnillo(12), ROJO), "Barrera propia");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3),
                        "La tercera ficha propia no puede aterrizar en la barrera (4+3=7)");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "La tercera ficha propia no puede cruzar su barrera (4+4=8 pasa por 7)");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 3),
                        "Una ficha de la barrera puede salir para liberarla");
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 3));
                igual(10, f1.getProgreso(), "f1 salio de la barrera (7+3)");
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "Liberada la barrera, f0 ya puede pasar");
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 4));
                igual(8, f0.getProgreso(), "f0 paso por el gris ya liberado");
                igual(1, g.getTablero().getCasillaAnillo(12).cantidadFichas(), "Queda 1 roja en el gris (anillo 12)");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("barrera en casilla de inicio (color): impide salir con 5", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 2);
                colocarEnAnillo(g, AZUL, 0, 5); // dos azules en el inicio de ROJO
                colocarEnAnillo(g, AZUL, 1, 5);
                afirmar(Reglas.hayBarrera(g.getTablero().getInicio(ROJO)),
                        "El inicio rojo tiene barrera azul");

                g.tirarDados();
                igual(FaseTurno.ESPERANDO_PASO_MANUAL, g.getFase(),
                        "Sin salidas legales por la barrera: pase manual");
                afirmar(g.obtenerMovimientosLegales().isEmpty(), "No hay movimientos legales");
                afirmar(g.puedePasarTurno(), "Boton Pasar turno disponible por la barrera");
                g.pasarTurno();
                igual(AZUL, g.getColorActual(), "Pasa el turno a AZUL");
            }
        });

        caso("movimiento compuesto de ficha unica no puede cruzar una barrera", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Ficha f0 = g.getJugador(ROJO).getFicha(0);
                colocar(g, ROJO, 0, 4); // unica ficha roja en tablero
                colocarEnAnillo(g, AZUL, 0, 12); // barrera azul en gris (anillo 12)
                colocarEnAnillo(g, AZUL, 1, 12);

                g.tirarDados(); // 3+4=7: de 4 a 11 cruzando el 7
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(ms.isEmpty(), "El movimiento combinado que cruza barrera es ilegal");
                igual(4, f0.getProgreso(), "La ficha no se movio");
                igual(FaseTurno.ESPERANDO_PASO_MANUAL, g.getFase(), "Pase manual al no haber movimientos");
                afirmar(g.puedePasarTurno(), "Boton Pasar turno disponible");
            }
        });

        caso("blanca con 2 fichas: se puede cruzar pero nunca detenerse (maximo 2)", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 5);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 1);
                colocar(g, ROJO, 1, 40);
                colocarEnAnillo(g, AZUL, 0, 8); // dos azules en blanca (progreso rojo 3, anillo 8)
                colocarEnAnillo(g, AZUL, 1, 8);
                afirmar(!Reglas.hayBarrera(g.getTablero().getCasillaAnillo(8)),
                        "Dos fichas iguales en blanca NO forman barrera (regla por defecto)");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 2),
                        "Nunca detenerse sobre una casilla con 2 fichas (no se come a ambas)");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 5),
                        "Si puede cruzar por encima de la pareja en blanca sin bloqueo");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 7),
                        "Y tambien con el combinado 2+5");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 5));
                igual(6, f0.getProgreso(), "Cruzo la pareja y aterrizo mas alla");
                afirmar(azul.getFicha(0).estaEnTablero() && azul.getFicha(1).estaEnTablero(),
                        "Las dos azules siguen en su casilla (nadie se las comio)");
                igual(2, g.getTablero().getCasillaAnillo(8).cantidadFichas(), "La blanca conserva sus 2 fichas");

                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 2));
                igual(42, f1.getProgreso(), "La otra ficha uso el dado 2 restante");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("variante puentes en todas las casillas: la blanca con 2 tampoco se cruza", new Caso() {
            public void ejecutar() {
                Reglas.setPuentesEnTodas(true);
                try {
                    GestorPartida g = partida(2, 5);
                    Ficha f0 = g.getJugador(ROJO).getFicha(0);
                    colocar(g, ROJO, 0, 1);
                    colocar(g, ROJO, 1, 40);
                    colocarEnAnillo(g, AZUL, 0, 8);
                    colocarEnAnillo(g, AZUL, 1, 8);
                    afirmar(Reglas.hayBarrera(g.getTablero().getCasillaAnillo(8)),
                            "Con la variante activa, la pareja en blanca es puente");
                    afirmar(!Reglas.movimientoLegal(g.getTablero(), f0, 2),
                            "No puede detenerse sobre el puente");
                    afirmar(!Reglas.movimientoLegal(g.getTablero(), f0, 5),
                            "Tampoco puede cruzarlo");
                    afirmar(Reglas.movimientoLegal(g.getTablero(), f0, 1),
                            "Si puede avanzar 1 y quedarse antes del puente");
                } finally {
                    Reglas.setPuentesEnTodas(false);
                }
            }
        });

        caso("blanca: maximo 3 fichas del mismo color (la 4a propia no cabe)", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 6);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f3 = rojo.getFicha(3);
                colocar(g, ROJO, 0, 3); // tres rojas apiladas en la blanca 3
                colocar(g, ROJO, 1, 3);
                colocar(g, ROJO, 2, 3);
                colocar(g, ROJO, 3, 1); // cuarta roja a 2 pasos

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f3, Movimiento.Tipo.MOVER, 2),
                        "La 4a ficha propia no puede aparcar en la blanca llena");
                afirmar(hayMovimiento(ms, f3, Movimiento.Tipo.MOVER, 6),
                        "La pila llena no bloquea el paso: puede saltar a la 7");
                afirmar(Reglas.esPilaBlancaLlena(g.getTablero().getCasillaAnillo(8)),
                        "La casilla blanca (anillo 7) esta llena (3 fichas)");
            }
        });

        caso("blanca llena con ficha unica: recorte al dado individual que quepa y descarte", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 6);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 44); // unica ficha roja en tablero
                // Pila llena azul en anillo 53 (destino del combinado 44+9)
                colocarEnAnillo(g, AZUL, 0, 58);
                colocarEnAnillo(g, AZUL, 1, 58);
                colocarEnAnillo(g, AZUL, 2, 58);
                // Pila llena verde en anillo 50 (destino del dado 44+6)
                colocarEnAnillo(g, VERDE, 0, 55);
                colocarEnAnillo(g, VERDE, 1, 55);
                colocarEnAnillo(g, VERDE, 2, 55);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo cabe el recorte con el dado 3");
                Movimiento recorte = ms.get(0);
                igual(Movimiento.Tipo.MOVER_RECORTADO, recorte.getTipo(), "Movimiento de recorte");
                igual(3, recorte.getValor(), "Usa el dado individual 3");
                igual(f0, recorte.getFicha(), "Sobre la ficha unica");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 9),
                        "El combinado 9 no puede aparcar en la pila llena azul");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER_RECORTADO, 6),
                        "El dado 6 tampoco cabe: pila llena verde");

                g.ejecutarMovimiento(recorte);
                igual(47, f0.getProgreso(), "La ficha avanzo solo los 3 pasos del dado que cabe");
                afirmar(g.getPiscina().estaVacia(), "El dado 6 restante se descarta");
                igual(EstadoFicha.EN_TABLERO, f0.getEstado(), "f0 sigue en tablero");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Fase de tirada para AZUL");
                igual(3, g.getTablero().getCasillaAnillo(58).cantidadFichas(), "Pila azul intacta");
                igual(3, g.getTablero().getCasillaAnillo(55).cantidadFichas(), "Pila verde intacta");
            }
        });

        caso("casilla de inicio con 1 rival: cohabitan al salir (no captura)", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 3);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                colocarEnAnillo(g, AZUL, 0, 5); // 1 azul en el inicio de ROJO
                Ficha azul0 = azul.getFicha(0);

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.SALIDA, 0));

                igual(EstadoFicha.EN_TABLERO, f0.getEstado(), "Roja en tablero");
                igual(0, f0.getProgreso(), "Roja en su casilla de inicio");
                igual(EstadoFicha.EN_TABLERO, azul0.getEstado(), "La azul NO fue capturada");
                igual(17, azul0.getProgreso(), "La azul sigue en el inicio rojo (progreso 17)");
                igual(2, g.getTablero().getInicio(ROJO).cantidadFichas(), "Cohabitan en el inicio");
                igual(0, contarBonuses(g.getPiscina())[0], "Sin bonus por no haber captura");

                ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Queda el dado 3 para la ficha unica");
                igual(3, ms.get(0).getValor(), "Movimiento combinado de 3");
                g.ejecutarMovimiento(ms.get(0));
                igual(3, f0.getProgreso(), "La roja avanza 3");
                igual(EstadoFicha.EN_TABLERO, azul0.getEstado(), "La azul sigue en el inicio");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("casilla de inicio con 1 rival: cohabitan cuando llega el rival", new Caso() {
            public void ejecutar() {
                ColorJugador[] orden = new ColorJugador[] { AZUL, AMARILLO, VERDE, ROJO };
                GestorPartida g = new GestorPartida(new Dados(new RandomFijo(2, 3)), orden);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha roja0 = rojo.getFicha(0);
                Ficha azul0 = azul.getFicha(0);
                Ficha azul1 = azul.getFicha(1);
                colocar(g, ROJO, 0, 0); // 1 roja en el inicio rojo
                colocar(g, AZUL, 0, 15); // azul a 2 pasos del inicio rojo
                colocar(g, AZUL, 1, 20);
                igual(15, azul0.getProgreso(), "Azul en progreso 15");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, azul0, Movimiento.Tipo.MOVER, 2));
                igual(17, azul0.getProgreso(), "La azul llega al inicio rojo");
                igual(EstadoFicha.EN_TABLERO, roja0.getEstado(), "La roja no fue capturada");
                igual(0, roja0.getProgreso(), "La roja sigue en su inicio");
                igual(2, g.getTablero().getInicio(ROJO).cantidadFichas(), "Cohabitan en el inicio");
                igual(0, contarBonuses(g.getPiscina())[0], "Sin captura, sin bonus");

                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, azul1, Movimiento.Tipo.MOVER, 3));
                igual(23, azul1.getProgreso(), "La otra azul uso el dado 3");
                igual(AMARILLO, g.getColorActual(), "Turno pasa a AMARILLO");
            }
        });

        caso("casilla de inicio con 2 rivales distintos: captura al siguiente mas proximo (salida)", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 3);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Jugador amarillo = g.getJugador(AMARILLO);
                Ficha f0 = rojo.getFicha(0);
                colocarEnAnillo(g, AZUL, 0, 5); // AZUL (siguiente de ROJO)
                colocarEnAnillo(g, AMARILLO, 0, 5); // AMARILLO (a 2 del ROJO)

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.SALIDA, 0));

                afirmar(azul.getFicha(0).estaEnCasa(), "Se captura al jugador siguiente mas proximo (AZUL)");
                igual(4, g.getTablero().getCasa(AZUL).cantidadFichas(), "Casa azul completa");
                igual(EstadoFicha.EN_TABLERO, amarillo.getFicha(0).getEstado(),
                        "La ficha de AMARILLO permanece en el inicio");
                igual(2, g.getTablero().getInicio(ROJO).cantidadFichas(),
                        "Quedan ROJO y AMARILLO en el inicio");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus +10 por la captura");
                igual(10, bonus[1], "Valor +10");

                // ROJO es la unica ficha en juego: puede usar su propio +10.
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10),
                        "La unica ficha roja puede usar su +10");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 3),
                        "Tambien puede usar el dado 3 restante");
                igual(2, g.getPiscina().tamano(), "Piscina: dado 3 + bonus 10");
            }
        });

        caso("casilla de inicio con 2 rivales distintos: orden ciclico de turnos (llegada)", new Caso() {
            public void ejecutar() {
                // Orden personalizado que empieza en AZUL para probar la llegada de AZUL al inicio de ROJO.
                ColorJugador[] orden = new ColorJugador[] { AZUL, AMARILLO, VERDE, ROJO };
                GestorPartida g = new GestorPartida(new Dados(new RandomFijo(2, 3)), orden);
                Jugador azul = g.getJugador(AZUL);
                Jugador amarillo = g.getJugador(AMARILLO);
                Jugador verde = g.getJugador(VERDE);
                Ficha azul0 = azul.getFicha(0);
                Ficha azul1 = azul.getFicha(1);
                colocarEnAnillo(g, AMARILLO, 0, 5); // rival en inicio de ROJO
                colocarEnAnillo(g, VERDE, 0, 5); // otro rival distinto
                colocar(g, AZUL, 0, 15); // azul a 2 pasos del inicio rojo
                colocar(g, AZUL, 1, 20);
                igual(AZUL, g.getColorActual(), "Turno inicial AZUL (orden personalizado)");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, azul0, Movimiento.Tipo.MOVER, 2));
                igual(17, azul0.getProgreso(), "Azul llega al inicio de ROJO");

                // Desde AZUL, el orden ciclico es AMARILLO -> VERDE -> ROJO.
                afirmar(amarillo.getFicha(0).estaEnCasa(),
                        "Se captura a AMARILLO por ser el siguiente mas proximo a AZUL");
                igual(EstadoFicha.EN_TABLERO, verde.getFicha(0).getEstado(),
                        "VERDE (mas lejano) permanece en el inicio");
                igual(2, g.getTablero().getInicio(ROJO).cantidadFichas(),
                        "Quedan VERDE y AZUL en el inicio");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus +10 por la captura");
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, azul1, Movimiento.Tipo.MOVER, 10),
                        "La otra ficha azul puede usar el +10");
                afirmar(!hayMovimiento(ms, azul0, Movimiento.Tipo.MOVER, 10),
                        "La capturadora no puede usar su +10 (hay 2 azules en tablero)");
            }
        });

        caso("ejemplo J1: con J2 y J4 en su inicio, captura al J2", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(5, 3); // Jugador 1 = ROJO (turno actual)
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL); // J2
                Jugador verde = g.getJugador(VERDE); // J4
                Ficha f0 = rojo.getFicha(0);
                Ficha j2 = azul.getFicha(0);
                Ficha j4 = verde.getFicha(0);
                colocarEnAnillo(g, AZUL, 0, 5); // J2 en el inicio de J1
                colocarEnAnillo(g, VERDE, 0, 5); // J4 en el inicio de J1
                igual(5, g.getTablero().getInicio(ROJO).getIndice(), "Inicio de J1 = anillo 5 (numero 6)");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.SALIDA, 0));

                afirmar(j2.estaEnCasa(), "J1 captura al J2 (siguiente mas proximo)");
                igual(4, g.getTablero().getCasa(AZUL).cantidadFichas(), "Casa de J2 completa");
                igual(EstadoFicha.EN_TABLERO, j4.getEstado(), "J4 permanece en el inicio de J1");
                igual(2, g.getTablero().getInicio(ROJO).cantidadFichas(), "J1 y J4 cohabitan en el inicio");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus +10 por la captura a J2");
                igual(10, bonus[1], "Valor +10");
                igual(2, g.getPiscina().tamano(), "Piscina: dado 3 + bonus 10");
            }
        });

        caso("ejemplo J3: con J2 y J4 en su inicio, captura al J4", new Caso() {
            public void ejecutar() {
                // Rotacion ciclica del orden por defecto para que el turno actual sea J3 = AMARILLO.
                ColorJugador[] orden = new ColorJugador[] { AMARILLO, VERDE, ROJO, AZUL };
                GestorPartida g = new GestorPartida(new Dados(new RandomFijo(5, 3)), orden);
                Jugador amarillo = g.getJugador(AMARILLO); // J3
                Jugador azul = g.getJugador(AZUL); // J2
                Jugador verde = g.getJugador(VERDE); // J4
                Ficha f0 = amarillo.getFicha(0);
                Ficha j2 = azul.getFicha(0);
                Ficha j4 = verde.getFicha(0);
                colocarEnAnillo(g, AZUL, 0, 39); // J2 en el inicio de J3 (anillo 39, numero 40)
                colocarEnAnillo(g, VERDE, 0, 39); // J4 en el inicio de J3
                igual(AMARILLO, g.getColorActual(), "Turno actual J3 = AMARILLO");
                igual(39, g.getTablero().getInicio(AMARILLO).getIndice(), "Inicio de J3 = anillo 39 (numero 40)");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.SALIDA, 0));

                afirmar(j4.estaEnCasa(), "J3 captura al J4 (siguiente mas proximo)");
                igual(4, g.getTablero().getCasa(VERDE).cantidadFichas(), "Casa de J4 completa");
                igual(EstadoFicha.EN_TABLERO, j2.getEstado(), "J2 permanece en el inicio de J3");
                igual(2, g.getTablero().getInicio(AMARILLO).cantidadFichas(), "J3 y J2 cohabitan en el inicio");
                int[] bonus = contarBonuses(g.getPiscina());
                igual(1, bonus[0], "Un bonus +10 por la captura a J4");
                igual(10, bonus[1], "Valor +10");
                igual(2, g.getPiscina().tamano(), "Piscina: dado 3 + bonus 10");
            }
        });

        caso("gris con 1 rival: cohabitan sin captura ni bonus", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                Ficha azul0 = azul.getFicha(0);
                colocar(g, ROJO, 0, 4);
                colocar(g, ROJO, 1, 20);
                colocarEnAnillo(g, AZUL, 0, 12); // 1 azul en gris (anillo 12)
                igual(24, azul0.getProgreso(), "Azul en progreso 24 (anillo 12)");
                afirmar(!Reglas.hayBarrera(g.getTablero().getCasillaAnillo(12)),
                        "Una sola ficha en gris no es barrera");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                igual(7, f0.getProgreso(), "f0 aterrizo en el gris");
                igual(EstadoFicha.EN_TABLERO, azul0.getEstado(), "La ficha azul no es capturable en gris");
                igual(24, azul0.getProgreso(), "La azul sigue en el gris (anillo 12)");
                igual(2, g.getTablero().getCasillaAnillo(12).cantidadFichas(), "Cohabitan en gris");
                igual(0, contarBonuses(g.getPiscina())[0], "Sin captura, sin bonus");

                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 4));
                igual(24, f1.getProgreso(), "f1 uso el dado 4");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("ultima ficha en el pasillo: tira un solo dado y avanza sin pasarse", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 3);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 66); // unica ficha roja, ya en el pasillo (progreso 66)

                g.tirarDados();
                afirmar(g.getUltimaTirada().esUnicoDado(), "Tirada de un solo dado en el pasillo");
                igual(3, g.getUltimaTirada().getDado1(), "El dado unico vale 3 (no se consume el segundo)");
                igual(0, g.getUltimaTirada().getDado2(), "Sin segundo dado");
                igual(1, g.getPiscina().tamano(), "La piscina solo tiene el dado unico");
                igual(0, g.getDoblesConsecutivos(), "Un solo dado nunca es doble");
                igual(FaseTurno.ESPERANDO_MOVIMIENTO, g.getFase(), "Hay movimiento legal");

                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo el movimiento con el dado unico");
                igual(3, ms.get(0).getValor(), "Avanza exactamente 3");
                g.ejecutarMovimiento(ms.get(0));
                igual(69, f0.getProgreso(), "La ficha avanzo dentro del pasillo");
                afirmar(f0.getCasilla() != null && f0.getCasilla().esPasillo(),
                        "Sigue en el pasillo de su color");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("ficha unica aproximandose: el combinado que se pasa recorta al pasillo", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(6, 6);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 62); // unica ficha, aun en el anillo (a 1 de la casilla gris de entrada)

                g.tirarDados();
                afirmar(!g.getUltimaTirada().esUnicoDado(), "Aun no esta en el pasillo: tirada normal de dos dados");
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 12),
                        "El combinado 12 se pasa de la meta: ilegal");
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER_RECORTADO, 6),
                        "Recorte al dado 6 que entra al pasillo");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER_RECORTADO, 6));
                igual(68, f0.getProgreso(), "La ficha entro al pasillo en vez de seguir dando la vuelta");
                afirmar(f0.getCasilla() != null && f0.getCasilla().esPasillo()
                        && f0.getCasilla().getColorPropietario() == ROJO,
                        "Queda en el pasillo de su color");
                afirmar(g.getPiscina().estaVacia(), "El otro dado se descarta con el recorte");
                igual(ROJO, g.getColorActual(), "Fue doble: vuelve a tirar el mismo jugador");
            }
        });

        caso("pila llena en blanca: un rival puede cruzar sobre ella (no es barrera)", new Caso() {
            public void ejecutar() {
                ColorJugador[] orden = new ColorJugador[] { AZUL, AMARILLO, VERDE, ROJO };
                GestorPartida g = new GestorPartida(new Dados(new RandomFijo(3, 4)), orden);
                Jugador azul = g.getJugador(AZUL);
                Ficha azul0 = azul.getFicha(0);
                colocar(g, AZUL, 0, 49); // unica ficha azul en tablero; turno actual AZUL
                colocarEnAnillo(g, ROJO, 0, 40); // tres rojas apiladas en blanca (progreso azul 53)
                colocarEnAnillo(g, ROJO, 1, 40);
                colocarEnAnillo(g, ROJO, 2, 40);
                afirmar(Reglas.esPilaBlancaLlena(g.getTablero().getCasillaAnillo(40)),
                        "Pila llena roja en la blanca (anillo 40)");

                g.tirarDados(); // unica azul: combinado 3+4=7; de 49 a 56
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo el combinado 7");
                igual(7, ms.get(0).getValor(), "Valor combinado 7");
                g.ejecutarMovimiento(ms.get(0));

                igual(56, azul0.getProgreso(), "La azul paso por encima de la pila blanca y llego al anillo 5");
                igual(3, g.getTablero().getCasillaAnillo(40).cantidadFichas(), "La pila roja queda intacta");
                igual(EstadoFicha.EN_TABLERO, azul0.getEstado(), "La azul no fue capturada al pasar");
                igual(AMARILLO, g.getColorActual(), "Turno pasa a AMARILLO");
            }
        });

        caso("dobles sin fichas fuera: vuelve a tirar hasta el 3er doble, que pasa turno", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 2, 3, 3, 4, 4);
                Jugador rojo = g.getJugador(ROJO);
                afirmar(rojo.getFichasEnTablero().isEmpty(), "Sin fichas fuera al inicio");

                g.tirarDados(); // 2,2 sin 5: sin movimientos, pero dobles -> re-tira
                igual(1, g.getDoblesConsecutivos(), "Primer doble");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Dobles sin fichas fuera: vuelve a tirar");
                igual(ROJO, g.getColorActual(), "Sigue ROJO");
                afirmar(!g.puedePasarTurno(), "Sin boton Pasar turno: debe volver a tirar");
                afirmar(g.obtenerMovimientosLegales().isEmpty(), "Sin movimientos en esta fase");

                g.tirarDados(); // 3,3
                igual(2, g.getDoblesConsecutivos(), "Segundo doble consecutivo");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Vuelve a tirar");
                igual(ROJO, g.getColorActual(), "Sigue ROJO");

                g.tirarDados(); // 4,4: tercer doble sin fichas fuera -> pasa turno
                igual(0, g.getDoblesConsecutivos(), "Racha reiniciada");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Fase de tirada para AZUL");
                igual(AZUL, g.getColorActual(), "Al 3er doble sin fichas fuera simplemente pasa turno");
                igual(4, g.getTablero().getCasa(ROJO).cantidadFichas(), "Las 4 rojas siguen en casa");
                afirmar(g.getPiscina().estaVacia(), "Piscina vacia tras el 3er doble");
            }
        });

        caso("doble sin fichas fuera y luego tirada normal sin 5: pase manual", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 2, 2, 3);
                g.tirarDados(); // 2,2 -> re-tira
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "Re-tira tras el doble");
                igual(1, g.getDoblesConsecutivos(), "Racha = 1");

                g.tirarDados(); // 2,3 sin 5 y sin fichas fuera: pase manual
                igual(FaseTurno.ESPERANDO_PASO_MANUAL, g.getFase(), "Tirada normal sin movimientos: pase manual");
                afirmar(g.puedePasarTurno(), "Boton Pasar turno disponible");
                igual(0, g.getDoblesConsecutivos(), "La tirada no doble reinicia la racha");

                g.pasarTurno();
                igual(AZUL, g.getColorActual(), "Pasa el turno a AZUL");
                igual(FaseTurno.ESPERANDO_TIRADA, g.getFase(), "AZUL debe tirar");
            }
        });

        caso("inmovilidad transferible y combinado con varias fichas fuera", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(2, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                Ficha f2 = rojo.getFicha(2);
                colocar(g, ROJO, 0, 11);
                colocar(g, ROJO, 1, 20);
                colocar(g, ROJO, 2, 40);
                colocarEnAnillo(g, AZUL, 0, 18); // progreso rojo 13: destino de f0+2
                colocarEnAnillo(g, AZUL, 1, 35); // progreso rojo 30: destino de f1+10

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 6),
                        "Combinado 2+4=6 ofrecido con varias fichas fuera");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 2));
                igual(f0, g.getFichaInmovilizada(), "La capturadora (f0) queda inmovilizada");
                ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "f0 inmovilizada no puede mover el dado 4");
                afirmar(!hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 10),
                        "f0 inmovilizada no puede usar el +10");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 14),
                        "Otra ficha puede combinar 4+10=14");
                afirmar(hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 10),
                        "Otra ficha puede usar el +10 suelto");

                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 10));
                afirmar(azul.getFicha(1).estaEnCasa(), "Segunda captura de f1");
                igual(f1, g.getFichaInmovilizada(),
                        "La inmovilidad pasa a la nueva capturadora (f1) y f0 se libera");
                ms = g.obtenerMovimientosLegales();
                afirmar(hayMovimiento(ms, f0, Movimiento.Tipo.MOVER, 4),
                        "f0, ya liberada, puede mover el dado 4 restante");
                afirmar(!hayMovimiento(ms, f1, Movimiento.Tipo.MOVER, 4),
                        "f1, ahora inmovilizada, no puede mover el dado 4");

                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 4));
                igual(17, f0.getProgreso(), "f0 uso el dado 4 tras liberarse");
                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 10));
                igual(27, f0.getProgreso(), "f0 uso tambien el nuevo +10");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
                afirmar(g.getFichaInmovilizada() == null, "Inmovilidad reiniciada al pasar turno");
            }
        });

        caso("deshacer: restaura captura, piscina e inmovilidad paso a paso", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(3, 4);
                Jugador rojo = g.getJugador(ROJO);
                Jugador azul = g.getJugador(AZUL);
                Ficha f0 = rojo.getFicha(0);
                Ficha f1 = rojo.getFicha(1);
                colocar(g, ROJO, 0, 10);
                colocar(g, ROJO, 1, 20);
                colocarEnAnillo(g, AZUL, 0, 18);

                afirmar(!g.puedeDeshacer(), "Sin historial antes de tirar");
                afirmar(!g.deshacerUltimoMovimiento(), "Deshacer sin historial devuelve false");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f0, Movimiento.Tipo.MOVER, 3));
                afirmar(azul.getFicha(0).estaEnCasa(), "Captura antes de deshacer");
                igual(f0, g.getFichaInmovilizada(), "f0 inmovilizada tras capturar");
                afirmar(g.puedeDeshacer(), "Hay un movimiento deshacible");

                afirmar(g.deshacerUltimoMovimiento(), "Deshacer la captura");
                igual(EstadoFicha.EN_TABLERO, azul.getFicha(0).getEstado(), "La victima vuelve al tablero");
                igual(10, f0.getProgreso(), "f0 vuelve a su origen");
                afirmar(g.getFichaInmovilizada() == null, "Inmovilidad revertida");
                igual(2, g.getPiscina().tamano(), "Piscina restaurada con los dos dados");
                afirmar(contieneValor(g.getPiscina(), 3)
                        && contieneValor(g.getPiscina(), 4), "Valores 3 y 4 restaurados");
                igual(FaseTurno.ESPERANDO_MOVIMIENTO, g.getFase(), "Sigue la misma tirada");
                afirmar(!g.puedeDeshacer(), "Historial agotado tras deshacer el unico movimiento");

                ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(buscar(ms, f1, Movimiento.Tipo.MOVER, 4));
                igual(24, f1.getProgreso(), "f1 movio 4 tras deshacer");
                afirmar(g.puedeDeshacer(), "Nuevo movimiento deshacible");
                afirmar(g.deshacerUltimoMovimiento(), "Deshacer el movimiento de f1");
                igual(20, f1.getProgreso(), "f1 vuelve a su origen");
                igual(2, g.getPiscina().tamano(), "Piscina restaurada de nuevo");
            }
        });

        caso("ficha unica tras un puente: recorte al dado que quepa antes de la barrera", new Caso() {
            public void ejecutar() {
                GestorPartida g = partida(6, 1);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f0 = rojo.getFicha(0);
                colocar(g, ROJO, 0, 2); // unica ficha roja, a 5 pasos de la barrera (progreso 7)
                colocarEnAnillo(g, AZUL, 0, 12); // puente azul en gris (anillo 12)
                colocarEnAnillo(g, AZUL, 1, 12);
                afirmar(Reglas.hayBarrera(g.getTablero().getCasillaAnillo(12)),
                        "Puente azul en la gris del anillo 12");
                afirmar(Reglas.bloqueoPorBarrera(g.getTablero(), f0, 7),
                        "El combinado 7 esta bloqueado por la barrera");
                afirmar(!Reglas.movimientoLegal(g.getTablero(), f0, 7), "Combinado ilegal");
                afirmar(!Reglas.movimientoLegal(g.getTablero(), f0, 6), "El 6 cruza el puente: ilegal");
                afirmar(Reglas.movimientoLegal(g.getTablero(), f0, 1), "El 1 si cabe antes del puente");

                g.tirarDados();
                igual(FaseTurno.ESPERANDO_MOVIMIENTO, g.getFase(),
                        "No se fuerza el pase manual: hay recorte legal");
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                igual(1, ms.size(), "Solo el recorte con el dado 1");
                igual(Movimiento.Tipo.MOVER_RECORTADO, ms.get(0).getTipo(), "Movimiento de recorte");
                igual(1, ms.get(0).getValor(), "Usa el dado individual 1");

                g.ejecutarMovimiento(ms.get(0));
                igual(3, f0.getProgreso(), "La ficha avanzo el paso que cabe");
                afirmar(g.getPiscina().estaVacia(), "El dado 6 restante se descarta");
                igual(2, g.getTablero().getCasillaAnillo(12).cantidadFichas(), "El puente queda intacto");
                igual(AZUL, g.getColorActual(), "Turno pasa a AZUL");
            }
        });

        caso("puente propio en el pasillo impide ocuparlo y cruzarlo", new Caso() {
            public void ejecutar() {
                // Puente en el pasillo (celdas de color): la ficha de atras no puede ocuparlo ni cruzarlo.
                GestorPartida g = partida(4, 5);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f2 = rojo.getFicha(2);
                colocar(g, ROJO, 0, 66);
                colocar(g, ROJO, 1, 66);
                colocar(g, ROJO, 2, 62);
                afirmar(Reglas.hayBarrera(g.getTablero().getCasillaPorProgreso(ROJO, 66)),
                        "Pareja en el pasillo forma barrera");
                afirmar(Reglas.movimientoLegal(g.getTablero(), f2, 3),
                        "La ficha de atras si puede avanzar hasta antes del puente");
                afirmar(!Reglas.movimientoLegal(g.getTablero(), f2, 4),
                        "No puede ocupar la casilla del puente propio");
                afirmar(!Reglas.movimientoLegal(g.getTablero(), f2, 5),
                        "No puede cruzar el puente propio del pasillo");
                afirmar(!Reglas.movimientoLegal(g.getTablero(), f2, 9),
                        "Ni coronar cruzando el puente propio");

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                afirmar(!hayMovimiento(ms, f2, Movimiento.Tipo.MOVER, 4)
                        && !hayMovimiento(ms, f2, Movimiento.Tipo.MOVER, 5)
                        && !hayMovimiento(ms, f2, Movimiento.Tipo.MOVER, 9),
                        "Sin movimientos legales para la ficha tras el puente");
                afirmar(hayMovimiento(ms, rojo.getFicha(0), Movimiento.Tipo.MOVER, 5),
                        "Las fichas del puente si pueden salir de el");

                // Puente en la casilla de salida: la entrada al pasillo ramifica antes
                // (en la casilla gris previa), asi que no lo impide.
                GestorPartida g2 = partida(2, 6);
                Jugador rojo2 = g2.getJugador(ROJO);
                Ficha f22 = rojo2.getFicha(2);
                colocar(g2, ROJO, 0, 0);
                colocar(g2, ROJO, 1, 0);
                colocar(g2, ROJO, 2, 62);
                afirmar(Reglas.hayBarrera(g2.getTablero().getInicio(ROJO)),
                        "Puente propio en la salida");
                afirmar(Reglas.movimientoLegal(g2.getTablero(), f22, 1),
                        "Si puede llegar hasta la casilla gris previa a la salida");
                afirmar(Reglas.movimientoLegal(g2.getTablero(), f22, 2),
                        "Entra al pasillo desde la casilla gris, sin pasar por la salida");
                afirmar(!Reglas.bloqueoPorBarrera(g2.getTablero(), f22, 2),
                        "Sin bloqueo por barrera en la entrada al pasillo");
            }
        });

        caso("resolucion de orden por dados: empates re-tiran solo los empatados", new Caso() {
            public void ejecutar() {
                parchis.controlador.ResolucionOrden resolucion =
                        new parchis.controlador.ResolucionOrden(java.util.Arrays.asList(ROJO, AZUL, AMARILLO, VERDE));
                igual(ROJO, resolucion.siguienteEnTirar(), "Primero tira ROJO");
                resolucion.registrarTirada(ROJO, 4);
                igual(AZUL, resolucion.siguienteEnTirar(), "Luego AZUL");
                resolucion.registrarTirada(AZUL, 6);
                resolucion.registrarTirada(AMARILLO, 6);
                resolucion.registrarTirada(VERDE, 1);
                igual(AZUL, resolucion.siguienteEnTirar(),
                        "Empate a 6 entre AZUL y AMARILLO: re-tiran ellos, empezando por AZUL");
                resolucion.registrarTirada(AZUL, 2);
                igual(AMARILLO, resolucion.siguienteEnTirar(), "Segunda tirada de desempate");
                resolucion.registrarTirada(AMARILLO, 5);
                afirmar(resolucion.terminada(), "Orden resuelto");
                igual(java.util.Arrays.asList(AMARILLO, AZUL, ROJO, VERDE),
                        resolucion.getOrdenResuelto(), "Orden final de mayor a menor");
            }
        });

        caso("victoria al coronar las 4 fichas", new Caso() {
            public void ejecutar() {
                final GestorPartida g = partida(3, 1);
                Jugador rojo = g.getJugador(ROJO);
                Ficha f3 = rojo.getFicha(3);
                coronarDirecto(g, ROJO, 0);
                coronarDirecto(g, ROJO, 1);
                coronarDirecto(g, ROJO, 2);
                colocar(g, ROJO, 3, 68); // unica ficha en el pasillo: dado unico 3 corona exacto

                g.tirarDados();
                List<Movimiento> ms = g.obtenerMovimientosLegales();
                g.ejecutarMovimiento(ms.get(0));

                afirmar(f3.estaCoronada(), "f3 coronada");
                igual(4, rojo.getFichasCoronadas().size(), "4 fichas coronadas");
                afirmar(rojo.haGanado(), "El jugador ha ganado");
                igual(rojo, g.getGanador(), "Ganador = ROJO");
                igual(FaseTurno.TERMINADA, g.getFase(), "Partida terminada");
                afirmar(g.isTerminada(), "isTerminada()");
                igual(4, g.getTablero().getZonaCentral().contarFichasDe(ROJO), "4 rojas en zona central");
                afirmar(g.getPiscina().estaVacia(), "Sin bonus +20 (era la unica ficha en juego)");
                afirmar(g.obtenerMovimientosLegales().isEmpty(), "Sin movimientos tras terminar");
                lanza(IllegalStateException.class, new Runnable() {
                    public void run() {
                        g.tirarDados();
                    }
                }, "No se puede tirar tras terminar");
                lanza(IllegalStateException.class, new Runnable() {
                    public void run() {
                        g.pasarTurno();
                    }
                }, "No se puede pasar turno tras terminar");
            }
        });

        System.out.println();
        System.out.println("Resultado: " + (total - fallos) + "/" + total + " pruebas superadas, "
                + fallos + " fallidas.");
        if (fallos > 0) {
            for (String error : errores) {
                System.out.println("  - " + error);
            }
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // Infraestructura minima de pruebas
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

    private static void lanza(Class<? extends Throwable> tipo, Runnable accion, String mensaje) {
        try {
            accion.run();
        } catch (Throwable t) {
            if (tipo.isInstance(t)) {
                return;
            }
            throw new AssertionError(mensaje + " (excepcion inesperada: " + t + ")");
        }
        throw new AssertionError(mensaje + " (no se lanzo " + tipo.getSimpleName() + ")");
    }

    /** Random determinista que devuelve los valores dados (1..6) en orden. */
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
                throw new IllegalArgumentException("Solo se espera nextInt(6), llego " + bound);
            }
            if (posicion >= valores.length) {
                throw new IllegalStateException("No hay mas valores de dados programados");
            }
            int valor = valores[posicion++];
            if (valor < 1 || valor > Reglas.CARAS_DADO) {
                throw new IllegalArgumentException("Valor de dado invalido en secuencia: " + valor);
            }
            return valor - 1;
        }
    }

    private static GestorPartida partida(int... tiradas) {
        return new GestorPartida(new Dados(new RandomFijo(tiradas)));
    }

    // ------------------------------------------------------------------
    // Utilidades de montaje de escenarios y busqueda de movimientos
    // ------------------------------------------------------------------

    private static void colocar(GestorPartida g, ColorJugador color, int fichaId, int progreso) {
        Tablero t = g.getTablero();
        Ficha f = g.getJugador(color).getFicha(fichaId);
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

    private static void colocarEnAnillo(GestorPartida g, ColorJugador color, int fichaId, int indiceAnillo) {
        int progreso = g.getTablero().progresoEnAnillo(color, indiceAnillo);
        colocar(g, color, fichaId, progreso);
    }

    private static void coronarDirecto(GestorPartida g, ColorJugador color, int fichaId) {
        Tablero t = g.getTablero();
        Ficha f = g.getJugador(color).getFicha(fichaId);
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

    private static boolean hayMovimiento(List<Movimiento> lista, Ficha ficha, Movimiento.Tipo tipo, int valor) {
        for (Movimiento m : lista) {
            if (m.getFicha() == ficha && m.getTipo() == tipo && m.getValor() == valor) {
                return true;
            }
        }
        return false;
    }

    private static boolean haySalida(List<Movimiento> lista, Ficha ficha) {
        return hayMovimiento(lista, ficha, Movimiento.Tipo.SALIDA, 0);
    }

    private static Movimiento buscar(List<Movimiento> lista, Ficha ficha, Movimiento.Tipo tipo, int valor) {
        for (Movimiento m : lista) {
            if (m.getFicha() == ficha && m.getTipo() == tipo && m.getValor() == valor) {
                return m;
            }
        }
        throw new AssertionError("No se encontro movimiento " + tipo + " valor " + valor + " para " + ficha
                + " en " + lista);
    }

    private static boolean contieneValor(PiscinaMovimientos piscina, int valor) {
        for (Integer v : piscina.getValores()) {
            if (v.intValue() == valor) {
                return true;
            }
        }
        return false;
    }

    /** Devuelve [cantidad de bonus, suma de valores de bonus]. */
    private static int[] contarBonuses(PiscinaMovimientos piscina) {
        int cantidad = 0;
        int suma = 0;
        for (PiscinaMovimientos.Entrada e : piscina.getEntradas()) {
            if (e.esBonus()) {
                cantidad++;
                suma += e.getValor();
            }
        }
        return new int[] { cantidad, suma };
    }
}
