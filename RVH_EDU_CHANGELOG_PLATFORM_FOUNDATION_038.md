# RVH Edu Platform Foundation — Checkpoint 038

## Android version
- Version name: **1.9.3**
- Version code: **179**

## DOCX handoff for teacher draft attachments
- Teacher draft attachment preview now recognises DOCX by its declared media type or `.docx` filename.
- The authenticated attachment download still passes the existing HTTPS, 12 MiB size, exact byte-size, and SHA-256 integrity checks before use.
- DOCX package validation checks the ZIP signature and the required `[Content_Types].xml` and `word/document.xml` package entries using `ZipFile` metadata; it does not extract document contents into the app's cache.
- A validated document is written to a narrowly scoped app-cache directory and exposed through the existing non-exported Android `FileProvider` with temporary read permission and `ClipData`.
- The teacher explicitly taps **Open Word document**. RVH Edu shows a warning that the receiving app may retain its own copy.
- The handoff file is removed when the preview dialog is disposed. Stale files from an interrupted app process are pruned on a later DOCX handoff when older than 24 hours.
- Added a dedicated FileProvider cache path for DOCX handoff files.

## Security and limitations
- External document viewers are outside RVH Edu's control and may copy, cache, or retain the document after it is opened. FileProvider permission does not prevent that.
- The app's temporary cache copy is not encrypted while present. It is app-private and only shared through a granted content URI, but this is not equivalent to keeping the document entirely inside RVH Edu.
- This is a handoff, not native DOCX rendering. A compatible viewer must be installed; otherwise RVH Edu reports that it could not open the document.
- Existing PDF/JPEG/PNG preview paths are retained.

## Verification
- Added `tools/check_learning_docx_handoff_v38.py` (10 source-contract checks).
- Existing current-source workflow assertions were advanced to version 1.9.3 / build 179.
- No Android Gradle build, emulator run, physical-device test, external-viewer compatibility test, or server/database integration test is claimed for this checkpoint.
