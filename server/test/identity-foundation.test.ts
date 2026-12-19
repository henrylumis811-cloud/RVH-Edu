import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

const migration = await readFile(join(process.cwd(), 'migrations/003_identity_sessions.sql'), 'utf8');
const auth = await readFile(join(process.cwd(), 'src/routes/auth.ts'), 'utf8');
const env = await readFile(join(process.cwd(), 'src/config/env.ts'), 'utf8');
const app = await readFile(join(process.cwd(), 'src/app.ts'), 'utf8');

test('password credentials store only scrypt hash and salt, not plaintext passwords', () => {
  assert.match(migration, /account_password_credentials/);
  assert.match(migration, /password_hash BYTEA NOT NULL/);
  assert.match(migration, /password_salt BYTEA NOT NULL/);
  assert.match(migration, /hash_algorithm TEXT NOT NULL DEFAULT 'scrypt'/);
  assert.doesNotMatch(migration, /password TEXT/i);
});

test('sessions persist token digests and support expiry and revocation', () => {
  assert.match(migration, /token_digest BYTEA NOT NULL UNIQUE/);
  assert.match(migration, /expires_at TIMESTAMPTZ NOT NULL/);
  assert.match(migration, /revoked_at TIMESTAMPTZ/);
  assert.match(auth, /createHash\('sha256'\)/);
  assert.match(auth, /s\.revoked_at IS NULL AND s\.expires_at > now\(\)/);
});

test('Root Admin provisioning requires one-time bootstrap secret and is serialized', () => {
  assert.match(auth, /x-rvh-bootstrap-secret/);
  assert.match(auth, /timingSafeEqual/);
  assert.match(auth, /pg_advisory_xact_lock/);
  assert.match(auth, /root_admin_already_provisioned/);
  assert.match(auth, /Initial Root Admin provisioned/);
});

test('authentication routes are registered and do not accept client-supplied roles', () => {
  assert.match(app, /registerAuthRoutes/);
  assert.match(auth, /\/api\/v1\/auth\/root\/provision/);
  assert.match(auth, /\/api\/v1\/auth\/login/);
  assert.match(auth, /\/api\/v1\/auth\/me/);
  assert.match(auth, /\/api\/v1\/auth\/logout/);
  assert.doesNotMatch(auth, /request\.body\.role|parsed\.data\.role/);
});

test('bootstrap secret is optional so it can be removed after initial provisioning', () => {
  assert.match(env, /ROOT_BOOTSTRAP_SECRET: z\.string\(\)\.min\(32\)\.optional\(\)/);
  assert.doesNotMatch(env, /ROOT_BOOTSTRAP_SECRET is required in production/);
});


test('account session management is owner-scoped and revocable', () => {
  assert.match(auth, /\/api\/v1\/auth\/sessions'/);
  assert.match(auth, /WHERE account_id = \$1 AND revoked_at IS NULL AND expires_at > now\(\)/);
  assert.match(auth, /\/api\/v1\/auth\/sessions\/:id/);
  assert.match(auth, /WHERE id = \$1 AND account_id = \$2/);
  assert.match(auth, /\/api\/v1\/auth\/sessions\/revoke-others/);
  assert.match(auth, /token_digest <> \$2/);
  assert.match(auth, /account\.session\.revoked/);
  assert.match(auth, /account\.sessions\.other_devices_revoked/);
});

test('password changes verify the current password and preserve only the active session', () => {
  assert.match(auth, /\/api\/v1\/auth\/password\/change/);
  assert.match(auth, /FOR UPDATE/);
  assert.match(auth, /current_password_incorrect/);
  assert.match(auth, /password_changed_at = now\(\)/);
  assert.match(auth, /account\.password\.changed/);
  assert.match(auth, /token_digest <> \$2/);
});


test('authenticated workspace directory is membership-scoped and separates personal and school workspaces', () => {
  assert.match(auth, /\/api\/v1\/auth\/workspaces/);
  assert.match(auth, /m\.account_id = \$1 AND m\.status = 'active' AND w\.status = 'active'/);
  assert.match(auth, /LEFT JOIN school_profiles/);
  assert.match(auth, /workspace_type = 'personal'/);
  assert.match(auth, /workspace_type === 'school'/);
});

test('initial Root Admin receives a personal workspace at provisioning', () => {
  assert.match(auth, /Initial Root Admin provisioned/);
  assert.match(auth, /INSERT INTO workspaces\(workspace_type, name, country_code, created_by\)/);
  assert.match(auth, /INSERT INTO workspace_memberships\(workspace_id, account_id, role, status\)/);
});
