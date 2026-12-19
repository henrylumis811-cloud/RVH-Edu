import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import { createHash, randomUUID } from 'node:crypto';
import { chmod, mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { env } from '../config/env.js';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

const workspaceParams = z.object({ workspaceId: z.string().uuid() }).strict();
const resourceTypes = ['teacher_notes', 'learner_notes', 'scheme_of_work', 'lesson_plan', 'exercise', 'question_set', 'marking_guide', 'answer_explanation', 'assessment'] as const;
const createResourceSchema = z.object({
  frameworkId: z.string().uuid(), levelId: z.string().uuid().optional(), subjectId: z.string().uuid(),
  topicId: z.string().uuid().optional(), resourceType: z.enum(resourceTypes),
  audience: z.enum(['teacher', 'learner', 'both']), title: z.string().trim().min(1).max(180),
  body: z.string().trim().min(1).max(500_000), changeNote: z.string().trim().max(500).optional()
}).strict();
const versionSchema = z.object({ body: z.string().trim().min(1).max(500_000), changeNote: z.string().trim().max(500).optional() }).strict();

async function getWorkspaceRole(accountId: string, workspaceId: string): Promise<string | null> {
  const result = await pool.query(
    `SELECT m.role FROM workspaces w JOIN workspace_memberships m ON m.workspace_id=w.id
      WHERE w.id=$1 AND w.status='active' AND m.account_id=$2 AND m.status='active' LIMIT 1`,
    [workspaceId, accountId]
  );
  return result.rowCount ? (result.rows[0] as { role: string }).role : null;
}
const canEdit = (role: string | null) => role !== null && ['owner', 'school_admin', 'teacher', 'content_editor'].includes(role);
const canPublish = (role: string | null) => role !== null && ['owner', 'school_admin', 'content_editor'].includes(role);

export async function registerLearningResourceRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/curriculum/frameworks', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const result = await pool.query(
      `SELECT id, country_code, code, name, version_label FROM curriculum_frameworks WHERE active=true ORDER BY country_code, name, version_label`
    );
    return { frameworks: result.rows };
  });

  app.get('/api/v1/curriculum/frameworks/:frameworkId/structure', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ frameworkId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_framework_id' });
    const framework = await pool.query(`SELECT id, country_code, code, name, version_label FROM curriculum_frameworks WHERE id=$1 AND active=true`, [params.data.frameworkId]);
    if (!framework.rowCount) return reply.code(404).send({ error: 'curriculum_framework_not_found' });
    const [levels, subjects, topics] = await Promise.all([
      pool.query(`SELECT id, code, name, sort_order FROM curriculum_levels WHERE framework_id=$1 ORDER BY sort_order`, [params.data.frameworkId]),
      pool.query(`SELECT s.id, s.code, s.name, s.level_id FROM curriculum_subjects s WHERE s.framework_id=$1 ORDER BY lower(s.name)`, [params.data.frameworkId]),
      pool.query(`SELECT t.id, t.subject_id, t.parent_topic_id, t.code, t.title, t.sort_order FROM curriculum_topics t JOIN curriculum_subjects s ON s.id=t.subject_id WHERE s.framework_id=$1 ORDER BY t.subject_id,t.sort_order,lower(t.title)`, [params.data.frameworkId])
    ]);
    return { framework: framework.rows[0], levels: levels.rows, subjects: subjects.rows, topics: topics.rows };
  });

  // Incremental offline manifest. Cursor is an opaque (updated_at, resource_id)
  // pair so rows sharing a timestamp are not skipped between pages.
  app.get('/api/v1/workspaces/:workspaceId/offline-manifest', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const query = z.object({
      cursor: z.string().max(512).optional(),
      limit: z.coerce.number().int().min(1).max(25).default(20)
    }).strict().safeParse(request.query);
    if (!params.success || !query.success) return reply.code(400).send({ error: 'invalid_offline_manifest_query' });
    const role = await getWorkspaceRole(actor.id, params.data.workspaceId);
    if (!role) return reply.code(404).send({ error: 'workspace_not_found' });

    let cursorTime: string | null = null;
    let cursorId: string | null = null;
    if (query.data.cursor) {
      try {
        const decoded = Buffer.from(query.data.cursor, 'base64url').toString('utf8');
        const split = decoded.lastIndexOf('|');
        if (split < 1) throw new Error('bad cursor');
        cursorTime = decoded.slice(0, split);
        cursorId = z.string().uuid().parse(decoded.slice(split + 1));
        if (!Number.isFinite(Date.parse(cursorTime))) throw new Error('bad cursor time');
      } catch { return reply.code(400).send({ error: 'invalid_manifest_cursor' }); }
    }

    const result = await pool.query(
      `SELECT r.id,r.framework_id,r.level_id,r.subject_id,r.topic_id,r.resource_type,r.audience,
              r.title,r.published_version AS version,r.updated_at,
              to_char(r.updated_at AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"') AS cursor_updated_at,
              v.body_format,v.body_text,v.published_at,
              COALESCE(a.assets,'[]'::json) AS assets
         FROM learning_resources r
         JOIN learning_resource_versions v ON v.resource_id=r.id AND v.version=r.published_version
         LEFT JOIN LATERAL (
           SELECT json_agg(json_build_object(
             'id',x.id,'filename',x.original_filename,'mediaType',x.media_type,
             'byteSize',x.byte_size,'sha256',x.sha256_hex
           ) ORDER BY x.id) AS assets
             FROM learning_resource_assets x
            WHERE x.workspace_id=r.workspace_id AND x.resource_id=r.id AND x.version=r.published_version
         ) a ON TRUE
        WHERE r.workspace_id=$1 AND r.published_version IS NOT NULL
          AND ($2::boolean OR r.audience IN ('learner','both'))
          AND ($3::timestamptz IS NULL OR (r.updated_at,r.id)>($3::timestamptz,$4::uuid))
        ORDER BY r.updated_at,r.id LIMIT $5`,
      [params.data.workspaceId, canEdit(role), cursorTime, cursorId, query.data.limit + 1]
    );
    const hasMore = result.rows.length > query.data.limit;
    const rows = result.rows.slice(0, query.data.limit);
    const last = rows.at(-1) as { cursor_updated_at?: string; id?: string } | undefined;
    const nextCursor = hasMore && last?.cursor_updated_at && last.id
      ? Buffer.from(`${last.cursor_updated_at}|${last.id}`).toString('base64url')
      : null;
    return { resources: rows, nextCursor, hasMore };
  });

  const offlineReceiptSchema = z.object({
    deviceId: z.string().uuid(),
    resourceId: z.string().uuid(),
    version: z.number().int().positive(),
    assets: z.array(z.object({ assetId: z.string().uuid(), sha256: z.string().regex(/^[a-f0-9]{64}$/) }).strict()).max(100).default([])
  }).strict();

  app.post('/api/v1/workspaces/:workspaceId/offline-downloads/ack', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = offlineReceiptSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_download_receipt' });
    const workspaceId = params.data.workspaceId;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!role) return reply.code(404).send({ error: 'workspace_not_found' });
    const data = body.data;
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const resource = await client.query(
        `SELECT id,published_version,audience FROM learning_resources
          WHERE workspace_id=$1 AND id=$2 AND published_version=$3 FOR SHARE`,
        [workspaceId,data.resourceId,data.version]
      );
      if (!resource.rowCount || (!canEdit(role) && !['learner','both'].includes((resource.rows[0] as { audience:string }).audience))) {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'resource_version_not_currently_available' });
      }
      const expected = await client.query(
        `SELECT id,sha256_hex FROM learning_resource_assets
          WHERE workspace_id=$1 AND resource_id=$2 AND version=$3 ORDER BY id`,
        [workspaceId,data.resourceId,data.version]
      );
      const submitted = [...data.assets].sort((a,b) => a.assetId.localeCompare(b.assetId));
      const actual = expected.rows as Array<{id:string;sha256_hex:string}>;
      if (submitted.length !== actual.length || submitted.some((item,index) => item.assetId !== actual[index]?.id || item.sha256 !== actual[index]?.sha256_hex)) {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'download_asset_manifest_mismatch' });
      }
      // A retry for the same account/device/resource/version is the same
      // acknowledgement, not a second download event. Keep the original receipt
      // timestamp and write an audit event only for the first acknowledgement.
      const inserted = await client.query(
        `INSERT INTO learning_resource_download_receipts(workspace_id,account_id,device_id,resource_id,version,asset_count)
         VALUES($1,$2,$3,$4,$5,$6)
         ON CONFLICT (workspace_id,account_id,device_id,resource_id,version) DO NOTHING
         RETURNING id,resource_id,version,asset_count,acknowledged_at`,
        [workspaceId,actor.id,data.deviceId,data.resourceId,data.version,actual.length]
      );
      const isNewReceipt = inserted.rowCount === 1;
      const receipt = isNewReceipt ? inserted.rows[0] : (await client.query(
        `SELECT id,resource_id,version,asset_count,acknowledged_at
           FROM learning_resource_download_receipts
          WHERE workspace_id=$1 AND account_id=$2 AND device_id=$3 AND resource_id=$4 AND version=$5`,
        [workspaceId,actor.id,data.deviceId,data.resourceId,data.version]
      )).rows[0];
      if (!receipt) throw new Error('offline download receipt conflict could not be resolved');
      if (isNewReceipt) {
        await client.query(
          `INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata)
           VALUES($1,$2,'content.resource.offline_download_acknowledged','learning_resource',$3,
             jsonb_build_object('device_id',$4::uuid,'version',$5::int,'asset_count',$6::int))`,
          [actor.id,workspaceId,data.resourceId,data.deviceId,data.version,actual.length]
        );
      }
      await client.query('COMMIT');
      return reply.code(isNewReceipt ? 201 : 200).send({ receipt, alreadyAcknowledged: !isNewReceipt });
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  app.get('/api/v1/workspaces/:workspaceId/offline-downloads', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const query = z.object({ deviceId: z.string().uuid().optional() }).strict().safeParse(request.query);
    if (!params.success || !query.success) return reply.code(400).send({ error: 'invalid_download_query' });
    if (!(await getWorkspaceRole(actor.id,params.data.workspaceId))) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT d.device_id,d.resource_id,d.version,d.asset_count,d.acknowledged_at,r.title
         FROM learning_resource_download_receipts d
         JOIN learning_resources r ON r.workspace_id=d.workspace_id AND r.id=d.resource_id
        WHERE d.workspace_id=$1 AND d.account_id=$2 AND ($3::uuid IS NULL OR d.device_id=$3)
        ORDER BY d.acknowledged_at DESC,d.resource_id LIMIT 200`,
      [params.data.workspaceId,actor.id,query.data.deviceId ?? null]
    );
    return { downloads: result.rows };
  });

  app.get('/api/v1/workspaces/:workspaceId/learning-resources', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const query = z.object({ levelId: z.string().uuid().optional(), subjectId: z.string().uuid().optional(), topicId: z.string().uuid().optional(), resourceType: z.enum(resourceTypes).optional(), audience: z.enum(['teacher', 'learner', 'both']).optional(), q: z.string().trim().max(100).optional() }).strict().safeParse(request.query);
    if (!params.success || !query.success) return reply.code(400).send({ error: 'invalid_resource_query' });
    const role = await getWorkspaceRole(actor.id, params.data.workspaceId);
    if (!role) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT r.id,r.framework_id,r.level_id,r.subject_id,r.topic_id,r.resource_type,r.audience,r.title,CASE WHEN NOT $8::boolean AND r.published_version IS NOT NULL THEN 'published' ELSE r.publication_status END AS publication_status,r.current_version,r.published_version,r.updated_at,
              v.body_format,v.published_at,v.review_status,v.review_note,v.reviewed_at,v.created_by AS version_author_id,v.reviewed_by AS reviewer_id
         FROM learning_resources r
         LEFT JOIN learning_resource_versions v ON v.resource_id=r.id AND v.version=CASE WHEN $8::boolean THEN r.current_version ELSE r.published_version END
        WHERE r.workspace_id=$1 AND ($2::uuid IS NULL OR r.level_id=$2)
          AND ($3::uuid IS NULL OR r.subject_id=$3) AND ($4::uuid IS NULL OR r.topic_id=$4)
          AND ($5::text IS NULL OR r.resource_type=$5) AND ($6::text IS NULL OR r.audience IN ($6,'both'))
          AND ($7::text IS NULL OR r.title ILIKE '%' || $7 || '%')
          AND (r.published_version IS NOT NULL OR $8::boolean)
          AND ($8::boolean OR r.audience IN ('learner','both'))
        ORDER BY r.updated_at DESC,r.id LIMIT 100`,
      [params.data.workspaceId, query.data.levelId ?? null, query.data.subjectId ?? null, query.data.topicId ?? null, query.data.resourceType ?? null, query.data.audience ?? null, query.data.q ?? null, canEdit(role)]
    );
    return { resources: result.rows };
  });

  app.get('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_resource_id' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!role) return reply.code(404).send({ error: 'workspace_not_found' });
    const result = await pool.query(
      `SELECT r.id,r.framework_id,r.level_id,r.subject_id,r.topic_id,r.resource_type,r.audience,r.title,CASE WHEN NOT $4::boolean AND r.published_version IS NOT NULL THEN 'published' ELSE r.publication_status END AS publication_status,r.current_version,
              v.body_format,v.body_text,v.change_note,v.published_at,v.created_at AS version_created_at,v.review_status,v.review_note,v.submitted_at,v.reviewed_at,v.created_by AS version_author_id,v.reviewed_by AS reviewer_id,r.published_version,
              COALESCE(asset_list.assets,'[]'::json) AS assets,
              EXISTS(SELECT 1 FROM learning_resource_bookmarks b WHERE b.workspace_id=r.workspace_id AND b.account_id=$3 AND b.resource_id=r.id) AS bookmarked
         FROM learning_resources r JOIN learning_resource_versions v ON v.resource_id=r.id AND v.version=CASE WHEN $4::boolean THEN r.current_version ELSE r.published_version END
         LEFT JOIN LATERAL (SELECT json_agg(json_build_object('id',a.id,'filename',a.original_filename,'mediaType',a.media_type,'byteSize',a.byte_size,'sha256',a.sha256_hex) ORDER BY a.created_at,a.id) AS assets FROM learning_resource_assets a WHERE a.workspace_id=r.workspace_id AND a.resource_id=r.id AND a.version=v.version) asset_list ON TRUE
        WHERE r.workspace_id=$1 AND r.id=$2
          AND (r.published_version IS NOT NULL OR $4::boolean)
          AND ($4::boolean OR r.audience IN ('learner','both'))`,
      [workspaceId,resourceId,actor.id,canEdit(role)]
    );
    if (!result.rowCount) return reply.code(404).send({ error: 'resource_not_found' });
    return { resource: result.rows[0] };
  });

  app.put('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/bookmark', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_resource_id' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!role) return reply.code(404).send({ error: 'workspace_not_found' });
    const resource = await pool.query(`SELECT id FROM learning_resources WHERE workspace_id=$1 AND id=$2 AND published_version IS NOT NULL AND ($3::boolean OR audience IN ('learner','both'))`, [workspaceId,resourceId, canEdit(role)]);
    if (!resource.rowCount) return reply.code(404).send({ error: 'published_resource_not_found' });
    await pool.query(
      `INSERT INTO learning_resource_bookmarks(workspace_id,account_id,resource_id) VALUES($1,$2,$3) ON CONFLICT DO NOTHING`,
      [workspaceId,actor.id,resourceId]
    );
    return { resourceId, bookmarked: true };
  });

  app.delete('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/bookmark', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_resource_id' });
    const { workspaceId, resourceId } = params.data;
    if (!(await getWorkspaceRole(actor.id, workspaceId))) return reply.code(404).send({ error: 'workspace_not_found' });
    await pool.query(`DELETE FROM learning_resource_bookmarks WHERE workspace_id=$1 AND account_id=$2 AND resource_id=$3`, [workspaceId,actor.id,resourceId]);
    return { resourceId, bookmarked: false };
  });

  app.post('/api/v1/workspaces/:workspaceId/learning-resources', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = workspaceParams.safeParse(request.params);
    const body = createResourceSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_resource' });
    const workspaceId = params.data.workspaceId;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canEdit(role)) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const data = body.data;
    const refs = await pool.query(
      `SELECT 1 FROM curriculum_frameworks f JOIN curriculum_subjects s ON s.framework_id=f.id
        LEFT JOIN curriculum_levels l ON l.framework_id=f.id AND l.id=$3
        LEFT JOIN curriculum_topics t ON t.subject_id=s.id AND t.id=$4
       WHERE f.id=$1 AND s.id=$2 AND ($3::uuid IS NULL OR l.id IS NOT NULL)
         AND ($4::uuid IS NULL OR t.id IS NOT NULL)
         AND ($3::uuid IS NULL OR s.level_id IS NULL OR s.level_id=$3)`,
      [data.frameworkId, data.subjectId, data.levelId ?? null, data.topicId ?? null]
    );
    if (!refs.rowCount) return reply.code(400).send({ error: 'curriculum_reference_mismatch' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const created = await client.query(
        `INSERT INTO learning_resources(workspace_id,framework_id,level_id,subject_id,topic_id,resource_type,audience,title,created_by)
         VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9) RETURNING id,current_version,publication_status,created_at`,
        [workspaceId,data.frameworkId,data.levelId ?? null,data.subjectId,data.topicId ?? null,data.resourceType,data.audience,data.title,actor.id]
      );
      const resource = created.rows[0] as { id: string; current_version: number; publication_status: string; created_at: Date };
      await client.query(
        `INSERT INTO learning_resource_versions(resource_id,version,body_format,body_text,change_note,created_by)
         VALUES($1,1,'markdown',$2,$3,$4)`, [resource.id,data.body,data.changeNote ?? 'Initial version',actor.id]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata)
         VALUES($1,$2,'content.resource.created','learning_resource',$3,jsonb_build_object('resource_type',$4::text,'audience',$5::text))`,
        [actor.id,workspaceId,resource.id,data.resourceType,data.audience]
      );
      await client.query('COMMIT');
      return reply.code(201).send({ resource: { id: resource.id, version: 1, status: resource.publication_status, createdAt: resource.created_at } });
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  app.post('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/versions', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    const body = versionSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_resource_version' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canEdit(role)) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const current = await client.query(
        `SELECT r.current_version,v.review_status FROM learning_resources r
          JOIN learning_resource_versions v ON v.resource_id=r.id AND v.version=r.current_version
          WHERE r.id=$1 AND r.workspace_id=$2 FOR UPDATE OF r`, [resourceId,workspaceId]
      );
      if (!current.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'resource_not_found' }); }
      if ((current.rows[0] as { review_status: string }).review_status === 'pending') {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'current_version_is_under_review' });
      }
      const next = Number((current.rows[0] as { current_version: number }).current_version) + 1;
      await client.query(`INSERT INTO learning_resource_versions(resource_id,version,body_format,body_text,change_note,created_by) VALUES($1,$2,'markdown',$3,$4,$5)`, [resourceId,next,body.data.body,body.data.changeNote ?? null,actor.id]);
      await client.query(`UPDATE learning_resources SET current_version=$2,publication_status='draft',updated_at=now() WHERE id=$1`, [resourceId,next]);
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,'content.resource.version_created','learning_resource',$3,jsonb_build_object('version',$4::int))`, [actor.id,workspaceId,resourceId,next]);
      await client.query('COMMIT');
      return reply.code(201).send({ resourceId, version: next, status: 'draft' });
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  // Editors submit a specific current version for review. Published versions remain live
  // while a new version is being reviewed.
  app.post('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/submit-review', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_resource_id' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canEdit(role)) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const resource = await client.query(`SELECT current_version FROM learning_resources WHERE id=$1 AND workspace_id=$2 FOR UPDATE`, [resourceId, workspaceId]);
      if (!resource.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'resource_not_found' }); }
      const version = Number((resource.rows[0] as { current_version: number }).current_version);
      const currentVersion = await client.query(
        `SELECT review_status FROM learning_resource_versions WHERE resource_id=$1 AND version=$2 FOR UPDATE`,
        [resourceId, version]
      );
      const reviewStatus = String((currentVersion.rows[0] as { review_status: string } | undefined)?.review_status ?? '');
      // A retry after a lost response must be safe: pending means the original
      // submission already committed, so acknowledge it without another audit event.
      if (reviewStatus === 'pending') {
        await client.query('COMMIT');
        return { resourceId, version, status: 'pending', alreadySubmitted: true };
      }
      if (!['not_submitted', 'changes_requested'].includes(reviewStatus)) {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'version_already_in_review_or_approved' });
      }
      await client.query(
        `UPDATE learning_resource_versions SET review_status='pending',submitted_at=now(),reviewed_at=NULL,reviewed_by=NULL,review_note=NULL
          WHERE resource_id=$1 AND version=$2`,
        [resourceId, version]
      );
      await client.query(`UPDATE learning_resources SET publication_status='in_review',updated_at=now() WHERE id=$1`, [resourceId]);
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,'content.resource.submitted_for_review','learning_resource',$3,jsonb_build_object('version',$4::int))`, [actor.id, workspaceId, resourceId, version]);
      await client.query('COMMIT');
      return { resourceId, version, status: 'pending' };
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  // Only a publisher can approve or request changes. The submitter cannot approve
  // their own version, providing a genuine two-person review boundary.
  app.post('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/review', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    const body = z.object({ decision: z.enum(['approve','changes_requested']), note: z.string().trim().max(1000).optional() }).strict().safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_review' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canPublish(role)) return reply.code(403).send({ error: 'review_permission_required' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const resource = await client.query(`SELECT current_version FROM learning_resources WHERE id=$1 AND workspace_id=$2 FOR UPDATE`, [resourceId, workspaceId]);
      if (!resource.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'resource_not_found' }); }
      const version = Number((resource.rows[0] as { current_version: number }).current_version);
      const reviewed = await client.query(
        `UPDATE learning_resource_versions SET review_status=$3,reviewed_at=now(),reviewed_by=$4,review_note=$5
          WHERE resource_id=$1 AND version=$2 AND review_status='pending' AND created_by<>$4 RETURNING version`,
        [resourceId, version, body.data.decision === 'approve' ? 'approved' : 'changes_requested', actor.id, body.data.note ?? null]
      );
      if (!reviewed.rowCount) { await client.query('ROLLBACK'); return reply.code(409).send({ error: 'pending_review_not_found_or_self_review_blocked' }); }
      await client.query(`UPDATE learning_resources SET publication_status=$2,updated_at=now() WHERE id=$1`, [resourceId, body.data.decision === 'approve' ? 'in_review' : 'draft']);
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,$3,'learning_resource',$4,jsonb_build_object('version',$5::int,'note',$6::text))`, [actor.id, workspaceId, body.data.decision === 'approve' ? 'content.resource.review_approved' : 'content.resource.changes_requested', resourceId, version, body.data.note ?? null]);
      await client.query('COMMIT');
      return { resourceId, version, status: body.data.decision === 'approve' ? 'approved' : 'changes_requested' };
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  app.post('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/publish', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_resource_id' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canPublish(role)) return reply.code(403).send({ error: 'publish_permission_required' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const resource = await client.query(`SELECT current_version FROM learning_resources WHERE id=$1 AND workspace_id=$2 FOR UPDATE`, [resourceId,workspaceId]);
      if (!resource.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'resource_not_found' }); }
      const version = Number((resource.rows[0] as { current_version: number }).current_version);
      const approval = await client.query(`SELECT 1 FROM learning_resource_versions WHERE resource_id=$1 AND version=$2 AND review_status='approved' AND reviewed_by IS NOT NULL AND reviewed_by<>created_by`, [resourceId,version]);
      if (!approval.rowCount) { await client.query('ROLLBACK'); return reply.code(409).send({ error: 'version_requires_independent_review_approval' }); }
      await client.query(`UPDATE learning_resources SET publication_status='published',published_version=$2,updated_at=now() WHERE id=$1`, [resourceId,version]);
      await client.query(`UPDATE learning_resource_versions SET published_at=now() WHERE resource_id=$1 AND version=$2`, [resourceId,version]);
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,'content.resource.published','learning_resource',$3,jsonb_build_object('version',$4::int))`, [actor.id,workspaceId,resourceId,version]);
      await client.query('COMMIT');
      return { resourceId, version, status: 'published' };
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
  });

  app.post('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets', { bodyLimit: 12 * 1024 * 1024 }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid() }).safeParse(request.params);
    if (!params.success || !Buffer.isBuffer(request.body)) return reply.code(400).send({ error: 'invalid_asset_upload' });
    const { workspaceId, resourceId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canEdit(role)) return reply.code(404).send({ error: 'workspace_not_found_or_write_access_denied' });
    const contentTypeHeader = request.headers['content-type'];
    const mediaType = (Array.isArray(contentTypeHeader) ? contentTypeHeader[0] ?? '' : contentTypeHeader ?? '').split(';')[0]!.trim().toLowerCase();
    const allowedTypes = new Set(['application/pdf','application/vnd.openxmlformats-officedocument.wordprocessingml.document','image/jpeg','image/png']);
    const bytes = request.body;
    const signatureValid = mediaType === 'application/pdf' ? bytes.subarray(0,5).toString('ascii') === '%PDF-'
      : mediaType === 'image/png' ? bytes.subarray(0,8).equals(Buffer.from([137,80,78,71,13,10,26,10]))
      : mediaType === 'image/jpeg' ? bytes.subarray(0,3).equals(Buffer.from([255,216,255]))
      : mediaType === 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' ? bytes.subarray(0,2).toString('ascii') === 'PK' : false;
    if (!allowedTypes.has(mediaType) || !signatureValid || bytes.length < 1 || bytes.length > 12 * 1024 * 1024) return reply.code(415).send({ error: 'unsupported_or_oversized_asset' });
    const rawName = String(request.headers['x-file-name'] ?? 'resource-file').normalize('NFKC');
    const filename = rawName.split(/[\/]/).pop()!.replace(/[^a-zA-Z0-9._ -]/g, '_').trim().slice(0, 180) || 'resource-file';
    const storageKey = randomUUID();
    const storageRoot = resolve(env.RESOURCE_STORAGE_DIR);
    const storagePath = resolve(storageRoot, storageKey);
    if (!storagePath.startsWith(storageRoot + '/') ) return reply.code(400).send({ error: 'invalid_storage_key' });
    const digest = createHash('sha256').update(bytes).digest('hex');
    await mkdir(storageRoot, { recursive: true, mode: 0o700 });
    await chmod(storageRoot, 0o700);
    await writeFile(storagePath, bytes, { flag: 'wx', mode: 0o600 });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const resource = await client.query(
        `SELECT r.current_version,v.review_status FROM learning_resources r
          JOIN learning_resource_versions v ON v.resource_id=r.id AND v.version=r.current_version
          WHERE r.id=$1 AND r.workspace_id=$2 FOR UPDATE OF r`, [resourceId,workspaceId]
      );
      if (!resource.rowCount) { await client.query('ROLLBACK'); await rm(storagePath, { force: true }); return reply.code(404).send({ error: 'resource_not_found' }); }
      const current = resource.rows[0] as { current_version: number; review_status: string };
      if (!['not_submitted','changes_requested'].includes(current.review_status)) {
        await client.query('ROLLBACK'); await rm(storagePath, { force: true });
        return reply.code(409).send({ error: 'current_version_locked_for_review_or_approved' });
      }
      const version = Number(current.current_version);
      const created = await client.query(
        `INSERT INTO learning_resource_assets(workspace_id,resource_id,version,original_filename,media_type,byte_size,sha256_hex,storage_key,uploaded_by)
         VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9) RETURNING id,version,original_filename,media_type,byte_size,sha256_hex,created_at`,
        [workspaceId,resourceId,version,filename,mediaType,bytes.length,digest,storageKey,actor.id]
      );
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,'content.resource.asset_uploaded','learning_resource',$3,jsonb_build_object('asset_id',$4::uuid,'version',$5::int,'byte_size',$6::bigint,'media_type',$7::text))`, [actor.id,workspaceId,resourceId,(created.rows[0] as {id:string}).id,version,bytes.length,mediaType]);
      await client.query('COMMIT');
      return reply.code(201).send({ asset: created.rows[0] });
    } catch (error) {
      await client.query('ROLLBACK');
      await rm(storagePath, { force: true });
      throw error;
    } finally { client.release(); }
  });

  app.delete('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid(), assetId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_asset_id' });
    const { workspaceId, resourceId, assetId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!canEdit(role)) return reply.code(404).send({ error: 'asset_not_found' });
    const client = await pool.connect();
    let storageKey: string | null = null;
    try {
      await client.query('BEGIN');
      const resource = await client.query(`SELECT current_version FROM learning_resources WHERE id=$1 AND workspace_id=$2 FOR UPDATE`, [resourceId,workspaceId]);
      if (!resource.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'asset_not_found' }); }
      const version = Number((resource.rows[0] as {current_version:number}).current_version);
      const state = await client.query(`SELECT review_status FROM learning_resource_versions WHERE resource_id=$1 AND version=$2`, [resourceId,version]);
      const reviewStatus = String((state.rows[0] as {review_status:string} | undefined)?.review_status ?? '');
      if (!['not_submitted','changes_requested'].includes(reviewStatus)) { await client.query('ROLLBACK'); return reply.code(409).send({ error: 'current_version_locked_for_review_or_approved' }); }
      const asset = await client.query(`SELECT storage_key FROM learning_resource_assets WHERE id=$1 AND workspace_id=$2 AND resource_id=$3 AND version=$4 FOR UPDATE`, [assetId,workspaceId,resourceId,version]);
      if (!asset.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'asset_not_found' }); }
      storageKey = String((asset.rows[0] as {storage_key:string}).storage_key);
      await client.query(`INSERT INTO learning_resource_asset_cleanup_jobs(storage_key) VALUES($1) ON CONFLICT(storage_key) DO NOTHING`, [storageKey]);
      await client.query(`DELETE FROM learning_resource_assets WHERE id=$1 AND workspace_id=$2 AND resource_id=$3 AND version=$4`, [assetId,workspaceId,resourceId,version]);
      await client.query(`INSERT INTO audit_events(actor_account_id,workspace_id,event_type,target_type,target_id,metadata) VALUES($1,$2,'content.resource.asset_removed','learning_resource',$3,jsonb_build_object('asset_id',$4::uuid,'version',$5::int))`, [actor.id,workspaceId,resourceId,assetId,version]);
      await client.query('COMMIT');
    } catch (error) { await client.query('ROLLBACK'); throw error; }
    finally { client.release(); }
    // Binary cleanup is handled by the durable outbox worker after commit.
    return { resourceId, assetId, removed: true, cleanupQueued: Boolean(storageKey) };
  });

  app.get('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ workspaceId: z.string().uuid(), resourceId: z.string().uuid(), assetId: z.string().uuid() }).safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_asset_id' });
    const { workspaceId, resourceId, assetId } = params.data;
    const role = await getWorkspaceRole(actor.id, workspaceId);
    if (!role) return reply.code(404).send({ error: 'asset_not_found' });
    const result = await pool.query(
      `SELECT a.storage_key,a.original_filename,a.media_type,a.byte_size,a.sha256_hex
         FROM learning_resource_assets a JOIN learning_resources r ON r.id=a.resource_id AND r.workspace_id=a.workspace_id
        WHERE a.workspace_id=$1 AND a.resource_id=$2 AND a.id=$3
          AND (CASE WHEN $4::boolean THEN a.version=r.current_version ELSE a.version=r.published_version END)
          AND ($4::boolean OR r.audience IN ('learner','both'))`,
      [workspaceId,resourceId,assetId,canEdit(role)]
    );
    if (!result.rowCount) return reply.code(404).send({ error: 'asset_not_found' });
    const asset = result.rows[0] as { storage_key:string; original_filename:string; media_type:string; byte_size:number; sha256_hex:string };
    try {
      const bytes = await readFile(resolve(env.RESOURCE_STORAGE_DIR, asset.storage_key));
      if (bytes.length !== Number(asset.byte_size) || createHash('sha256').update(bytes).digest('hex') !== asset.sha256_hex) return reply.code(500).send({ error: 'asset_integrity_check_failed' });
      return reply.header('content-type',asset.media_type)
        .header('content-length',bytes.length)
        .header('content-disposition',`attachment; filename="${asset.original_filename}"`)
        .header('cache-control','private, no-store')
        .send(bytes);
    } catch { return reply.code(404).send({ error: 'asset_file_unavailable' }); }
  });

}
