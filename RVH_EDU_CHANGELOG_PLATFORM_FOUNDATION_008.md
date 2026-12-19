# RVH Edu Platform Foundation 008

## School membership management foundation

- Added school-scoped member listing, add/reactivate existing active account, and membership revocation endpoints.
- Membership management is restricted to Root Admin, school owner, or school administrator within the active school workspace.
- Only Root Admin or the school owner can appoint/remove school administrators. School administrators can manage ordinary teacher, learner, content-editor and viewer memberships.
- Owner membership cannot be removed through the revocation endpoint; ownership transfer is deliberately not simulated.
- Every membership addition/reactivation and revocation writes an audit event with actor, school, target and reason.
- Authorization is rechecked inside the transaction while locking the school and relevant authorization rows, reducing time-of-check/time-of-use permission races.
- School registry listing is available to Root Admin and delegated platform administrators; school creation remains Root Admin-only.
- RVH Admin Android app now fetches and displays the school registry from the Central API.
- Updated API contract, project README and source contract tests.

## Verification

- Source-level checks are included for route registration, role boundaries, owner protection, audit events and platform-school listing permissions.
- Full TypeScript type-check/build and Node test execution remain blocked because project dependencies (including `@types/node`) are not installed in this runtime. A global `tsc --noEmit` attempt stopped at missing Node type definitions.
- PostgreSQL migration execution/integration tests, Android Gradle compilation, emulator/device installation and live VPS deployment were not performed.
- No live VPS was modified. No credentials or `.env` files are included in the checkpoint.
