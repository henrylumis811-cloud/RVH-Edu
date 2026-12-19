# RVH Edu Platform Foundation — Checkpoint 028

## Curriculum-first Learning Library navigation
- Added authenticated curriculum discovery using the existing `/api/v1/curriculum/frameworks` endpoint.
- Added framework structure loading through `/api/v1/curriculum/frameworks/:frameworkId/structure`.
- Added cascading library filters for curriculum framework, class/education level, subject, and topic.
- Resource filtering uses the framework, level, subject, and topic identifiers already present in the published offline manifest; no curriculum names or subject lists are fabricated in the Android client.
- Changing curriculum framework resets dependent class, subject, and topic filters and loads that framework's structure.
- Added a clear-filters action. Search, bookmarks, downloaded/update filters, pagination, encrypted offline storage, and PDF reading remain in place.
- Curriculum requests require HTTPS and use the existing authenticated session.
- Android app version bumped to 1.8.5 (versionCode 171).

## Verification
- `tools/check_learning_curriculum_navigation_v28.py`: 13/13 source-contract checks passed.
- `tools/check_learning_discovery_v27.py`: 11/11 checks passed.
- `tools/check_learning_pdf_v25.py`: 10/10 checks passed.
- Server contract tests: 67/67 passed when run from `server/`, excluding `email-delivery.test.ts` because the Node 22 native type-strip runner cannot resolve its `.js` import to the TypeScript source in this environment.
- The checkpoint 026 source checker includes a fixed historical version assertion (1.8.3/build 169), so it is not applicable after the app version was correctly advanced to 1.8.5/build 171.
- Kotlin compiler screening produced no syntax diagnostics; Android/Compose dependencies are not installed in this environment, so this is not a successful Android compilation.
- No PostgreSQL migration or runtime, Gradle build, emulator, or physical-device test was performed.
