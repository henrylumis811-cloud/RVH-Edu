# RVH Edu platform foundation — checkpoint 056

Version: 1.10.9 (versionCode 195)

## Learning Library backup restore hardening

- Restore now requires a non-empty, bounded manifest version list and rejects duplicate or non-canonical resource/version identifiers.
- Every archived payload path must map to a version explicitly declared in the manifest; unexpected paths and undeclared resource payloads are rejected.
- Every declared version must contain its notes file before any restore staging begins.
- Attachment manifests are checked for valid unique IDs, bounded attachment sizes, valid SHA-256 values, required files, matching sizes and matching hashes.
- Undeclared attachment files are rejected when an attachment manifest is present. Older cached versions without an attachment manifest remain supported.
- All structural and integrity checks happen before the restore commit phase. Existing offline copies remain untouched, and staged restores still use the rollback-protected commit flow.

## Validation

- Static regression checks cover the restore manifest, path, attachment and existing-copy protections.
- The complete Learning Library static regression suite was run for this checkpoint.
- Android Gradle compilation and on-device SAF/restore tests were not run in this environment; this checkpoint is not represented as a device-tested build.
