# Diana: mi Moonlight para MediaTek, Android TV, Fire TV y juego por Internet

Esta es mi versión personal de Moonlight para Android. La uso con **Apollo** en el PC y la ajusto a los equipos que tengo en casa:

- **Móvil:** Poco X6 Pro (MediaTek Dimensity 8300, 120 Hz)
- **TV:** TCL "Smart TV Pro" G10 (Realtek RTD2875P, Android 14)
- **Stick:** Fire TV Stick 4K Max de 2021 (MediaTek MT8696, Fire OS 7)

La app instalada se llama **Diana** (paquete `com.limelight.noirdebug`), así que convive con Moonlight o Artemis.

**Cadena de forks:** [moonlight-stream](https://github.com/moonlight-stream/moonlight-android) → [Artemis (ClassicOldSong)](https://github.com/ClassicOldSong/moonlight-android) → DerFlacco (RFI y claves MediaTek, LFR "Prefer lower delays", afinidad de CPU) → **esta**.

Todo lo que añado aquí lo he medido en mis propios equipos. Las cifras de abajo salen de esas pruebas, jugando a Avatar: Frontiers of Pandora.

---

## Qué tiene de nuevo respecto a DerFlacco y Moonlight

### MediaTek / Dimensity (móvil)
- **Ultra Low Latency activado por defecto** en chips MediaTek, solo si nunca lo has cambiado. En el Poco con AV1, la decodificación bajó de 11,9 a 7,0 ms y los tirones del 27 % al 2 %.
- **Ritmo de fotogramas "Equilibrado" por defecto.** La opción de ritmo antes se sobrescribía y ahora se respeta. Equilibrado midió mejor que "mínima latencia": 117 fps con un 1-2 % de tirones, frente a 106-110 fps con un 7-13 %. Al actualizar, el valor antiguo se migra una sola vez. "Tight Vsync" ahora sí se lee.
- **ADPF arreglado.** La sesión de PerformanceHint se creaba pero nunca se usaba. Ahora informa del tiempo real de decodificación de cada fotograma.
- **Modo de rendimiento sostenido** en Android 7+, no solo en Android 11. En Android 12+ solo se usa si el equipo no tiene ADPF.
- **Claves de MediaTek Codec2 corregidas** con los nombres `.value` que declaran los decodificadores. Además, el log (`VendorParams`) dice qué claves acepta de verdad cada decodificador.
- El contador de fps del panel ahora es correcto con LFR.

### Android TV, Google TV y Fire TV
- **Detección del tipo de equipo** (`DeviceClass`): TV o box, Fire TV por modelo (AFTMM, AFTKA, AFTKM, AFTKRT…) y gama baja (2 GB de RAM o menos).
- **Ajustes iniciales pensados para TV:** 1080p60 a 20 Mbps (15 Mbps en Fire TV de gama baja) en vez de 720p. Solo se aplican la primera vez y no tocan lo que ya hayas elegido.
- **Bitrate por defecto en Fire TV limitado a 35 Mbps**, el máximo HEVC según Amazon. Si lo eliges a mano puedes subirlo.
- **Vigilante del decodificador:** si deja de sacar imagen 1,5 s seguidos con la entrada llena, se reinicia solo y pide un fotograma completo. Va por el bloqueo de HEVC que vi en el chip Realtek de la TCL.
- **Realtek:** no se le envía `vdec-lowlatency`, que es una clave de MediaTek/Amazon.
- **Aviso de Miracast:** si la TV tiene activado su receptor de duplicación de pantalla, sale un aviso al empezar a jugar, con un botón a los ajustes y la opción "No volver a mostrar". En mi TCL ese receptor cortaba el Wi-Fi cada 1,2 s: con él parado pasé de 51 a 59 fps.
- **ALLM / modo juego HDMI** pedido explícitamente en Android 11+, con registro de si la TV lo admite.
- **Opción "Modo juego del decodificador MediaTek (TV)"** para teles MediaTek Pentonic (TCL, Philips, Sony, Hisense) que muestran la mitad de fps. Viene desactivada y solo actúa si el decodificador la admite.
- **Aviso en el log si fuerzas AV1 en Fire TV:** allí decodifica unas cuatro veces más lento que HEVC.

### Juego por Internet
- **STUN arreglado.** Moonlight solo consultaba la IP pública con una VPN activa, así que fuera de casa no encontraba el PC.
- **Nueva opción "Bitrate de vídeo por Internet":** un límite que solo se aplica en conexiones remotas (Internet, VPN o datos), con un aviso cuando actúa.
- **Mejor detección de conexión local o remota.** Con Tailscale o ZeroTier en casa, el PC de la LAN ya no cuenta como remoto.
- **Paquetes más grandes (1184)** con IPv6 o una VPN que lo permite: unos 15 % menos paquetes por fotograma. Con DDNS que tiene registros A y AAAA se queda en 1024.

### Compilación
- **El APK se compila solo en GitHub Actions** en cada cambio. Las versiones de la rama principal se publican en *Releases*, y la app avisa cuando hay una nueva.

---

## Ajustes que uso

| Equipo | Resolución | Códec | Bitrate | Otros |
|---|---|---|---|---|
| Poco X6 Pro | Nativa, 120 fps | AV1 | Por defecto | ULL activado, pantalla virtual de Apollo |
| TCL G10 | 1080p60 | HEVC (automático) | 20 Mbps | Pantalla virtual, Miracast desactivado |
| Fire TV 4K Max | 1080p60 | HEVC | 20 Mbps (hasta 35 va bien) | No uses AV1 |

Lo que medí con Avatar a 1080p60:

| | HEVC | H.264 | AV1 |
|---|---|---|---|
| Fire TV 4K Max | 6,0 ms | 6,0 ms | 23,7 ms |
| TCL G10 | 7,8-8,0 ms | 14,3 ms | 8,7 ms |

---

## Consejos con Apollo
- **Cierra la sesión ("Quit") antes de cambiar de dispositivo.** Si no, el siguiente puede retomar la pantalla virtual del anterior, con otra resolución.
- **No cambies la resolución de la pantalla virtual con un juego abierto.** Me provocó un pantallazo azul del PC con Avatar. Cierra el juego, cambia de equipo y vuelve a abrirlo cuando la nueva transmisión ya esté en marcha.
- Con la pantalla virtual, el PC genera exactamente 1080p60 para la TV en vez de reducir el monitor. El ritmo de fotogramas mejora.
- En juegos que tiran mucho de la GPU, limitar los fps del juego a los del stream deja margen al codificador.
- En TVs con Wi-Fi, desactiva Miracast o "duplicar pantalla" si no lo usas.

---

## Instalar y actualizar
- **En la TV o el Fire TV con Downloader:** abre la app *Downloader*, escribe el código **8141310** y se descargará la última versión para TV (`diana-tv.apk`, de 32 bits). También vale con poner `aftv.news/8141310` en cualquier navegador. El código siempre lleva a la versión más reciente: https://github.com/elestopa/moonlight-android/releases/latest/download/diana-tv.apk
- Cada versión en la página **Releases** trae solo dos APKs: `diana-movil.apk` para el móvil (arm64) y `diana-tv.apk` para la TCL, Google TV y el Fire TV (32 bits; también funciona en TVs de 64 bits). Enlace directo al del móvil: https://github.com/elestopa/moonlight-android/releases/latest/download/diana-movil.apk
- **Aviso de nueva versión:** Diana comprueba al abrirse (como mucho cada 6 horas) si hay una versión más nueva en Releases y te ofrece descargar el APK que le toca: `diana-tv.apk` en TVs y `diana-movil.apk` en móviles. Nunca se instala sola.
- Todas las versiones publicadas se firman con la misma clave, guardada en los secretos de GitHub (no está en el repositorio), así que se actualizan unas encima de otras. **La primera vez** que pases a una de estas versiones tienes que **desinstalar Diana**, porque las anteriores se firmaron con otra clave. Después hay que volver a emparejar con el PC.

---

## Créditos
- Moonlight: Cameron Gutman y colaboradores.
- Artemis: ClassicOldSong.
- DerFlacco: la base de este fork, con RFI y claves MediaTek, LFR y afinidad de CPU.

Licencia GPLv3, igual que Moonlight.
