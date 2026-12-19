# RVH Admin 0.4.0 — School registration and dashboard foundation

## Added
- Root Admin-only Register School action in the Schools workspace.
- School registration form connected to `POST /api/v1/admin/schools`.
- Client-side validation for school code, optional E.164 phone, and optional contact email; server remains authoritative.
- Live registered-school count on Overview and Schools screens, sourced from `GET /api/v1/admin/schools`.
- Successful registrations appear immediately in the registry without leaving the app.

## Security
- The Android UI only exposes registration to an account whose server-loaded roles include `root_admin`.
- The server independently enforces the Root Admin requirement. UI visibility is not treated as an authorization boundary.
- No owner account is silently created. School staff/administrator onboarding remains an explicit invitation workflow.

## Not included in this release
- Platform-wide user counts and activity analytics (requires server-side event instrumentation and analytics endpoints).
- Push notification delivery, inbound support inbox, billing controls, and app release management.
- No placeholder or fabricated user/activity statistics are displayed.
