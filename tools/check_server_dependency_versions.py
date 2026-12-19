#!/usr/bin/env python3
"""Guard RVH Central's Fastify plugin compatibility declarations."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
package = json.loads((root / "server/package.json").read_text())
deps = package.get("dependencies", {})
assert deps.get("fastify", "").startswith("^5."), "RVH Central must remain on Fastify 5"
assert deps.get("@fastify/helmet") == "^12.0.1", "Helmet must use an existing Fastify-5-compatible release range"
assert deps.get("@fastify/cors", "").startswith("^10."), "CORS plugin must remain Fastify-5 compatible"
assert deps.get("@fastify/rate-limit", "").startswith("^10."), "Rate-limit plugin must remain Fastify-5 compatible"
app = (root / "server/src/app.ts").read_text()
assert "import helmet from '@fastify/helmet'" in app
assert "app.register(helmet" in app
print("PASS: Fastify 5 and compatible security plugin versions are declared")
print("PASS: Helmet is registered by the API")
