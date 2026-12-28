<div align="center">

<img src="store-assets/banner.es.svg" width="100%" alt="Lunimbo. Streaming time. Los juegos de tu PC en el móvil y la tele, con muy poco retardo">

<a href="https://github.com/elestopa/moonlight-android/releases/latest"><img src="store-assets/btn-download.es.svg" height="40" alt="Descargar la última versión"></a>
<a href="CHANGELOG.es.md"><img src="store-assets/btn-changelog.es.svg" height="40" alt="Lista de cambios"></a>
<a href="#fallos-informes-y-estadísticas"><img src="store-assets/btn-report.es.svg" height="40" alt="Avisar de un fallo"></a>

**Español** · [English](README.md)

</div>

Soy elestopa. Empecé Lunimbo porque quería jugar a los juegos de mi PC en el móvil y en las teles con el menor retardo posible. No soy desarrollador de Android: la hago con ayuda de IA (Claude) y la pruebo en los aparatos que tengo en casa. La comparto por si a ti también te va mejor, y si ves algo mal en el código, [dímelo](https://github.com/elestopa/moonlight-android/discussions) y lo corrijo.

Con Lunimbo juegas en el móvil, la tablet o la tele (Android TV, Google TV y Fire TV) a los juegos que se ejecutan en tu PC, por la red. Es una versión de [Moonlight](https://github.com/moonlight-stream/moonlight-android) que intenta venir ya ajustada para cada aparato, y parte del trabajo de [Artemis](https://github.com/ClassicOldSong/moonlight-android) y [Artemide](https://github.com/derflacco/moonlight-android). Se instala aparte (paquete `com.limelight.lunimbo`), así que puedes tenerla a la vez que Moonlight o Artemis.

> [!IMPORTANT]
> ### ¿Tienes una versión antigua o Diana?
> - **Lunimbo antigua:** *Ajustes → Otros → Ajustes avanzados → Actualizaciones*, o descarga [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) e instálala encima, sin desinstalar.
> - **Diana:** para Android es otra app. Instala Lunimbo, ábrela para que traiga tus PCs y ajustes, y quita Diana después si quieres. Las Diana muy viejas no pueden hacerlo con su botón *Actualizar*, y quizá tengas que emparejar de nuevo.
> - **En la tele:** app *Downloader*, código **8141310**.
>
> **[Descargar la última versión](https://github.com/elestopa/moonlight-android/releases/latest)**

> [!IMPORTANT]
> **Busco gente con otros aparatos para probar.** Yo solo tengo los míos. Entra en *Ajustes → Otros → Ajustes avanzados → Canal de actualizaciones → Pruebas*, pulsa *Actualizaciones* (en *Otros*), juega y [mándame el informe](#fallos-informes-y-estadísticas). Las versiones de Pruebas pueden fallar, y no siempre hay una: mientras tanto recibes la Estable.
>
> Para volver, elige *Estable* en el mismo sitio. La app no baja sola de versión: sigues con la de Pruebas hasta que salga una Estable más nueva. Si no quieres esperar, instala la Estable [a mano](#instalar) encima, sin desinstalar.

**¿No te va bien? [Empieza aquí](#no-te-va-bien-empieza-aquí).**

**[Qué estoy preparando y qué necesito que probéis](https://github.com/elestopa/moonlight-android/discussions/143)**

[Instalar](#instalar) · [¿No te va bien?](#no-te-va-bien-empieza-aquí) · [120 fps](#120-fps-en-pantallas-de-60-hz) · [Fuera de casa](#jugar-fuera-de-casa) · [Lo medido](#lo-medido) · [MediaTek y TCL](#mediatek-y-teles-tcl) · [Créditos](#créditos)

## Instalar

| | Mínimo | Recomendado |
|---|---|---|
| Móvil, tablet o tele | Android 5.0 y decodificador de H.264 por hardware | Decodificador de HEVC o AV1 por hardware. Android 13 o superior para *Un fotograma por refresco* |
| PC | Windows 10, Ryzen 3 o Core i3, 4 GB de RAM y gráfica con codificador de vídeo (NVIDIA con NVENC, AMD con VCE 1.0 o Intel compatible) | Apollo, por su pantalla virtual, y la gráfica con margen al jugar (por debajo del 95 %) |
| Red | Wi‑Fi de 5 GHz (802.11ac) en el PC y en el aparato | El PC por cable; el aparato por cable o Wi‑Fi de 5 GHz |

Los mínimos del PC y de la red son los que publica [Apollo](https://github.com/ClassicOldSong/Apollo#system-requirements); [Sunshine](https://github.com/LizardByte/Sunshine#%EF%B8%8F-system-requirements) también funciona en Linux y macOS, y en Windows pide ahora la versión 11. Lo recomendado sale de mis pruebas, con un solo PC y pocos aparatos.

En el PC instala [Apollo](https://github.com/ClassicOldSong/Apollo) o [Sunshine](https://github.com/LizardByte/Sunshine). Recomiendo Apollo: es con el que la pruebo y gasta poca GPU. [Vibepollo](https://github.com/Nonary/Vibepollo) también vale; en mi PC dio la misma latencia y gastó más GPU.

- **Tele o Fire TV:** instala Downloader, permítele instalar apps y escribe el código **8141310**.
- **Móvil o tablet:** descarga [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) o escanea el código.

  <img src="store-assets/qr-lunimbo.png" width="160" alt="Código QR para descargar lunimbo.apk">

Es la misma APK para todo, de 32 y 64 bits. Después:

1. Abre Lunimbo en la misma red que el PC, elige el PC y escribe en la web de Apollo el PIN que verás. Si el PC no sale, añádelo con el botón **+**.
2. Juega sin tocar nada: los ajustes ya van elegidos para tu aparato.
3. Si va mal, mira [¿No te va bien?](#no-te-va-bien-empieza-aquí).
4. Si quieres afinar, *Ajustes → Recomendar ajustes → Medir este aparato*. No usa el PC y tarda 2 minutos como mucho.

<p align="center">
  <img src="store-assets/primeros-pasos.es.png" width="200" alt="Guía de primeros pasos dentro de la app, en cuatro puntos">
  &nbsp;
  <img src="store-assets/recomendar-ajustes.es.png" width="200" alt="Ventana «Recomendar ajustes» con las configuraciones que propone para un Poco X6 Pro">
  &nbsp;
  <img src="store-assets/resumen-partida.es.png" width="200" alt="Resumen al salir de una partida: llegaron unos 117 de 120 fps">
  <br>
  <sub>Primeros pasos, «Recomendar ajustes» y el resumen al salir, en mi Poco X6 Pro.</sub>
</p>

Se actualiza desde la propia app sin perder ajustes ni emparejamiento.

## ¿No te va bien? Empieza aquí

Juega al menos medio minuto con algo en movimiento y sal: Lunimbo intenta decirte si falló la red, el PC, el aparato o la pantalla. Lo tienes también en *Ajustes → Tus partidas → Cómo fue tu última partida*. Cambia una sola cosa cada vez.

| Lo que notas | Lo más probable | Qué probar |
|---|---|---|
| Se para o da tirones a ratos | El Wi‑Fi | Usa la banda de 5 GHz, acércate al router y conecta el PC por cable si puedes. Más abajo está qué mirar en el router |
| Va mal casi todo el rato, sobre todo en un móvil o tablet modesto | El aparato no da abasto, o el Wi‑Fi | En *Ajustes de vídeo*, baja a 720p y 60 fps. *Ajustes → Recomendar ajustes → Medir este aparato* mide el aparato sin usar la red: si ahí sale bien y jugando va mal, mira el Wi‑Fi y el PC |
| Va mal en algunos juegos o escenas | El PC va al límite | Baja la calidad del juego o limita sus fps para que la gráfica quede por debajo del 95 %, y cierra otros programas |
| En la tele, el sonido llega tarde | Cómo saca el sonido la tele | En *Ajustes del audio → Sonido envolvente*, elige *Estéreo*: en mi TCL se notó mucho. Con los altavoces de la tele, *Automático* ya lo hace solo. Los auriculares o altavoces Bluetooth añaden retardo |
| En la tele, responde tarde | Los procesados de imagen | Pon el modo *Juego*. Si no te deja, apaga el suavizado de movimiento, las mejoras por IA, la reducción de ruido y el contraste dinámico (no he medido cuánto se gana) |

Otras cosas:

- **La resolución o los fps no cuadran:** usa la pantalla virtual de Apollo. Pulsa *Cerrar sesión* antes de cambiar de aparato y no cambies la resolución con un juego abierto.
- **Tirones:** el ritmo *Menor latencia* va bien en casi todo. En teles Realtek, como las TCL que he probado, usa *Equilibrado*.
- **Tu tele Realtek responde tarde:** con *Equilibrado*, prueba *Sincronizar fotogramas con la pantalla* en *Intermedio* (*Ajustes → Configuración avanzada*, Android 13 o superior). Responde antes, pero puede dar más microtirones. En mi TCL G10 lo prefiero así; calculado con 2 minutos de *Avatar*, son unos 7 ms menos y unos 113 fotogramas repetidos o saltados por minuto, frente a 19 en *Automático*. En otras teles está sin probar.
- **Más fluidez (experimental):** *Un fotograma por refresco*, en *Ajustes → Configuración avanzada*. Si dos fotogramas llegan para el mismo refresco, el segundo espera al siguiente en vez de perderse. Necesita Android 13 o superior, *Menor latencia* y una pantalla con al menos los Hz de los fps que pides. Viene apagada. Te la proponen *Recomendar ajustes*, donde puede actuar, y el aviso al salir de una partida si ve que te hace falta. Solo la he medido en mi X6 Pro: los fotogramas tirados bajaron del 7-8 % al 0,1-0,3 %, con unos 3-4 ms más de retardo.
- **Microtirones:** limita el juego en el PC a los fps que pides en Lunimbo (lo normal, los Hz de tu pantalla), con NVIDIA App o con RTSS. En un Poco X6 Pro a 120 (con el *007*, una medida de un minuto) al móvil llegaron igual con los dos. En una tablet Honor a 120 Hz, los microtirones desaparecieron al limitar con RTSS.
- **Tirones en la tele sin motivo:** desactiva Miracast o "duplicar pantalla" si no lo usas.
- **Se oye bajo:** con una partida abierta, pon *Steam Streaming Speakers* al 100 % en Windows.
- **Estadísticas en pantalla:** suman retardo (las completas, unos 17 ms en un Fire TV; lo demás sin medir). Quítalas para jugar.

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

## 120 fps en pantallas de 60 Hz

No se ve más fluido, porque la pantalla sigue enseñando 60 imágenes por segundo, pero cada una llega más reciente y el retardo puede bajar mucho. Hace falta un PC potente y un aparato que decodifique 120 fps.

En *Mostrar todas las opciones de fps* elige 120, con *Menor latencia*. En el juego, limita a 120, activa Reflex y deja la GPU por debajo del 95 %. Cambia los fps con el juego y la sesión cerrados. Con generación de fotogramas 2x se llega antes a 120, pero la mitad no son reales y añade retardo dentro del juego. Si no llegas a 120 estables, quédate en 60.

En mi Fire TV 4K Max (HEVC 1080p, *Avatar: Frontiers of Pandora* en Ultra; PC con RTX 5070, Ryzen 7 5700X y 32 GB a 3600), de la llegada de la imagen a la pantalla:

- Lunimbo a 60, juego a 60: ~60 ms (GPU 82 %).
- Lunimbo a 60, juego a 120: ~62 ms (GPU 99 %). Subir solo el juego no sirve.
- Lunimbo a 120, juego a 120 con FG 2x: ~34 ms (GPU 97 %). No incluye lo que añade FG.

Con AV1, ese Fire TV subió a 71 ms: usa HEVC. Es un solo equipo y un solo juego.

No sirve en todos los aparatos. En una TCL G10, a 1080p120 el retardo sube a ~246 ms y se pierden fotogramas, y a 1440p120 pasa lo mismo; a 1440p60 en *Equilibrado* se queda en 51-58 ms. *Medir este aparato* te dice si en el tuyo merece la pena.

## Jugar fuera de casa

Funciona, también con datos. En un Poco X6 Pro con 5G (versiones de prueba) fue fluido con buena cobertura y a ráfagas con la red irregular. El retardo de Internet se suma al de casa.

- Con Wi‑Fi usa tu bitrate normal. Con datos móviles, ¼ (*Bitrate con datos móviles*).
- En móviles y tablets, con datos también baja la resolución a los píxeles por pulgada que se distinguen (*Resolución según los PPP (datos móviles)*). En el X6 Pro, de 2592x1220 a 1872x880 y de 11,8 a 8,5 Mbps (de 5,3 a 3,8 GB/h). Se ve más borroso, sobre todo en movimiento. No se usa en teles y en tablets está sin probar.
- Con VPN, WireGuard añade 1-2 ms. Si hay cortes, prueba un MTU de 1280.
- Para encender el PC desde fuera, lo fiable es *Ajustes → PC y pantalla virtual → Encender por Internet: URL de ayuda*, que se lo pide a un aparato siempre encendido en casa (Home Assistant, router, Raspberry Pi). En Home Assistant: un webhook `lunimbo-encender` que llame a `wake_on_lan.send_magic_packet` con `{{ trigger.json.mac }}`.

## Lo medido

Latencias desde que la imagen llega al aparato, sin PC ni red. No compares móviles con teles: en las teles la cifra incluye la espera a la pantalla y en muchos móviles no. En el X6 Pro a 120 Hz, a los ~8 ms que enseña Lunimbo hay que sumar unos 30 más, según lo que registra Android (sin comprobar con cámara).

Mi banco de pruebas es lo que hay en casa, una unidad de cada:

| Aparato | Ajuste que mejor va | Resultado |
|---|---|---|
| Poco X6 Pro (Dimensity 8300) | AV1 2592x1220 a 120, menor latencia, latencia ultrabaja | ~117 fps, 6-7 ms de decodificación |
| Fire TV 4K Max (tele 1080p) | HEVC 1080p a 120, menor latencia, 28 Mbps | ~34 ms hasta la pantalla (con FG 2x) |
| Tele TCL G10 (Realtek) | HEVC 1440p a 60, Equilibrado, 51 Mbps | 51-58 ms hasta la pantalla, según la prueba |
| Honor Pad X9a (Snapdragon 685) | HEVC 1080p a 60, Equilibrado, 50 Mbps | 42-48 ms, sin la espera a la pantalla |

En el X6 Pro, con el mismo juego y ajustes equivalentes, [Artemide](https://github.com/derflacco/moonlight-android) y Lunimbo (sin *Un fotograma por refresco*) empatan en retardo: 30,4 y 30,6-30,7 ms de la app a la pantalla. Es un solo aparato y pocas tandas.

En la Honor, *Menor latencia* baja a ~12 ms, pero con la pantalla a 60 Hz se salta fotogramas por rachas.

De otras personas, sacado de las [estadísticas anónimas](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) a 27 de diciembre de 2026. Son pocas partidas, así que tómalo como orientación. Retardo sin la espera a la pantalla:

- Poco X7 (Dimensity 7300), HEVC 2712x1220 a 60 y 120: ~11 ms (19 partidas).
- Lenovo Tab P11 Pro 2.ª gen. (Kompanio 1300T), HEVC 1080p a 120: ~6 ms (3 partidas).

## Qué más trae

- Ajustes distintos para cada juego (mantén pulsado el juego).
- Reconexión sola tras un corte breve.
- Aviso al salir si la partida fue mal, con la causa probable.
- En la tele, tus últimos 5 juegos en la pantalla de inicio, y sonido 5.1 con una barra o un receptor que lo admita.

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

## MediaTek y teles TCL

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

## Fallos, informes y estadísticas

Solo puedo probar en mis aparatos, así que lo que pasa en los tuyos lo sé si me lo cuentas. Todo es voluntario y la app funciona igual sin ello.

- **Informe:** *Ajustes → Tus partidas → Enviar un informe*, o el bocadillo de la pantalla principal. Sin cuenta, lees el texto entero antes de enviarlo y recibes un código.
- **Preguntas o contar qué tal va:** [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).
- **Estadísticas anónimas:** *Ajustes → Tus partidas → Enviar estadísticas anónimas para mejorar Lunimbo*. Ayudan mucho con partidas de 10 minutos o más.

<details>
<summary>Qué se envía exactamente</summary>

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
