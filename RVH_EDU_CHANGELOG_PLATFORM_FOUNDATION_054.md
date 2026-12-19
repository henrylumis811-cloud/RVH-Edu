# RVH Edu Platform Foundation — Checkpoint 054

## Version
- Android version: 1.10.7
- Version code: 193

## Learning Library bulk offline storage management
- Added multi-selection to the per-resource offline storage inventory.
- Teachers can select all visible saved versions or clear the selection, and see the combined on-device size estimate before removal.
- Bulk removal requires a separate confirmation that states the estimated space recovery and the data that remains unaffected.
- The action re-reads the workspace's saved-version index immediately before deletion, then removes only selected resource/version pairs that are still recorded as saved.
- The saved-version index and repair markers are updated only for copies whose deletion succeeds. Unselected versions and recovery backups are not targeted.
- Published materials and grading records remain untouched.

## Validation
- Added `tools/check_learning_storage_bulk_management_v54.py` (13 assertions).
- No Android Gradle build, emulator run, or physical-device test is claimed.
