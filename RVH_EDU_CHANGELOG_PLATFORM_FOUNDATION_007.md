# RVH Edu Platform Foundation 007

## School registry API foundation

- Added migration `005_school_registry.sql` with school profile metadata linked one-to-one to school workspaces.
- Added Root Admin-only endpoints to list schools, create a school, and inspect a school's profile and memberships.
- School creation is transactional: workspace, school profile, optional existing active owner membership, and audit event are committed together.
- Added validation for school code, school type, country code, phone and contact email.
- Added school registry API contract documentation and source contract tests.
- Registered the school routes in the central API.

## Verification

Source contract tests were added. Full TypeScript build, runtime/API integration tests, PostgreSQL migration execution, Android Gradle build, device installation, and live deployment remain unverified unless separately run in CI or against a test environment. No live VPS was modified.
