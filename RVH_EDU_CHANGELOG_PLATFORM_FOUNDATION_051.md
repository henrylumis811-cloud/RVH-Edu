# RVH Edu Platform Foundation 051

## Learning Library: safe retry for terminal download failures

- Added a teacher-facing **Retry download** action when a Learning Library resource's WorkManager job reaches a terminal failed state.
- Retry reuses the exact durable queue record and queue ID created for the original request; it does not create a second payload or remove the record.
- Before retrying, the app verifies the current workspace, queue identifier, resource identifier, version, and resource-key match. A mismatched or missing record is left untouched and reported clearly.
- The retry is enqueued under the existing workspace/resource unique-work name, with the connected-network constraint and exponential backoff retained.
- The retry helper refuses to act on work that is not actually in the failed state.
- Existing verified offline copies are retained until the new download completes its verified cache commit.
- Failure text shown on resource cards is bounded to avoid overwhelming the teacher with long server/error messages.
- Existing explicit cancellation behavior remains scoped to the matching workspace/resource job and its queue record.

## Validation

- `tools/check_learning_download_management_v51.py`: 13/13 assertions passed.
- All 26 `tools/check_learning*.py` regression scripts passed.
- Python syntax compilation for the new checker passed.
- Android Gradle build was not run: no `gradle` executable or Gradle wrapper is available in this environment. No APK, emulator, or physical-device test is claimed.

## Version

- Android version name: `1.10.4`
- Android version code: `190`
