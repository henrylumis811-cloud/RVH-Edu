# RVH Edu Platform Foundation — Checkpoint 042

## Offline download acknowledgement idempotency

- Repeated acknowledgement requests for the same workspace/account/device/resource/version now return the existing receipt rather than updating its acknowledgement timestamp.
- Duplicate retries return HTTP 200 with `alreadyAcknowledged: true`; first acknowledgements continue to return HTTP 201.
- The offline-download audit event is created only when the receipt is first inserted, preventing retry traffic from inflating download activity.
- Published-version and audience checks, asset count/hash validation, and transaction boundaries remain in place.

## Validation

- Added `tools/check_learning_download_ack_idempotency_v42.py` with static regression checks.
- Static checks do not replace PostgreSQL concurrency/integration testing or a server TypeScript build.
