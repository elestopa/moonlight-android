# Diana: Moonlight para móviles MediaTek, Android TV, Fire TV y juego por Internet

**Español** · [English](README.md)

Diana es mi versión de Moonlight para Android, en español e inglés. La uso con **Apollo** en el PC y la ajusto con pruebas reales en un **Poco X6 Pro** (Dimensity 8300), una **TV TCL Smart TV Pro G10** (Realtek, Android 14) y un **Fire TV Stick 4K Max** de 2021.

Se instala como **Diana** (paquete `com.limelight.noirdebug`), así que puede convivir con Moonlight o Artemis. Viene de [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → DerFlacco → **Diana**.

Novedades de cada versión: [lista de cambios](CHANGELOG.es.md).

---

## Instalar

### En la TV, Google TV o Fire TV (con Downloader)
1. Instala la app **Downloader** desde la tienda de la TV.
2. Dale permiso para instalar apps:
   - **Fire TV:** Ajustes → Mi Fire TV → Opciones para desarrolladores → *Instalar aplicaciones desconocidas* → activa Downloader. Si no ves "Opciones para desarrolladores", ve a Mi Fire TV → Información y pulsa 7 veces sobre el nombre del dispositivo.
   - **Google TV / Android TV:** Ajustes → Sistema → Información → pulsa 7 veces en "Compilación del SO" para activar el modo desarrollador. Después, Ajustes → Aplicaciones → Seguridad y restricciones → *Fuentes desconocidas* → activa Downloader.
3. En Downloader escribe el código **8141310**. Siempre descarga la última versión para TV (`diana-tv.apk`).
   También vale abrir `aftv.news/8141310` en cualquier navegador, o el enlace directo:
   https://github.com/elestopa/moonlight-android/releases/latest/download/diana-tv.apk

`diana-tv.apk` funciona en cualquier TV, también en las de sistema de 32 bits como el Fire TV 4K Max.

### En el móvil
Descarga `diana-movil.apk` (arm64) desde **Releases** o con el enlace directo:
https://github.com/elestopa/moonlight-android/releases/latest/download/diana-movil.apk

### Actualizar
- Diana te avisa cuando hay una versión nueva. Se instala encima y conserva ajustes y emparejamiento.
- **Si vienes de una Diana antigua firmada con otra clave**, Android dirá "la app no se ha instalado". Desinstálala primero y vuelve a emparejar con el PC. Solo pasa una vez.

---

## Viene configurada para tu aparato

**No hace falta tocar nada para empezar.** Diana detecta el aparato y aplica lo que mejor ha ido en pruebas. Si no lo reconoce, usa valores seguros (1080p60, códec automático, 20 Mbps). Lo que cambies a mano se respeta siempre.

| Aparato | Resolución | Códec | Bitrate |
|---|---|---|---|
| Móvil MediaTek Dimensity | Nativa, hasta 120 fps | AV1 si el chip puede, si no HEVC | Automático |
| Fire TV 4K Max, 4K, 4K Plus | 1080p60 | HEVC | 20 Mbps |
| Fire TV Lite, 3.ª gen., 4K de 2018 | 1080p60 | HEVC | 15 Mbps |
| TV o box Realtek / MediaTek (TCL, Philips, Sony, Hisense…) | 1080p60 | HEVC | 20 Mbps |
| Otras TVs, móviles y tablets | 1080p60 | Automático | 20 Mbps / automático |

---

## Configurar el PC (Apollo)

- **Usa la pantalla virtual de Apollo.** El PC genera justo la resolución y los fps de cada aparato y el ritmo de fotogramas mejora.
- **No cambies la resolución con un juego abierto.** Me dio un pantallazo azul con Avatar. Diana avisa si vas a reanudar un juego con otra resolución o fps.
- **Pulsa "Quit" antes de cambiar de aparato**, para que el siguiente no herede la pantalla virtual del anterior.
- Deja `max_bitrate` de Apollo en 0. El límite para Internet ya lo pone Diana.

### Opcional: jugar fuera de casa
Diana funciona en casa sin configurar nada de esto. Solo si quieres jugar desde fuera:
- **Lo más fácil: Tailscale o ZeroTier** en el PC y en el móvil. No hay que abrir puertos y funciona aunque tu operador use CGNAT (IP pública compartida), donde abrir puertos no sirve.
- **Sin VPN:** abre en el router TCP 47984, 47989 y 48010, y UDP 47998–48000. O activa UPnP en Apollo si tu router lo admite.
- **Si tu IP cambia**, un DDNS (DuckDNS, No-IP…) hace que Diana encuentre el PC igualmente. Añade el PC con ese nombre. Si el nombre tiene IPv4 e IPv6, funciona, pero usa paquetes algo más pequeños.
- Fuera de casa el bitrate se limita solo: empieza en 30 Mbps como mucho y, si la partida va limpia, la siguiente sube hasta tu bitrate normal. Si hay cortes, baja a lo que de verdad llegó. Lo aprende por separado para cada PC y cada red. Con datos móviles empieza en 10 y nunca pasa de 20. Si prefieres un valor fijo, ponlo en *Bitrate de vídeo fuera de casa*.

### Opcional: encender el PC desde fuera (Wake-on-LAN por Internet)
Activa *Wake on LAN* en la BIOS y en la tarjeta de red de Windows, reenvía un puerto UDP (por ejemplo, el 9) a la IP del PC en el router y pon tu DDNS o IP pública en *Ajustes → Otros → Encender por Internet*. Luego, con el PC apagado, mantén pulsado el PC en Diana → *Enviar petición Wake-On-LAN*. Con CGNAT no funciona; usa el encendido remoto del router o un aparato siempre encendido en casa.

---

## Consejos

- **TV por cable de red** si puedes. Si es Wi-Fi, banda de 5 GHz y router cerca.
- **Desactiva Miracast / "duplicar pantalla" en la TV** si no lo usas: en la TCL cortaba el Wi-Fi y bajaba de 59 a 51 fps. Diana avisa si lo detecta.
- **Activa el modo juego de la TV.** Diana lo pide sola en Android 11+.
- **No fuerces AV1 en un Fire TV**: allí va cuatro veces más lento que HEVC.
- **Activa "Estadísticas durante la transmisión"** para ver fps y tiempo de decodificación. Si pasa de unos 10 ms a 60 fps, baja el bitrate o cambia de códec.
- **Si una TV MediaTek va a la mitad de fps**, prueba *Modo juego del decodificador MediaTek (TV)*.
- **Para casa y fuera con ajustes distintos**, crea dos perfiles y asígnalos en *Perfil automático* (pulsación larga sobre el PC).
- **Copia de seguridad:** *Ajustes → Otros → Exportar ajustes* guarda ajustes, perfiles y controles para llevarlos a otro aparato.

---

## Funciones principales

- Valores por defecto según el aparato: móviles Dimensity, Fire TV y TVs Realtek o MediaTek.
- Móviles Dimensity: latencia ultrabaja del decodificador y ritmo de fotogramas *Equilibrado*, con menos tirones a 120 fps.
- TV: modo juego (ALLM), aviso de Miracast y reinicio automático del decodificador si se atasca.
- Juego por Internet: encuentra el PC fuera de casa, ajusta solo el bitrate y cambia de perfil al conectar.
- Encender el PC por Internet, copia de ajustes y aviso de nuevas versiones.

Todos los detalles están en la [lista de cambios](CHANGELOG.es.md).

---

## Privacidad y estadísticas

- **Medidas en el propio aparato (activado):** al acabar cada partida, Diana guarda en el aparato la latencia, los fps mostrados y los fotogramas perdidos, junto con los ajustes de vídeo. Si otra opción de *Ritmo de fotogramas* fue claramente más rápida con los mismos ajustes, te lo dice y te ofrece cambiarla. No sale nada del aparato. Se desactiva en **Ajustes → Otros → Sugerir ajustes después de jugar**, y **Borrar las medidas guardadas** elimina el historial.
- **Estadísticas anónimas (desactivado si no lo marcas):** la casilla *Enviar estadísticas anónimas para mejorar Diana* está en la ventana de ajustes recomendados y en **Ajustes → Otros**. Si la marcas, al acabar cada partida se envía un mensaje pequeño con: fabricante, modelo y chip del aparato, tipo (móvil, tablet, TV o Fire TV), versión de Android y de Diana, resolución, fps, códec, bitrate, ritmo de fotogramas, wifi/cable/datos, si era fuera de casa, si tenías las estadísticas en pantalla, latencia, tiempo de decodificación, fps mostrados, porcentaje de fotogramas perdidos y duración en minutos.
- **Nunca se envía:** tu IP (el servidor no la guarda), el nombre o la dirección del PC, los juegos, cuentas ni ningún identificador que una dos envíos. Solo se guarda el día, no la hora.
- Sirve para mejorar los ajustes recomendados de cada modelo. Cada semana se publica un resumen con solo medias por modelo y ajuste (grupos de 3 partidas o más) en la rama [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md). El código del receptor está en [`stats-server/`](stats-server/README.md). Si desmarcas la casilla, se deja de enviar y se borra lo que estuviera pendiente.

---

## Informar de un aparato o de un fallo

En la app, abre **Ajustes → Otros → Informe para GitHub** y elige *Informe de dispositivo* o *Informe de fallo*. Ves el texto completo antes de enviarlo y nunca lleva IPs, nombres de equipo, claves ni identificadores. También puedes abrir un informe en [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose).

---

## Créditos
- Moonlight: Cameron Gutman y colaboradores.
- Artemis: ClassicOldSong.
- DerFlacco: RFI y claves MediaTek, LFR y afinidad de CPU.

Licencia GPLv3, igual que Moonlight.
