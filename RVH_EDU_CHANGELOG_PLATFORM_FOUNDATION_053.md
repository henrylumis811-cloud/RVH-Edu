# RVH Edu Platform Foundation — Checkpoint 053

## Version
- Android version: 1.10.6
- Version code: 192

## Learning Library offline storage management
- Added a read-only storage breakdown grouped by saved resource ID and version.
- Size calculations are limited to the current workspace and versions recorded in that workspace's downloaded set.
- Resource IDs and versions are validated; canonical-path containment checks prevent traversal outside the workspace cache.
- The inventory sorts the largest saved copies first and reports each version's on-device footprint.
- A teacher can open the existing explicit removal confirmation for an individual saved version directly from the inventory.
- Removal continues through the established cache deletion path; online published resources, other saved versions, recovery backups, and grading records are not targeted.
- The inventory itself is read-only and does not clean or delete files.

## Validation
- Added `tools/check_learning_storage_by_resource_v53.py` (12 assertions).
- Focused validation passed for the new storage inventory, download activity, existing storage inventory, and safe staging cleanup checks.
- A full learning-regression sweep exceeded the execution time limit; no full-suite pass is claimed.
- No Android Gradle build, emulator run, or physical-device test is claimed.
