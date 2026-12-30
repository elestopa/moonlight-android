<div align="center">

<img src="store-assets/banner.es.svg" width="100%" alt="Lunimbo. Streaming time. Los juegos de tu PC en el móvil y la tele, con muy poco retardo">

<a href="https://github.com/elestopa/moonlight-android/releases/latest"><img src="store-assets/btn-download.es.svg" height="40" alt="Descargar la última versión"></a>
<a href="CHANGELOG.es.md"><img src="store-assets/btn-changelog.es.svg" height="40" alt="Lista de cambios"></a>
<a href="#fallos-informes-y-estadísticas"><img src="store-assets/btn-report.es.svg" height="40" alt="Avisar de un fallo"></a>

**Español** · [English](README.md)

</div>

Soy elestopa. Empecé Lunimbo porque quería jugar a los juegos de mi PC en el móvil y en las teles de casa con el menor retardo posible. Es un hobby para aprender: no soy desarrollador de Android, la hago con ayuda de IA (Claude) y la pruebo en los aparatos que tengo. Es gratis, abierta y sin nada de pago: una alternativa más, por si a ti te va mejor. Y si ves algo mal en el código, [dímelo](https://github.com/elestopa/moonlight-android/discussions) y lo corrijo.

Funciona en Android, Android TV, Google TV y Fire TV, con Apollo o Sunshine en el PC. Sale de [Moonlight](https://github.com/moonlight-stream/moonlight-android), [Artemis](https://github.com/ClassicOldSong/moonlight-android) y [Artemide](https://github.com/derflacco/moonlight-android), e intenta venir ya ajustada para tu aparato y decirte qué falla cuando algo va mal.

> **¿Ya tenías Lunimbo o Diana?** [Así pasas a la última versión](#ya-tenías-lunimbo-o-diana).<br>
> **¿Tienes un aparato que yo no tengo?** [Échame una mano probando](#participa).

<p align="center">
  <img src="store-assets/primeros-pasos.es.png" width="200" alt="Guía de primeros pasos dentro de la app, en cuatro puntos">
  &nbsp;
  <img src="store-assets/recomendar-ajustes.es.png" width="200" alt="Ventana «Recomendar ajustes» con las configuraciones que propone para un Poco X6 Pro">
  &nbsp;
  <img src="store-assets/resumen-partida.es.png" width="200" alt="Resumen al salir de una partida: llegaron unos 117 de 120 fps">
  <br>
  <sub>Primeros pasos, «Recomendar ajustes» y el resumen al salir, en un Poco X6 Pro.</sub>
</p>

<p align="center">
<a href="#instalar"><b>Instalar</b></a> · <a href="#no-sabes-qué-ajustes-poner"><b>Qué ajustes poner</b></a> · <a href="#novedades">Novedades</a> · <a href="#si-algo-no-va-fino">Si algo no va fino</a> · <a href="#para-sacarle-más-partido">Sacarle más partido</a> · <a href="#lo-medido">Lo medido</a> · <a href="#tus-datos-claros">Tus datos</a> · <a href="#participa">Participa</a> · <a href="#créditos">Créditos</a>
</p>

## ¿No sabes qué ajustes poner?

**Que lo mida Lunimbo.** *Preparar este aparato* prueba tu aparato, tu red y unos 2 minutos de tu juego, y te dice cómo va mejor ahí. Tú eliges entre *Mejor latencia*, *Latencia y fluidez* y *Mejor fluidez*, sin saber de ajustes.

**⚠️ La comparación de tu partida solo sale con Android 13 o superior.** Con uno anterior, como el de Fire TV, mide el aparato y la red.

1. Entra en *Ajustes → Recomendar ajustes → Preparar este aparato*.
2. Pulsa *Empezar*, elige un juego y juega un rato. Mientras mide puede ir algo peor; te avisa al empezar y al acabar.
3. Sal y elige. Nada cambia sin tu permiso y puedes volver atrás.

Si sales antes, no se pierde: varias partidas cortas se suman.

> **Por ahora está en Pruebas (588), no en la Estable:** [así la recibes](#participa). El cálculo sale de una partida grabada en mi TCL; hay además una partida real en mi Poco X6 Pro (*Avatar*, con la 581), que coincidió con lo medido allí el 27 de diciembre. Le falta probarse en más aparatos. Si la usas, [cuéntame cómo te fue](https://github.com/elestopa/moonlight-android/discussions).

## Novedades

**En la Estable, Lunimbo 537:**
- **Tele con sus altavoces:** el sonido *Automático* es estéreo. En mi TCL el audio en cola bajó de 99 a 59 ms.
- **Teles Realtek en *Equilibrado*:** *Automático* suelta antes la espera de más, así que responde antes a cambio de algún microtirón.
- ***Un fotograma por refresco*** (experimental) ya está a la vista, apagado de serie.

**En Pruebas (588), todavía no en la Estable.** Lo último es [*Preparar este aparato*](#no-sabes-qué-ajustes-poner), más corta y más clara. Casi todo está comprobado solo con pruebas automáticas, sin verlo en aparatos:
- **Cuando algo falla:** *Medir mi red*, *No me conecta* paso a paso, *¿Es mi wifi?* y *Volver a como iba bien*.
- **PC:** *Encender y entrar* y suspender el PC al acabar ([cómo prepararlo](docs/SUSPENDER-PC.md)).
- **Comodidad:** estadísticas en pantalla más grandes e intensidad de la vibración del mando.
- **Imagen:** ofrece medir 4K a 60 o 120 fps donde pueda ayudar, y *Equilibrado* ya no pierde fotogramas en pantallas de 90, 120, 144 o 165 Hz.
- **Arreglos:** cajas Amlogic con la imagen parada (sin confirmar que lo resuelva), la imagen congelada al salir el volumen en algunas TCL MediaTek (arreglo de Alexander Puzynia, [Moonlight 1638](https://github.com/moonlight-stream/moonlight-android/pull/1638), medido por Pavel Bragin) y cierres con algunos teclados (propuesto en [Moonlight 1635](https://github.com/moonlight-stream/moonlight-android/issues/1635)).

[Cómo probarlas](#participa) · [Lista de cambios](CHANGELOG.es.md) · [Qué estoy preparando](https://github.com/elestopa/moonlight-android/discussions/143)

## Unos números, para quien disfruta con ellos

Todo medido en mis aparatos, uno de cada. Son mis cifras, no una promesa para el tuyo.

- **Poco X6 Pro** (Dimensity 8300): AV1 a 2592x1220 y 120 Hz, ~117 fps. En AV1, la decodificación bajó de 11,9 a 7,0 ms con los ajustes para MediaTek.
- **Fire TV 4K Max** en una tele de 60 Hz: pidiendo 120 fps con FG 2x, ~34 ms de la llegada de la imagen a la pantalla; a 60, ~60 ms.
- **TCL G10** (Realtek): HEVC 1440p60 a 51 Mbps, 51-58 ms hasta la pantalla. Con sonido en estéreo, de 99 a 59 ms de audio en cola.
- **Router TP-Link AX3000:** sin TWT, OFDMA ni Airtime Fairness, los huecos de más de 30 ms bajaron de ~16 a ~3 por minuto.

El detalle, con sus peros, está en [Lo medido](#lo-medido).

## Instalar

**Primero, en el PC,** instala [Apollo](https://github.com/ClassicOldSong/Apollo) o [Sunshine](https://github.com/LizardByte/Sunshine). Yo te recomiendo Apollo: es con el que la pruebo y gasta poca GPU. [Vibepollo](https://github.com/Nonary/Vibepollo) también vale; en mi PC dio la misma latencia y gastó más GPU.

**En la tele o el Fire TV,** abre *Downloader* (permítele instalar apps) y escribe el código **8141310**.

**En el móvil o la tablet,** [descarga `lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) o escanea esto:

<img src="store-assets/qr-lunimbo.png" width="140" alt="Código QR para descargar lunimbo.apk">

Luego abre Lunimbo en la misma red que el PC, elige el PC (si no sale, añádelo con el botón **+**) y escribe en la web de Apollo el PIN que verás. Ya está: juega sin tocar nada. Si quieres afinar, *Ajustes → Recomendar ajustes → Medir este aparato*, que no usa el PC y tarda 2 minutos como mucho.

Es la misma APK para todo, de 32 y 64 bits. Se instala aparte (paquete `com.limelight.lunimbo`), así que puede convivir con Moonlight o Artemis, y se actualiza desde la propia app sin perder ajustes ni emparejamiento.

<details>
<summary>Requisitos mínimos y recomendados</summary>

**Móvil, tablet o tele**
- Mínimo: Android 5.0 y decodificador de H.264 por hardware.
- Recomendado: decodificador de HEVC o AV1 por hardware. Android 13 o superior para *Un fotograma por refresco*.

**PC**
- Mínimo: Windows 10, Ryzen 3 o Core i3, 4 GB de RAM y gráfica con codificador de vídeo (NVIDIA con NVENC, AMD con VCE 1.0 o Intel compatible).
- Recomendado: Apollo, por su pantalla virtual, y la gráfica con margen al jugar (por debajo del 95 %).

**Red**
- Mínimo: Wi‑Fi de 5 GHz (802.11ac) en el PC y en el aparato.
- Recomendado: el PC por cable; el aparato por cable o Wi‑Fi de 5 GHz.

Los mínimos del PC y de la red son los que publica [Apollo](https://github.com/ClassicOldSong/Apollo#system-requirements); [Sunshine](https://github.com/LizardByte/Sunshine#%EF%B8%8F-system-requirements) también funciona en Linux y macOS, y en Windows pide ahora la versión 11. Lo recomendado sale de mis pruebas, con un solo PC y pocos aparatos.

</details>

### ¿Ya tenías Lunimbo o Diana?

- **Lunimbo antigua:** *Ajustes → Otros → Ajustes avanzados → Actualizaciones*, o instala [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) encima, sin desinstalar.
- **Diana:** para Android es otra app. Instala Lunimbo, ábrela para que traiga tus PCs y ajustes, y quita Diana después si quieres. Las Diana muy viejas no pueden hacerlo con su botón *Actualizar*, y quizá tengas que emparejar de nuevo.
- **En la tele:** app *Downloader*, código **8141310**.

## Si algo no va fino

Juega al menos medio minuto con algo en movimiento y sal: Lunimbo intenta decirte si falló la red, el PC, el aparato o la pantalla (lo tienes también en *Ajustes → Tus partidas → Cómo fue tu última partida*). Y un consejo de casa: **cambia una sola cosa cada vez**. En Pruebas tienes además *Medir mi red*, *No me conecta* y *Preparar este aparato*.

**Se para o da tirones a ratos.** Casi siempre es el Wi‑Fi. Usa la banda de 5 GHz, acércate al router y, si puedes, conecta el PC por cable.

**Va mal casi todo el rato,** sobre todo en un móvil modesto. Baja a 720p y 60 fps en *Ajustes de vídeo*. Prueba también *Medir este aparato*: no usa la red, así que si ahí sale bien y jugando va mal, mira el Wi‑Fi y el PC.

**Solo va mal en algunos juegos.** Seguramente el PC va al límite: baja la calidad o limita los fps para dejar la gráfica por debajo del 95 %, y cierra otros programas.

**Microtirones.** Limita el juego a los fps que pides en Lunimbo, con NVIDIA App o con RTSS.

**En la tele:**
- Si el **sonido** llega tarde, *Ajustes del audio → Sonido envolvente → Estéreo*. Con los altavoces de la tele, *Automático* ya lo hace solo. El Bluetooth siempre añade retardo.
- Si **responde** tarde, pon el modo *Juego*. Si no te deja, apaga el suavizado de movimiento, las mejoras por IA, la reducción de ruido y el contraste dinámico.
- Si es **Realtek** (como las TCL que he probado), usa el ritmo *Equilibrado*. Si aún responde tarde y tiene Android 13 o superior, prueba *Ajustes → Configuración avanzada → Sincronizar fotogramas con la pantalla → Intermedio*, con algún microtirón más.
- Desactiva Miracast o "duplicar pantalla" si no lo usas, y quita las estadísticas en pantalla para jugar: suman retardo.

**Cosas sueltas.** Si la resolución o los fps no cuadran, usa la pantalla virtual de Apollo, pulsa *Cerrar sesión* antes de cambiar de aparato y no cambies la resolución con un juego abierto. Si se oye bajo, con una partida abierta pon *Steam Streaming Speakers* al 100 % en Windows.

<details>
<summary>Cuánto hay medido de todo esto</summary>

- **Microtirones:** en un Poco X6 Pro a 120 (con el *007*, una medida de un minuto) al móvil llegaron igual con NVIDIA App y con RTSS. En una tablet Honor a 120 Hz desaparecieron al limitar con RTSS.
- **Sonido en estéreo:** en mi TCL se notó mucho.
- **Procesados de imagen:** no he medido cuánto se gana.
- **Intermedio:** en mi TCL G10 lo noté, pero no está medido en pantalla.
- **Estadísticas en pantalla:** las completas suman unos 17 ms en un Fire TV; lo demás está sin medir.

</details>

<details>
<summary>Si hay tirones, casi siempre es el Wi‑Fi: qué mirar en el router</summary>

Si la imagen se para a ratos (100 ms o más) aunque el ping parezca bueno, suele ser el router. En un TP-Link AX3000 (Wi‑Fi 6) lo arregló desactivar TWT, OFDMA y Airtime Fairness:

| Medida | Antes | Después |
|---|---|---|
| Huecos de más de 30 ms | ~16/min | ~3/min |
| Ping máximo al router | 45 ms | 6 ms |
| Retardo que mide Lunimbo | 8,3 ms | 5,1 ms |

Además: canal de 5 GHz fijo, WMM activado y *Smart Connect* (band steering) desactivado (para que no salte entre 2,4 y 5 GHz). Para descartar el Wi‑Fi, prueba con cable o anclaje USB.

</details>

## Para sacarle más partido

### Más fluidez (experimental)

*Un fotograma por refresco*, en *Ajustes → Configuración avanzada*, viene apagado. Si dos fotogramas llegan para el mismo refresco, el segundo espera al siguiente en vez de perderse. Necesita Android 13 o superior, *Menor latencia* y una pantalla con al menos los Hz de los fps que pides. Solo lo he medido en mi X6 Pro: los fotogramas tirados bajaron del 7-8 % al 0,1-0,3 %, con unos 3-4 ms más de retardo.

### 120 fps en pantallas de 60 Hz

La pantalla sigue enseñando 60 imágenes por segundo, pero cada una llega más reciente y el retardo puede bajar mucho. Hace falta un PC potente y un aparato que decodifique 120 fps. **No sirve en todos:** pruébalo con *Medir este aparato*.

<details>
<summary>Cómo ponerlo y qué he medido</summary>

En *Mostrar todas las opciones de fps* elige 120, con *Menor latencia*. En el juego, limita a 120, activa Reflex y deja la GPU por debajo del 95 %. Cambia los fps con el juego y la sesión cerrados. Si el juego no llega a 120, mira [la generación de fotogramas](#generación-de-fotogramas). Si no llegas a 120 estables, quédate en 60.

Lo que medí en mi Fire TV está en [Generación de fotogramas](#generación-de-fotogramas).

En una TCL G10, a 1080p120 el retardo sube a ~246 ms y se pierden fotogramas, y a 1440p120 pasa lo mismo; a 1440p60 en *Equilibrado* se queda en 51-58 ms.

</details>

### Generación de fotogramas

**¿Generación de fotogramas para tener menos input lag?** Suena raro, pero en una pantalla de 60 Hz puede pasar. En mi Fire TV 4K Max, a 120 con FG 2x noto mejor respuesta que a 60 sin él: la imagen tarda unos 34 ms en llegar a la pantalla, frente a unos 60. FG añade algo de retardo en el juego, así que depende de cada aparato y de cada juego: prueba las dos y quédate con la que notes mejor.

También lo noto más fluido, pero eso es a ojo y la tele es de 60 Hz. La mitad de los fotogramas no son reales. Para probarlo, pide 120 fps en Lunimbo ([cómo ponerlo](#120-fps-en-pantallas-de-60-hz)).

En mi Fire TV 4K Max (HEVC 1080p, *Avatar: Frontiers of Pandora* en Ultra; PC con RTX 5070, Ryzen 7 5700X y 32 GB a 3600), de la llegada de la imagen a la pantalla:

| Lunimbo / juego | Retardo | GPU |
|:---:|:---:|:---:|
| 60 / 60 | ~60 ms | 82 % |
| 60 / 120 | ~62 ms | 99 % |
| 120 / 120 con FG 2x | ~34 ms* | 97 % |

*Sin contar lo que añade FG.

Subir solo el juego no sirve. Con AV1 ese Fire TV subió a 71 ms: usa HEVC. Es un solo equipo y un solo juego.

### Jugar fuera de casa

Funciona, también con datos móviles. El retardo de Internet se suma al de casa.

<details>
<summary>Datos móviles, VPN y encender el PC</summary>

- En un Poco X6 Pro con 5G (versiones de prueba) fue fluido con buena cobertura y a ráfagas con la red irregular.
- Con Wi‑Fi usa tu bitrate normal. Con datos móviles, ¼ (*Bitrate con datos móviles*).
- En móviles y tablets, con datos también baja la resolución a los píxeles por pulgada que se distinguen (*Resolución según los PPP (datos móviles)*). En el X6 Pro, de 2592x1220 a 1872x880 y de 11,8 a 8,5 Mbps (de 5,3 a 3,8 GB/h). Se ve más borroso, sobre todo en movimiento. No se usa en teles y en tablets está sin probar.
- Con VPN, WireGuard añade 1-2 ms. Si hay cortes, prueba un MTU de 1280.
- Para encender el PC desde fuera, lo fiable es *Ajustes → PC y pantalla virtual → Encender por Internet: URL de ayuda*, que se lo pide a un aparato siempre encendido en casa (Home Assistant, router, Raspberry Pi). En Home Assistant: un webhook `lunimbo-encender` que llame a `wake_on_lan.send_magic_packet` con `{{ trigger.json.mac }}`.

</details>

## Lo medido

Mi banco de pruebas es lo que hay en casa, una unidad de cada:

| Aparato y ajuste que mejor va | Resultado |
|---|---|
| **Poco X6 Pro** (Dimensity 8300)<br>AV1 2592x1220 a 120, menor latencia, latencia ultrabaja | ~117 fps, 6-7 ms de decodificación |
| **Fire TV 4K Max** (tele 1080p)<br>HEVC 1080p a 120, menor latencia, 28 Mbps | ~34 ms hasta la pantalla (con FG 2x) |
| **Tele TCL G10** (Realtek)<br>HEVC 1440p a 60, Equilibrado, 51 Mbps | 51-58 ms hasta la pantalla, según la prueba |
| **Honor Pad X9a** (Snapdragon 685)<br>HEVC 1080p a 60, Equilibrado, 50 Mbps | 42-48 ms, sin la espera a la pantalla |

<details>
<summary>Cómo leer estas cifras, comparación y datos de otras personas</summary>

Latencias desde que la imagen llega al aparato, sin PC ni red. No compares móviles con teles: en las teles la cifra incluye la espera a la pantalla y en muchos móviles no. En el X6 Pro a 120 Hz, a los ~8 ms que enseña Lunimbo hay que sumar unos 30 más, según lo que registra Android (sin comprobar con cámara).

En el X6 Pro, con el mismo juego y ajustes equivalentes, [Artemide](https://github.com/derflacco/moonlight-android) y Lunimbo (sin *Un fotograma por refresco*) empatan en retardo: 30,4 y 30,6-30,7 ms de la app a la pantalla. Es un solo aparato y pocas tandas.

En la Honor, *Menor latencia* baja a ~12 ms, pero con la pantalla a 60 Hz se salta fotogramas por rachas.

De otras personas, sacado de las [estadísticas anónimas](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) a 30 de diciembre de 2026. Son pocas partidas, así que tómalo como orientación. Retardo sin la espera a la pantalla:

- Poco X7 (Dimensity 7300), HEVC 2712x1220 a 60 y 120: ~11 ms (21 partidas).
- Lenovo Tab P11 Pro 2.ª gen. (Kompanio 1300T), HEVC 1080p a 120: ~6-7 ms (16 partidas).
- Samsung SM-X730 (MediaTek MT6991), AV1 HDR 2560x1600 a 120: ~7-8 ms (16 partidas).

</details>

## Qué más trae

- **Ajustes distintos para cada juego:** mantén pulsado el juego.
- **Reconexión sola** tras un corte breve.
- **Aviso al salir** si la partida fue mal, con la causa probable.
- **En la tele:** tus últimos 5 juegos en la pantalla de inicio, y sonido 5.1 con una barra o un receptor que lo admita.

Lo que cambia en cada versión está en la [lista de cambios](CHANGELOG.es.md).

<details>
<summary>Atajos con mando, teclado y pantalla táctil</summary>

Mando:
- L1 + R1 + Select + Start: desconectar (el juego sigue abierto en el PC).
- L1 + Select + Start: menú de accesos directos. Mantén L1, luego Select, pulsa Start y suelta los tres.
- R1 + Select + Start: mostrar u ocultar las estadísticas.
- Select + Start: botón Guía, si tu mando no lo tiene.
- Mantener Start 1 s: mando como ratón, si está activado. Stick para mover, A clic, B clic derecho.
- Dos toques en Start, manteniendo el segundo: menú completo, si está activado el *Menú Atrás*.
- Sin Select: Start + L1 hace de Select y Start + R1 de Guía.
- Mando que se hace pasar por uno de PlayStation: Select + L1 es el clic del panel táctil.

El PC no recibe las dos combinaciones con L1 o R1 + Select + Start. Se pueden desactivar en los ajustes del mando.

Mando de la tele: *Atrás* abre el menú completo si está activado el *Menú Atrás*; si no, sale de la partida.

Teclado físico:
- Ctrl + Alt + Mayús + Q: desconectar.
- Ctrl + Alt + Mayús + S: estadísticas.
- Ctrl + Alt + Mayús + Z: soltar o capturar el ratón.
- Ctrl + Alt + Mayús + C: mostrar u ocultar el cursor del móvil.

Lo demás va al PC, como Ctrl + Alt + Mayús + F1…F12 para cambiar de monitor. Si Android se queda con alguna tecla (Windows, Alt + Tab), activa el servicio de accesibilidad de Lunimbo.

Sin teclado, desde *Menú avanzado → Enviar teclas especiales*: Esc, F11, Alt + F4, Alt + Intro, Ctrl + V, Win, Win + D, Win + G, Win + Alt + B (HDR), Ctrl + Alt + Tab, Mayús + Tab, Win + Mayús + Izquierda y Ctrl + Alt + Mayús + F1 / F12. Ese menú también abre el Administrador de tareas.

Pantalla táctil:
- 2 dedos: clic derecho (modos ratón y panel táctil).
- 3 dedos: teclado del sistema. 4: teclado completo. 5: menú, si está activado el *Menú Atrás*.
- En modo multitáctil (el de serie), activa *Gestos multitáctiles* para usar los de 3, 4 y 5 dedos.
- Botón flotante para abrir el menú, en los ajustes de la interfaz.

</details>

<details>
<summary>Tablets Honor a 120 Hz (experimental)</summary>

En la Honor Pad X9a, Honor decide con una lista propia qué apps pasan de 60-90 Hz y Lunimbo no está. [Lunimbo 120](https://github.com/elestopa/moonlight-android/releases/tag/lunimbo-120) es la misma app con el nombre de paquete de una app de ejemplo de Android que sí está (`com.example.android.apis`).

Lee los avisos antes de instalarla. Solo está probada en esa tablet, va por detrás de la Lunimbo normal (se quedó en la 436, porque lo posterior no se ha probado en la Honor), Android puede avisar o bloquearla, no convive con *API Demos* y dejará de funcionar si Honor cambia su lista.

</details>

<details>
<summary>Para curiosos: qué hace en chips MediaTek y en teles TCL, y de quién viene</summary>

Lo que hace en chips MediaTek (Dimensity, Kompanio, Fire TV 4K Max) y de quién viene:

- Pide al decodificador la baja latencia propia de MediaTek ([Moonlight](https://github.com/moonlight-stream/moonlight-android)).
- Claves del fabricante para decodificar antes y que el chip no baje el reloj ([alonsojr1980](https://github.com/alonsojr1980/moonlight-android-turbo) y [DerFlacco](https://github.com/derflacco/moonlight-android), vía Artemis). Lunimbo corrige varios nombres que en el Dimensity 8300 no hacían nada.
- *Latencia ultrabaja del decodificador* (ajuste de [Artemis](https://github.com/ClassicOldSong/moonlight-android); activada de serie, de Lunimbo).
- Pide más CPU según lo que tarda cada fotograma, con ADPF en Android 12 o posterior (DerFlacco; Lunimbo arregló fallos).
- Recupera paquetes perdidos sin pedir una imagen completa, RFI (Moonlight y DerFlacco). No lo usa en HEVC con gráfica PowerVR GE8xxx (Helio P22 a G35), que cuelga el decodificador (lo descubrió Moonlight).
- En Fire TV con AV1 no envía las claves que dan colores incorrectos (visto por [Nightjar](https://github.com/RamazanKara/nightjar)).
- En teles MediaTek, *Modo juego del decodificador MediaTek (TV)*, apagado de serie (Lunimbo).

En el X6 Pro con AV1, la decodificación bajó de 11,9 a 7,0 ms y los tirones del 27 % al 2 %, con varios de estos cambios a la vez: no sé cuánto aporta cada uno. El Fire TV está probado con HEVC. Sin probar: teles con chip MediaTek, la regla de PowerVR, la de AV1 en Fire TV y el modo juego del decodificador.

Las teles TCL que he probado llevan chip Realtek. Esto es trabajo de Lunimbo para ellas:

- En la TCL G10 no pide baja latencia al decodificador, porque el HEVC se atascaba al empezar.
- *Equilibrado* programa cada fotograma para su refresco: en la G10, los repetidos bajaron del 11 % a menos del 3 % y el retardo de unos 77 a 54 ms.
- No recomienda HEVC por debajo de 1440p, porque emborrona los colores.
- *Menor latencia* no compensa en la G10: baja de 58 a 39 ms, pero enseña unos 56 de 60 fps y se ve a saltos.

Ideas de otros proyectos, con código de Lunimbo:

- Un fotograma enorme ya no cierra la partida ([Moonlight TCL](https://github.com/pabragin/moonlight-tcl), de Pavel Bragin, y [Moonlight V+](https://github.com/qiin2333/moonlight-vplus), de qiin2333). Sin probar en aparatos.
- En TCL Realtek G15 sin actualizar no pide el modo juego por encima de 1080p, porque corrompe la imagen (fallo encontrado por [Moonlight TCL](https://github.com/pabragin/moonlight-tcl/issues/2)). Sin probar en aparatos.
- El informe dice si un salto nace en el PC o después ([Nova](https://github.com/papi-ux/nova), de papi, a partir del trabajo de [Nonary](https://github.com/Nonary/moonlight-qt)). Usado en el X6 Pro y la G10.

</details>

## Participa

Solo puedo probar en mis aparatos, así que lo que pasa en los tuyos lo sé si me lo cuentas. Todo es voluntario y la app funciona igual sin ello. **[Qué estoy preparando y qué necesito que probéis](https://github.com/elestopa/moonlight-android/discussions/143)**

**Si quieres probar las novedades antes,** este es el camino:

Entra en *Ajustes → Otros → Ajustes avanzados → Canal de actualizaciones → Pruebas* y pulsa *Actualizaciones* (en *Otros*). Las versiones de Pruebas pueden fallar, y no siempre hay una: mientras tanto recibes la Estable.

Para volver, elige *Estable* en el mismo sitio. La app no baja sola de versión: sigues con la de Pruebas hasta que salga una Estable más nueva, o instalas la Estable [a mano](#instalar) encima, sin desinstalar.

## Fallos, informes y estadísticas

### Tus datos, claros

- **No veo tu IP.** El servidor no la lee ni la guarda. Como en cualquier web, la conexión pasa por el proveedor, Cloudflare. Tampoco se envían el nombre de tu PC ni tus juegos.
- **Estadísticas, solo si las activas:** modelo, ajustes y medidas de cada partida, y como mucho un aviso de uso al día. No llevan nada que te identifique. Lo público es un resumen por modelo, solo con grupos de 3 partidas o más.
- **Informes, solo si pulsas Enviar:** ves el texto entero antes. La app quita IP, nombres de PC, correos y claves. No se publican: los leo yo, con ayuda de Claude, y se borran a los 90 días.
- ***Preparar este aparato*** (por ahora en Pruebas): al acabar puedes compartir el resultado, si quieres: modelo, lo medido, los ajustes propuestos y si los aplicaste. Sin IP, nombre del PC ni juegos. Si ya envías estadísticas, te avisa una vez y puedes decir que no.
- **Tú decides:** la app funciona igual si no envías nada, y el código del servidor está publicado.

### Cómo enviarlo

- **Informe:** *Ajustes → Tus partidas → Enviar un informe*, o el bocadillo de la pantalla principal. Sin cuenta, lees el texto entero antes de enviarlo y recibes un código.
- **Preguntas o contar qué tal va:** [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).
- **Estadísticas anónimas:** *Ajustes → Tus partidas → Enviar estadísticas anónimas para mejorar Lunimbo*. Vienen desmarcadas. Ayudan mucho con partidas de 10 minutos o más.

<details>
<summary>La lista completa de lo que se envía</summary>

Estadísticas (desmarcadas por defecto): modelo, chip, versiones, canal de actualizaciones, ajustes y medidas de cada partida (latencia, fps, fotogramas perdidos, parones: cuántos, el más largo y de dónde vienen; retardo de la red, duración, si va por wifi, cable o datos y si juegas fuera de casa; de «Un fotograma por refresco», cuántos fotogramas chocan sin ella, cuánto retardo añade y, si la pruebas, si la dejas o la quitas; de *Equilibrado*, cuántos esperan un refresco más y cuántos se saltan), y como mucho un aviso al día de que Lunimbo se ha usado (versión y tipo de aparato) para contar instalaciones activas. Nunca el PC, los juegos ni nada que una dos envíos; la IP no se lee ni se guarda. Se desactivan en *Ajustes → Tus partidas*. El [resumen es público](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) y el receptor está en [`stats-server/`](stats-server/README.md).

Informes (solo si pulsas *Enviar*): modelo, ajustes, medidas de tus últimas partidas (de la última, también la hora de los parones), el código del envío y, si algo falla, los errores de la app. Lunimbo quita IPs, nombres y direcciones de tus PC, correos y claves. No son públicos: los leo yo, con ayuda de Claude, solo para mejorar Lunimbo, y se borran a los 90 días.

</details>

## Créditos

La base es de otros. El código de Lunimbo viene, en este orden, de:

- [Moonlight para Android](https://github.com/moonlight-stream/moonlight-android) (antes *Limelight*), de Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy y [sus colaboradores](https://github.com/moonlight-stream/moonlight-android/graphs/contributors): protocolo, decodificación, mandos y emparejamiento.
- [Artemis](https://github.com/ClassicOldSong/moonlight-android) (rama `noir`), de [ClassicOldSong](https://github.com/ClassicOldSong) (Yukino Song), con [Janyger](https://github.com/Janyger), [tobitege](https://github.com/tobitege) y otros: pantalla virtual, OTP, teclado y trackpad, perfiles e integración con Apollo.
- [Artemide](https://github.com/derflacco/moonlight-android), de [DerFlacco](https://github.com/derflacco) (IlFlacco): ajustes para MediaTek y AV1, LFR, afinidad de CPU y ADPF. Lunimbo es un fork directo de este repositorio.

En el PC funciona con Apollo (ClassicOldSong), Vibepollo (Nonary) y Sunshine (LizardByte). Licencia [GNU GPL v3](LICENSE.txt), heredada de Moonlight; se conservan los avisos de copyright y los cambios de Lunimbo se publican igual. Los créditos también están en la app, en *Ajustes → Acerca de → Créditos y licencia*.

## Si te apetece apoyar

Lunimbo es gratis y lo seguirá siendo, con el código abierto, sin anuncios ni nada de pago. Contarme qué tal te va ya ayuda un montón. Si además quieres invitarme a un café, está [PayPal](https://paypal.me/elestopa). Ese dinero me llega a mí, no a los proyectos originales, me ayuda a dedicarle tiempo y a comprar aparatos de prueba, y no da funciones ni prioridad ni se cruza con las estadísticas. Si algún día las donaciones cubren la cuenta de desarrollador de Google, la subiré a Play Store.

Apoya también a quienes hicieron la base: una estrella, un buen aviso de fallo o algo de código. En sus repositorios solo he visto que pida donaciones Sunshine, por [GitHub Sponsors](https://github.com/sponsors/LizardByte) y [Patreon](https://www.patreon.com/LizardByte).

Gracias por usarla.
