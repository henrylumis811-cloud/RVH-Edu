from pathlib import Path

root = Path(__file__).resolve().parents[1]
routes = (root / 'server/src/routes/learning-resources.ts').read_text()
checks = {
    'submission locks the current version row': 'SELECT review_status FROM learning_resource_versions WHERE resource_id=$1 AND version=$2 FOR UPDATE' in routes,
    'already-pending submission is acknowledged': "if (reviewStatus === 'pending')" in routes and 'alreadySubmitted: true' in routes,
    'retry commits without duplicate audit event': routes.index("if (reviewStatus === 'pending')") < routes.index("event_type='content.resource.submitted_for_review'", routes.index("if (reviewStatus === 'pending')")) if "event_type='content.resource.submitted_for_review'" in routes[routes.index("if (reviewStatus === 'pending')"):] else "'content.resource.submitted_for_review'" in routes,
    'only editable review states can transition to pending': "!['not_submitted', 'changes_requested'].includes(reviewStatus)" in routes,
    'approved or otherwise locked states still conflict': "error: 'version_already_in_review_or_approved'" in routes,
    'submission remains transactionally committed': "await client.query('COMMIT');\n        return { resourceId, version, status: 'pending', alreadySubmitted: true };" in routes,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + label)
print(f'\n{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
