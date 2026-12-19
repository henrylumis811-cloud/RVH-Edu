#!/usr/bin/env python3
"""Static regression checks for the read-only IP deployment preflight."""
from pathlib import Path
import json
import sys

root = Path(__file__).resolve().parents[1]
script = (root / "server/deploy/preflight-ip.py").read_text()
guide = (root / "server/deploy/README-IP-DEPLOYMENT.md").read_text()
nginx = (root / "server/deploy/nginx/rvh-https.conf.template").read_text()
compose = (root / "server/compose.yaml").read_text()
package = json.loads((root / "server/package.json").read_text())
workflow = (root / ".github/workflows/server-ci.yml").read_text()
checks = {
    "preflight requires explicit public IPv4": 'add_argument("--public-ip", required=True' in script,
    "preflight rejects non-global and non-IPv4 addresses": "IPv4Address" in script and "address.is_private" in script and "address.is_reserved" in script,
    "preflight requires private env-file permissions": "mode & 0o077" in script and "chmod 600" in guide,
    "preflight validates independent high-entropy secrets": "[0-9a-fA-F]{64}" in script and "must be different" in script,
    "preflight checks database URL against Compose settings": "database.hostname != \"postgres\"" in script and "db_password != password" in script,
    "preflight checks production and native-client settings": "NODE_ENV" in script and "CORS_ORIGINS" in script,
    "preflight validates Compose and inspects resolved port bindings": '"--format", "json"' in script and 'matching[0].get("host_ip") != "127.0.0.1"' in script and "No services were started" in script,
    "preflight never prints environment values": "print(env" not in script and "print(password" not in script,
    "deployment guide requires preflight before Compose startup": guide.index("preflight-ip.py") < guide.index("docker compose up -d --build"),
    "Nginx overwrites client-supplied forwarding chain": "proxy_set_header X-Forwarded-For $remote_addr;" in nginx and "$proxy_add_x_forwarded_for" not in nginx,
    "HTTPS edge enables HSTS": 'Strict-Transport-Security "max-age=31536000"' in nginx,
    "CI runs IP deployment preflight regression": "tools/check_server_ip_preflight.py" in workflow,
    "backend package version advanced": package["version"] == "0.1.7",
    "API and database remain loopback-published": '"127.0.0.1:8080:8080"' in compose and '"127.0.0.1:5432:5432"' in compose,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + ": " + label)
print(f"{sum(checks.values())}/{len(checks)} passed")
sys.exit(0 if all(checks.values()) else 1)
