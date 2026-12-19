# RVH Edu Platform Foundation 017

## Assessment class results API

### Added
- Workspace-scoped `GET /api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/results`.
- Returns assessment/class identity and configured subject definitions.
- Includes all active learners enrolled in the assessment class/year, including learners with no marks and assessments with no configured subjects.
- Per-learner subject breakdown, entered/absent/scored/missing counts, completeness, obtained total, maximum total and percentage.
- Competition ranking for complete learner records; tied percentages share a position.
- Incomplete records remain visible but are not assigned a position until every defined subject has a score or explicit absence.
- Division is explicitly unavailable until a workspace grading scale is implemented; the API returns null rather than guessing.
- Updated API contract documentation and added source-contract coverage.

### Verification
- Server source-contract suite excluding the known native-Node email test loader incompatibility: 45 passed, 0 failed.
- Focused academic contract tests: 8 passed, 0 failed.
- TypeScript syntax transpilation: 24 source/test files, 0 syntax diagnostics.
- PostgreSQL migration/query execution and live API/database integration tests were not possible in this environment.
- No Android build/device test and no VPS changes were performed.
