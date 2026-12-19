# RVH Edu Platform Foundation — Checkpoint 047

## Offline storage health inventory

- App version advanced to 1.10.0 / versionCode 186.
- Learning Library storage summary now reports total encrypted cache size, saved version-directory count, temporary staging/backup workspace count, and the bytes held in those temporary workspaces.
- Inventory is scoped to the active workspace.
- Temporary workspaces are deliberately retained. The app does not guess whether a staging or backup directory belongs to an active download, and this checkpoint introduces no automatic deletion.
- Existing download, repair, reconciliation, and atomic replacement flows are preserved.

## Validation

- All `tools/check_learning_*.py` static regression checkers were run for this checkpoint.
- No Android Gradle build, emulator test, or physical-device test was performed.
