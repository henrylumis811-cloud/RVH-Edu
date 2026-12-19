# RVH Edu Platform Foundation 068 — IP-first deployment readiness

## Scope

Continue from checkpoint 067 without deploying to or modifying the user's VPS. This checkpoint prepares a safer IP-address-based controlled deployment path.

## Changes

- Added `server/deploy/preflight-ip.py`, a read-only preflight requiring the intended public IPv4.
- The preflight validates a globally routable IPv4, `.env` permissions, independent 32-byte database/bootstrap secrets, matching PostgreSQL URL credentials, production listener settings, native-client CORS defaults, optional email configuration, Docker Compose validity, and loopback-only published ports for the API/database.
- The preflight does not start containers, alter firewall rules, write deployment configuration, or print secret values.
- Updated the IP deployment runbook to require the preflight and `chmod 600 .env` before Compose startup.
- Hardened the Nginx HTTPS template with HSTS and replacement (rather than appending) of the forwarded-client-IP header.
- Added CI regression coverage for the preflight and IP-edge security properties.
- Advanced the backend package version to 0.1.7. Android app versions remain unchanged.

## Verification

- Static IP deployment preflight regression checker: 14/14.
- Existing IP deployment checker: run separately.
- Existing deployment foundation checker: run separately.
- Backend CI PostgreSQL smoke checker: run separately.
- Python syntax compilation: run separately.
- No VPS commands, production deployment, certificate issuance, firewall changes, or live host checks were performed.
