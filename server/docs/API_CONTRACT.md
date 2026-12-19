# RVH Edu Central API contract — initial boundary

Base path: `/api/v1`

## Public operational endpoints

| Method | Path | Purpose |
|---|---|---|
| GET | `/health/live` | Process liveness |
| GET | `/health/ready` | Dependency readiness |
| GET | `/api/v1` | API identity and version |

## Rules for future API modules

- JSON request and response bodies; UTC timestamps in ISO 8601.
- Stable UUID identifiers; never use display names as identity keys.
- Version public endpoints under `/api/v1`.
- Use cursor pagination for large collections.
- Require idempotency keys for retryable create/payment/sync operations.
- Return generic error messages for unexpected server errors and include a request ID for support.
- Enforce identity, role, workspace membership, workspace status and subscription entitlement server-side for every protected request.
- A caller must not select another tenant merely by changing a workspace ID in the URL or body.
- Never return secrets, password hashes, payment credentials or internal stack traces.

## Platform administration boundary

Global platform administration is separate from school workspace membership. The `root_admin` grant is unique while active and is created only by the one-time bootstrap flow. Delegated roles are `platform_admin`, `billing_admin`, `content_admin`, `support_admin`, and `infrastructure_admin`; the owner-management API cannot grant or revoke `root_admin`. School administrators remain workspace-scoped and do not gain global privileges from school roles.

### Root Admin delegated-role management

All endpoints below require an authenticated bearer session belonging to the currently active Root Admin. Each mutation re-checks that role inside its database transaction.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/admin/platform-admins` | List active delegated platform grants |
| POST | `/api/v1/admin/platform-admins` | Grant an allowed platform role to an existing active account |
| DELETE | `/api/v1/admin/platform-admins/:id` | Revoke a delegated grant by grant ID |

Grant body:
```json
{
  "email": "staff@example.com",
  "role": "content_admin",
  "reason": "Assigned to review and publish curriculum resources"
}
```

Revocation body:
```json
{
  "reason": "Role assignment is no longer required"
}
```

The target must already have an active account. Role grants are unique while active. Every grant and revocation records the Root Admin actor, target, role, reason and grant ID in the audit log. A database trigger additionally prevents non-root actors from granting or revoking delegated roles, prevents deletion or mutation of the Root Admin grant, and makes delegated grant identity/details immutable. These controls are not a substitute for full runtime security testing.


## Identity and owner bootstrap (foundation stage)

### One-time Root Admin provisioning

`POST /api/v1/auth/root/provision`

Required header: `x-rvh-bootstrap-secret` (the server-only `ROOT_BOOTSTRAP_SECRET`).

Body:
```json
{
  "displayName": "Account owner",
  "email": "owner@example.com",
  "password": "a-long-unique-password"
}
```

The endpoint is intended for a single controlled setup operation. It creates the first active account, stores a scrypt password hash and salt, grants the unique `root_admin` platform role, writes an audit event, and returns a one-time opaque session token. The endpoint refuses a second active Root Admin. It also creates the owner's personal workspace and owner membership in the same transaction. The bootstrap secret must be generated randomly, stored only in the server environment, and removed/rotated after successful provisioning. Never put it in the Android app, source repository, or a browser client.

### Login and session operations

- `POST /api/v1/auth/login` accepts email, password and optional device label. It returns an opaque bearer token and expiry.
- `GET /api/v1/auth/me` requires `Authorization: Bearer <token>` and returns the account plus active platform roles.
- `GET /api/v1/auth/workspaces` returns only the authenticated account's active personal and school workspace memberships; school registry metadata is included only for school workspaces.
- `POST /api/v1/auth/logout` revokes the presented session.
- `GET /api/v1/auth/sessions` lists the authenticated account's active sessions; the current session is identified in the response.
- `DELETE /api/v1/auth/sessions/:id` revokes a session only when it belongs to the authenticated account. Revoking the current session ends access after the response.
- `POST /api/v1/auth/sessions/revoke-others` revokes all other active sessions while retaining the current session.
- `POST /api/v1/auth/password/change` requires the current password and a new password. It updates the scrypt credential, revokes all other sessions, and keeps the current session active.
- Session tokens are random, stored server-side only as SHA-256 digests, and expire according to `SESSION_TTL_HOURS` (12 hours by default; maximum 7 days).
- Passwords must be 12–128 characters. Failed logins trigger a temporary 15-minute lock after 10 failed attempts; login and initial provisioning also have route-level rate limits.
- Clients cannot submit or assign platform roles. All administrative operations must independently check active server-side roles and permissions.

This stage does not yet include password reset, email/phone verification, multi-factor authentication, refresh tokens, or a complete operational admin application. Delegated-role APIs and database governance triggers are implemented in the source but still require runtime integration testing against PostgreSQL before production use. The bootstrap secret is an initial provisioning mechanism, not a substitute for ongoing owner account recovery controls.

## School registry and membership management

- `GET /api/v1/admin/schools` lists school workspaces and registry metadata. Requires an active `root_admin` or `platform_admin` grant.
- `POST /api/v1/admin/schools` creates a school workspace and profile in one transaction. Requires Root Admin. Required fields: `name`, `schoolCode`, `schoolType`. Optional fields include `countryCode` (defaults to `UG`), district, subcounty, address, phone, contact email, and `ownerEmail`.
- If `ownerEmail` is supplied, it must identify an existing active account; that account is added as the school's `owner` membership in the same transaction. This endpoint does not create user accounts or send invitations.
- `GET /api/v1/admin/schools/:id` returns a school profile and its memberships. Requires Root Admin.
- `GET /api/v1/admin/schools/:id/members` lists memberships for Root Admin, school owner, or school administrator.
- `POST /api/v1/admin/schools/:id/members` adds an existing active RVH account by email. Body requires `email`, `role` (`school_admin`, `teacher`, `learner`, `content_editor`, or `viewer`), and a `reason`. Root Admin and school owners may appoint school administrators; school administrators may add only non-administrator roles.
- `DELETE /api/v1/admin/schools/:id/members/:accountId` revokes an active membership and requires a reason. The owner membership cannot be removed through this endpoint; ownership transfer must be implemented separately. Only Root Admin or the school owner can remove a school administrator.
- All membership changes are scoped to an active school workspace and create audit events. Re-adding a previously revoked member reactivates the existing membership row rather than creating a duplicate.

These are membership-management APIs for existing accounts. The invitation workflow is described below. School ownership transfer and runtime integration tests remain future work.

### School invitations and account onboarding

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/admin/schools/:id/invitations` | List the latest 100 invitations for a school; requires Root Admin, school owner or school administrator |
| POST | `/api/v1/admin/schools/:id/invitations` | Create a seven-day invitation; requires school membership-management permission |
| DELETE | `/api/v1/admin/schools/:id/invitations/:invitationId` | Revoke a pending invitation; requires a reason |
| POST | `/api/v1/invitations/accept` | Accept an invitation and join the school |

Create-invitation body:
```json
{
  "email": "teacher@example.com",
  "role": "teacher",
  "reason": "Joining the school teaching staff"
}
```

The invitation token is random and one-time; only its SHA-256 digest is stored in PostgreSQL. If server email delivery is configured and the provider accepts the request, the raw token is not returned to the Admin app. Otherwise, the token is returned once to the authorized inviter for secure manual delivery. Treat it like a password and do not place it in logs, public URLs, screenshots or shared group chats. Invitations expire after seven days, can be revoked, and can be accepted only once. One pending invitation per school/email is allowed.

New-account acceptance body:
```json
{
  "token": "one-time-invitation-token",
  "displayName": "Teacher Name",
  "password": "a-long-unique-password"
}
```

A new invitee receives an active account, a scrypt password credential, a personal workspace with owner membership, the invited school membership and an authenticated session in one database transaction. An existing account must first sign in and then accept with only its invitation token; the signed-in account email must match the invited email. This prevents a forwarded invitation token from being used to attach someone else's existing account. Acceptance, creation and revocation are audited. School administrator invitations can only be created or revoked by Root Admin or the school owner; ordinary school administrators cannot invite school administrators.

Email delivery is an optional provider submission, not account email verification. Durable delivery retries, a resend workflow, school ownership transfer and live PostgreSQL integration tests remain outstanding.


### Invitation email delivery (checkpoint 011)

`POST /api/v1/admin/schools/:id/invitations` continues to create the invitation transactionally. When `RESEND_API_KEY` and `EMAIL_FROM` are configured on the server, the API submits a transactional email after commit and returns `delivery: "email_queued"` without returning the raw token to the Admin app. A successful provider response means accepted for delivery, not guaranteed inbox arrival. If email is not configured or the provider call fails, the response includes the token once and reports either `manual_secure_delivery_required` or `email_failed_manual_fallback`. Configure both environment values together; never put the provider key in an Android build. The sender address/domain must be verified with the email provider.


### Invitation deep links and Android acceptance (checkpoint 012)

Invitation emails now include an `rvhedu://invite?token=...` link and retain the one-time token as a fallback. The main RVH Edu Android app declares the `rvhedu://invite` deep link and opens a registration screen for new invitees. The screen requires an HTTPS Central API URL, invitation token, display name, and matching password entries of at least 12 characters. It calls `POST /api/v1/invitations/accept`; expiry, one-time use, account conflicts and school membership are still enforced by the server. The returned session token is encrypted using AES-GCM with a non-exportable Android Keystore key. Existing RVH accounts must sign in before accepting; central sign-in integration in the main app is not included in this milestone.

## Workspace academic foundation (015)

Authenticated workspace members can list classes and learners with:
- `GET /api/v1/workspaces/:workspaceId/academic/classes`
- `GET /api/v1/workspaces/:workspaceId/academic/learners`

Workspace owners, school administrators and teachers can create them with POST to the same paths. The API checks active membership for every request. Learner creation accepts `admissionNumber`, `givenName`, `familyName`, and optional `otherNames`, `sex`, and ISO date `dateOfBirth`. Class creation accepts `name`, `levelCode`, `academicYear`, and optional `stream`.

All records are tenant-scoped. The database uses composite foreign keys to prevent cross-workspace class/learner/assessment/mark references. Assessment and mark write APIs and client sync are future work.

## Assessment, enrolment and retry-safe marks (016)

All endpoints below require a bearer session and active membership in the path workspace. Writes are limited to workspace owners, school administrators and teachers.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/workspaces/:workspaceId/academic/classes/:classId/enrollments` | Enrol an active learner in an active class for that class's academic year |
| GET | `/api/v1/workspaces/:workspaceId/academic/assessments` | List workspace assessment sessions |
| POST | `/api/v1/workspaces/:workspaceId/academic/assessments` | Create an assessment session for a class and matching academic year |
| GET | `/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/subjects` | List assessment subject definitions |
| POST | `/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/subjects` | Add a subject to a draft assessment, including its maximum score |
| POST | `/api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/marks` | Submit a learner's subject marks as one retry-safe operation |

An assessment requires `classId`, `title`, and `academicYear`; `term` and `assessmentType` are optional. A subject requires `subjectCode`, `subjectName`, and `maxScore` (greater than zero and at most 100). A marks submission requires a client-generated UUID `operationKey`, a `learnerId`, and a `marks` array. Each mark contains a `subjectCode`, optional nullable `score`, and optional `absent` flag. The learner must have an active enrolment in the assessment's class/year; every subject must be defined for that assessment; and a score cannot exceed that subject's maximum.

The server hashes the canonical request payload and stores the result under `(workspace_id, operation_key)`. Repeating the same key and payload returns the prior result without reapplying the operation. Reusing the key with a different payload returns HTTP 409. Mark writes, the idempotency record and the audit event commit in one transaction. This is an API-level retry foundation, not yet a complete offline sync engine: there is no device outbox, change cursor, conflict-resolution UI, or Android upload integration yet.

Migration 007's trailing-comma syntax defect was corrected before adding migration 008. PostgreSQL execution and live API/database integration tests remain outstanding.

## Assessment class results (017)

- `GET /api/v1/workspaces/:workspaceId/academic/assessments/:assessmentId/results` returns the assessment identity, its subject definitions and every active learner enrolled in the assessment class for that academic year.
- Each learner result includes subject rows, entered/absent/scored/missing counts, completeness, obtained total, maximum total, percentage and position where eligible.
- A subject is counted as entered only when it has a numeric score or is explicitly marked absent. A row with neither is treated as missing. Learners with incomplete subject records remain in the report, but do not receive a class position until all defined subjects have a score or an explicit absence.
- Position uses competition ranking: equal percentages share a position and the next position is skipped (for example 1, 1, 3). The API returns `division: null` because workspace grading-scale configuration and division mapping are not yet implemented; it does not invent a division.
- If no subjects have been defined yet, enrolled learners still appear with zero possible total and no position.
- The endpoint is read-only and requires active workspace membership. It does not expose learners from another workspace.

This is a first server-side results contract, not yet the complete school report suite. Term aggregates, cross-assessment class analytics, downloadable mark sheets and the Android results integration remain future work. SQL execution against PostgreSQL is still required before production deployment.


### Workspace grading and term reports

- `GET /api/v1/workspaces/:workspaceId/academic/grading-scale` returns the workspace's configured percentage bands.
- `PUT /api/v1/workspaces/:workspaceId/academic/grading-scale` replaces the bands atomically. Band codes must be unique and percentage ranges must not overlap. Gaps are allowed; a percentage outside configured bands has no division label.
- `GET /api/v1/workspaces/:workspaceId/academic/reports/term?classId=:uuid&academicYear=:year&term=:term` returns the term's assessment list, subject score coverage/averages, and learner averages across fully completed assessments. A learner receives a term position only when every assessment in the selected term has complete subject marks.

Grading bands are workspace-configurable. The API does not hard-code a national grading scheme. These reporting contracts are not yet wired into the Android app.

## Curriculum and learning resources (019)

Authenticated accounts can read active curriculum frameworks and their level/subject/topic hierarchy:

- `GET /api/v1/curriculum/frameworks`
- `GET /api/v1/curriculum/frameworks/:frameworkId/structure`

The initial Uganda scaffold contains P1–P7, S1–S4 and S5–S6 structural levels. It deliberately does not invent subject or topic lists; those must be imported from verified curriculum materials and linked to the correct curriculum revision.

Workspace members can list and read resources using `GET /api/v1/workspaces/:workspaceId/learning-resources` and `GET /api/v1/workspaces/:workspaceId/learning-resources/:resourceId`. Listing supports level, subject, topic, resource type, audience and title filters. Resource types include teacher notes, learner notes, schemes of work, lesson plans, exercises, question sets, marking guides, answer explanations and assessments. Learners and read-only viewers see learner/both-audience content; editors can access drafts according to their workspace role.

Workspace owners, school administrators, teachers and content editors can create resources with `POST /api/v1/workspaces/:workspaceId/learning-resources`. Content is stored as Markdown in a numbered version record. A new revision is created with `POST .../:resourceId/versions`; it becomes a draft. The last published revision remains visible to learners while a new revision is prepared. Publishing uses `POST .../:resourceId/publish` and is limited to owners, school administrators and content editors. Each create, revision and publish operation writes an audit event transactionally.

Members can bookmark a published resource with `PUT .../:resourceId/bookmark` and remove the bookmark with `DELETE .../:resourceId/bookmark`. Bookmark ownership and resource tenancy are enforced by a composite database foreign key.

File storage/upload, PDF and DOCX rendering, offline download management, global platform-content review, and Android integration are not included yet. Migration 010 and live PostgreSQL behavior still require execution and integration testing.


## Learning-resource attachments (checkpoint 020)

- `POST /api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets` accepts a raw binary request body with one of the supported document/image/text media types and an `x-file-name` header. The body is limited to 12 MiB. The current resource revision is locked while metadata is attached; the file is stored under a random opaque key in the server's private resource storage directory. The response includes metadata, not a filesystem path.
- `GET /api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId` serves only the current draft revision to resource editors or the published revision to ordinary readers. Learner access remains subject to the resource audience. Responses are private and non-cacheable.
- Supported types: PDF, DOCX, JPEG and PNG. The server checks basic file signatures for PDF, DOCX, JPEG and PNG, stores SHA-256 and verifies it again on download. This is a bounded local-filesystem storage adapter, not yet object storage, virus scanning, CDN delivery or an offline-device download manager.

## Offline learning-resource delivery (021)

All endpoints require a bearer session and active membership in the path workspace.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/workspaces/:workspaceId/offline-manifest?cursor=:cursor&limit=:limit` | Return a page of published resource versions, Markdown bodies and private attachment metadata for offline caching |
| POST | `/api/v1/workspaces/:workspaceId/offline-downloads/ack` | Acknowledge a locally stored resource version after verifying every attachment digest |
| GET | `/api/v1/workspaces/:workspaceId/offline-downloads?deviceId=:uuid` | List this account's acknowledged offline resource versions, optionally for one device |

The manifest is workspace-scoped, contains published revisions only, and applies the same teacher/learner audience restrictions as ordinary resource reads. `limit` defaults to 20 and is capped at 25. Pagination uses an opaque cursor containing the exact PostgreSQL timestamp precision and resource UUID, avoiding skipped or repeated rows when timestamps are equal or have sub-millisecond precision. The cursor is an incremental listing cursor, not a deletion/tombstone feed; withdrawn resources and removed attachments still need a later explicit invalidation contract before a complete sync engine is claimed.

After downloading the resource body and all listed attachments, the client submits `deviceId`, `resourceId`, `version`, and an `assets` array of `{ assetId, sha256 }`. The server compares the submitted set and hashes with the assets attached to that exact published version. A mismatch or a version that is no longer published returns HTTP 409. Successful acknowledgements are idempotent per workspace, account, device, resource and version and are audited. Download history is visible only to the authenticated account in that workspace.

This is the server-side manifest and receipt foundation only. It does not yet implement an Android download queue, resumable HTTP range downloads, encrypted local cache, background scheduling, deletion tombstones, conflict resolution or device UI. Migration 012 and live PostgreSQL/API integration tests must be run before deployment.
