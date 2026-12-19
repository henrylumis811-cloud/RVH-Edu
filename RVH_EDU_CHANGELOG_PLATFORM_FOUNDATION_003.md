# RVH Edu Platform Foundation 003 — Identity and Root Admin provisioning

## Added
- Added a database migration for password credential storage and individually revocable opaque authentication sessions.
- Added password-based login using Node.js scrypt (random per-account salt); plaintext passwords are never persisted.
- Added one-time Root Admin provisioning protected by a server-only bootstrap secret, timing-safe secret comparison, and a PostgreSQL transaction-scoped advisory lock.
- The initial owner account, password credential, unique Root Admin grant, audit event and first session are committed in one database transaction.
- Added login, current-account, and logout endpoints. Session tokens are random and only their SHA-256 digests are stored.
- Added session expiry configuration, login attempt lockout, and route-specific rate limits.
- Added API and setup documentation.

## API endpoints
- `POST /api/v1/auth/root/provision`
- `POST /api/v1/auth/login`
- `GET /api/v1/auth/me`
- `POST /api/v1/auth/logout`

## Security boundaries
- Platform roles are never accepted from client request bodies.
- The bootstrap secret belongs only in the server environment and must be removed after successful initial provisioning.
- Root Admin provisioning is one-time: a second active Root Admin is rejected.
- The current milestone does not yet include MFA, contact verification, password reset, refresh tokens, invitations, delegated admin APIs or the Android Admin app.

## Verification status
- ZIP integrity and source-level identity contract checks are run for this checkpoint.
- Full TypeScript typecheck, backend runtime tests, PostgreSQL migration execution and Android Gradle build remain unverified in this environment because dependency installation timed out and Node type dependencies are not installed.
- No live server was modified or deployed.
