# RVH Edu Platform Foundation 018

## Delivered
- Added workspace-owned configurable academic grading bands in migration `009_workspace_grading_scales.sql`.
- Added authenticated read and atomic replace endpoints for workspace grading scales.
- Rejects duplicate band codes, invalid ranges, and overlapping percentage bands. Gaps are permitted; percentages outside configured bands remain unclassified.
- Assessment results now apply configured labels only to learners with complete assessment records. Incomplete learners remain visible and unranked.
- Added workspace/class/year/term-scoped term reporting endpoint with assessment list, subject mark coverage, scored/absent/missing entry counts, subject average percentages, and learner averages across completed assessments.
- Term positions are assigned only when a learner has complete marks for every assessment in the selected term.
- Updated API contract documentation and source-contract tests.

## Verification performed
- 51 server source-contract tests passed using Node 22 native TypeScript stripping.
- 25 TypeScript source/test files transpiled with zero syntax diagnostics using the installed TypeScript compiler API.
- PostgreSQL migration execution and live API/database integration tests were not performed; PostgreSQL tooling and project dependencies are not installed in this runtime.
- Android build/device integration and VPS deployment were not performed.

## Important boundaries
- Grading bands are configurable per workspace; no national grading scale is hard-coded.
- Term reporting is an API contract only; it is not yet connected to the Android UI or offline sync client.
- This checkpoint does not change the existing offline grading app's behavior.
