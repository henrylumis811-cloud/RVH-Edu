# RVH Edu platform foundation — checkpoint 006

## Dedicated RVH Admin Android application shell

- Added a separate `:admin-app` Android application module with package `com.henrylumis.rvhedu.admin`; the offline grading app and PIN Recovery Admin app remain separate and unchanged.
- Added HTTPS-only central API configuration and sign-in using the existing `/api/v1/auth/login` endpoint.
- After sign-in, the app loads `/api/v1/auth/me` and builds navigation only from server-issued active platform roles. Root-only administrator governance is not shown to delegated roles.
- Added sign-out through the server logout endpoint.
- Session token is stored encrypted with an AES-GCM key held in Android Keystore; Android backup is disabled for this app.
- Added dashboard/workspace shell for Overview, Schools, Billing, Content, Support, Infrastructure and Administrators. Workspaces are explicitly marked as not yet connected to operational APIs; the app does not pretend placeholder screens perform management actions.
- Updated Android CI to assemble and verify the separate RVH Admin APK with the configured persistent signing identity.

## Security and scope notes

- The server remains the authority for authentication and roles. Hiding navigation is only presentation; future management endpoints must independently enforce permissions.
- This initial shell has no MFA, password reset, account invitation UI, school-scoped admin API, or live operational dashboard data.
- The current central API only exposes health, identity/session and Root Admin delegated-role governance endpoints. The other workspaces are placeholders until their APIs are implemented.

## Verification limitations

- This environment has no Gradle executable or Gradle wrapper script, so Android compilation, unit tests, APK assembly, device installation and signing verification were not run here.
- No backend dependencies or PostgreSQL service were available for runtime integration tests or migration execution.
- CI workflow was updated, but has not run in this workspace. Do not treat this checkpoint as production-ready.
