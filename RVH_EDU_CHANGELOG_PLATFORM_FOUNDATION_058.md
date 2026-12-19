# RVH Edu Platform Foundation 058

## CI regression-check correction
- Updated the V195 support-contact regression checker so it validates forward-compatible app version metadata rather than requiring the obsolete 1.7.6 / versionCode 162 values.
- Corrected the release verification contract to match the actual workflow variable names and verify the teacher, Recovery Admin, and platform Admin APKs.
- Updated artifact checks to validate dynamic teacher-version filenames and `BUILD_INFO.txt` metadata instead of a stale hard-coded artifact label.
- No application version bump: this checkpoint changes CI validation only; the app remains version 1.10.10 (versionCode 196).

## Verification
- The complete CI professional-mark-entry/security regression block: 11 scripts passed, including PIN recovery (13/13), support contacts (12/12), Recovery Admin (17/17), report analytics/positions (13/13), community links (10/10), bulk-mark UI/recovery/unsaved guards, and historical analytics.
- Additional historical release-contract checks for V180, V197, and the migration safety checker passed.
- Backup/restore regression suite: 19/19 passed.
- Android Gradle compilation, signed APK generation, and device installation still require GitHub Actions; they are not claimed as locally tested.
