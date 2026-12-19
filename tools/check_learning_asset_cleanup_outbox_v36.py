from pathlib import Path
root = Path(__file__).resolve().parents[1]
route = (root / 'server/src/routes/learning-resources.ts').read_text()
worker = (root / 'server/src/services/learning-asset-cleanup.ts').read_text()
server = (root / 'server/src/server.ts').read_text()
migration = (root / 'server/migrations/014_learning_asset_cleanup_outbox.sql').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
checks = {
    'outbox migration exists': 'CREATE TABLE learning_resource_asset_cleanup_jobs' in migration,
    'due jobs indexed': 'learning_resource_asset_cleanup_due_idx' in migration,
    'asset deletion enqueues in transaction': route.index('INSERT INTO learning_resource_asset_cleanup_jobs') < route.index("await client.query('COMMIT')", route.index("app.delete('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId'")),
    'metadata deletion follows enqueue': route.index('INSERT INTO learning_resource_asset_cleanup_jobs') < route.index('DELETE FROM learning_resource_assets', route.index("app.delete('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId'")),
    'cleanup is no longer best-effort inline': 'await rm(resolve(env.RESOURCE_STORAGE_DIR,storageKey)' not in route,
    'worker leases with skip locked': 'LIMIT $1 FOR UPDATE SKIP LOCKED' in worker and 'locked_until' in worker,
    'worker retries with bounded backoff': 'Math.min(86400' in worker and 'last_error=$3' in worker,
    'worker removes idempotently': "{ force: true }" in worker,
    'server schedules cleanup': 'runLearningAssetCleanupBatch' in server and 'cleanupTimer.unref()' in server,
    'current app version is 1.10.11 build 197': 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for label, ok in checks.items(): print(('PASS' if ok else 'FAIL') + ' ' + label)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
