-- Platform administration is distinct from ordinary school workspace roles.
-- Grants are created only by trusted server-side owner workflows; clients cannot self-assign roles.
CREATE TABLE platform_admin_roles (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
  role TEXT NOT NULL CHECK (role IN (
    'root_admin',
    'platform_admin',
    'billing_admin',
    'content_admin',
    'support_admin',
    'infrastructure_admin'
  )),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'revoked')),
  granted_by_account_id UUID REFERENCES accounts(id) ON DELETE RESTRICT,
  grant_reason TEXT NOT NULL CHECK (length(trim(grant_reason)) BETWEEN 3 AND 500),
  granted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  revoked_by_account_id UUID REFERENCES accounts(id) ON DELETE RESTRICT,
  revoked_at TIMESTAMPTZ,
  revoke_reason TEXT,
  CHECK (
    (status = 'active' AND revoked_at IS NULL AND revoked_by_account_id IS NULL AND revoke_reason IS NULL)
    OR
    (status = 'revoked' AND revoked_at IS NOT NULL AND revoke_reason IS NOT NULL
      AND length(trim(revoke_reason)) BETWEEN 3 AND 500)
  )
);

-- Exactly one active Root Admin can exist at a time.
CREATE UNIQUE INDEX platform_admin_single_root_idx
  ON platform_admin_roles(role)
  WHERE role = 'root_admin' AND status = 'active';

-- An account cannot receive duplicate active grants for the same role.
CREATE UNIQUE INDEX platform_admin_active_role_idx
  ON platform_admin_roles(account_id, role)
  WHERE status = 'active';

CREATE INDEX platform_admin_account_status_idx
  ON platform_admin_roles(account_id, status);

CREATE INDEX platform_admin_role_status_idx
  ON platform_admin_roles(role, status);

COMMENT ON TABLE platform_admin_roles IS
  'Server-authorized global administration grants. School-level roles remain in workspace_memberships.';
COMMENT ON COLUMN platform_admin_roles.granted_by_account_id IS
  'Must be the active Root Admin for all grants after initial owner provisioning.';
