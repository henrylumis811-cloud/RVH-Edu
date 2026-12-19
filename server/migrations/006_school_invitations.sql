-- Invitation tokens are stored only as SHA-256 digests. The raw token is
-- returned once to an authorized school manager for secure delivery.
CREATE TABLE school_invitations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  email TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('school_admin','teacher','learner','content_editor','viewer')),
  token_digest BYTEA NOT NULL UNIQUE,
  status TEXT NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending','accepted','revoked','expired')),
  invited_by_account_id UUID NOT NULL REFERENCES accounts(id),
  accepted_by_account_id UUID REFERENCES accounts(id),
  reason TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  accepted_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ,
  CHECK (email = lower(email)),
  CHECK (expires_at > created_at),
  CHECK ((status = 'accepted' AND accepted_at IS NOT NULL AND accepted_by_account_id IS NOT NULL)
      OR status <> 'accepted'),
  CHECK ((status = 'revoked' AND revoked_at IS NOT NULL) OR status <> 'revoked')
);
CREATE INDEX school_invitations_workspace_status_idx
  ON school_invitations(workspace_id, status, created_at DESC);
CREATE INDEX school_invitations_email_idx ON school_invitations(email, status);
CREATE UNIQUE INDEX school_invitations_one_pending_per_email
  ON school_invitations(workspace_id, email) WHERE status = 'pending';
