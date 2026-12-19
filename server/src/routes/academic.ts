import type { FastifyInstance } from 'fastify';
import { createHash } from 'node:crypto';
import { z } from 'zod';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

const workspaceParams = z.object({ workspaceId: z.string().uuid() }).strict();
const classSchema = z.object({
  name: z.string().trim().min(1).max(80),
  levelCode: z.string().trim().min(1).max(24),
  academicYear: z.number().int().min(2000).max(2200),
  stream: z.string().trim().max(40).optional()
}).strict();
const learnerSchema = z.object({
  admissionNumber: z.string().trim().min(1).max(40),
  givenName: z.string().trim().min(1).max(80),
  familyName: z.string().trim().min(1).max(80),
  otherNames: z.string().trim().max(120).optional(),
  sex: z.enum(['female', 'male', 'unspecified']).optional(),
  dateOfBirth: z.string().date().optional()
}).strict();

async function workspaceAccess(accountId: string, workspaceId: string, write: boolean) {
  const result = await pool.query(
    `SELECT w.workspace_type, m.role
       FROM workspaces w JOIN workspace_memberships m ON m.workspace_id = w.id
      WHERE w.id = $1 AND w.status = 'active' AND m.account_id = $2 AND m.status = 'active'
      LIMIT 1`, [workspaceId, accountId]
  );
  if (!result.rowCount) return false;
  const role = (result.rows[0] as { role: string }).role;
  return write ? ['owner', 'school_admin', 'teacher'].includes(role) : true;
}

export async function registerAcademicRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/workspaces/:workspaceId/academic/classes', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_workspace_id' });
    if (!(await workspaceAccess(actor.id, params.data.workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT id, name, level_code, academic_year, stream, status, created_at
         FROM academic_classes WHERE workspace_id = $1 ORDER BY academic_year DESC, lower(level_code), lower(stream)`,
      [params.data.workspaceId]
    );
    return { classes: result.rows.map((r: { id: string; name: string; level_code: string; academic_year: number; stream: string | null; status: string; created_at: Date }) => ({
      id: r.id, name: r.name, levelCode: r.level_code, academicYear: r.academic_year,
      stream: r.stream, status: r.status, createdAt: r.created_at
    })) };
  });

  app.post('/api/v1/workspaces/:workspaceId/academic/classes', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = classSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const workspaceId = params.data.workspaceId;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    try {
      const result = await pool.query(
        `INSERT INTO academic_classes(workspace_id, name, level_code, academic_year, stream, created_by)
         VALUES ($1, $2, $3, $4, $5, $6)
         RETURNING id, name, level_code, academic_year, stream, status, created_at`,
        [workspaceId, body.data.name, body.data.levelCode.toUpperCase(), body.data.academicYear, body.data.stream ?? null, actor.id]
      );
      const row = result.rows[0] as { id: string; name: string; level_code: string; academic_year: number; stream: string | null; status: string; created_at: Date };
      await pool.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'academic.class.created', 'academic_class', $3, jsonb_build_object('level_code', $4::text, 'academic_year', $5::int))`,
        [actor.id, workspaceId, row.id, row.level_code, row.academic_year]
      );
      return reply.code(201).send({ class: { id: row.id, name: row.name, levelCode: row.level_code, academicYear: row.academic_year, stream: row.stream, status: row.status, createdAt: row.created_at } });
    } catch (error) {
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'class_already_exists_for_year' });
      throw error;
    }
  });

  app.get('/api/v1/workspaces/:workspaceId/academic/learners', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_workspace_id' });
    if (!(await workspaceAccess(actor.id, params.data.workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT id, admission_number, given_name, family_name, other_names, sex, date_of_birth, status, created_at
         FROM academic_learners WHERE workspace_id = $1 ORDER BY lower(family_name), lower(given_name)`,
      [params.data.workspaceId]
    );
    return { learners: result.rows.map((r: { id: string; admission_number: string; given_name: string; family_name: string; other_names: string | null; sex: string | null; date_of_birth: string | null; status: string; created_at: Date }) => ({
      id: r.id, admissionNumber: r.admission_number, givenName: r.given_name, familyName: r.family_name,
      otherNames: r.other_names, sex: r.sex, dateOfBirth: r.date_of_birth, status: r.status, createdAt: r.created_at
    })) };
  });

  app.post('/api/v1/workspaces/:workspaceId/academic/learners', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = learnerSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const workspaceId = params.data.workspaceId;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    try {
      const result = await pool.query(
        `INSERT INTO academic_learners(workspace_id, admission_number, given_name, family_name, other_names, sex, date_of_birth, created_by)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
         RETURNING id, admission_number, given_name, family_name, other_names, sex, date_of_birth, status, created_at`,
        [workspaceId, body.data.admissionNumber, body.data.givenName, body.data.familyName, body.data.otherNames ?? null, body.data.sex ?? null, body.data.dateOfBirth ?? null, actor.id]
      );
      const row = result.rows[0] as { id: string; admission_number: string; given_name: string; family_name: string; other_names: string | null; sex: string | null; date_of_birth: string | null; status: string; created_at: Date };
      await pool.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'academic.learner.created', 'academic_learner', $3, jsonb_build_object('admission_number', $4::text))`,
        [actor.id, workspaceId, row.id, row.admission_number]
      );
      return reply.code(201).send({ learner: { id: row.id, admissionNumber: row.admission_number, givenName: row.given_name, familyName: row.family_name, otherNames: row.other_names, sex: row.sex, dateOfBirth: row.date_of_birth, status: row.status, createdAt: row.created_at } });
    } catch (error) {
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'admission_number_already_exists' });
      throw error;
    }
  });
}

// Assessment and mark-sync contracts are deliberately workspace-scoped. Mark
// submissions require a stable client UUID so an offline retry cannot duplicate work.

const assessmentSchema = z.object({
  classId: z.string().uuid(), title: z.string().trim().min(1).max(120),
  academicYear: z.number().int().min(2000).max(2200),
  term: z.number().int().min(1).max(4).optional(),
  assessmentType: z.enum(['exam', 'test', 'coursework', 'other']).default('exam')
}).strict();
const subjectSchema = z.object({
  subjectCode: z.string().trim().min(1).max(32),
  subjectName: z.string().trim().min(1).max(80),
  maxScore: z.number().positive().max(100)
}).strict();
const marksSchema = z.object({
  operationKey: z.string().uuid(),
  learnerId: z.string().uuid(),
  marks: z.array(z.object({
    subjectCode: z.string().trim().min(1).max(32),
    score: z.number().min(0).max(100).nullable().optional(),
    absent: z.boolean().default(false)
  }).strict()).min(1).max(60)
}).strict().superRefine((value, ctx) => {
  const codes = value.marks.map((mark) => mark.subjectCode.toUpperCase());
  if (new Set(codes).size !== codes.length) ctx.addIssue({ code: 'custom', message: 'Duplicate subject codes are not allowed.' });
  for (const mark of value.marks) {
    if (mark.absent && mark.score != null) ctx.addIssue({ code: 'custom', message: 'Absent marks cannot include a score.' });
  }
});

// Register the additional endpoints on the same Fastify instance.
export async function registerAcademicAssessmentRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/workspaces/:workspaceId/academic/assessments', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_workspace_id' });
    if (!(await workspaceAccess(actor.id, params.data.workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT a.id, a.class_id, c.name AS class_name, a.title, a.academic_year, a.term,
              a.assessment_type, a.status, a.created_at
         FROM academic_assessment_sessions a
         JOIN academic_classes c ON c.workspace_id = a.workspace_id AND c.id = a.class_id
        WHERE a.workspace_id = $1 ORDER BY a.academic_year DESC, a.created_at DESC`,
      [params.data.workspaceId]
    );
    return { assessments: result.rows };
  });

  app.post('/api/v1/workspaces/:workspaceId/academic/assessments', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = assessmentSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const workspaceId = params.data.workspaceId;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const classCheck = await client.query(
        `SELECT id FROM academic_classes WHERE workspace_id = $1 AND id = $2 AND academic_year = $3 AND status = 'active' FOR SHARE`,
        [workspaceId, body.data.classId, body.data.academicYear]
      );
      if (!classCheck.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(400).send({ error: 'class_not_found_for_academic_year' });
      }
      const result = await client.query(
        `INSERT INTO academic_assessment_sessions(workspace_id, class_id, title, academic_year, term, assessment_type, created_by)
         VALUES ($1,$2,$3,$4,$5,$6,$7) RETURNING id, class_id, title, academic_year, term, assessment_type, status, created_at`,
        [workspaceId, body.data.classId, body.data.title, body.data.academicYear, body.data.term ?? null, body.data.assessmentType, actor.id]
      );
      const row = result.rows[0];
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1,$2,'academic.assessment.created','academic_assessment',$3,jsonb_build_object('academic_year',$4::int,'assessment_type',$5::text))`,
        [actor.id, workspaceId, row.id, row.academic_year, row.assessment_type]
      );
      await client.query('COMMIT');
      return reply.code(201).send({ assessment: row });
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally { client.release(); }
  });

  app.post('/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/subjects', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), assessmentId: z.string().uuid() }).safeParse(request.params);
    const body = subjectSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const { workspaceId, assessmentId } = params.data;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    try {
      const result = await pool.query(
        `INSERT INTO academic_assessment_subjects(workspace_id, assessment_id, subject_code, subject_name, max_score)
         SELECT $1, a.id, upper($3), $4, $5 FROM academic_assessment_sessions a
          WHERE a.workspace_id = $1 AND a.id = $2 AND a.status = 'draft'
         RETURNING id, assessment_id, subject_code, subject_name, max_score`,
        [workspaceId, assessmentId, body.data.subjectCode, body.data.subjectName, body.data.maxScore]
      );
      if (!result.rowCount) return reply.code(404).send({ error: 'draft_assessment_not_found' });
      return reply.code(201).send({ subject: result.rows[0] });
    } catch (error) {
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'subject_already_defined' });
      throw error;
    }
  });

  app.get('/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/subjects', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), assessmentId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_request' });
    if (!(await workspaceAccess(actor.id, params.data.workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT id, subject_code, subject_name, max_score FROM academic_assessment_subjects
        WHERE workspace_id = $1 AND assessment_id = $2 ORDER BY lower(subject_name)`,
      [params.data.workspaceId, params.data.assessmentId]
    );
    return { subjects: result.rows };
  });

  // Results include every active enrollee, even when some or all marks are missing.
  // Division is intentionally not guessed: workspace grading scales are a later contract.
  app.get('/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/results', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), assessmentId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_request' });
    const { workspaceId, assessmentId } = params.data;
    if (!(await workspaceAccess(actor.id, workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });

    const assessmentResult = await pool.query(
      `SELECT a.id, a.title, a.class_id, c.name AS class_name, a.academic_year, a.term,
              a.assessment_type, a.status
         FROM academic_assessment_sessions a
         JOIN academic_classes c ON c.workspace_id=a.workspace_id AND c.id=a.class_id
        WHERE a.workspace_id=$1 AND a.id=$2`, [workspaceId, assessmentId]
    );
    if (!assessmentResult.rowCount) return reply.code(404).send({ error: 'assessment_not_found' });

    const [subjectsResult, learnersResult] = await Promise.all([
      pool.query(
        `SELECT subject_code, subject_name, max_score
           FROM academic_assessment_subjects
          WHERE workspace_id=$1 AND assessment_id=$2
          ORDER BY lower(subject_name), subject_code`, [workspaceId, assessmentId]
      ),
      pool.query(
        `WITH subject_totals AS (
           SELECT COALESCE(SUM(max_score),0)::numeric AS possible_total, COUNT(*)::int AS subject_count
             FROM academic_assessment_subjects WHERE workspace_id=$1 AND assessment_id=$2
         ), learner_rows AS (
           SELECT l.id AS learner_id, l.admission_number, l.given_name, l.family_name, l.other_names,
                  COUNT(m.id) FILTER (WHERE m.absent OR m.score IS NOT NULL)::int AS entered_count,
                  COUNT(m.id) FILTER (WHERE m.absent)::int AS absent_count,
                  COUNT(m.id) FILTER (WHERE NOT m.absent AND m.score IS NOT NULL)::int AS scored_count,
                  COALESCE(SUM(m.score) FILTER (WHERE NOT m.absent),0)::numeric AS obtained_total,
                  COALESCE(jsonb_agg(jsonb_build_object(
                    'subjectCode', s.subject_code, 'subjectName', s.subject_name,
                    'score', m.score, 'maxScore', s.max_score, 'absent', COALESCE(m.absent,FALSE),
                    'entered', (m.id IS NOT NULL AND (m.absent OR m.score IS NOT NULL))
                  ) ORDER BY lower(s.subject_name), s.subject_code) FILTER (WHERE s.id IS NOT NULL),'[]'::jsonb) AS subjects
             FROM academic_class_enrollments e
             JOIN academic_learners l ON l.workspace_id=e.workspace_id AND l.id=e.learner_id
             LEFT JOIN academic_assessment_subjects s
               ON s.workspace_id=$1 AND s.assessment_id=$2
             LEFT JOIN academic_subject_marks m
               ON m.workspace_id=s.workspace_id AND m.assessment_id=s.assessment_id
              AND m.learner_id=l.id AND m.subject_code=s.subject_code
            WHERE e.workspace_id=$1 AND e.class_id=$3 AND e.academic_year=$4
              AND e.status='active' AND l.status='active'
            GROUP BY l.id, l.admission_number, l.given_name, l.family_name, l.other_names
         ), ranked AS (
           SELECT lr.*, st.possible_total, st.subject_count,
                  CASE WHEN st.possible_total > 0 THEN round((lr.obtained_total / st.possible_total) * 100,2) ELSE NULL END AS percentage,
                  CASE WHEN st.subject_count > 0 THEN st.subject_count - lr.entered_count ELSE 0 END AS missing_count,
                  CASE WHEN st.subject_count > 0 AND lr.entered_count = st.subject_count THEN TRUE ELSE FALSE END AS complete,
                  CASE WHEN st.possible_total > 0 AND st.subject_count > 0 AND lr.entered_count = st.subject_count
                       THEN rank() OVER (ORDER BY (lr.obtained_total / NULLIF(st.possible_total,0)) DESC)
                       ELSE NULL END AS position
             FROM learner_rows lr CROSS JOIN subject_totals st
         )
         SELECT learner_id, admission_number, given_name, family_name, other_names,
                entered_count, absent_count, scored_count, missing_count, complete,
                obtained_total, possible_total, percentage, position, subjects
           FROM ranked
          ORDER BY position NULLS LAST, lower(family_name), lower(given_name), admission_number`,
        [workspaceId, assessmentId, assessmentResult.rows[0].class_id, assessmentResult.rows[0].academic_year]
      )
    ]);
    const bandsResult = await pool.query(
      `SELECT band_code, label, minimum_percentage, maximum_percentage, sort_order
         FROM academic_grading_bands WHERE workspace_id=$1 ORDER BY sort_order`, [workspaceId]
    );
    const bands = bandsResult.rows as Array<{ band_code: string; label: string; minimum_percentage: string; maximum_percentage: string; sort_order: number }>;
    const learners = learnersResult.rows.map((row: Record<string, unknown>) => {
      const percentage = row.percentage == null ? null : Number(row.percentage);
      const matchedBand = percentage == null || row.complete !== true ? null : bands.find((band) => percentage >= Number(band.minimum_percentage) && percentage <= Number(band.maximum_percentage));
      return {
        learner: { id: row.learner_id, admissionNumber: row.admission_number, givenName: row.given_name,
          familyName: row.family_name, otherNames: row.other_names },
        enteredSubjects: row.entered_count, absentSubjects: row.absent_count,
        scoredSubjects: row.scored_count, missingSubjects: row.missing_count,
        complete: row.complete, total: row.obtained_total, maximumTotal: row.possible_total,
        percentage: row.percentage, position: row.position,
        division: matchedBand?.label ?? null, gradeCode: matchedBand?.band_code ?? null,
        subjects: row.subjects
      };
    });
    return {
      assessment: assessmentResult.rows[0],
      subjects: subjectsResult.rows,
      learnerCount: learners.length,
      learners,
      grading: { divisionAvailable: bands.length > 0, bands }
    };
  });

  app.post('/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/marks', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), assessmentId: z.string().uuid() }).safeParse(request.params);
    const body = marksSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_marks_submission' });
    const { workspaceId, assessmentId } = params.data;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const canonical = JSON.stringify({ assessmentId, learnerId: body.data.learnerId, marks: [...body.data.marks].sort((a,b) => a.subjectCode.localeCompare(b.subjectCode)) });
    const payloadHash = createHash('sha256').update(canonical).digest('hex');
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      await client.query('SELECT pg_advisory_xact_lock(hashtextextended($1, 0))', [`${workspaceId}:${body.data.operationKey}`]);
      const prior = await client.query(
        `SELECT payload_hash, response_body FROM academic_sync_operations WHERE workspace_id=$1 AND operation_key=$2`,
        [workspaceId, body.data.operationKey]
      );
      if (prior.rowCount) {
        await client.query('COMMIT');
        if (prior.rows[0].payload_hash !== payloadHash) return reply.code(409).send({ error: 'idempotency_key_reused_with_different_payload' });
        return reply.send({ ...prior.rows[0].response_body, replayed: true });
      }
      const assessment = await client.query(
        `SELECT class_id, academic_year, status FROM academic_assessment_sessions
          WHERE workspace_id=$1 AND id=$2 FOR SHARE`, [workspaceId, assessmentId]
      );
      if (!assessment.rowCount || assessment.rows[0].status === 'archived') {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'assessment_not_found_or_archived' });
      }
      const enrollment = await client.query(
        `SELECT 1 FROM academic_class_enrollments
          WHERE workspace_id=$1 AND class_id=$2 AND learner_id=$3 AND academic_year=$4 AND status='active'`,
        [workspaceId, assessment.rows[0].class_id, body.data.learnerId, assessment.rows[0].academic_year]
      );
      if (!enrollment.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(400).send({ error: 'learner_not_enrolled_in_assessment_class' });
      }
      const codes = body.data.marks.map((mark) => mark.subjectCode.toUpperCase());
      const definitions = await client.query(
        `SELECT subject_code, max_score FROM academic_assessment_subjects
          WHERE workspace_id=$1 AND assessment_id=$2 AND subject_code = ANY($3::text[])`,
        [workspaceId, assessmentId, codes]
      );
      const definitionMap = new Map(definitions.rows.map((row: { subject_code: string; max_score: string }) => [row.subject_code, Number(row.max_score)]));
      if (definitionMap.size !== codes.length) {
        await client.query('ROLLBACK');
        return reply.code(400).send({ error: 'unknown_assessment_subject' });
      }
      for (const mark of body.data.marks) {
        const score = mark.score ?? null;
        if (score !== null && score > (definitionMap.get(mark.subjectCode.toUpperCase()) ?? 0)) {
          await client.query('ROLLBACK');
          return reply.code(400).send({ error: 'score_exceeds_subject_maximum', subjectCode: mark.subjectCode });
        }
      }
      for (const mark of body.data.marks) {
        await client.query(
          `INSERT INTO academic_subject_marks(workspace_id, assessment_id, learner_id, subject_code, score, absent, entered_by)
           VALUES ($1,$2,$3,upper($4),$5,$6,$7)
           ON CONFLICT (workspace_id, assessment_id, learner_id, subject_code)
           DO UPDATE SET score=EXCLUDED.score, absent=EXCLUDED.absent, entered_by=EXCLUDED.entered_by, entered_at=now()`,
          [workspaceId, assessmentId, body.data.learnerId, mark.subjectCode, mark.score ?? null, mark.absent, actor.id]
        );
      }
      const responseBody = { accepted: body.data.marks.length, assessmentId, learnerId: body.data.learnerId };
      await client.query(
        `INSERT INTO academic_sync_operations(workspace_id, operation_key, payload_hash, response_body, actor_account_id)
         VALUES ($1,$2,$3,$4::jsonb,$5)`,
        [workspaceId, body.data.operationKey, payloadHash, JSON.stringify(responseBody), actor.id]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1,$2,'academic.marks.synced','academic_assessment',$3,jsonb_build_object('learner_id',$4::text,'mark_count',$5::int,'operation_key',$6::text))`,
        [actor.id, workspaceId, assessmentId, body.data.learnerId, body.data.marks.length, body.data.operationKey]
      );
      await client.query('COMMIT');
      return reply.code(202).send(responseBody);
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally { client.release(); }
  });
}

// Explicit enrolment is required before a learner can receive assessment marks.
export async function registerAcademicEnrollmentRoutes(app: FastifyInstance): Promise<void> {
  app.post('/api/v1/workspaces/:workspaceId/academic/classes/:classId/enrollments', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), classId: z.string().uuid() }).safeParse(request.params);
    const body = z.object({ learnerId: z.string().uuid() }).strict().safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const { workspaceId, classId } = params.data;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const target = await client.query(
        `SELECT c.academic_year FROM academic_classes c
          JOIN academic_learners l ON l.workspace_id=c.workspace_id
         WHERE c.workspace_id=$1 AND c.id=$2 AND l.id=$3 AND c.status='active' AND l.status='active' FOR SHARE OF c,l`,
        [workspaceId, classId, body.data.learnerId]
      );
      if (!target.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_class_or_learner_not_found' });
      }
      const result = await client.query(
        `INSERT INTO academic_class_enrollments(workspace_id,class_id,learner_id,academic_year,created_by)
         VALUES ($1,$2,$3,$4,$5) RETURNING id, class_id, learner_id, academic_year, status, enrolled_at`,
        [workspaceId, classId, body.data.learnerId, target.rows[0].academic_year, actor.id]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata)
         VALUES ($1,$2,'academic.learner.enrolled','academic_class_enrollment',$3,jsonb_build_object('class_id',$4::text,'learner_id',$5::text,'academic_year',$6::int))`,
        [actor.id, workspaceId, result.rows[0].id, classId, body.data.learnerId, target.rows[0].academic_year]
      );
      await client.query('COMMIT');
      return reply.code(201).send({ enrollment: result.rows[0] });
    } catch (error) {
      await client.query('ROLLBACK');
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'learner_already_enrolled_for_year' });
      throw error;
    } finally { client.release(); }
  });
}


const gradingBandSchema = z.object({
  bandCode: z.string().trim().min(1).max(24),
  label: z.string().trim().min(1).max(60),
  minimumPercentage: z.number().min(0).max(100),
  maximumPercentage: z.number().min(0).max(100)
}).strict().superRefine((band, ctx) => {
  if (band.minimumPercentage > band.maximumPercentage) ctx.addIssue({ code: 'custom', message: 'Minimum percentage cannot exceed maximum percentage.' });
});

export async function registerAcademicGradingRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/workspaces/:workspaceId/academic/grading-scale', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_workspace_id' });
    if (!(await workspaceAccess(actor.id, params.data.workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT band_code, label, minimum_percentage, maximum_percentage, sort_order
         FROM academic_grading_bands WHERE workspace_id=$1 ORDER BY sort_order`, [params.data.workspaceId]
    );
    return { bands: result.rows };
  });

  app.get('/api/v1/workspaces/:workspaceId/academic/reports/term', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const query = z.object({
      classId: z.string().uuid(),
      academicYear: z.coerce.number().int().min(2000).max(2200),
      term: z.coerce.number().int().min(1).max(4)
    }).strict().safeParse(request.query);
    if (!params.success || !query.success) return reply.code(400).send({ error: 'invalid_term_report_request' });
    const { workspaceId } = params.data;
    const { classId, academicYear, term } = query.data;
    if (!(await workspaceAccess(actor.id, workspaceId, false))) return reply.code(404).send({ error: 'workspace_not_found' });
    const classResult = await pool.query(
      `SELECT id, name, level_code, academic_year FROM academic_classes
        WHERE workspace_id=$1 AND id=$2 AND academic_year=$3`, [workspaceId, classId, academicYear]
    );
    if (!classResult.rowCount) return reply.code(404).send({ error: 'class_not_found' });
    const assessments = await pool.query(
      `SELECT id, title, assessment_type, status, created_at FROM academic_assessment_sessions
        WHERE workspace_id=$1 AND class_id=$2 AND academic_year=$3 AND term=$4
        ORDER BY created_at, title`, [workspaceId, classId, academicYear, term]
    );
    const [subjectSummary, learnerSummary] = await Promise.all([
      pool.query(
        `WITH scope AS (
           SELECT id FROM academic_assessment_sessions
            WHERE workspace_id=$1 AND class_id=$2 AND academic_year=$3 AND term=$4
         )
         SELECT s.subject_code, s.subject_name,
                COUNT(m.id) FILTER (WHERE m.score IS NOT NULL)::int AS scored_entries,
                COUNT(m.id) FILTER (WHERE m.absent)::int AS absent_entries,
                COUNT(*) FILTER (WHERE m.id IS NULL OR (NOT m.absent AND m.score IS NULL))::int AS missing_entries,
                round(AVG((m.score / NULLIF(s.max_score,0)) * 100) FILTER (WHERE m.score IS NOT NULL),2) AS average_percentage
           FROM scope a JOIN academic_assessment_subjects s
             ON s.workspace_id=$1 AND s.assessment_id=a.id
           JOIN academic_class_enrollments e
             ON e.workspace_id=$1 AND e.class_id=$2 AND e.academic_year=$3 AND e.status='active'
           JOIN academic_learners l ON l.workspace_id=e.workspace_id AND l.id=e.learner_id AND l.status='active'
           LEFT JOIN academic_subject_marks m
             ON m.workspace_id=s.workspace_id AND m.assessment_id=s.assessment_id
            AND m.subject_code=s.subject_code AND m.learner_id=l.id
          GROUP BY s.subject_code, s.subject_name ORDER BY lower(s.subject_name), s.subject_code`,
        [workspaceId, classId, academicYear, term]
      ),
      pool.query(
        `WITH scope AS (
           SELECT id FROM academic_assessment_sessions
            WHERE workspace_id=$1 AND class_id=$2 AND academic_year=$3 AND term=$4
         ), learner_assessment AS (
           SELECT l.id AS learner_id, l.admission_number, l.given_name, l.family_name,
                  a.id AS assessment_id,
                  COUNT(s.id)::int AS expected_count,
                  COUNT(m.id) FILTER (WHERE m.absent OR m.score IS NOT NULL)::int AS entered_count,
                  SUM(COALESCE(m.score,0))::numeric AS obtained,
                  SUM(s.max_score)::numeric AS possible
             FROM academic_class_enrollments e
             JOIN academic_learners l ON l.workspace_id=e.workspace_id AND l.id=e.learner_id AND l.status='active'
             LEFT JOIN scope a ON TRUE
             LEFT JOIN academic_assessment_subjects s ON s.workspace_id=$1 AND s.assessment_id=a.id
             LEFT JOIN academic_subject_marks m ON m.workspace_id=s.workspace_id AND m.assessment_id=s.assessment_id
              AND m.learner_id=l.id AND m.subject_code=s.subject_code
            WHERE e.workspace_id=$1 AND e.class_id=$2 AND e.academic_year=$3 AND e.status='active'
            GROUP BY l.id,l.admission_number,l.given_name,l.family_name,a.id
         ), learner_totals AS (
           SELECT learner_id, admission_number, given_name, family_name,
                  COUNT(*) FILTER (WHERE expected_count>0 AND entered_count=expected_count)::int AS complete_assessments,
                  COUNT(DISTINCT assessment_id)::int AS assessment_count,
                  round(AVG((obtained / NULLIF(possible,0))*100)
                    FILTER (WHERE expected_count>0 AND entered_count=expected_count),2) AS average_percentage
             FROM learner_assessment GROUP BY learner_id,admission_number,given_name,family_name
         )
         SELECT *, CASE WHEN assessment_count>0 AND complete_assessments=assessment_count
                        THEN rank() OVER (ORDER BY average_percentage DESC) ELSE NULL END AS position
           FROM learner_totals
          ORDER BY position NULLS LAST, lower(family_name), lower(given_name), admission_number`,
        [workspaceId, classId, academicYear, term]
      )
    ]);
    return {
      class: classResult.rows[0], academicYear, term,
      assessmentCount: assessments.rowCount, assessments: assessments.rows,
      subjects: subjectSummary.rows, learnerCount: learnerSummary.rowCount,
      learners: learnerSummary.rows.map((row: Record<string, unknown>) => ({
        learner: { id: row.learner_id, admissionNumber: row.admission_number, givenName: row.given_name, familyName: row.family_name },
        completedAssessments: row.complete_assessments, assessmentCount: row.assessment_count,
        averagePercentage: row.average_percentage, position: row.position,
        complete: row.assessment_count === row.complete_assessments
      }))
    };
  });

  app.put('/api/v1/workspaces/:workspaceId/academic/grading-scale', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = z.object({ bands: z.array(gradingBandSchema).min(1).max(20) }).strict().safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_grading_scale' });
    const { workspaceId } = params.data;
    if (!(await workspaceAccess(actor.id, workspaceId, true))) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const bands = body.data.bands;
    const codes = bands.map((band) => band.bandCode.toUpperCase());
    if (new Set(codes).size !== codes.length) return reply.code(400).send({ error: 'duplicate_grading_band_code' });
    const sorted = [...bands].sort((a, b) => a.minimumPercentage - b.minimumPercentage);
    for (let i = 1; i < sorted.length; i++) {
      if (sorted[i]!.minimumPercentage <= sorted[i - 1]!.maximumPercentage) {
        return reply.code(400).send({ error: 'overlapping_grading_bands' });
      }
    }
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      await client.query('SELECT pg_advisory_xact_lock(hashtextextended($1, 0))', [`grading:${workspaceId}`]);
      await client.query('DELETE FROM academic_grading_bands WHERE workspace_id=$1', [workspaceId]);
      const saved = [];
      for (const [index, band] of bands.entries()) {
        const result = await client.query(
          `INSERT INTO academic_grading_bands(workspace_id, band_code, label, minimum_percentage, maximum_percentage, sort_order)
           VALUES ($1,$2,$3,$4,$5,$6)
           RETURNING band_code, label, minimum_percentage, maximum_percentage, sort_order`,
          [workspaceId, band.bandCode.toUpperCase(), band.label, band.minimumPercentage, band.maximumPercentage, index + 1]
        );
        saved.push(result.rows[0]);
      }
      await client.query(
        `INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata)
         VALUES ($1,$2,'academic.grading_scale.updated','workspace',$2,jsonb_build_object('band_count',$3::int))`,
        [actor.id, workspaceId, bands.length]
      );
      await client.query('COMMIT');
      return { bands: saved };
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally { client.release(); }
  });
}
