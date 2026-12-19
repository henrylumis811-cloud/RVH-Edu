# RVH Edu — Server Foundation 001

## Added
- New independent `server/` backend workspace using Node.js 22+, TypeScript, Fastify 5 and PostgreSQL 17.
- Environment validation that reports configuration keys without printing secret values.
- Fastify security headers, exact-origin CORS configuration, request-size/time limits, rate limiting, request IDs and log redaction.
- Liveness and database-readiness endpoints.
- PostgreSQL pool with bounded connections and graceful shutdown.
- Ordered SQL migration runner.
- Initial data model for accounts, personal/school workspaces, memberships, subscription plans, subscriptions, idempotent payment events, audit events, configurable curriculum metadata, learning resources and immutable content versions.
- Local-only PostgreSQL Compose configuration, Dockerfile, API contract and backend setup/security documentation.
- Schema contract tests.

## Deliberately not implemented yet
Authentication, refresh-token lifecycle, registration, Root Admin provisioning, payment provider integration, school-scoped academic API, row-level security policies, content editor/publisher, sync protocol, public deployment, and Android integration. These are security-sensitive and will be added in tested stages. This scaffold must not be used to process real payments or production school records.

## Compatibility
The Android app remains unchanged: package `com.henrylumis.rvhedu`, version 1.7.6 / build 162. No server URL or online dependency has been added to the Android client.

## Validation
- Existing Android-side static/regression checks run in this environment: attendance foundation and completion passed; backup regression suite passed 19/19; migration safety checks passed 13/13.
- Backend schema contract checks passed for workspace types/memberships, plans/subscriptions, idempotent payment events, audit events and versioned curriculum resources.
- Dependency installation was attempted but did not complete before the execution timeout. Therefore TypeScript typecheck, Node test execution, backend compilation and live PostgreSQL migration execution are **not yet verified**. The new GitHub Actions workflow will run backend typecheck/tests/build on pushes and pull requests touching `server/`.
- Android Gradle tests/release assembly were not run in this environment; the Android app source was not changed by this backend checkpoint.
