import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

const migration = await readFile(join(process.cwd(), 'migrations/002_platform_admin_roles.sql'), 'utf8');

test('platform administration is separate from school workspace roles', () => {
  assert.match(migration, /CREATE TABLE platform_admin_roles/);
  assert.match(migration, /School-level roles remain in workspace_memberships/);
});

test('Root Admin is unique and cannot be self-assigned through a client role field', () => {
  assert.match(migration, /role = 'root_admin' AND status = 'active'/);
  assert.match(migration, /CREATE UNIQUE INDEX platform_admin_single_root_idx/);
  assert.match(migration, /granted_by_account_id UUID REFERENCES accounts\(id\)/);
});

test('admin grants and revocations retain accountable reasons and actors', () => {
  assert.match(migration, /grant_reason TEXT NOT NULL/);
  assert.match(migration, /revoked_by_account_id UUID REFERENCES accounts\(id\)/);
  assert.match(migration, /revoke_reason TEXT/);
  assert.match(migration, /status = 'revoked' AND revoked_at IS NOT NULL/);
});

test('only one active grant per account and role is allowed', () => {
  assert.match(migration, /CREATE UNIQUE INDEX platform_admin_active_role_idx/);
  assert.match(migration, /ON platform_admin_roles\(account_id, role\)/);
});
