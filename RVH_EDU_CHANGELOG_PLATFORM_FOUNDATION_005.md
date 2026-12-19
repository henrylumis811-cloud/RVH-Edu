# RVH Edu platform foundation — checkpoint 005

## Root Admin delegated administrator governance

- Added authenticated Root Admin-only API to list active delegated platform administrator grants.
- Added grant endpoint for existing active accounts, restricted to the five delegated roles; `root_admin` cannot be granted through this API.
- Added revoke endpoint using the immutable grant ID.
- Grant and revoke handlers re-check the active Root Admin inside a transaction protected by a governance advisory lock.
- Every grant and revocation requires a reason and writes an audit event with actor, target, grant ID and role.
- Added migration 004 with database triggers: only the initial bootstrap can create the first Root Admin; delegated grants/revocations require an active Root Admin actor; Root Admin grant cannot be updated/deleted; delegated grant identity and original grant details cannot be rewritten.
- Updated API contract, server README and source-level governance tests.

## Verification limitations

No PostgreSQL instance was available for migration execution or API integration tests. Full TypeScript type-checking/runtime tests, Android build, device testing and live deployment remain unverified. Do not treat this checkpoint as production-ready. The full Admin app and per-feature delegated permission enforcement are not implemented yet.
