import type { FastifyInstance, FastifyRequest } from 'fastify';
import { createHash, randomBytes, scrypt as scryptCallback, timingSafeEqual } from 'node:crypto';
import { z } from 'zod';
import { pool } from '../db/pool.js';
import { env } from '../config/env.js';

function derivePasswordKey(password: string, salt: Buffer): Promise<Buffer> {
  return new Promise((resolve, reject) => {
    scryptCallback(password, salt, 64, { N: 16384, r: 8, p: 1, maxmem: 64 * 1024 * 1024 }, (error, derivedKey) => {
      if (error) reject(error);
      else resolve(derivedKey);
    });
  });
}
const passwordSchema = z.string().min(12).max(128);
const rootProvisionSchema = z.object({
  displayName: z.string().trim().min(2).max(100),
  email: z.string().trim().email().max(254),
  password: passwordSchema
}).strict();
const loginSchema = z.object({
  email: z.string().trim().email().max(254),
  password: z.string().min(1).max(128),
  deviceLabel: z.string().trim().max(80).optional()
}).strict();
const passwordChangeSchema = z.object({
  currentPassword: z.string().min(1).max(128),
  newPassword: passwordSchema
}).strict();
const sessionParamsSchema = z.object({ id: z.string().uuid() }).strict();

const digestToken = (token: string): Buffer => createHash('sha256').update(token, 'utf8').digest();
function bearerToken(request: FastifyRequest): string | null {
  const authorization = request.headers.authorization;
  if (!authorization?.startsWith('Bearer ')) return null;
  const token = authorization.slice(7).trim();
  return token.length >= 40 && token.length <= 100 ? token : null;
}
const makePasswordHash = (password: string, salt: Buffer): Promise<Buffer> =>
  derivePasswordKey(password, salt);

function safeSecretEqual(provided: string | undefined, expected: string | undefined): boolean {
  if (!provided || !expected) return false;
  const a = Buffer.from(provided, 'utf8');
  const b = Buffer.from(expected, 'utf8');
  return a.length === b.length && timingSafeEqual(a, b);
}

async function createSession(accountId: string, deviceLabel?: string) {
  const token = randomBytes(32).toString('base64url');
  const expiresAt = new Date(Date.now() + env.SESSION_TTL_HOURS * 60 * 60 * 1000);
  await pool.query(
    `INSERT INTO auth_sessions(account_id, token_digest, expires_at, device_label)
     VALUES ($1, $2, $3, $4)`,
    [accountId, digestToken(token), expiresAt, deviceLabel ?? null]
  );
  return { token, expiresAt: expiresAt.toISOString() };
}

export async function authenticateRequest(request: FastifyRequest): Promise<{ id: string; displayName: string; email: string | null } | null> {
  const token = bearerToken(request);
  if (!token) return null;
  const result = await pool.query(
    `SELECT a.id, a.display_name, a.email
       FROM auth_sessions s JOIN accounts a ON a.id = s.account_id
      WHERE s.token_digest = $1 AND s.revoked_at IS NULL AND s.expires_at > now()
        AND a.status = 'active'`,
    [digestToken(token)]
  );
  if (!result.rowCount) return null;
  await pool.query('UPDATE auth_sessions SET last_used_at = now() WHERE token_digest = $1', [digestToken(token)]);
  const row = result.rows[0] as { id: string; display_name: string; email: string | null };
  return { id: row.id, displayName: row.display_name, email: row.email };
}

export async function registerAuthRoutes(app: FastifyInstance): Promise<void> {
  app.post('/api/v1/auth/root/provision', { config: { rateLimit: { max: 5, timeWindow: '1 hour' } } }, async (request, reply) => {
    const secret = request.headers['x-rvh-bootstrap-secret'];
    if (typeof secret !== 'string' || !safeSecretEqual(secret, env.ROOT_BOOTSTRAP_SECRET)) {
      return reply.code(401).send({ error: 'invalid_bootstrap_secret' });
    }
    const parsed = rootProvisionSchema.safeParse(request.body);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_request', details: parsed.error.issues.map(i => ({ path: i.path, message: i.message })) });

    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      await client.query("SELECT pg_advisory_xact_lock(hashtext('rvh_edu_root_provisioning'))");
      const existing = await client.query("SELECT 1 FROM platform_admin_roles WHERE role = 'root_admin' AND status = 'active'");
      if (existing.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'root_admin_already_provisioned' });
      }
      const email = parsed.data.email.toLowerCase();
      const salt = randomBytes(16);
      const hash = await makePasswordHash(parsed.data.password, salt);
      const account = await client.query(
        `INSERT INTO accounts(email, display_name, status) VALUES ($1, $2, 'active') RETURNING id, display_name, email`,
        [email, parsed.data.displayName]
      );
      const row = account.rows[0] as { id: string; display_name: string; email: string };
      await client.query(
        'INSERT INTO account_password_credentials(account_id, password_hash, password_salt) VALUES ($1, $2, $3)',
        [row.id, hash, salt]
      );
      await client.query(
        `INSERT INTO platform_admin_roles(account_id, role, status, granted_by_account_id, grant_reason)
         VALUES ($1, 'root_admin', 'active', NULL, 'Initial Root Admin provisioned with one-time server bootstrap secret')`,
        [row.id]
      );
      // Every account, including the initial Root Admin, receives a separate personal workspace.
      const personalWorkspace = await client.query(
        `INSERT INTO workspaces(workspace_type, name, country_code, created_by)
         VALUES ('personal', $1, 'UG', $2) RETURNING id`,
        [`${row.display_name}'s Workspace`, row.id]
      );
      await client.query(
        `INSERT INTO workspace_memberships(workspace_id, account_id, role, status)
         VALUES ($1, $2, 'owner', 'active')`,
        [(personalWorkspace.rows[0] as { id: string }).id, row.id]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
         VALUES ($1, 'platform.root_admin.provisioned', 'account', $1, jsonb_build_object('method', 'one_time_bootstrap'))`,
        [row.id]
      );
      const token = randomBytes(32).toString('base64url');
      const expiresAt = new Date(Date.now() + env.SESSION_TTL_HOURS * 60 * 60 * 1000);
      await client.query(
        'INSERT INTO auth_sessions(account_id, token_digest, expires_at, device_label) VALUES ($1, $2, $3, $4)',
        [row.id, digestToken(token), expiresAt, 'Initial owner provisioning']
      );
      await client.query('COMMIT');
      return reply.code(201).send({ account: { id: row.id, displayName: row.display_name, email: row.email }, session: { token, expiresAt: expiresAt.toISOString() } });
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      if ((error as { code?: string }).code === '23505') return reply.code(409).send({ error: 'account_already_exists' });
      throw error;
    } finally {
      client.release();
    }
  });

  app.post('/api/v1/auth/login', { config: { rateLimit: { max: 10, timeWindow: '1 minute' } } }, async (request, reply) => {
    const parsed = loginSchema.safeParse(request.body);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_request' });
    const email = parsed.data.email.toLowerCase();
    const found = await pool.query(
      `SELECT a.id, a.display_name, a.email, a.status, c.password_hash, c.password_salt,
              c.failed_attempts, c.locked_until
         FROM accounts a JOIN account_password_credentials c ON c.account_id = a.id
        WHERE lower(a.email) = $1`, [email]
    );
    if (!found.rowCount) {
      await pool.query(
        `INSERT INTO audit_events(event_type, target_type, request_id, metadata)
         VALUES ('auth.login.failed', 'account', $1, jsonb_build_object('reason', 'unknown_account'))`,
        [request.id]
      );
      return reply.code(401).send({ error: 'invalid_credentials' });
    }
    const row = found.rows[0] as {
      id: string; display_name: string; email: string; status: string;
      password_hash: Buffer; password_salt: Buffer; failed_attempts: number; locked_until: Date | null;
    };
    if (row.status !== 'active' || (row.locked_until && row.locked_until > new Date())) {
      await pool.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, request_id, metadata)
         VALUES ($1, 'auth.login.failed', 'account', $1, $2, jsonb_build_object('reason', $3::text))`,
        [row.id, request.id, row.status !== 'active' ? 'account_inactive' : 'account_locked']
      );
      return reply.code(401).send({ error: 'invalid_credentials' });
    }
    if (row.locked_until && row.locked_until <= new Date()) {
      await pool.query('UPDATE account_password_credentials SET failed_attempts = 0, locked_until = NULL WHERE account_id = $1', [row.id]);
      row.failed_attempts = 0;
      row.locked_until = null;
    }
    const candidate = await makePasswordHash(parsed.data.password, row.password_salt);
    const valid = candidate.length === row.password_hash.length && timingSafeEqual(candidate, row.password_hash);
    if (!valid) {
      await pool.query(
        `UPDATE account_password_credentials SET failed_attempts = failed_attempts + 1,
         locked_until = CASE WHEN failed_attempts + 1 >= 10 THEN now() + interval '15 minutes' ELSE locked_until END
         WHERE account_id = $1`, [row.id]
      );
      await pool.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, request_id, metadata)
         VALUES ($1, 'auth.login.failed', 'account', $1, $2, jsonb_build_object('reason', 'invalid_password'))`,
        [row.id, request.id]
      );
      return reply.code(401).send({ error: 'invalid_credentials' });
    }
    await pool.query('UPDATE account_password_credentials SET failed_attempts = 0, locked_until = NULL WHERE account_id = $1', [row.id]);
    const session = await createSession(row.id, parsed.data.deviceLabel);
    await pool.query(
      `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, request_id, metadata)
       VALUES ($1, 'auth.login.succeeded', 'account', $1, $2, jsonb_build_object('device_label_present', $3::boolean))`,
      [row.id, request.id, Boolean(parsed.data.deviceLabel)]
    );
    return reply.send({ account: { id: row.id, displayName: row.display_name, email: row.email }, session });
  });

  app.get('/api/v1/auth/me', async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const roles = await pool.query(
      "SELECT role FROM platform_admin_roles WHERE account_id = $1 AND status = 'active'",
      [account.id]
    );
    return { account, platformRoles: roles.rows.map((r: { role: string }) => r.role) };
  });


  app.get('/api/v1/auth/workspaces', async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const result = await pool.query(
      `SELECT w.id, w.workspace_type, w.name, w.country_code, w.status,
              m.role, m.created_at AS joined_at,
              s.school_code, s.district, s.subcounty AS sub_county
         FROM workspace_memberships m
         JOIN workspaces w ON w.id = m.workspace_id
         LEFT JOIN school_profiles s ON s.workspace_id = w.id
        WHERE m.account_id = $1 AND m.status = 'active' AND w.status = 'active'
        ORDER BY CASE WHEN w.workspace_type = 'personal' THEN 0 ELSE 1 END, lower(w.name)`,
      [account.id]
    );
    return { workspaces: result.rows.map((row: {
      id: string; workspace_type: 'personal' | 'school'; name: string; country_code: string;
      status: string; role: string; joined_at: Date; school_code: string | null;
      district: string | null; sub_county: string | null;
    }) => ({
      id: row.id, type: row.workspace_type, name: row.name, countryCode: row.country_code,
      role: row.role, joinedAt: row.joined_at,
      school: row.workspace_type === 'school' ? {
        code: row.school_code, district: row.district, subCounty: row.sub_county
      } : null
    })) };
  });

  app.get('/api/v1/auth/sessions', async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const token = bearerToken(request);
    if (!token) return reply.code(401).send({ error: 'unauthorized' });
    const result = await pool.query(
      `SELECT id, device_label, created_at, last_used_at, expires_at,
              (token_digest = $2) AS is_current
         FROM auth_sessions
        WHERE account_id = $1 AND revoked_at IS NULL AND expires_at > now()
        ORDER BY last_used_at DESC`,
      [account.id, digestToken(token)]
    );
    return { sessions: result.rows.map((row: {
      id: string; device_label: string | null; created_at: Date;
      last_used_at: Date; expires_at: Date; is_current: boolean;
    }) => ({
      id: row.id,
      deviceLabel: row.device_label,
      createdAt: row.created_at,
      lastUsedAt: row.last_used_at,
      expiresAt: row.expires_at,
      isCurrent: row.is_current
    })) };
  });

  app.delete('/api/v1/auth/sessions/:id', async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const parsed = sessionParamsSchema.safeParse(request.params);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_session_id' });
    const revoked = await pool.query(
      `UPDATE auth_sessions SET revoked_at = now()
        WHERE id = $1 AND account_id = $2 AND revoked_at IS NULL AND expires_at > now()
        RETURNING id, token_digest`,
      [parsed.data.id, account.id]
    );
    if (!revoked.rowCount) return reply.code(404).send({ error: 'session_not_found' });
    const currentToken = bearerToken(request);
    const currentDigest = currentToken ? digestToken(currentToken) : null;
    const wasCurrent = currentDigest !== null && (revoked.rows[0] as { token_digest: Buffer }).token_digest.equals(currentDigest);
    await pool.query(
      `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
       VALUES ($1, 'account.session.revoked', 'auth_session', $2, jsonb_build_object('was_current_session', $3))`,
      [account.id, parsed.data.id, wasCurrent]
    );
    return reply.code(200).send({ revoked: true, currentSessionRevoked: wasCurrent });
  });

  app.post('/api/v1/auth/sessions/revoke-others', async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const token = bearerToken(request);
    if (!token) return reply.code(401).send({ error: 'unauthorized' });
    const result = await pool.query(
      `UPDATE auth_sessions SET revoked_at = now()
        WHERE account_id = $1 AND revoked_at IS NULL AND expires_at > now()
          AND token_digest <> $2`,
      [account.id, digestToken(token)]
    );
    await pool.query(
      `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
       VALUES ($1, 'account.sessions.other_devices_revoked', 'account', $1, jsonb_build_object('revoked_count', $2))`,
      [account.id, result.rowCount ?? 0]
    );
    return { revokedCount: result.rowCount ?? 0 };
  });

  app.post('/api/v1/auth/password/change', { config: { rateLimit: { max: 5, timeWindow: '15 minutes' } } }, async (request, reply) => {
    const account = await authenticateRequest(request);
    if (!account) return reply.code(401).send({ error: 'unauthorized' });
    const parsed = passwordChangeSchema.safeParse(request.body);
    if (!parsed.success) return reply.code(400).send({ error: 'invalid_request' });
    if (parsed.data.currentPassword === parsed.data.newPassword) {
      return reply.code(400).send({ error: 'new_password_must_be_different' });
    }
    const token = bearerToken(request);
    if (!token) return reply.code(401).send({ error: 'unauthorized' });
    const client = await pool.connect();
    try {
      await client.query('BEGIN');
      const credential = await client.query(
        `SELECT password_hash, password_salt FROM account_password_credentials
          WHERE account_id = $1 FOR UPDATE`, [account.id]
      );
      if (!credential.rowCount) {
        await client.query('ROLLBACK');
        return reply.code(409).send({ error: 'password_credential_unavailable' });
      }
      const stored = credential.rows[0] as { password_hash: Buffer; password_salt: Buffer };
      const candidate = await makePasswordHash(parsed.data.currentPassword, stored.password_salt);
      if (candidate.length !== stored.password_hash.length || !timingSafeEqual(candidate, stored.password_hash)) {
        await client.query('ROLLBACK');
        return reply.code(401).send({ error: 'current_password_incorrect' });
      }
      const salt = randomBytes(16);
      const hash = await makePasswordHash(parsed.data.newPassword, salt);
      await client.query(
        `UPDATE account_password_credentials
            SET password_hash = $2, password_salt = $3, password_changed_at = now(),
                failed_attempts = 0, locked_until = NULL
          WHERE account_id = $1`, [account.id, hash, salt]
      );
      const revoked = await client.query(
        `UPDATE auth_sessions SET revoked_at = now()
          WHERE account_id = $1 AND revoked_at IS NULL AND token_digest <> $2`,
        [account.id, digestToken(token)]
      );
      await client.query(
        `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, metadata)
         VALUES ($1, 'account.password.changed', 'account', $1, jsonb_build_object('other_sessions_revoked', $2))`,
        [account.id, revoked.rowCount ?? 0]
      );
      await client.query('COMMIT');
      return { passwordChanged: true, otherSessionsRevoked: revoked.rowCount ?? 0 };
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      throw error;
    } finally {
      client.release();
    }
  });

  app.post('/api/v1/auth/logout', async (request, reply) => {
    const authorization = request.headers.authorization;
    if (!authorization?.startsWith('Bearer ')) return reply.code(204).send();
    const token = authorization.slice(7).trim();
    if (token.length >= 40 && token.length <= 100) {
      const revoked = await pool.query(
        `UPDATE auth_sessions SET revoked_at = now()
          WHERE token_digest = $1 AND revoked_at IS NULL
          RETURNING account_id`, [digestToken(token)]
      );
      if (revoked.rowCount) {
        const accountId = (revoked.rows[0] as { account_id: string }).account_id;
        await pool.query(
          `INSERT INTO audit_events(actor_account_id, event_type, target_type, target_id, request_id, metadata)
           VALUES ($1, 'auth.logout', 'account', $1, $2, '{}'::jsonb)`,
          [accountId, request.id]
        );
      }
    }
    return reply.code(204).send();
  });
}
