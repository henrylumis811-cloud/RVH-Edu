-- Explicit editorial review state for each immutable resource version.
ALTER TABLE learning_resource_versions
  ADD COLUMN IF NOT EXISTS review_status TEXT NOT NULL DEFAULT 'not_submitted'
    CHECK (review_status IN ('not_submitted','pending','approved','changes_requested')),
  ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS review_note TEXT;

CREATE INDEX IF NOT EXISTS learning_resource_review_queue_idx
  ON learning_resource_versions(review_status, submitted_at DESC)
  WHERE review_status='pending';
