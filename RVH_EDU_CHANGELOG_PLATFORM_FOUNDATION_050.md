# RVH Edu Platform Foundation — Checkpoint 050

## Durable offline download queue recovery

- Queue payloads now record their workspace so recovery can be safely scoped.
- Learning Library startup scans durable queue records and restores missing/finished WorkManager jobs for the active workspace.
- Recovery validates workspace, queue, resource and version identifiers; foreign or malformed records are left untouched.
- Legacy queue records without a workspace field are recovered only when existing WorkManager history proves an exact queue-ID association with the current workspace. The worker upgrades the record before continuing.
- Unfinished jobs are not duplicated; recovered work keeps the connected-network constraint and exponential backoff.
- Worker stop, missing session credentials and exhausted retry attempts no longer silently discard the durable queue record. A successful verified cache commit remains the point at which the queue record is removed.
- Explicit cancellation removes the matching queue file so a user-cancelled download is not automatically resumed later.
- Teachers receive a brief message when interrupted jobs are restored.
- App version: 1.10.3 / versionCode 189.

## Verification

- Added `tools/check_learning_download_queue_recovery_v50.py` (16/16 focused assertions passed).
- All 25 learning regression scripts passed, including historical compatibility checks updated for the new durable-queue behavior.
- All historical learning regression scripts now assert the current app version.
- Android Gradle compilation, WorkManager runtime integration, and physical-device testing are not claimed by this checkpoint.
