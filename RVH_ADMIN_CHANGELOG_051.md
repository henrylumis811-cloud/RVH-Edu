# RVH Admin / Central API Foundation 075

## Server activity collection
- Record successful authentication events in the central audit trail.
- Record failed authentication attempts with coarse reasons, without storing submitted email addresses, passwords, bearer tokens, or IP addresses.
- Record logout events when a valid session is revoked.
- Attach API request IDs to authentication activity for support correlation.
- Keep all activity in the existing `audit_events` table so the Root Admin overview can show it without a second event store.
- Add contract tests for authentication audit coverage and sensitive-data exclusions.

No new database migration is required. Existing migration 015 remains part of the deployment and adds the global newest-first activity index.
