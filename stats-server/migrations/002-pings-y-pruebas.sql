-- 17/12/2026: instalaciones activas y aparatos de pruebas.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo:
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/002-pings-y-pruebas.sql --yes
ALTER TABLE sessions ADD COLUMN tester INTEGER NOT NULL DEFAULT 0;
-- fps que llegan del PC (PR 50). NULL en envíos de versiones que no lo mandan.
ALTER TABLE sessions ADD COLUMN rx_fps REAL;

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
