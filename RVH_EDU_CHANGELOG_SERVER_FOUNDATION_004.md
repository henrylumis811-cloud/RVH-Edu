# RVH Edu Central — Server Foundation 004

## PostgreSQL-backed CI integration

- Backend CI now provisions an isolated PostgreSQL 17 service container.
- CI applies all SQL migrations to a clean database, then runs the migration command a second time to verify idempotency.
- CI compares the complete ordered `schema_migrations` ledger against every SQL migration file, so newly added migrations are included automatically.
- CI starts the compiled API against PostgreSQL and checks liveness, database readiness, and API identity endpoints.
- The CI database credentials and Root Admin bootstrap secret are disposable test-only values; no VPS credentials or production secrets are used.
- Backend package version advanced to 0.1.5. Android app versions are unchanged.

## Verification boundary

Static regression checks and workflow YAML parsing were completed locally. The PostgreSQL service, SQL execution, and live API smoke test must still run in GitHub Actions; they have not been executed in this local environment. No VPS was accessed or modified.
