# RVH Edu Platform Foundation 041

## Teacher review-submission retry safety

- Hardened `POST /api/v1/workspaces/:workspaceId/learning-resources/:resourceId/submit-review` against a lost-response retry.
- The handler now locks and reads the current version's review state inside the existing transaction.
- If that version is already `pending`, the endpoint commits and returns the existing pending state with `alreadySubmitted: true` rather than returning a conflict.
- The retry path does not create a second submission audit event or reset the original submission timestamp/reviewer fields.
- Versions in states other than `not_submitted`, `changes_requested`, or `pending` remain rejected with HTTP 409.

## Verification

- Added `tools/check_learning_review_submission_retry_v41.py` for source-level regression checks.
- This is a source-only checkpoint. No PostgreSQL integration test, server runtime test, Android Gradle build, or device test is claimed.
