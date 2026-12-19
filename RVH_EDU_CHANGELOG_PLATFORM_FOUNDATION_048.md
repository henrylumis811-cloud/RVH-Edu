# RVH Edu platform foundation — checkpoint 048

- Android version: 1.10.1 (versionCode 187).
- Added explicit, confirmation-based cleanup for abandoned offline-download staging directories.
- Updated prior learning regression assertions to the current app version so the full historical learning-check suite remains runnable.
- Cleanup is limited to staging directories with no file activity for at least 24 hours.
- Any queued download JSON file blocks cleanup for the workspace.
- Canonical-path validation prevents cleanup from following a staging path outside the selected workspace cache.
- Recovery `.backup` directories and completed version directories are never cleanup targets.
- Storage inventory refreshes after cleanup and reports the result.
- Added `tools/check_learning_storage_cleanup_v48.py` with 11 static regression assertions.

Validation: static learning regression scripts only. No Android Gradle build, emulator, or physical-device test was performed. Cleanup behavior has not been exercised against a live WorkManager queue or real device filesystem.
