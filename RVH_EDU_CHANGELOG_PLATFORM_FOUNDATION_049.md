# RVH Edu Platform Foundation — Checkpoint 049

## Offline download recovery diagnostics

- Replaced the all-or-nothing offline cache reconciliation result with a bounded per-resource diagnostic reason.
- Distinguishes missing/truncated notes, notes authentication failures, missing/truncated attachments, attachment authentication failures, attachment byte-size mismatches, SHA-256 mismatches, and invalid encrypted attachment manifests.
- Preserves compatibility with older offline caches that predate encrypted attachment manifests.
- Shows teachers a plain-language explanation and practical recovery step without exposing stack traces, filesystem paths, or cryptographic details.
- Keeps suspect cache files in place; a replacement download continues to use the verified staging/backup commit flow so the old copy is retained until the new copy is verified.
- Stores only bounded diagnostic codes in the workspace preferences and clears them when the corresponding cache is repaired or removed.
- App version: 1.10.2 / versionCode 188.

## Verification

- Added `tools/check_learning_recovery_diagnostics_v49.py`.
- Historical learning regression scripts have their expected current app version updated to 1.10.2 / 188.
- Android Gradle compilation, Android unit tests, WorkManager runtime integration, and physical-device testing are not claimed by this checkpoint.
