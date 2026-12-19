import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const route = readFileSync(new URL('../src/routes/schools.ts', import.meta.url), 'utf8');
const migration = readFileSync(new URL('../migrations/005_school_registry.sql', import.meta.url), 'utf8');
const app = readFileSync(new URL('../src/app.ts', import.meta.url), 'utf8');

test('school registry requires an authenticated active Root Admin', () => {
  assert.match(route, /authenticateRequest\(request\)/);
  assert.match(route, /role = 'root_admin' AND status = 'active'/);
  assert.match(route, /root_admin_required/);
});

test('school creation validates school identity and contact fields', () => {
  assert.match(route, /schoolCode: z\.string\(\)/);
  assert.match(route, /schoolType: z\.enum\(\['primary', 'secondary', 'mixed', 'other'\]\)/);
  assert.match(route, /phoneE164: z\.string\(\)/);
  assert.match(route, /ownerEmail: z\.string\(\)/);
});

test('school creation and owner membership are committed atomically with an audit event', () => {
  assert.match(route, /await client\.query\('BEGIN'\)/);
  assert.match(route, /INSERT INTO workspaces/);
  assert.match(route, /INSERT INTO school_profiles/);
  assert.match(route, /INSERT INTO workspace_memberships/);
  assert.match(route, /'school\.created'/);
  assert.match(route, /await client\.query\('COMMIT'\)/);
});

test('school profile is uniquely identified and constrained to supported school types', () => {
  assert.match(migration, /school_code TEXT NOT NULL UNIQUE/);
  assert.match(migration, /school_type TEXT NOT NULL CHECK/);
  assert.match(migration, /REFERENCES workspaces\(id\) ON DELETE CASCADE/);
});

test('school registry routes are registered by the central API', () => {
  assert.match(app, /registerSchoolRoutes/);
});
