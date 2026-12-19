# RVH Edu — Platform architecture foundation checkpoint

- Added `docs/RVH_EDU_PLATFORM_BLUEPRINT.md` to define the long-term platform architecture for learners, individual teachers, schools and the platform owner.
- Defined a modular-monolith backend as the initial deployment approach, with clear domain boundaries and a path to scale without prematurely introducing microservices.
- Recorded the offline-first Android rule: local grading and academic work remain available without the server.
- Defined the target model for individual and institutional subscriptions, school/teacher memberships, server-verified billing and entitlement checks.
- Documented curriculum/content organisation for Uganda-first coverage from P1 through S6, with support for additional curricula later.
- Documented web/desktop direction, school data isolation, anti-tampering principles, performance targets, backup/migration requirements and phased implementation.
- Updated CI to run the V162 attendance-completion contract check as well as the V161 attendance-foundation check.
- Android app identity and release version remain unchanged at `com.henrylumis.rvhedu`, version 1.7.6 / build 162. This is an architecture/documentation checkpoint, not a new Android release.
- Validation: backup regression suite (19/19), migration safety checks (13/13), current workflow static contract checks and attendance completion check passed. Full Gradle tests/release assembly were not run in this environment because Gradle is not installed here; CI remains the authority for Android build verification.

- Added `server/` as an independent Node.js 22 / TypeScript / Fastify / PostgreSQL backend foundation, without adding a network dependency to the Android app.
- Added the first ordered SQL migration for accounts, personal/school workspaces, memberships, subscription plans, subscriptions, payment-event idempotency, audit events, curriculum metadata and versioned learning resources.
- Added health/readiness routes, environment validation, security headers, exact-origin CORS, rate limiting, bounded PostgreSQL pool, graceful shutdown, local Compose setup, Dockerfile, API contract and backend CI workflow.
- Backend dependency installation exceeded the available execution window; TypeScript compile, Node tests and live database migration remain unverified and are assigned to the new backend CI workflow.
