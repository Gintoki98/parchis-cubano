package parchis.pruebas;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import parchis.comandos.AccionDeshacer;
import parchis.comandos.AccionMoverFicha;
import parchis.comandos.AccionSacarFicha;
import parchis.comandos.AccionTirar;
import parchis.controlador.Dados;
import parchis.controlador.FaseTurno;
import parchis.controlador.GestorPartida;
import parchis.controlador.ResultadoComando;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.EstadoFicha;
import parchis.modelo.Ficha;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;
import parchis.red.ClienteRed;
import parchis.red.ProtocoloRed;
import parchis.red.ServidorPartida;

/**
 * Pruebas de integracion de la Fase 3 (red LAN): host autoritativo con
 * clientes simulados en el mismo proceso (TCP real por loopback).
 */
public class PruebasFase3 {

    private interface Caso {
        void ejecutar() throws Exception;
    }

    private interface Condicion {
        boolean cumple();
    }

    private static int total = 0;
    private static int fallos = 0;
    private static final List<String> errores = new ArrayList<String>();

    public static void main(String[] args) {
        System.out.println("=== Pruebas Fase 3 - Red LAN host autoritativo ===");

        caso("lobby multi-asignacion, autorizacion, captura y turnos remotos", () -> {
            ServidorPartida servidor = new ServidorPartida(0, new ServidorPartida.FabricaGestor() {
                @Override
                public GestorPartida crear(List<Integer> activos) {
                    GestorPartida g = new GestorPartida(new Dados(new RandomFijo(3, 4, 5, 2)),
                            ordenDe(activos));
                    poner(g, ColorJugador.ROJO, 0, 10);
                    poner(g, ColorJugador.ROJO, 1, 20);
                    poner(g, ColorJugador.AZUL, 0, 30); // misma casilla que progreso rojo 13
                    return g;
                }
            });
            afirmar(servidor.start(), "El servidor arranca");
            ClienteRed clienteA = new ClienteRed();
            ClienteRed clienteB = new ClienteRed();
            try {
                int puerto = servidor.getPuerto();
                afirmar(clienteA.conectar("127.0.0.1", puerto, "A"), "A conecta");
                afirmar(clienteB.conectar("127.0.0.1", puerto, "B"), "B conecta");
                esperar("A recibe id", () -> clienteA.getMiConexionId() > 0);
                esperar("B recibe id", () -> clienteB.getMiConexionId() > 0);

                clienteA.reclamarColor(0); // ROJO
                clienteA.reclamarColor(1); // AZUL (una conexion, dos colores)
                clienteB.reclamarColor(0); // ROJO ocupado: debe fallar
                esperar("B ve el error de color ocupado",
                        () -> clienteB.getUltimoErrorLobby() != null
                                && clienteB.getUltimoErrorLobby().contains("ocupado"));
                clienteB.reclamarColor(2); // AMARILLO; VERDE queda inactivo
                esperar("lobby con 3 colores activos",
                        () -> clienteB.getLobby() != null
                                && clienteB.getLobby().conexiones.size() == 2
                                && clienteB.getMisColores().contains(Integer.valueOf(2)));
                esperar("A controla ROJO y AZUL",
                        () -> clienteA.getMisColores().size() == 2
                                && clienteA.getMisColores().contains(Integer.valueOf(0))
                                && clienteA.getMisColores().contains(Integer.valueOf(1))
                                && !clienteA.getMisColores().contains(Integer.valueOf(3)));

                clienteB.iniciarPartida();
                esperar("partida iniciada en A",
                        () -> clienteA.getLobby() != null && clienteA.getLobby().iniciado);
                esperar("estado inicial en B",
                        () -> clienteB.getFachada().getFase() == FaseTurno.ESPERANDO_TIRADA
                                && clienteB.getFachada().getJugadorActualId() == 0);
                afirmar(clienteA.getFachada().esTurnoPropio(), "A actua: turno de su ROJO");
                afirmar(!clienteB.getFachada().esTurnoPropio(), "B bloqueado: no es su turno");

                ResultadoComando r = clienteB.getFachada().despachar(new AccionTirar(0));
                afirmar(!r.isExito(), "B no puede tirar por ROJO (no es su color): " + r.getError());

                r = clienteA.getFachada().despachar(new AccionTirar(0));
                afirmar(r.isExito(), "A tira por ROJO: " + r.getError());
                esperar("B recibe la tirada del host",
                        () -> clienteB.getFachada().getSecuenciaTirada() >= 1
                                && clienteB.getFachada().getUltimaTirada() != null
                                && clienteB.getFachada().getUltimaTirada().getDado1() == 3
                                && clienteB.getFachada().getUltimaTirada().getDado2() == 4);

                r = clienteA.getFachada().despachar(new AccionMoverFicha(0, 0, 3));
                afirmar(r.isExito(), "A captura con la ficha 0: " + r.getError());
                esperar("B ve la captura y el bonus",
                        () -> clienteB.getFachada().getJugador(1).getFicha(0).estaEnCasa()
                                && clienteB.getFachada().getPiscina().getValores().contains(Integer.valueOf(10))
                                && clienteB.getFachada().getFichaInmovilizada() != null
                                && clienteB.getFachada().getFichaInmovilizada().getId() == 0);

                r = clienteB.getFachada().despachar(new AccionMoverFicha(0, 1, 10));
                afirmar(!r.isExito(), "B no puede mover fichas de ROJO (autorizacion por conexion)");

                r = clienteA.getFachada().despachar(new AccionMoverFicha(0, 0, 4));
                afirmar(!r.isExito(), "La capturadora inmovilizada no puede mover el dado 4");
                r = clienteA.getFachada().despachar(new AccionMoverFicha(0, 1, 10));
                afirmar(r.isExito(), "A mueve la otra ficha con el +10: " + r.getError());
                r = clienteA.getFachada().despachar(new AccionMoverFicha(0, 1, 4));
                afirmar(r.isExito(), "A termina la tirada con el dado 4: " + r.getError());

                esperar("turno de AZUL (tambien de A) y B sigue bloqueado",
                        () -> clienteB.getFachada().getJugadorActualId() == 1
                                && clienteA.getFachada().esTurnoPropio()
                                && !clienteB.getFachada().esTurnoPropio());
            } finally {
                clienteA.cerrar();
                clienteB.cerrar();
                servidor.stop();
            }
        });

        caso("desconexion en lobby libera el color reclamado", () -> {
            ServidorPartida servidor = new ServidorPartida(0);
            afirmar(servidor.start(), "El servidor arranca");
            ClienteRed clienteA = new ClienteRed();
            ClienteRed clienteB = new ClienteRed();
            try {
                int puerto = servidor.getPuerto();
                afirmar(clienteA.conectar("127.0.0.1", puerto, "A"), "A conecta");
                afirmar(clienteB.conectar("127.0.0.1", puerto, "B"), "B conecta");
                clienteA.reclamarColor(0);
                esperar("A reclama ROJO", () -> clienteA.getMisColores().contains(Integer.valueOf(0)));
                clienteA.cerrar();
                Thread.sleep(400);
                clienteB.reclamarColor(0);
                esperar("B reclama ROJO tras la desconexion de A",
                        () -> clienteB.getMisColores().contains(Integer.valueOf(0)));
            } finally {
                clienteB.cerrar();
                servidor.stop();
            }
        });

        caso("victoria: un cliente corona su cuarto color y se difunde", () -> {
            ServidorPartida servidor = new ServidorPartida(0, new ServidorPartida.FabricaGestor() {
                @Override
                public GestorPartida crear(List<Integer> activos) {
                    GestorPartida g = new GestorPartida(new Dados(new RandomFijo(3, 1)),
                            ordenDe(activos));
                    coronarDirecto(g, ColorJugador.ROJO, 0);
                    coronarDirecto(g, ColorJugador.ROJO, 1);
                    coronarDirecto(g, ColorJugador.ROJO, 2);
                    poner(g, ColorJugador.ROJO, 3, 68);
                    return g;
                }
            });
            afirmar(servidor.start(), "El servidor arranca");
            ClienteRed clienteA = new ClienteRed();
            ClienteRed observador = new ClienteRed();
            try {
                int puerto = servidor.getPuerto();
                afirmar(clienteA.conectar("127.0.0.1", puerto, "A"), "A conecta");
                afirmar(observador.conectar("127.0.0.1", puerto, "Obs"), "El observador conecta");
                clienteA.reclamarColor(0); // ROJO
                clienteA.reclamarColor(1); // AZUL (A controla los 2 activos)
                esperar("A controla los dos colores",
                        () -> clienteA.getMisColores().size() == 2);
                clienteA.iniciarPartida();
                esperar("inicio de partida",
                        () -> clienteA.getFachada().getFase() == FaseTurno.ESPERANDO_TIRADA);

                ResultadoComando r = clienteA.getFachada().despachar(new AccionTirar(0));
                afirmar(r.isExito(), "A tira (1,2): " + r.getError());
                r = clienteA.getFachada().despachar(new AccionMoverFicha(0, 3, 3));
                afirmar(r.isExito(), "A corona la cuarta ficha: " + r.getError());
                esperar("victoria en el observador",
                        () -> observador.getFachada().isTerminada()
                                && observador.getFachada().getGanadorId() == 0);
                afirmar(clienteA.getFachada().isTerminada(), "Victoria tambien en el ganador");
            } finally {
                clienteA.cerrar();
                observador.cerrar();
                servidor.stop();
            }
        });

        caso("orden de turno por dados: empates re-tiran y el host crea la partida", () -> {
            ServidorPartida servidor = new ServidorPartida(0);
            afirmar(servidor.start(), "El servidor arranca");
            ClienteRed clienteA = new ClienteRed();
            ClienteRed clienteB = new ClienteRed();
            try {
                int puerto = servidor.getPuerto();
                afirmar(clienteA.conectar("127.0.0.1", puerto, "A"), "A conecta");
                afirmar(clienteB.conectar("127.0.0.1", puerto, "B"), "B conecta");
                clienteA.reclamarColor(0);
                clienteA.reclamarColor(1);
                clienteB.reclamarColor(2); // VERDE inactivo
                esperar("A con ROJO+AZUL y B con AMARILLO",
                        () -> clienteA.getMisColores().size() == 2
                                && clienteB.getMisColores().contains(Integer.valueOf(2)));

                clienteA.enviarOpcionOrden(true);
                esperar("lobby con orden por dados activado en B",
                        () -> clienteB.getLobby() != null && clienteB.getLobby().ordenPorDados
                                && !clienteB.getLobby().ordenEnCurso);

                clienteB.iniciarPartida();
                esperar("resolucion de orden en curso esperando a ROJO",
                        () -> clienteA.getLobby() != null && clienteA.getLobby().ordenEnCurso
                                && clienteA.getLobby().colorEsperandoOrden == 0
                                && !clienteA.getLobby().iniciado);

                clienteB.enviarTiradaOrden(0, 4);
                esperar("error por no ser el dueno del color",
                        () -> clienteB.getUltimoErrorLobby() != null
                                && clienteB.getUltimoErrorLobby().contains("No controlas"));

                clienteA.enviarTiradaOrden(0, 4);
                esperar("ROJO tiro 4 y espera AZUL",
                        () -> clienteB.getLobby().ultimosValoresOrden[0] == 4
                                && clienteB.getLobby().colorEsperandoOrden == 1);
                clienteA.enviarTiradaOrden(1, 6);
                esperar("AZUL registro su 6",
                        () -> clienteB.getLobby() != null
                                && clienteB.getLobby().ultimosValoresOrden[1] == 6);
                clienteB.enviarTiradaOrden(2, 6);
                esperar("empate a 6: re-tiran AZUL y AMARILLO",
                        () -> clienteA.getLobby().ordenEnCurso
                                && clienteA.getLobby().colorEsperandoOrden == 1);
                clienteA.enviarTiradaOrden(1, 2);
                esperar("AZUL registro su 2 en el desempate",
                        () -> clienteB.getLobby() != null
                                && clienteB.getLobby().ultimosValoresOrden[1] == 2);
                clienteB.enviarTiradaOrden(2, 5);
                esperar("partida iniciada con AMARILLO primero",
                        () -> clienteA.getLobby().iniciado
                                && clienteA.getFachada().getJugadorActualId() == 2
                                && clienteA.getFachada().getFase() == FaseTurno.ESPERANDO_TIRADA);
                esperar("B ve el mismo orden resuelto",
                        () -> clienteB.getFachada().getJugadorActualId() == 2
                                && clienteB.getFachada().esTurnoPropio());
            } finally {
                clienteA.cerrar();
                clienteB.cerrar();
                servidor.stop();
            }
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

    private static void esperar(String mensaje, Condicion condicion) throws InterruptedException {
        long limite = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < limite) {
            if (condicion.cumple()) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Tiempo agotado esperando: " + mensaje);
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
            return valores[posicion++] - 1;
        }
    }

    private static ColorJugador[] ordenDe(List<Integer> activos) {
        ColorJugador[] orden = new ColorJugador[activos.size()];
        for (int i = 0; i < activos.size(); i++) {
            orden[i] = ColorJugador.values()[activos.get(i).intValue()];
        }
        return orden;
    }

    private static void poner(GestorPartida g, ColorJugador color, int fichaId, int progreso) {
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
}
