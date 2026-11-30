-- SQLite schema. Every statement is idempotent, so it is safe to run on each startup.
-- Column names follow Spring Boot's default naming (firstName -> first_name).

CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    first_name    TEXT    NOT NULL,
    last_name     TEXT    NOT NULL,
    email         TEXT    NOT NULL UNIQUE,
    password      TEXT    NOT NULL,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    token_version INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS user_authorities (
    user_id   INTEGER NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    authority TEXT    NOT NULL,
    UNIQUE (user_id, authority)
);

-- A practice session (csTimer's session dropdown). Deleting a user deletes their sessions.
CREATE TABLE IF NOT EXISTS solve_sessions (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       TEXT      NOT NULL,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    UNIQUE (user_id, name)
);

-- One solve. time_ms is the raw time; the +2 penalty is applied when displaying and in statistics.
CREATE TABLE IF NOT EXISTS solves (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id INTEGER   NOT NULL REFERENCES solve_sessions (id) ON DELETE CASCADE,
    time_ms    INTEGER   NOT NULL CHECK (time_ms >= 0),
    penalty    TEXT      NOT NULL DEFAULT 'NONE' CHECK (penalty IN ('NONE', 'PLUS_TWO', 'DNF')),
    scramble   TEXT      NOT NULL,
    comment    TEXT,
    solved_at  TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_solves_session_solved_at ON solves (session_id, solved_at);

-- One row per user. active_session_id is cleared (not deleted) if that session is removed.
CREATE TABLE IF NOT EXISTS user_settings (
    user_id                 INTEGER PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    inspection_enabled      BOOLEAN NOT NULL DEFAULT 0,
    hide_time_while_running BOOLEAN NOT NULL DEFAULT 0,
    time_precision          INTEGER NOT NULL DEFAULT 2 CHECK (time_precision IN (2, 3)),
    active_session_id       INTEGER REFERENCES solve_sessions (id) ON DELETE SET NULL
);
