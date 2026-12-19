# RVH Edu Platform Foundation 011

## Transactional invitation email delivery

- Added an optional Resend-backed transactional email adapter using Node.js 22's built-in `fetch`; no new runtime dependency was introduced.
- Added server-only `RESEND_API_KEY`, `EMAIL_FROM`, and `EMAIL_BRAND_NAME` configuration. The API key and sender address must be configured together. Empty example values remain valid as an unconfigured state.
- School invitation creation now commits the invitation and audit record before attempting email delivery.
- When the provider accepts the request, the API reports `email_queued` and does not return the raw invitation token to the Admin app.
- When email is not configured or delivery fails, the API returns the token once to the authorized inviter and reports the appropriate manual fallback state.
- Email content escapes school name, role, brand and token; subject text strips CR/LF to prevent header injection. Provider response bodies are not logged.
- Updated RVH Admin to distinguish provider-queued delivery from manual token delivery and failure fallback.
- Added API and server setup documentation plus source-level tests for HTML escaping.

## Verification

- TypeScript transpilation: 21 files, zero syntax diagnostics.
- Email integration source-contract checks: 14/14 passed.
- ZIP integrity and archive contents checked for this checkpoint.
- Full TypeScript type-check, Node test suite, live Resend delivery, PostgreSQL integration, Android Gradle build and device test were not run in this environment.
- No production email credentials were supplied; email delivery is implemented but not configured or live-tested.
- No live VPS or database was changed.

## Remaining work

- Configure a verified sender domain and Resend API key in the server environment.
- Add durable encrypted email outbox/retry handling so a process interruption after invitation commit cannot strand a pending invitation.
- Implement verified account email ownership and password reset as separate account-security workflows.
- Complete invitation acceptance UI in the regular RVH Edu Android app.
