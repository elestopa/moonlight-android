-- 21/12/2026: informes que el usuario decide enviar desde "Enviar un informe" (antes iban a dpaste.com).
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo:
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/005-informes.sql --yes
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
