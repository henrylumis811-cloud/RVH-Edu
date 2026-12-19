# RVH Edu platform foundation — checkpoint 004

## Account session security

- Added authenticated active-session listing, including a current-session indicator.
- Added owner-scoped revocation of an individual session.
- Added revoke-other-sessions operation while preserving the current session.
- Added password change requiring the existing password and a 12–128 character replacement.
- Password changes use a row lock, replace the scrypt hash and salt, clear login lockout state, revoke other sessions, and preserve the session used for the change.
- Added audit events for individual session revocation, revoke-other-sessions, and password changes.
- Updated API contract, server README, and source-level identity tests.

## Verification limitations

This checkpoint has not been run against a live PostgreSQL database. Full TypeScript compilation, Node runtime tests, migration execution, Android build, device testing, and deployment remain unverified. Do not treat this checkpoint as production-ready.
