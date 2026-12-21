package parchis.app;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import parchis.controlador.DespachadorLocal;
import parchis.vista.VistaParchis;

/** Arranque desktop libGDX (backend LWJGL3): sin args = hot-seat local; --host = servidor LAN; --cliente &lt;ip&gt; [puerto] [nombre] = cliente LAN. */
public final class LauncherLwjgl3 {

    private LauncherLwjgl3() {
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle(tituloDe(args));
        config.setWindowedMode(1280, 860);
        config.setResizable(true);
        config.useVsync(true);
        config.setForegroundFPS(60);

        VistaParchis vista = crearVista(args);
        new Lwjgl3Application(vista, config);
    }

    private static VistaParchis crearVista(String[] args) {
        boolean esHost = false;
        String ip = null;
        int puerto = 5050;
        String nombre = "Jugador";
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("--host".equals(arg)) {
                esHost = true;
                nombre = "Host";
            } else if ("--cliente".equals(arg)) {
                if (i + 1 < args.length) {
                    ip = args[++i];
                }
                if (i + 1 < args.length && esNumero(args[i + 1])) {
                    puerto = Integer.parseInt(args[++i]);
                }
                if (i + 1 < args.length) {
                    nombre = args[++i];
                }
            } else if ("--puerto".equals(arg) && i + 1 < args.length && esNumero(args[i + 1])) {
                puerto = Integer.parseInt(args[++i]);
            }
        }
        if (esHost) {
            return new VistaParchis(VistaParchis.ModoVista.HOST, null, puerto, nombre);
        }
        if (ip != null) {
            return new VistaParchis(VistaParchis.ModoVista.CLIENTE, ip, puerto, nombre);
        }
        return new VistaParchis(() -> new DespachadorLocal());
    }

    private static boolean esNumero(String texto) {
        try {
            Integer.parseInt(texto);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String tituloDe(String[] args) {
        for (String arg : args) {
            if ("--host".equals(arg)) {
                return "Parchis Cubano - Fase 3 (Host LAN)";
            }
            if ("--cliente".equals(arg)) {
                return "Parchis Cubano - Fase 3 (Cliente LAN)";
            }
        }
        return "Parchis Cubano - Fase 2 (Hot-seat)";
    }
}
