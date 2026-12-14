-- Una fila por partida enviada. Sin IP, sin nombre de PC, sin juegos, sin identificadores.
-- Solo el día (no la hora) en que llegó.
CREATE TABLE IF NOT EXISTS sessions (
  day           TEXT    NOT NULL,  -- AAAA-MM-DD
  schema        INTEGER NOT NULL,
  app_version   TEXT    NOT NULL,
  app_build     INTEGER NOT NULL,
  manufacturer  TEXT    NOT NULL,
  model         TEXT    NOT NULL,
  soc           TEXT    NOT NULL,
  device_type   TEXT    NOT NULL,  -- phone, tablet, tv, firetv
  android_sdk   INTEGER NOT NULL,
  resolution    TEXT    NOT NULL,  -- 1920x1080
  fps           INTEGER NOT NULL,
  codec         TEXT    NOT NULL,  -- H.264, HEVC, AV1 (+ HDR)
  bitrate_kbps  INTEGER NOT NULL,
  frame_pacing  TEXT    NOT NULL,  -- balanced, latency, warp, ...
  network       TEXT    NOT NULL,  -- wifi, ethernet, mobile, other
  remote        INTEGER NOT NULL,  -- 1 = fuera de casa
  perf_overlay  INTEGER NOT NULL,  -- 1 = con las estadísticas en pantalla (añaden latencia)
  latency_ms    REAL    NOT NULL,  -- llegada del fotograma -> pantalla (media de la partida)
  decode_ms     INTEGER NOT NULL,
  shown_fps     REAL    NOT NULL,  -- -1 si el aparato no lo informa
  lost_pct      REAL    NOT NULL,
  duration_min  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS sessions_model ON sessions (model, frame_pacing);
CREATE INDEX IF NOT EXISTS sessions_day ON sessions (day);
