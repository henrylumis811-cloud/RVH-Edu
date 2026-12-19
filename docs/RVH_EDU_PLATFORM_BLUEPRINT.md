# RVH Edu Platform Blueprint

**Status:** Target architecture and phased implementation plan  
**Current Android baseline:** RVH Edu 1.7.6 / build 162  
**Principle:** Expand the existing offline-first grading product without destabilising it.

## 1. Product direction

RVH Edu is planned as one education platform serving four main audiences:

- **Learners:** curriculum-aligned notes, revision, exercises, assessments and learning progress.
- **Individual teachers:** personal teaching workspace, yearly teaching notes, lesson preparation, grading and academic records.
- **Schools:** institution workspaces, staff and learner administration, grading, attendance, reporting and school subscriptions.
- **Platform owner:** global account, content, billing, security, support and infrastructure administration.

Parents and approved content contributors may be added as separate roles later. These experiences share a platform but do not share unrestricted access.

## 2. Architectural decisions

### 2.1 Offline-first Android remains authoritative for local work

The existing Android grading application remains functional without an Internet connection. Its SQLite database, academic calculations, backup/restore and mark-entry workflows must not become dependent on a live API.

Cloud synchronisation is additive. It must use an explicit sync queue, stable record identifiers, version/conflict handling and retry-safe operations. A network failure must never discard a teacher's locally saved work.

### 2.2 Start with a modular monolith on the VPS

The first server deployment should be one maintainable backend application with clearly separated modules, backed by PostgreSQL. Do not introduce microservices merely because the product has many features. A modular monolith is simpler to deploy, secure, back up and operate on the current constrained VPS, while preserving boundaries that can later be extracted into separate services.

### 2.3 One central API, multiple clients

The Android application, responsive web experience and any later desktop package use the same versioned API and central identity/permission rules. The desktop package may initially wrap the web experience; it must not become a separate source of academic truth.

The existing native Kotlin/Jetpack Compose Android app is preserved. New web/desktop work should not force a rewrite of the grading app.

### 2.4 Portable infrastructure

The backend must not depend on a particular VPS hostname, local disk path or provider-specific feature. Configuration and secrets are supplied through environment/configuration management. Database migrations are versioned. Uploaded files use a defined storage interface so they can move to object storage later.

A server upgrade should normally mean deploying the same backend and migrating/restoring data, not rewriting business logic or rebuilding the Android app.

## 3. Logical platform modules

The initial backend can deploy as one application, but code and API boundaries should separate these domains:

1. **Identity and sessions** — registration, authentication, device/session management and account recovery.
2. **Organisations and memberships** — schools, individual workspaces, teacher-school memberships, roles and invitations.
3. **Academic records** — learners, enrolments, classes, subjects, academic years, assessments, marks and attendance.
4. **Curriculum and content** — curriculum frameworks, levels, classes, subjects, academic years, terms, topics, resources and content versions.
5. **Teaching workspace** — yearly plans, schemes of work, lesson plans and teacher-owned notes.
6. **Learner learning** — revision notes, exercises, question sets, submissions, answers and progress.
7. **Assessment and reporting** — grading policy, assessment workflows, report generation and analytics.
8. **Billing and entitlements** — plans, subscriptions, invoices/receipts, payment-provider references, renewals, grace periods and feature limits.
9. **Synchronisation** — device registration, change queues, idempotency, conflict handling and sync status.
10. **Audit and platform administration** — security events, administrative actions, content publishing and owner controls.
11. **Notifications and support** — important account, billing, school and content-update messages.

Keep domain rules in services/domain code rather than duplicating them in Android, web screens or controllers.

## 4. Account, school and billing model

RVH Edu must support both:

- **Individual subscriptions:** a teacher or learner can register and pay independently, subject to the selected plan.
- **Institutional subscriptions:** a school purchases a plan and grants access to its authorised staff and learners according to seats, roles and plan limits.

An individual teacher may also belong to multiple schools. A school membership grants access only to that school's authorised workspace; it does not transfer ownership of the teacher's personal workspace or another school's records.

A subscription is not an identity and must not be used as the sole permission check. The server evaluates the authenticated account, workspace membership, role, subscription status and requested feature/resource on every protected operation.

Payment activation must be based on a verified provider/server transaction, never a client-side success flag. Payment references must be idempotent so a repeated callback cannot activate duplicate entitlements.

When offline, the app may use a bounded, signed cache of previously verified entitlements. Grace-period behaviour and what remains available after expiry must be explicit. Academic records must remain exportable and must not be deleted because a subscription expires.

## 5. School and learner data isolation

Every school-owned record must be scoped to a stable school/organisation identity. API authorization must derive the permitted school scope from the authenticated session and membership, not trust a school ID supplied by the client.

Database constraints, repository/service checks and automated cross-school tests should reinforce one another. School A must not be able to read, change, export or infer School B's private records by changing an identifier in an API request.

A learner's person identity remains distinct from school enrolment. Transfers are explicit and reviewable; historical marks and attendance remain attached to the original school and enrolment. Never merge learners by name alone.

## 6. Curriculum and content model

The first curriculum target is Uganda, with the architecture configurable for additional curricula and countries. The platform should be able to represent:

- curriculum framework and jurisdiction;
- education level and class/year (initial coverage planned from P1 through S6);
- subject and optional subject combination;
- academic year and term;
- topic and subtopic;
- resource type: teacher notes, learner notes, scheme of work, lesson plan, exercise, question set, marking guide, answer/explanation or assessment;
- author/editor, review status, publication status and content version.

Teacher resources and learner resources are distinct content audiences, even when linked to the same curriculum topic. Content should have drafts, review, publication, revision history and withdrawal/correction support. Do not silently overwrite a resource already downloaded by learners; publish a new version and communicate the update.

Content access is controlled by role, licence/entitlement and publication state. Downloaded resources may be cached for offline use within the applicable licence rules.

## 7. Security and resistance to modified clients

An Android APK cannot be made impossible to reverse-engineer. The security model must make client modification insufficient to gain protected access.

- The server is authoritative for account roles, school membership, subscription status and paid feature access.
- All protected API operations enforce authentication, authorization, tenant scope and entitlement checks server-side.
- Payment confirmation is verified server-to-server where supported.
- Use TLS, short-lived access tokens, refresh-token rotation/revocation, rate limits and audit events.
- Store secrets and signing keys outside source control; rotate credentials and restrict owner/admin operations.
- Use release signing, R8/ProGuard obfuscation and integrity signals as defence-in-depth, not as the licensing authority.
- Keep Root Admin authority separate from ordinary school administrators and protect sensitive owner actions with stronger authentication and audit logging.
- Never embed server master keys, payment secrets or privileged API credentials in an APK.

### Dedicated RVH Admin Android app

The platform owner and delegated platform administrators use a separate RVH Admin Android application rather than a hidden owner menu inside the everyday teacher app. It is a privileged client of the same central API, not a second authority or a direct database client.

- The Root Admin can appoint and revoke delegated platform administrators; no sub-admin can grant or revoke global roles.
- Delegated roles are least-privilege (for example billing, content, support or infrastructure) and every operation is re-authorized by the API.
- School administrators remain inside their own school workspace and do not receive global platform controls.
- The app may present schools, accounts, billing, content publishing, service health, backups and audit activity as capabilities are implemented; unavailable server capabilities must not be represented as working controls.
- Use stronger re-authentication for sensitive actions, protected admin sessions, device/session revocation, biometric unlock as a local convenience, and immutable audit records for privileged changes.
- The existing PIN Recovery Admin app remains a separate recovery utility; it is not the full RVH Admin app.
- Provide a secure browser-based owner console as a second access path, so owner administration is not dependent on one phone.

The admin app must not be released as a functional management client until identity, secure sessions, Root Admin provisioning and server-side authorization are implemented and tested.

## 8. Performance and device constraints

Performance is a release requirement, including on entry-level Android devices.

- Keep Android grading and local reports responsive without waiting for network calls.
- Load only the active role/workspace and requested screen data.
- Paginate large lists and content libraries; use indexed search and bounded queries.
- Download documents and synchronise changes in background work with progress and retry handling.
- Cache approved content and thumbnails; avoid loading whole libraries into memory.
- Avoid unbounded observers, repeated polling, unnecessary recomposition and long work on the main thread.
- Measure cold launch, navigation, search, scrolling, memory, battery and sync on representative low-end devices.
- Use performance regression checks before major releases.

Initial engineering targets (to be validated on real devices): cached screen transitions around 200 ms where practical; common local searches under 300 ms on representative datasets; cold launch under 2.5 seconds on supported reference devices; smooth 60 FPS scrolling where hardware supports it. These are targets, not guarantees for every device.

## 9. Data protection, backups and server migration

- Keep database migrations explicit, ordered and tested against copies of real prior-version data.
- Take encrypted database and file backups outside the VPS; local VPS snapshots alone are insufficient.
- Define retention and recovery-point/recovery-time objectives before production onboarding.
- Test restores, not just backup creation.
- Maintain audit records for privileged changes and billing events.
- Keep staging and production separated.
- Monitor uptime, API errors, database health, storage, memory, backup completion and certificate expiry.

The current VPS is a development/controlled pilot host until capacity is measured. Do not promise a school count based only on the nominal VPS size. Measure real workload and upgrade before the server becomes a bottleneck.

## 10. Phased implementation

### Phase A — Stabilise the existing Android baseline

Preserve grading, attendance, reporting and backup/restore. Establish repeatable CI, database migration tests, release signing discipline and performance baselines. No cloud dependency is introduced into existing teacher workflows.

### Phase B — Backend foundation

Create the backend repository/module, API contract, PostgreSQL schema, migrations, authentication, school/workspace isolation, audit logging, backup and deployment automation. Use test data first; do not migrate live school records until restore and isolation tests pass.

### Phase C — Accounts, memberships and sync

Add individual accounts, school invitations/memberships, device sessions and offline-to-cloud sync. Begin with a small controlled pilot and conflict-safe sync of a clearly defined subset of academic records.

### Phase D — Billing and entitlements

Integrate a payment provider only after account and workspace identity are stable. Add individual and school plans, server-verified payment events, renewals, grace periods, receipts and auditable entitlements.

### Phase E — Teacher content library

Introduce curriculum metadata, content authoring/review/publishing and teacher resources. Start with a verified Primary content release, while the data model supports P1–S6 and other curricula.

### Phase F — Learner revision experience

Add learner accounts/access, revision resources, exercises, progress and offline downloads with appropriate safeguards for learner accounts and age-sensitive data.

### Phase G — Web and desktop administration

Deliver responsive browser interfaces for school administration and the owner console. Package the web experience for desktop only where it adds practical value; retain one backend and permission model.

### Phase H — Scale and optimisation

Load-test with representative schools, tune database/indexes and background jobs, then move to larger or separated infrastructure when measured demand justifies it.

## 11. Non-negotiable change rules

1. Do not replace the working offline grading app with a cloud-dependent rewrite.
2. Do not add a new platform feature by placing all its logic in `MainActivity` or one oversized screen.
3. Do not implement client-only billing or permission checks.
4. Do not expose school records across tenant boundaries.
5. Do not publish unreviewed educational content as authoritative curriculum material.
6. Do not claim build/device verification unless CI or the relevant device test actually passed.
7. Every source handoff must preserve the Android project files at the ZIP root and include a concise changelog and validation report.

## 12. First backend scaffold checkpoint

The `server/` directory is the first independent RVH Central backend workspace. It uses Node.js 22+, TypeScript, Fastify 5 and PostgreSQL, deployed initially as a modular monolith. It currently provides configuration validation, request hardening, rate limiting, liveness/readiness endpoints, a bounded PostgreSQL pool, a versioned migration runner and the first platform schema. It is deliberately not wired into the Android app.

The first schema covers accounts, personal/school workspaces, memberships, subscription plans and subscription records, idempotent payment event references, audit events, curriculum frameworks/levels/subjects/topics, learning resources and immutable resource versions. This is a schema foundation only: authentication, server-side tenant enforcement, verified payment processing and sync APIs remain mandatory before production use. See `server/README.md` and `RVH_EDU_CHANGELOG_SERVER_FOUNDATION_001.md`.
