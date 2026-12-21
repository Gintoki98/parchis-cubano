package parchis.vista;

import java.util.Objects;
import java.util.Random;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Rectangle;

import parchis.controlador.ResultadoDados;

/**
 * Animacion 2D de la tirada de dos dados d6, adaptada del mecanismo de
 * Slice &amp; Dice (cuerpos rigidos Bullet dentro de una bandeja con paredes):
 * los dados nacen sobre la bandeja, caen por gravedad, rebotan contra el suelo
 * y las paredes, giran mostrando caras cambiantes, se empujan entre ellos y al
 * quedar casi quietos cerca del suelo "se posan" mostrando su cara final.
 *
 * <p>La vista NO decide el resultado: el resultado es de
 * {@code parchis.controlador.Dados} (unica autoridad, ver AGENTS.md). Esta
 * clase solo recibe el {@link ResultadoDados} ya generado y anima los dados
 * hasta posarse en esos valores, igual que en Slice &amp; Dice la cara se lee
 * al detenerse el cuerpo. Asi la animacion nunca puede contradecir al
 * controlador (ni a un futuro host de red).
 *
 * <p>Uso (desde VistaParchis, coordenadas del mundo 1280x860):
 * <pre>
 * // campo: private final DadosAnimados dadosAnimados =
 * //     new DadosAnimados(new Rectangle(230f, 240f, 340f, 340f), 72f);
 * // en render(): dadosAnimados.actualizar(Gdx.graphics.getDeltaTime());
 * // en render(), al final (sobre el tablero/panel):
 * //     dadosAnimados.dibujar(formas);
 * // al tirar (solo si el comando tuvo exito):
 * //     dadosAnimados.lanzar(partida.getUltimaTirada(), null);
 * </pre>
 *
 * <p>No posee el {@link ShapeRenderer} (es prestado): no lo crea ni lo libera.
 * {@link #dibujar(ShapeRenderer)} abre y cierra sus propias pasadas, asi que
 * debe llamarse fuera de cualquier begin/end ajeno.
 */
public class DadosAnimados {

    // Constantes de movimiento (mundo 1280x860, unidades = pixeles del mundo)
    private static final float GRAVEDAD = 3200f;          // px/s^2
    private static final float REBOTE_SUELO = 0.46f;      // restitucion vertical
    private static final float REBOTE_PARED = 0.68f;      // restitucion lateral
    private static final float REBOTE_ENTRE_DADOS = 0.55f;
    private static final float FRICCION_SUELO = 0.62f;    // velocidad horizontal tras rebotar en el suelo
    private static final float GIRO_TRAS_REBOTE = 0.50f;  // velocidad angular tras rebotar
    private static final float UMBRAL_VEL_LINEAL = 45f;   // px/s (analogo a isStopped()/isMoving() de Slice & Dice)
    private static final float UMBRAL_VEL_ANGULAR = 55f;  // grados/s
    private static final float TIEMPO_PARA_POSARSE = 0.10f;
    private static final float DURACION_POSADO = 0.18f;
    private static final float DURACION_VIAJE_CASA = 0.7f; // vuelo suave de reposo a la casa del jugador
    private static final float DURACION_MAXIMA = 3.5f;    // seguro: nunca quedarse animando para siempre

    private static final Color COLOR_BANDEJA = new Color(0.05f, 0.07f, 0.09f, 0.30f);
    private static final Color COLOR_BORDE_BANDEJA = new Color(0.85f, 0.90f, 0.94f, 0.55f);
    private static final Color COLOR_SOMBRA = new Color(0f, 0f, 0f, 1f);
    private static final Color COLOR_CARA = new Color(0.97f, 0.95f, 0.90f, 1f);
    private static final Color COLOR_PIP = new Color(0.12f, 0.14f, 0.18f, 1f);

    // Rejilla 3x3 de pips por valor (indice 1..6)
    private static final int[][][] PATRONES = {
        {},
        { { 0, 0 } },
        { { -1, -1 }, { 1, 1 } },
        { { -1, -1 }, { 0, 0 }, { 1, 1 } },
        { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } },
        { { -1, -1 }, { 1, -1 }, { 0, 0 }, { -1, 1 }, { 1, 1 } },
        { { -1, -1 }, { -1, 0 }, { -1, 1 }, { 1, -1 }, { 1, 0 }, { 1, 1 } }
    };

    private enum Estado {
        EN_VUELO, POSANDOSE, DETENIDO, VIAJANDO_A_CASA
    }

    private static final class DadoAnimado {
        float x;
        float y;
        float vx;
        float vy;
        float rotacion;        // grados, sentido antihorario (y hacia arriba en libGDX)
        float velAngular;      // grados/s
        int valorVisible = 1;
        int valorFinal = 1;
        Estado estado = Estado.DETENIDO;
        float tiempoEstable;
        float timerCara;
        float timerPosado;
        float rotacionInicio;
        float rotacionDestino;
        float viajeOrigenX;
        float viajeOrigenY;
        float viajeDestinoX;
        float viajeDestinoY;
        float viajeTiempo;
        boolean llegoACasa;

        void reset(float x, float y, int valor) {
            this.x = x;
            this.y = y;
            this.vx = 0f;
            this.vy = 0f;
            this.rotacion = 0f;
            this.velAngular = 0f;
            this.valorVisible = valor;
            this.valorFinal = valor;
            this.estado = Estado.DETENIDO;
            this.tiempoEstable = 0f;
            this.timerCara = 0f;
            this.timerPosado = 0f;
            this.llegoACasa = false;
        }
    }

    private final Rectangle bandeja;
    private final float tamano;
    private final Random random;
    private final DadoAnimado[] dados = { new DadoAnimado(), new DadoAnimado() };

    private boolean visible;
    private boolean mostrarBandeja = true;
    private float tiempoTirada;
    private Runnable alTerminar;
    // Destino de reposo (casa del jugador que tiro), usado tras posarse.
    private boolean destinoCasaDefinido;
    private boolean viajeCasaIniciado;
    private final float[] destinoCasa = new float[4]; // dado1X, dado1Y, dado2X, dado2Y

    /**
     * @param bandeja rectangulo del mundo donde caen los dados (su borde inferior es el suelo)
     * @param tamanoDado lado del dado en unidades del mundo
     */
    public DadosAnimados(Rectangle bandeja, float tamanoDado) {
        this(bandeja, tamanoDado, new Random());
    }

    public DadosAnimados(Rectangle bandeja, float tamanoDado, Random random) {
        this.bandeja = new Rectangle(Objects.requireNonNull(bandeja, "bandeja"));
        if (tamanoDado <= 0f) {
            throw new IllegalArgumentException("tamanoDado debe ser positivo: " + tamanoDado);
        }
        this.tamano = tamanoDado;
        this.random = Objects.requireNonNull(random, "random");
        colocarEnReposo(new ResultadoDados(1, 2));
        this.visible = false;
    }

    // ------------------------------------------------------------------
    // API publica
    // ------------------------------------------------------------------

    /**
     * Lanza la animacion hacia el resultado ya decidido por el controlador.
     *
     * @param destino resultado de {@code partida.getUltimaTirada()} tras despachar AccionTirar
     * @param alTerminar se ejecuta (en el hilo de render) cuando ambos dados se posan; puede ser null
     * @return false si ya hay una tirada en curso (hay que ignorar el toque)
     */
    public boolean lanzar(ResultadoDados destino, Runnable alTerminar) {
        Objects.requireNonNull(destino, "destino");
        if (estaAnimando()) {
            return false;
        }
        int[] finales = { destino.getDado1(), destino.getDado2() };
        float cx = bandeja.x + bandeja.width / 2f;
        for (int i = 0; i < dados.length; i++) {
            DadoAnimado d = dados[i];
            d.valorFinal = finales[i];
            if (finales[i] <= 0) {
                // Tirada de un solo dado: el segundo dado no se anima ni se dibuja.
                d.valorVisible = 0;
                d.estado = Estado.DETENIDO;
                d.tiempoEstable = 0f;
                d.timerCara = 0f;
                d.timerPosado = 0f;
                d.llegoACasa = false;
                continue;
            }
            d.valorVisible = caraAleatoria();
            d.x = cx + (i == 0 ? -tamano * 1.1f : tamano * 1.1f) + aleatorio(-35f, 35f);
            d.y = bandeja.y + bandeja.height + tamano * aleatorio(0.4f, 0.9f);
            d.vx = aleatorio(-170f, 170f);
            d.vy = aleatorio(240f, 500f);              // sale hacia arriba y cae sobre la bandeja
            d.rotacion = aleatorio(0f, 360f);
            d.velAngular = aleatorio(360f, 720f) * (random.nextBoolean() ? 1f : -1f);
            d.estado = Estado.EN_VUELO;
            d.tiempoEstable = 0f;
            d.timerCara = 0f;
            d.timerPosado = 0f;
            d.llegoACasa = false;
        }
        this.visible = true;
        this.tiempoTirada = 0f;
        this.alTerminar = alTerminar;
        this.destinoCasaDefinido = false;
        this.viajeCasaIniciado = false;
        return true;
    }

    /**
     * Define donde deben reposar los dados tras posarse (p. ej. sobre la
     * casa del jugador que tiro), para no obstruir el tablero. Llamar
     * DESPUES de {@link #lanzar(ResultadoDados, Runnable)}: al quedar ambos
     * dados detenidos, vuelan suavemente hasta estas posiciones. Durante
     * ese vuelo {@link #estaAnimando()} ya es false (los valores estan
     * establecidos), asi que la entrada no se bloquea.
     */
    public void establecerDestinoAlPosarse(float dado1X, float dado1Y, float dado2X, float dado2Y) {
        destinoCasa[0] = dado1X;
        destinoCasa[1] = dado1Y;
        destinoCasa[2] = dado2X;
        destinoCasa[3] = dado2Y;
        destinoCasaDefinido = true;
        viajeCasaIniciado = false;
    }

    /**
     * True mientras algun dado sigue en el aire o posandose: la entrada debe
     * ignorarse. El vuelo suave de reposo a la casa (VIAJANDO_A_CASA) no
     * cuenta: los valores ya estan establecidos.
     */
    public boolean estaAnimando() {
        return enMovimiento(dados[0]) || enMovimiento(dados[1]);
    }

    private static boolean enMovimiento(DadoAnimado d) {
        return d.estado == Estado.EN_VUELO || d.estado == Estado.POSANDOSE;
    }

    /** Muestra el resultado ya posado, sin animacion (util al sincronizar estado remoto). */
    public void sincronizarCon(ResultadoDados resultado) {
        Objects.requireNonNull(resultado, "resultado");
        colocarEnReposo(resultado);
        this.visible = true;
        this.alTerminar = null;
        this.destinoCasaDefinido = false;
        this.viajeCasaIniciado = false;
    }

    /** Oculta los dados (p. ej. al reiniciar la partida). */
    public void ocultar() {
        this.visible = false;
        this.alTerminar = null;
        this.destinoCasaDefinido = false;
        this.viajeCasaIniciado = false;
        for (DadoAnimado d : dados) {
            if (d.estado == Estado.VIAJANDO_A_CASA) {
                d.estado = Estado.DETENIDO;
            }
        }
    }

    public void setMostrarBandeja(boolean mostrarBandeja) {
        this.mostrarBandeja = mostrarBandeja;
    }

    /**
     * Avanza la fisica un paso. Llamar una vez por fotograma, antes de dibujar.
     */
    public void actualizar(float delta) {
        if (!visible) {
            return;
        }
        float dt = Math.min(Math.max(delta, 0f), 0.05f);
        if (dt == 0f) {
            return;
        }
        tiempoTirada += dt;
        for (DadoAnimado d : dados) {
            actualizarDado(d, dt);
        }
        chocarEntreDados();
        if (destinoCasaDefinido && !viajeCasaIniciado && !estaAnimando()) {
            iniciarViajeACasa();
        }
        actualizarViajeACasa(dt);
        if (!estaAnimando() && alTerminar != null) {
            Runnable callback = alTerminar;
            alTerminar = null;
            callback.run();
        }
    }

    /**
     * Dibuja la bandeja y los dados. Abre y cierra sus propias pasadas de
     * relleno y de linea: llamar fuera de cualquier begin/end del llamante.
     */
    public void dibujar(ShapeRenderer formas) {
        if (!visible) {
            return;
        }
        formas.begin(ShapeRenderer.ShapeType.Filled);
        if (mostrarBandeja) {
            formas.setColor(COLOR_BANDEJA);
            formas.rect(bandeja.x, bandeja.y, bandeja.width, bandeja.height);
        }
        for (DadoAnimado d : dados) {
            if (d.valorFinal > 0) {
                dibujarSombra(formas, d);
            }
        }
        for (DadoAnimado d : dados) {
            if (d.valorFinal > 0) {
                dibujarCuerpo(formas, d);
            }
        }
        formas.end();

        formas.begin(ShapeRenderer.ShapeType.Line);
        if (mostrarBandeja) {
            formas.setColor(COLOR_BORDE_BANDEJA);
            formas.rect(bandeja.x, bandeja.y, bandeja.width, bandeja.height);
        }
        for (DadoAnimado d : dados) {
            if (d.valorFinal > 0) {
                dibujarBorde(formas, d);
            }
        }
        formas.end();
    }

    // ------------------------------------------------------------------
    // Fisica
    // ------------------------------------------------------------------

    private void actualizarDado(DadoAnimado d, float dt) {
        if (d.estado == Estado.DETENIDO || d.estado == Estado.VIAJANDO_A_CASA) {
            return;
        }
        if (d.estado == Estado.POSANDOSE) {
            d.timerPosado += dt;
            float t = Math.min(d.timerPosado / DURACION_POSADO, 1f);
            float suave = t * t * (3f - 2f * t);
            d.rotacion = d.rotacionInicio + (d.rotacionDestino - d.rotacionInicio) * suave;
            d.y = sueloY() + (d.y - sueloY()) * (1f - suave);
            if (t >= 1f) {
                d.y = sueloY();
                d.rotacion = d.rotacionDestino;
                d.valorVisible = d.valorFinal;
                d.estado = Estado.DETENIDO;
            }
            return;
        }

        // En vuelo: gravedad, rozamiento del aire y giro.
        d.vy -= GRAVEDAD * dt;
        float arrastre = (float) Math.exp(-0.12 * dt);
        d.vx *= arrastre;
        d.vy *= arrastre;
        d.x += d.vx * dt;
        d.y += d.vy * dt;
        d.rotacion += d.velAngular * dt;

        float suelo = sueloY();
        float mitad = tamano / 2f;

        // Suelo: rebote + friccion horizontal + cambio de cara (el "clack" de Slice & Dice).
        if (d.y < suelo) {
            d.y = suelo;
            if (d.vy < 0f) {
                d.vy = -d.vy * REBOTE_SUELO;
                d.vx *= FRICCION_SUELO;
                d.velAngular *= GIRO_TRAS_REBOTE;
                d.valorVisible = caraAleatoria();
                d.timerCara = 0f;
            }
        }
        // Paredes laterales de la bandeja.
        if (d.x < bandeja.x + mitad) {
            d.x = bandeja.x + mitad;
            d.vx = Math.abs(d.vx) * REBOTE_PARED;
            d.velAngular *= GIRO_TRAS_REBOTE;
        } else if (d.x > bandeja.x + bandeja.width - mitad) {
            d.x = bandeja.x + bandeja.width - mitad;
            d.vx = -Math.abs(d.vx) * REBOTE_PARED;
            d.velAngular *= GIRO_TRAS_REBOTE;
        }
        // Techo blando: si sale por arriba, que vuelva a entrar cayendo.
        float techo = bandeja.y + bandeja.height + tamano * 1.5f;
        if (d.y > techo) {
            d.y = techo;
            d.vy = Math.min(d.vy, 0f);
        }

        // Mientras se mueve, las caras van rotando (efecto de tumbo 3D).
        d.timerCara -= dt;
        if (d.timerCara <= 0f) {
            d.valorVisible = caraAleatoria();
            d.timerCara = aleatorio(0.05f, 0.11f);
        }

        // Deteccion de parada, analogia de isStopped(): apenas se mueve, esta
        // cerca del suelo, y se mantiene asi un instante (o agota el tiempo maximo).
        float velocidad = (float) Math.sqrt(d.vx * d.vx + d.vy * d.vy);
        boolean cercaDelSuelo = d.y <= suelo + tamano * 0.08f;
        boolean casiQuieto = velocidad < UMBRAL_VEL_LINEAL
                && Math.abs(d.velAngular) < UMBRAL_VEL_ANGULAR;
        if (cercaDelSuelo && casiQuieto) {
            d.tiempoEstable += dt;
        } else {
            d.tiempoEstable = 0f;
        }
        if (d.tiempoEstable >= TIEMPO_PARA_POSARSE || tiempoTirada >= DURACION_MAXIMA) {
            empezarPosado(d);
        }
    }

    private void empezarPosado(DadoAnimado d) {
        d.estado = Estado.POSANDOSE;
        d.timerPosado = 0f;
        d.rotacionInicio = d.rotacion;
        // El dado se aplana como en 3D: rotacion al multiplo de 90 grados mas cercano.
        d.rotacionDestino = Math.round(d.rotacion / 90f) * 90f;
    }

    /** Ambos dados ya se posaron: vuelan suavemente a su destino de reposo (la casa). */
    private void iniciarViajeACasa() {
        viajeCasaIniciado = true;
        for (int i = 0; i < dados.length; i++) {
            DadoAnimado d = dados[i];
            d.viajeOrigenX = d.x;
            d.viajeOrigenY = d.y;
            d.viajeDestinoX = destinoCasa[i * 2];
            d.viajeDestinoY = destinoCasa[i * 2 + 1];
            d.viajeTiempo = 0f;
            d.estado = Estado.VIAJANDO_A_CASA;
        }
    }

    private void actualizarViajeACasa(float dt) {
        if (!viajeCasaIniciado) {
            return;
        }
        boolean terminados = true;
        for (DadoAnimado d : dados) {
            if (d.estado != Estado.VIAJANDO_A_CASA) {
                continue;
            }
            d.viajeTiempo += dt;
            float t = Math.min(d.viajeTiempo / DURACION_VIAJE_CASA, 1f);
            float suave = t * t * (3f - 2f * t); // smoothstep: arranque y llegada suaves
            d.x = d.viajeOrigenX + (d.viajeDestinoX - d.viajeOrigenX) * suave;
            d.y = d.viajeOrigenY + (d.viajeDestinoY - d.viajeOrigenY) * suave;
            if (t >= 1f) {
                d.x = d.viajeDestinoX;
                d.y = d.viajeDestinoY;
                d.estado = Estado.DETENIDO;
                d.llegoACasa = true;
            } else {
                terminados = false;
            }
        }
        if (terminados) {
            viajeCasaIniciado = false;
            destinoCasaDefinido = false;
        }
    }

    private void chocarEntreDados() {
        DadoAnimado a = dados[0];
        DadoAnimado b = dados[1];
        if (a.estado == Estado.DETENIDO && b.estado == Estado.DETENIDO) {
            return;
        }
        if (a.estado == Estado.VIAJANDO_A_CASA || b.estado == Estado.VIAJANDO_A_CASA) {
            return;
        }
        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float dist2 = dx * dx + dy * dy;
        float radio = tamano * 0.62f;
        float minDist = radio * 2f;
        if (dist2 >= minDist * minDist || dist2 <= 1e-6f) {
            return;
        }
        float dist = (float) Math.sqrt(dist2);
        float nx = dx / dist;
        float ny = dy / dist;
        float solape = (minDist - dist) / 2f;
        moverSegunEstado(a, -nx * solape, -ny * solape);
        moverSegunEstado(b, nx * solape, ny * solape);

        float rvx = b.vx - a.vx;
        float rvy = b.vy - a.vy;
        float velNormal = rvx * nx + rvy * ny;
        if (velNormal < 0f) {
            float impulso = -(1f + REBOTE_ENTRE_DADOS) * velNormal / 2f;
            if (a.estado == Estado.EN_VUELO) {
                a.vx -= impulso * nx;
                a.vy -= impulso * ny;
                a.velAngular += aleatorio(-70f, 70f);
            }
            if (b.estado == Estado.EN_VUELO) {
                b.vx += impulso * nx;
                b.vy += impulso * ny;
                b.velAngular += aleatorio(-70f, 70f);
            }
            a.valorVisible = caraAleatoria();
            b.valorVisible = caraAleatoria();
        }
    }

    private static void moverSegunEstado(DadoAnimado d, float dx, float dy) {
        if (d.estado == Estado.EN_VUELO) {
            d.x += dx;
            d.y += dy;
        }
    }

    // ------------------------------------------------------------------
    // Dibujo
    // ------------------------------------------------------------------

    private void dibujarSombra(ShapeRenderer formas, DadoAnimado d) {
        // Ya reposando sobre la casa: sin sombra (se desvanecio en el viaje).
        if (d.estado == Estado.DETENIDO && d.llegoACasa) {
            return;
        }
        // En vuelo la sombra se ancla al suelo de la bandeja; en viaje a la
        // casa se va haciendo transparente hasta hacerse invisible al llegar;
        // en reposo en la bandeja va justo debajo del dado.
        boolean enAire = d.estado == Estado.EN_VUELO || d.estado == Estado.POSANDOSE;
        boolean viajando = d.estado == Estado.VIAJANDO_A_CASA;
        float altura = enAire ? Math.max(d.y - sueloY(), 0f) : 0f;
        float fraccion = Math.min(altura / Math.max(bandeja.height, 1f), 1f);
        float alfa;
        if (viajando) {
            float avance = Math.min(d.viajeTiempo / DURACION_VIAJE_CASA, 1f);
            alfa = 0.34f * (1f - avance);
        } else if (enAire) {
            alfa = 0.34f * (1f - fraccion * 0.75f);
        } else {
            alfa = 0.20f;
        }
        if (alfa <= 0.001f) {
            return;
        }
        float radio = enAire ? tamano * (0.46f - fraccion * 0.16f) : tamano * 0.40f;
        float cy = enAire ? sueloY() - tamano * 0.18f : d.y - tamano * 0.62f;
        formas.setColor(COLOR_SOMBRA.r, COLOR_SOMBRA.g, COLOR_SOMBRA.b, alfa);
        formas.circle(d.x, cy, radio, 20);
    }

    private void dibujarCuerpo(ShapeRenderer formas, DadoAnimado d) {
        float[] esquinas = esquinasRotadas(d);
        formas.setColor(COLOR_CARA);
        formas.triangle(esquinas[0], esquinas[1], esquinas[2], esquinas[3], esquinas[4], esquinas[5]);
        formas.triangle(esquinas[0], esquinas[1], esquinas[4], esquinas[5], esquinas[6], esquinas[7]);
        dibujarPips(formas, d);
    }

    private void dibujarBorde(ShapeRenderer formas, DadoAnimado d) {
        float[] e = esquinasRotadas(d);
        formas.setColor(COLOR_PIP);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            formas.line(e[i * 2], e[i * 2 + 1], e[j * 2], e[j * 2 + 1]);
        }
    }

    private void dibujarPips(ShapeRenderer formas, DadoAnimado d) {
        formas.setColor(COLOR_PIP);
        int valor = Math.max(1, Math.min(6, d.valorVisible));
        float paso = tamano * 0.26f;
        float radioPip = tamano * 0.085f;
        double rad = Math.toRadians(d.rotacion);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        for (int[] celda : PATRONES[valor]) {
            float lx = celda[0] * paso;
            float ly = celda[1] * paso;
            float px = d.x + lx * cos - ly * sin;
            float py = d.y + lx * sin + ly * cos;
            formas.circle(px, py, radioPip, 12);
        }
    }

    private float[] esquinasRotadas(DadoAnimado d) {
        float mitad = tamano / 2f;
        double rad = Math.toRadians(d.rotacion);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float[][] locales = {
            { -mitad, -mitad }, { mitad, -mitad }, { mitad, mitad }, { -mitad, mitad }
        };
        float[] out = new float[8];
        for (int i = 0; i < 4; i++) {
            float lx = locales[i][0];
            float ly = locales[i][1];
            out[i * 2] = d.x + lx * cos - ly * sin;
            out[i * 2 + 1] = d.y + lx * sin + ly * cos;
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private void colocarEnReposo(ResultadoDados resultado) {
        float cx = bandeja.x + bandeja.width / 2f;
        dados[0].reset(cx - tamano * 0.85f, sueloY(), resultado.getDado1());
        dados[1].reset(cx + tamano * 0.85f, sueloY(), resultado.getDado2());
    }

    private float sueloY() {
        return bandeja.y + tamano / 2f;
    }

    private int caraAleatoria() {
        return 1 + random.nextInt(6);
    }

    private float aleatorio(float minimo, float maximo) {
        return minimo + random.nextFloat() * (maximo - minimo);
    }
}
