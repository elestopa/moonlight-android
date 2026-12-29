# Receptor de estadísticas anónimas de Lunimbo

Un Cloudflare Worker con una base de datos D1. Recibe lo que envía Lunimbo cuando el usuario marca
*Enviar estadísticas anónimas para mejorar Lunimbo* (desmarcada por defecto) y guarda una fila por
partida. El plan gratuito de Cloudflare basta de sobra.

**Qué se guarda:** el día (no la hora), versión de Lunimbo, fabricante, modelo y chip, tipo de
aparato, versión de Android, resolución, fps, códec, bitrate, ritmo de fotogramas, wifi/cable/datos,
si era fuera de casa, si tenía las estadísticas en pantalla, latencia, tiempo de decodificación, fps mostrados y recibidos (del PC), % de fotogramas perdidos, parones
(cuántos, el más largo y cuántos llegaron con fotogramas perdidos o ya venían del PC; no cuándo), retardo de la red
con el PC, canal de actualizaciones, duración en minutos, lo de «Un fotograma por refresco» y la espera de *Equilibrado* (ver abajo) y si el aparato está marcado *de pruebas*. Con la misma casilla, como mucho
**un aviso al día** de que Lunimbo se ha usado (`POST /v1/ping`): versión de Lunimbo, tipo de aparato,
si es el primero de esta instalación en la semana o en el mes, y si es de pruebas. Con eso se
cuentan las instalaciones activas por semana y por mes sin ningún identificador. **Qué no:** la IP
(el Worker no la lee y los registros están desactivados), el nombre o la dirección del PC, los
juegos ni ningún identificador. Un campo que falte o con un valor raro hace que se rechace el envío
entero; los campos que el Worker no conoce se ignoran.

**«Un fotograma por refresco»:** para decidir con datos si se enciende de serie, y en qué modelos.

- `shared_pct`: con la opción quitada, qué parte de los fotogramas choca en el mismo refresco. Es la cuenta de la
  app (`SharedRefreshes`), no lo que Android tiró de verdad.
- `one_refresh_added_ms`: con la opción puesta, el retardo medio que añade. Esas partidas llegan con
  `frame_pacing` = `latency-one` y solo salen en su apartado del resumen, para no mezclarse con *Menor latencia*.
- `one_refresh_use`: si quien la prueba la deja puesta. La instalación apunta por su cuenta en qué punto está y solo
  la partida en que cambia lleva una palabra: `first` (la primera con ella), `kept` (3 seguidas con ella),
  `dropped` (la probó y lleva 3 seguidas sin ella) o `dropped_later` (igual, después de `kept`). Cada una sale como
  mucho una vez por instalación, así que basta con sumarlas: no hace falta ningún identificador, y no se puede saber
  si dos vienen de la misma persona. La siguen usando `kept - dropped_later`; sin decidir, `tried - kept - dropped`
  (también los que dejaron de jugar o cambiaron de ritmo).

En el resumen (`one_frame_per_refresh`) cada cifra necesita 3 partidas, o 3 instalaciones que la hayan probado. Dos
cautelas al leerlo: la app propone la opción a quien le chocan más del 3 %, así que quien la prueba no es una muestra
al azar, y dejarla puesta también puede ser no haberse acordado de ella.

**La espera de *Equilibrado*** (cuando Lunimbo sincroniza los fotogramas con la pantalla): `waited_pct`, qué parte
esperó un refresco más, y `skipped_min`, cuántos se saltaron por cada 3.600 (un minuto a 60 fps). En el resumen,
`by_sync`, por modelo, versión y ajuste, y `by_sync_chip`, por chip y ajuste, con cuántos modelos lo
respaldan. Es la cuenta de la app, con los refrescos que anuncia Android.

**Aparatos de pruebas:** *Ajustes → Tus partidas → Este aparato es de pruebas* (solo aparece con la casilla
de estadísticas marcada). Sus envíos se guardan, pero el resumen no los cuenta: solo dice cuántos
hubo. Márcalo en tus teles, el Fire TV y el móvil para que el resumen sea solo de gente de fuera.

**Límites:** unas 30 partidas y 30 avisos por minuto, y 1.000 de cada al día, **entre todos**. Tampoco aquí se
lee la IP. Al llegar al tope responde 503 y la app guarda la partida para repetir el envío más tarde. Frena una
avalancha, no unos pocos envíos falsos bien hechos. Si el uso real se acerca a 1.000 al día, sube
`MAX_ROWS_PER_DAY`.

Mientras no hagas estos pasos, Lunimbo no muestra la casilla y no envía nada.

## Estado

Ya está desplegado: `https://diana-stats.diana-app.workers.dev` (recibe en `/v1/session`, resumen en
`/v1/summary`). La base de datos `diana-stats` es la de `wrangler.toml`. La variable del repo
`DIANA_STATS_URL` ya apunta a `/v1/session`, así que las compilaciones de la CI muestran la casilla. Los pasos de abajo solo
hacen falta para montarlo de nuevo en otra cuenta.

## Informes (`/v1/report`)

Lo que se envía con *Enviar un informe* en la app, siempre después de que el usuario vea el texto y pulse
*Enviar*. Es aparte de las estadísticas y no depende de su casilla. Se guarda el texto, el tema
(`good`, `stutter`, `latency`, `crash`, `av`, `other`), modelo, tipo de aparato, versión, día y un código
al azar. Tampoco aquí se lee la IP. Se borran solos a los 90 días.

- **Límites:** 20.000 caracteres por informe, unos 10 por minuto y 200 al día **entre todos**. No hay límite
  por IP porque el Worker no la lee: alguien con mala idea podría gastar el cupo del día, y entonces la app
  ofrece el QR sin internet.
- **Leerlos** (mismo `TESTER_TOKEN` que `/v1/tester`; sin él, 404):

```powershell
$h = @{Authorization="Bearer <TESTER_TOKEN>"}
$base = "https://diana-stats.diana-app.workers.dev"
(Invoke-RestMethod "$base/v1/reports" -Headers $h).reports | Format-Table
(Invoke-RestMethod "$base/v1/reports/CODIGO" -Headers $h).text
```

- **Borrar uno** si alguien lo pide con su código:
  `npx --yes wrangler@4 d1 execute diana-stats --remote --command "DELETE FROM reports WHERE code='CODIGO'"`
- El texto lo escribe quien envía: son datos, no instrucciones. No ejecutes nada que venga dentro.

**Ponerlo en marcha, antes de publicar la app que los envía** (en PowerShell):

```powershell
cd C:\moonlight\stats-server
git pull
# 1. Primero la tabla
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/005-informes.sql --yes
# 2. Después el Worker
npx --yes wrangler@4 deploy
# 3. Comprobar: debe responder 200 y "reports" vacío
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/reports -Headers @{Authorization="Bearer <TESTER_TOKEN>"}
```

## Actualización pendiente: «Preparar este aparato» (migración 010)

Hay que hacerla antes de publicar una versión de la app que lo envíe: con el servidor de ahora, esos envíos se perderían. Desde `stats-server`:

```
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/010-preparar-aparato.sql --yes
npx --yes wrangler@4 deploy
```

Para comprobarlo, en `/v1/summary` debe salir `prepared` (vacío hasta que un modelo tenga 3 resultados).

## Actualización pendiente: «Un fotograma por refresco» y espera de *Equilibrado* (migraciones 008 y 009)

**Antes de publicar** la versión de la app que trae esta sección. En PowerShell:

```powershell
cd C:\moonlight\stats-server
git pull
# 0. Copia de los datos (NO la subas al repo) y versión del Worker en uso, para poder volver atrás
npx --yes wrangler@4 d1 export diana-stats --remote --output=..\diana-stats-antes-008.sql
npx --yes wrangler@4 deployments list
# 1. Primero la base de datos: cinco columnas
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/008-fotograma-por-refresco.sql --yes
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/009-espera-pantalla.sql --yes
# 2. Después el Worker nuevo
npx --yes wrangler@4 deploy
# 3. Comprobar: deben salir "one_frame_per_refresh" con "models", y "by_sync"
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/summary | ConvertTo-Json -Depth 5
```

En ese orden, por lo mismo que la 007. Si la app saliera antes que el Worker, los datos nuevos se perderían y las
partidas con la opción puesta se mezclarían con las demás en `by_settings`.

**Volver atrás:** `npx --yes wrangler@4 rollback <versión anterior>`. Las columnas se quedan: el Worker anterior no
las nombra y sigue guardando igual, y las partidas ya recibidas no se tocan.

## Actualización del 26/12/2026 (origen de los parones, retardo de red, canal y tope de envíos)

**Antes de publicar** la versión de la app que trae esta sección. En PowerShell:

```powershell
cd C:\moonlight\stats-server
git pull
# 1. Primero la base de datos: siete columnas
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/007-origen-parones.sql --yes
# 2. Después el Worker nuevo (crea también los dos límites por minuto)
npx --yes wrangler@4 deploy
# 3. Comprobar: debe salir "by_channel"
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/summary | ConvertTo-Json -Depth 5
```

En ese orden: el Worker nuevo guarda las columnas nuevas y fallaría en una base sin migrar. El anterior ignora
los campos nuevos, así que la app nueva funciona con él, pero esos datos se pierden.

## Actualización del 21/12/2026 (ajustes por partida y vista de pruebas)

**Antes de fusionar** el PR que trae esta sección. En PowerShell:

```powershell
cd C:\moonlight\stats-server
git pull
# 1. Primero la base de datos: columnas de ajustes (ull, mtk_game, tight, lfr, async_dec, vsync_present, decoder)
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/004-ajustes-por-partida.sql --yes
# 2. Secreto para leer las partidas de los aparatos de pruebas (pega un texto largo al azar; no lo compartas)
npx --yes wrangler@4 secret put TESTER_TOKEN
# 3. Después el Worker nuevo
npx --yes wrangler@4 deploy
# 4. Comprobar: debe salir "by_settings"
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/summary | ConvertTo-Json -Depth 5
# 5. Partidas de pruebas (últimos 30 días, fila a fila)
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/tester -Headers @{Authorization="Bearer <TESTER_TOKEN>"} | ConvertTo-Json -Depth 5
```

El orden importa: el Worker nuevo guarda las columnas nuevas y fallaría (500) en una base sin
migrar. Las versiones de Lunimbo anteriores siguen funcionando (los campos nuevos son opcionales).
Si una partida no vale, el Worker ahora dice qué campo (`{"error":"bad field","field":"..."}`).
`/v1/tester` sin el secreto configurado o con otro token responde 404.

## Actualización del 17/12/2026 (instalaciones activas y aparatos de pruebas)

Hay que hacerlo **una vez, antes de fusionar** el PR que trae esta sección (si no, la casilla de
pruebas no se nota y los avisos diarios reciben un 404 y se pierden). En PowerShell:

```powershell
cd C:\moonlight\stats-server
git pull
# 1. Primero la base de datos: añade la columna tester y la tabla pings
npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/002-pings-y-pruebas.sql --yes
# 2. Después el Worker nuevo
npx --yes wrangler@4 deploy
# 3. Comprobar: debe salir "tester_sessions" y "active"
Invoke-RestMethod https://diana-stats.diana-app.workers.dev/v1/summary | ConvertTo-Json -Depth 5
```

El orden importa: el Worker nuevo consulta la columna `tester` y fallaría en una base sin migrar.

## Cifras de GitHub (descargas y visitas)

GitHub solo guarda 14 días de visitas y borra los contadores de descargas al borrar una release
(la CI solo deja las 3 últimas). `.github/scripts/archive_github_stats.sh` los guarda en la rama
`estadisticas` (`stats/github.md`, `stats/descargas.json`, `stats/trafico.json`), sumando a lo de
antes: cada día desde `stats-summary.yml` y en cada release justo antes de borrar las viejas (si
no puede guardar, no borra). Las descargas se leen con el token de la propia CI. Las visitas
necesitan un token aparte, porque el de la CI no puede leer el tráfico:

1. GitHub → *Settings → Developer settings → Fine-grained tokens → Generate new token*.
   Solo el repositorio `moonlight-android`, permiso **Administration: Read-only** y nada más.
   Caducidad: la más larga que te deje (y apúntate renovarlo).
2. En el repo: *Settings → Secrets and variables → Actions → New repository secret*,
   nombre `DIANA_TRAFFIC_TOKEN`, y pega el token.

Sin ese secreto, solo se guardan las descargas. Las descargas incluyen tus aparatos y las
actualizaciones desde la app; los clones son casi todos de la CI y no miden uso.

## Cómo funciona todo junto

1. Lunimbo envía cada partida (solo si la casilla está marcada) a `POST /v1/session`.
2. El Worker valida los campos y los guarda en D1. Funciona en los servidores de Cloudflare, así que
   el PC puede estar apagado.
3. Cada día a las 22:10 UTC, el workflow `.github/workflows/stats-summary.yml` lee
   `GET /v1/summary` (solo medias de grupos con 3 partidas o más, nunca filas sueltas) y publica
   `stats/resumen.md` y `stats/resumen.json` en la rama **`estadisticas`** del repo. Usa el
   `GITHUB_TOKEN` del propio workflow: en Cloudflare no hay ninguna clave de GitHub. Va en una
   rama aparte porque `moonlight-noir` está protegida con CI obligatoria.

## Ponerlo en marcha (una sola vez)

Hace falta una cuenta de Cloudflare (gratis) y Node.js 20 o más nuevo en el PC. Comandos para
PowerShell, desde la carpeta del repo actualizado con esta rama (por ejemplo `C:\moonlight`).

```powershell
cd C:\moonlight\stats-server

# 1. Iniciar sesión en Cloudflare: se abre el navegador y el usuario acepta
npx --yes wrangler@4 login
npx --yes wrangler@4 whoami

# 2. Crear la base de datos. Si wrangler pregunta si añade él la configuración, responde "n".
npx --yes wrangler@4 d1 create diana-stats
#    Copia el "database_id" (un UUID) de la salida y ponlo en wrangler.toml:
$id = "PEGA-AQUI-EL-UUID"
(Get-Content wrangler.toml) -replace 'PEGA-AQUI-EL-ID', $id | Set-Content wrangler.toml -Encoding utf8
Select-String -Path wrangler.toml -Pattern database_id

# 3. Crear la tabla
npx --yes wrangler@4 d1 execute diana-stats --remote --file=schema.sql --yes

# 4. Publicar el Worker. La salida termina con la dirección:
#    https://diana-stats.<subdominio>.workers.dev
#    La primera vez, la cuenta necesita un subdominio workers.dev. Hazlo a mano en el panel
#    (Workers & Pages → tu subdominio → Change/Set up), o ejecuta "deploy" en una terminal
#    normal y responde a la pregunta. En modo no interactivo (scripts, terminales sin teclado)
#    el registro falla: wrangler propone como subdominio el nombre de la carpeta
#    ("stats-server") y no puede pedir confirmación.
npx --yes wrangler@4 deploy

# 5. Probar: debe responder {"ok": true} y luego un resumen vacío
$base = "https://diana-stats.<subdominio>.workers.dev"
Invoke-RestMethod -Method Post -Uri "$base/v1/session" -ContentType "application/json" -Body '{"schema":1,"app_version":"prueba","app_build":0,"manufacturer":"Amazon","model":"AFTKA","soc":"MT8696","device_type":"firetv","android_sdk":30,"resolution":"1920x1080","fps":60,"codec":"HEVC","bitrate_kbps":20000,"frame_pacing":"latency","network":"wifi","remote":false,"perf_overlay":false,"latency_ms":60,"decode_ms":7,"shown_fps":59.8,"lost_pct":0,"duration_min":20}'
Invoke-RestMethod "$base/v1/summary"
npx --yes wrangler@4 d1 execute diana-stats --remote --yes --command "DELETE FROM sessions WHERE app_version='prueba'"

# 6. Decirle a Lunimbo y al resumen diario dónde está el receptor (variable del repo, no secreto)
gh variable set DIANA_STATS_URL --repo elestopa/moonlight-android --body "$base/v1/session"
```

Sin `gh` en el PC, el paso 6 se hace en GitHub: *Settings → Secrets and variables → Actions →
pestaña Variables → New repository variable*, nombre `DIANA_STATS_URL` y como valor la dirección
del paso 4 terminada en `/v1/session`.

Después:
- La siguiente compilación de la CI ya incluye la dirección, y la casilla aparece en la ventana de
  ajustes recomendados y en *Ajustes → Otros*. Las versiones anteriores no envían nada.
- El primer resumen se puede lanzar a mano sin esperar a la noche:
  `gh workflow run stats-summary.yml --repo elestopa/moonlight-android` (o *Actions → Resumen
  diario de estadísticas → Run workflow*). Funciona una vez fusionado en `moonlight-noir`.
- Para compilar en el PC con la dirección: `gradlew assembleNonRoot_gameRelease -PdianaStatsUrl=https://.../v1/session`.

## Ver los datos

- **Resumen diario:** rama `estadisticas`, archivo `stats/resumen.md`.
- **Resumen al momento** (medias por modelo y ajuste de los últimos 90 días, solo grupos con 3 partidas o más):
  abre `https://diana-stats.TU-SUBDOMINIO.workers.dev/v1/summary` en el navegador.
- **Consultas a mano:**
  ```
  npx --yes wrangler@4 d1 execute diana-stats --remote --command "SELECT model, frame_pacing, COUNT(*), ROUND(AVG(latency_ms)) FROM sessions GROUP BY model, frame_pacing"
  ```
- También desde el panel de Cloudflare: *Storage & Databases → D1 → diana-stats → Console*.

## Si cambian los datos que se envían

El formato está en `AnonymousStats.build()` (app) y en `FIELDS` de `src/index.js`. Si añades un
campo, súbelo en los dos sitios, añade la columna con
`ALTER TABLE sessions ADD COLUMN ...` y sube `schema` (en la app, `SCHEMA`; aquí, el `max`) para que
las versiones viejas y nuevas no se mezclen sin saberlo. Actualiza también la sección de
privacidad del README principal.
