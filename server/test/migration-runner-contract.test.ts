import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

const source = await readFile(join(process.cwd(), 'src/db/migrate.ts'), 'utf8');

test('migration runner serializes concurrent deployments with a PostgreSQL advisory lock', () => {
  assert.match(source, /pg_advisory_lock\(hashtext\('rvh_edu_schema_migrations'\)\)/);
  assert.match(source, /pg_advisory_unlock\(hashtext\('rvh_edu_schema_migrations'\)\)/);
  assert.match(source, /if \(migrationLockAcquired\)/);
});
