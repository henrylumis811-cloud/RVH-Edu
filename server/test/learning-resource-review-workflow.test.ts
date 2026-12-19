import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

const root = new URL('../', import.meta.url).pathname;
const routes = readFileSync(join(root, 'src/routes/learning-resources.ts'), 'utf8');
const migration = readFileSync(join(root, 'migrations/013_learning_resource_review_workflow.sql'), 'utf8');

test('resource versions have explicit review states and timestamps', () => {
  assert.match(migration, /review_status TEXT NOT NULL DEFAULT 'not_submitted'/);
  assert.match(migration, /'pending','approved','changes_requested'/);
  assert.match(migration, /submitted_at TIMESTAMPTZ/);
  assert.match(migration, /reviewed_at TIMESTAMPTZ/);
  assert.match(migration, /learning_resource_review_queue_idx/);
});

test('editors can submit the current version for review without replacing the live version', () => {
  assert.match(routes, /learning-resources\/\:resourceId\/submit-review/);
  assert.match(routes, /review_status='pending'/);
  assert.match(routes, /publication_status='in_review'/);
  assert.match(routes, /content\.resource\.submitted_for_review/);
});

test('review requires publishing permission and blocks self-review', () => {
  assert.match(routes, /learning-resources\/\:resourceId\/review/);
  assert.match(routes, /review_permission_required/);
  assert.match(routes, /created_by<>\$4/);
  assert.match(routes, /pending_review_not_found_or_self_review_blocked/);
  assert.match(routes, /content\.resource\.review_approved/);
  assert.match(routes, /content\.resource\.changes_requested/);
});

test('publishing requires independent approval of the exact current version', () => {
  assert.match(routes, /review_status='approved' AND reviewed_by IS NOT NULL AND reviewed_by<>created_by/);
  assert.match(routes, /version_requires_independent_review_approval/);
  assert.match(routes, /published_version=\$2/);
});

test('publication preserves the independent reviewer identity', () => {
  assert.match(routes, /UPDATE learning_resource_versions SET published_at=now\(\) WHERE resource_id=\$1 AND version=\$2/);
  assert.doesNotMatch(routes, /SET published_at=now\(\),reviewed_by=/);
});


test('workspace resource views include current version review feedback metadata', () => {
  assert.match(routes, /v\.review_status,v\.review_note,v\.reviewed_at/);
  assert.match(routes, /v\.review_status,v\.review_note,v\.submitted_at,v\.reviewed_at/);
  assert.match(routes, /version_author_id/);
  assert.match(routes, /reviewer_id/);
});

test('editors cannot replace a version while its review is pending', () => {
  assert.match(routes, /current_version_is_under_review/);
  assert.match(routes, /review_status === 'pending'/);
  assert.match(routes, /FOR UPDATE OF r/);
});
