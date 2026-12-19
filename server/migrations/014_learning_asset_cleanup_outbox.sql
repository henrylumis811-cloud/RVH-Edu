-- Durable cleanup queue for private learning-resource attachment files.
-- Asset metadata deletion and cleanup enqueue happen in the same DB transaction.
CREATE TABLE learning_resource_asset_cleanup_jobs (
  id BIGSERIAL PRIMARY KEY,
  storage_key UUID NOT NULL UNIQUE,
  attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  locked_until TIMESTAMPTZ,
  last_error TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX learning_resource_asset_cleanup_due_idx
  ON learning_resource_asset_cleanup_jobs(next_attempt_at, id)
  WHERE locked_until IS NULL;
