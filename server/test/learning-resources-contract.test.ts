import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

const root = new URL('../', import.meta.url).pathname;
const routes = readFileSync(join(root, 'src/routes/learning-resources.ts'), 'utf8');
const migration = readFileSync(join(root, 'migrations/010_learning_resource_access.sql'), 'utf8');
const app = readFileSync(join(root, 'src/app.ts'), 'utf8');

test('curriculum catalogue exposes framework, level, subject and topic structure', () => {
  assert.match(routes, /curriculum\/frameworks/);
  assert.match(routes, /curriculum\/frameworks\/:frameworkId\/structure/);
  assert.match(routes, /FROM curriculum_levels/);
  assert.match(routes, /FROM curriculum_subjects/);
  assert.match(routes, /FROM curriculum_topics/);
});

test('learning resources are workspace scoped and filterable by curriculum and audience', () => {
  assert.match(routes, /learning-resources/);
  assert.match(routes, /r\.workspace_id=\$1/);
  assert.match(routes, /resourceType/);
  assert.match(routes, /subjectId/);
  assert.match(routes, /audience/);
});

test('resource creation stores an initial version and audit event atomically', () => {
  assert.match(routes, /learning_resource_versions\(resource_id,version,body_format,body_text,change_note,created_by\)/);
  assert.match(routes, /content\.resource\.created/);
  assert.match(routes, /await client\.query\('BEGIN'\)/);
  assert.match(routes, /await client\.query\('COMMIT'\)/);
});

test('resource revisions create immutable numbered versions and return resource to draft', () => {
  assert.match(routes, /current_version\) \+ 1/);
  assert.match(routes, /publication_status='draft'/);
  assert.match(routes, /content\.resource\.version_created/);
});

test('publishing is restricted and recorded against the reviewed version', () => {
  assert.match(routes, /const canPublish/);
  assert.match(routes, /publish_permission_required/);
  assert.match(routes, /published_at=now\(\)/);
  assert.match(routes, /reviewed_by IS NOT NULL AND reviewed_by<>created_by/);
  assert.match(routes, /content\.resource\.published/);
  assert.match(routes, /published_version=\$2/);
});

test('bookmarks enforce workspace and account ownership', () => {
  assert.match(migration, /CREATE TABLE learning_resource_bookmarks/);
  assert.match(migration, /published_version INTEGER/);
  assert.match(migration, /REFERENCES learning_resource_versions\(resource_id, version\)/);
  assert.match(migration, /PRIMARY KEY \(workspace_id, account_id, resource_id\)/);
  assert.match(migration, /FOREIGN KEY \(workspace_id, resource_id\)/);
  assert.match(routes, /learning_resource_bookmarks/);
});

test('published revision remains available while editors prepare a new draft', () => {
  assert.match(routes, /CASE WHEN \$8::boolean THEN r\.current_version ELSE r\.published_version END/);
  assert.match(routes, /CASE WHEN \$4::boolean THEN r\.current_version ELSE r\.published_version END/);
  assert.match(routes, /canEdit\(role\)/);
});

test('Uganda education levels are scaffolded without fabricated subject lists', () => {
  assert.match(migration, /UG-PRIMARY/);
  assert.match(migration, /UG-LOWER-SECONDARY/);
  assert.match(migration, /UG-UPPER-SECONDARY/);
  assert.match(migration, /P7/);
  assert.match(migration, /S6/);
});

test('learning resource routes are registered with the API', () => {
  assert.match(app, /registerLearningResourceRoutes\(app\)/);
});


test('resource attachments use bounded private storage and opaque keys', () => {
  const assets = readFileSync(join(root, 'migrations/011_learning_resource_assets.sql'), 'utf8');
  assert.match(routes, /learning-resources\/:resourceId\/assets/);
  assert.match(routes, /12 \* 1024 \* 1024/);
  assert.match(routes, /createHash\('sha256'\)/);
  assert.match(routes, /writeFile\(storagePath, bytes, \{ flag: 'wx', mode: 0o600 \}\)/);
  assert.match(routes, /cache-control','private, no-store'/);
  assert.match(routes, /a\.version=r\.published_version/);
  assert.match(assets, /FOREIGN KEY \(workspace_id, resource_id\)/);
  assert.match(assets, /FOREIGN KEY \(resource_id, version\)/);
  assert.match(assets, /sha256_hex CHAR\(64\)/);
});

test('binary upload parsers are limited to supported file types and bounded payloads', () => {
  assert.match(app, /addContentTypeParser\(\['application\/pdf'/);
  assert.match(app, /bodyLimit: 12 \* 1024 \* 1024/);
  assert.doesNotMatch(app, /addContentTypeParser\([^\n]*text\/plain/);
  assert.match(routes, /signatureValid/);
  assert.match(routes, /sha256_hex/);
});
