# RVH Edu Platform Foundation — Checkpoint 034

## Attachment management

- Teacher revision workspace now lists attachments on the current editable version, including filename, media type and size.
- Added removal of incorrect attachments from drafts and versions returned for changes.
- Server deletion is workspace-role protected, locks the resource row, permits removal only while review status is `not_submitted` or `changes_requested`, and records an audit event.
- Private stored bytes are removed after the database transaction commits.
- Resource detail now returns metadata for assets belonging to the selected current/published version, depending on the caller's permissions.
- Android app version: 1.8.9 (versionCode 175).

## Verification

- Attachment management source-contract checks: 8/8 passed.
- Teacher attachment checks: 12/12 passed.
- Authoring checks: 13/13 passed.
- Draft workspace checks: 14/14 passed.
- Curriculum navigation checks: 13/13 passed.
- Curriculum version and discovery checks: 2/2 and 11/11 passed.
- PDF/offline reader checks: 10/10 passed.
- Updated older source-contract version assertions to the current app version (1.8.9/build 175).
- ZIP integrity and root layout checked during packaging.
- Full Android Gradle build, device installation, PostgreSQL migration/runtime integration and server test suite were not performed.

## Limitations

- This milestone lists and removes attachments; it does not add in-app DOCX/image preview.
- Removing an attachment from an editable draft is permanent for that draft version. Published versions remain protected.
