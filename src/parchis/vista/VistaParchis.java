package parchis.vista;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import parchis.comandos.AccionDeshacer;
import parchis.comandos.AccionMoverFicha;
import parchis.comandos.AccionPasarTurno;
import parchis.comandos.AccionSacarFicha;
import parchis.comandos.AccionTirar;
import parchis.comandos.ComandoAccion;
import parchis.controlador.Dados;
import parchis.controlador.DespachadorLocal;
import parchis.controlador.GestorPartida;
import parchis.controlador.EventoPartida;
import parchis.controlador.FachadaPartida;
import parchis.controlador.FaseTurno;
import parchis.controlador.Movimiento;
import parchis.controlador.ResultadoComando;
import parchis.controlador.ResultadoDados;
import parchis.modelo.Casilla;
import parchis.modelo.ColorJugador;
import parchis.modelo.Ficha;
import parchis.modelo.Jugador;
import parchis.modelo.PiscinaMovimientos;
import parchis.modelo.Reglas;
import parchis.modelo.Tablero;
import parchis.red.ClienteRed;
import parchis.red.ProtocoloRed;
import parchis.red.ServidorPartida;

/**
 * Vista 2D libGDX del Parchis cubano (Fase 2, hot-seat).
 *
 * <p>No contiene reglas: para dibujar lee el estado de {@link FachadaPartida}
 * (movimientos legales, tablero, piscina, fase) y para actuar emite comandos
 * ({@code AccionTirar}, {@code AccionMoverFicha}, {@code AccionSacarFicha},
 * {@code AccionPasarTurno}) a su despachador. En Fase 3 bastara cambiar la
 * implementacion de la fachada por un cliente TCP.</p>
 */
public class VistaParchis extends ApplicationAdapter {

    /** Modo de sesion una vez iniciada la partida (se elige desde el menu). */
    public enum ModoVista {
        LOCAL, HOST, CLIENTE
    }

    /** Pantalla actual del flujo unificado de menus. */
    public enum Pantalla {
        MENU, AJUSTES, UNIRSE, LOBBY, ORDEN, JUEGO
    }

    private enum CampoActivo {
        NINGUNO, NOMBRE_AJUSTES, IP_UNIRSE, NOMBRE_UNIRSE
    }

    private static final Rectangle RECT_ATRAS = new Rectangle(20f, 790f, 110f, 46f);
    private static final Rectangle RECT_GEAR = new Rectangle(1180f, 790f, 70f, 50f);
    private static final Rectangle RECT_HOTSEAT = new Rectangle(490f, 520f, 300f, 60f);
    private static final Rectangle RECT_ENRED = new Rectangle(490f, 440f, 300f, 60f);
    private static final Rectangle RECT_HOST_BTN = new Rectangle(490f, 440f, 140f, 60f);
    private static final Rectangle RECT_UNIRSE_BTN = new Rectangle(650f, 440f, 140f, 60f);
    private static final Rectangle RECT_CAMPO_NOMBRE_AJ = new Rectangle(340f, 640f, 600f, 50f);
    private static final Rectangle RECT_AJUSTE_PUENTES = new Rectangle(340f, 500f, 600f, 52f);
    private static final Rectangle RECT_AJUSTE_ANIM = new Rectangle(340f, 410f, 600f, 52f);
    private static final Rectangle RECT_AJUSTE_SUGER = new Rectangle(340f, 320f, 600f, 52f);
    private static final Rectangle RECT_AJUSTE_ORDEN = new Rectangle(340f, 150f, 600f, 52f);
    private static final Rectangle RECT_ORDEN_LOBBY = new Rectangle(850f, 180f, 300f, 54f);
    private static final Rectangle RECT_TIRAR_ORDEN = new Rectangle(490f, 120f, 300f, 54f);
    private static final Rectangle RECT_CAMPO_IP = new Rectangle(340f, 600f, 600f, 50f);
    private static final Rectangle RECT_CAMPO_NOMBRE_UN = new Rectangle(340f, 490f, 600f, 50f);
    private static final Rectangle RECT_CONECTAR = new Rectangle(490f, 340f, 300f, 54f);

    private static final Rectangle RECT_COLOR_LOBBY_0 = new Rectangle(60f, 560f, 270f, 90f);
    private static final Rectangle RECT_INICIAR = new Rectangle(490f, 180f, 300f, 54f);
    private static final Rectangle RECT_PUENTES = new Rectangle(60f, 180f, 380f, 50f);
    private static final Rectangle RECT_SALIR_LOBBY = new Rectangle(490f, 60f, 300f, 44f);

    private static Rectangle rectColorLobby(int colorId) {
        return new Rectangle(60f + colorId * 295f, 560f, 270f, 90f);
    }

    // ------------------------------------------------------------------
    // Geometria virtual y layout
    // ------------------------------------------------------------------
    private static final float MUNDO_ANCHO = 1280f;
    private static final float MUNDO_ALTO = 860f;
    // Geometria: las casas ocupan su esquina y su cuadrante se compacta
    // (272 px); el espacio ganado lo ocupan unos brazos mas anchos (204 px),
    // con casillas rectangulares largas en sentido PERPENDICULAR al brazo:
    //  - brazos horizontales (izq/dcha): casilla 34 (ancho) x 68 (alto)
    //  - brazos verticales (sup/inf):    casilla 68 (ancho) x 34 (alto)
    // La rejilla logica sigue siendo 19x19: segmentos de cuadrante = 34 px,
    // segmentos centrales (columnas/filas 8-10) = 68 px. Total: 16*34+3*68 = 748.
    private static final float SEGMENTO_BORDE = 34f;
    private static final float SEGMENTO_CENTRO = 68f;
    private static final float TABLERO_X = 26f;
    private static final float TABLERO_Y = 56f;
    private static final float TABLERO_LADO = 748f;
    // Casa expandida borde con borde hasta donde llegan las casillas:
    // ocupa todo su cuadrante (8 segmentos de 34 px = 272 px).
    private static final float TAMANO_CASA = 272f;

    private static final Rectangle RECT_TIRAR = new Rectangle(815f, 638f, 205f, 40f);
    private static final Rectangle RECT_PASAR = new Rectangle(1040f, 638f, 215f, 40f);
    private static final Rectangle RECT_INFO = new Rectangle(815f, 370f, 260f, 40f);
    private static final Rectangle RECT_DESHACER = new Rectangle(1085f, 370f, 170f, 40f);

    private static final Rectangle RECT_REINICIAR = new Rectangle(440f, 300f, 190f, 46f);
    private static final Rectangle RECT_SALIR = new Rectangle(650f, 300f, 190f, 46f);

    // ------------------------------------------------------------------
    // Paleta
    // ------------------------------------------------------------------
    private static final Color FONDO = new Color(0.10f, 0.14f, 0.19f, 1f);
    private static final Color MARCO = new Color(0.33f, 0.21f, 0.14f, 1f);
    private static final Color FONDO_TABLERO = new Color(0.84f, 0.82f, 0.76f, 1f);
    private static final Color BORDE = new Color(0.16f, 0.16f, 0.17f, 0.95f);
    private static final Color CELDA_BLANCA = new Color(0.965f, 0.945f, 0.89f, 1f);
    private static final Color CELDA_GRIS = new Color(0.72f, 0.75f, 0.78f, 1f);
    private static final Color ESTRELLA = new Color(0.36f, 0.40f, 0.44f, 0.95f);
    private static final Color PANEL_FONDO = new Color(0.11f, 0.15f, 0.21f, 1f);
    private static final Color PANEL_BORDE = new Color(0.27f, 0.35f, 0.44f, 1f);
    private static final Color TEXTO_CLARO = new Color(0.94f, 0.95f, 0.97f, 1f);
    private static final Color TEXTO_SUAVE = new Color(0.70f, 0.76f, 0.83f, 1f);
    private static final Color TEXTO_OSCURO = new Color(0.10f, 0.12f, 0.15f, 1f);
    private static final Color BOTON_ACTIVO = new Color(0.16f, 0.52f, 0.72f, 1f);
    private static final Color BOTON_OK = new Color(0.18f, 0.62f, 0.36f, 1f);
    private static final Color BOTON_INACTIVO = new Color(0.25f, 0.29f, 0.34f, 1f);
    private static final Color BOTON_BORDE = new Color(0.85f, 0.90f, 0.94f, 0.85f);
    private static final Color SELECCION = new Color(1f, 0.82f, 0.23f, 1f);
    private static final Color LEGAL_FUERTE_RELLENO = new Color(0.24f, 0.95f, 0.48f, 0.34f);
    private static final Color LEGAL_FUERTE_BORDE = new Color(0.30f, 1f, 0.52f, 1f);
    private static final Color LEGAL_SUAVE_RELLENO = new Color(0.24f, 0.90f, 0.46f, 0.14f);
    private static final Color LEGAL_SUAVE_BORDE = new Color(0.30f, 0.90f, 0.50f, 0.62f);
    private static final Color BARRERA = new Color(1f, 0.72f, 0.10f, 1f);
    private static final Color CHIP_DADO = new Color(0.82f, 0.89f, 0.96f, 1f);
    private static final Color CHIP_CAPTURA = new Color(0.72f, 0.94f, 0.76f, 1f);
    private static final Color CHIP_CORONACION = new Color(0.99f, 0.86f, 0.55f, 1f);
    private static final Color CHIP_INACTIVO = new Color(0.36f, 0.40f, 0.45f, 1f);
    private static final Color OVERLAY = new Color(0.02f, 0.04f, 0.06f, 0.78f);

    private static final Color[] COLOR_CASA = {
            new Color(0.80f, 0.25f, 0.23f, 1f), // ROJO
            new Color(0.18f, 0.48f, 0.80f, 1f), // AZUL
            new Color(0.90f, 0.70f, 0.14f, 1f), // AMARILLO
            new Color(0.20f, 0.61f, 0.31f, 1f)  // VERDE
    };
    // Cuadrante (columna, fila de origen) de cada casa en la rejilla 19x19.
    // Fila 0 = abajo, columna 0 = izquierda. La casa ocupa todo el cuadrante
    // de 272 px, borde con borde con las casillas adyacentes.
    private static final int[][] CASA_GRID = {
            {0, 0},   // ROJO: abajo-izquierda
            {0, 11},  // AZUL: arriba-izquierda
            {11, 11}, // AMARILLO: arriba-derecha
            {11, 0}   // VERDE: abajo-derecha
    };
    private static final Color[] COLOR_FICHA = {
            new Color(0.90f, 0.23f, 0.21f, 1f), // ROJO
            new Color(0.12f, 0.55f, 0.92f, 1f), // AZUL
            new Color(0.99f, 0.82f, 0.16f, 1f), // AMARILLO
            new Color(0.22f, 0.70f, 0.33f, 1f)  // VERDE
    };
    private static final Color[] COLOR_FICHA_BORDE = {
            new Color(0.45f, 0.07f, 0.06f, 1f),
            new Color(0.04f, 0.22f, 0.45f, 1f),
            new Color(0.48f, 0.36f, 0.02f, 1f),
            new Color(0.06f, 0.32f, 0.13f, 1f)
    };
    private static final Color[] COLOR_TEXTO_FICHA = {
            Color.WHITE, Color.WHITE, TEXTO_OSCURO, Color.WHITE
    };

    // ------------------------------------------------------------------
    // Estado de la vista
    // ------------------------------------------------------------------
    private final Supplier<FachadaPartida> fabrica;
    private FachadaPartida partida;
    private DadosAnimados dadosAnimados;
    private ModoVista modo = ModoVista.LOCAL;
    private int puertoRed = 5050;
    private ClienteRed clienteRed;
    private ServidorPartida servidorRed;
    private Pantalla pantalla = Pantalla.MENU;
    private boolean menuRedExpandido;
    private CampoActivo campoActivo = CampoActivo.NINGUNO;
    private String textoNombreAjustes = "Jugador";
    private String textoIp = "";
    private String textoNombreUnirse = "Jugador";
    private boolean ajusteAnimacionDados = true;
    private boolean ajusteMostrarSugerencias = true;
    private boolean ajusteOrdenPorDados;
    private parchis.controlador.ResolucionOrden resolucionLocal;
    private final Dados dadosMetaOrden = new Dados();
    private final int[] valoresOrdenLocal = { -1, -1, -1, -1 };
    private String errorPantalla;
    private String ipConexion = "";
    private int secuenciaAnimadaVista;

    private OrthographicCamera camara;
    private Viewport viewport;
    private ShapeRenderer formas;
    private SpriteBatch lote;
    private BitmapFont fuente;
    private GlyphLayout layout;

    private final Vector2 puntero = new Vector2();

    // Mapeo logico -> visual (rejilla 19x19, fila 0 = abajo)
    private final int[][] celdasAnillo = new int[68][2];
    private final int[][][] celdasPasillo = new int[4][7][2];
    private final List<ZonaFicha> zonas = new ArrayList<ZonaFicha>();
    private final List<ChipVista> chips = new ArrayList<ChipVista>();
    private final List<Etiqueta> etiquetas = new ArrayList<Etiqueta>();
    private final List<String> mensajes = new ArrayList<String>();

    private int fichaSeleccionada = -1;
    private float tiempoVista;

    // Animacion de deslizamiento de fichas (solo presentacion)
    private final Map<Ficha, AnimacionDeslizamiento> deslizamientos = new HashMap<Ficha, AnimacionDeslizamiento>();
    private final Map<Ficha, float[]> objetivosVisuales = new HashMap<Ficha, float[]>();
    private final Map<Ficha, Integer> progresosVisuales = new HashMap<Ficha, Integer>();
    private static final float VELOCIDAD_DESLIZAMIENTO = 520f; // px/s del mundo

    // ------------------------------------------------------------------
    // Tipos auxiliares
    // ------------------------------------------------------------------
    private static final class ZonaFicha {
        final Ficha ficha;
        final float x;
        final float y;
        final float radio; // radio visual
        final float radioClick;

        ZonaFicha(Ficha ficha, float x, float y, float radio, float radioClick) {
            this.ficha = ficha;
            this.x = x;
            this.y = y;
            this.radio = radio;
            this.radioClick = radioClick;
        }
    }

    private static final class AnimacionDeslizamiento {
        final List<float[]> camino = new ArrayList<float[]>();
        int segmento;
        float x;
        float y;
        boolean activa;
    }

    private static final class ChipVista {
        final PiscinaMovimientos.Entrada entrada;
        final Rectangle rect;
        final String texto;

        ChipVista(PiscinaMovimientos.Entrada entrada, Rectangle rect, String texto) {
            this.entrada = entrada;
            this.rect = rect;
            this.texto = texto;
        }
    }

    private static final class Etiqueta {
        final String texto;
        final float x;
        final float y;
        final Color color;
        final float escala;

        Etiqueta(String texto, float x, float y, Color color, float escala) {
            this.texto = texto;
            this.x = x;
            this.y = y;
            this.color = color;
            this.escala = escala;
        }
    }

    private static final class DestinoVista {
        boolean esCentro;
        int col;
        int fila;
        ColorJugador colorCentro;
    }

    public VistaParchis(Supplier<FachadaPartida> fabrica) {
        this.fabrica = fabrica;
        this.partida = fabrica.get();
        inicializarMapeo();
    }

    // ------------------------------------------------------------------
    // Ciclo libGDX
    // ------------------------------------------------------------------

    @Override
    public void create() {
        camara = new OrthographicCamera();
        viewport = new FitViewport(MUNDO_ANCHO, MUNDO_ALTO, camara);
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
        dadosAnimados = new DadosAnimados(new Rectangle(230f, 240f, 340f, 340f), 72f);
        dadosAnimados.setMostrarBandeja(false); // sin superficie oscura: no tapar el tablero

        formas = new ShapeRenderer();
        lote = new SpriteBatch();
        fuente = new BitmapFont();
        layout = new GlyphLayout();

        cargarAjustes();
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyTyped(char character) {
                if (campoActivo == CampoActivo.NINGUNO || Character.isISOControl(character)) {
                    return false;
                }
                textoCampoActivo(character);
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                if (campoActivo == CampoActivo.NINGUNO) {
                    return false;
                }
                if (keycode == Input.Keys.BACKSPACE) {
                    borrarUltimoCaracter();
                    return true;
                }
                if (keycode == Input.Keys.ENTER) {
                    campoActivo = CampoActivo.NINGUNO;
                    guardarAjustes();
                    return true;
                }
                return false;
            }
        });
    }

    private void textoCampoActivo(char caracter) {
        switch (campoActivo) {
            case NOMBRE_AJUSTES:
                if (textoNombreAjustes.length() < 24) {
                    textoNombreAjustes += caracter;
                }
                break;
            case IP_UNIRSE:
                if (textoIp.length() < 30) {
                    textoIp += caracter;
                }
                break;
            case NOMBRE_UNIRSE:
                if (textoNombreUnirse.length() < 24) {
                    textoNombreUnirse += caracter;
                }
                break;
            default:
                break;
        }
    }

    private void borrarUltimoCaracter() {
        switch (campoActivo) {
            case NOMBRE_AJUSTES:
                if (!textoNombreAjustes.isEmpty()) {
                    textoNombreAjustes = textoNombreAjustes.substring(0, textoNombreAjustes.length() - 1);
                }
                break;
            case IP_UNIRSE:
                if (!textoIp.isEmpty()) {
                    textoIp = textoIp.substring(0, textoIp.length() - 1);
                }
                break;
            case NOMBRE_UNIRSE:
                if (!textoNombreUnirse.isEmpty()) {
                    textoNombreUnirse = textoNombreUnirse.substring(0, textoNombreUnirse.length() - 1);
                }
                break;
            default:
                break;
        }
    }

    private void cargarAjustes() {
        java.util.Properties propiedades = new java.util.Properties();
        try {
            java.io.File archivo = new java.io.File("ajustes.properties");
            if (archivo.exists()) {
                java.io.InputStream entrada = new java.io.FileInputStream(archivo);
                try {
                    propiedades.load(entrada);
                } finally {
                    entrada.close();
                }
            }
        } catch (java.io.IOException ignored) {
            // Sin ajustes previos: valores por defecto.
        }
        textoNombreAjustes = propiedades.getProperty("nombre", "Jugador");
        textoNombreUnirse = textoNombreAjustes;
        textoIp = propiedades.getProperty("ultimaIp", "");
        parchis.modelo.Reglas.setPuentesEnTodas(
                Boolean.parseBoolean(propiedades.getProperty("puentesEnTodas", "false")));
        ajusteAnimacionDados = Boolean.parseBoolean(
                propiedades.getProperty("animacionDados", "true"));
        ajusteMostrarSugerencias = Boolean.parseBoolean(
                propiedades.getProperty("mostrarSugerencias", "true"));
        ajusteOrdenPorDados = Boolean.parseBoolean(
                propiedades.getProperty("ordenPorDados", "false"));
    }

    private void guardarAjustes() {
        java.util.Properties propiedades = new java.util.Properties();
        propiedades.setProperty("nombre", textoNombreAjustes);
        propiedades.setProperty("ultimaIp", textoIp);
        propiedades.setProperty("puentesEnTodas",
                Boolean.toString(parchis.modelo.Reglas.isPuentesEnTodas()));
        propiedades.setProperty("animacionDados", Boolean.toString(ajusteAnimacionDados));
        propiedades.setProperty("mostrarSugerencias", Boolean.toString(ajusteMostrarSugerencias));
        propiedades.setProperty("ordenPorDados", Boolean.toString(ajusteOrdenPorDados));
        try {
            java.io.OutputStream salida = new java.io.FileOutputStream("ajustes.properties");
            try {
                propiedades.store(salida, "Parchis Cubano - ajustes de sesion");
            } finally {
                salida.close();
            }
        } catch (java.io.IOException ignored) {
            // Persistencia best-effort en esta sesion.
        }
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render() {
        Gdx.gl.glClearColor(FONDO.r, FONDO.g, FONDO.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        viewport.apply();
        camara.update();
        formas.setProjectionMatrix(camara.combined);
        lote.setProjectionMatrix(camara.combined);
        tiempoVista += Gdx.graphics.getDeltaTime();

        if (pantalla == Pantalla.LOBBY) {
            procesarEntradaLobby();
            ProtocoloRed.LobbyRed lobby = clienteRed != null ? clienteRed.getLobby() : null;
            if (lobby != null && lobby.iniciado && partida != null && !partida.isTerminada()) {
                pantalla = Pantalla.JUEGO;
                secuenciaAnimadaVista = partida.getSecuenciaTirada();
                agregarMensaje("Partida iniciada.");
            } else {
                dadosAnimados.actualizar(Gdx.graphics.getDeltaTime());
                procesarTiradaOrdenAnimada();
                dibujarLobby();
                dadosAnimados.dibujar(formas);
                return;
            }
        } else if (pantalla != Pantalla.JUEGO) {
            procesarEntradaMenu();
            dibujarPantallaMenu();
            return;
        }

        procesarEntrada();
        dadosAnimados.actualizar(Gdx.graphics.getDeltaTime());
        actualizarAnimacionesFichas(Gdx.graphics.getDeltaTime());
        procesarEventosRemotos();

        actualizarZonasFichas();
        actualizarChips();

        dibujarTableroBase();
        dibujarResaltadosLegales();
        dibujarFichas();
        dibujarPanel();
        dibujarTextosTablero();
        dibujarTextosPanel();
        dadosAnimados.dibujar(formas);
        dibujarOverlayVictoria();
    }

    @Override
    public void dispose() {
        if (clienteRed != null) {
            clienteRed.cerrar();
        }
        if (servidorRed != null) {
            servidorRed.stop();
        }
        if (formas != null) {
            formas.dispose();
        }
        if (lote != null) {
            lote.dispose();
        }
        if (fuente != null) {
            fuente.dispose();
        }
    }

    // ------------------------------------------------------------------
    // Lobby de red y eventos remotos (Fase 3)
    // ------------------------------------------------------------------

    private void procesarTiradaOrdenAnimada() {
        if (clienteRed == null) {
            return;
        }
        int secuencia = clienteRed.getUltimaTiradaOrdenSecuencia();
        if (secuencia > secuenciaAnimadaVista && clienteRed.getUltimaTiradaOrdenColor() >= 0) {
            secuenciaAnimadaVista = secuencia;
            if (ajusteAnimacionDados && !dadosAnimados.estaAnimando()) {
                dadosAnimados.lanzar(new ResultadoDados(
                        clienteRed.getUltimaTiradaOrdenValor(), 0), null);
                destinarDadosACasa(clienteRed.getUltimaTiradaOrdenColor());
            }
        }
    }

    private void procesarEventosRemotos() {
        for (EventoPartida evento : partida.drenarEventosPendientes()) {
            agregarMensaje(evento.getMensaje());
        }
        int secuencia = partida.getSecuenciaTirada();
        if (secuencia > secuenciaAnimadaVista) {
            secuenciaAnimadaVista = secuencia;
            ResultadoDados tirada = partida.getUltimaTirada();
            if (tirada != null && !partida.isTerminada()) {
                if (ajusteAnimacionDados && !dadosAnimados.estaAnimando()) {
                    dadosAnimados.lanzar(tirada, null);
                    int jugadorTirada = partida.getUltimaTiradaJugadorId();
                    if (jugadorTirada >= 0) {
                        destinarDadosACasa(jugadorTirada);
                    }
                } else if (!ajusteAnimacionDados) {
                    dadosAnimados.ocultar();
                }
            }
        }
    }

    private void destinarDadosACasa(int jugadorId) {
        Rectangle casa = rectCasa(ColorJugador.values()[jugadorId]);
        float centroX = casa.x + casa.width / 2f;
        float centroY = casa.y + casa.height / 2f;
        dadosAnimados.establecerDestinoAlPosarse(centroX - 44f, centroY, centroX + 44f, centroY);
    }

    private int duenoDelColor(ProtocoloRed.LobbyRed lobby, int colorId) {
        if (lobby == null) {
            return -1;
        }
        for (ProtocoloRed.ConexionInfo conexion : lobby.conexiones) {
            if (conexion.colores.contains(Integer.valueOf(colorId))) {
                return conexion.id;
            }
        }
        return -1;
    }

    private int contarColoresActivos(ProtocoloRed.LobbyRed lobby) {
        if (lobby == null) {
            return 0;
        }
        java.util.HashSet<Integer> activos = new java.util.HashSet<Integer>();
        for (ProtocoloRed.ConexionInfo conexion : lobby.conexiones) {
            activos.addAll(conexion.colores);
        }
        return activos.size();
    }

    private void procesarEntradaLobby() {
        if (!Gdx.input.justTouched()) {
            return;
        }
        Vector2 p = obtenerPuntero();
        if (RECT_ATRAS.contains(p.x, p.y)) {
            salirRedAMenu();
            return;
        }
        if (clienteRed == null || !clienteRed.isConectado()) {
            if (RECT_SALIR_LOBBY.contains(p.x, p.y)) {
                Gdx.app.exit();
            }
            return;
        }
        ProtocoloRed.LobbyRed lobby = clienteRed.getLobby();
        for (int colorId = 0; colorId < 4; colorId++) {
            if (rectColorLobby(colorId).contains(p.x, p.y)) {
                int dueno = duenoDelColor(lobby, colorId);
                if (dueno < 0) {
                    clienteRed.reclamarColor(colorId);
                } else if (dueno == clienteRed.getMiConexionId()) {
                    clienteRed.liberarColor(colorId);
                }
                return;
            }
        }
        if (RECT_PUENTES.contains(p.x, p.y) && lobby != null && !lobby.iniciado) {
            clienteRed.enviarOpcionPuentes(!lobby.puentesEnTodas);
            return;
        }
        if (RECT_ORDEN_LOBBY.contains(p.x, p.y) && lobby != null && !lobby.iniciado
                && !lobby.ordenEnCurso) {
            clienteRed.enviarOpcionOrden(!lobby.ordenPorDados);
            return;
        }
        if (RECT_TIRAR_ORDEN.contains(p.x, p.y) && lobby != null && lobby.ordenEnCurso
                && lobby.colorEsperandoOrden >= 0
                && clienteRed.getMisColores().contains(Integer.valueOf(lobby.colorEsperandoOrden))
                && !dadosAnimados.estaAnimando()) {
            int valorOrden = dadosMetaOrden.tirarUnico().getDado1();
            clienteRed.enviarTiradaOrden(lobby.colorEsperandoOrden, valorOrden);
            return;
        }
        if (RECT_INICIAR.contains(p.x, p.y) && lobby != null && !lobby.iniciado
                && contarColoresActivos(lobby) >= 2) {
            clienteRed.iniciarPartida();
            return;
        }
        if (RECT_SALIR_LOBBY.contains(p.x, p.y)) {
            Gdx.app.exit();
        }
    }

    private void dibujarLobby() {
        ProtocoloRed.LobbyRed lobby = clienteRed != null ? clienteRed.getLobby() : null;
        int miId = clienteRed != null ? clienteRed.getMiConexionId() : -1;

        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(PANEL_FONDO);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        for (int colorId = 0; colorId < 4; colorId++) {
            Rectangle r = rectColorLobby(colorId);
            int dueno = duenoDelColor(lobby, colorId);
            Color base = COLOR_CASA[colorId].cpy();
            if (dueno >= 0 && dueno != miId) {
                base.lerp(Color.DARK_GRAY, 0.35f);
            }
            formas.setColor(base);
            formas.rect(r.x, r.y, r.width, r.height);
            if (dueno == miId && miId >= 0) {
                formas.setColor(SELECCION);
                formas.rect(r.x, r.y, r.width, 6f);
            }
        }
        boolean puedeIniciar = lobby != null && !lobby.iniciado && contarColoresActivos(lobby) >= 2;
        boolean puedeTirarOrden = lobby != null && lobby.ordenEnCurso && lobby.colorEsperandoOrden >= 0
                && clienteRed != null
                && clienteRed.getMisColores().contains(Integer.valueOf(lobby.colorEsperandoOrden));
        dibujarBotonAtras();
        dibujarBotonFondo(RECT_PUENTES, lobby != null && !lobby.iniciado, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_ORDEN_LOBBY, lobby != null && !lobby.iniciado && !lobby.ordenEnCurso,
                BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_TIRAR_ORDEN, puedeTirarOrden, BOTON_OK, false);
        dibujarBotonFondo(RECT_INICIAR, puedeIniciar, BOTON_OK, false);
        dibujarBotonFondo(RECT_SALIR_LOBBY, true, BOTON_ACTIVO, false);
        formas.end();

        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(1.5f);
        formas.setColor(BOTON_BORDE);
        for (int colorId = 0; colorId < 4; colorId++) {
            Rectangle r = rectColorLobby(colorId);
            formas.rect(r.x, r.y, r.width, r.height);
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();

        lote.begin();
        izquierdaArriba("Lobby de partida", 150f, 830f, TEXTO_CLARO, 1.8f);
        String modoTxt = modo == ModoVista.HOST
                ? "Eres el host (puerto " + (servidorRed != null ? servidorRed.getPuerto() : puertoRed) + ")"
                : "Conectado a " + ipConexion + ":" + puertoRed;
        izquierdaArriba(modoTxt + "  ·  Conexion #" + miId, 160f, 772f, TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Toca un color para reclamarlo o liberarlo (puedes controlar varios).",
                60f, 740f, TEXTO_SUAVE, 1.0f);
        for (int colorId = 0; colorId < 4; colorId++) {
            Rectangle r = rectColorLobby(colorId);
            int dueno = duenoDelColor(lobby, colorId);
            String estado = dueno < 0 ? "Libre"
                    : (dueno == miId ? "Tuyo" : "Conexion #" + dueno);
            if (lobby != null && lobby.ultimosValoresOrden[colorId] >= 0) {
                estado += " · dado " + lobby.ultimosValoresOrden[colorId];
            }
            Color texto = colorId == ColorJugador.AMARILLO.ordinal() ? TEXTO_OSCURO : TEXTO_CLARO;
            izquierdaArriba("J" + (colorId + 1) + " " + ColorJugador.values()[colorId].getNombre().toUpperCase(),
                    r.x + 16f, r.y + r.height - 12f, texto, 1.15f);
            izquierdaArriba(estado, r.x + 16f, r.y + r.height - 42f, texto, 1.0f);
        }
        float y = 520f;
        izquierdaArriba("Conexiones:", 60f, y, TEXTO_CLARO, 1.05f);
        y -= 22f;
        if (lobby != null) {
            for (ProtocoloRed.ConexionInfo conexion : lobby.conexiones) {
                StringBuilder sb = new StringBuilder();
                sb.append("Conexion #").append(conexion.id);
                if (conexion.nombre != null && !conexion.nombre.isEmpty()) {
                    sb.append(" (").append(conexion.nombre).append(")");
                }
                sb.append(conexion.conectado ? "" : " [desconectado]");
                sb.append(": ");
                if (conexion.colores.isEmpty()) {
                    sb.append("sin colores");
                } else {
                    for (int i = 0; i < conexion.colores.size(); i++) {
                        if (i > 0) {
                            sb.append(", ");
                        }
                        sb.append("J").append(conexion.colores.get(i).intValue() + 1);
                    }
                }
                izquierdaArriba(sb.toString(), 60f, y, TEXTO_SUAVE, 1.0f);
                y -= 20f;
            }
        }
        izquierdaArriba("Colores activos: " + contarColoresActivos(lobby) + " / 4 (minimo 2 para iniciar)",
                60f, 300f, TEXTO_CLARO, 1.05f);
        if (lobby != null && lobby.iniciado) {
            izquierdaArriba("Partida iniciada en el host.", 60f, 275f, TEXTO_SUAVE, 1.0f);
        }
        if (clienteRed != null && clienteRed.getUltimoErrorLobby() != null) {
            izquierdaArriba(clienteRed.getUltimoErrorLobby(), 60f, 250f,
                    new Color(1f, 0.55f, 0.45f, 1f), 0.95f);
        }
        centroTexto(lobby != null && lobby.puentesEnTodas
                        ? "Puentes: en todas las casillas"
                        : "Puentes: solo en seguras",
                RECT_PUENTES.x + RECT_PUENTES.width / 2f,
                RECT_PUENTES.y + RECT_PUENTES.height / 2f,
                lobby != null && !lobby.iniciado ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        centroTexto("Atras", RECT_ATRAS.x + RECT_ATRAS.width / 2f,
                RECT_ATRAS.y + RECT_ATRAS.height / 2f, TEXTO_CLARO, 1.0f);
        centroTexto(lobby != null && lobby.ordenPorDados
                        ? "Orden por dados [SI]"
                        : "Orden por dados [NO]",
                RECT_ORDEN_LOBBY.x + RECT_ORDEN_LOBBY.width / 2f,
                RECT_ORDEN_LOBBY.y + RECT_ORDEN_LOBBY.height / 2f,
                lobby != null && !lobby.iniciado && !lobby.ordenEnCurso ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        if (lobby != null && lobby.ordenEnCurso && lobby.colorEsperandoOrden >= 0) {
            izquierdaArriba("Tirada de orden: espera a "
                    + DespachadorLocal.etiquetaJugador(lobby.colorEsperandoOrden) + "...",
                    60f, 275f, TEXTO_CLARO, 1.0f);
        }
        centroTexto("Tirar dado de orden", RECT_TIRAR_ORDEN.x + RECT_TIRAR_ORDEN.width / 2f,
                RECT_TIRAR_ORDEN.y + RECT_TIRAR_ORDEN.height / 2f,
                puedeTirarOrden ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        centroTexto("Iniciar partida", RECT_INICIAR.x + RECT_INICIAR.width / 2f,
                RECT_INICIAR.y + RECT_INICIAR.height / 2f,
                puedeIniciar ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        centroTexto("Salir", RECT_SALIR_LOBBY.x + RECT_SALIR_LOBBY.width / 2f,
                RECT_SALIR_LOBBY.y + RECT_SALIR_LOBBY.height / 2f, TEXTO_CLARO, 1.0f);
        lote.end();
    }

    private void iniciarPartidaLocal() {
        modo = ModoVista.LOCAL;
        if (ajusteOrdenPorDados) {
            resolucionLocal = new parchis.controlador.ResolucionOrden(
                    java.util.Arrays.asList(ColorJugador.values()));
            java.util.Arrays.fill(valoresOrdenLocal, -1);
            pantalla = Pantalla.ORDEN;
            campoActivo = CampoActivo.NINGUNO;
            return;
        }
        reiniciarPartida();
        pantalla = Pantalla.JUEGO;
        campoActivo = CampoActivo.NINGUNO;
    }

    private void tirarOrdenLocal() {
        if (resolucionLocal == null || resolucionLocal.terminada()
                || dadosAnimados.estaAnimando()) {
            return;
        }
        ColorJugador color = resolucionLocal.siguienteEnTirar();
        if (color == null) {
            return;
        }
        int valor = dadosMetaOrden.tirarUnico().getDado1();
        valoresOrdenLocal[color.ordinal()] = valor;
        if (ajusteAnimacionDados) {
            dadosAnimados.lanzar(new ResultadoDados(valor, 0), null);
            destinarDadosACasa(color.ordinal());
        }
        resolucionLocal.registrarTirada(color, valor);
        if (resolucionLocal.terminada()) {
            java.util.List<ColorJugador> orden = resolucionLocal.getOrdenResuelto();
            partida = new DespachadorLocal(new GestorPartida(new Dados(),
                    orden.toArray(new ColorJugador[0])));
            deslizamientos.clear();
            objetivosVisuales.clear();
            progresosVisuales.clear();
            limpiarSeleccion();
            mensajes.clear();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < orden.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append("J").append(orden.get(i).ordinal() + 1);
            }
            agregarMensaje("Orden de turno por dados: " + sb.toString() + ".");
            agregarMensaje("Nueva partida. Turno de "
                    + DespachadorLocal.etiquetaJugador(orden.get(0).ordinal())
                    + ". Pulsa Tirar dados.");
            secuenciaAnimadaVista = 0;
            pantalla = Pantalla.JUEGO;
        }
    }

    private void iniciarHost() {
        servidorRed = new ServidorPartida(puertoRed);
        if (!servidorRed.start()) {
            errorPantalla = "No se pudo abrir el servidor en el puerto " + puertoRed + ".";
            servidorRed = null;
            return;
        }
        modo = ModoVista.HOST;
        conectarCliente("127.0.0.1", servidorRed.getPuerto(), textoNombreAjustes);
    }

    private void conectarDesdeUnirse() {
        String ip = textoIp.trim().isEmpty() ? "127.0.0.1" : textoIp.trim();
        String nombre = textoNombreUnirse.trim().isEmpty() ? textoNombreAjustes : textoNombreUnirse.trim();
        modo = ModoVista.CLIENTE;
        if (conectarCliente(ip, puertoRed, nombre)) {
            textoNombreAjustes = nombre;
            textoIp = ip;
            guardarAjustes();
        }
    }

    private boolean conectarCliente(String ip, int puerto, String nombre) {
        ipConexion = ip;
        clienteRed = new ClienteRed();
        if (clienteRed.conectar(ip, puerto, nombre)) {
            partida = clienteRed.getFachada();
            pantalla = Pantalla.LOBBY;
            errorPantalla = null;
            campoActivo = CampoActivo.NINGUNO;
            return true;
        }
        errorPantalla = clienteRed.getUltimoErrorLobby();
        return false;
    }

    private void salirRedAMenu() {
        if (clienteRed != null) {
            clienteRed.cerrar();
            clienteRed = null;
        }
        if (servidorRed != null) {
            servidorRed.stop();
            servidorRed = null;
        }
        modo = ModoVista.LOCAL;
        pantalla = Pantalla.MENU;
        menuRedExpandido = false;
        campoActivo = CampoActivo.NINGUNO;
        errorPantalla = null;
    }

    private void procesarEntradaMenu() {
        if (!Gdx.input.justTouched()) {
            return;
        }
        Vector2 p = obtenerPuntero();
        if (pantalla == Pantalla.ORDEN) {
            if (dadosAnimados.estaAnimando()) {
                return;
            }
            if (RECT_ATRAS.contains(p.x, p.y)) {
                pantalla = Pantalla.MENU;
                menuRedExpandido = false;
            } else if (RECT_TIRAR_ORDEN.contains(p.x, p.y)) {
                tirarOrdenLocal();
            }
            return;
        }
        if (pantalla == Pantalla.MENU) {
            if (RECT_GEAR.contains(p.x, p.y)) {
                pantalla = Pantalla.AJUSTES;
                campoActivo = CampoActivo.NINGUNO;
            } else if (RECT_HOTSEAT.contains(p.x, p.y)) {
                iniciarPartidaLocal();
            } else if (!menuRedExpandido && RECT_ENRED.contains(p.x, p.y)) {
                menuRedExpandido = true;
            } else if (menuRedExpandido && RECT_HOST_BTN.contains(p.x, p.y)) {
                iniciarHost();
            } else if (menuRedExpandido && RECT_UNIRSE_BTN.contains(p.x, p.y)) {
                textoNombreUnirse = textoNombreAjustes;
                pantalla = Pantalla.UNIRSE;
                campoActivo = CampoActivo.NINGUNO;
            }
            return;
        }
        if (RECT_ATRAS.contains(p.x, p.y)) {
            if (pantalla == Pantalla.AJUSTES) {
                guardarAjustes();
            }
            campoActivo = CampoActivo.NINGUNO;
            pantalla = Pantalla.MENU;
            if (pantalla == Pantalla.MENU) {
                menuRedExpandido = false;
            }
            return;
        }
        if (pantalla == Pantalla.AJUSTES) {
            if (RECT_CAMPO_NOMBRE_AJ.contains(p.x, p.y)) {
                campoActivo = CampoActivo.NOMBRE_AJUSTES;
            } else if (RECT_AJUSTE_PUENTES.contains(p.x, p.y)) {
                parchis.modelo.Reglas.setPuentesEnTodas(!parchis.modelo.Reglas.isPuentesEnTodas());
                guardarAjustes();
            } else if (RECT_AJUSTE_ANIM.contains(p.x, p.y)) {
                ajusteAnimacionDados = !ajusteAnimacionDados;
                guardarAjustes();
            } else if (RECT_AJUSTE_SUGER.contains(p.x, p.y)) {
                ajusteMostrarSugerencias = !ajusteMostrarSugerencias;
                guardarAjustes();
            } else if (RECT_AJUSTE_ORDEN.contains(p.x, p.y)) {
                ajusteOrdenPorDados = !ajusteOrdenPorDados;
                guardarAjustes();
            } else {
                campoActivo = CampoActivo.NINGUNO;
            }
            return;
        }
        if (pantalla == Pantalla.UNIRSE) {
            if (RECT_CAMPO_IP.contains(p.x, p.y)) {
                campoActivo = CampoActivo.IP_UNIRSE;
            } else if (RECT_CAMPO_NOMBRE_UN.contains(p.x, p.y)) {
                campoActivo = CampoActivo.NOMBRE_UNIRSE;
            } else if (RECT_CONECTAR.contains(p.x, p.y)) {
                conectarDesdeUnirse();
            } else {
                campoActivo = CampoActivo.NINGUNO;
            }
        }
    }

    private void dibujarPantallaMenu() {
        if (pantalla == Pantalla.AJUSTES) {
            dibujarAjustes();
        } else if (pantalla == Pantalla.UNIRSE) {
            dibujarUnirse();
        } else if (pantalla == Pantalla.ORDEN) {
            dibujarOrdenLocal();
        } else {
            dibujarMenuPrincipal();
        }
    }

    private void dibujarOrdenLocal() {
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(PANEL_FONDO);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        dibujarBotonAtras();
        boolean puedeTirar = resolucionLocal != null && !resolucionLocal.terminada()
                && !dadosAnimados.estaAnimando();
        dibujarBotonFondo(RECT_TIRAR_ORDEN, puedeTirar, BOTON_OK, false);
        formas.end();

        lote.begin();
        centroTexto("Atras", RECT_ATRAS.x + RECT_ATRAS.width / 2f,
                RECT_ATRAS.y + RECT_ATRAS.height / 2f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Orden de turno por dados", 160f, 830f, TEXTO_CLARO, 1.6f);
        ColorJugador siguiente = resolucionLocal == null ? null : resolucionLocal.siguienteEnTirar();
        String prompt = siguiente == null ? "Resolviendo..."
                : "Tira el dado de " + DespachadorLocal.etiquetaJugador(siguiente.ordinal());
        izquierdaArriba(prompt, 60f, 760f, TEXTO_SUAVE, 1.15f);
        float y = 690f;
        for (ColorJugador color : ColorJugador.values()) {
            int valor = valoresOrdenLocal[color.ordinal()];
            izquierdaArriba("J" + (color.ordinal() + 1) + " " + color.getNombre() + ": "
                    + (valor < 0 ? "-" : String.valueOf(valor)), 60f, y, TEXTO_CLARO, 1.1f);
            y -= 26f;
        }
        if (resolucionLocal != null && !resolucionLocal.getOrdenResuelto().isEmpty()) {
            StringBuilder sb = new StringBuilder("Orden hasta ahora: ");
            java.util.List<ColorJugador> parcial = resolucionLocal.getOrdenResuelto();
            for (int i = 0; i < parcial.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append("J").append(parcial.get(i).ordinal() + 1);
            }
            izquierdaArriba(sb.toString(), 60f, y - 6f, TEXTO_SUAVE, 1.0f);
        }
        izquierdaArriba("El mayor sale primero; los empates vuelven a tirar entre ellos.",
                60f, 300f, TEXTO_SUAVE, 1.0f);
        centroTexto("Tirar dado de orden", RECT_TIRAR_ORDEN.x + RECT_TIRAR_ORDEN.width / 2f,
                RECT_TIRAR_ORDEN.y + RECT_TIRAR_ORDEN.height / 2f,
                puedeTirar ? TEXTO_CLARO : TEXTO_SUAVE, 1.1f);
        lote.end();
        dadosAnimados.dibujar(formas);
    }

    private void dibujarBotonAtras() {
        dibujarBotonFondo(RECT_ATRAS, true, BOTON_ACTIVO, false);
    }

    private void dibujarCampo(Rectangle rect, String texto, boolean activo) {
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(0.07f, 0.09f, 0.12f, 1f);
        formas.rect(rect.x, rect.y, rect.width, rect.height);
        formas.end();
        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(activo ? 2.6f : 1.2f);
        formas.setColor(activo ? SELECCION : BOTON_BORDE);
        formas.rect(rect.x, rect.y, rect.width, rect.height);
        Gdx.gl.glLineWidth(1f);
        formas.end();
        lote.begin();
        String visible = texto;
        if (activo && (int) (tiempoVista * 2f) % 2 == 0) {
            visible = texto + "_";
        }
        izquierdaArriba(visible, rect.x + 14f, rect.y + rect.height - 10f, TEXTO_CLARO, 1.05f);
        lote.end();
    }

    private void dibujarMenuPrincipal() {
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(PANEL_FONDO);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        // Engranaje de ajustes (circulo dentado simplificado)
        formas.setColor(new Color(0.62f, 0.65f, 0.68f, 1f));
        formas.circle(1215f, 815f, 15f, 24);
        formas.setColor(new Color(0.30f, 0.33f, 0.37f, 1f));
        formas.circle(1215f, 815f, 7f, 20);
        dibujarBotonFondo(RECT_HOTSEAT, true, BOTON_OK, false);
        dibujarBotonFondo(RECT_ENRED, true, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_HOST_BTN, true, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_UNIRSE_BTN, true, BOTON_ACTIVO, false);
        formas.end();

        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(2.6f);
        formas.setColor(new Color(0.62f, 0.65f, 0.68f, 1f));
        for (int i = 0; i < 8; i++) {
            double angulo = i * Math.PI / 4.0;
            formas.line(1215f + (float) Math.cos(angulo) * 10f, 815f + (float) Math.sin(angulo) * 10f,
                    1215f + (float) Math.cos(angulo) * 19f, 815f + (float) Math.sin(angulo) * 19f);
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();

        lote.begin();
        centroTexto("Parchis Cubano", 640f, 760f, TEXTO_CLARO, 2.2f);
        centroTexto("Hotseat", RECT_HOTSEAT.x + RECT_HOTSEAT.width / 2f,
                RECT_HOTSEAT.y + RECT_HOTSEAT.height / 2f, TEXTO_CLARO, 1.15f);
        if (!menuRedExpandido) {
            centroTexto("En Red", RECT_ENRED.x + RECT_ENRED.width / 2f,
                    RECT_ENRED.y + RECT_ENRED.height / 2f, TEXTO_CLARO, 1.15f);
        } else {
            centroTexto("Host", RECT_HOST_BTN.x + RECT_HOST_BTN.width / 2f,
                    RECT_HOST_BTN.y + RECT_HOST_BTN.height / 2f, TEXTO_CLARO, 1.15f);
            centroTexto("Unirse", RECT_UNIRSE_BTN.x + RECT_UNIRSE_BTN.width / 2f,
                    RECT_UNIRSE_BTN.y + RECT_UNIRSE_BTN.height / 2f, TEXTO_CLARO, 1.15f);
        }
        if (errorPantalla != null) {
            centroTexto(errorPantalla, 640f, 360f, new Color(1f, 0.55f, 0.45f, 1f), 1.0f);
        }
        lote.end();
    }

    private void dibujarAjustes() {
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(PANEL_FONDO);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        dibujarBotonAtras();
        dibujarBotonFondo(RECT_AJUSTE_PUENTES, true, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_AJUSTE_ANIM, true, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_AJUSTE_SUGER, true, BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_AJUSTE_ORDEN, true, BOTON_ACTIVO, false);
        formas.end();

        dibujarCampo(RECT_CAMPO_NOMBRE_AJ, textoNombreAjustes,
                campoActivo == CampoActivo.NOMBRE_AJUSTES);

        lote.begin();
        centroTexto("Atras", RECT_ATRAS.x + RECT_ATRAS.width / 2f,
                RECT_ATRAS.y + RECT_ATRAS.height / 2f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Ajustes", 160f, 830f, TEXTO_CLARO, 1.8f);
        izquierdaArriba("Nombre de este dispositivo en partidas en red:", 340f, 715f, TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Reglas:", 340f, 600f, TEXTO_CLARO, 1.15f);
        centroTexto(parchis.modelo.Reglas.isPuentesEnTodas()
                        ? "Puentes: en todas las casillas [SI]"
                        : "Puentes: en todas las casillas [NO]",
                RECT_AJUSTE_PUENTES.x + RECT_AJUSTE_PUENTES.width / 2f,
                RECT_AJUSTE_PUENTES.y + RECT_AJUSTE_PUENTES.height / 2f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Por defecto: puentes solo en seguras (grises/de color). En blancas se cruza pero no se aterriza.",
                340f, 485f, TEXTO_SUAVE, 0.9f);
        izquierdaArriba("Vista:", 340f, 390f, TEXTO_CLARO, 1.15f);
        centroTexto(ajusteAnimacionDados ? "Animacion de dados [SI]" : "Animacion de dados [NO]",
                RECT_AJUSTE_ANIM.x + RECT_AJUSTE_ANIM.width / 2f,
                RECT_AJUSTE_ANIM.y + RECT_AJUSTE_ANIM.height / 2f, TEXTO_CLARO, 1.0f);
        centroTexto(ajusteMostrarSugerencias ? "Mostrar sugerencias de destino [SI]"
                        : "Mostrar sugerencias de destino [NO]",
                RECT_AJUSTE_SUGER.x + RECT_AJUSTE_SUGER.width / 2f,
                RECT_AJUSTE_SUGER.y + RECT_AJUSTE_SUGER.height / 2f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Fijas (sin opcion): maximo 2 por casilla, inmovilidad, dado unico en el pasillo.",
                340f, 290f, TEXTO_SUAVE, 0.9f);
        izquierdaArriba("Orden de turno tirando un dado cada jugador (mayor primero; empates re-tiran):", 340f, 250f, TEXTO_SUAVE, 0.9f);
        centroTexto(ajusteOrdenPorDados ? "Orden por dados [SI]" : "Orden por dados [NO]",
                RECT_AJUSTE_ORDEN.x + RECT_AJUSTE_ORDEN.width / 2f,
                RECT_AJUSTE_ORDEN.y + RECT_AJUSTE_ORDEN.height / 2f, TEXTO_CLARO, 1.0f);
        lote.end();
    }

    private void dibujarUnirse() {
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(PANEL_FONDO);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        dibujarBotonAtras();
        dibujarBotonFondo(RECT_CONECTAR, true, BOTON_OK, false);
        formas.end();

        dibujarCampo(RECT_CAMPO_IP, textoIp, campoActivo == CampoActivo.IP_UNIRSE);
        dibujarCampo(RECT_CAMPO_NOMBRE_UN, textoNombreUnirse, campoActivo == CampoActivo.NOMBRE_UNIRSE);

        lote.begin();
        centroTexto("Atras", RECT_ATRAS.x + RECT_ATRAS.width / 2f,
                RECT_ATRAS.y + RECT_ATRAS.height / 2f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Unirse a partida", 160f, 830f, TEXTO_CLARO, 1.8f);
        izquierdaArriba("Direccion IP del host:", 340f, 675f, TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Tu nombre:", 340f, 565f, TEXTO_SUAVE, 1.0f);
        centroTexto("Conectar", RECT_CONECTAR.x + RECT_CONECTAR.width / 2f,
                RECT_CONECTAR.y + RECT_CONECTAR.height / 2f, TEXTO_CLARO, 1.1f);
        if (errorPantalla != null) {
            centroTexto(errorPantalla, 640f, 300f, new Color(1f, 0.55f, 0.45f, 1f), 1.0f);
        }
        if (clienteRed != null && clienteRed.getUltimoErrorLobby() != null) {
            centroTexto(clienteRed.getUltimoErrorLobby(), 640f, 270f,
                    new Color(1f, 0.55f, 0.45f, 1f), 0.95f);
        }
        lote.end();
    }

    // ------------------------------------------------------------------
    // Mapeo logico -> rejilla visual (19x19, fila 0 abajo)
    // ------------------------------------------------------------------

    private void inicializarMapeo() {
        // Anillo en recorrido ANTIHORARIO (indice creciente = giro contrario
        // a las manecillas del reloj). El indice 0 es el conector del brazo
        // izquierdo; las salidas quedan en 5 (ROJO, numero 6), 22 (VERDE, 23),
        // 39 (AMARILLO, 40) y 56 (AZUL, 57).
        int idx = 0;
        celdasAnillo[idx][0] = 0;
        celdasAnillo[idx][1] = 9;
        idx++; // 0: conector izquierdo
        for (int col = 0; col <= 7; col++) { // 1..8: fila inferior izquierda hacia el este
            celdasAnillo[idx][0] = col;
            celdasAnillo[idx][1] = 8;
            idx++;
        }
        for (int fila = 7; fila >= 0; fila--) { // 9..16: columna izquierda inferior hacia el sur
            celdasAnillo[idx][0] = 8;
            celdasAnillo[idx][1] = fila;
            idx++;
        }
        celdasAnillo[idx][0] = 9;
        celdasAnillo[idx][1] = 0;
        idx++; // 17: conector inferior
        for (int fila = 0; fila <= 7; fila++) { // 18..25: columna derecha inferior hacia el norte
            celdasAnillo[idx][0] = 10;
            celdasAnillo[idx][1] = fila;
            idx++;
        }
        for (int col = 11; col <= 18; col++) { // 26..33: fila inferior derecha hacia el este
            celdasAnillo[idx][0] = col;
            celdasAnillo[idx][1] = 8;
            idx++;
        }
        celdasAnillo[idx][0] = 18;
        celdasAnillo[idx][1] = 9;
        idx++; // 34: conector derecho
        for (int col = 18; col >= 11; col--) { // 35..42: fila superior derecha hacia el oeste
            celdasAnillo[idx][0] = col;
            celdasAnillo[idx][1] = 10;
            idx++;
        }
        for (int fila = 11; fila <= 18; fila++) { // 43..50: columna derecha superior hacia el norte
            celdasAnillo[idx][0] = 10;
            celdasAnillo[idx][1] = fila;
            idx++;
        }
        celdasAnillo[idx][0] = 9;
        celdasAnillo[idx][1] = 18;
        idx++; // 51: conector superior
        for (int fila = 18; fila >= 11; fila--) { // 52..59: columna izquierda superior hacia el sur
            celdasAnillo[idx][0] = 8;
            celdasAnillo[idx][1] = fila;
            idx++;
        }
        for (int col = 7; col >= 0; col--) { // 60..67: fila superior izquierda hacia el oeste
            celdasAnillo[idx][0] = col;
            celdasAnillo[idx][1] = 10;
            idx++;
        }

        // Pasillos (7 casillas por color desde el conector exterior hacia el centro).
        for (int i = 0; i < 7; i++) {
            celdasPasillo[0][i][0] = 1 + i; // ROJO: fila 9 hacia el centro
            celdasPasillo[0][i][1] = 9;
            celdasPasillo[1][i][0] = 9;     // AZUL: columna 9 hacia abajo
            celdasPasillo[1][i][1] = 17 - i;
            celdasPasillo[2][i][0] = 17 - i; // AMARILLO: fila 9 hacia la izquierda
            celdasPasillo[2][i][1] = 9;
            celdasPasillo[3][i][0] = 9;     // VERDE: columna 9 hacia arriba
            celdasPasillo[3][i][1] = 1 + i;
        }
    }

    private static float anchoColumna(int col) {
        return (col >= 8 && col <= 10) ? SEGMENTO_CENTRO : SEGMENTO_BORDE;
    }

    private static float altoFila(int fila) {
        return (fila >= 8 && fila <= 10) ? SEGMENTO_CENTRO : SEGMENTO_BORDE;
    }

    private static float xColumna(int col) {
        float x = TABLERO_X;
        for (int i = 0; i < col; i++) {
            x += anchoColumna(i);
        }
        return x;
    }

    private static float yFila(int fila) {
        float y = TABLERO_Y;
        for (int i = 0; i < fila; i++) {
            y += altoFila(i);
        }
        return y;
    }

    private Rectangle rectCelda(int col, int fila) {
        return new Rectangle(xColumna(col), yFila(fila), anchoColumna(col), altoFila(fila));
    }

    private Rectangle rectCuadrante(ColorJugador color) {
        int[] g = CASA_GRID[color.ordinal()];
        float x0 = xColumna(g[0]);
        float y0 = yFila(g[1]);
        return new Rectangle(x0, y0, xColumna(g[0] + 8) - x0, yFila(g[1] + 8) - y0);
    }

    private Rectangle rectCasa(ColorJugador color) {
        // Casa expandida borde con borde: ocupa todo su cuadrante, desde la
        // esquina exterior del tablero hasta donde llegan las casillas.
        return rectCuadrante(color);
    }

    private int[] celdaDeCasilla(Casilla casilla) {
        if (casilla.esDelAnillo()) {
            return celdasAnillo[casilla.getIndice()];
        }
        return celdasPasillo[casilla.getColorPropietario().ordinal()][casilla.getIndice()];
    }

    private float[] centroCasa(ColorJugador color, int fichaId) {
        Rectangle r = rectCasa(color);
        float cx = r.x + r.width / 2f;
        float cy = r.y + r.height / 2f;
        float desplazamiento = 54f;
        float dx = (fichaId == 0 || fichaId == 2) ? -desplazamiento : desplazamiento;
        float dy = (fichaId < 2) ? desplazamiento : -desplazamiento;
        return new float[] { cx + dx, cy + dy };
    }

    private float[] centroCorona(ColorJugador color, int fichaId) {
        float izquierda = xColumna(8);
        float derecha = xColumna(11);
        float abajo = yFila(8);
        float arriba = yFila(11);
        float cx = (izquierda + derecha) / 2f;
        float cy = (abajo + arriba) / 2f;
        float dx;
        float dy;
        switch (color) {
            case ROJO:
                dx = -1f;
                dy = 0f;
                break;
            case AZUL:
                dx = 0f;
                dy = 1f;
                break;
            case AMARILLO:
                dx = 1f;
                dy = 0f;
                break;
            case VERDE:
            default:
                dx = 0f;
                dy = -1f;
                break;
        }
        float avance = (fichaId < 2) ? 30f : 58f;
        float lateral = (fichaId % 2 == 0) ? -16f : 16f;
        return new float[] {
                cx + dx * avance + (-dy) * lateral,
                cy + dy * avance + dx * lateral
        };
    }

    private float[] trianguloCentro(ColorJugador color) {
        float izquierda = xColumna(8);
        float derecha = xColumna(11);
        float abajo = yFila(8);
        float arriba = yFila(11);
        float cx = (izquierda + derecha) / 2f;
        float cy = (abajo + arriba) / 2f;
        switch (color) {
            case ROJO:
                return new float[] { izquierda, abajo, izquierda, arriba, cx, cy };
            case AZUL:
                return new float[] { izquierda, arriba, derecha, arriba, cx, cy };
            case AMARILLO:
                return new float[] { derecha, arriba, derecha, abajo, cx, cy };
            case VERDE:
            default:
                return new float[] { derecha, abajo, izquierda, abajo, cx, cy };
        }
    }

    // ------------------------------------------------------------------
    // Entrada / interaccion
    // ------------------------------------------------------------------

    private Vector2 obtenerPuntero() {
        puntero.set(Gdx.input.getX(), Gdx.input.getY());
        viewport.unproject(puntero);
        return puntero;
    }

    private void procesarEntrada() {
        if (partida.isTerminada()) {
            if (Gdx.input.justTouched()) {
                Vector2 p = obtenerPuntero();
                if (RECT_REINICIAR.contains(p.x, p.y)) {
                    reiniciarPartida();
                } else if (RECT_SALIR.contains(p.x, p.y)) {
                    Gdx.app.exit();
                }
            }
            return;
        }

        if (dadosAnimados.estaAnimando()) {
            return;
        }
        if (hayDeslizamientoActivo()) {
            return;
        }
        if (!partida.esTurnoPropio()) {
            return; // en red: sin turno propio no hay entrada (el host manda)
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            intentarTirar();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.P)) {
            intentarPasar();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            limpiarSeleccion();
        }

        if (!Gdx.input.justTouched()) {
            return;
        }
        Vector2 p = obtenerPuntero();

        if (partida.getFase() == FaseTurno.ESPERANDO_TIRADA) {
            intentarTirar();
            return;
        }

        if (RECT_DESHACER.contains(p.x, p.y)) {
            intentarDeshacer();
            return;
        }
        if (RECT_PASAR.contains(p.x, p.y)) {
            intentarPasar();
            return;
        }

        if (partida.getFase() != FaseTurno.ESPERANDO_MOVIMIENTO) {
            return;
        }

        // 1) Con una ficha seleccionada, tocar su casilla destino ejecuta el movimiento.
        if (fichaSeleccionada >= 0) {
            for (Movimiento m : movimientosDeSeleccionada()) {
                if (destinoContienePunto(destinoDeMovimiento(m), p.x, p.y)) {
                    ejecutarMovimiento(m);
                    return;
                }
            }
        }

        // 2) Tocar una ficha propia con movimientos la selecciona (y muestra solo sus destinos).
        actualizarZonasFichas();
        ColorJugador actual = partida.getJugadorActual().getColor();
        ZonaFicha elegida = null;
        float mejorDistancia = Float.MAX_VALUE;
        for (ZonaFicha z : zonas) {
            if (z.ficha.getColor() != actual || z.ficha.estaCoronada()) {
                continue;
            }
            float dx = p.x - z.x;
            float dy = p.y - z.y;
            float distancia2 = dx * dx + dy * dy;
            if (distancia2 <= z.radioClick * z.radioClick && distancia2 < mejorDistancia) {
                mejorDistancia = distancia2;
                elegida = z;
            }
        }
        if (elegida != null) {
            if (fichaSeleccionada == elegida.ficha.getId()) {
                fichaSeleccionada = -1;
            } else if (tieneMovimientos(elegida.ficha)) {
                fichaSeleccionada = elegida.ficha.getId();
            }
            return;
        }

        // Clic en zona de tablero sin ficha ni destino: limpia la seleccion de ficha.
        if (p.x >= TABLERO_X && p.x <= TABLERO_X + TABLERO_LADO
                && p.y >= TABLERO_Y && p.y <= TABLERO_Y + TABLERO_LADO) {
            fichaSeleccionada = -1;
        }
    }

    private void intentarTirar() {
        if (dadosAnimados.estaAnimando() || partida.isTerminada()
                || partida.getFase() != FaseTurno.ESPERANDO_TIRADA) {
            return;
        }
        int jugadorId = partida.getJugadorActualId();
        if (enviarComando(new AccionTirar(jugadorId))) {
            ResultadoDados tirada = partida.getUltimaTirada();
            if (tirada != null) {
                if (ajusteAnimacionDados) {
                    dadosAnimados.lanzar(tirada, null);
                    destinarDadosACasa(jugadorId);
                } else {
                    dadosAnimados.ocultar();
                }
            }
        }
    }

    private void intentarPasar() {
        if (partida.puedePasarTurno() && !partida.isTerminada()) {
            enviarComando(new AccionPasarTurno(partida.getJugadorActualId()));
        }
    }

    private void ejecutarMovimiento(Movimiento movimiento) {
        int jugadorId = partida.getJugadorActualId();
        if (movimiento.getTipo() == Movimiento.Tipo.SALIDA) {
            enviarComando(new AccionSacarFicha(jugadorId, movimiento.getFicha().getId()));
        } else {
            java.util.List<Integer> ids = new ArrayList<Integer>();
            for (PiscinaMovimientos.Entrada entrada : movimiento.getEntradas()) {
                ids.add(Integer.valueOf(entrada.getId()));
            }
            enviarComando(new AccionMoverFicha(jugadorId, movimiento.getFicha().getId(),
                    movimiento.getValor(), ids));
        }
    }

    private void intentarDeshacer() {
        if (partida.puedeDeshacer() && !partida.isTerminada()) {
            enviarComando(new AccionDeshacer(partida.getJugadorActualId()));
        }
    }

    private boolean enviarComando(ComandoAccion comando) {
        ResultadoComando resultado = partida.despachar(comando);
        if (resultado.isExito()) {
            limpiarSeleccion();
            if (resultado.getEventos().isEmpty()) {
                agregarMensaje("Accion aplicada.");
            } else {
                for (EventoPartida evento : resultado.getEventos()) {
                    agregarMensaje(evento.getMensaje());
                }
            }
            return true;
        } else {
            agregarMensaje("Error: " + resultado.getError());
            return false;
        }
    }

    private void limpiarSeleccion() {
        fichaSeleccionada = -1;
    }

    private void agregarMensaje(String mensaje) {
        mensajes.add(mensaje);
        while (mensajes.size() > 16) {
            mensajes.remove(0);
        }
    }

    private void reiniciarPartida() {
        if (modo != ModoVista.LOCAL) {
            // En red no hay reinicio local: el host autoritativo manda.
            pantalla = Pantalla.LOBBY;
            limpiarSeleccion();
            return;
        }
        partida = fabrica.get();
        dadosAnimados.ocultar();
        deslizamientos.clear();
        objetivosVisuales.clear();
        progresosVisuales.clear();
        limpiarSeleccion();
        mensajes.clear();
        agregarMensaje("Nueva partida. Turno de "
                + DespachadorLocal.etiquetaJugador(partida.getJugadorActualId())
                + ". Pulsa Tirar dados.");
    }

    /** Movimientos legales de la ficha seleccionada del jugador actual. */
    private List<Movimiento> movimientosDeSeleccionada() {
        List<Movimiento> resultado = new ArrayList<Movimiento>();
        if (fichaSeleccionada < 0 || partida.getFase() != FaseTurno.ESPERANDO_MOVIMIENTO) {
            return resultado;
        }
        ColorJugador actual = partida.getJugadorActual().getColor();
        for (Movimiento m : partida.obtenerMovimientosLegales()) {
            if (m.getFicha().getColor() == actual && m.getFicha().getId() == fichaSeleccionada) {
                resultado.add(m);
            }
        }
        return resultado;
    }

    private boolean tieneMovimientos(Ficha ficha) {
        for (Movimiento m : partida.obtenerMovimientosLegales()) {
            if (m.getFicha() == ficha) {
                return true;
            }
        }
        return false;
    }

    private boolean destinoContienePunto(DestinoVista destino, float px, float py) {
        if (destino.esCentro) {
            return px >= xColumna(8) && px <= xColumna(11) && py >= yFila(8) && py <= yFila(11);
        }
        Rectangle r = rectCelda(destino.col, destino.fila);
        return r.contains(px, py);
    }

    private int contarDestinosDistintos(List<Movimiento> movimientos) {
        java.util.HashSet<String> claves = new java.util.HashSet<String>();
        for (Movimiento m : movimientos) {
            DestinoVista d = destinoDeMovimiento(m);
            claves.add(d.esCentro ? "centro" : d.col + "," + d.fila);
        }
        return claves.size();
    }

    // ------------------------------------------------------------------
    // Animacion de deslizamiento de fichas (solo presentacion)
    // ------------------------------------------------------------------

    private boolean hayDeslizamientoActivo() {
        for (AnimacionDeslizamiento anim : deslizamientos.values()) {
            if (anim.activa) {
                return true;
            }
        }
        return false;
    }

    private float[] objetivoVisual(Ficha ficha) {
        if (ficha.estaEnCasa()) {
            return centroCasa(ficha.getColor(), ficha.getId());
        }
        if (ficha.estaCoronada()) {
            return centroCorona(ficha.getColor(), ficha.getId());
        }
        Rectangle r = rectCeldaDeCasilla(ficha.getCasilla());
        return new float[] { r.x + r.width / 2f, r.y + r.height / 2f };
    }

    private Rectangle rectCeldaDeCasilla(Casilla casilla) {
        int[] rc = celdaDeCasilla(casilla);
        return rectCelda(rc[0], rc[1]);
    }

    private float[] centroPorProgreso(ColorJugador color, int fichaId, int progreso) {
        if (progreso >= Reglas.PROGRESO_CORONA) {
            return centroCorona(color, fichaId);
        }
        Casilla casilla = partida.getTablero().getCasillaPorProgreso(color, progreso);
        Rectangle r = rectCeldaDeCasilla(casilla);
        return new float[] { r.x + r.width / 2f, r.y + r.height / 2f };
    }

    private void actualizarAnimacionesFichas(float delta) {
        float paso = VELOCIDAD_DESLIZAMIENTO * Math.max(delta, 0f);
        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = partida.getJugador(color.ordinal());
            for (Ficha ficha : jugador.getFichas()) {
                float[] objetivo = objetivoVisual(ficha);
                AnimacionDeslizamiento anim = deslizamientos.get(ficha);
                float[] previo = objetivosVisuales.get(ficha);
                Integer progresoPrevio = progresosVisuales.get(ficha);
                if (previo == null || progresoPrevio == null) {
                    if (anim == null) {
                        anim = new AnimacionDeslizamiento();
                        deslizamientos.put(ficha, anim);
                    }
                    anim.x = objetivo[0];
                    anim.y = objetivo[1];
                    anim.activa = false;
                    anim.camino.clear();
                    anim.segmento = 0;
                } else if (!anim.activa
                        && (Math.abs(objetivo[0] - previo[0]) > 0.5f
                                || Math.abs(objetivo[1] - previo[1]) > 0.5f)) {
                    anim.camino.clear();
                    int antes = progresoPrevio.intValue();
                    int despues = ficha.getProgreso();
                    boolean avanzaEnTablero = antes >= 0 && antes < Reglas.PROGRESO_CORONA
                            && despues > antes && despues <= Reglas.PROGRESO_CORONA
                            && despues - antes <= 25;
                    if (avanzaEnTablero) {
                        for (int p = antes + 1; p <= despues; p++) {
                            anim.camino.add(centroPorProgreso(color, ficha.getId(), p));
                        }
                    } else {
                        anim.camino.add(objetivo);
                    }
                    anim.segmento = 0;
                    anim.activa = !anim.camino.isEmpty();
                }
                objetivosVisuales.put(ficha, objetivo);
                progresosVisuales.put(ficha, Integer.valueOf(ficha.getProgreso()));

                if (anim != null && anim.activa) {
                    float restante = paso;
                    while (restante > 0f && anim.segmento < anim.camino.size()) {
                        float[] destino = anim.camino.get(anim.segmento);
                        float dx = destino[0] - anim.x;
                        float dy = destino[1] - anim.y;
                        float distancia = (float) Math.sqrt(dx * dx + dy * dy);
                        if (distancia <= restante) {
                            anim.x = destino[0];
                            anim.y = destino[1];
                            anim.segmento++;
                            restante -= distancia;
                        } else {
                            anim.x += dx / distancia * restante;
                            anim.y += dy / distancia * restante;
                            restante = 0f;
                        }
                    }
                    if (anim.segmento >= anim.camino.size()) {
                        anim.activa = false;
                        anim.x = objetivo[0];
                        anim.y = objetivo[1];
                    }
                }
            }
        }
    }

    private void actualizarChips() {
        chips.clear();
        List<PiscinaMovimientos.Entrada> entradas = partida.getPiscina().getEntradas();
        for (int i = 0; i < entradas.size() && i < 12; i++) {
            PiscinaMovimientos.Entrada e = entradas.get(i);
            int col = i % 3;
            int fila = i / 3;
            Rectangle r = new Rectangle(815f + col * 146f, 570f - fila * 38f, 138f, 34f);
            chips.add(new ChipVista(e, r, textoEntrada(e)));
        }
    }

    private static String textoEntrada(PiscinaMovimientos.Entrada entrada) {
        switch (entrada.getTipo()) {
            case DADO:
                return "Dado " + entrada.getValor();
            case BONUS_CAPTURA:
                return "Bonus +" + entrada.getValor();
            case BONUS_CORONACION:
            default:
                return "Bonus +" + entrada.getValor();
        }
    }

    // ------------------------------------------------------------------
    // Zonas de fichas (para dibujar y para hit-testing)
    // ------------------------------------------------------------------

    private void actualizarZonasFichas() {
        zonas.clear();
        Tablero tablero = partida.getTablero();
        Map<Casilla, List<Ficha>> grupos = new LinkedHashMap<Casilla, List<Ficha>>();

        for (ColorJugador color : ColorJugador.values()) {
            Jugador jugador = partida.getJugador(color.ordinal());
            for (Ficha ficha : jugador.getFichas()) {
                if (ficha.estaEnCasa()) {
                    float[] p = centroCasa(color, ficha.getId());
                    zonas.add(new ZonaFicha(ficha, p[0], p[1], 22f, 27f));
                } else if (ficha.estaCoronada()) {
                    float[] p = centroCorona(color, ficha.getId());
                    zonas.add(new ZonaFicha(ficha, p[0], p[1], 13f, 15f));
                } else if (ficha.estaEnTablero()) {
                    List<Ficha> lista = grupos.get(ficha.getCasilla());
                    if (lista == null) {
                        lista = new ArrayList<Ficha>();
                        grupos.put(ficha.getCasilla(), lista);
                    }
                    lista.add(ficha);
                }
            }
        }

        for (Map.Entry<Casilla, List<Ficha>> entrada : grupos.entrySet()) {
            Casilla casilla = entrada.getKey();
            List<Ficha> lista = entrada.getValue();
            int[] rc = celdaDeCasilla(casilla);
            Rectangle r = rectCelda(rc[0], rc[1]);
            float cx = r.x + r.width / 2f;
            float cy = r.y + r.height / 2f;
            float[][] posiciones = posicionesPila(lista.size(), esCasillaHorizontal(casilla));
            for (int i = 0; i < lista.size(); i++) {
                Ficha fichaPila = lista.get(i);
                float px = cx + posiciones[i][0];
                float py = cy + posiciones[i][1];
                float radio = posiciones[i][2];
                AnimacionDeslizamiento anim = deslizamientos.get(fichaPila);
                if (anim != null && anim.activa) {
                    px = anim.x;
                    py = anim.y;
                    radio = fichaPila.estaEnCasa() ? 19f : 13f;
                }
                zonas.add(new ZonaFicha(fichaPila, px, py, radio, Math.max(radio + 5f, 15f)));
            }
        }
    }

    /**
     * True si el eje largo de la casilla es horizontal. Las casillas se
     * extienden en sentido perpendicular a su brazo hacia las casas:
     * brazos horizontales => largas en vertical; verticales => en horizontal.
     */
    private static boolean esCasillaHorizontal(Casilla casilla) {
        if (casilla.esPasillo()) {
            ColorJugador propietario = casilla.getColorPropietario();
            return propietario == ColorJugador.AZUL || propietario == ColorJugador.VERDE;
        }
        int i = casilla.getIndice();
        return (i >= 9 && i <= 25) || (i >= 43 && i <= 59);
    }

    /**
     * Posiciones de una pila dentro de una casilla rectangular larga
     * (34x68). Con 2 fichas van lado a lado sobre el eje largo (68 px)
     * sin solaparse, con radio de ficha a tamano casi completo.
     */
    private static float[][] posicionesPila(int n, boolean horizontal) {
        if (n <= 1) {
            return new float[][] { { 0f, 0f, 13f } };
        }
        if (n == 2) {
            return horizontal
                    ? new float[][] { { -16f, 0f, 12f }, { 16f, 0f, 12f } }
                    : new float[][] { { 0f, -16f, 12f }, { 0f, 16f, 12f } };
        }
        if (n == 3) {
            return horizontal
                    ? new float[][] { { -20f, -6f, 11f }, { 0f, 6f, 11f }, { 20f, -6f, 11f } }
                    : new float[][] { { -6f, -20f, 11f }, { 6f, 0f, 11f }, { -6f, 20f, 11f } };
        }
        if (n == 4) {
            return horizontal
                    ? new float[][] { { -18f, -8f, 10f }, { 18f, -8f, 10f },
                            { -18f, 8f, 10f }, { 18f, 8f, 10f } }
                    : new float[][] { { -8f, -18f, 10f }, { -8f, 18f, 10f },
                            { 8f, -18f, 10f }, { 8f, 18f, 10f } };
        }
        if (n == 5) {
            return horizontal
                    ? new float[][] { { -22f, -7f, 9f }, { 0f, -7f, 9f }, { 22f, -7f, 9f },
                            { -11f, 8f, 9f }, { 11f, 8f, 9f } }
                    : new float[][] { { -7f, -22f, 9f }, { -7f, 0f, 9f }, { -7f, 22f, 9f },
                            { 8f, -11f, 9f }, { 8f, 11f, 9f } };
        }
        if (n == 6) {
            return horizontal
                    ? new float[][] { { -20f, -8f, 9f }, { 0f, -8f, 9f }, { 20f, -8f, 9f },
                            { -20f, 8f, 9f }, { 0f, 8f, 9f }, { 20f, 8f, 9f } }
                    : new float[][] { { -8f, -20f, 9f }, { -8f, 0f, 9f }, { -8f, 20f, 9f },
                            { 8f, -20f, 9f }, { 8f, 0f, 9f }, { 8f, 20f, 9f } };
        }
        // Mas de 6 fichas en una casilla (raro): rejilla sobre el eje largo.
        float[][] res = new float[n][3];
        int porFila = 3;
        int filas = (n + porFila - 1) / porFila;
        for (int i = 0; i < n; i++) {
            int col = i % porFila;
            int fila = i / porFila;
            float aLoLargo = (col - (porFila - 1) / 2f) * 20f;
            float aLoCorto = (fila - (filas - 1) / 2f) * 10f;
            res[i][0] = horizontal ? aLoLargo : aLoCorto;
            res[i][1] = horizontal ? aLoCorto : aLoLargo;
            res[i][2] = 6.5f;
        }
        return res;
    }

    // ------------------------------------------------------------------
    // Dibujo: tablero base
    // ------------------------------------------------------------------

    private void colorCasa(ColorJugador color) {
        formas.setColor(COLOR_CASA[color.ordinal()]);
    }

    private void dibujarTableroBase() {
        // Marco
        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(MARCO);
        formas.rect(TABLERO_X - 6f, TABLERO_Y - 6f, TABLERO_LADO + 12f, TABLERO_LADO + 12f);
        // Fondo general del tablero (visible alrededor de las casas reducidas)
        formas.setColor(FONDO_TABLERO);
        formas.rect(TABLERO_X, TABLERO_Y, TABLERO_LADO, TABLERO_LADO);

        // Cuadrantes y casas expandidas borde con borde (272 px)
        for (ColorJugador color : ColorJugador.values()) {
            Rectangle q = rectCuadrante(color);
            formas.setColor(COLOR_CASA[color.ordinal()].cpy().lerp(FONDO_TABLERO, 0.72f));
            formas.rect(q.x, q.y, q.width, q.height);
            Rectangle r = rectCasa(color);
            formas.setColor(COLOR_CASA[color.ordinal()]);
            formas.rect(r.x, r.y, r.width, r.height);
            Color claro = COLOR_CASA[color.ordinal()].cpy().lerp(Color.WHITE, 0.10f);
            formas.setColor(claro);
            formas.rect(r.x + 12f, r.y + 12f, r.width - 24f, r.height - 24f);
            Color hueco = COLOR_CASA[color.ordinal()].cpy().mul(0.62f);
            for (int id = 0; id < 4; id++) {
                float[] p = centroCasa(color, id);
                formas.setColor(hueco);
                formas.circle(p[0], p[1], 28f, 28);
            }
        }

        // Casillas del anillo
        Tablero tablero = partida.getTablero();
        for (int i = 0; i < 68; i++) {
            Casilla c = tablero.getCasillaAnillo(i);
            int[] rc = celdasAnillo[i];
            Rectangle r = rectCelda(rc[0], rc[1]);
            switch (c.getTipo()) {
                case BLANCA:
                    formas.setColor(CELDA_BLANCA);
                    break;
                case GRIS:
                    formas.setColor(CELDA_GRIS);
                    break;
                case COLOR_CASA:
                default:
                    colorCasa(c.getColorPropietario());
                    break;
            }
            formas.rect(r.x, r.y, r.width, r.height);
        }

        // Pasillos
        for (ColorJugador color : ColorJugador.values()) {
            for (int i = 0; i < 7; i++) {
                int[] rc = celdasPasillo[color.ordinal()][i];
                Rectangle r = rectCelda(rc[0], rc[1]);
                Color base = COLOR_CASA[color.ordinal()].cpy();
                if (i % 2 == 1) {
                    base.lerp(Color.WHITE, 0.07f);
                }
                formas.setColor(base);
                formas.rect(r.x, r.y, r.width, r.height);
            }
        }

        // Zona central: cuatro triangulos
        for (ColorJugador color : ColorJugador.values()) {
            float[] v = trianguloCentro(color);
            formas.setColor(COLOR_CASA[color.ordinal()].cpy().lerp(Color.WHITE, 0.05f));
            formas.triangle(v[0], v[1], v[2], v[3], v[4], v[5]);
        }

        // Huecos de coronadas en los triangulos
        for (ColorJugador color : ColorJugador.values()) {
            for (int id = 0; id < 4; id++) {
                float[] p = centroCorona(color, id);
                formas.setColor(COLOR_CASA[color.ordinal()].cpy().lerp(Color.BLACK, 0.24f));
                formas.circle(p[0], p[1], 14.5f, 20);
            }
        }
        formas.end();

        // Lineas: bordes de casillas, estrellas, triangulos y casas
        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(1.4f);
        formas.setColor(BORDE);
        for (ColorJugador color : ColorJugador.values()) {
            Rectangle r = rectCasa(color);
            formas.rect(r.x, r.y, r.width, r.height);
            formas.rect(r.x + 12f, r.y + 12f, r.width - 24f, r.height - 24f);
        }
        for (int i = 0; i < 68; i++) {
            int[] rc = celdasAnillo[i];
            Rectangle r = rectCelda(rc[0], rc[1]);
            formas.rect(r.x, r.y, r.width, r.height);
        }
        for (ColorJugador color : ColorJugador.values()) {
            for (int i = 0; i < 7; i++) {
                int[] rc = celdasPasillo[color.ordinal()][i];
                Rectangle r = rectCelda(rc[0], rc[1]);
                formas.rect(r.x, r.y, r.width, r.height);
            }
        }
        for (ColorJugador color : ColorJugador.values()) {
            float[] v = trianguloCentro(color);
            formas.line(v[0], v[1], v[2], v[3]);
            formas.line(v[2], v[3], v[4], v[5]);
            formas.line(v[4], v[5], v[0], v[1]);
        }
        // Estrellas en casillas grises
        Gdx.gl.glLineWidth(2.2f);
        formas.setColor(ESTRELLA);
        for (int i = 0; i < 68; i++) {
            if (tablero.getCasillaAnillo(i).getTipo() != parchis.modelo.TipoCasilla.GRIS) {
                continue;
            }
            int[] rc = celdasAnillo[i];
            Rectangle r = rectCelda(rc[0], rc[1]);
            dibujarEstrella(r.x + r.width / 2f, r.y + r.height / 2f, 12f, 5.2f);
        }
        // Destello del borde de la casa del jugador al que le toca tirar:
        // contorno oscuro + magenta pulsante, visible sobre cualquier casa
        // (en particular sobre la amarilla, donde el dorado se perdia).
        if (!partida.isTerminada() && partida.getFase() == FaseTurno.ESPERANDO_TIRADA) {
            float pulso = 0.5f + 0.5f * (float) Math.sin(tiempoVista * 5f);
            Rectangle casa = rectCasa(partida.getJugadorActual().getColor());
            Gdx.gl.glLineWidth(5f + 3.5f * pulso);
            formas.setColor(0.05f, 0.05f, 0.10f, 0.50f + 0.50f * pulso);
            formas.rect(casa.x + 3f, casa.y + 3f, casa.width - 6f, casa.height - 6f);
            Gdx.gl.glLineWidth(3f + 2.5f * pulso);
            formas.setColor(1f, 0.25f, 0.85f, 0.70f + 0.30f * pulso);
            formas.rect(casa.x + 8f, casa.y + 8f, casa.width - 16f, casa.height - 16f);
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();
    }

    private void dibujarEstrella(float cx, float cy, float rExterior, float rInterior) {
        float[] xs = new float[10];
        float[] ys = new float[10];
        for (int i = 0; i < 10; i++) {
            double ang = Math.PI / 2.0 + i * Math.PI / 5.0;
            float r = (i % 2 == 0) ? rExterior : rInterior;
            xs[i] = cx + (float) Math.cos(ang) * r;
            ys[i] = cy + (float) Math.sin(ang) * r;
        }
        for (int i = 0; i < 10; i++) {
            int j = (i + 1) % 10;
            formas.line(xs[i], ys[i], xs[j], ys[j]);
        }
    }

    // ------------------------------------------------------------------
    // Dibujo: resaltado de movimientos legales
    // ------------------------------------------------------------------

    private void dibujarResaltadosLegales() {
        etiquetas.clear();
        if (!ajusteMostrarSugerencias) {
            return;
        }
        if (partida.getFase() != FaseTurno.ESPERANDO_MOVIMIENTO || partida.isTerminada()) {
            return;
        }
        // Solo se muestran destinos tras seleccionar una ficha, y solo los de esa ficha.
        List<Movimiento> legales = movimientosDeSeleccionada();
        if (legales.isEmpty()) {
            return;
        }

        formas.begin(ShapeRenderer.ShapeType.Filled);
        for (Movimiento m : legales) {
            dibujarResaltadoRelleno(m, true);
        }
        formas.end();

        formas.begin(ShapeRenderer.ShapeType.Line);
        java.util.HashSet<String> etiquetasPuestas = new java.util.HashSet<String>();
        for (Movimiento m : legales) {
            DestinoVista d = destinoDeMovimiento(m);
            String clave = (d.esCentro ? "centro" : d.col + "," + d.fila)
                    + ":" + (m.getTipo() == Movimiento.Tipo.SALIDA ? "SAL" : String.valueOf(m.getValor()));
            dibujarResaltadoBorde(m, true, etiquetasPuestas.contains(clave));
            etiquetasPuestas.add(clave);
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();
    }

    private DestinoVista destinoDeMovimiento(Movimiento m) {
        DestinoVista d = new DestinoVista();
        ColorJugador color = partida.getJugadorActual().getColor();
        if (m.getTipo() == Movimiento.Tipo.SALIDA) {
            Casilla inicio = partida.getTablero().getInicio(color);
            int[] rc = celdasAnillo[inicio.getIndice()];
            d.col = rc[0];
            d.fila = rc[1];
            return d;
        }
        int objetivo = m.getFicha().getProgreso() + m.getValor();
        if (objetivo == Reglas.PROGRESO_CORONA) {
            d.esCentro = true;
            d.colorCentro = color;
            return d;
        }
        Casilla casilla = partida.getTablero().getCasillaPorProgreso(color, objetivo);
        int[] rc = celdaDeCasilla(casilla);
        d.col = rc[0];
        d.fila = rc[1];
        return d;
    }

    private void dibujarResaltadoRelleno(Movimiento m, boolean fuerte) {
        DestinoVista d = destinoDeMovimiento(m);
        Color relleno = fuerte ? LEGAL_FUERTE_RELLENO : LEGAL_SUAVE_RELLENO;
        formas.setColor(relleno);
        if (d.esCentro) {
            float[] v = trianguloCentro(d.colorCentro);
            formas.triangle(v[0], v[1], v[2], v[3], v[4], v[5]);
        } else {
            Rectangle r = rectCelda(d.col, d.fila);
            formas.rect(r.x, r.y, r.width, r.height);
        }
    }

    private void dibujarResaltadoBorde(Movimiento m, boolean fuerte) {
        dibujarResaltadoBorde(m, fuerte, false);
    }

    private void dibujarResaltadoBorde(Movimiento m, boolean fuerte, boolean etiquetaDuplicada) {
        DestinoVista d = destinoDeMovimiento(m);
        Color borde = fuerte ? LEGAL_FUERTE_BORDE : LEGAL_SUAVE_BORDE;
        Gdx.gl.glLineWidth(fuerte ? 3f : 1.8f);
        formas.setColor(borde);
        if (d.esCentro) {
            float[] v = trianguloCentro(d.colorCentro);
            formas.line(v[0], v[1], v[2], v[3]);
            formas.line(v[2], v[3], v[4], v[5]);
            formas.line(v[4], v[5], v[0], v[1]);
            if (fuerte && !etiquetaDuplicada) {
                etiquetas.add(new Etiqueta("META " + m.getValor(),
                        v[4], v[5] + 20f, TEXTO_OSCURO, 0.62f));
            }
        } else {
            Rectangle r = rectCelda(d.col, d.fila);
            float inset = fuerte ? 3f : 5f;
            formas.rect(r.x + inset, r.y + inset, r.width - inset * 2f, r.height - inset * 2f);
            if (fuerte && !etiquetaDuplicada) {
                String texto = (m.getTipo() == Movimiento.Tipo.SALIDA) ? "SAL" : String.valueOf(m.getValor());
                etiquetas.add(new Etiqueta(texto, r.x + r.width - 10f, r.y + 10f,
                        new Color(0.04f, 0.20f, 0.08f, 1f), 0.60f));
            }
        }
    }

    // ------------------------------------------------------------------
    // Dibujo: fichas
    // ------------------------------------------------------------------

    private void dibujarFichas() {
        if (zonas.isEmpty()) {
            actualizarZonasFichas();
        }

        // Reunir info de pilas para marcar barreras/apilado
        Map<Casilla, List<Ficha>> grupos = new HashMap<Casilla, List<Ficha>>();
        for (ZonaFicha z : zonas) {
            if (z.ficha.estaEnTablero()) {
                List<Ficha> lista = grupos.get(z.ficha.getCasilla());
                if (lista == null) {
                    lista = new ArrayList<Ficha>();
                    grupos.put(z.ficha.getCasilla(), lista);
                }
                lista.add(z.ficha);
            }
        }

        // Auras de seleccion / movimientos legales
        List<Movimiento> legales = partida.obtenerMovimientosLegales();
        if (partida.getFase() == FaseTurno.ESPERANDO_MOVIMIENTO && !partida.isTerminada()) {
            formas.begin(ShapeRenderer.ShapeType.Line);
            ColorJugador actual = partida.getJugadorActual().getColor();
            for (ZonaFicha z : zonas) {
                if (z.ficha.getColor() != actual || z.ficha.estaCoronada()) {
                    continue;
                }
                boolean tieneMovimiento = false;
                for (Movimiento m : legales) {
                    if (m.getFicha() != z.ficha) {
                        continue;
                    }
                    tieneMovimiento = true;
                    break;
                }
                if (tieneMovimiento) {
                    Gdx.gl.glLineWidth(fichaSeleccionada == z.ficha.getId() ? 3.2f : 2f);
                    formas.setColor(fichaSeleccionada == z.ficha.getId() ? SELECCION
                            : new Color(0.30f, 1f, 0.52f, 0.95f));
                    formas.circle(z.x, z.y, z.radio + 4.5f, 24);
                }
            }
            Gdx.gl.glLineWidth(1f);
            formas.end();
        } else if (fichaSeleccionada >= 0) {
            formas.begin(ShapeRenderer.ShapeType.Line);
            formas.setColor(SELECCION);
            Gdx.gl.glLineWidth(3.2f);
            ColorJugador actual = partida.getJugadorActual().getColor();
            for (ZonaFicha z : zonas) {
                if (z.ficha.getColor() == actual && z.ficha.getId() == fichaSeleccionada) {
                    formas.circle(z.x, z.y, z.radio + 4.5f, 24);
                }
            }
            Gdx.gl.glLineWidth(1f);
            formas.end();
        }

        // Cuerpos de fichas
        formas.begin(ShapeRenderer.ShapeType.Filled);
        for (Map.Entry<Casilla, List<Ficha>> entrada : grupos.entrySet()) {
            Casilla casilla = entrada.getKey();
            if (Reglas.hayBarrera(casilla)) {
                int[] rc = celdaDeCasilla(casilla);
                Rectangle r = rectCelda(rc[0], rc[1]);
                dibujarMarcoBarrera(r);
            }
        }
        for (ZonaFicha z : zonas) {
            int ord = z.ficha.getColor().ordinal();
            formas.setColor(COLOR_FICHA_BORDE[ord]);
            formas.circle(z.x, z.y, z.radio + 1.8f, 22);
            formas.setColor(COLOR_FICHA[ord]);
            formas.circle(z.x, z.y, z.radio, 22);
        }
        // Ficha inmovilizada por su captura/coronacion: velo oscuro encima.
        Ficha inmovilizada = partida.getFichaInmovilizada();
        if (inmovilizada != null) {
            for (ZonaFicha z : zonas) {
                if (z.ficha == inmovilizada) {
                    formas.setColor(0f, 0f, 0f, 0.42f);
                    formas.circle(z.x, z.y, z.radio + 1.8f, 22);
                }
            }
        }
        formas.end();

        // Doble borde dorado de barrera (lineas) + insignia xN
        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(2.6f);
        formas.setColor(BARRERA);
        for (Map.Entry<Casilla, List<Ficha>> entrada : grupos.entrySet()) {
            Casilla casilla = entrada.getKey();
            if (Reglas.hayBarrera(casilla)) {
                int[] rc = celdaDeCasilla(casilla);
                Rectangle r = rectCelda(rc[0], rc[1]);
                formas.rect(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f);
                formas.rect(r.x + 6f, r.y + 6f, r.width - 12f, r.height - 12f);
            }
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();

        // Textos de fichas, contadores y etiquetas de destino
        lote.begin();
        for (ZonaFicha z : zonas) {
            if (z.ficha.estaCoronada()) {
                centroTexto(String.valueOf(z.ficha.getId()),
                        z.x, z.y, COLOR_TEXTO_FICHA[z.ficha.getColor().ordinal()], 0.72f);
            } else if (z.ficha.estaEnCasa()) {
                centroTexto(String.valueOf(z.ficha.getId()), z.x, z.y,
                        COLOR_TEXTO_FICHA[z.ficha.getColor().ordinal()], 0.85f);
            } else {
                float escala = z.radio >= 12f ? 0.80f : (z.radio >= 9f ? 0.66f : 0.55f);
                centroTexto(String.valueOf(z.ficha.getId()), z.x, z.y,
                        COLOR_TEXTO_FICHA[z.ficha.getColor().ordinal()], escala);
            }
        }
        for (Map.Entry<Casilla, List<Ficha>> entrada : grupos.entrySet()) {
            int n = entrada.getValue().size();
            if (n >= 2) {
                Casilla casilla = entrada.getKey();
                int[] rc = celdaDeCasilla(casilla);
                Rectangle r = rectCelda(rc[0], rc[1]);
                izquierdaArriba("x" + n, r.x + r.width - 22f, r.y + r.height - 2f,
                        new Color(0.08f, 0.10f, 0.13f, 0.95f), 0.60f);
            }
        }
        for (Etiqueta et : etiquetas) {
            centroTexto(et.texto, et.x, et.y, et.color, et.escala);
        }
        lote.end();
    }

    private void dibujarMarcoBarrera(Rectangle r) {
        formas.setColor(new Color(BARRERA.r, BARRERA.g, BARRERA.b, 0.20f));
        formas.rect(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f);
    }

    // ------------------------------------------------------------------
    // Dibujo: panel lateral (formas)
    // ------------------------------------------------------------------

    private void dibujarPanel() {
        boolean terminada = partida.isTerminada();
        ColorJugador actual = partida.getJugadorActual().getColor();

        formas.begin(ShapeRenderer.ShapeType.Filled);
        // Panel
        formas.setColor(PANEL_FONDO);
        formas.rect(800f, 20f, 460f, 820f);
        // Caja de turno
        formas.setColor(COLOR_CASA[actual.ordinal()]);
        formas.rect(815f, 758f, 430f, 68f);
        // Dados
        dibujarDadoFondo(825f, 688f, 52f);
        dibujarDadoFondo(885f, 688f, 52f);
        // Botones principales
        dibujarBotonFondo(RECT_TIRAR, !terminada && partida.getFase() == FaseTurno.ESPERANDO_TIRADA,
                BOTON_ACTIVO, false);
        dibujarBotonFondo(RECT_PASAR, !terminada && partida.puedePasarTurno(), BOTON_ACTIVO, false);
        // Chips de piscina (solo informativos en el nuevo flujo)
        actualizarChips();
        for (ChipVista chip : chips) {
            boolean activo = !terminada && partida.getFase() == FaseTurno.ESPERANDO_MOVIMIENTO;
            Color base;
            if (!activo) {
                base = CHIP_INACTIVO;
            } else {
                switch (chip.entrada.getTipo()) {
                    case DADO:
                        base = CHIP_DADO;
                        break;
                    case BONUS_CAPTURA:
                        base = CHIP_CAPTURA;
                        break;
                    case BONUS_CORONACION:
                    default:
                        base = CHIP_CORONACION;
                        break;
                }
            }
            formas.setColor(base);
            formas.rect(chip.rect.x, chip.rect.y, chip.rect.width, chip.rect.height);
        }
        // Aviso de flujo (sin boton ejecutar: se confirma tocando el destino)
        dibujarBotonFondo(RECT_INFO, false, BOTON_INACTIVO, false);
        dibujarBotonFondo(RECT_DESHACER, !terminada && partida.puedeDeshacer(), BOTON_ACTIVO, false);
        formas.end();

        // Bordes
        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(1.5f);
        formas.setColor(PANEL_BORDE);
        formas.rect(800f, 20f, 460f, 820f);
        formas.rect(815f, 758f, 430f, 68f);
        formas.rect(825f, 688f, 52f, 52f);
        formas.rect(885f, 688f, 52f, 52f);
        for (ChipVista chip : chips) {
            formas.setColor(BOTON_BORDE);
            Gdx.gl.glLineWidth(1f);
            formas.rect(chip.rect.x, chip.rect.y, chip.rect.width, chip.rect.height);
        }
        Gdx.gl.glLineWidth(1f);
        formas.end();

        // Pips de dados
        if (partida.getUltimaTirada() != null && !dadosAnimados.estaAnimando()) {
            formas.begin(ShapeRenderer.ShapeType.Filled);
            dibujarPips(partida.getUltimaTirada().getDado1(), 825f, 688f, 52f);
            if (partida.getUltimaTirada().getDado2() > 0) {
                dibujarPips(partida.getUltimaTirada().getDado2(), 885f, 688f, 52f);
            }
            formas.end();
        }
    }

    private void dibujarBotonFondo(Rectangle r, boolean activo, Color colorActivo, boolean seleccionado) {
        formas.setColor(activo ? colorActivo : BOTON_INACTIVO);
        formas.rect(r.x, r.y, r.width, r.height);
        formas.setColor(seleccionado ? SELECCION : BOTON_BORDE);
        formas.rect(r.x, r.y, r.width, 2f);
        formas.rect(r.x, r.y + r.height - 2f, r.width, 2f);
        formas.rect(r.x, r.y, 2f, r.height);
        formas.rect(r.x + r.width - 2f, r.y, 2f, r.height);
    }

    private void dibujarDadoFondo(float x, float y, float lado) {
        formas.setColor(new Color(0.95f, 0.93f, 0.88f, 1f));
        formas.rect(x, y, lado, lado);
    }

    private void dibujarPips(int valor, float x, float y, float lado) {
        formas.setColor(new Color(0.12f, 0.14f, 0.18f, 1f));
        float c = lado / 2f;
        float a = lado * 0.24f;
        float r = lado * 0.085f;
        boolean[][] puntos;
        switch (valor) {
            case 1:
                puntos = new boolean[][] { { false, false, true, false, false },
                        { false, false, false, false, false },
                        { false, false, false, false, false },
                        { false, false, false, false, false },
                        { false, false, false, false, false } };
                break;
            case 2:
                puntos = patron(new int[][] { { 0, 0 }, { 2, 2 } });
                break;
            case 3:
                puntos = patron(new int[][] { { 0, 0 }, { 1, 1 }, { 2, 2 } });
                break;
            case 4:
                puntos = patron(new int[][] { { 0, 0 }, { 2, 0 }, { 0, 2 }, { 2, 2 } });
                break;
            case 5:
                puntos = patron(new int[][] { { 0, 0 }, { 2, 0 }, { 1, 1 }, { 0, 2 }, { 2, 2 } });
                break;
            case 6:
            default:
                puntos = patron(new int[][] { { 0, 0 }, { 0, 1 }, { 0, 2 }, { 2, 0 }, { 2, 1 }, { 2, 2 } });
                break;
        }
        // La matriz de patron es 3x3 (arriba-izquierda a abajo-derecha)
        for (int fila = 0; fila < 3; fila++) {
            for (int col = 0; col < 3; col++) {
                if (puntos[fila][col]) {
                    float px = x + (col == 0 ? a : (col == 1 ? c : lado - a));
                    float py = y + (fila == 0 ? lado - a : (fila == 1 ? c : a));
                    formas.circle(px, py, r, 12);
                }
            }
        }
    }

    private static boolean[][] patron(int[][] coords) {
        boolean[][] m = new boolean[3][3];
        for (int[] p : coords) {
            m[p[0]][p[1]] = true;
        }
        return m;
    }

    // ------------------------------------------------------------------
    // Dibujo: textos del tablero
    // ------------------------------------------------------------------

    private void dibujarTextosTablero() {
        lote.begin();
        Tablero tablero = partida.getTablero();
        for (int i = 0; i < 68; i++) {
            int[] rc = celdasAnillo[i];
            Rectangle r = rectCelda(rc[0], rc[1]);
            Casilla c = tablero.getCasillaAnillo(i);
            Color colorTexto;
            if (c.getTipo() == parchis.modelo.TipoCasilla.COLOR_CASA) {
                colorTexto = c.getColorPropietario() == ColorJugador.AMARILLO ? TEXTO_OSCURO
                        : new Color(1f, 1f, 1f, 0.95f);
            } else {
                colorTexto = new Color(0.22f, 0.24f, 0.27f, 0.90f);
            }
            izquierdaArriba(String.valueOf(i + 1), r.x + 3f, r.y + r.height - 2f, colorTexto, 0.58f);
        }
        // Etiquetas de casa
        for (ColorJugador color : ColorJugador.values()) {
            Rectangle r = rectCasa(color);
            Color texto = color == ColorJugador.AMARILLO ? TEXTO_OSCURO
                    : new Color(1f, 1f, 1f, 0.92f);
            izquierdaArriba("J" + (color.ordinal() + 1) + " " + color.getNombre().toUpperCase(),
                    r.x + 16f, r.y + r.height - 14f, texto, 1.0f);
        }
        lote.end();
    }

    // ------------------------------------------------------------------
    // Dibujo: textos del panel
    // ------------------------------------------------------------------

    private void dibujarTextosPanel() {
        int actualId = partida.getJugadorActualId();
        ColorJugador actual = partida.getJugadorActual().getColor();
        Color textoEncabezado = actual == ColorJugador.AMARILLO ? TEXTO_OSCURO : TEXTO_CLARO;

        lote.begin();
        // Caja de turno
        izquierdaArriba("Turno: " + DespachadorLocal.etiquetaJugador(actualId),
                830f, 758f + 68f - 6f, textoEncabezado, 1.05f);
        izquierdaArriba(textoEstadoFase(), 830f, 758f + 68f - 30f,
                textoEncabezado, 1.0f);
        izquierdaArriba("Tus colores: " + textoMisColores(), 830f, 758f + 68f - 50f,
                textoEncabezado, 0.85f);

        // Dados / info
        ResultadoDados tirada = partida.getUltimaTirada();
        String resDados = dadosAnimados.estaAnimando() ? "Tirando..."
                : (tirada == null ? "Resultado: -"
                        : (tirada.esUnicoDado()
                                ? "Resultado: " + tirada.getDado1() + " (1 dado)"
                                : "Resultado: " + tirada.getDado1() + " + " + tirada.getDado2()
                                        + " = " + tirada.getSuma()));
        izquierdaArriba(resDados, 952f, 736f, TEXTO_CLARO, 1.0f);
        izquierdaArriba("Dobles seguidos: " + partida.getDoblesConsecutivos(),
                952f, 712f, TEXTO_SUAVE, 1.0f);

        // Botones
        centroTexto("Tirar dados [Espacio]", RECT_TIRAR.x + RECT_TIRAR.width / 2f,
                RECT_TIRAR.y + RECT_TIRAR.height / 2f,
                partida.getFase() == FaseTurno.ESPERANDO_TIRADA && !partida.isTerminada()
                        ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        centroTexto("Pasar turno [P]", RECT_PASAR.x + RECT_PASAR.width / 2f,
                RECT_PASAR.y + RECT_PASAR.height / 2f,
                partida.puedePasarTurno() && !partida.isTerminada() ? TEXTO_CLARO : TEXTO_SUAVE,
                1.0f);

        // Piscina
        izquierdaArriba("Piscina de movimientos", 815f, 628f, TEXTO_CLARO, 1.0f);
        if (chips.isEmpty()) {
            izquierdaArriba("(vacia: pulsa Tirar dados)", 815f, 594f, TEXTO_SUAVE, 1.0f);
        }
        for (ChipVista chip : chips) {
            boolean activo = partida.getFase() == FaseTurno.ESPERANDO_MOVIMIENTO && !partida.isTerminada();
            centroTexto(chip.texto, chip.rect.x + chip.rect.width / 2f,
                    chip.rect.y + chip.rect.height / 2f,
                    activo ? TEXTO_OSCURO : TEXTO_SUAVE, 1.0f);
        }

        // Seleccion
        izquierdaArriba("Ficha: " + textoFichaSeleccionada(), 815f, 448f,
                fichaSeleccionada >= 0 ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Destinos: " + textoDestinosSeleccionados(), 815f, 430f,
                fichaSeleccionada >= 0 ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);

        String textoEjecutar = fichaSeleccionada < 0
                ? "Toca una ficha"
                : "Toca el destino";
        centroTexto(textoEjecutar, RECT_INFO.x + RECT_INFO.width / 2f,
                RECT_INFO.y + RECT_INFO.height / 2f,
                TEXTO_CLARO, 1.0f);
        centroTexto("Deshacer", RECT_DESHACER.x + RECT_DESHACER.width / 2f,
                RECT_DESHACER.y + RECT_DESHACER.height / 2f,
                !partida.isTerminada() && partida.puedeDeshacer() ? TEXTO_CLARO : TEXTO_SUAVE, 1.0f);

        // Mensajes (envueltos, ultimas 12 lineas)
        izquierdaArriba("Mensajes", 815f, 352f, TEXTO_CLARO, 1.0f);
        List<String> lineas = envolverMensajes(56);
        int maxLineas = 12;
        int inicio = Math.max(0, lineas.size() - maxLineas);
        float y = 332f;
        for (int i = inicio; i < lineas.size(); i++) {
            izquierdaArriba(lineas.get(i), 815f, y, TEXTO_SUAVE, 1.0f);
            y -= 17f;
        }

        // Leyenda / ayuda
        izquierdaArriba("Clic: ficha y luego su casilla destino.",
                815f, 112f, TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Atajos: Espacio tirar, P pasar, Esc limpiar.",
                815f, 94f, TEXTO_SUAVE, 1.0f);
        izquierdaArriba("Borde dorado = barrera; xN = fichas apiladas.",
                815f, 76f, TEXTO_SUAVE, 1.0f);
        lote.end();
    }

    private String textoEstadoFase() {
        if (partida.isTerminada()) {
            return "Partida terminada";
        }
        if (!partida.esTurnoPropio()) {
            return "Esperando turno de "
                    + DespachadorLocal.etiquetaJugador(partida.getJugadorActualId()) + "...";
        }
        switch (partida.getFase()) {
            case ESPERANDO_TIRADA:
                return "Pulsa Tirar dados.";
            case ESPERANDO_MOVIMIENTO:
                return "Toca una ficha y luego su destino.";
            case ESPERANDO_PASO_MANUAL:
                return "Sin movimientos legales: pulsa Pasar turno.";
            default:
                return "";
        }
    }

    private String textoMisColores() {
        List<Integer> colores = partida.getMisColores();
        if (colores == null || colores.isEmpty()) {
            return "(ninguno)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < colores.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("J").append(colores.get(i).intValue() + 1);
        }
        return sb.toString();
    }

    private String textoFichaSeleccionada() {
        if (fichaSeleccionada < 0) {
            return "(ninguna)";
        }
        Jugador jugador = partida.getJugadorActual();
        Ficha f = jugador.getFicha(fichaSeleccionada);
        String estado;
        if (f.estaEnCasa()) {
            estado = "en casa";
        } else if (f.estaEnTablero()) {
            estado = "en tablero";
        } else {
            estado = "coronada";
        }
        return DespachadorLocal.etiquetaJugador(partida.getJugadorActualId())
                + " ficha " + fichaSeleccionada + " (" + estado + ")";
    }

    private String textoDestinosSeleccionados() {
        if (fichaSeleccionada < 0) {
            return "(ninguno)";
        }
        return contarDestinosDistintos(movimientosDeSeleccionada()) + " casilla(s)";
    }

    private List<String> envolverMensajes(int maxChars) {
        List<String> lineas = new ArrayList<String>();
        for (String mensaje : mensajes) {
            String[] palabras = mensaje.split(" ");
            StringBuilder actual = new StringBuilder();
            for (String palabra : palabras) {
                if (actual.length() > 0 && actual.length() + 1 + palabra.length() > maxChars) {
                    lineas.add(actual.toString());
                    actual.setLength(0);
                }
                if (actual.length() > 0) {
                    actual.append(' ');
                }
                actual.append(palabra);
            }
            if (actual.length() > 0) {
                lineas.add(actual.toString());
            }
        }
        return lineas;
    }

    // ------------------------------------------------------------------
    // Overlay de victoria
    // ------------------------------------------------------------------

    private void dibujarOverlayVictoria() {
        if (!partida.isTerminada()) {
            return;
        }
        int ganadorId = partida.getGanadorId();
        ColorJugador colorGanador = ganadorId >= 0 ? ColorJugador.values()[ganadorId] : ColorJugador.ROJO;

        formas.begin(ShapeRenderer.ShapeType.Filled);
        formas.setColor(OVERLAY);
        formas.rect(0f, 0f, MUNDO_ANCHO, MUNDO_ALTO);
        formas.setColor(new Color(0.10f, 0.14f, 0.19f, 0.98f));
        formas.rect(330f, 235f, 620f, 350f);
        formas.setColor(COLOR_CASA[colorGanador.ordinal()]);
        formas.rect(330f, 235f, 620f, 16f);
        formas.setColor(COLOR_FICHA[colorGanador.ordinal()]);
        formas.circle(640f, 500f, 30f, 32);
        dibujarBotonFondo(RECT_REINICIAR, true, BOTON_OK, false);
        dibujarBotonFondo(RECT_SALIR, true, BOTON_ACTIVO, false);
        formas.end();

        formas.begin(ShapeRenderer.ShapeType.Line);
        Gdx.gl.glLineWidth(2f);
        formas.setColor(SELECCION);
        formas.rect(330f, 235f, 620f, 350f);
        Gdx.gl.glLineWidth(1f);
        formas.end();

        lote.begin();
        centroTexto("VICTORIA", 640f, 552f, SELECCION, 2.0f);
        String nombre = ganadorId >= 0
                ? DespachadorLocal.etiquetaJugador(ganadorId)
                : "Sin ganador";
        centroTexto(nombre + " ha coronado sus 4 fichas", 640f, 452f, TEXTO_CLARO, 1.0f);
        centroTexto("Fin de la partida", 640f, 420f, TEXTO_SUAVE, 1.0f);
        centroTexto("Nueva partida", RECT_REINICIAR.x + RECT_REINICIAR.width / 2f,
                RECT_REINICIAR.y + RECT_REINICIAR.height / 2f, TEXTO_CLARO, 1.0f);
        centroTexto("Salir", RECT_SALIR.x + RECT_SALIR.width / 2f,
                RECT_SALIR.y + RECT_SALIR.height / 2f, TEXTO_CLARO, 1.0f);
        if (ganadorId >= 0) {
            centroTexto("J" + (ganadorId + 1), 640f, 500f,
                    colorGanador == ColorJugador.AMARILLO ? TEXTO_OSCURO : TEXTO_CLARO, 1.0f);
        }
        lote.end();
    }

    // ------------------------------------------------------------------
    // Helpers de texto
    // ------------------------------------------------------------------

    private void izquierdaArriba(String texto, float x, float yArriba, Color color, float escala) {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        fuente.getData().setScale(escala);
        fuente.setColor(color);
        layout.setText(fuente, texto);
        fuente.draw(lote, layout, x, yArriba);
    }

    private void centroTexto(String texto, float cx, float cy, Color color, float escala) {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        fuente.getData().setScale(escala);
        fuente.setColor(color);
        layout.setText(fuente, texto);
        fuente.draw(lote, layout, cx - layout.width / 2f, cy + layout.height / 2f);
    }
}
