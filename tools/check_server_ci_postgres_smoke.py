#!/usr/bin/env python3
"""Guard the RVH Central CI PostgreSQL migration and live API smoke test."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[1]
workflow = (root / '.github/workflows/server-ci.yml').read_text()
package = json.loads((root / 'server/package.json').read_text())
migrations = sorted((root / 'server/migrations').glob('*.sql'))
checks = {
    'CI provisions PostgreSQL 17 service': 'image: postgres:17-alpine' in workflow,
    'CI waits for PostgreSQL health': '--health-cmd "pg_isready -U rvh_test -d rvh_edu_test"' in workflow,
    'CI runs database migrations': 'npm run db:migrate' in workflow,
    'CI reruns migrations for idempotency': workflow.count('npm run db:migrate') >= 2,
    'CI compares the full migration ledger with SQL files': "readdir('migrations')" in workflow and 'JSON.stringify(applied) !== JSON.stringify(expected)' in workflow and len(migrations) >= 1,
    'CI starts built API': 'npm start' in workflow,
    'CI checks liveness and readiness': '/health/live' in workflow and '/health/ready' in workflow,
    'CI checks API identity endpoint': '/api/v1' in workflow,
    'CI uses isolated test database': 'rvh_edu_test' in workflow and 'NODE_ENV: test' in workflow,
    'Backend package version advanced': package['version'] == '0.1.7',
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ': ' + label)
print(f'{sum(checks.values())}/{len(checks)} passed')
raise SystemExit(0 if all(checks.values()) else 1)
