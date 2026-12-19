# RVH Edu Platform Foundation — Checkpoint 033

## Teacher attachment authoring

- Added Android document picker to the teacher material workspace for PDF, DOCX, JPEG and PNG attachments.
- Uploads use the authenticated HTTPS asset endpoint already provided by the content service.
- Client enforces a 12 MiB streaming read limit, reports the uploaded filename, and provides clear success/error feedback.
- Server remains authoritative for workspace editor permissions, file type and binary signature validation, 12 MiB size limit, private storage permissions, SHA-256 integrity and audit events.
- Hardened server upload route: attachments can only be added to a current version in `not_submitted` or `changes_requested` state. Pending-review and approved versions are locked against attachment mutation. Rejected upload bytes are removed from private storage.
- App version: 1.8.8 (versionCode 174).

## Verification

- New attachment source-contract checks: 12/12 passed.
- ZIP integrity and root layout checked during packaging.
- Node server tests could not run in this environment because `server/node_modules` is absent (`tsx: not found`). No server test pass is claimed.
- Full Android Gradle build, device installation and live PostgreSQL integration were not performed.

## Limitations

- The attachment picker is available from the teacher revision workspace after a resource exists. It uploads to the current version; teachers should save a new draft version before attaching files intended for that revision.
- The current detail dialog does not yet show a complete attachment management list or remove/replace controls.
- Existing offline manifest delivery and encrypted downloads remain the learner delivery path for published versions.
