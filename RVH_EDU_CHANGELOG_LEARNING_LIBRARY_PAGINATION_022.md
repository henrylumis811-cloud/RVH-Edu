# RVH Edu change log — Learning library pagination (1.8.0 / build 166)

## Changes
- Android Learning Library now reads the server's `nextCursor` and `hasMore` fields from the offline manifest.
- Added a Load more resources action that requests the next page using the opaque cursor.
- Additional pages append to the current list and de-duplicate by resource ID and published version.
- Added visible download preparation feedback while a resource is being cached.
- Existing encrypted app-private storage, AES-GCM content encryption, attachment SHA-256 verification, and server download acknowledgement remain in place.
- Android app version advanced to 1.8.0 (versionCode 166).

## Limitations
- Downloads still run in the screen's coroutine scope. They are not yet durable background jobs and may stop if the screen/app process is terminated.
- No true byte-level progress, pause/resume, automatic retry queue, or automatic update download is implemented in this checkpoint.
- Full Android Gradle build/device test has not been run; this source ZIP has no `gradlew` launcher and no installed project Gradle dependency cache is available in this environment.
