-- Rebuild users with case-sensitive username uniqueness.
-- Preserve existing accounts and active sessions.
CREATE TABLE users_new (
  id TEXT PRIMARY KEY,
  username TEXT NOT NULL UNIQUE COLLATE BINARY,
  password_salt TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  created_at INTEGER NOT NULL
);

INSERT INTO users_new (id, username, password_salt, password_hash, created_at)
SELECT id, username, password_salt, password_hash, created_at FROM users;

CREATE TABLE sessions_backup (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users_new(id) ON DELETE CASCADE,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

INSERT INTO sessions_backup (token_hash, user_id, expires_at, created_at)
SELECT token_hash, user_id, expires_at, created_at FROM sessions;

DROP TABLE sessions;
DROP TABLE users;

ALTER TABLE users_new RENAME TO users;

CREATE TABLE sessions (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);

INSERT INTO sessions (token_hash, user_id, expires_at, created_at)
SELECT token_hash, user_id, expires_at, created_at FROM sessions_backup;

DROP TABLE sessions_backup;

CREATE INDEX idx_sessions_user ON sessions(user_id);
CREATE INDEX idx_sessions_expiry ON sessions(expires_at);
