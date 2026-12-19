# RVH Edu Platform Foundation 025

## Android learning-library PDF support

- Added an in-app offline PDF viewer backed by Android `PdfRenderer`.
- The viewer decrypts the selected attachment from the workspace/resource/version cache using the existing Android Keystore AES-GCM key.
- Decrypted PDF bytes are written only to a uniquely named temporary cache file, opened read-only, and removed when the viewer is disposed.
- Added previous/next page controls and page-count feedback.
- Added PDF attachment actions to downloaded resources; text notes remain available separately.
- Added a cancellation request action for a resource's unique WorkManager job.
- Bumped Android app version to 1.8.2 (versionCode 168).

## Verification and limitations

- Source-level checks confirm the viewer uses encrypted cache files, validates the PDF signature, uses PdfRenderer, and cleans up temporary files and descriptors.
- Kotlin parser/compiler screening was performed; unresolved Android/Compose symbols are expected in this environment because the Android SDK and Gradle wrapper/dependencies are unavailable. No full Android build or device test is claimed.
- The PDF viewer currently renders one page at a time with previous/next controls. Zoom, text search, bookmarks, and large-document memory tuning remain future work.
- WorkManager cancellation is a cancellation request; immediate interruption of a currently blocked network read is not guaranteed by this implementation.
- Server code and database migrations were not changed in this checkpoint.
