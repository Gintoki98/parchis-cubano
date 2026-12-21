# Fase 3 — Red LAN host autoritativo + clientes TCP

## Ejecucion (ejecutable unico con menu)
```bash
./compilar.sh
./ejecutar.sh                      # unico arranque: menu principal
./probar.sh                        # Fase 1 (38) + Fase 2 (8) + Fase 3 (3, integracion TCP loopback)
```
Flujo de pantallas (sin argumentos ni launchers separados; `host.sh`/`cliente.sh` eliminados):
menu principal (engranaje de Ajustes arriba a la derecha; Hotseat en el centro; En Red
debajo, que se expande a Host/Unirse) → Ajustes (nombre persistido en
`ajustes.properties`, toggles de reglas/vista) o Unirse (IP + nombre precargado desde
Ajustes, editable) o Host (servidor en el puerto 5050 + lobby local) → Lobby de red
→ partida. Todas las subpantallas tienen boton Atras arriba a la izquierda.
Sin args, `LauncherLwjgl3` abre hot-seat local como hasta ahora.

## Modelo de autoridad
- El **host** ejecuta el unico `GestorPartida`/`DespachadorLocal` autoritativo: genera los
  dados, valida turnos/fases/movimientos y autoriza cada comando por conexion duena del color.
- Los **clientes no calculan reglas**: envian comandos (seccion 9) y reciben snapshots de
  estado + eventos. La vista usa `FachadaRemota`, que mantiene un espejo (mismo `Tablero`/
  `Jugador`/`PiscinaMovimientos` persistentes) y devuelve los movimientos legales **que envia
  el host** en cada snapshot.
- En local (hot-seat) la vista usa `DespachadorLocal` directo (misma fachada, mismos comandos).

## Protocolo (TCP, DataOutputStream/DataInputStream, Java puro)
Cliente → host: `C_UNIRSE(nombre)`, `C_RECLAMAR_COLOR(colorId)`,
`C_LIBERAR_COLOR(colorId)`, `C_INICIAR`, `C_ACCION(comando de seccion 9 con
`SerializadorComandos`, incluidos ids de entradas en `AccionMoverFicha` y `AccionDeshacer`).

Host → cliente: `S_ID_CONEXION(id)`, `S_LOBBY(lobby completo: conexiones, colores por
conexion, colores activos, iniciado)`, `S_ESTADO(snapshot completo: fase, turno, tirada y
su secuencia/jugador, dobles, fichas, piscina con ids, legales calculados por el host,
inmovilizada, puedeDeshacer, activos)`, `S_EVENTO(evento incremental)`,
`S_RESULTADO(resultado del comando propio)`, `S_ERROR(texto de lobby).

Orden por accion exitosa: eventos a los demas clientes → snapshot a todos →
resultado al emisor. Asi el emisor anima los dados con el resultado del host ya aplicado
en su espejo antes de mostrarlo; el resto de clientes animan al recibir el snapshot con
nueva secuencia de tirada.

## Lobby y colores activos (seccion 11)
- Una conexion puede reclamar 1..4 colores; el host rechaza colores ocupados por otra
  conexion. Liberar solo antes de iniciar.
- Iniciar exige 2..4 colores activos (reclamados). Los no asignados quedan inactivos:
  `Turnos` solo rota entre activos y el "jugador siguiente" de inicio tambien (el orden
  es el de `ColorJugador` filtrado por activos). Victoria: primer activo con 4 coronadas.
- Autorizacion: cada comando se valida contra el mapa conexion → colores; ademas el
  controlador valida turno/fase/legalidad.
- UI: botones de color (Libre/Tuyo/Ocupado), lista de conexiones con sus colores,
  contador de activos, boton Iniciar (minimo 2). En partida: "Tus colores", turno
  resaltado y destello de casa; la entrada se bloquea si el turno no es de tus colores.

## Desconexion (decision)
- En lobby: la conexion caida se elimina y libera sus colores.
- En partida: la conexion queda marcada desconectada conservando sus colores y la partida
  continua; otra conexion puede reclamar un color desconectado (takeover basico = reconexion:
  el color pasa a la nueva conexion). Si el turno queda en un color desconectado sin takeover,
  la partida espera ese turno (salvo que el host lo tome).
- Sin heartbeat: se detecta por EOF/error del socket.

## Verificado
- Integracion TCP real (loopback, `PruebasFase3`): dos clientes simulados, uno con
  2 colores y otro con 1 (1 inactivo), mas un tercer caso de victoria difundida a un
  observador sin colores. Cubre lobby, colisiones, autorizacion, tirada del host,
  captura+bonus con espejo remoto, inmovilidad, cambio de turno y bloqueo por turno ajeno.
- GUI host: lobby (reclamar 2 colores) → iniciar → tablero con "Tus colores: J1, J2" y
  tirada animada con resultado del host (3,2 sin 5 → Pasar turno).

## Ocupacion maxima y variante de puentes
- Maximo **2 fichas por casilla** en todo el tablero (anillo y pasillo): aterrizar sobre una
  casilla con 2 fichas es ilegal (nunca detenerse ahi; por eso ya no se come a una pareja
  en blanca). Unica excepcion: la captura de inicio con 2 rivales de jugadores distintos
  (aterriza y captura al siguiente, volviendo a quedar en 2).
- Variante de puentes (menu de opciones, por defecto "solo en seguras"): con 2 fichas del
  mismo jugador en blanca no hay barrera (se cruza por encima, no se aterriza); con la
  variante "en todas las casillas" tampoco se cruza. En grises/de color el puente siempre
  bloquea paso y aterrizaje. La opcion se elige en el menu local y en el lobby de red
  (el host la aplica y la sincroniza en lobby/estado: `Reglas.setPuentesEnTodas`).

## Pendientes para Fase 4 (Android)
- Proyecto Android/Gradle + backend libGDX Android; el paquete `red` y `comandos` se
  reutilizan tal cual (Java puro, sin libGDX). La vista de lobby/partida se adapta a
  tactil y densidades; en Android el host puede ser un movil (mismo `ServidorPartida`).
- Descubrimiento UDP opcional (hoy IP manual), nombres editables en lobby, chat/avatares.
- Reconexion con token por conexion (hoy: takeover de colores desconectados), reanudacion
  tras cierre del host, y versionado del protocolo si cambia el snapshot.
- Empaquetado APK/AAB, permisos de red, pruebas en dispositivos reales y en Wi-Fi real.
- Opcional: no enviar snapshot completo tras cada accion si la LAN es muy debil
  (hoy es pequeno: 16 fichas + piscina + legales).
