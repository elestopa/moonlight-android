# Diana: Moonlight para móviles MediaTek, Android TV, Fire TV y juego por Internet

**Español** · [English](README.md)

Diana es mi versión de Moonlight para Android. La app está en español e inglés. La uso con **Apollo** en el PC y la ajusto con pruebas reales en:

- **Móvil:** Poco X6 Pro (MediaTek Dimensity 8300, pantalla de 120 Hz)
- **TV:** TCL "Smart TV Pro" G10 (Realtek RTD2875P, Android 14)
- **Stick:** Fire TV Stick 4K Max de 2021 (MediaTek MT8696, Fire OS 7)

Se instala como **Diana** (paquete `com.limelight.noirdebug`), así que puede convivir con Moonlight o Artemis.

Viene de [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → DerFlacco → **Diana**.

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

`diana-tv.apk` lleva las versiones de 32 y de 64 bits. Se instala en cualquier TV, incluso en las que tienen el sistema en 32 bits (como el Fire TV 4K Max), y usa 64 bits cuando el aparato lo permite.

### En el móvil
Descarga `diana-movil.apk` (solo arm64) desde **Releases** o con el enlace directo:
https://github.com/elestopa/moonlight-android/releases/latest/download/diana-movil.apk

### Actualizar
- Al abrirse (como mucho cada 6 horas), Diana mira si hay una versión nueva y te ofrece el APK que le toca a tu aparato. Nunca se instala sola.
- Todas las versiones se firman con la misma clave y se instalan encima conservando ajustes y emparejamiento.
- **Si vienes de una Diana antigua firmada con otra clave**, Android dirá "la app no se ha instalado". Desinstálala primero y vuelve a emparejar con el PC.

---

## Viene configurada para tu aparato

**No hace falta tocar nada para empezar.** Al instalarla, Diana detecta el aparato (modelo, procesador, decodificador y si es TV o móvil) y aplica la configuración que mejor ha ido en pruebas reales. Si no reconoce el aparato, usa **valores seguros** (1080p60, códec automático, 20 Mbps) que funcionan casi en cualquier sitio.

Todo sigue siendo tuyo: lo que cambies a mano se respeta siempre y Diana no lo vuelve a tocar. Más abajo tienes qué ajustes conviene probar para bajar la latencia o ganar rendimiento.

| Aparato | Resolución | Códec | Bitrate | Otros |
|---|---|---|---|---|
| Móvil MediaTek Dimensity (p. ej. Poco X6 Pro) | Nativa sin la zona de la cámara (2592x1220 en el Poco) | AV1 si el chip lo decodifica, si no HEVC | Automático según resolución (~47 Mbps a 2592x1220@120) | Hasta 120 fps si la pantalla y el decodificador pueden, Latencia ultrabaja activada, claves Codec2 de MediaTek y ADPF |
| Fire TV 4K Max, 4K, 4K Plus | 1080p60 | HEVC | 20 Mbps | Nunca AV1 salvo que lo fuerces |
| Fire TV Stick Lite, 3.ª gen., 4K de 2018 | 1080p60 | HEVC | 15 Mbps | |
| TV o box con chip Realtek o MediaTek (TCL, Philips, Sony, Hisense…) | 1080p60 | HEVC | 20 Mbps | |
| Otras TVs y boxes (no reconocidas) | 1080p60 | Automático | 20 Mbps | Valores seguros |
| Otros móviles y tablets | 1080p60 (720p si la pantalla es menor) | Automático | Automático | |

En todos: ritmo de fotogramas **Equilibrado** y, por Internet, un límite automático que empieza en **20 Mbps** y se ajusta solo para cada PC.
La *Latencia ultrabaja* solo viene activada en móviles Dimensity, que es donde se midió la mejora. En TVs no se ha probado y en Android 10 o anterior no cambia nada; si tu dispositivo no la aprovecha, la opción aparece desactivada.
El bitrate se recalcula cada vez que cambias la resolución o los fps. Si lo mueves a mano, ya no se toca.

Lo que medí jugando a Avatar: Frontiers of Pandora a 1080p60 (tiempo de decodificación por fotograma, menos es mejor):

| | HEVC | H.264 | AV1 |
|---|---|---|---|
| Fire TV 4K Max | 6,0 ms | 6,0 ms | 23,7 ms |
| TCL G10 | 7,8–8,0 ms | 14,3 ms | 8,7 ms |
| Poco X6 Pro (2592x1220@120, con ULL) | 5,3 ms | | 6–7 ms (117–118 fps) |

### Ajustes que puedes tocar para ir más fino

Son opcionales. Cambia uno cada vez y mira las estadísticas (*Estadísticas durante la transmisión*) para ver si mejora.

| Quieres… | Prueba | A cambio |
|---|---|---|
| Menos latencia | *Ritmo de fotogramas* → mínima latencia | Algún tirón más |
| Menos latencia en móviles Snapdragon o Exynos | *Latencia ultrabaja del decodificador* | Si ves artefactos, desactívala |
| Imagen más fluida | Sube los fps (120 en pantallas rápidas) | Más trabajo para el PC y la red |
| Menos tirones en Wi-Fi | Baja el bitrate un 20–30 % | Algo menos de nitidez |
| Que el decodificador vaya más rápido | Cambia de códec: HEVC suele ser el más rápido en TV, AV1 en Dimensity | Si la decodificación pasa de ~10 ms a 60 fps, ese códec no le va |
| TV MediaTek a mitad de fps | *Modo juego del decodificador MediaTek (TV)* | Un fotograma más de retraso |
| Distintos ajustes en casa y fuera | Crea dos perfiles y asígnalos en *Perfil automático* (pulsación larga sobre el PC) | Nada |

---

## Configurar el PC (Apollo)

- **Usa la pantalla virtual de Apollo.** El PC genera justo la resolución y los fps de cada aparato, en vez de reescalar el monitor, y el ritmo de fotogramas mejora.
- **No cambies la resolución de la pantalla virtual con un juego abierto.** A mí me dio un pantallazo azul con Avatar. Diana ahora avisa si vas a reanudar un juego con otra resolución o fps y te deja seguir con la anterior. Para usar la nueva, cierra el juego y ábrelo otra vez.
- **Pulsa "Quit" (cerrar sesión) antes de cambiar de aparato.** Si no, el siguiente puede heredar la pantalla virtual del anterior, con otra resolución.
- **Limita los fps del juego a los del stream** en juegos que exprimen la GPU: deja margen al codificador y evita tirones.
- Deja `max_bitrate` de Apollo en 0. Es un límite global que también afecta en casa; el límite para Internet ya lo pone Diana.

### Opcional: jugar fuera de casa
Diana funciona en casa sin configurar nada de esto. Solo si quieres jugar desde fuera:
- **Lo más fácil: Tailscale o ZeroTier** en el PC y en el móvil. No hay que abrir puertos y funciona aunque tu operador use CGNAT (IP pública compartida), donde abrir puertos no sirve.
- **Sin VPN:** abre en el router TCP 47984, 47989 y 48010, y UDP 47998–48000. O activa UPnP en Apollo si tu router lo admite.
- **Si tu IP cambia**, un DDNS (DuckDNS, No-IP…) hace que Diana encuentre el PC igualmente. Añade el PC con ese nombre. Si el nombre tiene IPv4 e IPv6, funciona, pero usa paquetes algo más pequeños.
- Fuera de casa el bitrate se limita solo: empieza en 20 Mbps (10 con datos móviles, donde nunca pasa de 20), sube poco a poco si las partidas van limpias y baja si hay avisos de "conexión lenta". Si prefieres un valor fijo, ponlo en *Bitrate de vídeo fuera de casa*.

### Opcional: encender el PC desde fuera (Wake-on-LAN por Internet)
Diana siempre manda el "paquete mágico" a todas las direcciones que conoce del PC, también a la de Internet, por los puertos UDP 9 y 47009. Desde casa funciona sin más. Para que funcione desde fuera hace falta que tu router lo deje pasar:

1. En la BIOS y en Windows (Administrador de dispositivos → tarjeta de red → *Administración de energía* y *Opciones avanzadas*), activa *Wake on LAN* / *Activar con Magic Packet*. Mejor por cable.
2. En el router, reenvía un puerto **UDP** (por ejemplo, el 9) a la IP del PC. Muchos routers olvidan la dirección de un PC apagado al rato; si te pasa, reserva su IP por DHCP y, si el router lo permite, fija su MAC (ARP estático) o reenvía a la dirección de difusión de tu red (p. ej. 192.168.1.255).
3. En Diana, en *Ajustes → Otros*, pon en *Encender por Internet: dirección* tu DDNS o IP pública, y en *puerto UDP* el que reenviaste si no es 9 ni 47009.
4. Con el PC apagado, mantén pulsado el PC en Diana → *Enviar petición Wake-On-LAN*.

Si tu router o tu operador no lo permiten (CGNAT, por ejemplo), otra opción es la función de encendido remoto del propio router o un aparato que esté siempre encendido en casa (Raspberry Pi, Home Assistant).

---

## Consejos para que vaya fino

- **TV por cable de red** siempre que puedas. Si es Wi-Fi, usa la banda de 5 GHz y el router cerca.
- **Desactiva Miracast / "duplicar pantalla" / Wi-Fi Direct en la TV** si no lo usas. En la TCL cortaba el Wi-Fi cada 1,2 s: con él apagado pasé de 51 a 59 fps. Diana avisa al empezar si lo detecta.
- **Activa el modo juego de la TV** (o ALLM). Diana lo pide sola en Android 11+, pero algunas teles lo tienen que tener permitido en sus ajustes de imagen.
- **No fuerces AV1 en un Fire TV**: allí decodifica cuatro veces más lento que HEVC.
- **Activa "Estadísticas durante la transmisión"** en los ajustes para ver los fps reales y el tiempo de decodificación. Si la decodificación pasa de unos 10 ms a 60 fps, baja el bitrate o cambia de códec.
- **En el móvil**, quita el ahorro de batería y usa el modo juego del sistema si lo tiene. Con Wi-Fi 6 y a 120 fps, el Poco va mejor cerca del router.
- **Si una TV MediaTek (TCL, Philips, Sony, Hisense) va a la mitad de fps**, prueba la opción *Modo juego del decodificador MediaTek (TV)*. Viene apagada porque añade un fotograma de retraso.
- **Si la imagen se congela pero el sonido sigue**, espera un segundo: Diana reinicia sola el decodificador cuando se atasca (pasaba con HEVC en la TCL).

### Copia de seguridad de los ajustes
En *Ajustes → Otros → Exportar ajustes* se guarda un archivo con todos los ajustes, perfiles, controles en pantalla y teclas. Con *Importar ajustes* lo cargas en otro aparato o tras reinstalar. Los PCs emparejados no van en el archivo: emparejar de nuevo tarda unos segundos. En TVs sin selector de archivos (como Fire TV), el archivo se guarda en la carpeta de la app y la ruta aparece en pantalla.

---

## Qué cambia respecto a Moonlight y DerFlacco

### Móviles MediaTek / Dimensity
- "Latencia ultrabaja" (Ultra Low Latency) activada por defecto en móviles Dimensity. En el Poco con AV1 la decodificación bajó de 11,9 a 7,0 ms y los tirones del 27 % al 2 %.
- Ritmo de fotogramas "Equilibrado" por defecto y la opción de ritmo, por fin, se respeta (antes se sobrescribía). Equilibrado dio 117 fps con 1–2 % de tirones frente a 106–110 fps con 7–13 % en "mínima latencia". "Tight Vsync" ahora sí funciona.
- ADPF arreglado: informa del tiempo real de decodificación de cada fotograma. Modo de rendimiento sostenido en Android 7+ (en 12+ solo si no hay ADPF).
- Claves de MediaTek Codec2 corregidas, y el log (`VendorParams`) dice cuáles acepta de verdad cada decodificador.
- El contador de fps del panel es correcto con LFR.

### Android TV, Google TV y Fire TV
- Detección del aparato (`DeviceClass`): TV o box, modelo de Fire TV (AFTMM, AFTKA, AFTKM, AFTKRT…), chip y gama baja (2 GB de RAM o menos). Con eso se eligen los valores de la tabla de arriba.
- Bitrate por defecto en Fire TV limitado a 35 Mbps, el máximo HEVC según Amazon (15 Mbps en los de gama baja). A mano puedes subirlo.
- Vigilante del decodificador: si deja de sacar imagen 1,5 s con la entrada llena, se reinicia solo y pide un fotograma completo.
- Realtek: no se le envía `vdec-lowlatency`, que es una clave de MediaTek/Amazon.
- Aviso de Miracast al empezar a jugar, con acceso a los ajustes y "No volver a mostrar".
- ALLM / modo juego HDMI pedido en Android 11+, con registro de si la TV lo admite.

### Juego por Internet
- STUN arreglado: Moonlight solo buscaba la IP pública con una VPN activa, así que fuera de casa no encontraba el PC.
- Opción *Bitrate de vídeo fuera de casa*, para Internet, VPN y datos móviles. En automático empieza en 20 Mbps (10 con datos móviles) y aprende de cada partida por Internet con cada PC.
- Perfil automático por PC: uno para casa y otro para fuera, que se aplica solo al conectar.
- Wake-on-LAN con dirección y puerto opcionales para encender el PC por Internet.
- Mejor detección de local o remoto: con Tailscale o ZeroTier en casa, el PC de la LAN ya no cuenta como remoto.
- Paquetes de 1184 bytes con IPv6 o una VPN que lo permita, unos 15 % menos paquetes por fotograma.

### Compilación
- GitHub Actions compila el APK en cada cambio y publica las versiones de la rama principal en *Releases* (guarda las 3 últimas).

---

## Créditos
- Moonlight: Cameron Gutman y colaboradores.
- Artemis: ClassicOldSong.
- DerFlacco: RFI y claves MediaTek, LFR y afinidad de CPU.

Licencia GPLv3, igual que Moonlight.
