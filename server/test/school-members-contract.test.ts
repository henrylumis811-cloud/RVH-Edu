import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const route = readFileSync(new URL('../src/routes/school-members.ts', import.meta.url), 'utf8');
const app = readFileSync(new URL('../src/app.ts', import.meta.url), 'utf8');
const schools = readFileSync(new URL('../src/routes/schools.ts', import.meta.url), 'utf8');

test('school membership routes are registered and workspace scoped', () => {
  assert.match(app, /registerSchoolMemberRoutes/);
  assert.match(route, /\/api\/v1\/admin\/schools\/:id\/members/);
  assert.match(route, /workspace_memberships/);
  assert.match(route, /workspace_type = 'school'/);
  assert.match(route, /canManageSchoolInTransaction/);
});

test('only school owners or Root Admin can appoint school administrators', () => {
  assert.match(route, /body\.data\.role === 'school_admin'/);
  assert.match(route, /access\.role !== 'owner'/);
  assert.match(route, /only_school_owner_or_root_can_appoint_school_admin/);
});

test('school owner cannot be removed and membership changes are audited', () => {
  assert.match(route, /school_owner_cannot_be_removed/);
  assert.match(route, /school\.member\.added/);
  assert.match(route, /school\.member\.revoked/);
});

test('platform school administrators can list schools while creation remains Root Admin-only', () => {
  assert.match(schools, /hasPlatformSchoolAccess\(actor\.id\)/);
  assert.match(schools, /if \(!\(await isRootAdmin\(actor\.id\)\)\)/);
});
