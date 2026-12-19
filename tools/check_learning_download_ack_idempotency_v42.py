from pathlib import Path

root = Path(__file__).resolve().parents[1]
routes = (root / 'server/src/routes/learning-resources.ts').read_text()
start = routes.index("app.post('/api/v1/workspaces/:workspaceId/offline-downloads/ack'")
end = routes.index("app.get('/api/v1/workspaces/:workspaceId/offline-downloads'", start)
block = routes[start:end]
checks = {
    'receipt uniqueness key remains account/device/resource/version': 'ON CONFLICT (workspace_id,account_id,device_id,resource_id,version)' in block,
    'duplicate acknowledgement does not mutate receipt timestamp': 'DO NOTHING' in block and 'DO UPDATE SET' not in block,
    'existing receipt is fetched after a duplicate': 'alreadyAcknowledged: !isNewReceipt' in block and 'FROM learning_resource_download_receipts' in block,
    'audit event is written only for a newly inserted receipt': 'if (isNewReceipt)' in block and "'content.resource.offline_download_acknowledged'" in block,
    'new receipt retains created response status': 'reply.code(isNewReceipt ? 201 : 200)' in block,
    'duplicate response identifies idempotent retry': 'alreadyAcknowledged: !isNewReceipt' in block,
    'asset manifest is still verified before receipt persistence': block.index('download_asset_manifest_mismatch') < block.index('INSERT INTO learning_resource_download_receipts'),
    'receipt and audit remain in one transaction': "await client.query('BEGIN')" in block and "await client.query('COMMIT')" in block and "await client.query('ROLLBACK')" in block,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + label)
print(f'\\n{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
