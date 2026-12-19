# RVH Edu Platform Foundation — Checkpoint 044

## Offline cache metadata reconciliation

- Android version advanced to 1.9.7 (versionCode 183).
- On entry to a workspace Learning Library, persisted downloaded-resource keys are reconciled against the actual private cache.
- Keys with malformed structure, unsafe resource path components, invalid versions, missing/truncated notes files, or AES-GCM decryption failures are removed from the downloaded index.
- Reconciliation runs on `Dispatchers.IO`, persists the corrected set, and refreshes the displayed offline-storage size.
- Cache files are not deleted by reconciliation; it only corrects stale availability metadata.

## Validation

- Added `tools/check_learning_offline_cache_reconciliation_v44.py` (11 static regression checks).
- This is source-level validation only. No Android Gradle build, emulator/device test, or physical storage-corruption test was performed.

- Updated historical learning regression assertions to expect the current Android version (1.9.7/build 183).
- Full learning regression run: 19 suites passed.
