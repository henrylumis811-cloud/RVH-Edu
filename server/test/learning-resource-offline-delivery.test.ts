import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const route = readFileSync(new URL('../src/routes/learning-resources.ts', import.meta.url), 'utf8');
const migration = readFileSync(new URL('../migrations/012_learning_resource_offline_delivery.sql', import.meta.url), 'utf8');

test('offline manifest is workspace-scoped and exposes only published versions', () => {
  assert.match(route, /\/offline-manifest/);
  assert.match(route, /r\.workspace_id=\$1 AND r\.published_version IS NOT NULL/);
  assert.match(route, /v\.version=r\.published_version/);
  assert.match(route, /r\.audience IN \('learner','both'\)/);
});

test('offline manifest cursor uses a stable timestamp and resource identity pair', () => {
  assert.match(route, /lastIndexOf\('\|'\)/);
  assert.match(route, /\(r\.updated_at,r\.id\)>\(\$3::timestamptz,\$4::uuid\)/);
  assert.match(route, /ORDER BY r\.updated_at,r\.id LIMIT \$5/);
  assert.match(route, /nextCursor/);
  assert.match(route, /cursor_updated_at/);
  assert.match(route, /SS\.US/);
  assert.match(route, /\.min\(1\)\.max\(25\)/);
});

test('download acknowledgement verifies every asset digest against the published revision', () => {
  assert.match(route, /offline-downloads\/ack/);
  assert.match(route, /download_asset_manifest_mismatch/);
  assert.match(route, /item\.sha256 !== actual\[index\]\?\.sha256_hex/);
  assert.match(route, /resource_version_not_currently_available/);
});

test('download receipts are idempotent per workspace, account, device, resource and version', () => {
  assert.match(migration, /UNIQUE \(workspace_id, account_id, device_id, resource_id, version\)/);
  assert.match(route, /ON CONFLICT \(workspace_id,account_id,device_id,resource_id,version\)/);
  assert.match(route, /content\.resource\.offline_download_acknowledged/);
});

test('download history is restricted to the authenticated account and workspace', () => {
  assert.match(route, /offline-downloads'/);
  assert.match(route, /d\.workspace_id=\$1 AND d\.account_id=\$2/);
});
