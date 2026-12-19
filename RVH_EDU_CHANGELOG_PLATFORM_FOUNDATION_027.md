# RVH Edu Platform Foundation — Checkpoint 027

## Learning Library discovery improvements
- Added local search across loaded resource titles, resource types, audiences, and note body text.
- Added filters for all resources, bookmarked resources, downloaded versions, and resources with newer published versions available.
- Added workspace-scoped persistent bookmarks. Bookmarks are keyed by resource identity, so they remain useful when a resource is updated.
- Made the filter strip horizontally scrollable for narrow Android screens.
- Kept manifest pagination, encrypted offline storage, download verification, update-preservation behavior, and PDF reading intact.
- Android app version bumped to 1.8.4 (versionCode 170).

## Verification
- `tools/check_learning_discovery_v27.py`: 11 source-contract checks.
- Existing server contract suite: rerun separately; no server source changes in this checkpoint.
- Full Android Gradle build and physical-device test are not claimed unless performed in the build environment.
