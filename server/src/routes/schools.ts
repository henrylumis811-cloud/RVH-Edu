import type { FastifyInstance } from 'fastify';
import { z } from 'zod';
import { pool } from '../db/pool.js';
import { authenticateRequest } from './auth.js';

const createSchoolSchema = z.object({
  name: z.string().trim().min(2).max(180),
  schoolCode: z.string().trim().toUpperCase().regex(/^[A-Z0-9][A-Z0-9-]{2,19}$/),
  schoolType: z.enum(['primary', 'secondary', 'mixed', 'other']),
  countryCode: z.string().trim().toUpperCase().length(2).default('UG'),
  district: z.string().trim().max(120).optional(),
  subcounty: z.string().trim().max(120).optional(),
  address: z.string().trim().max(300).optional(),
  phoneE164: z.string().trim().regex(/^\+[1-9]\d{7,14}$/).optional(),
  contactEmail: z.string().trim().email().max(254).optional(),
  ownerEmail: z.string().trim().email().max(254).optional()
}).strict();
const idSchema = z.object({ id: z.string().uuid() }).strict();

async function hasPlatformSchoolAccess(accountId: string): Promise<boolean> {
  const result = await pool.query(
    `SELECT 1 FROM platform_admin_roles
      WHERE account_id = $1 AND role IN ('root_admin', 'platform_admin') AND status = 'active' LIMIT 1`,
    [accountId]
  );
  return Boolean(result.rowCount);
}
async function isRootAdmin(accountId: string): Promise<boolean> {
  const result = await pool.query(
    `SELECT 1 FROM platform_admin_roles WHERE account_id = $1 AND role = 'root_admin' AND status = 'active' LIMIT 1`,
    [accountId]
  );
  return Boolean(result.rowCount);
}

const schoolSelect = `SELECT w.id, w.name, w.country_code, w.status, w.created_at,
  s.school_code, s.school_type, s.district, s.subcounty, s.address,
  s.phone_e164, s.contact_email
  FROM workspaces w JOIN school_profiles s ON s.workspace_id = w.id`;

export async function registerSchoolRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/admin/schools', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    if (!(await hasPlatformSchoolAccess(actor.id))) return reply.code(403).send({ error: 'platform_school_access_required' });
    const result = await pool.query(`${schoolSelect} WHERE w.workspace_type = 'school' ORDER BY w.created_at DESC`);
    return { schools: result.rows.map(toSchoolDto) };
  });

  app.post('/api/v1/admin/schools', { config: { rateLimit: { max: 20, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    if (!(await isRootAdmin(actor.id))) return reply.code(403).send({ error: 'root_admin_required' });
    const parsed = createSchoolSchema.safeParse(request.body);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_request', details: parsed.error.issues.map(i => ({ path: i.path, message: i.message })) });

    const data = parsed.data;
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      let ownerId: string | null = null;
      if (data.ownerEmail) {
        const owner = await client.query(`SELECT id FROM accounts WHERE lower(email) = $1 AND status = 'active' FOR UPDATE`, [data.ownerEmail.toLowerCase()]);
        if (!owner.rowCount) {
          await client.query('ROLLBACK');
          return reply.code(404).send({ error: 'active_owner_account_not_found' });
        }
        ownerId = (owner.rows[0] as { id: string }).id;
      }
      const workspace = await client.query(
        `INSERT INTO workspaces(workspace_type, name, country_code, created_by)
         VALUES ('school', $1, $2, $3) RETURNING id, name, country_code, status, created_at`,
        [data.name, data.countryCode, actor.id]
      );
      const w = workspace.rows[0] as { id: string; name: string; country_code: string; status: string; created_at: Date };
      await client.query(
        `INSERT INTO school_profiles(workspace_id, school_code, school_type, district, subcounty, address, phone_e164, contact_email)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8)`,
        [w.id, data.schoolCode, data.schoolType, data.district ?? null, data.subcounty ?? null,
          data.address ?? null, data.phoneE164 ?? null, data.contactEmail?.toLowerCase() ?? null]
      );
      if (ownerId) {
        await client.query(
          `INSERT INTO workspace_memberships(workspace_id, account_id, role, status)
           VALUES ($1, $2, 'owner', 'active')`, [w.id, ownerId]
        );
      }
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.created', 'workspace', $2,
                 jsonb_build_object('school_code', $3::text, 'school_type', $4::text, 'owner_account_id', $5::text))`,
        [actor.id, w.id, data.schoolCode, data.schoolType, ownerId]
      );
      await client.query('COMMIT');
      return reply.code(201).send({ school: {
        id: w.id, name: w.name, schoolCode: data.schoolCode, schoolType: data.schoolType,
        countryCode: w.country_code, status: w.status, district: data.district ?? null,
        subcounty: data.subcounty ?? null, address: data.address ?? null,
        phoneE164: data.phoneE164 ?? null, contactEmail: data.contactEmail?.toLowerCase() ?? null,
        ownerAccountId: ownerId, createdAt: w.created_at
      } });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'school_code_already_exists' });
      throw error;
    } finally { client.release(); }
  });

  app.get('/api/v1/admin/schools/:id', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    if (!(await isRootAdmin(actor.id))) return reply.code(403).send({ error: 'root_admin_required' });
    const parsed = idSchema.safeParse(request.params);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_school_id' });
    const result = await pool.query(`${schoolSelect} WHERE w.id = $1 AND w.workspace_type = 'school'`, [parsed.data.id]);
    if (!result.rowCount) return reply.code(404).send({ error: 'school_not_found' });
    const membership = await pool.query(
      `SELECT a.id, a.display_name, a.email, m.role, m.status
         FROM workspace_memberships m JOIN accounts a ON a.id = m.account_id
        WHERE m.workspace_id = $1 ORDER BY m.created_at`, [parsed.data.id]
    );
    return { school: toSchoolDto(result.rows[0]), members: membership.rows.map((row: {
      id: string; display_name: string; email: string | null; role: string; status: string;
    }) => ({ accountId: row.id, displayName: row.display_name, email: row.email, role: row.role, status: row.status })) };
  });
}

function toSchoolDto(row: {
  id: string; name: string; country_code: string; status: string; created_at: Date;
  school_code: string; school_type: string; district: string | null; subcounty: string | null;
  address: string | null; phone_e164: string | null; contact_email: string | null;
}) {
  return {
    id: row.id, name: row.name, schoolCode: row.school_code, schoolType: row.school_type,
    countryCode: row.country_code, status: row.status, district: row.district,
    subcounty: row.subcounty, address: row.address, phoneE164: row.phone_e164,
    contactEmail: row.contact_email, createdAt: row.created_at
  };
}
