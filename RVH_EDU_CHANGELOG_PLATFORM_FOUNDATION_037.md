# RVH Edu Platform Foundation — Checkpoint 037

## Version
- Android app: **1.9.2** (`versionCode` **178**)
- Based on checkpoint 036.

## Change: safer teacher draft attachment previews
- Preview coroutine cancellation is now rethrown instead of being swallowed and displayed as an ordinary preview error.
- If a preview fails after opening resources, the PDF renderer and file descriptor are closed, temporary PDF cache file is deleted, and any decoded image bitmap is recycled.
- Image dimensions are validated before decoding, including an upper bound on total pixels, reducing risk from decompression-bomb images.
- PDF attachment page counts are bounded before the preview UI accepts the document.
- Existing HTTPS-only download, declared-size check, SHA-256 verification, and file-signature checks remain in place.

## Verification
- `tools/check_learning_preview_safety_v37.py`: 9/9 static contract checks.
- Existing learning-library workflow checks are rerun in this checkpoint where available.
- ZIP integrity and root-level Android project layout are verified.

## Limitations
- These are source-level/static checks, not an Android Gradle build or device test.
- No live API, PostgreSQL, or server runtime integration was run.
- This checkpoint does not add DOCX preview; DOCX remains uploadable but not natively previewable in this dialog.
