CREATE TABLE IF NOT EXISTS client_auth_challenge (
    id_challenge INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email_normalized VARCHAR(255) NOT NULL,
    code_hash VARCHAR(100) NOT NULL,
    ip_hash CHAR(64) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    invalidated_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_client_auth_challenge_email_created
    ON client_auth_challenge (email_normalized, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_client_auth_challenge_ip_created
    ON client_auth_challenge (ip_hash, created_at DESC);

CREATE TABLE IF NOT EXISTS client_web_session (
    token_hash CHAR(64) PRIMARY KEY,
    customer_id INTEGER NOT NULL REFERENCES customer(id_customer),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_client_web_session_customer_expiry
    ON client_web_session (customer_id, expires_at);
