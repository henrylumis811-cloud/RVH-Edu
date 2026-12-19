# RVH Edu Central — Server Foundation 003

## Backend typecheck corrections

- Narrowed Fastify error-handler input safely before reading status and message fields.
- Replaced promisified `scrypt` calls with explicit callback-backed Promises so Node's options overload is typed correctly while preserving the existing scrypt parameters.
- Added explicit non-null assertions for adjacent grading-band entries after the loop establishes their indexes.
- Normalized the `content-type` request header while handling Node's string, string-array and undefined header shapes.
- Added a CI regression checker for these strict-TypeScript safety cases.
- Bumped the backend package version to 0.1.4. Android application versions are unchanged.

## Verification limits

The six targeted source regression checks and Python syntax validation pass. Full TypeScript compilation, backend tests, PostgreSQL migration execution and Docker deployment require the dependency-installed GitHub Actions environment and have not been claimed as passing here.
