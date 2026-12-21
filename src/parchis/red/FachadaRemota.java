package parchis.red;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import parchis.comandos.ComandoAccion;
import parchis.controlador.DespachadorLocal;
import parchis.controlador.EventoPartida;
import parchis.controlador.FachadaPartida;
import parchis.controlador.FaseTurno;
import parchis.controlador.Movimiento;
import parchis.controlador.ResultadoComando;
import parchis.controlador.ResultadoDados;
import parchis.controlador.Turnos;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.EstadoFicha;
import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Tablero;

/**
 * Fachada remota del cliente: mantiene un espejo del estado enviado por el
 * host (snapshot completo) y envia los comandos por TCP. NO calcula reglas:
 * los movimientos legales mostrados por la vista son los que envia el host.
 */
public class FachadaRemota implements FachadaPartida {
    private final ClienteRed cliente;
    private final Tablero tablero;
    private final Jugador[] jugadores;
    private final PiscinaMovimientos piscina;
    private Turnos turnos;

    private FaseTurno fase = FaseTurno.ESPERANDO_TIRADA;
    private int jugadorActualId;
    private int ganadorId = -1;
    private int doblesConsecutivos;
    private ResultadoDados ultimaTirada;
    private int tiradaJugadorId = -1;
    private int secuenciaTirada;
    private Ficha fichaInmovilizada;
    private boolean puedeDeshacer;
    private List<Integer> coloresActivos = new ArrayList<Integer>();
    private List<Movimiento> legales = new ArrayList<Movimiento>();

    public FachadaRemota(ClienteRed cliente) {
        this.cliente = cliente;
        this.tablero = new Tablero();
        this.jugadores = new Jugador[ColorJugador.values().length];
        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = new Jugador(color);
            jugadores[color.ordinal()] = jugador;
            for (Ficha ficha : jugador.getFichas()) {
                tablero.getCasa(color).agregarFicha(ficha);
            }
        }
        this.piscina = new PiscinaMovimientos();
        this.turnos = new Turnos();
    }

    /** Aplica un snapshot completo recibido del host (hilo lector del cliente). */
    public synchronized void aplicarEstado(ProtocoloRed.EstadoRed estado) {
        parchis.modelo.Reglas.setPuentesEnTodas(estado.puentesEnTodas);
        fase = FaseTurno.values()[estado.fase];
        jugadorActualId = estado.jugadorActualId;
        ganadorId = estado.ganadorId;
        doblesConsecutivos = estado.doblesConsecutivos;
        ultimaTirada = estado.hayTirada ? new ResultadoDados(estado.dado1, estado.dado2) : null;
        tiradaJugadorId = estado.tiradaJugadorId;
        secuenciaTirada = estado.secuenciaTirada;
        puedeDeshacer = estado.puedeDeshacer;
        coloresActivos = new ArrayList<Integer>(estado.coloresActivos);

        ColorJugador[] orden = new ColorJugador[coloresActivos.isEmpty() ? 4 : coloresActivos.size()];
        if (coloresActivos.isEmpty()) {
            orden = ColorJugador.values();
        } else {
            for (int i = 0; i < coloresActivos.size(); i++) {
                orden[i] = ColorJugador.values()[coloresActivos.get(i).intValue()];
            }
        }
        turnos = new Turnos(orden);

        // Piscina espejo (con los ids del host) y mapa id -> entrada.
        Map<Integer, PiscinaMovimientos.Entrada> entradasPorId = new HashMap<Integer, PiscinaMovimientos.Entrada>();
        List<PiscinaMovimientos.Entrada> entradas = new ArrayList<PiscinaMovimientos.Entrada>();
        for (ProtocoloRed.EntradaRed er : estado.piscina) {
            Ficha origen = null;
            if (er.origenColor >= 0 && er.origenFicha >= 0) {
                origen = jugadores[er.origenColor].getFicha(er.origenFicha);
            }
            PiscinaMovimientos.Entrada entrada = PiscinaMovimientos.Entrada.crearConId(
                    er.id, PiscinaMovimientos.TipoEntrada.values()[er.tipo], er.valor, origen);
            entradas.add(entrada);
            entradasPorId.put(Integer.valueOf(er.id), entrada);
        }
        piscina.restaurarEntradas(entradas);

        // Movimientos legales del jugador en turno (calculados por el host).
        List<Movimiento> nuevosLegales = new ArrayList<Movimiento>();
        for (ProtocoloRed.MovimientoRed mr : estado.legales) {
            Ficha ficha = jugadores[mr.fichaColor].getFicha(mr.fichaId);
            List<PiscinaMovimientos.Entrada> entradasMovimiento = new ArrayList<PiscinaMovimientos.Entrada>();
            for (Integer id : mr.entradaIds) {
                PiscinaMovimientos.Entrada entrada = entradasPorId.get(id);
                if (entrada != null) {
                    entradasMovimiento.add(entrada);
                }
            }
            if (!entradasMovimiento.isEmpty() || mr.tipo == Movimiento.Tipo.SALIDA.ordinal()) {
                nuevosLegales.add(new Movimiento(Movimiento.Tipo.values()[mr.tipo], ficha, mr.valor,
                        entradasMovimiento.isEmpty()
                                ? Collections.singletonList(entradas.get(0)) : entradasMovimiento));
            }
        }
        legales = nuevosLegales;

        // Fichas: vaciar contenedores y reubicar segun el snapshot.
        for (int i = 0; i < tablero.getCantidadCasillasAnillo(); i++) {
            vaciar(tablero.getCasillaAnillo(i));
        }
        for (ColorJugador color : ColorJugador.values()) {
            for (int i = 0; i < tablero.getPasillo(color).getLongitud(); i++) {
                vaciar(tablero.getPasillo(color).getCasilla(i));
            }
            parchis.modelo.Casa casa = tablero.getCasa(color);
            for (Ficha ficha : new ArrayList<Ficha>(casa.getFichas())) {
                casa.retirarFicha(ficha);
            }
        }
        for (Ficha ficha : new ArrayList<Ficha>(tablero.getZonaCentral().getFichas())) {
            tablero.getZonaCentral().retirarFicha(ficha);
        }
        for (ColorJugador color : ColorJugador.values()) {
            for (Ficha ficha : jugadores[color.ordinal()].getFichas()) {
                ProtocoloRed.FichaRed fr = estado.fichas[color.ordinal()][ficha.getId()];
                EstadoFicha estadoFicha = EstadoFicha.values()[fr.estado];
                switch (estadoFicha) {
                    case CASA:
                        ficha.enviarACasa();
                        tablero.getCasa(color).agregarFicha(ficha);
                        break;
                    case EN_TABLERO: {
                        Casilla casilla = tablero.getCasillaPorProgreso(color, fr.progreso);
                        ficha.colocarEnCasilla(casilla, fr.progreso);
                        casilla.agregarFicha(ficha);
                        break;
                    }
                    case CORONADA:
                    default:
                        ficha.coronar();
                        tablero.getZonaCentral().agregarFicha(ficha);
                        break;
                }
            }
        }
        fichaInmovilizada = estado.hayInmovilizada && estado.inmovColor >= 0
                ? jugadores[estado.inmovColor].getFicha(estado.inmovFicha) : null;
    }

    private static void vaciar(Casilla casilla) {
        for (Ficha ficha : new ArrayList<Ficha>(casilla.getFichas())) {
            casilla.retirarFicha(ficha);
        }
    }

    @Override
    public ResultadoComando despachar(ComandoAccion comando) {
        // No synchronized: bloquea esperando al host mientras el hilo lector
        // necesita aplicar el estado difundido antes de la respuesta.
        return cliente == null
                ? ResultadoComando.error("Sin conexion con el host.")
                : cliente.enviarAccion(comando);
    }

    @Override
    public synchronized FaseTurno getFase() {
        return fase;
    }

    @Override
    public boolean isTerminada() {
        return getFase() == FaseTurno.TERMINADA;
    }

    @Override
    public synchronized int getJugadorActualId() {
        return jugadorActualId;
    }

    @Override
    public Jugador getJugador(int jugadorId) {
        return jugadores[DespachadorLocal.colorDe(jugadorId).ordinal()];
    }

    @Override
    public Jugador getJugadorActual() {
        return jugadores[ColorJugador.values()[jugadorActualId].ordinal()];
    }

    @Override
    public synchronized int getGanadorId() {
        return ganadorId;
    }

    @Override
    public synchronized Turnos getTurnos() {
        return turnos;
    }

    @Override
    public Tablero getTablero() {
        return tablero;
    }

    @Override
    public PiscinaMovimientos getPiscina() {
        return piscina;
    }

    @Override
    public synchronized ResultadoDados getUltimaTirada() {
        return ultimaTirada;
    }

    @Override
    public synchronized int getDoblesConsecutivos() {
        return doblesConsecutivos;
    }

    @Override
    public boolean puedePasarTurno() {
        return getFase() == FaseTurno.ESPERANDO_PASO_MANUAL;
    }

    @Override
    public synchronized boolean puedeDeshacer() {
        return puedeDeshacer;
    }

    @Override
    public synchronized Ficha getFichaInmovilizada() {
        return fichaInmovilizada;
    }

    @Override
    public boolean esTurnoPropio() {
        return getMisColores().contains(Integer.valueOf(getJugadorActualId()));
    }

    @Override
    public List<Integer> getMisColores() {
        return cliente == null ? Collections.<Integer>emptyList() : cliente.getMisColores();
    }

    @Override
    public List<EventoPartida> drenarEventosPendientes() {
        return cliente == null ? Collections.<EventoPartida>emptyList() : cliente.drenarEventos();
    }

    @Override
    public synchronized int getSecuenciaTirada() {
        return secuenciaTirada;
    }

    @Override
    public synchronized int getUltimaTiradaJugadorId() {
        return tiradaJugadorId;
    }

    @Override
    public synchronized List<Movimiento> obtenerMovimientosLegales() {
        if (fase != FaseTurno.ESPERANDO_MOVIMIENTO) {
            return Collections.emptyList();
        }
        return new ArrayList<Movimiento>(legales);
    }
}
