# RVH Admin 0.5.0 rollout notes

This source checkpoint adds a Root Admin-only platform overview and audit activity feed. It does not replace the existing RVH Edu grading application or change its application ID/version.

## Server rollout

After this source checkpoint has been merged/pushed to the repository's `main` branch, update the existing VPS checkout:

```sh
cd /opt/rvh-edu
git pull --ff-only
cd server
docker compose up -d --build
```

The API container runs the migration runner before starting the API. Migration `015_platform_activity_index.sql` adds the global newest-first audit index. The endpoint is `GET /api/v1/admin/platform/overview` and is available only to an authenticated active Root Admin.

Verify the API after rollout:

```sh
curl --fail https://YOUR_VPS_PUBLIC_IPV4/health/ready
curl --fail https://YOUR_VPS_PUBLIC_IPV4/api/v1
```

Do not send bearer tokens, bootstrap secrets, or `.env` contents to anyone. Do not expose port 8080 or PostgreSQL.

## Android Admin rollout

The Admin app version is `0.5.0` (versionCode `5`). The normal Android CI workflow builds the signed `RVH-Admin-0.5.0.apk` artifact alongside the existing RVH Edu and Recovery Admin APKs. Install it as an update over the current Admin app only if it is signed with the same persistent release keystore as the installed version.

## Scope and measurement definitions

- `totalUsers` is the number of account records (labelled accounts in the UI).
- `activeUsers30d` counts active accounts with an unrevoked, unexpired session used within the previous 30 days. It is not a daily-active-user figure and is not device telemetry.
- `auditEvents24h` counts audit records written in the previous 24 hours.
- The activity feed returns the newest 25 existing audit records. It does not invent or backfill events.
- Billing, notifications, support inbox, release controls, and full user lifecycle management are not claimed as completed by this checkpoint.

## Validation caveat

Source-level contract and deployment checks are included. A full dependency-backed TypeScript build/test and Android Gradle build must still pass in CI before installing the new APK or treating the release as verified. This working environment did not have the project dependencies or Gradle build installation available.

## Authentication activity collection (Foundation 075)

Authentication lifecycle events are written to `audit_events` by the API:
- `auth.login.succeeded`
- `auth.login.failed` (with a coarse reason only; no email, password, IP address, or token is stored)
- `auth.logout`

Events include the API request ID for support correlation. The existing Root Admin-only platform overview feed exposes these records. Deploy the API release and run the normal migration runner; no additional schema migration is required because `audit_events.request_id` and `metadata` already exist.
