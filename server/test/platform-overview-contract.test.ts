import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const route = readFileSync(resolve('src/routes/platform-overview.ts'), 'utf8');
const app = readFileSync(resolve('src/app.ts'), 'utf8');
const migration = readFileSync(resolve('migrations/015_platform_activity_index.sql'), 'utf8');

test('platform overview is a server-authenticated Root Admin endpoint', () => {
  assert.match(route, /authenticateRequest\(request\)/);
  assert.match(route, /role = 'root_admin' AND status = 'active'/);
  assert.match(route, /root_admin_required/);
  assert.match(app, /registerPlatformOverviewRoutes/);
});

test('platform overview reports database-backed counts, not client estimates', () => {
  for (const table of ['accounts', 'auth_sessions', 'workspaces', 'workspace_memberships', 'learning_resources', 'subscriptions', 'audit_events']) {
    assert.match(route, new RegExp(`FROM ${table}`));
  }
  assert.match(route, /active_users_30d/);
  assert.match(route, /ORDER BY e\.created_at DESC/);
  assert.match(route, /LIMIT 25/);
});

test('global audit feed has a newest-first index', () => {
  assert.match(migration, /audit_events_global_time_idx/);
  assert.match(migration, /ON audit_events\(created_at DESC\)/);
});
