# RVH Edu Platform Foundation 022

## Android learning-library connection

- Added a Learning Library entry from the authenticated RVH Central account screen. It is available after the user selects a personal or school workspace.
- Added an Android client for the first page of the workspace offline manifest, restricted to published resources returned by the server's audience policy.
- Added authenticated attachment downloads through the existing resource asset endpoint.
- Verifies each downloaded attachment against the SHA-256 digest in the manifest before accepting it.
- Encrypts resource text and downloaded attachments using AES-GCM with an Android Keystore-generated key, storing encrypted files in the app-private files directory.
- Sends the existing offline-download acknowledgement only after all assets pass integrity checks. Failed or unacknowledged partial caches are cleared.
- Adds an offline text-reading action for cached resource bodies and version-specific local download status.
- Bumped the Android app version to 1.7.9 / versionCode 165.

## Limitations

- This is an in-app foreground coroutine flow, not a WorkManager/foreground-service background download manager.
- Transfer pause/resume, byte-level progress, retries, manifest cursor pagination, automatic update detection, offline attachment viewing, and deletion/withdrawal tombstones are not implemented yet.
- A device must be online and signed in to discover and download resources. Previously cached text remains readable offline.
- Android Gradle build and device testing were not available in this environment; do not treat this checkpoint as a tested APK.

## Verification

- Existing server contract tests are rerun separately and their exact result is recorded in the handoff.
- Kotlin compiler was used as a syntax-screening attempt, but Android/Compose dependencies are not installed here, so unresolved platform symbols prevent a full Android compile.
- ZIP integrity and archive-root layout checked before delivery.
