# RVH Edu Platform Foundation 009 — School invitations and account onboarding

## Added

- Migration `006_school_invitations.sql` adds school-scoped invitations with normalized email, constrained school roles, unique SHA-256 token digests, seven-day expiry, accepted/revoked/expired states, and a single pending invitation per school/email.
- `POST /api/v1/admin/schools/:id/invitations` lets authorized school managers create an invitation. Only Root Admin or the school owner can invite a school administrator.
- `GET /api/v1/admin/schools/:id/invitations` lists invitation metadata without exposing token digests or raw tokens.
- `DELETE /api/v1/admin/schools/:id/invitations/:invitationId` revokes a pending invitation with a reason.
- `POST /api/v1/invitations/accept` accepts a one-time invitation. New invitees receive an account, scrypt password credential, personal workspace, school membership and authenticated session transactionally.
- Existing accounts must authenticate first and accept only when the authenticated account email matches the invitation email.
- Personal workspace creation is serialized per account to prevent duplicate workspaces during concurrent onboarding.
- Invitation creation, acceptance and revocation write audit events.
- Added source-contract tests and updated API, server and root documentation.

## Security and operational boundaries

- Raw invitation tokens are returned only once to the authorized inviter; only SHA-256 digests are stored.
- Tokens expire after seven days and are single-use.
- No email delivery provider is configured. The inviter must deliver the token through a trusted channel. This is not verified-email ownership.
- A forwarded token cannot be used to take over an existing account: existing accounts must sign in and match the invited email.
- School role authorization is checked again inside database transactions.
- School ownership transfer is not included.

## Verification

Source-contract tests and static syntax checks are included in this checkpoint. Full TypeScript type-checking, PostgreSQL migration execution, API integration tests, Android Gradle builds and physical-device tests must still be run before production use. No live VPS was modified.
