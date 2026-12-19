-- Assessment definitions and retry-safe mark submission operations.
CREATE TABLE academic_assessment_subjects (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL,
  assessment_id UUID NOT NULL,
  subject_code TEXT NOT NULL CHECK (length(trim(subject_code)) BETWEEN 1 AND 32),
  subject_name TEXT NOT NULL CHECK (length(trim(subject_name)) BETWEEN 1 AND 80),
  max_score NUMERIC(6,2) NOT NULL CHECK (max_score > 0 AND max_score <= 100),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (workspace_id, assessment_id) REFERENCES academic_assessment_sessions(workspace_id, id) ON DELETE CASCADE,
  UNIQUE (workspace_id, assessment_id, subject_code),
  UNIQUE (workspace_id, assessment_id, id)
);
CREATE INDEX academic_assessment_subjects_lookup_idx
  ON academic_assessment_subjects(workspace_id, assessment_id, subject_code);

CREATE TABLE academic_sync_operations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  operation_key UUID NOT NULL,
  payload_hash CHAR(64) NOT NULL CHECK (payload_hash ~ '^[0-9a-f]{64}$'),
  response_body JSONB NOT NULL,
  actor_account_id UUID NOT NULL REFERENCES accounts(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (workspace_id, operation_key)
);
CREATE INDEX academic_sync_operations_created_idx
  ON academic_sync_operations(workspace_id, created_at);

ALTER TABLE academic_subject_marks
  ADD CONSTRAINT academic_marks_defined_subject_fk
  FOREIGN KEY (workspace_id, assessment_id, subject_code)
  REFERENCES academic_assessment_subjects(workspace_id, assessment_id, subject_code);
