-- Authentication credentials and revocable opaque sessions.
-- Passwords are never stored in plaintext; session tokens are stored only as SHA-256 digests.
CREATE TABLE account_password_credentials (
  account_id UUID PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
  password_hash BYTEA NOT NULL,
  password_salt BYTEA NOT NULL,
  hash_algorithm TEXT NOT NULL DEFAULT 'scrypt' CHECK (hash_algorithm = 'scrypt'),
  password_changed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  failed_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
  locked_until TIMESTAMPTZ
);

CREATE TABLE auth_sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  token_digest BYTEA NOT NULL UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  last_used_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  revoked_at TIMESTAMPTZ,
  device_label TEXT,
  CHECK (expires_at > created_at)
);
CREATE INDEX auth_sessions_account_active_idx
  ON auth_sessions(account_id, expires_at)
  WHERE revoked_at IS NULL;
CREATE INDEX auth_sessions_expiry_idx ON auth_sessions(expires_at);

CREATE UNIQUE INDEX accounts_email_case_insensitive_unique
  ON accounts(lower(email))
  WHERE email IS NOT NULL;

COMMENT ON TABLE account_password_credentials IS
  'Scrypt password credentials. Password material is never returned by API queries.';
COMMENT ON TABLE auth_sessions IS
  'Opaque bearer sessions. Only SHA-256 token digests are persisted; sessions are individually revocable.';
