// Receptor de las estadísticas anónimas de Diana.
//
// POST /v1/session  -> guarda una partida (lo que manda AnonymousStats.java)
// POST /v1/prepare  -> resultado de «Preparar este aparato», que la persona ha aceptado compartir
// POST /v1/ping     -> "esta instalación se usó hoy": como mucho uno al día por aparato, sin ID
// GET  /v1/summary  -> medias por modelo y ajuste, solo grupos con 3 o más partidas, y los
//                      totales de instalaciones activas (público: nunca devuelve filas sueltas;
//                      lo lee cada día .github/workflows/stats-summary.yml)
// POST /v1/report   -> un informe que el usuario ha visto y ha decidido enviar; devuelve su código
// GET  /v1/reports  -> los últimos informes, sin el texto (con TESTER_TOKEN)
// GET  /v1/reports/CODIGO -> un informe entero (con TESTER_TOKEN)
//
// Los envíos de aparatos marcados "de pruebas" (los del desarrollador) se guardan pero no cuentan
// en el resumen: solo aparecen como un total aparte.
//
// No lee ni guarda la IP (CF-Connecting-IP) ni ninguna otra cabecera, y no pone cookies.

const MAX_BODY = 2048;
const MAX_REPORT_BODY = 80 * 1024;
const MAX_REPORTS_PER_DAY = 200; // con 90 días y 20.000 caracteres cabe en el plan gratuito de D1
// Partidas y avisos, entre todos: muy por encima del uso real. Con 503 (no 429) la app guarda el
// envío y lo repite otro día; con un 4xx lo da por hecho y se perdería.
const MAX_ROWS_PER_DAY = 1000;
const REPORT_DAYS = 90;
// Sin 0/O, 1/I/L ni U: el código se lee en una tele y se escribe a mano
const CODE_CHARS = "23456789ABCDEFGHJKMNPQRSTVWXYZ";
const CODE_LENGTH = 6;

// Ritmo con el que llegan las partidas de Menor latencia con «Un fotograma por refresco» puesta.
// Van solo en su apartado del resumen: en los demás mezclarían su retardo con el de las otras.
const ONE_REFRESH = "latency-one";

const TEXT = { maxLen: 64 };
const FIELDS = {
  schema:       { type: "int", min: 1, max: 1 },
  app_version:  { type: "text", ...TEXT },
  app_build:    { type: "int", min: 0, max: 1e7 },
  manufacturer: { type: "text", ...TEXT },
  model:        { type: "text", ...TEXT },
  soc:          { type: "text", ...TEXT },
  device_type:  { type: "enum", values: ["phone", "tablet", "tv", "firetv"] },
  android_sdk:  { type: "int", min: 16, max: 100 },
  resolution:   { type: "text", maxLen: 16, pattern: /^\d{3,5}x\d{3,5}$/ },
  fps:          { type: "int", min: 1, max: 480 },
  codec:        { type: "text", maxLen: 16 },
  bitrate_kbps: { type: "int", min: 0, max: 1e7 },
  frame_pacing: { type: "text", maxLen: 16, pattern: /^[a-z0-9-]+$/ },
  network:      { type: "enum", values: ["wifi", "ethernet", "mobile", "other"] },
  remote:       { type: "bool" },
  perf_overlay: { type: "bool" },
  latency_ms:   { type: "num", min: 0, max: 5000 },
  decode_ms:    { type: "int", min: 0, max: 5000 },
  shown_fps:    { type: "num", min: -1, max: 480 },
  lost_pct:     { type: "num", min: 0, max: 100 },
  duration_min: { type: "int", min: 1, max: 24 * 60 },
  // Opcionales (las versiones antiguas no los mandan)
  tester:       { type: "bool", optional: true, missing: 0 },
  rx_fps:       { type: "num", min: -1, max: 480, optional: true, missing: null }, // fps que llegan del PC
  // Percentil 90 de los fps por segundo mientras llega vídeo (sin menús ni escenas quietas)
  peak_rx_fps:    { type: "num", min: -1, max: 480, optional: true, missing: null },
  peak_shown_fps: { type: "num", min: -1, max: 480, optional: true, missing: null },
  display_hz:     { type: "num", min: -1, max: 480, optional: true, missing: null }, // Hz reales de la pantalla
  // Ajustes del decodificador en esa partida (migración 004). NULL = versión que no los manda
  ull:           { type: "bool", optional: true, missing: null }, // latencia ultra baja
  mtk_game:      { type: "bool", optional: true, missing: null }, // modo juego MediaTek (TV)
  tight:         { type: "bool", optional: true, missing: null }, // umbrales ajustados
  lfr:           { type: "bool", optional: true, missing: null }, // LFR
  async_dec:     { type: "bool", optional: true, missing: null }, // decodificador asíncrono
  vsync_present: { type: "enum", values: ["auto", "fast", "on", "off"], optional: true, missing: null },
  decoder:       { type: "text", maxLen: 64, pattern: /^[A-Za-z0-9._-]+$/, optional: true, missing: null },
  pauses:        { type: "int", min: -1, max: 1e5, optional: true, missing: null }, // parones de 100 ms o más (migración 006)
  // De dónde vienen los parones y retardo de la red con el PC (migración 007). -1 = no se sabe
  pauses_lost:   { type: "int", min: -1, max: 1e5, optional: true, missing: null }, // con fotogramas perdidos
  pauses_pc:     { type: "int", min: -1, max: 1e5, optional: true, missing: null }, // ya venían del PC
  pause_max_ms:  { type: "int", min: -1, max: 1e4, optional: true, missing: null }, // el más largo
  rtt_ms:        { type: "int", min: -1, max: 6e4, optional: true, missing: null },
  rtt_max_ms:    { type: "int", min: -1, max: 6e4, optional: true, missing: null },
  rtt_var_ms:    { type: "num", min: -1, max: 6e4, optional: true, missing: null },
  channel:       { type: "enum", values: ["stable", "testing", "lunimbo120"], optional: true, missing: null },
  // «Un fotograma por refresco» (migración 008). Con ella puesta, frame_pacing = ONE_REFRESH
  shared_pct:           { type: "num", min: -1, max: 100, optional: true, missing: null }, // quitada: % que chocan
  one_refresh_added_ms: { type: "num", min: -1, max: 100, optional: true, missing: null }, // puesta: retardo que añade
  // Solo en la partida en que cambia, y cada palabra una vez por instalación (OnePerRefreshUse.java)
  one_refresh_use: { type: "enum", values: ["first", "kept", "dropped", "dropped_later"], optional: true, missing: null },
  // «Equilibrado» sincronizado con la pantalla (migración 009). -1 = no actuaba
  waited_pct:  { type: "num", min: -1, max: 100, optional: true, missing: null },
  skipped_min: { type: "num", min: -1, max: 3600, optional: true, missing: null }, // por cada 3.600 fotogramas
};
const COLUMNS = Object.keys(FIELDS);

const PING_FIELDS = {
  schema:      { type: "int", min: 1, max: 1 },
  app_build:   { type: "int", min: 0, max: 1e7 },
  device_type: { type: "enum", values: ["phone", "tablet", "tv", "firetv"] },
  // Primer aviso de esta instalación en la semana (lunes a domingo) o en el mes. Con eso se
  // cuentan instalaciones activas por semana y por mes sin ningún identificador.
  new_week:    { type: "bool" },
  new_month:   { type: "bool" },
  tester:      { type: "bool", optional: true, missing: 0 },
};
const PING_COLUMNS = Object.keys(PING_FIELDS);

// «Preparar este aparato» (migración 010, PrepareShare.java)
const SYNC_MODES = ["latency", "one_per_refresh", "intermediate", "patient", "always"];
const PREPARE_FIELDS = {
  ...Object.fromEntries(["schema", "app_build", "manufacturer", "model", "soc", "device_type", "android_sdk", "resolution",
    "fps", "codec", "decoder", "network", "rx_fps", "lost_pct", "decode_ms", "display_hz", "tester"].map((c) => [c, FIELDS[c]])),
  net_verdict: { type: "enum", values: ["none", "good", "before_router", "after_router", "router_unknown", "both"] },
  net_ms:      { type: "int", min: -1, max: 1000 }, // -1 = sin medir
  net_delays:  { type: "int", min: -1, max: 150 },
  // Calculado para cada forma de mostrar los fotogramas: retardo y % de tramos con microtirones
  ...Object.fromEntries(SYNC_MODES.flatMap((m) => [
    [`${m}_ms`, { type: "num", min: 0, max: 1000, optional: true, missing: null }],
    [`${m}_rough`, { type: "int", min: 0, max: 100, optional: true, missing: null }],
  ])),
  used:     { type: "enum", values: [...SYNC_MODES, "other"] },
  proposed: { type: "enum", values: SYNC_MODES },
  applied:  { type: "enum", values: ["none", "best", "middle", "smoothest"] },
};
const PREPARE_COLUMNS = Object.keys(PREPARE_FIELDS);

const REPORT_FIELDS = {
  schema:      { type: "int", min: 1, max: 1 },
  app_build:   { type: "int", min: 0, max: 1e7 },
  topic:       { type: "enum", values: ["good", "stutter", "latency", "crash", "av", "other"] },
  model:       { type: "text", ...TEXT },
  device_type: { type: "enum", values: ["phone", "tablet", "tv", "firetv"] },
  tester:      { type: "bool", optional: true, missing: 0 },
  text:        { type: "text", maxLen: 20000 },
};
const REPORT_COLUMNS = Object.keys(REPORT_FIELDS);

// Devuelve la fila limpia, o { bad: "campo" } con el primer campo que no vale
function clean(body, fields = FIELDS) {
  const row = {};
  for (const [name, f] of Object.entries(fields)) {
    if (!cleanField(row, name, f, body[name])) return { bad: name };
  }
  return row;
}

function cleanField(row, name, f, v) {
  if (v === undefined && f.optional) {
    row[name] = f.missing;
    return true;
  }
  switch (f.type) {
    case "int":
      if (!Number.isInteger(v) || v < f.min || v > f.max) return false;
      row[name] = v;
      return true;
    case "num":
      if (typeof v !== "number" || !Number.isFinite(v) || v < f.min || v > f.max) return false;
      row[name] = v;
      return true;
    case "bool":
      if (typeof v !== "boolean") return false;
      row[name] = v ? 1 : 0;
      return true;
    case "enum":
      if (!f.values.includes(v)) return false;
      row[name] = v;
      return true;
    default: // text
      if (typeof v !== "string" || v.length === 0 || v.length > f.maxLen) return false;
      if (f.pattern && !f.pattern.test(v)) return false;
      row[name] = v;
      return true;
  }
}

function json(data, status = 200) {
  return new Response(JSON.stringify(data, null, 1), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

async function readBody(request, max = MAX_BODY) {
  const len = Number(request.headers.get("content-length") || "0");
  if (len > max) return json({ error: "too big" }, 413);
  const text = await request.text();
  if (text.length > max) return json({ error: "too big" }, 413);
  try {
    const body = JSON.parse(text);
    return body && typeof body === "object" ? body : null;
  } catch {
    return null;
  }
}

// GET /v1/tester: las partidas de los aparatos de pruebas (los del desarrollador), fila a fila.
// Protegido con el secreto TESTER_TOKEN (wrangler secret put TESTER_TOKEN) en la cabecera
// "Authorization: Bearer <token>". Sin secreto configurado, responde 404 como si no existiera.
async function listTesterSessions(request, env) {
  if (!(await hasToken(request, env))) return json({ error: "not found" }, 404);
  const { results } = await env.DB.prepare(
    `SELECT day, app_build, model, soc, device_type, android_sdk, resolution, fps, codec, bitrate_kbps,
            frame_pacing, network, remote, perf_overlay, latency_ms, decode_ms, shown_fps, rx_fps,
            peak_rx_fps, peak_shown_fps, display_hz, lost_pct, duration_min,
            ull, mtk_game, tight, lfr, async_dec, vsync_present, decoder, pauses,
            pauses_lost, pauses_pc, pause_max_ms, rtt_ms, rtt_max_ms, rtt_var_ms, channel,
            shared_pct, one_refresh_added_ms, one_refresh_use, waited_pct, skipped_min
       FROM sessions
      WHERE tester = 1 AND day >= date('now', '-30 days')
      ORDER BY rowid DESC
      LIMIT 500`
  ).all();
  return json({ days: 30, sessions: results });
}

async function hasToken(request, env) {
  const token = env.TESTER_TOKEN;
  const auth = request.headers.get("authorization") || "";
  return Boolean(token) && (await sameText(auth, `Bearer ${token}`));
}

// Comparación en tiempo constante (el token no se puede adivinar letra a letra)
async function sameText(a, b) {
  const enc = new TextEncoder();
  const [ha, hb] = await Promise.all([
    crypto.subtle.digest("SHA-256", enc.encode(a)),
    crypto.subtle.digest("SHA-256", enc.encode(b)),
  ]);
  const x = new Uint8Array(ha), y = new Uint8Array(hb);
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

// Freno a envíos masivos: por minuto y por día, común para todos. No usa la IP ni guarda nada.
async function tooMany(env, limiter, table, day) {
  if (limiter && !(await limiter.limit({ key: table })).success) return true;
  const today = await env.DB.prepare(`SELECT COUNT(*) AS n FROM ${table} WHERE day = ?`).bind(day).first();
  return today.n >= MAX_ROWS_PER_DAY;
}

async function saveSession(request, env) {
  const body = await readBody(request);
  if (body instanceof Response) return body;
  const row = body ? clean(body) : null;
  if (!row) return json({ error: "bad fields" }, 400);
  if (row.bad) return json({ error: "bad field", field: row.bad }, 400);

  const day = new Date().toISOString().slice(0, 10);
  if (await tooMany(env, env.SESSION_LIMIT, "sessions", day)) return json({ error: "too many" }, 503);
  const cols = ["day", ...COLUMNS];
  await env.DB.prepare(
    `INSERT INTO sessions (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(day, ...COLUMNS.map((c) => row[c])).run();
  return json({ ok: true });
}

async function savePing(request, env) {
  const body = await readBody(request);
  if (body instanceof Response) return body;
  const row = body ? clean(body, PING_FIELDS) : null;
  if (!row) return json({ error: "bad fields" }, 400);
  if (row.bad) return json({ error: "bad field", field: row.bad }, 400);

  const day = new Date().toISOString().slice(0, 10);
  if (await tooMany(env, env.PING_LIMIT, "pings", day)) return json({ error: "too many" }, 503);
  const cols = ["day", ...PING_COLUMNS];
  await env.DB.prepare(
    `INSERT INTO pings (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(day, ...PING_COLUMNS.map((c) => row[c])).run();
  return json({ ok: true });
}

async function savePrepare(request, env) {
  const body = await readBody(request);
  if (body instanceof Response) return body;
  const row = body ? clean(body, PREPARE_FIELDS) : null;
  if (!row) return json({ error: "bad fields" }, 400);
  if (row.bad) return json({ error: "bad field", field: row.bad }, 400);

  const day = new Date().toISOString().slice(0, 10);
  if (await tooMany(env, env.SESSION_LIMIT, "prepared", day)) return json({ error: "too many" }, 503);
  const cols = ["day", ...PREPARE_COLUMNS];
  await env.DB.prepare(
    `INSERT INTO prepared (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(day, ...PREPARE_COLUMNS.map((c) => row[c])).run();
  return json({ ok: true });
}

// Qué ajuste sale mejor en cada modelo. Como el resto del resumen: solo grupos de 3 o más
async function preparedByModel(env) {
  const { results } = await env.DB.prepare(
    `SELECT model, soc, device_type, resolution, fps, codec, COUNT(*) AS results,
            ${SYNC_MODES.map((m) => `ROUND(AVG(${m}_ms), 1) AS ${m}_ms, ROUND(AVG(${m}_rough), 0) AS ${m}_rough,
            SUM(proposed = '${m}') AS proposed_${m}`).join(",\n            ")},
            SUM(applied <> 'none') AS applied
       FROM prepared
      WHERE day >= date('now', '-90 days') AND tester = 0
      GROUP BY model, soc, device_type, resolution, fps, codec
     HAVING COUNT(*) >= 3
      ORDER BY model, resolution, fps, codec`
  ).all();
  return results;
}

function newCode() {
  let code = "";
  while (code.length < CODE_LENGTH) {
    const [b] = crypto.getRandomValues(new Uint8Array(1));
    // Descarta el resto para que todas las letras salgan igual de a menudo
    if (b < 256 - (256 % CODE_CHARS.length)) code += CODE_CHARS[b % CODE_CHARS.length];
  }
  return code;
}

async function saveReport(request, env) {
  if (env.REPORT_LIMIT && !(await env.REPORT_LIMIT.limit({ key: "reports" })).success) {
    return json({ error: "too many" }, 429);
  }
  const body = await readBody(request, MAX_REPORT_BODY);
  if (body instanceof Response) return body;
  const row = body ? clean(body, REPORT_FIELDS) : null;
  if (!row) return json({ error: "bad fields" }, 400);
  if (row.bad) return json({ error: "bad field", field: row.bad }, 400);

  const day = new Date().toISOString().slice(0, 10);
  const today = await env.DB.prepare("SELECT COUNT(*) AS n FROM reports WHERE day = ?").bind(day).first();
  if (today.n >= MAX_REPORTS_PER_DAY) return json({ error: "too many" }, 429);

  const code = newCode();
  const cols = ["code", "day", ...REPORT_COLUMNS];
  await env.DB.prepare(
    `INSERT INTO reports (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(code, day, ...REPORT_COLUMNS.map((c) => row[c])).run();
  return json({ ok: true, code, days: REPORT_DAYS });
}

// Los informes no son públicos: mismo token y mismo 404 que /v1/tester
async function readReports(request, env, code) {
  if (!(await hasToken(request, env))) return json({ error: "not found" }, 404);
  if (code) {
    const report = await env.DB.prepare("SELECT * FROM reports WHERE code = ?").bind(code.toUpperCase()).first();
    return report ? json(report) : json({ error: "not found" }, 404);
  }
  const { results } = await env.DB.prepare(
    `SELECT code, day, app_build, topic, model, device_type, tester, LENGTH(text) AS chars
       FROM reports ORDER BY rowid DESC LIMIT 200`
  ).all();
  return json({ days: REPORT_DAYS, reports: results });
}

// Instalaciones activas (sin aparatos de pruebas). Solo totales: nunca filas sueltas.
async function activeInstalls(env) {
  // Semanas de lunes a domingo: 'weekday 0' lleva al domingo y -6 días, al lunes
  const weeks = await env.DB.prepare(
    `SELECT date(day, 'weekday 0', '-6 days') AS week_start,
            SUM(new_week) AS installs,
            COUNT(*) AS daily_pings
       FROM pings
      WHERE tester = 0 AND day >= date('now', '-84 days')
      GROUP BY week_start ORDER BY week_start`
  ).all();
  const months = await env.DB.prepare(
    `SELECT substr(day, 1, 7) AS month, SUM(new_month) AS installs
       FROM pings
      WHERE tester = 0 AND day >= date('now', 'start of month', '-11 months')
      GROUP BY month ORDER BY month`
  ).all();
  // Por versión y tipo de aparato, en la última semana completa (lunes a domingo)
  const byVersion = await env.DB.prepare(
    `SELECT app_build, device_type, SUM(new_week) AS installs
       FROM pings
      WHERE tester = 0
        AND day BETWEEN date('now', 'weekday 0', '-13 days') AND date('now', 'weekday 0', '-7 days')
      GROUP BY app_build, device_type ORDER BY app_build DESC, device_type`
  ).all();
  const testers = await env.DB.prepare(
    `SELECT COUNT(*) AS pings FROM pings WHERE tester = 1 AND day >= date('now', '-90 days')`
  ).first();
  return {
    weeks: weeks.results,
    months: months.results,
    last_week: byVersion.results,
    tester_pings_90_days: testers ? testers.pings : 0,
  };
}

// «Un fotograma por refresco»: qué arreglaría sin ella, qué cuesta con ella y si quien la prueba la
// deja puesta. Cada cifra necesita 3 partidas (o 3 personas que la hayan probado); si no, null.
async function oneFramePerRefresh(env) {
  const models = await env.DB.prepare(
    `WITH s AS (
       SELECT *, shared_pct >= 0 AS off_ok,
              frame_pacing = '${ONE_REFRESH}' AND one_refresh_added_ms >= 0 AS on_ok
         FROM sessions
        WHERE day >= date('now', '-90 days') AND tester = 0
     ), g AS (
       SELECT model, soc, device_type, fps,
              SUM(off_ok) AS off_n, SUM(on_ok) AS on_n,
              AVG(CASE WHEN off_ok THEN shared_pct END) AS shared,
              -- El mismo 3 % con el que la app propone la opción (SHARED_REFRESH_PERCENT)
              SUM(CASE WHEN off_ok AND shared_pct >= 3 THEN 1 ELSE 0 END) AS over,
              AVG(CASE WHEN off_ok THEN decode_ms END) AS off_decode,
              AVG(CASE WHEN on_ok THEN one_refresh_added_ms END) AS added,
              AVG(CASE WHEN on_ok THEN decode_ms END) AS on_decode
         FROM s
        WHERE off_ok OR on_ok
        GROUP BY model, soc, device_type, fps
     )
     SELECT model, soc, device_type, fps,
            CASE WHEN off_n >= 3 THEN off_n END AS off_sessions,
            CASE WHEN off_n >= 3 THEN ROUND(shared, 1) END AS shared_pct,
            CASE WHEN off_n >= 3 THEN over END AS sessions_over_3_pct,
            CASE WHEN off_n >= 3 THEN ROUND(off_decode, 1) END AS off_decode_ms,
            CASE WHEN on_n >= 3 THEN on_n END AS on_sessions,
            CASE WHEN on_n >= 3 THEN ROUND(added, 1) END AS added_ms,
            CASE WHEN on_n >= 3 THEN ROUND(on_decode, 1) END AS on_decode_ms
       FROM g
      WHERE off_n >= 3 OR on_n >= 3
      ORDER BY model, fps`
  ).all();
  const use = `SUM(one_refresh_use = 'first') AS tried, SUM(one_refresh_use = 'kept') AS kept,
               SUM(one_refresh_use = 'dropped') AS dropped, SUM(one_refresh_use = 'dropped_later') AS dropped_later
          FROM sessions
         WHERE day >= date('now', '-90 days') AND tester = 0 AND one_refresh_use IS NOT NULL`;
  const useByModel = await env.DB.prepare(
    `SELECT model, soc, device_type, ${use}
      GROUP BY model, soc, device_type HAVING tried >= 3 ORDER BY tried DESC, model`
  ).all();
  const total = await env.DB.prepare(`SELECT ${use}`).first();
  return {
    models: models.results,
    use_total: total && total.tried >= 3 ? total : null,
    use_by_model: useByModel.results,
  };
}

async function summary(env) {
  // "groups" son las partidas sin las estadísticas en pantalla, porque dibujarlas suma latencia.
  // Casi todo el mundo las lleva puestas, así que esas van aparte en "groups_overlay".
  const groupsQuery = (overlay) => env.DB.prepare(
    `SELECT model, soc, device_type, resolution, fps, codec, network, frame_pacing,
            COUNT(*) AS sessions,
            ROUND(AVG(latency_ms), 1) AS latency_ms,
            ROUND(AVG(CASE WHEN shown_fps > 0 THEN shown_fps END), 1) AS shown_fps,
            ROUND(AVG(CASE WHEN rx_fps > 0 THEN rx_fps END), 1) AS rx_fps,
            ROUND(AVG(decode_ms), 1) AS decode_ms,
            ROUND(AVG(CASE WHEN peak_rx_fps > 0 THEN peak_rx_fps END), 1) AS peak_rx_fps,
            ROUND(AVG(CASE WHEN peak_shown_fps > 0 THEN peak_shown_fps END), 1) AS peak_shown_fps,
            ROUND(MIN(CASE WHEN display_hz > 0 THEN display_hz END), 1) AS display_hz_min,
            -- Mostrados / recibidos por partida, y cuántas partidas quedan por debajo del umbral
            -- del aviso de 60 fps (DEVICE_DROPS_RATIO = 0,80 en SessionStats.java)
            ROUND(AVG(CASE WHEN rx_fps > 0 AND shown_fps > 0 THEN MIN(1.0, shown_fps / rx_fps) END), 3) AS shown_rx_ratio,
            SUM(CASE WHEN rx_fps > 0 AND shown_fps > 0 AND shown_fps <= rx_fps * 0.8 THEN 1 ELSE 0 END) AS low_ratio_sessions,
            ROUND(AVG(lost_pct), 2) AS lost_pct
       FROM sessions
      WHERE day >= date('now', '-90 days') AND perf_overlay = ? AND tester = 0 AND frame_pacing <> '${ONE_REFRESH}'
      GROUP BY model, soc, device_type, resolution, fps, codec, network, frame_pacing
     HAVING COUNT(*) >= 3
      ORDER BY model, resolution, fps, codec, network, latency_ms`
  ).bind(overlay).all();
  const { results } = await groupsQuery(0);
  const { results: withOverlay } = await groupsQuery(1);
  const total = await env.DB.prepare(
    `SELECT COUNT(*) AS sessions, COUNT(DISTINCT model) AS models
       FROM sessions WHERE day >= date('now', '-90 days') AND tester = 0`
  ).first();
  const testerSessions = await env.DB.prepare(
    `SELECT COUNT(*) AS sessions FROM sessions WHERE day >= date('now', '-90 days') AND tester = 1`
  ).first();
  // Qué ajustes del decodificador van mejor en cada modelo (mismas reglas: 3 o más partidas)
  let bySettings = [];
  try {
    ({ results: bySettings } = await env.DB.prepare(
      `SELECT model, soc, device_type, codec, fps, ull, mtk_game, tight, lfr, async_dec, vsync_present, decoder,
              COUNT(*) AS sessions,
              ROUND(AVG(latency_ms), 1) AS latency_ms,
              ROUND(AVG(decode_ms), 1) AS decode_ms,
              ROUND(AVG(CASE WHEN shown_fps > 0 THEN shown_fps END), 1) AS shown_fps,
              ROUND(AVG(CASE WHEN rx_fps > 0 THEN rx_fps END), 1) AS rx_fps,
              ROUND(AVG(CASE WHEN rx_fps > 0 AND shown_fps > 0 THEN MIN(1.0, shown_fps / rx_fps) END), 3) AS shown_rx_ratio,
              ROUND(AVG(lost_pct), 2) AS lost_pct
         FROM sessions
        WHERE day >= date('now', '-90 days') AND perf_overlay = 0 AND tester = 0 AND ull IS NOT NULL
          AND frame_pacing <> '${ONE_REFRESH}'
        GROUP BY model, soc, device_type, codec, fps, ull, mtk_game, tight, lfr, async_dec, vsync_present, decoder
       HAVING COUNT(*) >= 3
        ORDER BY model, codec, fps, latency_ms`
    ).all());
  } catch {
    // Base de datos sin la migración 004
  }
  // Cuánto espera y cuánto salta «Equilibrado» en cada modelo, por ajuste y versión
  let bySync = [];
  try {
    ({ results: bySync } = await env.DB.prepare(
      `SELECT model, soc, app_build, fps, vsync_present, COUNT(*) AS sessions,
              ROUND(AVG(waited_pct), 1) AS waited_pct,
              ROUND(AVG(skipped_min), 1) AS skipped_min,
              SUM(duration_min) AS minutes
         FROM sessions
        WHERE day >= date('now', '-90 days') AND tester = 0 AND waited_pct >= 0
        GROUP BY model, soc, app_build, fps, vsync_present
       HAVING COUNT(*) >= 3
        ORDER BY model, fps, vsync_present, app_build`
    ).all());
  } catch {
    // Base de datos sin la migración 009
  }
  // Lo mismo por chip: para saber si un ajuste sirve a todas las teles con ese chip o solo a un modelo.
  // "models" dice de cuántos sale; con uno solo no prueba nada de los demás
  let bySyncChip = [];
  try {
    ({ results: bySyncChip } = await env.DB.prepare(
      `SELECT soc, device_type, fps, vsync_present, COUNT(*) AS sessions, COUNT(DISTINCT model) AS models,
              ROUND(AVG(waited_pct), 1) AS waited_pct,
              -- Lo que esa espera suma de media: un refresco por cada fotograma que espera
              ROUND(AVG(CASE WHEN display_hz > 0 THEN waited_pct * 10.0 / display_hz END), 1) AS wait_ms,
              ROUND(AVG(CASE WHEN skipped_min >= 0 THEN skipped_min END), 1) AS skipped_min,
              SUM(duration_min) AS minutes
         FROM sessions
        WHERE day >= date('now', '-90 days') AND tester = 0 AND waited_pct >= 0
        GROUP BY soc, device_type, fps, vsync_present
       HAVING COUNT(*) >= 3
        ORDER BY soc, fps, vsync_present`
    ).all());
  } catch {
    // Base de datos sin la migración 009
  }
  // Las mismas partidas separadas por versión y por si se jugó fuera de casa: con una red de por
  // medio o con otra versión, las medias de "groups" mezclan cosas distintas. Van aparte para que
  // "groups" no pierda los grupos que así se quedarían con menos de 3.
  const splitBy = async (column) => (await env.DB.prepare(
    `SELECT ${column}, model, device_type, resolution, fps, codec, frame_pacing, perf_overlay,
            COUNT(*) AS sessions,
            ROUND(AVG(latency_ms), 1) AS latency_ms,
            ROUND(AVG(CASE WHEN shown_fps > 0 THEN shown_fps END), 1) AS shown_fps,
            ROUND(AVG(CASE WHEN rx_fps > 0 THEN rx_fps END), 1) AS rx_fps,
            ROUND(AVG(lost_pct), 2) AS lost_pct,
            ROUND(SUM(CASE WHEN pauses >= 0 THEN pauses END) * 10.0 /
                  SUM(CASE WHEN pauses >= 0 THEN duration_min END), 1) AS pauses_10_min,
            -- De esos parones, qué parte llegó con fotogramas perdidos y qué parte ya venía del PC.
            -- Solo con las partidas que lo saben; el resto es retraso por el camino
            ROUND(SUM(CASE WHEN pauses_lost >= 0 THEN pauses_lost END) * 100.0 /
                  NULLIF(SUM(CASE WHEN pauses_lost >= 0 THEN pauses END), 0), 0) AS pauses_lost_pct,
            ROUND(SUM(CASE WHEN pauses_pc >= 0 THEN pauses_pc END) * 100.0 /
                  NULLIF(SUM(CASE WHEN pauses_pc >= 0 THEN pauses END), 0), 0) AS pauses_pc_pct,
            MAX(CASE WHEN pause_max_ms >= 0 THEN pause_max_ms END) AS pause_max_ms,
            ROUND(AVG(CASE WHEN rtt_ms >= 0 THEN rtt_ms END), 1) AS rtt_ms,
            ROUND(AVG(CASE WHEN rtt_var_ms >= 0 THEN rtt_var_ms END), 1) AS rtt_var_ms
       FROM sessions
      WHERE day >= date('now', '-90 days') AND tester = 0 AND ${column} IS NOT NULL
        AND frame_pacing <> '${ONE_REFRESH}'
      GROUP BY ${column}, model, device_type, resolution, fps, codec, frame_pacing, perf_overlay
     HAVING COUNT(*) >= 3
      ORDER BY model, resolution, fps, codec, frame_pacing, perf_overlay, ${column}`
  ).all()).results;
  let byVersion = [], byRemote = [], byChannel = [];
  try {
    byVersion = await splitBy("app_build");
    byRemote = await splitBy("remote");
    byChannel = await splitBy("channel");
  } catch {
    // Base de datos sin las migraciones 006 y 007
  }
  let oneRefresh = null;
  try {
    oneRefresh = await oneFramePerRefresh(env);
  } catch {
    // Base de datos sin la migración 008
  }
  let prepared = [];
  try {
    prepared = await preparedByModel(env);
  } catch {
    // Base de datos sin la migración 010
  }
  let active = null;
  try {
    active = await activeInstalls(env);
  } catch {
    // Sin la tabla pings (base de datos sin migrar): el resto del resumen sigue funcionando
  }
  return json({
    days: 90,
    generated: new Date().toISOString().slice(0, 10),
    total_sessions: total ? total.sessions : 0,
    total_models: total ? total.models : 0,
    tester_sessions: testerSessions ? testerSessions.sessions : 0,
    groups: results,
    groups_overlay: withOverlay,
    by_settings: bySettings,
    by_sync: bySync,
    by_sync_chip: bySyncChip,
    by_version: byVersion,
    by_remote: byRemote,
    by_channel: byChannel,
    one_frame_per_refresh: oneRefresh,
    prepared,
    active,
  });
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    try {
      if (pathname === "/v1/session" && request.method === "POST") return await saveSession(request, env);
      if (pathname === "/v1/prepare" && request.method === "POST") return await savePrepare(request, env);
      if (pathname === "/v1/ping" && request.method === "POST") return await savePing(request, env);
      if (pathname === "/v1/summary" && request.method === "GET") return await summary(env);
      if (pathname === "/v1/tester" && request.method === "GET") return await listTesterSessions(request, env);
      if (pathname === "/v1/report" && request.method === "POST") return await saveReport(request, env);
      const reports = pathname.match(/^\/v1\/reports(?:\/([A-Za-z0-9]{1,16}))?$/);
      if (reports && request.method === "GET") return await readReports(request, env, reports[1]);
      return json({ error: "not found" }, 404);
    } catch (e) {
      return json({ error: "server" }, 500);
    }
  },

  // Cada noche ([triggers] en wrangler.toml)
  async scheduled(event, env) {
    await env.DB.prepare(`DELETE FROM reports WHERE day < date('now', '-${REPORT_DAYS} days')`).run();
  },
};
