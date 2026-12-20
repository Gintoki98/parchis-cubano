package parchis.app;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import parchis.controlador.DespachadorLocal;
import parchis.vista.VistaParchis;

/** Arranque desktop libGDX (backend LWJGL3) en modo hot-seat local. */
public final class LauncherLwjgl3 {

    private LauncherLwjgl3() {
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Parchis Cubano - Fase 2 (Hot-seat)");
        config.setWindowedMode(1280, 860);
        config.setResizable(true);
        config.useVsync(true);
        config.setForegroundFPS(60);

        new Lwjgl3Application(new VistaParchis(() -> new DespachadorLocal()), config);
    }
}
