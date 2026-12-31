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
  frame_pacing  TEXT    NOT NULL,  -- balanced, latency, latency-one, warp, ...
  network       TEXT    NOT NULL,  -- wifi, ethernet, mobile, other
  remote        INTEGER NOT NULL,  -- 1 = fuera de casa
  perf_overlay  INTEGER NOT NULL,  -- 1 = con las estadísticas en pantalla (añaden latencia)
  latency_ms    REAL    NOT NULL,  -- llegada del fotograma -> pantalla (media de la partida)
  decode_ms     INTEGER NOT NULL,
  shown_fps     REAL    NOT NULL,  -- -1 si el aparato no lo informa
  lost_pct      REAL    NOT NULL,
  duration_min  INTEGER NOT NULL,
  tester        INTEGER NOT NULL DEFAULT 0,  -- 1 = aparato de pruebas: no cuenta en el resumen
  rx_fps        REAL,                        -- fps que llegan del PC; NULL si la versión no lo manda
  peak_rx_fps   REAL,                        -- percentil 90 por segundo mientras llega vídeo
  peak_shown_fps REAL,                       -- lo mismo, de los mostrados
  display_hz    REAL,                        -- Hz de la pantalla: al terminar o, desde la 006, casi toda la partida
  ull           INTEGER,                     -- ajustes del decodificador (migración 004); NULL = no los manda
  mtk_game      INTEGER,
  tight         INTEGER,
  lfr           INTEGER,
  async_dec     INTEGER,
  vsync_present TEXT,
  decoder       TEXT,
  pauses        INTEGER,                     -- parones de 100 ms o más (migración 006); NULL o -1 = no se sabe
  pauses_lost   INTEGER,                     -- de ellos, con fotogramas perdidos (migración 007)
  pauses_pc     INTEGER,                     -- de ellos, los que ya venían del PC
  pause_max_ms  INTEGER,                     -- el más largo
  rtt_ms        INTEGER,                     -- ida y vuelta de la red con el PC: media, máxima y variación
  rtt_max_ms    INTEGER,
  rtt_var_ms    REAL,
  channel       TEXT,                        -- stable, testing o lunimbo120
  shared_pct    REAL,                        -- «Un fotograma por refresco» quitada: % que choca (migración 008)
  one_refresh_added_ms REAL,                 -- puesta (frame_pacing = latency-one): retardo medio que añade
  one_refresh_use TEXT,                      -- first, kept, dropped, dropped_later; NULL casi siempre
  waited_pct    REAL,                        -- % de fotogramas que esperó un refresco más (migración 009); -1 = no actuaba
  skipped_min   REAL                         -- saltados por cada 3.600 fotogramas (un minuto a 60 fps)
);
CREATE INDEX IF NOT EXISTS sessions_model ON sessions (model, frame_pacing);
CREATE INDEX IF NOT EXISTS sessions_day ON sessions (day);

-- Un aviso al día como mucho por instalación con la casilla marcada: "Diana se usó hoy".
-- Sin ningún identificador: las instalaciones activas salen de new_week / new_month.
CREATE TABLE IF NOT EXISTS pings (
  day          TEXT    NOT NULL,  -- AAAA-MM-DD
  schema       INTEGER NOT NULL,
  app_build    INTEGER NOT NULL,
  device_type  TEXT    NOT NULL,  -- phone, tablet, tv, firetv
  new_week     INTEGER NOT NULL,  -- 1 = primer aviso de esta instalación esta semana
  new_month    INTEGER NOT NULL,  -- 1 = primer aviso de esta instalación este mes
  tester       INTEGER NOT NULL   -- 1 = aparato de pruebas: no cuenta en el resumen
);
CREATE INDEX IF NOT EXISTS pings_day ON pings (day);

-- Informes que el usuario decide enviar (migración 005). Solo se leen con TESTER_TOKEN.
CREATE TABLE IF NOT EXISTS reports (
  code         TEXT    PRIMARY KEY,  -- código corto al azar que ve el usuario (p. ej. K7MX4Q)
  day          TEXT    NOT NULL,     -- AAAA-MM-DD; se borra a los 90 días
  schema       INTEGER NOT NULL,
  app_build    INTEGER NOT NULL,
  topic        TEXT    NOT NULL,     -- good, stutter, latency, crash, av, other
  model        TEXT    NOT NULL,
  device_type  TEXT    NOT NULL,     -- phone, tablet, tv, firetv
  tester       INTEGER NOT NULL,     -- 1 = aparato de pruebas
  text         TEXT    NOT NULL      -- el mismo texto que el usuario ha visto antes de enviarlo
);
CREATE INDEX IF NOT EXISTS reports_day ON reports (day);

-- Resultado de «Preparar este aparato» que la persona acepta compartir (migración 010)
CREATE TABLE IF NOT EXISTS prepared (
  day TEXT NOT NULL,
  schema INTEGER NOT NULL,
  app_build INTEGER NOT NULL,
  manufacturer TEXT NOT NULL,
  model TEXT NOT NULL,
  soc TEXT NOT NULL,
  device_type TEXT NOT NULL,
  android_sdk INTEGER NOT NULL,
  resolution TEXT NOT NULL,
  fps INTEGER NOT NULL,
  codec TEXT NOT NULL,
  decoder TEXT,
  network TEXT NOT NULL,
  rx_fps REAL,
  lost_pct REAL NOT NULL,
  decode_ms INTEGER NOT NULL,
  display_hz REAL,
  tester INTEGER NOT NULL,
  net_verdict TEXT NOT NULL,
  net_ms INTEGER NOT NULL,
  net_delays INTEGER NOT NULL,
  latency_ms REAL,
  latency_rough INTEGER,
  one_per_refresh_ms REAL,
  one_per_refresh_rough INTEGER,
  intermediate_ms REAL,
  intermediate_rough INTEGER,
  patient_ms REAL,
  patient_rough INTEGER,
  always_ms REAL,
  always_rough INTEGER,
  used TEXT NOT NULL,
  proposed TEXT NOT NULL,
  applied TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS prepared_day ON prepared (day);
