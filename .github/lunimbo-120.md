## Descargar

> **Experimental, solo para tablets Honor cuya pantalla se queda en 60 Hz al jugar.** Probada en una sola tablet, una **Honor Pad X9a**. En el resto de aparatos usa la [Lunimbo normal](https://github.com/elestopa/moonlight-android/releases/latest), que es la recomendada.

**[⬇ lunimbo-120.apk](https://github.com/elestopa/moonlight-android/releases/download/lunimbo-120/lunimbo-120.apk)**

## Qué es

La misma Lunimbo con otro nombre de paquete. En esa tablet, Honor decide con una lista propia qué apps pueden pasar de 60-90 Hz, y Lunimbo no está. `com.example.android.apis`, el nombre de una app de ejemplo de Android (*API Demos*), sí está, y Lunimbo 120 usa ese nombre. No es la app de ejemplo ni tiene relación con Google o con Honor, y no modifica la tablet.

Medido en la Honor Pad X9a: la pantalla se queda en 60 Hz con Lunimbo normal pidiendo 120 fps, y va a 120 Hz con esta.

## Antes de instalarla

- **Comprueba si te hace falta:** en Lunimbo normal, *Ajustes → Recomendar ajustes → Medir este aparato*. Si dice que la pantalla se queda en menos Hz de los que pide, prueba esta y mide otra vez aquí.
- **Se instala aparte.** No sustituye a tu Lunimbo. La primera vez que la abres copia sus PCs y ajustes; después cada una va por su lado.
- **Puede chocar con otra app.** Si tienes *API Demos* instalada, Android no dejará instalar esta hasta que la quites.
- **Android puede avisar o bloquearla,** porque no viene de una tienda y su nombre es el de una app de ejemplo. Además, Google empieza a exigir en 2027 que las apps estén registradas a nombre de su desarrollador, y con este nombre quizá no se pueda. Si pasa, la instalación o las actualizaciones pedirán pasos extra. Si no te convence, no la instales.
- **Google Play Protect puede preguntarte al instalar o actualizar:** en la tablet de prueba dijo que no tenía constancia de la app y recomendó analizarla (*Analizar app* o *No instalar app*). Puedes elegir *Analizar app*. Ahí el primer intento de actualizar falló y al repetirlo se instaló; si te pasa, vuelve a pulsar *Actualizar*.
- **Puede dejar de funcionar:** si Honor cambia su lista, volverá a 60 Hz.

## Ajustes con los que va bien

1080p a 120 fps, HEVC, ritmo *Equilibrado*. En *Menor latencia* se saltaba más fotogramas en la tablet de prueba. No la añadas al Gestor de juegos de Honor.

**¿Microtirones sueltos?** Limita el juego a 120 fps en el PC, por ejemplo con RTSS. En la tablet de prueba desaparecieron.

## Actualizar y quitar

- **Actualizar:** avisa y se actualiza desde la propia app, con esta misma descarga. No recibe las versiones de Lunimbo normal, ni Lunimbo normal recibe estas. Puede ir por detrás.
- **Quitar:** desinstálala como cualquier app. Tu Lunimbo normal no se toca.

**¿La has probado en otra Honor?** Cuéntame el modelo y si llega a 120 Hz en [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device), o envía un informe desde *Ajustes → Tus partidas*.

<details><summary><b>English</b></summary>

**Experimental, only for Honor tablets whose screen stays at 60 Hz while streaming.** Tested on a single tablet, a Honor Pad X9a. On anything else use the [normal Lunimbo](https://github.com/elestopa/moonlight-android/releases/latest).

- **What it is:** the same Lunimbo under another package name. On that tablet Honor keeps its own list of apps allowed above 60-90 Hz. Lunimbo isn't on it, but `com.example.android.apis`, an Android sample app (*API Demos*), is, so Lunimbo 120 uses that name. It is not the sample app, has no relation to Google or Honor, and doesn't modify the tablet.
- **It installs separately** and copies your PCs and settings from Lunimbo the first time you open it. If *API Demos* is installed, Android will refuse this app until you remove it.
- **Android may warn about it or block it.** From 2027 Google will also require apps to be registered by their developer, which may not be possible with this name; installing or updating could then need extra steps.
- **Google Play Protect may ask when you install or update:** on the test tablet it said it didn't recognise the app and recommended scanning it. You can choose to scan it. There the first try to update failed and the next one worked; if that happens, press *Update* again.
- **It may stop working** if Honor changes its list.
- **Settings that work well:** 1080p at 120 fps, HEVC, *Balanced* frame pacing.
- **Occasional micro-stutters?** Cap the game at 120 fps on the PC, for example with RTSS. On the test tablet they went away.
- **Updates** come from inside the app, from this same page. **To remove it**, uninstall it like any app; your normal Lunimbo isn't touched.

</details>

<sub>Lunimbo 120 · compilación @BUILD@ · commit @COMMIT@</sub>

<!-- lunimbo-120-build: @BUILD@ -->

## Novedades

