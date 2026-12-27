-- «Un fotograma por refresco»: fotogramas que chocan sin ella, retardo que añade y si quien la prueba la deja.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo (si no, los envíos fallan):
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/008-fotograma-por-refresco.sql --yes
-- NULL en las partidas que no lo mandan; -1 si el aparato no lo sabe.
ALTER TABLE sessions ADD COLUMN shared_pct REAL;
ALTER TABLE sessions ADD COLUMN one_refresh_added_ms REAL;
ALTER TABLE sessions ADD COLUMN one_refresh_use TEXT;
