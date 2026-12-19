# RVH Edu Platform Foundation 040 — DOCX archive safety

- Android app version: **1.9.5** (versionCode **181**).
- Replaced the DOCX package's basic ZIP-entry presence check with a dedicated archive metadata validator before handing the document to an external Android viewer.
- Keeps archive inspection in place without extracting package entries.
- Rejects duplicate entry names, absolute paths, backslash paths, and parent-directory traversal segments.
- Retains the 4,096-entry limit and adds per-entry (64 MiB) and total expanded-size (128 MiB) bounds.
- Rejects incomplete archive size metadata and extreme compression ratios; total-size accumulation uses overflow-checked arithmetic.
- Continues to require `[Content_Types].xml` and `word/document.xml` before allowing handoff.
- Existing FileProvider URI grants, explicit external-viewer warning, and temporary-file cleanup remain unchanged.

## Validation

- New DOCX archive-safety source checks: 9/9 passed.
- DOCX handoff regression checks: 8/8 passed.
- All `tools/check_learning_*.py` checks passed in the checkpoint workspace.
- ZIP integrity and root-layout checks are performed for the handoff archive.

## Limitations

- These are source-level/static checks. No Android Gradle build, device run, or external Word-viewer compatibility test was performed.
- The receiving document viewer may retain a copy after opening; RVH can delete only its own temporary handoff file.
