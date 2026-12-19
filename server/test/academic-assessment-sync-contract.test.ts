import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

const root = new URL('../', import.meta.url).pathname;
const migration007 = readFileSync(join(root, 'migrations/007_workspace_academic_foundation.sql'), 'utf8');
const migration008 = readFileSync(join(root, 'migrations/008_assessment_sync_foundation.sql'), 'utf8');
const routes = readFileSync(join(root, 'src/routes/academic.ts'), 'utf8');
const app = readFileSync(join(root, 'src/app.ts'), 'utf8');

test('academic foundation migration has valid class uniqueness declaration', () => {
  assert.match(migration007, /UNIQUE \(workspace_id, id\)\s*\);/);
  assert.doesNotMatch(migration007, /UNIQUE \(workspace_id, id\),\s*\);/);
});

test('assessment subjects and sync operations are workspace-scoped and retry-keyed', () => {
  assert.match(migration008, /FOREIGN KEY \(workspace_id, assessment_id\)/);
  assert.match(migration008, /UNIQUE \(workspace_id, assessment_id, subject_code\)/);
  assert.match(migration008, /UNIQUE \(workspace_id, operation_key\)/);
  assert.match(migration008, /payload_hash CHAR\(64\)/);
  assert.match(migration008, /academic_marks_defined_subject_fk/);
});

test('marks endpoint enforces class enrolment, subject maximum and idempotent replay', () => {
  assert.match(routes, /learner_not_enrolled_in_assessment_class/);
  assert.match(routes, /score_exceeds_subject_maximum/);
  assert.match(routes, /idempotency_key_reused_with_different_payload/);
  assert.match(routes, /pg_advisory_xact_lock/);
  assert.match(routes, /ON CONFLICT \(workspace_id, assessment_id, learner_id, subject_code\)/);
});

test('all academic route groups are registered', () => {
  assert.match(app, /registerAcademicAssessmentRoutes\(app\)/);
  assert.match(app, /registerAcademicEnrollmentRoutes\(app\)/);
});

test('assessment results include enrolled learners, missing marks and deterministic ranking', () => {
  assert.match(routes, /academic\/assessments\/:assessmentId\/results/);
  assert.match(routes, /LEFT JOIN academic_assessment_subjects/);
  assert.match(routes, /missingSubjects/);
  assert.match(routes, /rank\(\) OVER \(ORDER BY/);
  assert.match(routes, /division: matchedBand\?\.label \?\? null/);
  assert.match(routes, /divisionAvailable: bands\.length > 0/);
});

test('incomplete learner records remain visible but are not ranked', () => {
  assert.match(routes, /COUNT\(m\.id\) FILTER \(WHERE m\.absent OR m\.score IS NOT NULL\)/);
  assert.match(routes, /lr\.entered_count = st\.subject_count/);
  assert.match(routes, /'entered', \(m\.id IS NOT NULL AND \(m\.absent OR m\.score IS NOT NULL\)\)/);
});
