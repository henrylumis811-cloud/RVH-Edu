# RVH Edu Platform Foundation — Checkpoint 039

## Android version
- Version name: **1.9.4**
- Version code: **180**

## DOCX handoff lifecycle and package bounds
- External DOCX viewer chooser is now launched for an activity result.
- When the receiving activity returns, RVH Edu deletes its temporary DOCX handoff file and clears the in-memory reference. The existing dialog-disposal cleanup remains as a second cleanup path.
- If launching the chooser fails, the temporary handoff file is immediately deleted.
- DOCX ZIP package inspection now scans entries incrementally and rejects archives with more than 4,096 entries, avoiding construction of a potentially large set of all entry names.
- Required `[Content_Types].xml` and `word/document.xml` package parts remain mandatory; no archive entries are extracted.

## Security and limitations
- The external viewer may retain a separate copy; RVH cannot revoke or clean copies created by another application.
- Activity-result cleanup runs when the external activity returns. Process termination and abrupt OS lifecycle events still rely on the existing stale-file cleanup during a later DOCX handoff.
- No Android Gradle build, emulator run, physical-device test, external-viewer compatibility test, or server/database integration test is claimed.

## Verification
- Added `tools/check_learning_docx_handoff_v39.py` (8 source-contract checks).
