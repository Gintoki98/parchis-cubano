# Fase 1 — Lógica pura del Parchís cubano

## Entorno verificado
- Java: `openjdk 1.8.0_471` (`javac 1.8.0_462`).
- Sin dependencias externas (no hay JUnit; las pruebas usan un `main` propio).
- `modelo` y `controlador` no importan `javax.swing`, `java.awt` ni `com.badlogic.gdx`.
- libGDX queda **permitido para la vista en Fase 2+** (no se descargó ni se añadió en Fase 1;
  no hay artefactos libGDX locales).

## Compilación y ejecución
```bash
mkdir -p build
javac -encoding UTF-8 -d build $(find src -name '*.java')
java -cp build parchis.pruebas.PruebasFase1
```

## Estructura
- `src/parchis/modelo/`: `ColorJugador`, `EstadoFicha`, `TipoCasilla`, `ZonaCasilla`,
  `Casilla`, `Ficha`, `Jugador`, `Casa`, `Pasillo`, `ZonaCentral`, `Tablero`,
  `PiscinaMovimientos`, `Reglas`.
- `src/parchis/controlador/`: `Dados`, `ResultadoDados`, `Turnos`, `Movimiento`,
  `FaseTurno`, `GestorPartida`.
- `src/parchis/pruebas/`: `PruebasFase1` (29 casos, `main` ejecutable).

## Resoluciones del usuario (AGENTS.md sección 5)
1. **Piscina y pase manual**: la piscina es obligatoria salvo bloqueo. Si no hay movimientos
   legales aparece el botón manual "Pasar turno" (`FaseTurno.ESPERANDO_PASO_MANUAL`,
   `puedePasarTurno()`); nunca se pasa el turno automáticamente en esa situación. Si se agotan
   los movimientos de la piscina, la resolución termina (nuevo turno, o nueva tirada si fue doble).
2. **"Jugador siguiente más próximo"**: orden cíclico de turnos contando desde el jugador que
   llega. Ejemplos verificados en pruebas:
   - Llega el Jugador 1 (ROJO) y están el 2 (AZUL) y el 4 (VERDE) → captura al Jugador 2.
   - Llega el Jugador 3 (AMARILLO) y están el 2 (AZUL) y el 4 (VERDE) → captura al Jugador 4.
   Con 1 rival se cohabita; con 2 rivales de distinto jugador se captura uno; dos fichas del
   mismo color en casilla gris/de color forman barrera e impiden aterrizar.
3. **Barreras y movimiento compuesto**: las barreras en casillas grises o de color (no blancas)
   son infranqueables de cualquier manera, también para un movimiento compuesto (no se puede
   ni cruzar ni aterrizar). Las pilas en casillas blancas no son barrera: no bloquean el paso
   (propios o rivales); con 3 fichas solo bloquean el aparcamiento.

## Otras decisiones de modelado
- **Tablero**: 68 casillas de anillo; cada color tiene un tramo de 17 que empieza en su
  casilla de inicio (`COLOR_CASA`). Dentro del tramo son `GRIS` los desplazamientos 4, 8 y 12;
  el resto son `BLANCA`. Hay 4 casas, 4 pasillos privados de 7 casillas y la zona central.
  Progreso de una ficha: 0..67 anillo, 68..74 pasillo propio, 75 zona central (coronación).
  Se exige conteo exacto para coronar (no se permite pasarse).
  La imagen de tablero adjuntada por el usuario es la referencia visual para la vista
  (Fase 2+): anillo de 68 casillas, 4 casas en esquinas, 4 pasillos de color de 7 casillas,
  casillas grises con estrella y zona central. El modelo abstracto ya cubre esas zonas.
- **Pasillos**: privados y sin captura, pero sus casillas son de color: dos fichas propias
  forman barrera que tampoco puede cruzar ni ocupar otra ficha propia de atrás. La vuelta
  ramifica al pasillo en la casilla gris previa a la salida (números 1/18/35/52): desde la
  salida son 64 pasos de anillo hasta esa casilla y luego 7 de pasillo (corona en el
  progreso 71). Se permite apilar fichas propias en pasillo si no llegan a puente (2+ en
  una casilla).
- **Blancas**: máximo 3 fichas por casilla; con 1 o 2 rivales al aterrizar se capturan todas
  (un bonus +10 por cada ficha capturada). Una pila de 3 no se puede ocupar (ni propia ni
  rival), pero no bloquea el paso.
- **Ficha única en juego**: los dados se combinan en un solo movimiento (no se puede partir
  la tirada). Un 5 natural puede usarse para sacar otra ficha de casa; al hacerlo pasa a
  haber dos fichas en juego y el 5 se consume. Los bonus generados por la ficha única pueden
  usarse en ella misma si el movimiento es legal. Si el combinado no cabe (barrera, pila
  llena o exceso sobre la meta), se recorta a un dado individual cuyo movimiento sea legal
  y se descartan los demás dados (los bonus se conservan). Si la única ficha en juego ya
  está en el pasillo final, la tirada es de un solo dado (`ResultadoDados` con dado2 = 0;
  coronación siempre por conteo exacto).
- **Bonus +10/+20 e inmovilidad**: obligatorios si existe ficha válida en algún subconjunto
  legal. Con 2+ fichas en juego, cualquier subconjunto de la piscina (dados y/o bonus) puede
  mover una ficha en un solo movimiento (p. ej. 4+10=14), salvo la ficha inmovilizada: la que
  capturó/coronó no puede volver a moverse en esa tirada (ni con su bonus ni con otros dados).
  Solo hay una inmovilizada a la vez: si otra ficha captura, la inmovilidad pasa a ella y la
  anterior se libera. Con una sola ficha en juego no hay inmovilidad (excepción de la regla 4).
  La coronación de la única ficha en juego descarta el +20 (regla 5). Un bonus sin uso en
  ningún subconjunto legal se descarta al generarse.
- **Deshacer**: botón para deshacer los movimientos propios dentro de la tirada actual
  (snapshot completo antes de cada movimiento: tablero, piscina con ids, inmovilidad, racha
  y fase). Solo está disponible mientras la tirada sigue resolviéndose; al terminar la
  tirada el historial se limpia. Comando `AccionDeshacer` (sección 9 ampliada).
- **Sacar ficha**: solo con 5 natural (un 5 por ficha; con doble 5 hasta 2 fichas). Sale a
  progreso 0. El inicio con barrera (2+ fichas de un mismo color) impide salir; con 1 rival
  cohabita; con 2 rivales distintos captura al más próximo y genera +10.
- **Dobles**: tras agotar la piscina, el mismo jugador vuelve a tirar. Al 3er doble consecutivo
  la ficha EN_TABLERO con mayor progreso vuelve a casa (empate: menor id; si no hay fichas en
  tablero no hay devolución), se pasa turno sin mover y se reinicia la racha. Caso especial
  (aclarado por el usuario): si el jugador no tiene fichas en tablero y saca dobles sin 5 (sin
  salida posible), vuelve a tirar conservando la racha hasta el 3er doble, que pasa turno
  directamente. Con fichas fuera, un doble sin movimiento legal sigue requiriendo el pase manual.
- **Sentido y salidas**: el anillo se recorre en sentido antihorario. Con la numeración mostrada
  (índice + 1) las salidas son 6 (ROJO, índice 5), 23 (VERDE, 22), 40 (AMARILLO, 39) y 57 (AZUL, 56);
  el orden antihorario desde ROJO es VERDE, AMARILLO, AZUL. Las únicas casillas grises son
  1, 13, 18, 30, 35, 47, 52 y 64 (desplazamientos 7 y 12 desde cada salida). Es una redefinición
  de la representación del anillo (índices de inicio en `Tablero.getIndiceInicio`); las
  distancias relativas y las reglas no cambian.
- **Victoria**: al coronar la 4ª ficha la partida termina inmediatamente; se limpia la piscina
  y no se procesan más bonus.
