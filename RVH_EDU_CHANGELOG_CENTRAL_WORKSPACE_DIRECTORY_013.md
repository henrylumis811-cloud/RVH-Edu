# RVH Edu Platform Foundation 013 — Central workspace directory

## Central API
- Added `GET /api/v1/auth/workspaces`, protected by the authenticated bearer session.
- Returns only active workspaces with active memberships belonging to the authenticated account.
- Keeps personal and school workspace types distinct and includes school code/district/subcounty metadata only for school workspaces.
- Orders the personal workspace first, followed by school workspaces.
- Added initial Root Admin personal workspace creation to the one-time provisioning transaction, matching the personal-workspace invariant used during invitation-based account creation.
- Updated API contract documentation and identity source-contract tests.

## Verification
- TypeScript transpilation/syntax check: 21 source and test files, zero syntax diagnostics.
- ZIP archive integrity checked after packaging.
- Full TypeScript type-check, Node test execution with installed dependencies, PostgreSQL migration/integration tests, Android Gradle build, device test and live deployment remain unverified.
- No live VPS was modified. Existing offline grading flows and Android app versions were not changed.
