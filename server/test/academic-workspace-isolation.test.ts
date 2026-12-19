import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';

const migration = await readFile(join(process.cwd(), 'migrations/007_workspace_academic_foundation.sql'), 'utf8');
const routes = await readFile(join(process.cwd(), 'src/routes/academic.ts'), 'utf8');
const app = await readFile(join(process.cwd(), 'src/app.ts'), 'utf8');

test('academic tables are tenant-scoped and use composite workspace foreign keys', () => {
  for (const table of ['academic_classes', 'academic_learners', 'academic_class_enrollments', 'academic_assessment_sessions', 'academic_subject_marks']) {
    assert.match(migration, new RegExp(`CREATE TABLE ${table} \\(`));
    assert.match(migration, new RegExp(`${table}[\\s\\S]*?workspace_id UUID NOT NULL REFERENCES workspaces`));
  }
  assert.match(migration, /FOREIGN KEY \(workspace_id, class_id\) REFERENCES academic_classes\(workspace_id, id\)/);
  assert.match(migration, /FOREIGN KEY \(workspace_id, learner_id\) REFERENCES academic_learners\(workspace_id, id\)/);
  assert.match(migration, /FOREIGN KEY \(workspace_id, assessment_id\) REFERENCES academic_assessment_sessions\(workspace_id, id\)/);
});

test('academic APIs authenticate users and check active workspace membership', () => {
  assert.match(routes, /authenticateRequest\(request\)/);
  assert.match(routes, /m\.account_id = \$2 AND m\.status = 'active'/);
  assert.match(routes, /w\.status = 'active'/);
  assert.match(routes, /workspaceAccess\(actor\.id, workspaceId, true\)/);
  assert.match(app, /registerAcademicRoutes\(app\)/);
});

test('academic create endpoints validate input and write audit events', () => {
  assert.match(routes, /classSchema/);
  assert.match(routes, /learnerSchema/);
  assert.match(routes, /academic\.class\.created/);
  assert.match(routes, /academic\.learner\.created/);
  assert.match(routes, /admission_number_already_exists/);
});
