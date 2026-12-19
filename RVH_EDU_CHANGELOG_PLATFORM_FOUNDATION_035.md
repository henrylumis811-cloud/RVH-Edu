# RVH Edu Platform Foundation — Checkpoint 035

## Teacher attachment previews

- Added a preview action to attachments in the teacher's material draft workspace.
- PDF, JPEG and PNG attachments are fetched through the authenticated RVH Central asset endpoint; the client does not open arbitrary external URLs.
- Preview checks the declared byte size and SHA-256 digest before decoding content.
- PDF preview validates the `%PDF-` signature and uses Android `PdfRenderer` with page navigation.
- JPEG/PNG preview validates the file signature and downsamples large images before display.
- Preview requests are limited to the server's 12 MiB attachment ceiling. DOCX remains attachable but is not previewed in-app yet.
- Temporary PDF preview files are stored in the app-private cache and deleted when the preview closes; image bitmaps are released on disposal.
- Existing teacher/editor permission checks and current-version semantics remain enforced by the asset API. Learner published-version access rules are unchanged.
- App version advanced to **1.9.0 / versionCode 176**.

## Verification

- Added `tools/check_learning_attachment_preview_v35.py` for source-contract checks.
- This checkpoint's checks do not substitute for a full Android Gradle build, device test, or live server integration test.
