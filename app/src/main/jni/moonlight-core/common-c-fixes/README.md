# Arreglos de moonlight-common-c que Artemis aún no tiene

`moonlight-common-c` es un submódulo y apunta a la copia de Artemis (`c999436`, 1-9-2025), que no
recoge los arreglos posteriores de Moonlight. Estos tres ficheros son los suyos con solo los arreglos
de la tabla, y `Android.mk` los compila en lugar de los del submódulo.

| Commit de moonlight-stream/moonlight-common-c | Fecha | Autor | Qué arregla |
|---|---|---|---|
| `d85371c` | 8-9-2026 | Cameron Gutman | Avisa al PC del fotograma que de verdad se perdió cuando falta un bloque FEC entero |
| `be43885` | 8-9-2026 | Cameron Gutman | Pide un fotograma completo nuevo si el que se perdió a medias era uno completo (IDR) |
| `62e0663` | 8-9-2026 | Cameron Gutman | Sin RFI, unos paquetes desordenados ya no congelan la imagen 120 fotogramas |
| `ae6633e` | 12-11-2026 | Cameron Gutman | No espera a la vez un IDR y un fotograma con referencias invalidadas |
| `0b4a44d` (solo la línea del vídeo) | 12-11-2026 | Cameron Gutman | La cuenta de fotogramas descartados empieza de cero en cada partida |
| `41cedb8` | 24-10-2026 | Chris | Un paquete ajeno que parece un aviso de cierre ya no corta la partida |
| `e80a786` | 2-11-2026 | fidoboy | Hace caso al aviso de cierre del PC aunque llegue con la cabecera corta |
| `20c05ed` | 25-11-2025 | Cameron Gutman | Leer el tiempo de ida y vuelta para las estadísticas ya no espera al envío de órdenes al PC |
| `632b66f` | 14-12-2026 | Kainan Zhu | Si el PC manda paquetes más pequeños de lo pedido, los que se recuperan tras una pérdida ya no meten ceros en mitad del fotograma |

**Al cambiar el submódulo de versión:** si ya trae estos commits, borrar esta carpeta y devolver las
tres rutas de `Android.mk` a `moonlight-common-c/src/`. Si no, rehacer las copias desde la nueva versión.
