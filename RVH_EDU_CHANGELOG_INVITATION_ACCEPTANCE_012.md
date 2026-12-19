# RVH Edu Platform Foundation 012 — In-app invitation acceptance

## Main RVH Edu Android app
- Added `InvitationAcceptanceActivity` for school invitation links using `rvhedu://invite?token=...`.
- Added a registration screen for invitees without an existing RVH account: HTTPS API URL, invitation token, display name, password and confirmation.
- The client calls `POST /api/v1/invitations/accept`; server validation remains authoritative for expiry, one-time use, email/account conflicts and school status.
- The returned session token is encrypted using an AES-GCM key held by Android Keystore. The API base URL is stored separately.
- Existing local grading functionality is unchanged and remains available offline.
- Main app version advanced from 1.7.6 (162) to 1.7.7 (163).

## Invitation email
- Added an `rvhedu://invite` deep link to invitation emails, while retaining the one-time token as a manual fallback.
- Added a URL-encoding helper and tests for safe token handling.

## Limitations
- The API base URL must be entered by the invitee and must use HTTPS.
- Existing RVH accounts must sign in before accepting; central sign-in integration in the main app is not part of this milestone.
- Android Gradle compilation and device testing must still be completed in CI/on a device.
- Email delivery requires the server's Resend credentials and verified sender configuration.
