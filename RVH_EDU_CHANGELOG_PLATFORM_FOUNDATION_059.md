# RVH Edu Platform Foundation 059

## Build fix — Learning Library WorkManager metadata
- Fixed Kotlin compilation failures caused by reading `WorkInfo.inputData`, which is not exposed by the WorkManager `WorkInfo` API.
- Added a validated, queue-specific WorkManager tag (`rvh-library-queue:<queueId>`) to new, retried, and recovered download requests.
- Updated cancellation, retry, and legacy queue-association logic to read the queue identifier from `WorkInfo.tags`. Queue files are still deleted only after verified completion or explicit matching cancellation.
- Updated Learning Library regression checks to verify the supported tag-based association.
- Advanced Teacher app version to 1.10.11 (versionCode 197).

## Verification limitations
- Source-level regression checks and ZIP integrity are run locally. Android compilation and APK assembly must still be confirmed by GitHub Actions.
