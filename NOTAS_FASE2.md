# Fase 2 — Vista libGDX desktop (hot-seat)

## Entorno y dependencias
- Java 1.8.0_471 (`javac` 1.8.0_462).
- libGDX 1.12.1 + backend LWJGL3 3.3.3, solo escritorio Linux x64. Sin módulos Android.
- Jars mínimos descargados de Maven Central en `libs/` (≈5,9 MB, 16 jars): `gdx`, `gdx-backend-lwjgl3`, `gdx-platform:natives-desktop`, `gdx-jnigen-loader` y los módulos LWJGL (`lwjgl`, `lwjgl-glfw`, `lwjgl-jemalloc`, `lwjgl-openal`, `lwjgl-opengl`, `lwjgl-stb`) con sus `natives-linux`. No se descargó Gradle ni Android SDK/Studio.
- No hay Gradle instalado: se compila con `javac` y los jars de `libs/`.

## Comandos
```bash
./compilar.sh      # compila todo src/ en build/
./probar.sh        # PruebasFase1 (31) + PruebasFase2 (7)
./ejecutar.sh      # abre la ventana libGDX (1280x860)
```
Equivalente manual:
```bash
javac -encoding UTF-8 -cp "libs/*" -d build $(find src -name '*.java')
java -cp "build:libs/*" parchis.app.LauncherLwjgl3
```

## Conexión vista -> controlador
- `modelo` y `controlador` de Fase 1 no cambiaron sus reglas. Se agregaron clases puras:
  - `parchis.comandos`: `ComandoAccion`, `AccionTirar`, `AccionMoverFicha`, `AccionPasarTurno`, `AccionSacarFicha` y `SerializadorComandos` (Data streams Java puro, ids `jugadorId` 0..3 = ROJO, AZUL, AMARILLO, VERDE; `fichaId` 0..3).
  - `parchis.controlador`: `EventoPartida`, `ResultadoComando`, `DespachadorComandos`, `FachadaPartida`, `DespachadorLocal`.
- `DespachadorLocal` implementa `FachadaPartida` y envuelve a `GestorPartida`:
  - Valida que el comando venga del jugador actual, que la fase lo permita y que el movimiento exista en `GestorPartida.obtenerMovimientosLegales()`.
  - `AccionSacarFicha` busca un `Movimiento.Tipo.SALIDA`; `AccionMoverFicha` busca un `MOVER`/`MOVER_RECORTADO` con el `fichaId` y `valorMovimiento` indicados.
  - Devuelve `ResultadoComando` con eventos (`TIRADA`, `SIN_MOVIMIENTOS`, `SALIDA`, `MOVIMIENTO`, `CAPTURA`, `CORONACION`, `TERCER_DOBLE`, `PASO_TURNO`, `REPITE_TIRADA`, `VICTORIA`) derivados de comparar estado antes/despues; no reimplementa reglas.
- `VistaParchis` (libGDX, `parchis.vista`) solo usa la interfaz `FachadaPartida`:
  - Para dibujar lee `getTablero()`, `getJugador(i)`, `getPiscina()`, `getFase()`, `getUltimaTirada()`, `getGanadorId()` y `obtenerMovimientosLegales()`.
  - Para actuar emite `AccionTirar`, `AccionSacarFicha`, `AccionMoverFicha` o `AccionPasarTurno` mediante `partida.despachar(comando)` y muestra los mensajes de los eventos recibidos.
- `LauncherLwjgl3` (`parchis.app`) crea `VistaParchis(() -> new DespachadorLocal())` y la arranca con `Lwjgl3Application`.

## Cambios gráficos y de dobles (aplicados)

1. **Casas borde con borde, cuadrantes compactados y casillas perpendiculares**:
   - Cada casa ocupa **todo su cuadrante (272×272 px), borde con borde** con el marco del
     tablero y con las casillas adyacentes, en su esquina correspondiente (ROJO
     abajo-izquierda, AZUL arriba-izquierda, AMARILLO arriba-derecha, VERDE abajo-derecha).
   - El área de cada cuadrante se compacta de 344 a **272 px**; el espacio ganado lo ocupan
     los brazos, que pasan a ser más anchos (204 px).
   - Las casillas se extienden en sentido **perpendicular a su brazo, hacia las casas**:
     brazos horizontales → casillas **34×68 px** (largas en vertical); brazos verticales →
     **68×34 px** (largas en horizontal). Ratio 2:1, estiradas más que en la versión anterior.
   - Con 2 fichas en una casilla quedan lado a lado sobre el eje largo (68 px) sin solaparse;
     el apilado de 3/4 también se dispone sobre ese eje.

2. **Sentido antihorario, salidas y grises corregidos**:
   - El recorrido del anillo es **antihorario** (contrario a las manecillas del reloj).
   - Salidas según la numeración mostrada: **6 = ROJO** (índice 5, brazo izquierdo, hacia el este),
     **23 = VERDE** (índice 22, brazo inferior, hacia el norte), **40 = AMARILLO** (índice 39,
     brazo derecho, hacia el oeste) y **57 = AZUL** (índice 56, brazo superior, hacia el sur).
     Desde ROJO el orden antihorario es VERDE → AMARILLO → AZUL.
   - Casillas grises: solo **1, 13, 18, 30, 35, 47, 52 y 64** (8 en total; desplazamientos 7
     y 12 desde cada salida). Las 4 anteriores de más quedan como blancas.
   - Implementado en el modelo (`Tablero.getIndiceInicio`, tramos de 17 desde cada salida, grises
     en desplazamientos 4/8/12) y en el mapeo visual `celdasAnillo` de la vista. Es una
     redefinición de la representación del anillo: las distancias relativas no cambian.

3. **Dobles sin fichas fuera**:
   - Si un jugador sin fichas en tablero saca dobles sin 5 (sin salida posible), **vuelve a
     tirar** conservando la racha (evento `REPITE_TIRADA` en el HUD, sin botón «Pasar turno»).
   - Al **3.er doble** consecutivo, como no hay ficha que devolver, **simplemente pasa el turno**
     y la racha se reinicia. Implementado en `GestorPartida.tirarDados()` y reflejado en
     `DespachadorLocal`.

## Pruebas Fase 2 (`parchis.pruebas.PruebasFase2`)
- Serializacion ida/vuelta de los 4 comandos y rechazo de tipos invalidos.
- Validacion de turno/fase/acciones legales (incluye rechazo de capturadora usando su +10).
- Captura y bonus +10 mediante comandos, pase manual, 3er doble, coronacion y victoria.

## Comandos de acción (AGENTS.md sección 9)
- `AccionTirar(jugadorId)`: pide tirar los dos dados para el jugador.
- `AccionMoverFicha(jugadorId, fichaId, movimiento)`: mueve una ficha usando un valor de la piscina.
- `AccionPasarTurno(jugadorId)`: pase manual cuando no hay movimientos legales.
- `AccionSacarFicha(jugadorId, fichaId)`: saca una ficha de casa con un 5 natural.
- Serialización con `SerializadorComandos` usando Data streams Java puro; lista para TCP Fase 3.

## Entregables
- `compilar.sh`, `ejecutar.sh`, `probar.sh`: scripts auxiliares.
- `NOTAS_FASE2.md`: decisiones y nota de los cambios gráficos.
- Estructura completa vista en `src/parchis/vista/VistaParchis.java`, `src/parchis/controlador/DespachadorLocal.java`, etc.

## Correcciones de flujo: combinados, inmovilidad y deshacer
- Combinados con varias fichas fuera: al tocar una ficha se muestran todos sus destinos
  legales (dados individuales, bonus y cualquier suma combinada, p. ej. 4+10=14). Tocar el
  destino ejecuta el movimiento; los chips de piscina quedan solo informativos.
- Inmovilidad: la ficha que captura (o corona habiendo más fichas en juego) queda con velo
  oscuro y no puede moverse en esa tirada; si otra ficha captura, se libera y la inmovilidad
  pasa a la nueva capturadora (`GestorPartida.getFichaInmovilizada()`).
- Botón «Deshacer» en el panel: habilitado solo en mitad de la tirada con movimientos propios
  ya ejecutados; restaura el snapshot anterior (las fichas se deslizan de vuelta).

## Pendientes Fase 3 (LAN/Wi-Fi)
- Servidor TCP host autoritativo y cliente `FachadaPartida` remoto.
- Framing/versionado y serialización de comandos, eventos y snapshot de estado.
- Lobby, asignación de jugador/color, inicio de partida y UI de conexión.
- Sincronización, reconexión, timeouts/desconexiones y pruebas de autoridad.
- Ajustes opcionales de vista: fuente con más acentos, animaciones/sonido.

## Pendientes Fase 4 (Android)
- Proyecto Android/Gradle con módulo core reutilizando `modelo`, `controlador` y `comandos`.
- Backend libGDX Android y adaptación de `VistaParchis` a táctil, ciclo de vida y densidades.
- Permisos de red, empaquetado APK/AAB y pruebas en dispositivo.
