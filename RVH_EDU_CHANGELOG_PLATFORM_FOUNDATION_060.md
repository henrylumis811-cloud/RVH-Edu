# RVH Edu Platform Foundation 060 — Backend deployment foundation

## Changes
- Added a safe `.env.example` with separate database and Root Admin bootstrap secret placeholders.
- Added an API service to Docker Compose alongside PostgreSQL.
- Kept both host ports bound to loopback; no public database or API exposure is introduced.
- Added API readiness healthcheck and PostgreSQL healthy dependency.
- Added persistent private resource-asset volume.
- Runtime image now includes SQL migrations and runs compiled migrations before starting the API.
- Added a compiled migration npm script and bumped backend package version to 0.1.1.
- Updated backend setup documentation and added a deployment-foundation regression checker.

## Verification
- Deployment foundation checker: 14/14 passed.
- Python syntax check: passed.
- package.json parse: passed.
- Docker Compose YAML parse: passed.
- Docker build, npm dependency installation, TypeScript build, PostgreSQL migrations and live API integration were not run in this environment.

## Safety boundary
This checkpoint does not deploy to the VPS, open firewall ports, provision the Root Admin, or connect real school data. Remote Android access still requires a separately configured HTTPS reverse proxy and runtime security verification.
