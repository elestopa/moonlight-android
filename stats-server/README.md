# Receptor de estadísticas anónimas de Diana

Un Cloudflare Worker con una base de datos D1. Recibe lo que envía Diana cuando el usuario marca
*Enviar estadísticas anónimas para mejorar Diana* (desmarcada por defecto) y guarda una fila por
partida. El plan gratuito de Cloudflare basta de sobra.

**Qué se guarda:** el día (no la hora), versión de Diana, fabricante, modelo y chip, tipo de
aparato, versión de Android, resolución, fps, códec, bitrate, ritmo de fotogramas, wifi/cable/datos,
si era fuera de casa, latencia, tiempo de decodificación, fps mostrados, % de fotogramas perdidos y
duración en minutos. **Qué no:** la IP (el Worker no la lee y los registros están desactivados),
el nombre o la dirección del PC, los juegos ni ningún identificador. Cualquier campo de más o con un
valor raro hace que se rechace el envío entero.

Mientras no hagas estos pasos, Diana no muestra la casilla y no envía nada.

## Ponerlo en marcha (una sola vez, unos 10 minutos)

Necesitas una cuenta gratuita de Cloudflare (https://dash.cloudflare.com/sign-up) y Node.js en el PC
(https://nodejs.org, versión LTS). Todo lo demás se hace en una terminal (PowerShell) dentro de
esta carpeta, por ejemplo `C:\moonlight\stats-server`, con el repo actualizado.

1. **Entrar en Cloudflare** (abre el navegador para que aceptes):
   ```
   npx wrangler login
   ```
2. **Crear la base de datos:**
   ```
   npx wrangler d1 create diana-stats
   ```
   Copia el `database_id` que aparece y pégalo en `wrangler.toml`, en lugar de `PEGA-AQUI-EL-ID`.
   (Si wrangler te pregunta si quieres añadirlo él a la configuración, dile que sí y comprueba que
   en `wrangler.toml` queda un solo bloque `[[d1_databases]]` con `binding = "DB"`.)
3. **Crear la tabla:**
   ```
   npx wrangler d1 execute diana-stats --remote --file=schema.sql
   ```
4. **Publicar el Worker:**
   ```
   npx wrangler deploy
   ```
   Al terminar muestra la dirección, algo como `https://diana-stats.TU-SUBDOMINIO.workers.dev`.
5. **Decirle a Diana dónde enviar.** En GitHub, en el repo: *Settings → Secrets and variables →
   Actions → pestaña Variables → New repository variable*:
   - Name: `DIANA_STATS_URL`
   - Value: la dirección del paso 4 terminada en `/v1/session`, por ejemplo
     `https://diana-stats.TU-SUBDOMINIO.workers.dev/v1/session`

   Es una *variable*, no un secreto: la dirección va dentro del APK de todas formas.
6. La siguiente compilación de la CI ya la incluye. Desde esa versión, la casilla aparece en la
   ventana de ajustes recomendados y en *Ajustes → Otros*.

Para compilar en el PC con la dirección: `gradlew assembleNonRoot_gameRelease -PdianaStatsUrl=https://.../v1/session`.

## Ver los datos

- **Resumen** (medias por modelo y ajuste de los últimos 90 días, solo grupos con 3 partidas o más):
  abre `https://diana-stats.TU-SUBDOMINIO.workers.dev/v1/summary` en el navegador.
- **Consultas a mano:**
  ```
  npx wrangler d1 execute diana-stats --remote --command "SELECT model, frame_pacing, COUNT(*), ROUND(AVG(latency_ms)) FROM sessions GROUP BY model, frame_pacing"
  ```
- También desde el panel de Cloudflare: *Storage & Databases → D1 → diana-stats → Console*.

## Probar que funciona

```
curl -X POST https://diana-stats.TU-SUBDOMINIO.workers.dev/v1/session -H "content-type: application/json" -d "{\"schema\":1,\"app_version\":\"prueba\",\"app_build\":0,\"manufacturer\":\"Amazon\",\"model\":\"AFTKA\",\"soc\":\"MT8696\",\"device_type\":\"firetv\",\"android_sdk\":30,\"resolution\":\"1920x1080\",\"fps\":60,\"codec\":\"HEVC\",\"bitrate_kbps\":20000,\"frame_pacing\":\"latency\",\"network\":\"wifi\",\"remote\":false,\"latency_ms\":60,\"decode_ms\":7,\"shown_fps\":59.8,\"lost_pct\":0,\"duration_min\":20}"
```
Debe responder `{"ok": true}`. Para borrar la prueba:
`npx wrangler d1 execute diana-stats --remote --command "DELETE FROM sessions WHERE app_version='prueba'"`.

## Si cambian los datos que se envían

El formato está en `AnonymousStats.build()` (app) y en `FIELDS` de `src/index.js`. Si añades un
campo, súbelo en los dos sitios, añade la columna con
`ALTER TABLE sessions ADD COLUMN ...` y sube `schema` (en la app, `SCHEMA`; aquí, el `max`) para que
las versiones viejas y nuevas no se mezclen sin saberlo. Actualiza también la sección de
privacidad del README principal.
