# RVH Edu — Server Foundation 002: platform administration boundary

## Added
- Separate `platform_admin_roles` records for global Root Admin and explicitly delegated platform roles.
- Database uniqueness rule allowing only one active Root Admin.
- Database uniqueness rule preventing duplicate active grants of the same role to one account.
- Auditable grant/revocation actor, timestamp and reason fields.
- Contract tests covering separation from school roles, single-owner uniqueness and revocation accountability.

## Security boundary
- This is a schema foundation, not a working admin API or login system.
- No client endpoint can assign roles. Future grant/revoke handlers must authenticate the caller and require the active Root Admin for all delegation changes.
- School administrator permissions remain scoped to workspace membership and cannot imply global platform access.

## Compatibility
- Existing Android app remains unchanged at `com.henrylumis.rvhedu`, version 1.7.6 / build 162.
- Existing migration 001 is unchanged; this is an additive migration 002.

## Validation
- Static migration contract tests added. Live PostgreSQL migration and backend compilation/test execution must be reported only after the backend CI job or a local PostgreSQL run passes.
- Migration runner now takes a PostgreSQL advisory lock for the migration sequence and releases it in a `finally` path, preventing concurrent deployments from racing migration application.
- Blueprint now records the dedicated RVH Admin Android app boundary, delegated least-privilege roles, separation from the PIN Recovery Admin utility, and the requirement for a parallel secure web owner console.
