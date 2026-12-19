-- Per-account/device acknowledgement of a fully verified published resource.
-- The client submits this only after the resource body and every listed asset
-- have been stored locally and their SHA-256 digests verified.
CREATE TABLE learning_resource_download_receipts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL,
  account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  device_id UUID NOT NULL,
  resource_id UUID NOT NULL,
  version INTEGER NOT NULL,
  asset_count INTEGER NOT NULL CHECK (asset_count >= 0),
  acknowledged_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (workspace_id, resource_id)
    REFERENCES learning_resources(workspace_id, id) ON DELETE CASCADE,
  FOREIGN KEY (resource_id, version)
    REFERENCES learning_resource_versions(resource_id, version) ON DELETE CASCADE,
  UNIQUE (workspace_id, account_id, device_id, resource_id, version)
);

CREATE INDEX learning_resource_download_receipts_device_idx
  ON learning_resource_download_receipts(workspace_id, account_id, device_id, acknowledged_at DESC);
CREATE INDEX learning_resource_download_receipts_resource_idx
  ON learning_resource_download_receipts(workspace_id, resource_id, version, acknowledged_at DESC);
