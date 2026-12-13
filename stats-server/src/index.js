// Receptor de las estadísticas anónimas de Diana.
//
// POST /v1/session  -> guarda una partida (lo que manda AnonymousStats.java)
// GET  /v1/summary  -> medias por modelo y ajuste, solo grupos con 3 o más partidas (público:
//                      nunca devuelve filas sueltas; lo lee cada semana .github/workflows/stats-summary.yml)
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
};
const COLUMNS = Object.keys(FIELDS);

function clean(body) {
  const row = {};
  for (const [name, f] of Object.entries(FIELDS)) {
    const v = body[name];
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

async function saveSession(request, env) {
  const len = Number(request.headers.get("content-length") || "0");
  if (len > MAX_BODY) return json({ error: "too big" }, 413);
  const text = await request.text();
  if (text.length > MAX_BODY) return json({ error: "too big" }, 413);
  let body;
  try {
    body = JSON.parse(text);
  } catch {
    return json({ error: "bad json" }, 400);
  }
  const row = body && typeof body === "object" ? clean(body) : null;
  if (!row) return json({ error: "bad fields" }, 400);

  const day = new Date().toISOString().slice(0, 10);
  const cols = ["day", ...COLUMNS];
  await env.DB.prepare(
    `INSERT INTO sessions (${cols.join(", ")}) VALUES (${cols.map(() => "?").join(", ")})`
  ).bind(day, ...COLUMNS.map((c) => row[c])).run();
  return json({ ok: true });
}

async function summary(env) {
  // Only sessions without the on-screen stats: drawing them adds latency
  const { results } = await env.DB.prepare(
    `SELECT model, soc, device_type, resolution, fps, codec, network, frame_pacing,
            COUNT(*) AS sessions,
            ROUND(AVG(latency_ms), 1) AS latency_ms,
            ROUND(AVG(CASE WHEN shown_fps > 0 THEN shown_fps END), 1) AS shown_fps,
            ROUND(AVG(lost_pct), 2) AS lost_pct
       FROM sessions
      WHERE day >= date('now', '-90 days') AND perf_overlay = 0
      GROUP BY model, soc, device_type, resolution, fps, codec, network, frame_pacing
     HAVING COUNT(*) >= 3
      ORDER BY model, resolution, fps, codec, network, latency_ms`
  ).all();
  const total = await env.DB.prepare(
    `SELECT COUNT(*) AS sessions, COUNT(DISTINCT model) AS models
       FROM sessions WHERE day >= date('now', '-90 days')`
  ).first();
  return json({
    days: 90,
    generated: new Date().toISOString().slice(0, 10),
    total_sessions: total ? total.sessions : 0,
    total_models: total ? total.models : 0,
    groups: results,
  });
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    try {
      if (pathname === "/v1/session" && request.method === "POST") return await saveSession(request, env);
      if (pathname === "/v1/summary" && request.method === "GET") return await summary(env);
      return json({ error: "not found" }, 404);
    } catch (e) {
      return json({ error: "server" }, 500);
    }
  },
};
