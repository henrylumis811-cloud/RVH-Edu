# RVH Edu Platform Foundation — Checkpoint 026

## Learning Library reliability and storage controls

- Added published-version comparison against locally downloaded versions. When a newer published version is available, the screen identifies it and keeps older version folders intact while the new version is downloaded and verified.
- Kept each resource version in its own encrypted cache directory. A failed or interrupted replacement download only clears that target version's incomplete directory; it does not remove a previously downloaded version.
- Added per-resource removal of the selected downloaded version and a separately confirmed action to remove all local versions of a resource. The downloaded-version preference index is updated only after filesystem removal succeeds.
- Added workspace Learning Library storage usage display.
- Added WorkManager state visibility for queued, blocked, running, succeeded, failed and cancelled jobs, including completed attachment counts.
- Added a pre-enqueue unique-work check to reduce duplicate queued files and prevent parallel replacement downloads for the same resource version.
- Added cleanup when the background worker cannot obtain the configured API base or session token.
- Bumped Android app version to 1.8.3 (versionCode 169).

## Verification

- Learning Library v026 source-contract checks: 12/12 passed.
- Previous PDF viewer source checks: 10/10 passed.
- Server contract tests: 67/67 passed (Node 22.16.0; `email-delivery.test.ts` excluded because this runtime's native TypeScript stripping does not support that test's `.js` import mapping).
- Kotlin parser screening: no syntax/`expecting` diagnostics. Full compilation was not possible because the standalone Kotlin compiler has no Android SDK, AndroidX, Compose, or WorkManager classpath.
- No full Gradle build, Android installation, device test, PostgreSQL execution, or VPS deployment was performed.
