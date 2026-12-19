# RVH Edu Platform Foundation 024

## Android learning-library background downloads

- Added WorkManager-backed one-time download jobs so downloads are not tied to the Learning Library screen lifecycle.
- Jobs require a connected network and use exponential retry backoff, with a bounded retry count.
- Download metadata is staged in the app-private files directory; the WorkManager input stores only a workspace ID and queue ID. Session tokens are read at execution time from the existing Android Keystore-backed CentralSessionVault rather than being persisted in WorkManager input data.
- Successful jobs continue to use the existing attachment SHA-256 checks, AES-GCM encrypted cache, and server download acknowledgement.
- Successful download versions are recorded in the existing workspace-specific offline library preferences.
- Updated Android app version to 1.8.1 (versionCode 167).

## Limitations

- This is background execution with retry, not byte-range resume. A failed attachment may need to be downloaded again.
- No user-visible notification, pause/cancel control, per-attachment progress, PDF viewer, or automatic update checker is included yet.
- Full Android Gradle compilation and device testing remain unverified in this environment.
