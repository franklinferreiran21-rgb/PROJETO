-- Nickname chosen after Google authentication. Keep exact-case uniqueness.
ALTER TABLE users ADD COLUMN player_nick TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_player_nick
  ON users(player_nick COLLATE BINARY)
  WHERE player_nick IS NOT NULL;
