# RVH Edu Platform Foundation 015

## Workspace-scoped academic data foundation

This checkpoint introduces the first server-side academic records schema while preserving the existing offline Android grading experience.

### Database migration 007
- `academic_classes` stores workspace-specific class/year/stream records.
- `academic_learners` stores workspace-specific learner identities and admission numbers.
- `academic_class_enrollments` links learners to classes using composite workspace foreign keys.
- `academic_assessment_sessions` stores workspace-scoped assessment sessions.
- `academic_subject_marks` stores marks scoped to the same workspace, assessment and learner.
- Indexes support workspace/year/class/learner queries.

Composite foreign keys prevent a class, learner, assessment or mark from referencing records belonging to another workspace.

### API
- `GET/POST /api/v1/workspaces/:workspaceId/academic/classes`
- `GET/POST /api/v1/workspaces/:workspaceId/academic/learners`
- All routes require a valid authenticated session and active workspace membership.
- Write operations are limited to owner, school_admin and teacher roles.
- Creation actions generate audit events.

### Important limitations
- This is a backend foundation, not a completed sync engine.
- Assessment creation and mark-entry endpoints are not exposed yet.
- Existing offline data is not automatically uploaded or migrated.
- Database migration execution, PostgreSQL integration, full TypeScript type-checking, Android Gradle build and device testing have not been performed in this environment.
- No live server was modified.
