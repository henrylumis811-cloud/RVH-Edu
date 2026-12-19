# RVH Edu Platform Foundation 069 — VPS inventory checkpoint

## Scope
Adds a safe, read-only VPS inventory stage before any installation, firewall change, service restart, or deployment action. The IP-first deployment guide now requires collecting this baseline first.

## Changes
- Added `server/deploy/vps-inventory.sh` to report OS/architecture, memory, root filesystem capacity, deployment-tool availability, Docker daemon/Compose status, firewall status, and listening sockets.
- The inventory intentionally does not read `.env`, print credentials, install packages, change firewall rules, start containers, or modify services.
- Added explicit warnings for constrained low-memory hosts and possible API/database listeners.
- Updated the IP deployment runbook to make the inventory the first operational step and to preserve its output privately.
- Added `tools/check_server_vps_inventory.py` and wired it into both Android release validation and RVH Central Backend CI.

## Verification
- VPS inventory contract checks: 10/10 passed.
- `bash -n server/deploy/vps-inventory.sh`: pending local verification.
- Backend deployment preflight, VPS inventory contract, and IP deployment contracts are included in CI.
- No VPS was accessed or changed. No deployment, certificate issuance, firewall modification, database creation, or Root Admin provisioning was performed.
