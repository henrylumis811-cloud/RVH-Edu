# RVH Edu Platform Foundation 043

## Offline learning cache replacement safety

- Learning-resource downloads now write into a unique private staging directory rather than the live version cache.
- The existing complete offline copy remains untouched while the new content and every attachment are downloaded and SHA-256 verified.
- The server acknowledgement is sent only after all assets pass integrity checks; the new cache is then committed by directory rename.
- If download, verification, acknowledgement, or replacement fails, the staging directory is discarded and the previous complete cache is restored/preserved.
- User-facing failure messages now make clear that an earlier offline copy is retained.
- Android app version: 1.9.6 (versionCode 182).

## Validation limits

Static source regression checks only. No Android Gradle build, device test, or forced process-crash/power-loss test was run. Directory rename behavior is relied on within the app's private files directory; this is not a claim of full filesystem crash consistency.
