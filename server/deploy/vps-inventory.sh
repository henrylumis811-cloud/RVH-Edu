#!/usr/bin/env bash
# Read-only inventory for the first RVH Edu Central VPS deployment.
# This script does not install packages, change firewall rules, start services,
# read .env files, or print credentials.
set -u

pass() { printf 'PASS  %s\n' "$1"; }
warn() { printf 'WARN  %s\n' "$1"; }
fail() { printf 'FAIL  %s\n' "$1"; }
section() { printf '\n== %s ==\n' "$1"; }

section 'Operating system'
if [[ -r /etc/os-release ]]; then
  . /etc/os-release
  printf 'OS: %s\n' "${PRETTY_NAME:-unknown}"
  if [[ "${ID:-}" == ubuntu && "${VERSION_ID:-}" == 24.04 ]]; then pass 'Ubuntu 24.04 detected'; else warn 'Expected Ubuntu 24.04; review compatibility before deployment'; fi
else
  warn '/etc/os-release unavailable'
fi
printf 'Architecture: %s\n' "$(uname -m)"

section 'Compute and storage'
mem_kb=$(awk '/MemTotal:/ {print $2}' /proc/meminfo 2>/dev/null || echo 0)
mem_mb=$((mem_kb / 1024))
printf 'RAM: %s MiB\n' "$mem_mb"
if (( mem_mb < 1536 )); then warn 'RAM is below 1.5 GiB; this is a constrained test host. Avoid adding services and monitor memory closely'; else pass 'RAM is at least 1.5 GiB'; fi
if command -v free >/dev/null 2>&1; then free -h; fi
if command -v df >/dev/null 2>&1; then df -h /; fi
root_avail_kb=$(df -Pk / 2>/dev/null | awk 'NR==2 {print $4}')
root_avail_kb=${root_avail_kb:-0}
if (( root_avail_kb < 5 * 1024 * 1024 )); then warn 'Less than 5 GiB free on root filesystem'; else pass 'At least 5 GiB free on root filesystem'; fi

section 'Required deployment tools'
for cmd in docker nginx certbot ufw ss python3; do
  if command -v "$cmd" >/dev/null 2>&1; then printf 'FOUND %s: %s\n' "$cmd" "$(command -v "$cmd")"; else warn "$cmd is not installed"; fi
done
if command -v docker >/dev/null 2>&1; then
  if docker info >/dev/null 2>&1; then pass 'Docker daemon responds'; else warn 'Docker command exists but daemon is unavailable or current user lacks permission'; fi
  if docker compose version >/dev/null 2>&1; then docker compose version; else warn 'Docker Compose plugin is unavailable'; fi
fi
if command -v nginx >/dev/null 2>&1; then nginx -v 2>&1; fi
if command -v certbot >/dev/null 2>&1; then certbot --version; fi

section 'Firewall and listening sockets'
if command -v ufw >/dev/null 2>&1; then sudo ufw status verbose 2>&1 || warn 'Could not read UFW status (sudo permission may be needed)'; fi
if command -v ss >/dev/null 2>&1; then
  # Show listeners only; no process command lines or environment values.
  sudo ss -lnt 2>/dev/null | sed -n '1,30p' || ss -lnt | sed -n '1,30p'
  if sudo ss -lnt 2>/dev/null | grep -Eq ':(5432|8080)[[:space:]]'; then warn 'A database/API port appears to be listening; verify it is loopback-only before deployment'; else pass 'No obvious public database/API listener detected'; fi
fi

section 'Deployment safety'
if [[ -e server/.env ]]; then warn 'server/.env exists in current directory; script intentionally did not read it'; else pass 'No server/.env found in current directory'; fi
printf 'Inventory complete. Review every WARN before making changes. No system configuration was changed.\n'
