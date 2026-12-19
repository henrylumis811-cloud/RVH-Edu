import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import type { PoolClient } from 'pg';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

const paramsSchema = z.object({ id: z.string().uuid() }).strict();
const addMemberSchema = z.object({
  email: z.string().trim().email().max(254),
  role: z.enum(['school_admin', 'teacher', 'learner', 'content_editor', 'viewer']),
  reason: z.string().trim().min(3).max(500)
}).strict();
const revokeSchema = z.object({ reason: z.string().trim().min(3).max(500) }).strict();

const elevatedSchoolRoles = new Set(['owner', 'school_admin']);
const manageableRoles = new Set(['school_admin', 'teacher', 'learner', 'content_editor', 'viewer']);

type Actor = { id: string };

async function canManageSchool(actor: Actor, workspaceId: string): Promise<{ allowed: boolean; role: string | null; root: boolean }> {
  const result = await pool.query(
    `SELECT
       EXISTS (SELECT 1 FROM platform_admin_roles p WHERE p.account_id = $1 AND p.role = 'root_admin' AND p.status = 'active') AS is_root,
       (SELECT m.role FROM workspace_memberships m JOIN workspaces w ON w.id = m.workspace_id
         WHERE m.workspace_id = $2 AND m.account_id = $1 AND m.status = 'active'
           AND w.workspace_type = 'school' AND w.status = 'active') AS school_role`,
    [actor.id, workspaceId]
  );
  const row = result.rows[0] as { is_root: boolean; school_role: string | null } | undefined;
  const root = row?.is_root === true;
  const role = row?.school_role ?? null;
  return { allowed: root || elevatedSchoolRoles.has(role ?? ''), role, root };
}

async function canManageSchoolInTransaction(client: PoolClient, actor: Actor, workspaceId: string): Promise<{ allowed: boolean; role: string | null; root: boolean }> {
  const rootResult = await client.query(
    `SELECT id FROM platform_admin_roles
      WHERE account_id = $1 AND role = 'root_admin' AND status = 'active' FOR SHARE`,
    [actor.id]
  );
  const memberResult = await client.query(
    `SELECT m.role FROM workspace_memberships m
      WHERE m.workspace_id = $1 AND m.account_id = $2 AND m.status = 'active' FOR SHARE`,
    [workspaceId, actor.id]
  );
  const root = Boolean(rootResult.rowCount);
  const role = memberResult.rowCount ? (memberResult.rows[0] as { role: string }).role : null;
  return { allowed: root || elevatedSchoolRoles.has(role ?? ''), role, root };
}

export async function registerSchoolMemberRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/admin/schools/:id/members', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = paramsSchema.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_school_id' });
    const access = await canManageSchool(actor, params.data.id);
    if (!access.allowed) return reply.code(403).send({ error: 'school_membership_management_required' });
    const result = await pool.query(
      `SELECT a.id AS account_id, a.display_name, a.email, m.role, m.status, m.created_at
         FROM workspace_memberships m JOIN accounts a ON a.id = m.account_id
        WHERE m.workspace_id = $1 ORDER BY m.created_at, a.display_name`,
      [params.data.id]
    );
    return { members: result.rows.map((row: {
      account_id: string; display_name: string; email: string | null; role: string; status: string; created_at: Date;
    }) => ({ accountId: row.account_id, displayName: row.display_name, email: row.email,
      role: row.role, status: row.status, joinedAt: row.created_at })) };
  });

  app.post('/api/v1/admin/schools/:id/members', { config: { rateLimit: { max: 30, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = paramsSchema.safeParse(request.params);
    const body = addMemberSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });

    const access = await canManageSchool(actor, params.data.id);
    if (!access.allowed) return reply.code(403).send({ error: 'school_membership_management_required' });
    if (!manageableRoles.has(body.data.role)) return reply.code(400).send({ error: 'invalid_school_role' });
    if (body.data.role === 'school_admin' && !access.root && access.role !== 'owner') {
      return reply.code(403).send({ error: 'only_school_owner_or_root_can_appoint_school_admin' });
    }

    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const workspace = await client.query(
        `SELECT id FROM workspaces WHERE id = $1 AND workspace_type = 'school' AND status = 'active' FOR UPDATE`,
        [params.data.id]
      );
      if (!workspace.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_school_not_found' });
      }
      const currentAccess = await canManageSchoolInTransaction(client, actor, params.data.id);
      if (!currentAccess.allowed) {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'school_membership_management_required' });
      }
      if (body.data.role === 'school_admin' && !currentAccess.root && currentAccess.role !== 'owner') {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'only_school_owner_or_root_can_appoint_school_admin' });
      }
      const account = await client.query(
        `SELECT id, display_name, email FROM accounts WHERE lower(email) = $1 AND status = 'active' FOR UPDATE`,
        [body.data.email.toLowerCase()]
      );
      if (!account.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_account_not_found', message: 'The person must have an active RVH account before being added.' });
      }
      const target = account.rows[0] as { id: string; display_name: string; email: string };
      const existing = await client.query(
        `SELECT role, status FROM workspace_memberships WHERE workspace_id = $1 AND account_id = $2 FOR UPDATE`,
        [params.data.id, target.id]
      );
      if (existing.rowCount && (existing.rows[0] as { status: string }).status === 'active') {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'account_already_active_member' });
      }
      if (existing.rowCount) {
        await client.query(
          `UPDATE workspace_memberships SET role = $3, status = 'active', created_at = now()
            WHERE workspace_id = $1 AND account_id = $2`,
          [params.data.id, target.id, body.data.role]
        );
      } else {
        await client.query(
          `INSERT INTO workspace_memberships(workspace_id, account_id, role, status)
           VALUES ($1, $2, $3, 'active')`,
          [params.data.id, target.id, body.data.role]
        );
      }
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.member.added', 'account', $3,
                 jsonb_build_object('role', $4::text, 'email', $5::text, 'reason', $6::text))`,
        [actor.id, params.data.id, target.id, body.data.role, target.email, body.data.reason]
      );
      await client.query('COMMIT');
      return reply.code(201).send({ member: { accountId: target.id, displayName: target.display_name,
        email: target.email, role: body.data.role, status: 'active' } });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      throw error;
    } finally { client.release(); }
  });

  app.delete('/api/v1/admin/schools/:id/members/:accountId', { config: { rateLimit: { max: 30, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ id: z.string().uuid(), accountId: z.string().uuid() }).strict().safeParse(request.params);
    const body = revokeSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const access = await canManageSchool(actor, params.data.id);
    if (!access.allowed) return reply.code(403).send({ error: 'school_membership_management_required' });

    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const workspace = await client.query(
        `SELECT id FROM workspaces WHERE id = $1 AND workspace_type = 'school' AND status = 'active' FOR UPDATE`,
        [params.data.id]
      );
      if (!workspace.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_school_not_found' });
      }
      const currentAccess = await canManageSchoolInTransaction(client, actor, params.data.id);
      if (!currentAccess.allowed) {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'school_membership_management_required' });
      }
      const member = await client.query(
        `SELECT role, status FROM workspace_memberships WHERE workspace_id = $1 AND account_id = $2 FOR UPDATE`,
        [params.data.id, params.data.accountId]
      );
      if (!member.rowCount || (member.rows[0] as { status: string }).status !== 'active') {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_school_membership_not_found' });
      }
      const targetRole = (member.rows[0] as { role: string }).role;
      if (targetRole === 'owner') {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'school_owner_cannot_be_removed', message: 'Transfer school ownership before removing the owner.' });
      }
      if (targetRole === 'school_admin' && !currentAccess.root && currentAccess.role !== 'owner') {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'only_school_owner_or_root_can_remove_school_admin' });
      }
      await client.query(
        `UPDATE workspace_memberships SET status = 'revoked' WHERE workspace_id = $1 AND account_id = $2`,
        [params.data.id, params.data.accountId]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.member.revoked', 'account', $3,
                 jsonb_build_object('role', $4::text, 'reason', $5::text))`,
        [actor.id, params.data.id, params.data.accountId, targetRole, body.data.reason]
      );
      await client.query('COMMIT');
      return { revoked: true, accountId: params.data.accountId, role: targetRole };
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      throw error;
    } finally { client.release(); }
  });
}
