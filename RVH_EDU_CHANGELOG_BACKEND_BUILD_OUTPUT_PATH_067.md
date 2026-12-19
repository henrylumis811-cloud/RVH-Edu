# RVH Edu Backend Build Output Path Fix — Checkpoint 067

## Problem

Backend CI successfully installed dependencies, typechecked, tested, built, and applied PostgreSQL migrations, but the API smoke-test failed at `npm start` because Node attempted to load `server/dist/server.js`, which did not exist.

The TypeScript configuration uses `rootDir: "."` and includes both `src/**/*.ts` and `test/**/*.ts`. Consequently, TypeScript preserves the `src/` directory in emitted output: the API entry point is `dist/src/server.js`, and the compiled migration runner is `dist/src/db/migrate.js`.

## Changes

- Updated `server/package.json` start script to `node dist/src/server.js`.
- Updated `db:migrate:dist` to `node dist/src/db/migrate.js`.
- Updated the production Docker command to run the compiled migration runner and API from their actual emitted paths.
- Strengthened `tools/check_server_deployment_foundation.py` to assert that the package scripts and Docker runtime paths agree with the TypeScript output layout.
- Bumped the backend package version from 0.1.5 to 0.1.6. Android app versions remain unchanged.

## Verification

Run the deployment foundation checker and the other backend static regression checks locally. The real PostgreSQL-backed CI workflow must still confirm the compiled API starts and its live/readiness endpoints respond.
