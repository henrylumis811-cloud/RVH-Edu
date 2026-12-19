# RVH Edu Platform Foundation — Checkpoint 046

## Offline cache recovery visibility

- App version advanced to 1.9.9 / versionCode 185.
- Startup reconciliation now retains the distinction between valid offline downloads and previously indexed downloads whose files are missing, truncated, undecryptable, or fail attachment-manifest size/hash verification.
- Added a **Needs repair** Learning Library filter so a teacher can find affected current resources after reconciliation.
- Affected resource cards explain that a fresh download is required and that existing files are preserved until the replacement passes the existing staging, integrity-verification, server-acknowledgement, and atomic-commit pipeline.
- The download action is labelled **Repair download** for affected resources. Successful WorkManager completion clears the repair indicator; failed attempts leave it visible.
- Removing a cached resource/version clears only the corresponding repair marker.
- Existing older cache compatibility is retained; no automatic deletion of damaged cache files was introduced.

## Validation

- 21 `tools/check_learning_*.py` static regression checkers passed, including the new `check_learning_offline_repair_visibility_v46.py` (8 checks).
- No Android Gradle build, emulator test, or physical-device test was performed.
