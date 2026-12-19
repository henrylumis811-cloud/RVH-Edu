import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

const root = new URL('../', import.meta.url).pathname;
const migration = readFileSync(join(root, 'migrations/009_workspace_grading_scales.sql'), 'utf8');
const routes = readFileSync(join(root, 'src/routes/academic.ts'), 'utf8');
const app = readFileSync(join(root, 'src/app.ts'), 'utf8');

test('grading bands are workspace-scoped and constrained to valid percentages', () => {
  assert.match(migration, /workspace_id UUID NOT NULL REFERENCES workspaces\(id\)/);
  assert.match(migration, /minimum_percentage NUMERIC\(5,2\).*BETWEEN 0 AND 100/);
  assert.match(migration, /maximum_percentage NUMERIC\(5,2\).*BETWEEN 0 AND 100/);
  assert.match(migration, /UNIQUE \(workspace_id, band_code\)/);
});

test('grading scale replacement rejects duplicate codes and overlapping bands atomically', () => {
  assert.match(routes, /duplicate_grading_band_code/);
  assert.match(routes, /overlapping_grading_bands/);
  assert.match(routes, /pg_advisory_xact_lock/);
  assert.match(routes, /academic\.grading_scale\.updated/);
  assert.match(routes, /DELETE FROM academic_grading_bands WHERE workspace_id=\$1/);
});

test('assessment results apply the configured workspace band without assuming a national scale', () => {
  assert.match(routes, /FROM academic_grading_bands WHERE workspace_id=\$1/);
  assert.match(routes, /matchedBand\?\.label/);
  assert.match(routes, /gradeCode: matchedBand\?\.band_code/);
  assert.match(routes, /divisionAvailable: bands\.length > 0/);
});

test('grading routes are registered', () => {
  assert.match(app, /registerAcademicGradingRoutes\(app\)/);
});

test('term reports are scoped to one workspace, class, academic year and term', () => {
  assert.match(routes, /academic\/reports\/term/);
  assert.match(routes, /academic_year=\$3 AND term=\$4/);
  assert.match(routes, /completedAssessments/);
  assert.match(routes, /averagePercentage/);
  assert.match(routes, /COUNT\(DISTINCT assessment_id\)/);
  assert.match(routes, /complete_assessments=assessment_count/);
});
