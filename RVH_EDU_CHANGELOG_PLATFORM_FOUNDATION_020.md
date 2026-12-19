# RVH Edu Platform Foundation 020

## Private learning-resource attachments

- Added migration `011_learning_resource_assets.sql` for version-bound attachment metadata, workspace/resource composite integrity, allowed media types, byte-size limits, SHA-256 digests and opaque storage keys.
- Added bounded raw-binary upload route for PDF, DOCX, JPEG and PNG files (maximum 12 MiB).
- Added basic signature checks for supported file formats; filenames are normalized and restricted to a safe ASCII character set.
- Files are stored outside the public web root under `RESOURCE_STORAGE_DIR` (default `./var/resource-assets`) using random UUID filenames and restrictive file permissions.
- Upload metadata and audit events are committed transactionally after the private file is written; failed database operations remove the just-written file.
- Added authenticated download route. Editors can access the current draft revision; ordinary readers can access only the published revision and learner-visible audiences.
- Downloads verify stored size and SHA-256 digest and return `private, no-store` headers. Raw storage paths and keys are not exposed in API responses.
- Added operational guidance for persistent private volumes, filesystem permissions and encrypted off-server backups; local storage directory is ignored by Git.

## Verification

- 62 server source-contract tests passed (email-delivery test excluded because the current native Node test invocation cannot resolve its `.js` import to the TypeScript source; the package's intended runner is `tsx`).
- 27 TypeScript files transpiled with zero syntax diagnostics using the installed TypeScript compiler API.
- PostgreSQL migration execution, full TypeScript type-check, malware scanning, object-storage deployment and Android offline download integration were not performed.

## Remaining work

- Add a production object-storage adapter, quotas/retention and orphan-file reconciliation.
- Add malware scanning and stronger content-type validation before accepting public curriculum files.
- Build the device download queue, encrypted/local cache policy and resumable offline sync.
