-- Apply once to an existing database before deploying mobile account support.
BEGIN;

CREATE TABLE IF NOT EXISTS client_accounts (
    id_client BIGINT PRIMARY KEY REFERENCES clients(id_client) ON DELETE CASCADE,
    email_normalized VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS client_sessions (
    token_hash CHAR(64) PRIMARY KEY,
    id_client BIGINT NOT NULL REFERENCES clients(id_client) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_client_sessions_client ON client_sessions (id_client, expires_at DESC);

ALTER TABLE commandes
    ADD COLUMN IF NOT EXISTS id_client BIGINT REFERENCES clients(id_client) ON DELETE SET NULL;

COMMIT;
