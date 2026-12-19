# RVH Edu Platform Foundation 010

## RVH Admin school invitation management

- Connected the Admin app Schools workspace to the invitation-list API.
- Added invitation creation with email, supported school role and required reason.
- Added one-time token display and clipboard copy for secure manual delivery.
- Added pending-invitation revocation and automatic list refresh.
- Added invitation status and expiry display.
- Updated Admin app version to 0.2.0 (versionCode 2).

## Security and delivery notes

- All requests continue to require HTTPS and a server-issued bearer session.
- Server-side authorization remains authoritative; UI role choices do not grant privileges.
- Raw invitation tokens are shown only in the creation response and copied only on explicit user action.
- Email delivery is not implemented: no provider or sender identity has been selected/configured. The UI explicitly instructs authorized users to deliver tokens through a trusted channel.

## Verification

- Static source-contract checks are recorded in the accompanying checkpoint verification.
- Full Android Gradle compilation, emulator/device installation, PostgreSQL migration execution and API integration tests remain outstanding in this environment.
