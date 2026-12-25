# Arreglos de moonlight-common-c que Artemis aún no tiene

`moonlight-common-c` es un submódulo y apunta a la copia de Artemis (`c999436`, 1-9-2025), que no
recoge los arreglos posteriores de Moonlight. Estos dos ficheros son los suyos con solo los arreglos
de la tabla, y `Android.mk` los compila en lugar de los del submódulo.

| Commit de moonlight-stream/moonlight-common-c | Fecha | Qué arregla |
|---|---|---|
| `d85371c` | 8-9-2026 | Avisa al PC del fotograma que de verdad se perdió cuando falta un bloque FEC entero |
| `be43885` | 8-9-2026 | Pide un fotograma completo nuevo si el que se perdió a medias era uno completo (IDR) |
| `62e0663` | 8-9-2026 | Sin RFI, unos paquetes desordenados ya no congelan la imagen 120 fotogramas |
| `ae6633e` | 12-11-2026 | No espera a la vez un IDR y un fotograma con referencias invalidadas |
| `0b4a44d` (solo la línea del vídeo) | 12-11-2026 | La cuenta de fotogramas descartados empieza de cero en cada partida |

Autor de todos: Cameron Gutman.

**Al cambiar el submódulo de versión:** si ya trae estos commits, borrar esta carpeta y devolver las
dos rutas de `Android.mk` a `moonlight-common-c/src/`. Si no, rehacer las copias desde la nueva versión.
