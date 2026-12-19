-- Workspace-owned percentage bands. RVH does not assume one national grading scale.
CREATE TABLE academic_grading_bands (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  band_code TEXT NOT NULL CHECK (length(trim(band_code)) BETWEEN 1 AND 24),
  label TEXT NOT NULL CHECK (length(trim(label)) BETWEEN 1 AND 60),
  minimum_percentage NUMERIC(5,2) NOT NULL CHECK (minimum_percentage BETWEEN 0 AND 100),
  maximum_percentage NUMERIC(5,2) NOT NULL CHECK (maximum_percentage BETWEEN 0 AND 100),
  sort_order SMALLINT NOT NULL CHECK (sort_order BETWEEN 1 AND 20),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (minimum_percentage <= maximum_percentage),
  UNIQUE (workspace_id, band_code),
  UNIQUE (workspace_id, sort_order)
);
CREATE INDEX academic_grading_bands_lookup_idx
  ON academic_grading_bands(workspace_id, minimum_percentage DESC, maximum_percentage DESC);
