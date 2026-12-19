-- Private binary attachments for versioned learning resources.
-- Storage keys are opaque; filesystem paths are never exposed to clients.
CREATE TABLE learning_resource_assets (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL,
  resource_id UUID NOT NULL,
  version INTEGER NOT NULL,
  original_filename TEXT NOT NULL CHECK (length(original_filename) BETWEEN 1 AND 180),
  media_type TEXT NOT NULL CHECK (media_type IN (
    'application/pdf',
    'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'image/jpeg', 'image/png'
  )),
  byte_size BIGINT NOT NULL CHECK (byte_size BETWEEN 1 AND 12582912),
  sha256_hex CHAR(64) NOT NULL,
  storage_key UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
  uploaded_by UUID NOT NULL REFERENCES accounts(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (workspace_id, resource_id)
    REFERENCES learning_resources(workspace_id, id) ON DELETE CASCADE,
  FOREIGN KEY (resource_id, version)
    REFERENCES learning_resource_versions(resource_id, version) ON DELETE CASCADE
);
CREATE INDEX learning_resource_assets_version_idx
  ON learning_resource_assets(workspace_id, resource_id, version, created_at);
