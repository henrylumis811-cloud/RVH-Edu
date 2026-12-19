# RVH Edu Platform Foundation 062

## Server deployment configuration repair

- Added the missing `server/.env.example` referenced by both deployment guides and the deployment regression checker.
- Documented every server environment setting used by the configuration schema.
- Included separate placeholder values for the PostgreSQL password and Root Admin bootstrap secret; operators must generate independent random secrets before deployment.
- Kept optional email provider settings empty and documented that they must be configured together.
- Kept the API database URL pointed at the private Compose service name and preserved loopback-only host port bindings.
- No real credentials, VPS address, or production secrets are included.

## Verification limits

- Static deployment checks and ZIP integrity are run for this checkpoint.
- Docker, PostgreSQL migrations, backend TypeScript build, VPS deployment, HTTPS issuance, and Android-to-server connectivity have not been executed in this environment.
