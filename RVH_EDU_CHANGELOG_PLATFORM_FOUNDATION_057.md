# RVH Edu platform foundation — checkpoint 057

Version: 1.10.10 (versionCode 196)

## Android release build-readiness corrections

- Added a Gradle project-configuration validation step before regression tests and APK assembly.
- Removed hard-coded historical APK filenames from release staging. APK filenames are derived from the version names declared by each application module.
- Added `BUILD_INFO.txt` to the release artifact with all three application versions and the RVH Edu version code.
- Changed the CI artifact name to include the GitHub Actions run number instead of stale historical version labels.
- Added the full Learning Library static regression suite to CI and updated historical version assertions to follow the current app version without weakening feature-specific assertions.
- Updated the legacy migration safety checker to enforce dynamic release naming and reject stale historical labels.
- Advanced the RVH Edu app version to 1.10.10 / versionCode 196.

## Validation and limitations

- The workflow YAML parsed successfully with the available YAML parser.
- The 15 migration-safety assertions passed.
- The backup/restore regression suite passed (19/19 checks).
- Learning Library regression scripts were executed individually; no feature assertion failures were observed. The combined local run exceeded the execution time limit while finishing the final scripts, so the complete suite should be confirmed by CI.
- Android Gradle configuration, unit tests, signed release APK assembly and APK signature verification still require GitHub Actions execution with the Android SDK and four persistent signing secrets.
- This project contains `gradle/wrapper/gradle-wrapper.properties` but not `gradlew`, `gradlew.bat` or `gradle-wrapper.jar`. CI therefore continues to install the pinned Gradle 8.11.1 distribution explicitly; no incomplete wrapper has been added.
