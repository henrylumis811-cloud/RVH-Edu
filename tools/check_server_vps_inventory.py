#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
script = (root / 'server/deploy/vps-inventory.sh').read_text()
readme = (root / 'server/deploy/README-IP-DEPLOYMENT.md').read_text()
checks = []
def check(label, condition): checks.append((label, bool(condition)))
check('VPS inventory script is present and invoked through Bash', (root / 'server/deploy/vps-inventory.sh').is_file() and 'bash server/deploy/vps-inventory.sh' in readme)
check('inventory reads OS and architecture', '/etc/os-release' in script and 'uname -m' in script)
check('inventory measures memory and disk', '/proc/meminfo' in script and 'df -Pk /' in script)
check('inventory checks required deployment tools', all(x in script for x in ['docker', 'nginx', 'certbot', 'ufw', 'python3']))
check('inventory checks Docker daemon and Compose', 'docker info' in script and 'docker compose version' in script)
check('inventory reports firewall and listening sockets', 'ufw status verbose' in script and 'ss -lnt' in script)
check('inventory never reads or prints environment secrets', 'cat .env' not in script and 'printenv' not in script and 'docker inspect' not in script)
check('inventory is explicitly read-only', 'does not install packages' in script and 'No system configuration was changed' in script)
check('deployment guide requires baseline before changes', 'Read-only VPS inventory' in readme and 'before installing or changing anything' in readme)
check('low-memory VPS warning is documented', '1 GiB VPS is a constrained controlled-test host' in readme)
for label, ok in checks: print(f"{'PASS' if ok else 'FAIL'}: {label}")
print(f"{sum(ok for _, ok in checks)}/{len(checks)} passed")
sys.exit(0 if all(ok for _, ok in checks) else 1)
