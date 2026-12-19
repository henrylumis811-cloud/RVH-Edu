import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const route = readFileSync(resolve('src/routes/platform-admin.ts'), 'utf8');
const migration = readFileSync(resolve('migrations/004_platform_admin_governance.sql'), 'utf8');
const app = readFileSync(resolve('src/app.ts'), 'utf8');

test('platform administrator routes expose list, grant and revoke operations', () => {
  assert.match(route, /app\.get\('\/api\/v1\/admin\/platform-admins'/);
  assert.match(route, /app\.post\('\/api\/v1\/admin\/platform-admins'/);
  assert.match(route, /app\.delete\('\/api\/v1\/admin\/platform-admins\/:id'/);
});

test('delegated roles exclude root_admin and require a reason', () => {
  assert.doesNotMatch(route.match(/const delegableRoles = \[([\s\S]*?)\] as const/)?.[1] ?? '', /root_admin/);
  assert.match(route, /reason: z\.string\(\)\.trim\(\)\.min\(3\)\.max\(500\)/);
});

test('grant and revoke operations re-check active Root Admin inside a transaction', () => {
  assert.equal((route.match(/pg_advisory_xact_lock\(hashtext\('rvh_edu_platform_admin_governance'\)\)/g) ?? []).length, 2);
  assert.equal((route.match(/role = 'root_admin' AND status = 'active'/g) ?? []).length >= 2, true);
  assert.match(route, /granted_by_account_id/);
  assert.match(route, /revoked_by_account_id/);
});

test('database guard prevents delegated self-grants, root revocation and grant deletion', () => {
  assert.match(migration, /Only the active Root Admin may grant platform roles/);
  assert.match(migration, /Only the active Root Admin may revoke platform roles/);
  assert.match(migration, /Root Admin grant cannot be deleted/);
  assert.match(migration, /Delegated grant identity and grant details are immutable/);
});

test('platform admin routes are registered by the API app', () => {
  assert.match(app, /registerPlatformAdminRoutes/);
});
