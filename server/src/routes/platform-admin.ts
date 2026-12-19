import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

const delegableRoles = [
  'platform_admin',
  'billing_admin',
  'content_admin',
  'support_admin',
  'infrastructure_admin'
] as const;

const grantSchema = z.object({
  email: z.string().trim().email().max(254),
  role: z.enum(delegableRoles),
  reason: z.string().trim().min(3).max(500)
}).strict();
const revokeSchema = z.object({
  reason: z.string().trim().min(3).max(500)
}).strict();
const grantParamsSchema = z.object({ id: z.string().uuid() }).strict();

async function isActiveRootAdmin(accountId: string): Promise<boolean> {
  const result = await pool.query(
    `SELECT 1 FROM platform_admin_roles
      WHERE account_id = $1 AND role = 'root_admin' AND status = 'active'
      LIMIT 1`,
    [accountId]
  );
  return Boolean(result.rowCount);
}

export async function registerPlatformAdminRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/admin/platform-admins', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    if (!(await isActiveRootAdmin(actor.id))) return reply.code(403).send({ error: 'root_admin_required' });

    const result = await pool.query(
      `SELECT r.id AS grant_id, a.id AS account_id, a.display_name, a.email,
              r.role, r.grant_reason, r.granted_at, r.granted_by_account_id
         FROM platform_admin_roles r
         JOIN accounts a ON a.id = r.account_id
        WHERE r.role <> 'root_admin' AND r.status = 'active'
        ORDER BY r.granted_at DESC`
    );
    return { administrators: result.rows.map((row: {
      grant_id: string; account_id: string; display_name: string; email: string | null;
      role: string; grant_reason: string; granted_at: Date; granted_by_account_id: string | null;
    }) => ({
      grantId: row.grant_id,
      account: { id: row.account_id, displayName: row.display_name, email: row.email },
      role: row.role,
      reason: row.grant_reason,
      grantedAt: row.granted_at,
      grantedByAccountId: row.granted_by_account_id
    })) };
  });

  app.post('/api/v1/admin/platform-admins', { config: { rateLimit: { max: 10, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const parsed = grantSchema.safeParse(request.body);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_request', details: parsed.error.issues.map(i => ({ path: i.path, message: i.message })) });

    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      await client.query("SELECT pg_advisory_xact_lock(hashtext('rvh_edu_platform_admin_governance'))");
      const root = await client.query(
        `SELECT 1 FROM platform_admin_roles
          WHERE account_id = $1 AND role = 'root_admin' AND status = 'active'
          LIMIT 1`, [actor.id]
      );
      if (!root.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'root_admin_required' });
      }
      const target = await client.query(
        `SELECT id, display_name, email, status FROM accounts WHERE lower(email) = $1 FOR UPDATE`,
        [parsed.data.email.toLowerCase()]
      );
      if (!target.rowCount || (target.rows[0] as { status: string }).status !== 'active') {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_account_not_found' });
      }
      const account = target.rows[0] as { id: string; display_name: string; email: string | null; status: string };
      if (account.id === actor.id) {
        await client.query('ROLLBACK');
        return reply.code(400).send({ error: 'cannot_delegate_role_to_root_account' });
      }
      const inserted = await client.query(
        `INSERT INTO platform_admin_roles(account_id, role, status, granted_by_account_id, grant_reason)
         VALUES ($1, $2, 'active', $3, $4)
         RETURNING id, role, grant_reason, granted_at`,
        [account.id, parsed.data.role, actor.id, parsed.data.reason]
      );
      const grant = inserted.rows[0] as { id: string; role: string; grant_reason: string; granted_at: Date };
      await client.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
         VALUES ($1, 'platform.admin_role.granted', 'account', $2,
                 jsonb_build_object('grant_id', $3::text, 'role', $4::text, 'reason', $5::text))`,
        [actor.id, account.id, grant.id, grant.role, grant.grant_reason]
      );
      await client.query('COMMIT');
      return reply.code(201).send({
        grant: { id: grant.id, role: grant.role, reason: grant.grant_reason, grantedAt: grant.granted_at },
        account: { id: account.id, displayName: account.display_name, email: account.email }
      });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'active_role_already_granted' });
      throw error;
    } finally {
      client.release();
    }
  });

  app.delete('/api/v1/admin/platform-admins/:id', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = grantParamsSchema.safeParse(request.params);
    const body = revokeSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });

    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      await client.query("SELECT pg_advisory_xact_lock(hashtext('rvh_edu_platform_admin_governance'))");
      const root = await client.query(
        `SELECT 1 FROM platform_admin_roles
          WHERE account_id = $1 AND role = 'root_admin' AND status = 'active'
          LIMIT 1`, [actor.id]
      );
      if (!root.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'root_admin_required' });
      }
      const revoked = await client.query(
        `UPDATE platform_admin_roles
            SET status = 'revoked', revoked_by_account_id = $2,
                revoked_at = now(), revoke_reason = $3
          WHERE id = $1 AND role <> 'root_admin' AND status = 'active'
          RETURNING id, account_id, role`,
        [params.data.id, actor.id, body.data.reason]
      );
      if (!revoked.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(404).send({ error: 'active_delegated_grant_not_found' });
      }
      const grant = revoked.rows[0] as { id: string; account_id: string; role: string };
      await client.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
         VALUES ($1, 'platform.admin_role.revoked', 'account', $2,
                 jsonb_build_object('grant_id', $3::text, 'role', $4::text, 'reason', $5::text))`,
        [actor.id, grant.account_id, grant.id, grant.role, body.data.reason]
      );
      await client.query('COMMIT');
      return { revoked: true, grantId: grant.id, accountId: grant.account_id, role: grant.role };
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      throw error;
    } finally {
      client.release();
    }
  });
}
