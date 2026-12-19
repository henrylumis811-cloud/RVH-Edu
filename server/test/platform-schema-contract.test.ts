import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

const migration = await readFile(join(process.cwd(), 'migrations/001_platform_foundation.sql'), 'utf8');

test('foundation schema supports personal and school workspaces', () => {
  assert.match(migration, /workspace_type IN \('personal','school'\)/);
  assert.match(migration, /CREATE TABLE workspace_memberships/);
});

test('billing has server-side plans, subscriptions and idempotent provider events', () => {
  assert.match(migration, /CREATE TABLE subscription_plans/);
  assert.match(migration, /CREATE TABLE subscriptions/);
  assert.match(migration, /UNIQUE\(provider, provider_event_id\)/);
});

test('curriculum resources support versioned teacher and learner content', () => {
  assert.match(migration, /CREATE TABLE curriculum_frameworks/);
  assert.match(migration, /CREATE TABLE learning_resources/);
  assert.match(migration, /CREATE TABLE learning_resource_versions/);
  assert.match(migration, /'teacher_notes','learner_notes'/);
});

test('audit events are part of the foundation', () => {
  assert.match(migration, /CREATE TABLE audit_events/);
});
