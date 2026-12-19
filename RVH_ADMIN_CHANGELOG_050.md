# RVH Admin 0.5.0 — Root Admin platform overview and audit activity

## Added
- Root Admin-only platform overview endpoint backed by live PostgreSQL counts.
- Dashboard metrics for total/active/suspended accounts, accounts active in the last 30 days, schools, active memberships, published learning resources, active subscriptions, and audit events in the last 24 hours.
- Root Admin activity screen showing the latest 25 recorded audit events with actor, workspace, event type, and timestamp.
- Global newest-first audit index for efficient platform activity retrieval.
- Android dashboard and activity screen load data from the authenticated central API; no fabricated or client-generated usage numbers are displayed.

## Security
- The overview endpoint independently authenticates the request and verifies an active `root_admin` grant on the server.
- Non-root platform administrators cannot access platform-wide user counts or the global audit feed.
- Activity output excludes credentials, session tokens, and raw audit metadata.

## Scope notes
- Active in the last 30 days means an active account with a non-revoked, unexpired session whose `last_used_at` falls within that period; it is not a daily-active-user metric.
- The feed reports events already written to `audit_events`. It does not claim complete device telemetry or retroactively create missing events.
- Push delivery, a support inbox, billing mutations, app release controls, and full user lifecycle management remain separate workflows and are not represented as working controls in this release.
