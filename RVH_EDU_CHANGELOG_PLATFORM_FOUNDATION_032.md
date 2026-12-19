# RVH Edu Platform Foundation — Checkpoint 032

## Teacher material workspace and revision cycle

- Added a **My materials** workspace entry in the main RVH Edu Learning Library for authorised content authors.
- Added workspace resource listing and detail retrieval using the existing authenticated resource APIs.
- Added a revision editor that creates a new immutable resource version rather than overwriting prior content.
- Displays current publication/review state and reviewer feedback when present.
- Supports saving a revised version as a draft or submitting that exact new current version for independent review.
- Keeps the previously published version available while a new version is being prepared/reviewed.
- Added review metadata to resource list/detail responses for the workspace UI.
- Prevents creating another version while the current version is actively pending review, avoiding a stale pending review being hidden by a newer current version.
- All editor network requests require HTTPS and use the authenticated workspace session; server permissions remain authoritative.
- App version: 1.8.7 (versionCode 173).

## Verification

- Draft workspace source contract checks: 14/14.
- Teacher authoring source checks: 13/13.
- Curriculum navigation checks: 13/13.
- Learning discovery checks: 11/11.
- PDF/offline reader source checks: 10/10.
- Server contract tests: 74/74 passed (email-delivery test excluded due to the previously documented Node.js 22 native TypeScript import-resolution issue).
- Kotlin parser screening found no syntax-like diagnostics; unresolved Android/Compose symbols remain because Android dependencies are not on the standalone compiler classpath.
- Full Android Gradle build/device test and live PostgreSQL integration remain outstanding.

## Known limitations

- The workspace currently lists all resources visible to an authorised content editor in the selected workspace; it is not a personal-only filter despite the compact **My materials** entry label.
- The current editing interface updates the Markdown body and change note. Curriculum metadata, title, audience, and resource type are not yet editable.
- Attachments are not yet managed from the authoring workspace.
- Publishing remains a separate authorised reviewer/publisher action in RVH Admin; submission for review does not publish content.
