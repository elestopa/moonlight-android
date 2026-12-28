<div align="center">

<img src="store-assets/banner.es.svg" width="100%" alt="Lunimbo. Streaming time. Los juegos de tu PC en el móvil y la tele, con la menor latencia">

<a href="https://github.com/elestopa/moonlight-android/releases/latest"><img src="store-assets/btn-download.es.svg" height="40" alt="Descargar la última versión"></a>
<a href="CHANGELOG.es.md"><img src="store-assets/btn-changelog.es.svg" height="40" alt="Lista de cambios"></a>
<a href="#fallos-informes-y-estadísticas"><img src="store-assets/btn-report.es.svg" height="40" alt="Avisar de un fallo"></a>

**Español** · [English](README.md)

</div>

Lunimbo es una versión de Moonlight para Android centrada en dos cosas: **la menor latencia posible** y **venir ya ajustada para tu aparato**. Está probada en móviles MediaTek Dimensity, Android TV, Google TV y Fire TV, con **Apollo** en el PC.

Linaje: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → [Artemide](https://github.com/derflacco/moonlight-android) → **Lunimbo**. Se instala aparte (paquete `com.limelight.lunimbo`), así que convive con Moonlight o Artemis.

> [!IMPORTANT]
> ### ¿Tienes una versión antigua o Diana?
> - **Lunimbo antigua:** *Ajustes → Otros → Ajustes avanzados → Actualizaciones*, o descarga [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) e instálala encima, sin desinstalar.
> - **Diana:** para Android es otra app. Instala Lunimbo, ábrela para que traiga tus PCs y ajustes, y quita Diana después si quieres. Las Diana muy viejas no pueden hacerlo con su botón *Actualizar*, y quizá tengas que emparejar de nuevo.
> - **En la tele:** app *Downloader*, código **8141310**.
>
> **[Descargar la última versión](https://github.com/elestopa/moonlight-android/releases/latest)**

## Empieza en 4 pasos

1. **Prepara el PC.** Instala en él [Apollo](https://github.com/ClassicOldSong/Apollo) (recomendado) o [Sunshine](https://github.com/LizardByte/Sunshine), y [Lunimbo](#instalar) en el móvil o la tele, en la misma red. Cuando el PC salga en Lunimbo, elígelo y escribe en la página web de Apollo el PIN que verás. Si no sale, añádelo con el botón **+**.
2. **Juega sin tocar nada.** Lunimbo ya elige los ajustes para tu aparato.
3. **Juega un poco, aunque vaya mal.** Con medio minuto, Lunimbo ya puede decirte algo al salir; con un par de minutos, mucho mejor. Si algo falla, te dice qué puede ser y qué probar.
4. **¿Va mal, o quieres sacarle más?** *Ajustes → Recomendar ajustes → Medir este aparato*. Lo prueba sin usar el PC, tarda 2 minutos como mucho y te recomienda resolución, fps y códec.

Esta guía también está en la app, en el botón del libro.

## Índice

1. [Instalar](#instalar)
2. [Ajustes clave](#ajustes-clave)
3. [Red y router: si hay tirones](#red-y-router-si-hay-tirones)
4. [Jugar fuera de casa](#jugar-fuera-de-casa)
5. [120 fps en pantallas de 60 Hz](#120-fps-en-pantallas-de-60-hz)
6. [Tablets Honor a 120 Hz (experimental)](#tablets-honor-a-120-hz-experimental)
7. [Atajos](#atajos)
8. [Medido](#medido)
9. [MediaTek y teles TCL](#mediatek-y-teles-tcl)
10. [Novedades](#novedades)
11. [Fallos, informes y estadísticas](#fallos-informes-y-estadísticas)
12. [Créditos](#créditos)
13. [Apoyar a Lunimbo](#apoyar-a-lunimbo)

> **Lunimbo mejora con vuestros datos.** La hago por mi cuenta, sin ánimo de lucro, y solo puedo probarla en mis aparatos. Si activas las [estadísticas anónimas](#fallos-informes-y-estadísticas) me ayudas a ajustarla para tu móvil o tu tele. Son voluntarias; sin ellas funciona igual.

---

## Instalar

**Qué necesitas**

- Android 5.0 o posterior.
- En el PC, **[Apollo](https://github.com/ClassicOldSong/Apollo)** (recomendado): es con el que la pruebo, tiene pantalla virtual y gasta poca GPU. También funciona con [Sunshine](https://github.com/LizardByte/Sunshine), sin pantalla virtual, y con [Vibepollo](https://github.com/Nonary/Vibepollo), un fork de Apollo que en mi PC dio la misma latencia pero gastó más GPU.

**Cómo instalarla**

- **Una sola APK para todo:** `lunimbo.apk` vale para móvil, tablet, Android TV, Google TV y Fire TV (32 y 64 bits, también sistemas de 32 bits como el Fire TV 4K Max).
- **TV, Google TV o Fire TV:** instala **Downloader**, permítele instalar apps y escribe el código **8141310**. Siempre baja la última versión.
- **Móvil o tablet:** descarga [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) (o desde [Releases](https://github.com/elestopa/moonlight-android/releases/latest)).

  <img src="store-assets/qr-lunimbo.png" width="200" alt="Código QR para descargar lunimbo.apk">

  Escanéalo con la cámara del móvil para bajar la última versión.

- **Actualizar:** Lunimbo avisa cuando hay versión nueva y se actualiza desde la propia app (botón **Actualizar**), sin perder ajustes ni emparejamiento. Deja el canal en **Estable** (viene así). El canal *Pruebas* es solo para quien quiera ayudar a probar arreglos antes de que salgan: puede fallar.
- **¿Juegas en una tele y no te sale el aviso?** Hasta la 454, Lunimbo solo buscaba al arrancar y cada 6 horas, y las teles lo dejan abierto. Ve a **Ajustes → Otros → Ajustes avanzados → Actualizaciones**, o fuerza el cierre de Lunimbo en los ajustes de la tele (o reinicia la tele) y vuelve a abrirlo. Solo hace falta una vez: las versiones posteriores buscan también al volver a la app.
- **¿Vienes de Diana?** Lunimbo es su nombre nuevo. Se instala como app aparte (paquete `com.limelight.lunimbo`) y, al abrirla, se trae tus PCs emparejados y tus ajustes; luego puedes desinstalar Diana. Si el botón *Actualizar* de tu Diana no la instala, descárgala como se explica arriba. Si tu Diana era demasiado antigua para traspasarlos, vuelve a emparejar.

Después, echa un vistazo a los [ajustes clave](#ajustes-clave).

[↑ Índice](#índice)

---

## Ajustes clave

- **Usa la pantalla virtual de Apollo.** El PC genera justo la resolución y los fps de cada aparato. Pulsa *Quit* antes de cambiar de aparato y no cambies la resolución con un juego abierto.
- **Ajustes recomendados.** La primera vez, Lunimbo detecta el aparato y elige los ajustes (resolución, códec, bitrate, ritmo de fotogramas). Puedes verlos en el botón del libro de la pantalla principal, en *Más ayuda*. Lo que cambies a mano se respeta.
- **Ritmo de fotogramas:** *Menor latencia* en la mayoría de aparatos. *Equilibrado* en TVs Realtek como la TCL, donde va mejor con la sincronización con la pantalla, o si ves tirones con menor latencia.
- **¿Tu tele o monitor es de 60 Hz? Prueba a pedir [120 fps](#120-fps-en-pantallas-de-60-hz).** No se ve más fluido, pero puede bajar mucho el retardo (en un Fire TV 4K Max, de ~60 a ~34 ms). En otros aparatos sube: en una TCL G10, de ~51 a ~246 ms. Si es tu caso, quédate en 60.
- **Las estadísticas en pantalla añaden algo de retardo** (las completas, unos 17 ms en un Fire TV; el modo ligero y otros aparatos, sin medir). Úsalas para medir y desactívalas para jugar. Mira lo que se ha [medido](#medido) en cada aparato.
- **Si juegas en una tele, revisa sus ajustes de imagen.** Al jugar, Lunimbo le pide que quite los procesados, pero decide la tele. En una TCL G10 está comprobado que activa sola su modo de baja latencia; en otras marcas está sin probar. Con Lunimbo abierto, pon el modo *Juego*. Si la tele no te deja, apaga el suavizado de movimiento (MEMC), las mejoras por IA, la reducción de ruido y el contraste dinámico: pueden añadir retardo al mando, y Lunimbo no puede apagarlos por ti. No está medido cuánto se gana.
- **Desactiva Miracast / "duplicar pantalla" en la TV** si no lo usas: con él activo puede haber tirones. Si está funcionando, Lunimbo avisa y te lleva a *Forzar detención*.
- **¿Se oye bajo?** Pon *Steam Streaming Speakers* al 100 % en Windows: con una partida abierta, sube del todo el volumen del PC. El sonido llega aquí con ese volumen ya aplicado. Windows suele recordarlo, así que después ajusta el volumen en el móvil o la tele, no en el PC.

¿Siguen los tirones? Casi siempre es el Wi‑Fi: mira [Red y router](#red-y-router-si-hay-tirones).

[↑ Índice](#índice)

---

## Red y router: si hay tirones

Si la imagen se para a ratos (huecos de 100 ms o más sin fotogramas) aunque el ping parezca bueno, suele ser el router. En un router Wi‑Fi 6 (probado con un TP-Link AX3000) esto lo arregló:

- **Desactiva TWT (Target Wake Time), OFDMA y Airtime Fairness.** Son funciones de ahorro y reparto pensadas para muchos aparatos, y meten pausas en el vídeo. Al quitarlas:

  | Medida | Antes | Después |
  |---|---|---|
  | Huecos de más de 30 ms | ~16/min | ~3/min |
  | Ping máximo al router | 45 ms | 6 ms |
  | Retardo que mide Lunimbo | 8,3 ms | 5,1 ms |

- **Canal de 5 GHz fijo** (no automático), para que el router no cambie de canal en mitad de la partida.
- **WMM activado** (da prioridad al tráfico de juego y vídeo).
- **Smart Connect / band steering desactivado**, para que la TV o el móvil no salten entre 2,4 y 5 GHz.
- **Para descartar el Wi‑Fi**, prueba con cable de red o con anclaje USB. Si los tirones desaparecen, el problema es el Wi‑Fi.

Los nombres cambian según la marca; suelen estar en los ajustes avanzados o "profesionales" del Wi‑Fi.

[↑ Índice](#índice)

---

## Jugar fuera de casa

- **Sirve para jugar fuera de casa, también con datos móviles.** En un Poco X6 Pro con 5G (versiones de prueba), con buena cobertura fue fluido, con algún microtirón; con la red irregular, a ráfagas.
- **Bitrate:** fuera de casa, con Wi‑Fi, se usa tu bitrate normal, sin límite. Con datos móviles o compartiendo datos se usa ¼ del bitrate (*Bitrate con datos móviles*). Si la conexión es floja, baja a mano el *Bitrate de vídeo* y vuelve a subirlo en casa.
- **En móviles y tabletas, la resolución con datos baja a los píxeles por pulgada (PPP) que se distinguen** en tu pantalla, y el bitrate en proporción (*Resolución según los PPP (datos móviles)*). En el X6 Pro, de 2592x1220 a 1872x880 y de 11,8 a 8,5 Mbps (de 5,3 a 3,8 GB/h). A cambio, a 8,5 Mbps se ve más borroso, sobre todo en movimiento; si te sobran gigas, sube el bitrate de datos. No se usa en teles, y en tabletas está sin probar.
- **La latencia de Internet se suma** a la de casa: no esperes los mismos números que en el [salón](#medido).
- **El Wi‑Fi de donde estés** puede tener el mismo problema de TWT que se explica en [Red y router](#red-y-router-si-hay-tirones), y no siempre podrás cambiarlo.
- **VPN:** WireGuard añade 1-2 ms. Si hay cortes raros, revisa el MTU (prueba con 1280).
- **Encender el PC desde fuera:** lo fiable es *Ajustes → PC y pantalla virtual → Encender por Internet: URL de ayuda*, que pide a un aparato siempre encendido en casa (Home Assistant, router, Raspberry Pi) que lo encienda. Ejemplo para Home Assistant: un webhook `lunimbo-encender` que llame a `wake_on_lan.send_magic_packet` con `{{ trigger.json.mac }}`. También puede valer añadir el PC por DDNS o IP pública y reenviarle el puerto UDP 9 en el router, pero muchos routers olvidan el PC apagado a los pocos minutos.

[↑ Índice](#índice)

---

## 120 fps en pantallas de 60 Hz

Puedes pedir 120 fps aunque tu tele o monitor sea de 60 Hz. La pantalla sigue enseñando 60 imágenes por segundo, así que **no se ve más fluido: baja el retardo**, porque cada imagen llega más reciente. Hace falta un PC potente y un aparato que pueda decodificar 120 fps. **Pruébalo y, si aparecen tirones o sube el retardo, vuelve a 60.**

| Dónde | Ajuste |
|---|---|
| Lunimbo | *Mostrar todas las opciones de fps* → **120 fps**, *Menor latencia* |
| Apollo | *Virtual Desktop* (pantalla virtual) |
| Juego | Límite a 120, Reflex activado y la GPU por debajo del 95 % |
| Si no llega a 120 | Baja gráficos o DLSS, o prueba generación de fotogramas (FG) 2x |

- **¿Microtirones sueltos a 120 fps, en cualquier pantalla?** Limita el juego a 120 fps en el PC, por ejemplo con RTSS. En una tablet Honor a 120 Hz desaparecieron.
- **FG 2x** llena los 120, pero solo la mitad son fotogramas reales y añade retardo dentro del juego. Va bien en juegos tranquilos; en los de reflejos, mejor sin FG.
- **Si no llegas a 120 estables, quédate en 60.** Subir solo el límite del juego, con Lunimbo a 60, carga la GPU y no baja el retardo.
- **¿Tu aparato puede? Mídelo:** *Ajustes → Recomendar ajustes → Medir este aparato*. Sin usar el PC, compara 60 y 120 fps y te dice si los 120 merecen la pena y por qué. Lo definitivo es jugar un rato: si tu tele va peor a 120, Lunimbo te lo dice al salir.
- **No vale para todos los aparatos.** En una TCL G10 (chip Realtek, panel 4K a 60 Hz) va mal: a 1080p120 el retardo sube a ~246 ms y se pierden fotogramas, porque el decodificador no da abasto; a 1440p120 pasa lo mismo. Ahí va bien HEVC 1440p a 60 en *Equilibrado*: ~51 ms.
- **Cambia los fps con el juego y la sesión cerrados.** Con una partida abierta, Lunimbo mantiene los fps con los que empezó.

Medido en casa del desarrollador, en un solo aparato de cada: un Fire TV 4K Max con HEVC y *Avatar: Frontiers of Pandora* a 1080p en Ultra (RTX 5070, Ryzen 7 5700X, 32 GB a 3600):

| Lunimbo | Juego | Llegada → pantalla | GPU |
|---|---|---|---|
| 60 fps | límite 60 | ~60 ms | 82 % |
| 60 fps | límite 120 | ~62 ms | 99 % |
| **120 fps** | **límite 120 + FG 2x** | **~34 ms** | 97 % |

En ese mismo Fire TV, con AV1 el retardo fue de 71 ms: usa HEVC. Es un solo equipo y un solo juego, y no incluye el retardo que añade FG. Pruébalo con el mando y quédate con lo que notes más directo.

[↑ Índice](#índice)

---

## Tablets Honor a 120 Hz (experimental)

En la Honor Pad X9a, Honor decide con una lista propia qué apps pueden pasar de 60-90 Hz. Lunimbo no está, así que la pantalla se queda en 60 Hz aunque pidas 120 fps. **Lunimbo 120** es una descarga aparte que sí llega a 120 Hz: es la misma app con el nombre de paquete de una app de ejemplo de Android que está en esa lista (`com.example.android.apis`).

**[Descargar Lunimbo 120 y leer los avisos](https://github.com/elestopa/moonlight-android/releases/tag/lunimbo-120)**

- **Solo para tablets Honor que se quedan en 60 Hz.** Está probada en una sola, la Honor Pad X9a. Para comprobarlo: *Ajustes → Recomendar ajustes → Medir este aparato*.
- **Se instala aparte** y copia los PCs y ajustes de tu Lunimbo la primera vez. Se actualiza por su cuenta y se quita como cualquier app.
- **Es experimental:** no se puede instalar si ya tienes la app de ejemplo (*API Demos*), Android puede avisar o bloquearla (Google Play Protect puede pedirte analizarla), y dejará de llegar a 120 Hz si Honor cambia su lista.

[↑ Índice](#índice)

---

## Atajos

**Mando**
- **L1 + R1 + Select + Start:** desconectar (el juego sigue abierto en el PC).
- **L1 + Select + Start** abre un menú de accesos directos (estadísticas, teclado, mando como ratón, menú completo, ayuda, desconectar, cerrar el juego). Mantén L1, luego Select, pulsa Start y suelta los tres.
- **R1 + Select + Start:** mostrar u ocultar las estadísticas.
- **Select + Start:** botón Guía (Xbox/PS) si tu mando no lo tiene.
- **Mantener Start 1 s:** mando como ratón, si está activado *usar el mando como ratón*. Stick para mover, A clic, B clic derecho.
- **Dos toques en Start, manteniendo el segundo:** menú completo, si está activado el *Menú Atrás*.
- **Mandos sin Select:** Start + L1 hace de Select y Start + R1 de Guía.
- **Mando que se hace pasar por uno de PlayStation:** Select + L1 es el clic del panel táctil.

El PC no recibe las dos combinaciones con L1 o R1 + Select + Start. Se pueden desactivar en los ajustes del mando.

**Mando de la tele**
- **Atrás:** menú completo, si está activado el *Menú Atrás*. Si no, sale de la partida.

**Teclado físico**

Los que atiende Lunimbo:

| Teclas | Acción |
|---|---|
| **Ctrl + Alt + Mayús + Q** | Desconectar |
| **Ctrl + Alt + Mayús + S** | Mostrar u ocultar las estadísticas |
| **Ctrl + Alt + Mayús + Z** | Soltar o volver a capturar el ratón |
| **Ctrl + Alt + Mayús + C** | Mostrar u ocultar el cursor del móvil |

Las demás teclas y combinaciones van al PC, por ejemplo **Ctrl + Alt + Mayús + F1…F12** para cambiar de monitor (lo hace el PC). Si Android se queda con alguna (tecla Windows, Alt + Tab), activa el servicio de accesibilidad de Lunimbo en los ajustes de Android.

**¿Sin teclado? Envíalas desde el menú** (*Menú avanzado → Enviar teclas especiales*): Esc, F11, Alt + F4, Alt + Intro, Ctrl + V, Win, Win + D, Win + G (Game Bar), Win + Alt + B (HDR), Ctrl + Alt + Tab, Mayús + Tab (overlay de Steam), Win + Mayús + Izquierda (mover la ventana a otra pantalla) y Ctrl + Alt + Mayús + F1 / F12 (monitor). El menú avanzado también abre el Administrador de tareas de Windows.

**Pantalla táctil**
- **Tocar con 2 dedos:** clic derecho (modos ratón y panel táctil).
- **3 dedos:** teclado del sistema. **4 dedos:** teclado completo en pantalla. **5 dedos:** menú completo, si está activado el *Menú Atrás*.
- En el modo *multitáctil*, que es el de serie, los toques van tal cual al PC: activa *Gestos multitáctiles* para usar los toques de 3, 4 y 5 dedos.
- **Botón flotante:** abre el menú (se activa en los ajustes de la interfaz).

*Ajustes → Ayuda: atajos y ajustes* los reúne todos, con una línea por cada ajuste importante.

[↑ Índice](#índice)

---

## Medido

Latencias desde que llega la imagen al aparato, sin contar el PC ni la red.

> **No compares los móviles y tabletas con las teles.** En las teles probadas la cifra incluye la espera a la pantalla. En muchos móviles y tabletas, Android solo dice cuándo se le entregó el fotograma, así que el retardo real es mayor. En el Poco X6 Pro a 120 Hz, a los ~8 ms que enseña Lunimbo hay que sumarles unos 30 ms más, según lo que registra Android (sin comprobar con cámara).

### Probados por el desarrollador

| Aparato | Lo que mejor va | Resultado |
|---|---|---|
| Poco X6 Pro (Dimensity 8300) | AV1 2592x1220 a 120 fps, menor latencia, latencia ultra baja | ~117 fps, 6-7 ms de decodificación |
| Fire TV 4K Max (tele 1080p) | HEVC 1080p a 120 fps, menor latencia, 28 Mbps | [~34 ms llegada → pantalla](#120-fps-en-pantallas-de-60-hz) (con FG 2x) |
| TV TCL G10 (Realtek) | HEVC 1440p a 60 fps, Equilibrado, 51 Mbps | ~55 ms llegada → pantalla |
| Honor Pad X9a (Snapdragon 685) | HEVC 1080p a 60 fps, Equilibrado, 50 Mbps | 42-48 ms, sin la espera a la pantalla |

En la Honor, *menor latencia* baja a ~12 ms, medidos igual, pero con la pantalla a 60 Hz se salta fotogramas por rachas. Medido en una sola tablet.

### Con datos de otras personas

Sacados de las [estadísticas anónimas](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md), a 24 de diciembre de 2026 (el resumen de ese enlace se actualiza los lunes). Son pocas partidas: tómalos como orientación.

| Aparato | Ajustes usados | Partidas | Retardo, sin la espera a la pantalla |
|---|---|---|---|
| Poco X7 (Dimensity 7300) | HEVC 2712x1220, 60 y 120 fps, menor latencia | 19 | ~11 ms |
| Lenovo Tab P11 Pro 2.ª gen. (Kompanio 1300T) | HEVC 1080p a 120 fps, menor latencia | 3 | ~6 ms |

[↑ Índice](#índice)

---

## MediaTek y teles TCL

Qué lleva Lunimbo, de dónde viene y hasta dónde está comprobado. Las cifras de latencia están en [Medido](#medido).

### MediaTek (Dimensity, Kompanio, Fire TV 4K Max)

| Qué hace | De dónde viene |
|---|---|
| Pide al decodificador la baja latencia propia de MediaTek (`vdec-lowlatency`) | [Moonlight](https://github.com/moonlight-stream/moonlight-android) |
| Claves del fabricante para decodificar antes y que el chip no baje el reloj. Lunimbo corrige los nombres de varias, que en el Dimensity 8300 no hacían nada | [alonsojr1980](https://github.com/alonsojr1980/moonlight-android-turbo) y [DerFlacco](https://github.com/derflacco/moonlight-android), vía Artemis |
| *Latencia ultra baja del decodificador*, activada de serie en Dimensity | El ajuste es de [Artemis](https://github.com/ClassicOldSong/moonlight-android); el activarlo solo, de Lunimbo |
| Avisa al sistema de lo que tarda cada fotograma para que suba la CPU (ADPF, Android 12 o posterior). Fijarlo a los núcleos rápidos es opcional y va apagado | DerFlacco; Lunimbo arregló fallos |
| Al perder paquetes, recupera el vídeo sin pedir una imagen completa (RFI) | Moonlight y DerFlacco |
| No usa RFI en HEVC con gráfica PowerVR GE8xxx (Helio P22 a G35), porque cuelga el decodificador | Moonlight lo descubrió |
| En Fire TV con AV1 no envía las claves de cola, que dan colores incorrectos | Visto por [Nightjar](https://github.com/RamazanKara/nightjar) |
| Teles MediaTek: *Modo juego del decodificador*, apagado de serie, solo para las que muestran la mitad de fps | Lunimbo |

**Comprobado:**
- **Poco X6 Pro (Dimensity 8300), AV1:** la decodificación bajó de 11,9 a 7,0 ms y los tirones del 27 % al 2 %. Fue con la primera versión y varios de estos cambios a la vez: no sé cuánto aporta cada uno.
- **Fire TV 4K Max:** probado con HEVC.
- **Sin probar:** teles con chip MediaTek (como las TCL C6K a C8K), la regla de PowerVR, la de AV1 en Fire TV y el modo juego del decodificador.

### Teles TCL

Las que he probado llevan chip **Realtek**, no MediaTek. Lo de Realtek es trabajo de Lunimbo:

- En la TCL G10 no pide baja latencia: con ella, el HEVC se atascaba al empezar.
- *Equilibrado* programa cada fotograma para su refresco. En la G10, los repetidos bajaron del 11 % a menos del 3 % y el retardo de unos 77 a 54 ms.
- No recomienda HEVC por debajo de 1440p, porque emborrona los colores.
- Al empezar a jugar pide a la tele su modo de baja latencia. La G10 lo activa sola y lo quita al salir.
- *Menor latencia* no compensa en la G10: baja de 58 a 39 ms, pero enseña unos 56 de 60 fps y se ve a saltos.

### Ideas traídas de otros proyectos

El código es de Lunimbo; las ideas, de otros. Lo del informe se ha usado en un Poco X6 Pro y en una TCL G10. **Lo del fotograma enorme y lo de las TCL G15 está sin probar en aparatos:**

| Qué | Idea de |
|---|---|
| Que un fotograma enorme no cierre la partida | [Moonlight TCL](https://github.com/pabragin/moonlight-tcl) (Pavel Bragin) y [Moonlight V+](https://github.com/qiin2333/moonlight-vplus) (qiin2333) |
| En TCL Realtek G15 sin actualizar, no pedir el modo juego por encima de 1080p (corrompe la imagen) | Fallo encontrado por [Moonlight TCL](https://github.com/pabragin/moonlight-tcl/issues/2) |
| Que el informe diga si un salto nace en el PC o después | [Nova](https://github.com/papi-ux/nova) (papi), a partir del trabajo de [Nonary](https://github.com/Nonary/moonlight-qt) |

[↑ Índice](#índice)

---

## Novedades

Todo esto está en la [última versión estable](https://github.com/elestopa/moonlight-android/releases/latest).

**Lo último**
- Ajustes ordenados: *Ajustes de vídeo* pasa de 28 opciones a 9, y lo que no sirve en tu aparato no sale.
- Con datos móviles pide solo la resolución que tu pantalla aprovecha, para gastar menos. Se puede apagar.
- El informe y las estadísticas (voluntarias) dicen si un parón venía ya del PC o llegó con pérdidas de red.
- Al salir de una partida que ha ido mal, te dice qué falló (la red, el PC, el aparato o la pantalla) y qué puedes hacer. Si los datos no bastan, dice que no está claro.
- *Medir este aparato* te dice si te convienen los 120 fps, también en una tele de 60 Hz.
- Si el aparato no puede con los fps elegidos, te lo dice en vez de culpar a la red, y te ofrece volver a 60 con un toque.
- Al salir de una partida te avisa si la red llegaba a golpes o si un móvil juega en 4K sin necesidad. Un aviso al día como mucho.
- Si una partida ha tenido tirones, te ofrece enviar un informe. Nunca se envía solo.
- Los Hz de la pantalla se miden durante la partida: las estadísticas ya no dicen 120 fps en una pantalla a 60 Hz.
- Menos imágenes congeladas tras un fallo de red y menos cierres al salir pronto.
- Informes en dos pulsaciones desde la pantalla principal, sin cuenta y viendo el texto antes de enviarlo.
- Latencia ultra baja activada en todos los aparatos cuyo decodificador la aprovecha, no solo en Dimensity.
- Un solo bitrate en casa y fuera (ver [Jugar fuera de casa](#jugar-fuera-de-casa)).
- La primera vez que juegas, al salir te dice si va bien o de dónde viene el problema (red, PC, pantalla o aparato).
- Aviso si el PC envía menos fps de los que pide Lunimbo.

**Para jugar**
- Ajustes por juego: mantén pulsado un juego para cambiar su resolución, fps, bitrate, códec y ritmo de fotogramas.
- Recomendar ajustes: mide lo que aguanta tu aparato, sin necesitar el PC, y ves lo que cambia antes de aplicarlo.
- Lunimbo aprende de tus partidas y te sugiere el ritmo de fotogramas más rápido.
- Reconexión automática tras un corte breve de red, sin volver al menú.
- Menú de accesos directos con el mando y pantalla de ayuda con todos los [atajos](#atajos).
- Estadísticas en una sola línea y más ligeras.
- Sonido 5.1 automático con una barra o un receptor que lo admita; si no, estéreo.

**En la tele**
- Tus últimos 5 juegos en la pantalla de inicio, para abrirlos con un clic.
- Menos tirones en TVs Realtek y prueba visual de rango completo.
- El elemento seleccionado se marca en violeta, más fácil de ver.
- Actualizaciones desde la propia app, también con el mando.

Todo el detalle en la [lista de cambios](CHANGELOG.es.md).

[↑ Índice](#índice)

---

## Fallos, informes y estadísticas

**Lunimbo es gratuita y sin ánimo de lucro, y mejora con la ayuda de quienes la usan.** Un informe enseña qué ha fallado en tu aparato para poder arreglarlo, a ti y a los demás. Tú decides qué se envía.

**¿Algo va mal?** *Ajustes → Tus partidas → Enviar un informe* (o el botón del bocadillo en la pantalla principal, que antes te dice cómo fue tu última partida). Son unas pocas pulsaciones, sin cuenta: ves el texto entero antes de enviarlo y al final te da un código.

**¿Quieres contar qué tal te va o preguntar algo?** Usa [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device) (con cuenta de GitHub).

**¿Quieres ayudar a mejorarla?** Activa *Ajustes → Tus partidas → Enviar estadísticas anónimas para mejorar Lunimbo* y juega como siempre, a ser posible 10 minutos o más.

Qué se envía en cada caso:

- **Estadísticas** (voluntarias y desmarcadas por defecto): modelo, chip, versiones, canal de actualizaciones, ajustes y medidas de cada partida (latencia, fps, fotogramas perdidos, parones (cuántos, el más largo y de dónde vienen), retardo de la red, duración, si va por wifi, cable o datos y si juegas fuera de casa; de «Un fotograma por refresco», cuántos fotogramas chocan sin ella, cuánto retardo añade y, si la pruebas, si la dejas o la quitas; de *Equilibrado*, cuántos esperan un refresco más y cuántos se saltan), y como mucho un aviso al día de que Lunimbo se ha usado (versión y tipo de aparato) para contar instalaciones activas. Nunca el PC, los juegos ni nada que una dos envíos; la IP no se lee ni se guarda. Se desactivan en *Ajustes → Tus partidas*. El [resumen es público](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) y el código del receptor está en [`stats-server/`](stats-server/README.md).
- **Informes** (solo si pulsas *Enviar*): modelo, ajustes, medidas de tus últimas partidas (de la última, también a qué hora fueron los parones), el código corto del envío y, si algo falla, los errores de la app. Lunimbo quita IPs, nombres y direcciones de tus PC, correos y claves. No son públicos: los lee el desarrollador, con ayuda de Claude (una IA), solo para mejorar Lunimbo, y se borran a los 90 días.

[↑ Índice](#índice)

---

## Créditos

Lunimbo existe gracias al trabajo de mucha gente. Su código viene, en este orden, de:

| Proyecto | Autores | Qué aporta |
|---|---|---|
| [Moonlight para Android](https://github.com/moonlight-stream/moonlight-android) (antes *Limelight*) | Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy y los [colaboradores de Moonlight](https://github.com/moonlight-stream/moonlight-android/graphs/contributors) | La base de todo: protocolo de streaming, decodificación, mandos, emparejamiento |
| [Artemis](https://github.com/ClassicOldSong/moonlight-android) (rama `noir`) | [ClassicOldSong](https://github.com/ClassicOldSong) (Yukino Song), con aportaciones de [Janyger](https://github.com/Janyger), [tobitege](https://github.com/tobitege) y otros | Pantalla virtual, emparejamiento OTP, teclado y trackpad, perfiles, integración con Apollo |
| [Artemide](https://github.com/derflacco/moonlight-android) | [DerFlacco](https://github.com/derflacco) (IlFlacco) | Ajustes para MediaTek y AV1 (claves del fabricante, RFI), LFR, afinidad de CPU y ADPF. **Lunimbo es un fork directo de este repo** |

En el PC, Lunimbo funciona con [Apollo](https://github.com/ClassicOldSong/Apollo) (ClassicOldSong), [Vibepollo](https://github.com/Nonary/Vibepollo) (Nonary) y [Sunshine](https://github.com/LizardByte/Sunshine) (LizardByte).

**Licencia:** [GNU GPL v3](LICENSE.txt), heredada de Moonlight. Se conservan los avisos de copyright de cada autor; los cambios de Lunimbo se publican con la misma licencia. Los créditos también están en la app, en *Ajustes → Acerca de → Créditos y licencia*.

¡Gracias a todos!

[↑ Índice](#índice)

---

## Apoyar a Lunimbo

¡Hola! Soy elestopa. Empecé Lunimbo porque quería jugar desde mi PC en el móvil y en las teles con el menor retardo posible. Muchísimas gracias por usarla 💙

Lunimbo es gratis y **lo seguirá siendo siempre, con el código abierto (GPL v3)**: sin anuncios, sin funciones de pago, sin nada bloqueado. Si te apetece invitarme a un café, puedes hacerlo por [PayPal](https://paypal.me/elestopa). Es totalmente voluntario, y usarla y contarme qué tal te va ya ayuda un montón. Si las donaciones llegan a cubrir la cuenta de desarrollador de Google, subiré Lunimbo a Play Store.

Con total transparencia:
- **Cómo se hace Lunimbo:** no soy desarrollador de Android. La hago con ayuda de IA (Claude) y la pruebo en mis propios aparatos. Si ves algo mal en el código, [dímelo](https://github.com/elestopa/moonlight-android/discussions) y lo corrijo.
- **El dinero me llega a mí, elestopa, como persona.** Me ayuda a dedicarle más tiempo y a comprar aparatos de prueba. No va a los proyectos originales.
- **Donar no te da nada extra:** ni funciones, ni prioridad, ni ventajas. Tampoco se cruza con las [estadísticas anónimas](#fallos-informes-y-estadísticas).

**El mérito de la base es de otros.** Lunimbo es un fork no oficial y no existiría sin [Moonlight](https://github.com/moonlight-stream/moonlight-android), [Artemis](https://github.com/ClassicOldSong/moonlight-android), [Artemide](https://github.com/derflacco/moonlight-android), [Apollo](https://github.com/ClassicOldSong/Apollo) y [Sunshine](https://github.com/LizardByte/Sunshine). Apóyalos también: una estrella, un buen aviso de fallo o algo de código. En sus repos solo he visto que pida donaciones Sunshine, por [GitHub Sponsors](https://github.com/sponsors/LizardByte) y [Patreon](https://www.patreon.com/LizardByte).

[↑ Índice](#índice)
