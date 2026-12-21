# AGENTS.md — Parchís Cubano (Java PC → Android)

## 1. Misión
Juego de Parchís variante cubana, 4 jugadores, 4 fichas, 2 dados d6.
Primero PC (Java), luego port a Android reutilizando lógica.

## 2. Restricciones de entorno (obligatorio)
- Revisar versión de Java instalada antes de codificar.
- Ancho de banda limitado e inestable: NO descargar Android Studio, SDKs ni artefactos grandes.
- Lógica (`modelo` y `controlador`): Java estándar, sin frameworks pesados. En Fase 1 no se introduce ninguna dependencia externa.
- Vista (Fase 2+): se permite usar la librería libGDX como capa de presentación (escritorio y base para el port Android), además de Swing/AWT. Si libGDX no está disponible localmente, no descargar artefactos grandes: usar Java estándar.
- No introducir frameworks pesados (Spring, etc.) en `modelo` ni `controlador`.

## 3. Arquitectura y separación de capas
- `modelo`: Tablero, Casilla, Ficha, Jugador, PiscinaMovimientos, Reglas. Java puro, SIN Swing/AWT ni libGDX.
- `controlador`: Turnos, Dados, GestorPartida. Java puro.
- `vista`: Swing/AWT o libGDX (solo Fase 2+). No debe contener reglas.
- `app`: main / arranque.
- El port a Android reemplazará `vista`; `modelo` y `controlador` deben ser reutilizables tal cual.
- Prohibido que `modelo` o `controlador` importen `javax.swing`, `java.awt` o `com.badlogic.gdx`.

## 4. Reglas del juego (normativo)
1. Dos dados d6.
2. Sacar ficha: requiere un 5 natural (al menos un dado = 5). Si ambos son 5 (doble 5): hasta 2 fichas y aplica regla de dobles (vuelve a tirar).
3. Piscina de movimientos: cada dado aporta su valor individual (3 y 6 → movimientos de 3 y de 6; no obligatorio sumar 9), pero cualquier subconjunto de valores de la piscina puede combinarse en un solo movimiento con una misma ficha (p. ej. 4+10=14). Captura: +10 pasos a la piscina. Coronación: +20 pasos a la piscina.
4. Captura: ficha que cae sobre rival en casilla capturable. La ficha que captura queda inmovilizada durante el resto de la tirada: no puede volver a moverse (ni con el +10 que generó ni con otros dados restantes). Solo hay una ficha inmovilizada a la vez: si otra ficha captura con los pasos restantes, la inmovilidad pasa a ella y la anterior puede moverse de nuevo. Excepción: con una sola ficha en juego no hay inmovilidad; esa ficha debe mover todos los pasos de los dados en un solo movimiento (no puede partir la tirada) y, si capturó usándolos, puede usar el +10 en ella misma. Si no hay ficha válida para un bonus en ningún subconjunto legal, se descarta.
5. Coronación: entrar en zona central suma +20 a la piscina, mismas reglas que captura. Si la ficha que corona era la única en juego, los +20 se descartan (ya está en meta). Para coronar hace falta el conteo exacto: no se puede pasar de la meta; con varios dados se puede usar solo uno de ellos (o un subconjunto que no se pase). Si la única ficha en juego de un jugador ya está en el pasillo final, su tirada es de un solo dado.
6. Dobles: tras moverse se vuelve a tirar. Máximo 3 dobles consecutivos; al 3er doble, la ficha más adelantada del jugador que tiró vuelve a su casa y se pasa turno sin mover. Si un jugador sin fichas en tablero obtiene dobles sin 5 (sin salida posible), vuelve a tirar conservando la racha; al 3er doble simplemente se pasa turno (no hay ficha que devolver).
7. Casillas:
   - Blancas: captura normal si hay 1 ficha rival. Apilar hasta 2 fichas en total por casilla (nunca 3, sean del color que sean): aterrizar sobre una casilla con 2 fichas es ilegal, nunca detenerse ahí (se puede cruzar por encima). Dos fichas del mismo color en blanca NO forman barrera por defecto (ver variante de puentes).
   - Grises y de color (excepto blanco): ficha no capturable; dos fichas del mismo jugador forman barrera infranqueable hasta que el jugador la libere.
   - Casilla de inicio (color de casa): con 1 ficha rival, cohabitan (no captura). Con 2 fichas de jugadores distintos, se captura la del jugador siguiente más próximo entre los ocupantes.
8. Sin movimientos legales: botón manual "Pasar turno" (no automático).
9. Victoria: primero en coronar las 4 fichas.
10. Una sola ficha en juego (fuera de casa): debe mover todos los movimientos disponibles con esa ficha, salvo que el combinado no quepa (bloqueo por barrera, pila llena en blanca o exceso sobre la meta al coronar), donde se recorta al dado individual que quepa y se descarta el resto. Si esa única ficha ya está en el pasillo final, la tirada es de un solo dado.

## 5. Ambigüedades / decisiones (resueltas)
- [x] Piscina de movimientos: obligatoria salvo bloqueo. Si no hay movimientos legales aparece el botón manual "Pasar turno" (no automático).
- [x] "Jugador siguiente más próximo" en casilla de inicio con 2 ocupantes de distintos jugadores: orden cíclico de turnos contando desde el jugador que llega. Ejemplo: si llega el Jugador 1 y están el 2 y el 4, se captura al 2; si llega el Jugador 3 y están el 2 y el 4, se captura al 4.
- [x] Movimiento compuesto y barreras: las barreras en casillas grises o de color (no blancas) son infranqueables de cualquier manera, incluso para un movimiento compuesto. Las pilas en casillas blancas no son barrera (no bloquean el paso; con 3 fichas solo bloquean el aparcamiento).
- [x] Sentido y salidas: el recorrido es antihorario (contrario a las manecillas del reloj). Con la numeración mostrada en pantalla, las casillas de salida son la 6, la 23, la 40 y la 57. Las únicas casillas grises son la 1, 13, 18, 30, 35, 47, 52 y 64.
- [x] Dobles sin fichas fuera: un jugador sin fichas en tablero que saque dobles sin 5 vuelve a tirar hasta el 3er doble; al 3er doble pasa turno sin mover.
- [x] Ocupación máxima y puentes: máximo 2 fichas por casilla (aterrizar sobre una casilla con 2 es ilegal, salvo la captura especial de inicio con 2 rivales distintos). Los puentes (2 del mismo jugador) bloquean por defecto solo en casillas seguras (grises/de color, también pasillo); en blancas se puede cruzar pero no detenerse. Variante elegible en menú: puentes también en blancas (tampoco se cruzan). Por defecto: solo seguras.

## 6. Convenciones de código
- Java estándar, nombres en español para dominio (`Ficha`, `Casilla`, `PiscinaMovimientos`).
- Sin dependencias no declaradas en este archivo.
- Pruebas unitarias por regla; si JUnit no está disponible, `main` de pruebas.
- Commits pequeños por fase.

## 7. Fases
- Fase 1: lógica pura + pruebas. (hecha)
- Fase 2: vista libGDX hot-seat + comandos. (hecha)
- Fase 3: red LAN host autoritativo + clientes TCP + lobby. (en curso)
- Fase 4: port Android (reutilizar modelo/controlador/comandos/red).

## 8. Multiplayer (objetivo final)
- Modalidad objetivo: LAN/Wi-Fi, host autoritativo (PC o un móvil), clientes TCP.
- `modelo` y `controlador` no asumen input local: las acciones llegan como comandos desde la vista o desde la red.
- El host es la única autoridad sobre reglas, dados y estado. Los clientes envían intenciones y reciben estado/eventos.
- Serialización con Java puro (JSON simple o Data streams); sin dependencias pesadas.
- Fase 2: solo hot-seat local, pero la interfaz de comandos queda preparada para red.
- Fase 3: LAN/Wi-Fi con lobby, sincronización y manejo de desconexiones.

## 9. Comandos de acción (contrato para vista y red)
- `AccionTirar(jugadorId)`
- `AccionMoverFicha(jugadorId, fichaId, movimiento)` donde `movimiento` indica qué valor de la piscina se usa (dado individual o bonus).
- `AccionPasarTurno(jugadorId)`
- `AccionSacarFicha(jugadorId, fichaId)` (si se modela separado de mover)
- `AccionDeshacer(jugadorId)`
- Las acciones se validan en `controlador`; la vista solo las emite y refleja el estado resultante.

## 10. Red LAN (Fase 3)
- Topología: 1 host autoritativo + N clientes (hasta 4 jugadores totales).
- Transporte: TCP sobre LAN/Wi-Fi. Puerto configurable (por defecto 5050).
- Descubrimiento: IP manual del host (más robusto con ancho de banda inestable). Broadcast UDP opcional, no obligatorio.
- El host ejecuta `GestorPartida` y valida todas las acciones. Los clientes NO calculan reglas ni generan dados.
- El host mantiene el mapa conexión → colores asignados y lo usa para autorizar comandos y para el lobby.
- Los clientes envían comandos (sección 9) y reciben eventos/estado del host.
- Serialización: Java puro (DataOutputStream/DataInputStream o JSON simple). Sin dependencias pesadas.
- Lobby: crear partida (host), unirse (cliente), elegir color, esperar a que estén los 4 (o iniciar con los conectados).
- Sincronización: el host envía estado completo al conectar y eventos incrementales durante la partida.
- Turnos: el host indica de quién es el turno; la vista del cliente bloquea input cuando no le toca.
- Desconexión: el host marca al jugador como desconectado y continúa (o pausa según decisión); reconexión básica opcional.
- Los dados los tira el host cuando el jugador en turno envía `AccionTirar`; el resultado se difunde a todos.

## 11. Lobby y asignación de jugadores (Fase 3)
- Una conexión (persona) puede controlar 1..4 colores. El host impide que dos conexiones reclamen el mismo color.
- Un color puede quedar sin asignar (inactivo). La partida puede iniciar con 2..4 colores activos; los inactivos no tienen turno ni participan.
- Mínimo 2 colores activos, máximo 4. Una sola conexión puede reclamar los 4 colores para pruebas o modo solitario.
- El host valida que cada comando (`AccionTirar`, `AccionMoverFicha`, etc.) provenga de la conexión dueña de ese `jugadorId`; si no, lo rechaza.
- La rotación de turnos y el cálculo de "jugador siguiente" (p. ej. casilla de inicio con 2 ocupantes) se hacen SOLO entre colores activos.
- En hot-seat local se aplica el mismo modelo: una sesión local puede controlar varios colores y la vista cambia el color activo según el turno.
- La UI del cliente muestra "tus colores" y resalta el color en turno; bloquea input si el turno no es de ninguno de sus colores.
- Victoria: primer color activo en coronar sus 4 fichas.
- El host mantiene el mapa conexión → colores asignados y lo usa para autorizar comandos y para el lobby.