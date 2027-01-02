# Estadísticas anónimas de Lunimbo

Resumen de los últimos 90 días, generado el 2027-01-02: 492 partidas de 23 modelos. Solo se publican grupos con 3 partidas o más. Así se recogen: [stats-server/README.md](https://github.com/elestopa/moonlight-android/blob/moonlight-noir/stats-server/README.md).

No se cuentan 277 partidas de aparatos de pruebas.

## Instalaciones activas

Solo instalaciones con la casilla de estadísticas marcada, sin aparatos de pruebas. Una instalación cuenta una vez por semana o por mes aunque se use cada día.

| Semana (lunes) | Instalaciones activas | Días de uso |
|---|---|---|
| 2026-12-28 | 28 | 56 |
| 2026-12-21 | 21 | 40 |
| 2026-12-14 | 4 | 6 |

| Mes | Instalaciones activas |
|---|---|
| 2027-01 | 15 |
| 2026-12 | 37 |

Última semana completa, por versión:

| Versión | Tipo | Instalaciones |
|---|---|---|
| diana-475 | móvil | 1 |
| diana-475 | tablet | 3 |
| diana-475 | TV | 1 |
| diana-434 | móvil | 0 |
| diana-353 | tablet | 0 |
| diana-300 | tablet | 0 |
| diana-263 | Fire TV | 0 |
| diana-263 | móvil | 3 |
| diana-263 | tablet | 2 |
| diana-263 | TV | 1 |
| diana-241 | móvil | 1 |
| diana-241 | tablet | 0 |
| diana-219 | TV | 1 |
| diana-217 | Fire TV | 1 |
| diana-206 | TV | 1 |
| diana-199 | móvil | 1 |
| diana-193 | tablet | 0 |
| diana-175 | móvil | 1 |
| diana-175 | TV | 1 |
| diana-163 | tablet | 2 |
| diana-163 | TV | 1 |

## Mejor ritmo de fotogramas por aparato

| Modelo | Chip | Tipo | Vídeo | Códec | Red | Mejor ritmo | Latencia | FPS mostrados | Perdidos |
|---|---|---|---|---|---|---|---|---|---|
| 24095PCADG | Mediatek MT6878 | móvil | 2712x1220@60 | HEVC | datos | Menor latencia posible | 11 ms | 49.9 | 1.46 % |
| 24095PCADG | Mediatek MT6878 | móvil | 2712x1220@60 | HEVC | wifi | Menor latencia posible | 10 ms | 27.0 | 0.32 % |
| 24095PCADG | Mediatek MT6878 | móvil | 2712x1220@120 | HEVC | datos | Menor latencia posible | 11 ms | 44.6 | 0.99 % |
| 24095PCADG | Mediatek MT6878 | móvil | 2712x1220@120 | HEVC | wifi | Menor latencia posible | 11 ms | 48.2 | 0.52 % |
| Formuler Z11 Pro MAX | stark / PymPatricles | TV | 3840x2160@60 | HEVC | cable | Menor latencia posible | 88 ms | 49.2 | 0.01 % |
| SM-X730 | Mediatek MT6991 | tablet | 2560x1600@120 | AV1 HDR | wifi | Menor latencia posible | 8 ms | 110.6 | 0.16 % |
| TB132FU | Mediatek MT8797Z/CNZA | tablet | 1920x1080@120 | HEVC | wifi | Menor latencia posible | 6 ms | 118.3 | 0.00 % |

## Todos los grupos

| Modelo | Vídeo | Códec | Red | Ritmo | Partidas | Latencia | FPS del PC | FPS mostrados | Perdidos |
|---|---|---|---|---|---|---|---|---|---|
| 24095PCADG | 2712x1220@60 | HEVC | datos | Menor latencia posible | 4 | 11 ms | - | 49.9 | 1.46 % |
| 24095PCADG | 2712x1220@60 | HEVC | wifi | Menor latencia posible | 9 | 10 ms | - | 27.0 | 0.32 % |
| 24095PCADG | 2712x1220@120 | HEVC | datos | Menor latencia posible | 3 | 11 ms | - | 44.6 | 0.99 % |
| 24095PCADG | 2712x1220@120 | HEVC | wifi | Menor latencia posible | 5 | 11 ms | - | 48.2 | 0.52 % |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | cable | Menor latencia posible | 3 | 88 ms | 54.7 | 49.2 | 0.01 % |
| SM-X730 | 2560x1600@120 | AV1 HDR | wifi | Menor latencia posible | 19 | 8 ms | 110.6 | 110.6 | 0.16 % |
| TB132FU | 1920x1080@120 | HEVC | wifi | Menor latencia posible | 3 | 6 ms | 118.4 | 118.3 | 0.00 % |
| TB132FU | 1920x1080@120 | HEVC | wifi | Warp | 3 | 7 ms | 101.5 | 101.5 | 0.00 % |

## Aviso de 60 fps (90 fps o más)

Pico = percentil 90 de los fps por segundo mientras llega vídeo. «Bajo umbral» = partidas con mostrados/recibidos ≤ 0,80 (el aviso salta con la mediana).

| Modelo | Vídeo | Códec | Ritmo | Partidas | Decod. | FPS del PC (pico) | Mostrados (pico) | Hz mín. | Mostrados/recibidos | Bajo umbral |
|---|---|---|---|---|---|---|---|---|---|---|
| SM-X730 | 2560x1600@120 | AV1 HDR | Menor latencia posible | 19 | 5.9 ms | 110.6 (119) | 110.6 (120) | 120 | 1.00 | 0 |
| TB132FU | 1920x1080@120 | HEVC | Menor latencia posible | 3 | 5.0 ms | 118.4 (120) | 118.3 (120) | 120 | 1.00 | 0 |
| TB132FU | 1920x1080@120 | HEVC | Warp | 3 | 5.3 ms | 101.5 (130) | 101.5 (130) | 120 | 1.00 | 0 |

## Con las estadísticas en pantalla (suman algo de latencia)

| Modelo | Vídeo | Códec | Red | Ritmo | Partidas | Latencia | FPS del PC | FPS mostrados | Perdidos |
|---|---|---|---|---|---|---|---|---|---|
| 2311DRK48G | 2560x1440@120 | AV1 HDR | datos | Equilibrado | 3 | 28 ms | 101.3 | 73.6 | 0.14 % |
| 2311DRK48G | 2560x1440@120 | AV1 HDR | wifi | Equilibrado | 8 | 19 ms | 100.0 | 97.8 | 1.59 % |
| 2311DRK48G | 2560x1440@120 | HEVC HDR | wifi | Equilibrado | 3 | 18 ms | 85.9 | 83.5 | 4.44 % |
| 2311DRK48G | 2592x1220@120 | AV1 | wifi | Menor latencia posible | 6 | 9 ms | 65.2 | 62.2 | 5.89 % |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | wifi | Menor latencia posible | 5 | 10 ms | 59.5 | 54.1 | 0.10 % |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | wifi | Warp 2 | 3 | 12 ms | 111.3 | 94.5 | 0.25 % |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | wifi | Equilibrado | 7 | 15 ms | 70.0 | 69.5 | 0.33 % |
| 2311DRK48G | 2592x1220@120 | HEVC HDR | wifi | Menor latencia posible | 3 | 10 ms | 73.3 | 68.0 | 0.02 % |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | datos | Equilibrado | 5 | 22 ms | 95.3 | 94.9 | 1.15 % |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | wifi | Menor latencia posible | 12 | 14 ms | 69.3 | 60.5 | 0.19 % |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | wifi | Equilibrado | 43 | 27 ms | 96.4 | 91.1 | 2.46 % |
| 24095PCADG | 2582x1220@120 | HEVC | wifi | Menor latencia posible | 3 | 10 ms | 49.7 | 49.7 | 3.06 % |
| 24095PCADG | 2712x1220@120 | HEVC | wifi | Menor latencia posible | 10 | 11 ms | 50.4 | 50.3 | 0.12 % |
| AFTDCT31 | 1920x1080@60 | HEVC HDR | wifi | Menor latencia posible | 3 | 40 ms | 60.0 | 56.1 | 0.01 % |
| AFTKRT | 1920x1080@60 | AV1 HDR | wifi | Equilibrado | 3 | 99 ms | 40.6 | 40.5 | 0.00 % |
| AFTKRT | 1920x1080@60 | HEVC | cable | Menor latencia posible | 3 | 61 ms | 58.6 | 58.4 | 0.60 % |
| AFTKRT | 1920x1080@60 | HEVC | wifi | Menor latencia posible | 8 | 89 ms | 25.8 | 25.8 | 0.00 % |
| AFTKRT | 3840x2160@60 | AV1 | wifi | Equilibrado | 3 | 109 ms | 58.3 | 55.8 | 0.09 % |
| AFTKRT | 3840x2160@60 | HEVC | cable | Menor latencia posible | 16 | 71 ms | 55.2 | 55.2 | 0.58 % |
| AYN Thor | 1920x1080@60 | HEVC | wifi | Menor latencia posible | 4 | 5 ms | 47.6 | 47.6 | 0.47 % |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | cable | Menor latencia posible | 3 | 85 ms | 56.2 | 53.2 | 0.32 % |
| MiTV-MOEU1 | 3840x2160@60 | HEVC HDR | wifi | Menor latencia posible | 3 | 4 ms | 40.2 | 40.3 | 0.01 % |
| RMX3636 | 1504x848@60 | HEVC | datos | Menor latencia posible | 3 | 16 ms | 51.1 | 51.1 | 0.61 % |
| RMX3636 | 1920x1080@60 | HEVC | wifi | Menor latencia posible | 4 | 20 ms | 48.6 | 48.2 | 8.12 % |
| SM-X610 | 2560x1600@30 | HEVC | wifi | Menor latencia posible | 12 | 24 ms | 18.7 | 18.7 | 4.09 % |
| SM-X610 | 2560x1600@90 | HEVC | wifi | Menor latencia posible | 25 | 17 ms | 47.5 | 47.3 | 0.11 % |
| SM-X730 | 2560x1600@120 | AV1 HDR | wifi | Menor latencia posible | 4 | 7 ms | 77.1 | 77.2 | 0.02 % |
| Smart TV | 1920x1080@60 | H&#46;264 | wifi | Equilibrado | 7 | 22 ms | 38.2 | 12.9 | 0.00 % |
| Smart TV | 1920x1080@60 | H&#46;264 | wifi | Warp | 3 | 46 ms | 81.0 | 56.7 | 0.00 % |
| Smart TV | 2560x1440@60 | HEVC | wifi | Equilibrado | 15 | 23 ms | 44.5 | 1.5 | 0.01 % |
| Smart TV Pro | 2560x1440@60 | HEVC | cable | Equilibrado | 11 | 32 ms | 24.4 | 22.3 | 0.01 % |
| TB132FU | 1920x1080@120 | HEVC | wifi | Menor latencia posible | 13 | 7 ms | 100.9 | 100.7 | 0.00 % |
| TB132FU | 1920x1080@120 | HEVC | wifi | Warp | 7 | 7 ms | 134.9 | 131.5 | 0.84 % |
| TB132FU | 1920x1080@120 | HEVC HDR | wifi | Menor latencia posible | 3 | 7 ms | 103.9 | 103.8 | 0.00 % |
| TB331FC | 1728x1080@90 | HEVC | wifi | Menor latencia posible | 9 | 13 ms | 60.3 | 60.1 | 0.01 % |
| TB336FU | 1920x1200@90 | HEVC | wifi | Menor latencia posible | 23 | 12 ms | 54.0 | 53.9 | 0.00 % |
| TB373FU | 1920x1080@60 | HEVC | wifi | Menor latencia posible | 6 | 11 ms | 47.1 | 47.0 | 0.71 % |
| moto e15 | 1528x720@90 | HEVC | otra | Menor latencia posible | 16 | 12 ms | 87.9 | 87.5 | 0.72 % |
| moto e15 | 1528x720@90 | HEVC | wifi | Warp | 3 | 10 ms | 103.2 | 97.5 | 2.42 % |
| moto e15 | 1528x720@90 | HEVC | wifi | Menor latencia posible | 52 | 12 ms | 83.9 | 83.1 | 1.73 % |
| p291 | 1920x1080@60 | H&#46;264 | wifi | Menor latencia posible | 3 | 97 ms | 58.3 | 47.6 | 0.15 % |

## Por versión

| Modelo | Vídeo | Códec | Ritmo | Estad. en pantalla | Versión | Partidas | Latencia | FPS del PC | FPS mostrados | Perdidos | Parones cada 10 min | Con pérdida | Ya del PC | Red |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 2311DRK48G | 2560x1440@120 | AV1 HDR | Equilibrado | sí | 263 | 11 | 21 ms | 100.4 | 91.2 | 1.19 % | - | - % | - % | - ms |
| 2311DRK48G | 2560x1440@120 | HEVC HDR | Equilibrado | sí | 263 | 4 | 18 ms | 90.3 | 87.9 | 3.36 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 | Menor latencia posible | sí | 263 | 5 | 9 ms | 62.8 | 60.1 | 7.07 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Equilibrado | sí | 263 | 4 | 16 ms | 79.4 | 78.6 | 0.21 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Equilibrado | sí | 353 | 3 | 14 ms | 57.5 | 57.3 | 0.48 % | 4.2 | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Menor latencia posible | sí | 241 | 5 | 10 ms | 59.5 | 54.1 | 0.10 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Warp 2 | sí | 241 | 3 | 12 ms | 111.3 | 94.5 | 0.25 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | HEVC HDR | Menor latencia posible | sí | 241 | 3 | 10 ms | 73.3 | 68.0 | 0.02 % | - | - % | - % | - ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Equilibrado | sí | 263 | 40 | 26 ms | 93.2 | 88.4 | 2.76 % | - | - % | - % | - ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Equilibrado | sí | 537 | 8 | 32 ms | 111.8 | 106.9 | 0.17 % | 2.8 | 52 % | 9 % | 3 ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Menor latencia posible | sí | 241 | 10 | 14 ms | 67.7 | 59.0 | 0.21 % | - | - % | - % | - ms |
| 24095PCADG | 2582x1220@120 | HEVC | Menor latencia posible | sí | 475 | 3 | 10 ms | 49.7 | 49.7 | 3.06 % | 15.8 | 10 % | 10 % | 32 ms |
| 24095PCADG | 2712x1220@60 | HEVC | Menor latencia posible | no | 90 | 13 | 10 ms | - | 34.1 | 0.67 % | - | - % | - % | - ms |
| 24095PCADG | 2712x1220@120 | HEVC | Menor latencia posible | no | 90 | 8 | 11 ms | - | 46.9 | 0.70 % | - | - % | - % | - ms |
| 24095PCADG | 2712x1220@120 | HEVC | Menor latencia posible | sí | 537 | 10 | 11 ms | 50.4 | 50.3 | 0.12 % | 9.4 | 2 % | 7 % | 6 ms |
| AFTDCT31 | 1920x1080@60 | HEVC HDR | Menor latencia posible | sí | 537 | 3 | 40 ms | 60.0 | 56.1 | 0.01 % | 0.7 | 22 % | 11 % | 5 ms |
| AFTKRT | 1920x1080@60 | AV1 HDR | Equilibrado | sí | 537 | 3 | 99 ms | 40.6 | 40.5 | 0.00 % | 8.0 | 0 % | 67 % | 6 ms |
| AFTKRT | 1920x1080@60 | HEVC | Menor latencia posible | sí | 217 | 3 | 61 ms | 58.6 | 58.4 | 0.60 % | - | - % | - % | - ms |
| AFTKRT | 1920x1080@60 | HEVC | Menor latencia posible | sí | 537 | 8 | 89 ms | 25.8 | 25.8 | 0.00 % | 98.5 | 0 % | 33 % | 5 ms |
| AFTKRT | 3840x2160@60 | AV1 | Equilibrado | sí | 537 | 3 | 109 ms | 58.3 | 55.8 | 0.09 % | 2.0 | 100 % | 0 % | 6 ms |
| AFTKRT | 3840x2160@60 | HEVC | Menor latencia posible | sí | 241 | 6 | 70 ms | 58.4 | 58.3 | 0.78 % | - | - % | - % | - ms |
| AFTKRT | 3840x2160@60 | HEVC | Menor latencia posible | sí | 263 | 4 | 72 ms | 56.8 | 56.8 | 0.20 % | - | - % | - % | - ms |
| AFTKRT | 3840x2160@60 | HEVC | Menor latencia posible | sí | 537 | 6 | 72 ms | 51.0 | 51.1 | 0.65 % | 4.1 | 4 % | 65 % | 2 ms |
| AYN Thor | 1920x1080@60 | HEVC | Menor latencia posible | sí | 475 | 3 | 5 ms | 44.5 | 44.5 | 0.63 % | 74.7 | 23 % | 37 % | 6 ms |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | Menor latencia posible | no | 537 | 3 | 88 ms | 54.7 | 49.2 | 0.01 % | 4.6 | 33 % | 50 % | 1 ms |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | Menor latencia posible | sí | 537 | 3 | 85 ms | 56.2 | 53.2 | 0.32 % | 5.6 | 40 % | 40 % | 1 ms |
| MiTV-MOEU1 | 3840x2160@60 | HEVC HDR | Menor latencia posible | sí | 475 | 3 | 4 ms | 40.2 | 40.3 | 0.01 % | 1.9 | 25 % | 67 % | 3 ms |
| RMX3636 | 1504x848@60 | HEVC | Menor latencia posible | sí | 537 | 3 | 16 ms | 51.1 | 51.1 | 0.61 % | 73.9 | 20 % | 13 % | 44 ms |
| RMX3636 | 1920x1080@60 | HEVC | Menor latencia posible | sí | 537 | 4 | 20 ms | 48.6 | 48.2 | 8.12 % | 305.1 | 7 % | 2 % | 122 ms |
| SM-X610 | 2560x1600@30 | HEVC | Menor latencia posible | sí | 475 | 8 | 24 ms | 19.1 | 19.0 | 7.41 % | 1638.2 | 3 % | 57 % | 98 ms |
| SM-X610 | 2560x1600@30 | HEVC | Menor latencia posible | sí | 537 | 5 | 25 ms | 15.9 | 15.9 | 6.11 % | 1593.8 | 0 % | 67 % | 33 ms |
| SM-X610 | 2560x1600@90 | HEVC | Menor latencia posible | sí | 475 | 9 | 16 ms | 47.3 | 47.1 | 0.21 % | 20.5 | 67 % | 7 % | 4 ms |
| SM-X610 | 2560x1600@90 | HEVC | Menor latencia posible | sí | 537 | 16 | 18 ms | 47.6 | 47.5 | 0.05 % | 7.1 | 35 % | 9 % | 3 ms |
| SM-X730 | 2560x1600@120 | AV1 HDR | Menor latencia posible | no | 537 | 19 | 8 ms | 110.6 | 110.6 | 0.16 % | 1.1 | 24 % | 24 % | 11 ms |
| SM-X730 | 2560x1600@120 | AV1 HDR | Menor latencia posible | sí | 537 | 4 | 7 ms | 77.1 | 77.2 | 0.02 % | 7.1 | 20 % | 50 % | 8 ms |
| Smart TV | 1920x1080@60 | H&#46;264 | Equilibrado | sí | 175 | 6 | 18 ms | 42.4 | - | 0.00 % | - | - % | - % | - ms |
| Smart TV | 1920x1080@60 | H&#46;264 | Warp | sí | 537 | 3 | 46 ms | 81.0 | 56.7 | 0.00 % | 2.1 | 0 % | 21 % | 2 ms |
| Smart TV | 2560x1440@60 | HEVC | Equilibrado | sí | 163 | 6 | 31 ms | 30.9 | 1.5 | 0.03 % | - | - % | - % | - ms |
| Smart TV | 2560x1440@60 | HEVC | Equilibrado | sí | 175 | 9 | 17 ms | 53.6 | 1.6 | 0.00 % | - | - % | - % | - ms |
| Smart TV Pro | 2560x1440@60 | HEVC | Equilibrado | sí | 206 | 5 | 10 ms | 12.3 | - | 0.01 % | - | - % | - % | - ms |
| Smart TV Pro | 2560x1440@60 | HEVC | Equilibrado | sí | 217 | 4 | 50 ms | 34.0 | 9.5 | 0.00 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC | Menor latencia posible | sí | 163 | 11 | 7 ms | 98.7 | 98.4 | 0.00 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC | Warp | sí | 163 | 5 | 8 ms | 139.3 | 134.9 | 1.18 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC HDR | Menor latencia posible | sí | 163 | 3 | 7 ms | 103.9 | 103.8 | 0.00 % | - | - % | - % | - ms |
| TB331FC | 1728x1080@90 | HEVC | Menor latencia posible | sí | 263 | 3 | 13 ms | 56.1 | 55.9 | 0.02 % | - | - % | - % | - ms |
| TB331FC | 1728x1080@90 | HEVC | Menor latencia posible | sí | 475 | 3 | 14 ms | 58.3 | 58.2 | 0.00 % | 5.9 | 0 % | 25 % | 3 ms |
| TB336FU | 1920x1200@90 | HEVC | Menor latencia posible | sí | 263 | 23 | 12 ms | 54.0 | 53.9 | 0.00 % | - | - % | - % | - ms |
| TB373FU | 1920x1080@60 | HEVC | Menor latencia posible | sí | 475 | 6 | 11 ms | 47.1 | 47.0 | 0.71 % | 13.4 | 4 % | 0 % | 7 ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 263 | 14 | 10 ms | 79.9 | 78.5 | 0.63 % | - | - % | - % | - ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 353 | 7 | 10 ms | 84.7 | 84.5 | 3.77 % | 68.0 | - % | - % | - ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 434 | 7 | 13 ms | 86.3 | 85.8 | 1.67 % | 153.8 | - % | - % | - ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 454 | 9 | 14 ms | 80.2 | 79.1 | 0.10 % | 326.2 | 0 % | 58 % | 5 ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 475 | 19 | 13 ms | 87.2 | 86.7 | 2.66 % | 109.8 | 5 % | 5 % | 41 ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | 537 | 12 | 12 ms | 89.7 | 89.5 | 0.29 % | 9.4 | 25 % | 2 % | 5 ms |
| moto e15 | 1528x720@90 | HEVC | Warp | sí | 263 | 3 | 10 ms | 103.2 | 97.5 | 2.42 % | - | - % | - % | - ms |
| p291 | 1920x1080@60 | H&#46;264 | Menor latencia posible | sí | 263 | 3 | 97 ms | 58.3 | 47.6 | 0.15 % | - | - % | - % | - ms |

## En casa y fuera

| Modelo | Vídeo | Códec | Ritmo | Estad. en pantalla | Dónde | Partidas | Latencia | FPS del PC | FPS mostrados | Perdidos | Parones cada 10 min | Con pérdida | Ya del PC | Red |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 2311DRK48G | 2560x1440@120 | AV1 HDR | Equilibrado | sí | fuera | 10 | 22 ms | 100.5 | 90.5 | 1.31 % | - | - % | - % | - ms |
| 2311DRK48G | 2560x1440@120 | HEVC HDR | Equilibrado | sí | fuera | 4 | 18 ms | 90.3 | 87.9 | 3.36 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 | Menor latencia posible | sí | en casa | 6 | 9 ms | 65.2 | 62.2 | 5.89 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Equilibrado | sí | en casa | 6 | 15 ms | 65.9 | 65.3 | 0.15 % | 0.0 | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Menor latencia posible | sí | en casa | 5 | 10 ms | 59.5 | 54.1 | 0.10 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | AV1 HDR | Warp 2 | sí | en casa | 3 | 12 ms | 111.3 | 94.5 | 0.25 % | - | - % | - % | - ms |
| 2311DRK48G | 2592x1220@120 | HEVC HDR | Menor latencia posible | sí | en casa | 3 | 10 ms | 73.3 | 68.0 | 0.02 % | - | - % | - % | - ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Equilibrado | sí | en casa | 30 | 27 ms | 97.9 | 92.0 | 0.42 % | 2.8 | 52 % | 9 % | 3 ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Equilibrado | sí | fuera | 18 | 26 ms | 93.5 | 90.6 | 5.50 % | - | - % | - % | - ms |
| 2311DRK48G | 3840x2160@120 | AV1 HDR | Menor latencia posible | sí | en casa | 12 | 14 ms | 69.3 | 60.5 | 0.19 % | - | - % | - % | - ms |
| 24095PCADG | 2582x1220@120 | HEVC | Menor latencia posible | sí | fuera | 3 | 10 ms | 49.7 | 49.7 | 3.06 % | 15.8 | 10 % | 10 % | 32 ms |
| 24095PCADG | 2712x1220@60 | HEVC | Menor latencia posible | no | en casa | 13 | 10 ms | - | 34.1 | 0.67 % | - | - % | - % | - ms |
| 24095PCADG | 2712x1220@120 | HEVC | Menor latencia posible | no | en casa | 8 | 11 ms | - | 46.9 | 0.70 % | - | - % | - % | - ms |
| 24095PCADG | 2712x1220@120 | HEVC | Menor latencia posible | sí | en casa | 8 | 11 ms | 48.7 | 48.6 | 0.13 % | 8.4 | 3 % | 5 % | 3 ms |
| AFTDCT31 | 1920x1080@60 | HEVC HDR | Menor latencia posible | sí | en casa | 3 | 40 ms | 60.0 | 56.1 | 0.01 % | 0.7 | 22 % | 11 % | 5 ms |
| AFTKRT | 1920x1080@60 | AV1 HDR | Equilibrado | sí | en casa | 3 | 99 ms | 40.6 | 40.5 | 0.00 % | 8.0 | 0 % | 67 % | 6 ms |
| AFTKRT | 1920x1080@60 | HEVC | Menor latencia posible | sí | en casa | 11 | 82 ms | 34.7 | 34.7 | 0.16 % | 98.5 | 0 % | 33 % | 5 ms |
| AFTKRT | 3840x2160@60 | AV1 | Equilibrado | sí | en casa | 3 | 109 ms | 58.3 | 55.8 | 0.09 % | 2.0 | 100 % | 0 % | 6 ms |
| AFTKRT | 3840x2160@60 | HEVC | Menor latencia posible | sí | en casa | 16 | 71 ms | 55.2 | 55.2 | 0.58 % | 4.1 | 4 % | 65 % | 2 ms |
| AYN Thor | 1920x1080@60 | HEVC | Menor latencia posible | sí | en casa | 4 | 5 ms | 47.6 | 47.6 | 0.47 % | 69.1 | 17 % | 36 % | 6 ms |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | Menor latencia posible | no | en casa | 3 | 88 ms | 54.7 | 49.2 | 0.01 % | 4.6 | 33 % | 50 % | 1 ms |
| Formuler Z11 Pro MAX | 3840x2160@60 | HEVC | Menor latencia posible | sí | en casa | 3 | 85 ms | 56.2 | 53.2 | 0.32 % | 5.6 | 40 % | 40 % | 1 ms |
| MiTV-MOEU1 | 3840x2160@60 | HEVC HDR | Menor latencia posible | sí | en casa | 3 | 4 ms | 40.2 | 40.3 | 0.01 % | 1.9 | 25 % | 67 % | 3 ms |
| RMX3636 | 1504x848@60 | HEVC | Menor latencia posible | sí | fuera | 3 | 16 ms | 51.1 | 51.1 | 0.61 % | 73.9 | 20 % | 13 % | 44 ms |
| RMX3636 | 1920x1080@60 | HEVC | Menor latencia posible | sí | fuera | 4 | 20 ms | 48.6 | 48.2 | 8.12 % | 305.1 | 7 % | 2 % | 122 ms |
| SM-X610 | 2560x1600@30 | HEVC | Menor latencia posible | sí | fuera | 12 | 24 ms | 17.1 | 17.0 | 7.48 % | 1634.1 | 1 % | 65 % | 78 ms |
| SM-X610 | 2560x1600@90 | HEVC | Menor latencia posible | sí | en casa | 25 | 17 ms | 47.5 | 47.3 | 0.11 % | 10.1 | 50 % | 8 % | 3 ms |
| SM-X730 | 2560x1600@120 | AV1 HDR | Menor latencia posible | no | en casa | 19 | 8 ms | 110.6 | 110.6 | 0.16 % | 1.1 | 24 % | 24 % | 11 ms |
| SM-X730 | 2560x1600@120 | AV1 HDR | Menor latencia posible | sí | en casa | 4 | 7 ms | 77.1 | 77.2 | 0.02 % | 7.1 | 20 % | 50 % | 8 ms |
| Smart TV | 1920x1080@60 | H&#46;264 | Equilibrado | sí | en casa | 7 | 22 ms | 38.2 | 12.9 | 0.00 % | - | - % | - % | - ms |
| Smart TV | 1920x1080@60 | H&#46;264 | Warp | sí | en casa | 3 | 46 ms | 81.0 | 56.7 | 0.00 % | 2.1 | 0 % | 21 % | 2 ms |
| Smart TV | 2560x1440@60 | HEVC | Equilibrado | sí | en casa | 15 | 23 ms | 44.5 | 1.5 | 0.01 % | - | - % | - % | - ms |
| Smart TV Pro | 2560x1440@60 | HEVC | Equilibrado | sí | en casa | 11 | 32 ms | 24.4 | 22.3 | 0.01 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC | Menor latencia posible | no | en casa | 3 | 6 ms | 118.4 | 118.3 | 0.00 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC | Menor latencia posible | sí | en casa | 13 | 7 ms | 100.9 | 100.7 | 0.00 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC | Warp | no | en casa | 3 | 7 ms | 101.5 | 101.5 | 0.00 % | 0.2 | 0 % | 100 % | 2 ms |
| TB132FU | 1920x1080@120 | HEVC | Warp | sí | en casa | 7 | 7 ms | 134.9 | 131.5 | 0.84 % | - | - % | - % | - ms |
| TB132FU | 1920x1080@120 | HEVC HDR | Menor latencia posible | sí | en casa | 3 | 7 ms | 103.9 | 103.8 | 0.00 % | - | - % | - % | - ms |
| TB331FC | 1728x1080@90 | HEVC | Menor latencia posible | sí | en casa | 9 | 13 ms | 60.3 | 60.1 | 0.01 % | 6.3 | 0 % | 29 % | 3 ms |
| TB336FU | 1920x1200@90 | HEVC | Menor latencia posible | sí | en casa | 23 | 12 ms | 54.0 | 53.9 | 0.00 % | - | - % | - % | - ms |
| TB373FU | 1920x1080@60 | HEVC | Menor latencia posible | sí | en casa | 6 | 11 ms | 47.1 | 47.0 | 0.71 % | 13.4 | 4 % | 0 % | 7 ms |
| moto e15 | 1528x720@90 | HEVC | Menor latencia posible | sí | en casa | 68 | 12 ms | 84.9 | 84.2 | 1.50 % | 104.1 | 4 % | 26 % | 22 ms |
| moto e15 | 1528x720@90 | HEVC | Warp | sí | en casa | 3 | 10 ms | 103.2 | 97.5 | 2.42 % | - | - % | - % | - ms |
| p291 | 1920x1080@60 | H&#46;264 | Menor latencia posible | sí | en casa | 3 | 97 ms | 58.3 | 47.6 | 0.15 % | - | - % | - % | - ms |

## «Un fotograma por refresco» (experimental)

Solo *Menor latencia* en Android 13 o superior. «Chocan» es una cuenta de la app con la opción quitada, no lo que Android tiró de verdad. «Añade» es el retardo medio con la opción puesta.

| Modelo | FPS | Partidas sin ella | Chocan | Partidas con 3 % o más | Decod. sin ella | Partidas con ella | Añade | Decod. con ella |
|---|---|---|---|---|---|---|---|---|
| 2311DRK48G | 120 | - | - | - | - | 13 | 2.3 ms | 7.8 ms |
| 24095PCADG | 120 | 7 | 6.0 % | 5 | 8.9 ms | - | - | - |
| RMX3636 | 60 | 6 | 24.5 % | 6 | 16.0 ms | - | - | - |
| SM-X610 | 30 | 4 | 0.4 % | 0 | 25.8 ms | - | - | - |
| SM-X610 | 90 | 16 | 7.5 % | 15 | 15.7 ms | - | - | - |
| SM-X730 | 120 | 14 | 16.0 % | 14 | 5.9 ms | - | - | - |
| TB331FC | 90 | - | - | - | - | 10 | 1.0 ms | 12.5 ms |
| moto e15 | 90 | 3 | 11.9 % | 3 | 11.0 ms | - | - | - |

Quien la prueba, ¿la deja? Cuenta instalaciones, sin identificarlas. «La dejan»: 3 partidas seguidas con ella y no la han quitado después. «La quitan»: 3 seguidas sin ella.

| Modelo | La probaron | La dejan | La quitan | Sin decidir |
|---|---|---|---|---|
| Todos | 3 | 2 | 1 | 0 |
