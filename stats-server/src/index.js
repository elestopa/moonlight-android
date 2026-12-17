// Receptor de las estadísticas anónimas de Diana.
//
// POST /v1/session  -> guarda una partida (lo que manda AnonymousStats.java)
// POST /v1/ping     -> "esta instalación se usó hoy": como mucho uno al día por aparato, sin ID
// GET  /v1/summary  -> medias por modelo y ajuste, solo grupos con 3 o más partidas, y los
//                      totales de instalaciones activas (público: nunca devuelve filas sueltas;
//                      lo lee cada semana .github/workflows/stats-summary.yml)
//
// Los envíos de aparatos marcados "de pruebas" (los del desarrollador) se guardan pero no cuentan
// en el resumen: solo aparecen como un total aparte.
//
// No lee ni guarda la IP (CF-Connecting-IP) ni ninguna otra cabecera, y no pone cookies.

const MAX_BODY = 2048;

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

function clean(body, fields = FIELDS) {
  const row = {};
  for (const [name, f] of Object.entries(fields)) {
    const v = body[name];
    if (v === undefined && f.optional) {
      row[name] = f.missing;
      continue;
    }
    switch (f.type) {
      case "int":
        if (!Number.isInteger(v) || v < f.min || v > f.max) return null;
        row[name] = v;
        break;
      case "num":
        if (typeof v !== "number" || !Number.isFinite(v) || v < f.min || v > f.max) return null;
        row[name] = v;
        break;
      case "bool":
        if (typeof v !== "boolean") return null;
        row[name] = v ? 1 : 0;
        break;
      case "enum":
        if (!f.values.includes(v)) return null;
        row[name] = v;
        break;
      default: // text
        if (typeof v !== "string" || v.length === 0 || v.length > f.maxLen) return null;
        if (f.pattern && !f.pattern.test(v)) return null;
        row[name] = v;
    }
  }
  return row;
}

function json(data, status = 200) {
  return new Response(JSON.stringify(data, null, 1), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

async function readBody(request) {
  const len = Number(request.headers.get("content-length") || "0");
  if (len > MAX_BODY) return json({ error: "too big" }, 413);
  const text = await request.text();
  if (text.length > MAX_BODY) return json({ error: "too big" }, 413);
  try {
    const body = JSON.parse(text);
    return body && typeof body === "object" ? body : null;
  } catch {
    return null;
  }
}

async function saveSession(request, env) {
  const body = await readBody(request);
  if (body instanceof Response) return body;
  const row = body ? clean(body) : null;
  if (!row) return json({ error: "bad fields" }, 400);

  const day = new Date().toISOString().slice(0, 10);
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

  const day = new Date().toISOString().slice(0, 10);
  const cols = ["day", ...PING_COLUMNS];
  await env.DB.prepare(
    `INSERT INTO pings (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(day, ...PING_COLUMNS.map((c) => row[c])).run();
  return json({ ok: true });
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

async function summary(env) {
  // Only sessions without the on-screen stats: drawing them adds latency
  const { results } = await env.DB.prepare(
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
      WHERE day >= date('now', '-90 days') AND perf_overlay = 0 AND tester = 0
      GROUP BY model, soc, device_type, resolution, fps, codec, network, frame_pacing
     HAVING COUNT(*) >= 3
      ORDER BY model, resolution, fps, codec, network, latency_ms`
  ).all();
  const total = await env.DB.prepare(
    `SELECT COUNT(*) AS sessions, COUNT(DISTINCT model) AS models
       FROM sessions WHERE day >= date('now', '-90 days') AND tester = 0`
  ).first();
  const testerSessions = await env.DB.prepare(
    `SELECT COUNT(*) AS sessions FROM sessions WHERE day >= date('now', '-90 days') AND tester = 1`
  ).first();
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
    active,
  });
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    try {
      if (pathname === "/v1/session" && request.method === "POST") return await saveSession(request, env);
      if (pathname === "/v1/ping" && request.method === "POST") return await savePing(request, env);
      if (pathname === "/v1/summary" && request.method === "GET") return await summary(env);
      return json({ error: "not found" }, 404);
    } catch (e) {
      return json({ error: "server" }, 500);
    }
  },
};
