package parchis.app;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import parchis.controlador.DespachadorLocal;
import parchis.vista.VistaParchis;

/**
 * Unico arranque desktop: abre el menu principal (Hotseat / En Red /
 * Ajustes). El modo de juego se elige desde la propia vista, no por argumentos.
 */
public final class LauncherLwjgl3 {

    private LauncherLwjgl3() {
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Parchis Cubano");
        config.setWindowedMode(1280, 860);
        config.setResizable(true);
        config.useVsync(true);
        config.setForegroundFPS(60);

        new Lwjgl3Application(new VistaParchis(() -> new DespachadorLocal()), config);
    }
}
