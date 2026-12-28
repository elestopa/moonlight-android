-- «Equilibrado» sincronizado con la pantalla: fotogramas que esperan un refresco más y los que se saltan.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo (si no, los envíos fallan):
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/009-espera-pantalla.sql --yes
-- La 008 es la de «Un fotograma por refresco»; van juntas en el mismo cambio y el orden entre las dos da igual.
-- NULL en las partidas que no lo mandan; -1 si no estaba en marcha.
ALTER TABLE sessions ADD COLUMN waited_pct REAL;
ALTER TABLE sessions ADD COLUMN skipped_min REAL;
