-- Database-level guardrails for platform administration.
-- The initial Root Admin may only be inserted by the one-time provisioning flow.
-- Delegated grants and revocations must be attributed to the currently active Root Admin.

CREATE OR REPLACE FUNCTION enforce_platform_admin_governance()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
  actor_is_root BOOLEAN;
BEGIN
  IF TG_OP = 'DELETE' THEN
    IF OLD.role = 'root_admin' THEN
      RAISE EXCEPTION 'The Root Admin grant cannot be deleted' USING ERRCODE = '42501';
    END IF;
    RAISE EXCEPTION 'Platform admin grants must be revoked, not deleted' USING ERRCODE = '42501';
  END IF;

  IF TG_OP = 'INSERT' THEN
    IF NEW.role = 'root_admin' THEN
      IF NEW.status <> 'active' OR NEW.granted_by_account_id IS NOT NULL
         OR EXISTS (SELECT 1 FROM platform_admin_roles WHERE role = 'root_admin' AND status = 'active') THEN
        RAISE EXCEPTION 'Root Admin can only be created once through initial provisioning' USING ERRCODE = '42501';
      END IF;
      RETURN NEW;
    END IF;

    SELECT EXISTS (
      SELECT 1 FROM platform_admin_roles
       WHERE account_id = NEW.granted_by_account_id
         AND role = 'root_admin' AND status = 'active'
    ) INTO actor_is_root;
    IF NOT actor_is_root THEN
      RAISE EXCEPTION 'Only the active Root Admin may grant platform roles' USING ERRCODE = '42501';
    END IF;
    RETURN NEW;
  END IF;

  IF OLD.role = 'root_admin' OR NEW.role = 'root_admin' THEN
    RAISE EXCEPTION 'The Root Admin grant is immutable' USING ERRCODE = '42501';
  END IF;

  IF NEW.account_id <> OLD.account_id OR NEW.role <> OLD.role
     OR NEW.granted_by_account_id IS DISTINCT FROM OLD.granted_by_account_id
     OR NEW.grant_reason <> OLD.grant_reason OR NEW.granted_at <> OLD.granted_at THEN
    RAISE EXCEPTION 'Delegated grant identity and grant details are immutable' USING ERRCODE = '42501';
  END IF;

  IF OLD.status = 'active' AND NEW.status = 'revoked' THEN
    SELECT EXISTS (
      SELECT 1 FROM platform_admin_roles
       WHERE account_id = NEW.revoked_by_account_id
         AND role = 'root_admin' AND status = 'active'
    ) INTO actor_is_root;
    IF NOT actor_is_root THEN
      RAISE EXCEPTION 'Only the active Root Admin may revoke platform roles' USING ERRCODE = '42501';
    END IF;
  ELSIF NEW.status <> OLD.status
     OR NEW.revoked_by_account_id IS DISTINCT FROM OLD.revoked_by_account_id
     OR NEW.revoked_at IS DISTINCT FROM OLD.revoked_at
     OR NEW.revoke_reason IS DISTINCT FROM OLD.revoke_reason THEN
    RAISE EXCEPTION 'Invalid platform grant state transition' USING ERRCODE = '42501';
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER platform_admin_governance_guard
BEFORE INSERT OR UPDATE OR DELETE ON platform_admin_roles
FOR EACH ROW EXECUTE FUNCTION enforce_platform_admin_governance();
