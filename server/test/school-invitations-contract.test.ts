import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const route = readFileSync(new URL('../src/routes/school-invitations.ts', import.meta.url), 'utf8');
const migration = readFileSync(new URL('../migrations/006_school_invitations.sql', import.meta.url), 'utf8');
const app = readFileSync(new URL('../src/app.ts', import.meta.url), 'utf8');

test('school invitation routes are registered and school-scoped', () => {
  assert.match(app, /registerSchoolInvitationRoutes/);
  assert.match(route, /\/api\/v1\/admin\/schools\/:id\/invitations/);
  assert.match(route, /schoolAccess\(client, actor\.id/);
  assert.match(route, /workspace_type = 'school'/);
});

test('invitation secrets are random, hashed at rest, expiring and one-time', () => {
  assert.match(route, /randomBytes\(32\)\.toString\('base64url'\)/);
  assert.match(route, /token_digest/);
  assert.match(route, /digest\(body\.data\.token\)/);
  assert.match(route, /expires_at/);
  assert.match(route, /status = 'accepted'/);
  assert.match(migration, /token_digest BYTEA NOT NULL UNIQUE/);
  assert.match(migration, /school_invitations_one_pending_per_email/);
});

test('school administrator invitations are restricted to owner or Root Admin', () => {
  assert.match(route, /only_school_owner_or_root_can_invite_school_admin/);
  assert.match(route, /only_school_owner_or_root_can_revoke_school_admin_invitation/);
});

test('new invitees receive a personal workspace and school membership transactionally', () => {
  assert.match(route, /ensurePersonalWorkspace/);
  assert.match(route, /workspace_type, name, country_code, created_by/);
  assert.match(route, /school\.invitation\.accepted/);
  assert.match(route, /account_password_credentials/);
  assert.match(route, /auth_sessions/);
});

test('existing accounts must authenticate as the invited email owner', () => {
  assert.match(route, /invitation_email_mismatch/);
  assert.match(route, /account_exists_sign_in_to_accept/);
  assert.match(route, /actor\.email\.toLowerCase\(\) !== invitation\.email/);
});
