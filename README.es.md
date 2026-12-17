# Diana

**Español** · [English](README.md)

Diana es una versión de Moonlight para Android centrada en dos cosas: **la menor latencia posible** y **venir ya ajustada para tu aparato**. Está probada en móviles MediaTek Dimensity, Android TV, Google TV y Fire TV, con **Apollo** en el PC.

Linaje: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → Artemide → **Diana**. Se instala aparte (paquete `com.limelight.diana`), así que convive con Moonlight o Artemis.

---

## Instalar

- **TV, Google TV o Fire TV:** instala **Downloader**, permítele instalar apps y escribe el código **8141310**. Siempre baja la última versión para TV (`diana-tv.apk`, vale también para sistemas de 32 bits como el Fire TV 4K Max).
- **Si vienes de `com.limelight.noirdebug`:** Diana ha cambiado su paquete a `com.limelight.diana`, así que se instala como app nueva. El botón de actualizar lo hace solo y se trae tus PCs emparejados y tus ajustes; después desinstala la antigua. Las versiones muy viejas no pueden pasarlos: vuelve a emparejar, o usa antes *Ajustes → Otros → Exportar/Importar ajustes*.
- **Móvil:** descarga `diana-movil.apk` desde [Releases](https://github.com/elestopa/moonlight-android/releases/latest).
- **Actualizar:** Diana avisa cuando hay versión nueva y se actualiza desde la propia app (botón **Actualizar**), sin perder ajustes ni emparejamiento. Si vienes de una Diana antigua firmada con otra clave, desinstálala una vez y vuelve a emparejar.

---

## Lo que debes saber

- **Usa la pantalla virtual de Apollo.** El PC genera justo la resolución y los fps de cada aparato. Pulsa *Quit* antes de cambiar de aparato y no cambies la resolución con un juego abierto.
- **Ajustes recomendados.** La primera vez, Diana detecta el aparato y muestra en una ventana los ajustes que pone (resolución, códec, bitrate, ritmo de fotogramas). Lo que cambies a mano se respeta.
- **Ritmo de fotogramas:** *Preferir la menor latencia posible* en la mayoría de aparatos. *Equilibrado* solo en TVs Realtek como la TCL, donde va mejor con la sincronización con la pantalla.
- **Las estadísticas en pantalla añaden unos 17 ms.** Úsalas para medir y desactívalas para jugar.
- **Fuera de casa se usa tu bitrate normal, sin límite.** Si quieres limitarlo, pon un valor en *Bitrate de vídeo fuera de casa*.
- **Encender el PC desde fuera:** lo fiable es *Ajustes → Encender por Internet: URL de ayuda*, que pide a un aparato siempre encendido en casa (Home Assistant, router, Raspberry Pi) que lo encienda. Ejemplo para Home Assistant: un webhook `diana-encender` que llame a `wake_on_lan.send_magic_packet` con `{{ trigger.json.mac }}`. Reenviar un puerto UDP en el router también puede valer, pero muchos routers olvidan el PC apagado a los pocos minutos.
- **Desactiva Miracast / "duplicar pantalla" en la TV** si no lo usas: con él activo puede haber tirones. Si está funcionando, Diana avisa y te lleva a *Forzar detención*.
- **Estadísticas anónimas: voluntarias y desmarcadas por defecto.** Si marcas la casilla, se envían modelo, chip, versiones, ajustes y medidas de cada partida, y como mucho un aviso al día de que Diana se ha usado (versión y tipo de aparato) para contar instalaciones activas. Nunca la IP, el PC, los juegos ni nada que una dos envíos. Se desactiva en *Ajustes → Otros*. Resumen público en la rama [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) y código del receptor en [`stats-server/`](stats-server/README.md).

---

## Medido

| Aparato | Antes | Con Diana |
|---|---|---|
| Fire TV 4K Max | ~105 ms | ~60 ms (menor latencia) |
| TV TCL (Realtek) | ~77 ms | ~54 ms (Equilibrado + sincronización) |
| Móvil Dimensity | ~19 ms | ~8 ms |

---

## Atajos

**Mando**
- **L1 + R1 + Select + Start:** desconectar (el juego sigue abierto en el PC).
- **Select + Start:** botón Guía (Xbox/PS) si tu mando no lo tiene.
- **Mantener Start 1 s:** mando como ratón, si activas *Usar el mando como ratón*.
- *Próxima versión:* **L1 + Select + Start** abre un menú de accesos directos (estadísticas, teclado, ratón, menú completo, ayuda, desconectar, cerrar el juego) y **R1 + Select + Start** muestra u oculta las estadísticas. El PC no recibe estas combinaciones. Se desactivan en Ajustes del mando.

**Teclado**
- **Ctrl + Alt + Mayús + Q:** desconectar.
- **Ctrl + Alt + Mayús + Z:** soltar o volver a capturar el ratón.
- **Ctrl + Alt + Mayús + C:** mostrar u ocultar el cursor.
- *Próxima versión:* **Ctrl + Alt + Mayús + S:** estadísticas, como en Moonlight para PC.

**Pantalla táctil**
- 2 dedos: clic derecho. 3 dedos: teclado del sistema. 4 dedos: teclado completo en pantalla.

En la próxima versión, *Ajustes → Ayuda: atajos y ajustes* los reúne todos, con una línea por cada ajuste importante.

---

## Novedades

**Ya disponibles**
- Ajustes automáticos por aparato con ventana de ajustes recomendados.
- Diana aprende de tus partidas y te sugiere el ritmo de fotogramas más rápido.
- Bitrate fuera de casa sin límite: el mismo que en casa, salvo que pongas uno.
- Actualización desde la propia app, pensada para el mando de la TV.
- Menos tirones en TVs Realtek y prueba visual de rango completo.

**En la próxima versión** (en pruebas)
- Menú de accesos directos con el mando y pantalla de ayuda con todos los atajos.
- Reconexión automática tras un corte breve de red, sin volver al menú.
- El acceso directo del inicio de la TV espera al PC ("Esperando al PC…") en vez de quedarse en blanco.
- Estadísticas en una sola línea y más ligeras.
- Sonido 5.1 automático si la tele o la barra lo admiten; si no, estéreo.
- Canal de actualizaciones *Estable* o *Pruebas*, con las novedades en el aviso.
- En TV, el elemento seleccionado se marca con un aura violeta, más fácil de ver.

Todo el detalle en la [lista de cambios](CHANGELOG.es.md).

---

## Fallos o aparatos nuevos

*Ajustes → Otros → Enviar un informe* prepara un informe sin datos privados y lo pasa al móvil con un QR, o ábrelo en [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose). Si solo quieres contar qué tal te va, usa [Discussions → Works on my device](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).

## Créditos

Moonlight (Cameron Gutman y colaboradores), Artemis (ClassicOldSong) y Artemide (DerFlacco: RFI y claves MediaTek, LFR y afinidad de CPU). Licencia GPLv3, igual que Moonlight.
