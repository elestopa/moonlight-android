-- Número de parones (100 ms o más sin imagen nueva) de cada partida. Solo cuántos, no cuándo.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo (si no, los envíos fallan):
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/006-parones.sql --yes
-- NULL o -1 en las partidas que no lo mandan.
ALTER TABLE sessions ADD COLUMN pauses INTEGER;
