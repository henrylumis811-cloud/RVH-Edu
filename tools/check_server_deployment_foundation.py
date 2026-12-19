#!/usr/bin/env python3
from pathlib import Path
import json
import sys

root = Path(__file__).resolve().parents[1]
server = root / "server"
checks = []
def check(label, condition):
    checks.append((label, bool(condition)))

package = json.loads((server / "package.json").read_text())
compose = (server / "compose.yaml").read_text()
dockerfile = (server / "Dockerfile").read_text()
example = (server / "deploy" / "env.example").read_text()
readme = (server / "README.md").read_text()

check("production migration command matches TypeScript rootDir output", package["scripts"].get("db:migrate:dist") == "node dist/src/db/migrate.js")
check("package start command matches compiled server output", package["scripts"].get("start") == "node dist/src/server.js")
check("TypeScript rootDir keeps src directory in emitted output", json.loads((server / "tsconfig.json").read_text())["compilerOptions"].get("rootDir") == ".")
check("runtime image copies compiled application", "COPY --from=build /app/dist ./dist" in dockerfile)
check("runtime image copies SQL migrations", "COPY migrations ./migrations" in dockerfile)
check("runtime paths match TypeScript output and migrate before API startup", dockerfile.index("node dist/src/db/migrate.js") < dockerfile.index("node dist/src/server.js"))
check("runtime drops root privileges", "USER node" in dockerfile)
check("API service exists in Compose", "  api:" in compose)
check("API waits for healthy PostgreSQL", "condition: service_healthy" in compose)
check("API host port is loopback-only", '"127.0.0.1:8080:8080"' in compose)
check("database host port is loopback-only", '"127.0.0.1:5432:5432"' in compose)
check("resource assets use a persistent volume", "rvh_resource_assets:/app/var/resource-assets" in compose)
check("example env documents separate database and bootstrap secrets", "POSTGRES_PASSWORD=" in example and "ROOT_BOOTSTRAP_SECRET=" in example and "DATABASE_URL=" in example)
check("example env covers every parsed server setting", all(key in example for key in ["NODE_ENV=", "HOST=", "PORT=", "LOG_LEVEL=", "CORS_ORIGINS=", "RATE_LIMIT_MAX=", "RATE_LIMIT_WINDOW=", "SESSION_TTL_HOURS=", "RESEND_API_KEY=", "EMAIL_FROM=", "RESOURCE_STORAGE_DIR=", "EMAIL_BRAND_NAME="]))
check("database and bootstrap secrets use different placeholders", "replace-with-a-long-random-database-password" in example and "replace-with-a-different-long-random-bootstrap-secret" in example)
check("example env contains no live-looking credentials", "replace-with-" in example and "re_" not in example)
check("deployment guide requires HTTPS reverse proxy for remote clients", "HTTPS reverse proxy" in readme)
check("real env file remains ignored", ".env" in (server / ".gitignore").read_text())

for label, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}: {label}")
print(f"{sum(p for _, p in checks)}/{len(checks)} passed")
sys.exit(0 if all(p for _, p in checks) else 1)
