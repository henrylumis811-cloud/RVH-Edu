import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const auth = readFileSync(resolve('src/routes/auth.ts'), 'utf8');

test('authentication lifecycle is recorded in the server audit trail', () => {
  for (const event of [
    'auth.login.succeeded',
    'auth.login.failed',
    'auth.logout'
  ]) assert.ok(auth.includes(event), `missing ${event}`);
  assert.match(auth, /request_id, metadata/);
});

test('authentication audit metadata never stores passwords or bearer tokens', () => {
  assert.doesNotMatch(auth, /jsonb_build_object\([^\n]*(?:password|token)\s*,/i);
  assert.match(auth, /reason', 'invalid_password'/);
  assert.match(auth, /reason', 'unknown_account'/);
});
