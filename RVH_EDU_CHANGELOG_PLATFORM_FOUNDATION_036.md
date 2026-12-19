# RVH Edu Platform Foundation — Checkpoint 036

## Attachment lifecycle hardening

- Added migration `014_learning_asset_cleanup_outbox.sql` with a durable cleanup queue for private learning-resource attachment files.
- Attachment removal now enqueues the opaque storage key and removes the asset metadata in the same PostgreSQL transaction. If the transaction rolls back, neither operation is committed.
- Added a server cleanup worker that claims due jobs with leases and `FOR UPDATE SKIP LOCKED`, deletes files idempotently, and removes completed jobs.
- Failed filesystem deletions remain queued with a bounded exponential retry schedule and a truncated diagnostic message. Cleanup is no longer silently discarded after a failed best-effort delete.
- Server startup performs an initial cleanup batch and schedules later batches; the timer is unreferenced and cleared during graceful shutdown.
- Attachment permissions, draft/review locking, audit event, authenticated preview/download, and offline delivery behavior remain unchanged.
- Android app version advanced to 1.9.1 / versionCode 177.

## Verification

- Durable cleanup outbox checker: 10/10.
- Asset management contract checks: 8/8.
- Attachment preview contract checks: 11/11.
- Teacher attachment upload checks: 12/12.
- Authoring checks: 13/13.
- Draft workspace checks: 14/14.
- Curriculum navigation/version checks: 13/13 and 2/2 respectively.
- Learning library checks: 12/12.

No PostgreSQL migration execution, server runtime integration, Node/TypeScript build, Android Gradle build, or physical-device test was performed. Server dependencies are not installed in this working tree. Migration 014 must be applied before deploying this version; otherwise the cleanup queue insert will fail and the deletion transaction will roll back safely.
