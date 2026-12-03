# V162 CI release-version contract correction

- Kept the teacher app identity unchanged: `com.henrylumis.rvhedu`.
- Confirmed the current install-over release version is `1.7.6` / versionCode `162`.
- Updated the Android CI artifact filename and artifact label to `1.7.6` / build `162`.
- Updated historical feature contract checks that incorrectly hard-coded the previous `1.7.5` / build `161` release values.
- No attendance behavior, database schema, or signing configuration was changed by this CI-only correction.
- All 14 Python contract checks invoked by the workflow passed locally against this source tree. Android Gradle build has not been run here.
