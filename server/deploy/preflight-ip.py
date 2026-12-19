#!/usr/bin/env python3
"""Read-only preflight for an RVH Central IP-first VPS deployment."""
from __future__ import annotations

import argparse
import ipaddress
import json
import re
import stat
import subprocess
import sys
from pathlib import Path
from urllib.parse import urlparse

SERVER_DIR = Path(__file__).resolve().parents[1]
ENV_FILE = SERVER_DIR / ".env"
COMPOSE_FILE = SERVER_DIR / "compose.yaml"


def parse_env(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for number, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if "=" not in line:
            raise ValueError(f"Invalid .env line {number}: expected KEY=value")
        key, value = line.split("=", 1)
        key = key.strip()
        value = value.strip()
        if not re.fullmatch(r"[A-Z][A-Z0-9_]*", key):
            raise ValueError(f"Invalid .env key on line {number}")
        if value.startswith(('"', "'")) and value.endswith(value[0]) and len(value) >= 2:
            value = value[1:-1]
        values[key] = value
    return values


def fail(message: str) -> None:
    print(f"FAIL: {message}")
    raise SystemExit(1)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--public-ip", required=True, help="Static public IPv4 assigned by the VPS provider")
    args = parser.parse_args()

    try:
        address = ipaddress.ip_address(args.public_ip)
    except ValueError:
        fail("--public-ip must be a valid IP address")
    if not isinstance(address, ipaddress.IPv4Address) or address.is_private or address.is_loopback or address.is_link_local or address.is_reserved:
        fail("--public-ip must be a globally routable public IPv4 address")
    print("PASS: public IPv4 argument is syntactically valid and globally routable")

    if not ENV_FILE.is_file():
        fail("server/.env is missing; copy deploy/env.example to .env and generate unique secrets first")
    mode = stat.S_IMODE(ENV_FILE.stat().st_mode)
    if mode & 0o077:
        fail("server/.env permissions are too broad; run chmod 600 server/.env")
    print("PASS: server/.env exists and is not group/world accessible")

    try:
        env = parse_env(ENV_FILE)
    except (OSError, ValueError) as error:
        fail(str(error))

    required = ("POSTGRES_PASSWORD", "ROOT_BOOTSTRAP_SECRET", "DATABASE_URL")
    missing = [key for key in required if not env.get(key)]
    if missing:
        fail("missing required .env values: " + ", ".join(missing))
    password = env["POSTGRES_PASSWORD"]
    bootstrap = env["ROOT_BOOTSTRAP_SECRET"]
    if re.fullmatch(r"[0-9a-fA-F]{64}", password) is None:
        fail("POSTGRES_PASSWORD must be a 32-byte random hex secret (openssl rand -hex 32)")
    if re.fullmatch(r"[0-9a-fA-F]{64}", bootstrap) is None:
        fail("ROOT_BOOTSTRAP_SECRET must be a separate 32-byte random hex secret")
    if password.lower() == bootstrap.lower():
        fail("database and Root Admin bootstrap secrets must be different")
    print("PASS: database and bootstrap secrets have required strength and are distinct")

    try:
        database = urlparse(env["DATABASE_URL"])
        db_password = database.password
        db_port = database.port
    except ValueError:
        fail("DATABASE_URL is invalid")
    if (database.scheme != "postgres" or database.hostname != "postgres" or db_port != 5432
            or database.username != "rvh_app" or database.path != "/rvh_edu" or db_password != password):
        fail("DATABASE_URL must target the compose rvh_app/rvh_edu database and match POSTGRES_PASSWORD")
    print("PASS: DATABASE_URL matches the private Compose database configuration")

    if env.get("NODE_ENV") != "production" or env.get("HOST") != "0.0.0.0" or env.get("PORT") != "8080":
        fail("NODE_ENV, HOST and PORT must be production, 0.0.0.0 and 8080")
    if env.get("CORS_ORIGINS", "").strip():
        fail("keep CORS_ORIGINS empty for the native-app IP-first deployment until a trusted web origin is configured")
    if bool(env.get("RESEND_API_KEY", "").strip()) != bool(env.get("EMAIL_FROM", "").strip()):
        fail("RESEND_API_KEY and EMAIL_FROM must either both be set or both be empty")
    print("PASS: production mode, listener, native-client CORS and optional email settings are consistent")

    if not COMPOSE_FILE.is_file():
        fail("server/compose.yaml is missing")
    try:
        docker = subprocess.run(["docker", "compose", "-f", str(COMPOSE_FILE), "--env-file", str(ENV_FILE), "config", "--format", "json"], capture_output=True, text=True)
    except FileNotFoundError:
        fail("Docker Engine with the Compose plugin must be installed before running this preflight")
    if docker.returncode:
        fail("Docker Compose configuration validation failed; inspect docker compose config locally (secret values are not printed by this preflight)")
    try:
        compose = json.loads(docker.stdout)
        services = compose["services"]
        expected = {"postgres": (5432, "5432"), "api": (8080, "8080")}
        for service_name, (target, published) in expected.items():
            ports = services[service_name].get("ports", [])
            matching = [port for port in ports if int(port.get("target", -1)) == target and str(port.get("published", "")) == published]
            if len(matching) != 1 or matching[0].get("host_ip") != "127.0.0.1":
                fail(f"Compose must publish {service_name} port {target} on 127.0.0.1 only")
        for service_name, service in services.items():
            for port in service.get("ports", []):
                if port.get("host_ip") != "127.0.0.1":
                    fail(f"Compose service {service_name} publishes a port beyond loopback")
    except (KeyError, TypeError, ValueError, json.JSONDecodeError):
        fail("Docker Compose JSON output is missing expected service/port configuration")
    print("PASS: Docker Compose is valid and every published service port is loopback-only")

    print("\nPreflight passed. No services were started, no firewall rules changed, and no files were modified.")
    print("Next: confirm the VPS provider marks this IPv4 as static/reserved before opening ports 80/443.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
