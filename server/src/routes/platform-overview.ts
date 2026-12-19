import type { FastifyInstance } from 'fastify';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

async function isRootAdmin(accountId: string): Promise<boolean> {
  const result = await pool.query(
    `SELECT 1 FROM platform_admin_roles
      WHERE account_id = $1 AND role = 'root_admin' AND status = 'active'
      LIMIT 1`,
    [accountId]
  );
  return Boolean(result.rowCount);
}

export async function registerPlatformOverviewRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/admin/platform/overview', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    if (!(await isRootAdmin(actor.id))) return reply.code(403).send({ error: 'root_admin_required' });

    const [counts, activity] = await Promise.all([
      pool.query(`
        SELECT
          (SELECT count(*)::int FROM accounts) AS total_users,
          (SELECT count(*)::int FROM accounts WHERE status = 'active') AS active_users,
          (SELECT count(*)::int FROM accounts WHERE status = 'suspended') AS suspended_users,
          (SELECT count(DISTINCT s.account_id)::int FROM auth_sessions s
             JOIN accounts a ON a.id = s.account_id
            WHERE s.revoked_at IS NULL AND s.expires_at > now()
              AND s.last_used_at >= now() - interval '30 days'
              AND a.status = 'active') AS active_users_30d,
          (SELECT count(*)::int FROM workspaces WHERE workspace_type = 'school') AS total_schools,
          (SELECT count(*)::int FROM workspaces WHERE workspace_type = 'school' AND status = 'active') AS active_schools,
          (SELECT count(*)::int FROM workspace_memberships WHERE status = 'active') AS active_memberships,
          (SELECT count(*)::int FROM learning_resources WHERE publication_status = 'published') AS published_resources,
          (SELECT count(*)::int FROM subscriptions WHERE status IN ('trialing','active','grace')) AS active_subscriptions,
          (SELECT count(*)::int FROM audit_events WHERE created_at >= now() - interval '24 hours') AS audit_events_24h
      `),
      pool.query(`
        SELECT e.id, e.event_type, e.target_type, e.created_at,
               a.display_name AS actor_name, w.name AS workspace_name
          FROM audit_events e
          LEFT JOIN accounts a ON a.id = e.actor_account_id
          LEFT JOIN workspaces w ON w.id = e.workspace_id
         ORDER BY e.created_at DESC
         LIMIT 25
      `)
    ]);

    const row = counts.rows[0];
    if (!row) throw new Error('platform_overview_metrics_unavailable');
    return {
      generatedAt: new Date().toISOString(),
      metrics: {
        totalUsers: Number(row.total_users),
        activeUsers: Number(row.active_users),
        suspendedUsers: Number(row.suspended_users),
        activeUsers30d: Number(row.active_users_30d),
        totalSchools: Number(row.total_schools),
        activeSchools: Number(row.active_schools),
        activeMemberships: Number(row.active_memberships),
        publishedResources: Number(row.published_resources),
        activeSubscriptions: Number(row.active_subscriptions),
        auditEvents24h: Number(row.audit_events_24h)
      },
      activity: activity.rows.map((event: {
        id: string; event_type: string; target_type: string | null; created_at: Date;
        actor_name: string | null; workspace_name: string | null;
      }) => ({
        id: event.id,
        eventType: event.event_type,
        targetType: event.target_type,
        actorName: event.actor_name ?? 'System',
        workspaceName: event.workspace_name,
        createdAt: event.created_at
      }))
    };
  });
}
