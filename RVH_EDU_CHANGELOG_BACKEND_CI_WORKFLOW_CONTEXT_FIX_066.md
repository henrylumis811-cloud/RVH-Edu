# RVH Edu Foundation 066 — Backend CI workflow context fix

## Problem
Backend CI run #4 was rejected before a job was created (0 seconds, empty Jobs section). The workflow referenced `runner.temp` from the job-level `env` block. GitHub Actions does not expose the `runner` context at that workflow location.

## Fix
- Changed `RESOURCE_STORAGE_DIR` to use `${{ github.workspace }}/.ci-resource-assets`, which is available in the job-level environment.
- Added a workflow-context regression check and wired it into Backend CI before dependency installation.
- Preserved PostgreSQL migration, idempotency, migration-history, and API smoke-test steps.
- No Android app versions, signing configuration, database schema, or production server data were changed.

## Verification
- Workflow-context regression checker: 5/5.
- Workflow YAML parse: verified with the GitHub Actions `on` key accounted for (PyYAML YAML 1.1 parser treats `on` as a boolean key).
- ZIP integrity and root layout: verified.
- GitHub Actions execution is still required to confirm the workflow is accepted and PostgreSQL/API steps run.
