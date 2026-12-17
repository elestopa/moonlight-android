-- Aviso de 60 fps (Dimensity 7300): picos por segundo y Hz reales de la pantalla.
-- Se aplica una sola vez, ANTES de publicar el Worker nuevo (si no, los envíos fallan):
--   npx --yes wrangler@4 d1 execute diana-stats --remote --file=migrations/003-picos-y-hz.sql --yes
-- Las versiones de la app que ya mandan estos campos funcionan con el Worker viejo: los ignora.
ALTER TABLE sessions ADD COLUMN peak_rx_fps REAL;
ALTER TABLE sessions ADD COLUMN peak_shown_fps REAL;
ALTER TABLE sessions ADD COLUMN display_hz REAL;
