# RVH Edu Platform Foundation 014 — Central account experience

## Main Android app
- Added an RVH Central account entry in Settings.
- Added HTTPS-only sign-in using the existing `/api/v1/auth/login` contract.
- Stores the bearer session encrypted with AES-GCM using a non-exportable Android Keystore key.
- Loads the authenticated account identity from `/api/v1/auth/me` and personal/school workspace memberships from `/api/v1/auth/workspaces`.
- Displays personal and school workspaces with membership roles and available school metadata.
- Added server logout integration; signing out clears the encrypted local session but leaves offline grading data untouched.
- Workspace selection is currently a local UI selection only. It does not yet scope local academic records, upload data, or switch the offline gradebook's school context. Those safeguards must be implemented before shared school records are enabled.
- Main Android app version advanced to 1.7.8 (versionCode 164).

## Security and compatibility notes
- API base URL must use HTTPS.
- No account password or bearer token is stored in plaintext preferences.
- Session encryption uses Android Keystore AES-GCM; API bearer token remains server-authorized and can expire or be revoked.
- Existing offline grading database and workflows are not migrated or uploaded by this feature.

## Verification
- Source-level checks and Kotlin parser diagnostics are performed for this checkpoint.
- Android Gradle compilation, physical-device testing, API integration against a running server, PostgreSQL tests, and live email delivery remain unverified unless separately reported.
- No live VPS was modified.
