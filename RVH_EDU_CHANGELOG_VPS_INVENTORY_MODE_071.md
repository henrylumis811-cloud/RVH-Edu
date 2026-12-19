# RVH Edu Platform Foundation 071

## VPS inventory portability fix

- Corrected the VPS inventory regression check to match the documented invocation: `bash server/deploy/vps-inventory.sh`.
- The inventory script remains read-only and retains its full inspection coverage.
- The checker no longer relies on GitHub preserving a Unix executable bit when repository contents are uploaded through web-based ZIP replacement workflows.
- No backend runtime, database schema, Android app, signing, or VPS configuration was changed.

## Verification

- VPS inventory checker: 10/10.
- Deployment foundation, IP deployment and inventory regression checks rerun in this checkpoint.
- ZIP integrity and root layout verified.
- No live VPS command was run.
