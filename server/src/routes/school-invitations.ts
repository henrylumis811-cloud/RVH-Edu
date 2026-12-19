import type { FastifyInstance } from 'fastify';
import type { PoolClient } from 'pg';
import { createHash, randomBytes, scrypt as scryptCallback } from 'node:crypto';
import { z } from 'zod';
import { pool } from '../db/pool.js';
import { env } from '../config/env.js';
import { authenticateRequest } from './auth.js';
import { sendSchoolInvitationEmail } from '../services/email.js';

const hashPassword = (password: string, salt: Buffer): Promise<Buffer> =>
  new Promise((resolve, reject) => {
    scryptCallback(password, salt, 64, { N: 16384, r: 8, p: 1, maxmem: 64 * 1024 * 1024 }, (error, derivedKey) => {
      if (error) reject(error);
      else resolve(derivedKey);
    });
  });
const digest = (token: string): Buffer => createHash('sha256').update(token, 'utf8').digest();
const inviteParams = z.object({ id: z.string().uuid() }).strict();
const createInviteSchema = z.object({
  email: z.string().trim().email().max(254),
  role: z.enum(['school_admin', 'teacher', 'learner', 'content_editor', 'viewer']),
  reason: z.string().trim().min(3).max(500)
}).strict();
const revokeSchema = z.object({ reason: z.string().trim().min(3).max(500) }).strict();
const acceptSchema = z.object({
  token: z.string().min(40).max(100),
  displayName: z.string().trim().min(2).max(100).optional(),
  password: z.string().min(12).max(128).optional()
}).strict();

type Actor = { id: string; displayName: string; email: string | null };
const elevatedRoles = new Set(['owner', 'school_admin']);

async function schoolAccess(client: PoolClient, actorId: string, workspaceId: string) {
  const root = await client.query(
    `SELECT 1 FROM platform_admin_roles
      WHERE account_id = $1 AND role = 'root_admin' AND status = 'active' FOR SHARE`, [actorId]
  );
  const membership = await client.query(
    `SELECT role FROM workspace_memberships
      WHERE workspace_id = $1 AND account_id = $2 AND status = 'active' FOR SHARE`, [workspaceId, actorId]
  );
  const role = membership.rowCount ? (membership.rows[0] as { role: string }).role : null;
  return { root: Boolean(root.rowCount), role, allowed: Boolean(root.rowCount) || elevatedRoles.has(role ?? '') };
}

async function ensurePersonalWorkspace(client: PoolClient, accountId: string, displayName: string) {
  // Serialize creation for this account, so simultaneous invitation acceptances
  // cannot create multiple personal workspaces.
  await client.query('SELECT pg_advisory_xact_lock(hashtext($1))', [`rvh-personal-workspace:${accountId}`]);
  const existing = await client.query(
    `SELECT w.id FROM workspaces w JOIN workspace_memberships m ON m.workspace_id = w.id
      WHERE w.workspace_type = 'personal' AND m.account_id = $1 AND m.role = 'owner' AND m.status = 'active'
      LIMIT 1`, [accountId]
  );
  if (existing.rowCount) return (existing.rows[0] as { id: string }).id;
  const created = await client.query(
    `INSERT INTO workspaces(workspace_type, name, country_code, created_by)
     VALUES ('personal', $1, 'UG', $2) RETURNING id`, [`${displayName}'s Workspace`, accountId]
  );
  const workspaceId = (created.rows[0] as { id: string }).id;
  await client.query(
    `INSERT INTO workspace_memberships(workspace_id, account_id, role, status)
     VALUES ($1, $2, 'owner', 'active')`, [workspaceId, accountId]
  );
  return workspaceId;
}

export async function registerSchoolInvitationRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/v1/admin/schools/:id/invitations', async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = inviteParams.safeParse(request.params);
    if (!params.success) return reply.code(400).send({ error: 'invalid_school_id' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const workspace = await client.query(
        `SELECT id FROM workspaces WHERE id = $1 AND workspace_type = 'school' AND status = 'active' FOR SHARE`, [params.data.id]
      );
      if (!workspace.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'active_school_not_found' }); }
      const access = await schoolAccess(client, actor.id, params.data.id);
      if (!access.allowed) { await client.query('ROLLBACK'); return reply.code(403).send({ error: 'school_membership_management_required' }); }
      const result = await client.query(
        `SELECT id, email, role, status, invited_by_account_id, created_at, expires_at, accepted_at
           FROM school_invitations WHERE workspace_id = $1 ORDER BY created_at DESC LIMIT 100`, [params.data.id]
      );
      await client.query('COMMIT');
      return { invitations: result.rows.map((row: {
        id: string; email: string; role: string; status: string; invited_by_account_id: string;
        created_at: Date; expires_at: Date; accepted_at: Date | null;
      }) => ({ id: row.id, email: row.email, role: row.role, status: row.status,
        invitedByAccountId: row.invited_by_account_id, createdAt: row.created_at,
        expiresAt: row.expires_at, acceptedAt: row.accepted_at })) };
    } catch (error) { await client.query('ROLLBACK').catch(() => undefined); throw error; }
    finally { client.release(); }
  });

  app.post('/api/v1/admin/schools/:id/invitations', { config: { rateLimit: { max: 20, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = inviteParams.safeParse(request.params);
    const body = createInviteSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const email = body.data.email.toLowerCase();
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const workspace = await client.query(
        `SELECT id, name FROM workspaces WHERE id = $1 AND workspace_type = 'school' AND status = 'active' FOR UPDATE`, [params.data.id]
      );
      if (!workspace.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'active_school_not_found' }); }
      const access = await schoolAccess(client, actor.id, params.data.id);
      if (!access.allowed) { await client.query('ROLLBACK'); return reply.code(403).send({ error: 'school_membership_management_required' }); }
      if (body.data.role === 'school_admin' && !access.root && access.role !== 'owner') {
        await client.query('ROLLBACK');
        return reply.code(403).send({ error: 'only_school_owner_or_root_can_invite_school_admin' });
      }
      const existingAccount = await client.query(
        `SELECT id FROM accounts WHERE lower(email) = $1 AND status = 'active'`, [email]
      );
      if (existingAccount.rowCount) {
        const existingMember = await client.query(
          `SELECT status FROM workspace_memberships WHERE workspace_id = $1 AND account_id = $2`,
          [params.data.id, (existingAccount.rows[0] as { id: string }).id]
        );
        if (existingMember.rowCount && (existingMember.rows[0] as { status: string }).status === 'active') {
          await client.query('ROLLBACK');
          return reply.code(409).send({ error: 'account_already_active_member' });
        }
      }
      await client.query(
        `UPDATE school_invitations SET status = 'expired'
          WHERE workspace_id = $1 AND email = $2 AND status = 'pending' AND expires_at <= now()`,
        [params.data.id, email]
      );
      const token = randomBytes(32).toString('base64url');
      const expiresAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);
      const inserted = await client.query(
        `INSERT INTO school_invitations(workspace_id, email, role, token_digest, invited_by_account_id, reason, expires_at)
         VALUES ($1, $2, $3, $4, $5, $6, $7) RETURNING id, created_at`,
        [params.data.id, email, body.data.role, digest(token), actor.id, body.data.reason, expiresAt]
      );
      const invitation = inserted.rows[0] as { id: string; created_at: Date };
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.invitation.created', 'school_invitation', $3,
                 jsonb_build_object('email', $4::text, 'role', $5::text, 'expires_at', $6::text))`,
        [actor.id, params.data.id, invitation.id, email, body.data.role, expiresAt.toISOString()]
      );
      await client.query('COMMIT');
      let delivery: 'email_queued' | 'manual_secure_delivery_required' | 'email_failed_manual_fallback' = 'manual_secure_delivery_required';
      if (env.RESEND_API_KEY && env.EMAIL_FROM) {
        try {
          await sendSchoolInvitationEmail({ to: email, schoolName: String((workspace.rows[0] as { name: string }).name),
            role: body.data.role, token, expiresAt });
          delivery = 'email_queued';
        } catch (mailError) {
          request.log.warn({ err: mailError, invitationId: invitation.id }, 'Invitation email delivery failed; secure manual fallback remains available');
          delivery = 'email_failed_manual_fallback';
        }
      }
      return reply.code(201).send({ invitation: {
        id: invitation.id, email, role: body.data.role, status: 'pending',
        createdAt: invitation.created_at, expiresAt: expiresAt.toISOString(),
        ...(delivery === 'email_queued' ? {} : { inviteToken: token }), delivery
      } });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'pending_invitation_already_exists' });
      throw error;
    } finally { client.release(); }
  });

  app.delete('/api/v1/admin/schools/:id/invitations/:invitationId', { config: { rateLimit: { max: 30, timeWindow: '1 hour' } } }, async (request, reply) => {
    const actor = await authenticateRequest(request);
    if (!actor) return reply.code(401).send({ error: 'unauthorized' });
    const params = z.object({ id: z.string().uuid(), invitationId: z.string().uuid() }).strict().safeParse(request.params);
    const body = revokeSchema.safeParse(request.body);
    if (!params.success || !body.success) return reply.code(400).send({ error: 'invalid_request' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const workspace = await client.query(
        `SELECT id FROM workspaces WHERE id = $1 AND workspace_type = 'school' AND status = 'active' FOR UPDATE`, [params.data.id]
      );
      if (!workspace.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'active_school_not_found' }); }
      const access = await schoolAccess(client, actor.id, params.data.id);
      if (!access.allowed) { await client.query('ROLLBACK'); return reply.code(403).send({ error: 'school_membership_management_required' }); }
      const found = await client.query(
        `SELECT id, role, status FROM school_invitations
          WHERE id = $1 AND workspace_id = $2 FOR UPDATE`, [params.data.invitationId, params.data.id]
      );
      if (!found.rowCount || (found.rows[0] as { status: string }).status !== 'pending') {
        await client.query('ROLLBACK'); return reply.code(404).send({ error: 'pending_invitation_not_found' });
      }
      const role = (found.rows[0] as { role: string }).role;
      if (role === 'school_admin' && !access.root && access.role !== 'owner') {
        await client.query('ROLLBACK'); return reply.code(403).send({ error: 'only_school_owner_or_root_can_revoke_school_admin_invitation' });
      }
      await client.query(`UPDATE school_invitations SET status = 'revoked', revoked_at = now() WHERE id = $1`, [params.data.invitationId]);
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.invitation.revoked', 'school_invitation', $3,
                 jsonb_build_object('role', $4::text, 'reason', $5::text))`,
        [actor.id, params.data.id, params.data.invitationId, role, body.data.reason]
      );
      await client.query('COMMIT');
      return { revoked: true, invitationId: params.data.invitationId };
    } catch (error) { await client.query('ROLLBACK').catch(() => undefined); throw error; }
    finally { client.release(); }
  });

  app.post('/api/v1/invitations/accept', { config: { rateLimit: { max: 10, timeWindow: '1 hour' } } }, async (request, reply) => {
    const body = acceptSchema.safeParse(request.body);
    if (!body.success) return reply.code(400).send({ error: 'invalid_request' });
    const actor = await authenticateRequest(request) as Actor | null;
    if (!actor && (!body.data.displayName || !body.data.password)) {
      return reply.code(400).send({ error: 'new_account_details_required' });
    }
    if (actor && (body.data.displayName !== undefined || body.data.password !== undefined)) {
      return reply.code(400).send({ error: 'account_details_not_allowed_for_signed_in_user' });
    }
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const invitationResult = await client.query(
        `SELECT i.id, i.workspace_id, i.email, i.role, i.status, i.expires_at,
                w.name AS school_name, w.status AS school_status
           FROM school_invitations i JOIN workspaces w ON w.id = i.workspace_id
          WHERE i.token_digest = $1 FOR UPDATE OF i`, [digest(body.data.token)]
      );
      if (!invitationResult.rowCount) { await client.query('ROLLBACK'); return reply.code(404).send({ error: 'invitation_invalid_or_unavailable' }); }
      const invitation = invitationResult.rows[0] as {
        id: string; workspace_id: string; email: string; role: string; status: string;
        expires_at: Date; school_name: string; school_status: string;
      };
      if (invitation.status !== 'pending' || invitation.expires_at <= new Date() || invitation.school_status !== 'active') {
        if (invitation.status === 'pending' && invitation.expires_at <= new Date()) {
          await client.query(`UPDATE school_invitations SET status = 'expired' WHERE id = $1`, [invitation.id]);
          await client.query('COMMIT');
        } else await client.query('ROLLBACK');
        return reply.code(410).send({ error: 'invitation_expired_or_unavailable' });
      }
      let accountId: string;
      let displayName: string;
      if (actor) {
        if (!actor.email || actor.email.toLowerCase() !== invitation.email) {
          await client.query('ROLLBACK'); return reply.code(403).send({ error: 'invitation_email_mismatch' });
        }
        accountId = actor.id;
        displayName = actor.displayName;
        await ensurePersonalWorkspace(client, accountId, displayName);
      } else {
        const existing = await client.query(`SELECT id FROM accounts WHERE lower(email) = $1 FOR UPDATE`, [invitation.email]);
        if (existing.rowCount) {
          await client.query('ROLLBACK');
          return reply.code(409).send({ error: 'account_exists_sign_in_to_accept' });
        }
        const salt = randomBytes(16);
        const passwordHash = await hashPassword(body.data.password!, salt);
        const created = await client.query(
          `INSERT INTO accounts(email, display_name, status) VALUES ($1, $2, 'active') RETURNING id, display_name`,
          [invitation.email, body.data.displayName]
        );
        const account = created.rows[0] as { id: string; display_name: string };
        accountId = account.id;
        displayName = account.display_name;
        await client.query(
          `INSERT INTO account_password_credentials(account_id, password_hash, password_salt)
           VALUES ($1, $2, $3)`, [accountId, passwordHash, salt]
        );
        await ensurePersonalWorkspace(client, accountId, displayName);
      }
      const membership = await client.query(
        `SELECT role, status FROM workspace_memberships WHERE workspace_id = $1 AND account_id = $2 FOR UPDATE`,
        [invitation.workspace_id, accountId]
      );
      if (membership.rowCount && (membership.rows[0] as { status: string }).status === 'active') {
        await client.query('ROLLBACK'); return reply.code(409).send({ error: 'already_active_school_member' });
      }
      if (membership.rowCount) {
        await client.query(
          `UPDATE workspace_memberships SET role = $3, status = 'active', created_at = now()
            WHERE workspace_id = $1 AND account_id = $2`, [invitation.workspace_id, accountId, invitation.role]
        );
      } else {
        await client.query(
          `INSERT INTO workspace_memberships(workspace_id, account_id, role, status)
           VALUES ($1, $2, $3, 'active')`, [invitation.workspace_id, accountId, invitation.role]
        );
      }
      await client.query(
        `UPDATE school_invitations SET status = 'accepted', accepted_by_account_id = $2, accepted_at = now()
          WHERE id = $1`, [invitation.id, accountId]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id, workspace_id, event_type, target_type, target_id, metadata)
         VALUES ($1, $2, 'school.invitation.accepted', 'school_invitation', $3,
                 jsonb_build_object('email', $4::text, 'role', $5::text))`,
        [accountId, invitation.workspace_id, invitation.id, invitation.email, invitation.role]
      );
      let session: { token: string; expiresAt: string } | null = null;
      if (!actor) {
        const token = randomBytes(32).toString('base64url');
        const expiresAt = new Date(Date.now() + env.SESSION_TTL_HOURS * 60 * 60 * 1000);
        await client.query(
          `INSERT INTO auth_sessions(account_id, token_digest, expires_at, device_label)
           VALUES ($1, $2, $3, 'Invitation registration')`, [accountId, digest(token), expiresAt]
        );
        session = { token, expiresAt: expiresAt.toISOString() };
      }
      await client.query('COMMIT');
      return reply.code(200).send({ accepted: true, school: { id: invitation.workspace_id, name: invitation.school_name },
        account: { id: accountId, displayName, email: invitation.email }, session });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'invitation_already_used_or_account_exists' });
      throw error;
    } finally { client.release(); }
  });
}
