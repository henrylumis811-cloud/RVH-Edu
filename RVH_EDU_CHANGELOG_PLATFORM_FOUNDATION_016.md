# RVH Edu Platform Foundation 016

## Assessment sessions, enrolment and retry-safe marks

This checkpoint extends the workspace academic foundation without changing the existing offline Android grading workflow.

### Added
- Class-year validated assessment session creation and workspace-scoped assessment listing.
- Workspace-specific assessment subject definitions with maximum marks.
- Learner enrolment endpoint that assigns the class's academic year and records an audit event.
- Mark submission endpoint requiring active class enrolment and defined assessment subjects.
- Per-subject maximum-score validation and database foreign key tying marks to assessment subject definitions.
- Client-generated operation UUID plus payload hash for safe retries. Same key/same payload replays the prior response; same key/different payload returns HTTP 409.
- Transactional mark writes, idempotency record and audit event.
- Fixed a trailing comma in migration 007 that would have prevented PostgreSQL from parsing its `academic_classes` table definition.

### Important limits
- The Android app is not yet uploading marks; this checkpoint establishes server contracts only.
- This is not a complete sync engine: no durable Android outbox, sync cursor, conflict workflow, or background sync worker exists yet.
- PostgreSQL migrations have not been executed in this environment. No live database or VPS changes were made.
- No Android Gradle build or device test was run.
- Class and learner create endpoints from checkpoint 015 remain as previously implemented; this checkpoint did not refactor their insert/audit sequence.

### Verification performed
- Academic assessment/sync contract tests: 4 passed.
- Existing academic workspace contract tests: 3 passed.
- Broader server source-contract suite excluding the known `email-delivery.test.ts` native-Node loader incompatibility: 44 passed, 0 failed.
- TypeScript syntax transpilation: 24 source/test files, 0 syntax diagnostics.
- Full `tsc` typecheck remains unavailable because project dependencies/type definitions are not installed in this runtime.
