# RVH Edu Platform Foundation 070 — IP deployment environment template packaging

## Fix

The Backend CI deployment foundation check expected `server/.env.example`, but the checkpoint ZIP packaging process omits hidden `.env*` files. That meant the template existed in the working tree but was absent from the ZIP uploaded to GitHub, causing CI to fail with `FileNotFoundError`.

The canonical, non-hidden template is now `server/deploy/env.example`. The deployment guide and VPS preflight instructions copy this file to the private `server/.env` file. The regression checker reads the canonical tracked template. The hidden `.env.example` working copy is retained for compatibility but is not required for packaging.

## Safety

- The template contains placeholders only, not live credentials.
- The real `server/.env` remains ignored and must never be committed.
- No VPS commands were run and no server state was changed.

## Validation

- Deployment foundation regression checker.
- IP deployment checker.
- VPS inventory checker.
- ZIP integrity and root structure.
