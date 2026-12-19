# RVH Edu Platform Foundation 021

## Offline learning-resource delivery foundation

- Added migration `012_learning_resource_offline_delivery.sql` for per-workspace, per-account, per-device, per-resource, per-version download receipts.
- Added `GET /api/v1/workspaces/:workspaceId/offline-manifest` for paginated published resource content and attachment metadata.
- Manifest reads enforce active workspace membership and the existing teacher/learner audience policy. Drafts are never included.
- Pagination uses a stable `(updated_at, resource_id)` cursor and preserves PostgreSQL microsecond timestamp precision; page size defaults to 20 and is capped at 25.
- Added `POST /api/v1/workspaces/:workspaceId/offline-downloads/ack`. The server checks that the exact resource version is still published and compares the complete submitted attachment ID/hash set with the server manifest before recording a receipt.
- Receipts are idempotent for a workspace/account/device/resource/version tuple and create an audit event.
- Added `GET /api/v1/workspaces/:workspaceId/offline-downloads` to list the authenticated account's acknowledged downloads, optionally filtered by device.
- Updated API contract and server README.

## Verification

- 67 server source-contract tests passed using Node 22 native TypeScript stripping, excluding `email-delivery.test.ts` because that test's `.js` import relies on the package's `tsx` runner; `tsx` and project dependencies are not installed in this runtime.
- 28 TypeScript source/test files transpiled with zero syntax diagnostics using the installed TypeScript compiler API.
- ZIP integrity and archive-root layout checked.
- Full `tsc` type-check, PostgreSQL migration execution and live API/database tests were not performed. PostgreSQL client and project dependencies are unavailable in this runtime.
- Android download queue, resumable transfer, encrypted local cache and offline UI are not implemented in this checkpoint.

## Remaining work

- Implement Android background download queue, progress, pause/resume and local encrypted cache.
- Add resumable/range-enabled attachment downloads and object-storage adapter.
- Add deletion/withdrawal tombstones and a durable change feed before claiming complete sync semantics.
- Add malware scanning, storage quotas, orphan reconciliation and production monitoring.
