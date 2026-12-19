from pathlib import Path

workflow = Path(".github/workflows/server-ci.yml").read_text(encoding="utf-8")

checks = {
    "resource storage uses a context available in job-level env": "RESOURCE_STORAGE_DIR: ${{ github.workspace }}/.ci-resource-assets" in workflow,
    "runner.temp is not referenced in job-level environment": "RESOURCE_STORAGE_DIR: ${{ runner.temp }}" not in workflow,
    "backend job remains defined": "  backend:\n" in workflow,
    "PostgreSQL service remains enabled": "image: postgres:17-alpine" in workflow,
    "database migration and API smoke tests remain configured": "npm run db:migrate" in workflow and "/health/ready" in workflow,
}

for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + ": " + label)

failed = [label for label, passed in checks.items() if not passed]
print(f"{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
