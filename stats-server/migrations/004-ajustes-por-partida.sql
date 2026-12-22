-- Ajustes del decodificador de cada partida, para ver qué va mejor en cada modelo.
-- NULL en las partidas de versiones que no los mandan.
ALTER TABLE sessions ADD COLUMN ull INTEGER;
ALTER TABLE sessions ADD COLUMN mtk_game INTEGER;
ALTER TABLE sessions ADD COLUMN tight INTEGER;
ALTER TABLE sessions ADD COLUMN lfr INTEGER;
ALTER TABLE sessions ADD COLUMN async_dec INTEGER;
ALTER TABLE sessions ADD COLUMN vsync_present TEXT;
ALTER TABLE sessions ADD COLUMN decoder TEXT;
