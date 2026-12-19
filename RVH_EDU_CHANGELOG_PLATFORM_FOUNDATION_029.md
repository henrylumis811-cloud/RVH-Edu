# RVH Edu Platform Foundation — Checkpoint 029

## Editorial review and controlled publication
- Added per-version review state: not submitted, pending, approved, and changes requested.
- Added submission of the current immutable resource version for review.
- Added reviewer decisions with optional feedback notes and audit events.
- Only users with publishing permission can review; the author cannot approve their own version.
- Publishing now requires independent approval of the exact current version.
- The previously published version remains the learner-facing version while a new version is being drafted or reviewed; publishing advances the published version only after approval.
- Added a partial index for pending review records.
- No Android app version bump: this checkpoint adds server-side workflow endpoints only; authoring/review screens are not yet implemented in Android.

## Verification
- Added source-contract tests for review-state schema, submission, independent review, self-review prevention, and approval-gated publishing.
- PostgreSQL migration execution and API integration tests require a configured PostgreSQL environment and were not performed here.
- Full Android Gradle build and device installation were not performed.
- Publication preserves the original independent reviewer identity; the publisher's final publication action does not overwrite the reviewer attribution.
