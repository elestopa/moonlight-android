-- De dónde vienen los parones, retardo de la red con el PC y canal de actualizaciones de cada partida.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo (si no, los envíos fallan):
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/007-origen-parones.sql --yes
-- NULL en las partidas que no lo mandan; -1 si el aparato no lo sabe.
ALTER TABLE sessions ADD COLUMN pauses_lost INTEGER;
ALTER TABLE sessions ADD COLUMN pauses_pc INTEGER;
ALTER TABLE sessions ADD COLUMN pause_max_ms INTEGER;
ALTER TABLE sessions ADD COLUMN rtt_ms INTEGER;
ALTER TABLE sessions ADD COLUMN rtt_max_ms INTEGER;
ALTER TABLE sessions ADD COLUMN rtt_var_ms REAL;
ALTER TABLE sessions ADD COLUMN channel TEXT;
