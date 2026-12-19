# RVH Edu Central — backend foundation (0.1.5)

This is the first backend scaffold for RVH Edu. It is intentionally a **modular-monolith foundation**, not a production-ready billing or school-management service yet. The existing Android app remains offline-first and is not made dependent on this API by this checkpoint.

## Stack

- Node.js 22+
- TypeScript
- Fastify 5
- PostgreSQL 17
- Versioned SQL migrations

## Local development and controlled deployment

1. Install Node.js 22+ and Docker Compose.
2. Copy `deploy/env.example` to `.env`; replace both example passwords with separately generated random secrets. The `DATABASE_URL` password must match `POSTGRES_PASSWORD`.
3. Start the controlled stack with `docker compose up -d --build`. The API container waits for PostgreSQL health, applies the versioned SQL migrations, then starts the API.
4. Check `http://127.0.0.1:8080/health/live`, `http://127.0.0.1:8080/health/ready`, and `http://127.0.0.1:8080/api/v1` from the host.
5. For source development instead, install dependencies with `npm install`, apply migrations with `npm run db:migrate`, and start with `npm run dev`.

Both PostgreSQL and API ports bind to `127.0.0.1`; they are not exposed directly to the public Internet. A separately configured HTTPS reverse proxy is required before remote Android clients can connect. Do not use example secrets in any shared environment.

## Current endpoints

- `GET /health/live` — process liveness; no database dependency.
- `GET /health/ready` — readiness; returns 503 if PostgreSQL cannot be reached.
- `GET /api/v1` — API identity/version information.

## Schema foundation

Migration `001_platform_foundation.sql` introduces accounts, personal/school workspaces, memberships, subscription plans, subscriptions, payment-event idempotency, audit events, curriculum metadata, learning resources and immutable resource versions. Migration `002_platform_admin_roles.sql` adds a separate, auditable global-admin role boundary with a database-enforced single active Root Admin. Migration `004_platform_admin_governance.sql` adds database guardrails for Root Admin-only delegated grants and revocations, immutable grant history, and protection against Root Admin grant deletion or mutation.

The schema and API now include password-based account provisioning/login, expiring sessions, school memberships and token-based school invitations. They do **not** yet implement verified email ownership, automated email delivery, password reset, payment-provider verification, complete tenant-scoped repositories, content publishing workflows, or Android sync. Those must be added before production. Do not connect real school data or accept real payments with this scaffold.

## Security notes

- Never commit `.env`, production secrets, payment keys, database credentials or Android signing keys.
- All future business routes must authenticate and authorize on the server. Client-supplied workspace IDs are not proof of membership.
- Payment callbacks must be verified with the payment provider and processed idempotently.
- Add PostgreSQL row-level security or equivalent repository-level tenant enforcement plus cross-tenant tests before exposing school records.
- Terminate HTTPS at a properly configured reverse proxy or load balancer in deployment. Do not deploy this development listener directly to the public Internet.
- Configure `CORS_ORIGINS` to exact trusted browser origins; do not use wildcard credentialed CORS.

## Deployment direction

The app is portable: configuration is environment-driven, schema changes are versioned, and the API does not assume a particular VPS address. The initial 1 GB VPS is for controlled development/testing only. The Compose stack now includes the API and database, runs migrations at container startup, and persists private resource files in a separate volume. Before production: complete tenant-enforcement review, backups to off-server storage, restore drills, monitoring, HTTPS reverse proxy, firewall rules, rate-limit tuning, dependency scanning and load testing.


## Delegated platform administrators

After the Root Admin has been provisioned and authenticated, only that active Root Admin can use the `/api/v1/admin/platform-admins` endpoints to list, grant, or revoke delegated platform roles. A target must already have an active account. The grant API accepts only `platform_admin`, `billing_admin`, `content_admin`, `support_admin`, or `infrastructure_admin`; it never accepts `root_admin`. Every grant/revocation requires a reason and is written to the audit log. Database triggers independently enforce the Root Admin actor requirement for delegated grants/revocations.

These APIs are a backend authorization foundation, not the finished RVH Admin app. Delegated permissions still need to be enforced on each future feature endpoint; possessing a role label alone must never authorize unrelated actions.

## First Root Admin setup

Set a strong, unique `ROOT_BOOTSTRAP_SECRET` in the server environment before deploying. Generate one with `openssl rand -hex 32`. Never commit the value or include it in the Android application.

After the database migrations are applied, call `POST /api/v1/auth/root/provision` once over HTTPS with the `x-rvh-bootstrap-secret` header and the owner's display name, email and a unique password of at least 12 characters. Save the returned session token securely. The route permits only one active Root Admin. After successful provisioning, remove the bootstrap secret from the environment and restart the API. If setup is interrupted, check whether the Root Admin was created before attempting again.

The identity foundation currently provides password login, opaque expiring sessions, current-account lookup and logout. Password reset, verified contact channels, MFA, invitations and delegated admin workflows are later milestones.


## Identity session management

Authenticated accounts can inspect active sessions, revoke a session they own, revoke all other sessions, and change their password. Password changes require the current password and retain only the session used to perform the change. These endpoints write audit events. See `docs/API_CONTRACT.md` for the request contract. Runtime verification against PostgreSQL is still required before production deployment.


## School invitations and onboarding

School owners, Root Admin and school administrators can create invitations for ordinary school roles; only the school owner or Root Admin can invite a school administrator. Invitation tokens are random, stored only as SHA-256 digests, expire after seven days and are accepted once. A new invitee creates an account and personal workspace while accepting the school invitation. An existing account must sign in and accept using the same email address as the invitation.

Optional invitation email delivery is available through the Resend API. Configure `RESEND_API_KEY` and `EMAIL_FROM` together in the server environment; the API submits the one-time token to the invitee through the email provider after the invitation transaction commits. A provider acceptance means queued for delivery, not proof of inbox arrival. If email is not configured or delivery fails, the API returns the token once to the authorized inviter for manual secure delivery. Provider credentials never belong in the Android app. Email delivery proves control of the mailbox only to the extent that the provider delivers the message; a full account email-verification and password-reset workflow is still outstanding. See `docs/API_CONTRACT.md` for endpoint contracts.

### Configure invitation email delivery

1. Verify a sender domain/address with Resend.
2. Set `RESEND_API_KEY` and `EMAIL_FROM` in the server's secret environment. Set `EMAIL_BRAND_NAME` if desired.
3. Keep the API key on the server. Never add it to Android resources, source code, GitHub client builds, or `.env.example` with a real value.
4. Restart the API and create a test invitation to an address you control. Confirm the provider accepted it and check delivery independently.

The current adapter calls the provider after the invitation transaction commits. It has a bounded request timeout and a manual token fallback, but it does not yet have a durable encrypted outbox or retry worker. If the process terminates between commit and response, an administrator may need to revoke and recreate that invitation. Do not treat this interim email workflow as production-complete.


### Private learning-resource files

Resource attachments are stored outside the public web root under `RESOURCE_STORAGE_DIR` (default `./var/resource-assets`). Ensure this directory is on a persistent private volume, restrict filesystem access to the API service account, include it in encrypted off-server backups, and never expose it through a static web server. The API accepts PDF, DOCX, JPEG and PNG uploads up to 12 MiB and authorizes downloads against the resource's published/current revision. This first adapter uses local disk; production object storage, malware scanning, retention/deletion workflows and device offline-download management remain future work.

### Offline learning-resource manifest and receipts (checkpoint 021)

The API now exposes a paginated, workspace-scoped manifest of published learning-resource revisions, including Markdown bodies and attachment metadata. Clients can acknowledge a resource after storing its content and verifying every attachment SHA-256 digest. Acknowledgements are idempotent per account/device/resource/version and can be listed for the signed-in account. See `docs/API_CONTRACT.md` for the request contract. This is not yet the Android offline download queue: resumable transfers, encrypted local cache, background downloads, deletion tombstones and device UI remain future work.


## Initial VPS access by public IP

For the no-domain initial deployment, follow [`deploy/README-IP-DEPLOYMENT.md`](deploy/README-IP-DEPLOYMENT.md). It uses Nginx as the public HTTPS edge while keeping PostgreSQL and the API bound to loopback. Run the read-only `deploy/preflight-ip.py` check before starting containers. Let’s Encrypt IP-address certificates are short-lived (about six days), so automated renewal and monitoring are mandatory. Never use plaintext HTTP for passwords or tokens.
