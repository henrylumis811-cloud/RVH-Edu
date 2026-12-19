-- Workspace-scoped academic records. Every academic row carries its tenant key.
CREATE TABLE academic_classes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 80),
  level_code TEXT NOT NULL CHECK (length(trim(level_code)) BETWEEN 1 AND 24),
  academic_year SMALLINT NOT NULL CHECK (academic_year BETWEEN 2000 AND 2200),
  stream TEXT,
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','archived')),
  created_by UUID NOT NULL REFERENCES accounts(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (workspace_id, id)
);
CREATE UNIQUE INDEX academic_classes_workspace_level_stream_uq ON academic_classes(workspace_id, level_code, academic_year, COALESCE(stream, ''));
CREATE INDEX academic_classes_workspace_year_idx ON academic_classes(workspace_id, academic_year, status);

CREATE TABLE academic_learners (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  admission_number TEXT NOT NULL CHECK (length(trim(admission_number)) BETWEEN 1 AND 40),
  given_name TEXT NOT NULL CHECK (length(trim(given_name)) BETWEEN 1 AND 80),
  family_name TEXT NOT NULL CHECK (length(trim(family_name)) BETWEEN 1 AND 80),
  other_names TEXT,
  sex TEXT CHECK (sex IN ('female','male','unspecified')),
  date_of_birth DATE,
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','transferred','graduated','archived')),
  created_by UUID NOT NULL REFERENCES accounts(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (workspace_id, id),
  UNIQUE (workspace_id, admission_number)
);
CREATE INDEX academic_learners_workspace_name_idx ON academic_learners(workspace_id, lower(family_name), lower(given_name));

CREATE TABLE academic_class_enrollments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  class_id UUID NOT NULL,
  learner_id UUID NOT NULL,
  academic_year SMALLINT NOT NULL CHECK (academic_year BETWEEN 2000 AND 2200),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','completed','withdrawn')),
  enrolled_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by UUID NOT NULL REFERENCES accounts(id),
  FOREIGN KEY (workspace_id, class_id) REFERENCES academic_classes(workspace_id, id),
  FOREIGN KEY (workspace_id, learner_id) REFERENCES academic_learners(workspace_id, id),
  UNIQUE (workspace_id, learner_id, academic_year)
);
CREATE INDEX academic_enrollments_class_idx ON academic_class_enrollments(workspace_id, class_id, status);

CREATE TABLE academic_assessment_sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  class_id UUID NOT NULL,
  title TEXT NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 120),
  academic_year SMALLINT NOT NULL CHECK (academic_year BETWEEN 2000 AND 2200),
  term SMALLINT CHECK (term BETWEEN 1 AND 4),
  assessment_type TEXT NOT NULL DEFAULT 'exam' CHECK (assessment_type IN ('exam','test','coursework','other')),
  status TEXT NOT NULL DEFAULT 'draft' CHECK (status IN ('draft','published','archived')),
  created_by UUID NOT NULL REFERENCES accounts(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (workspace_id, class_id) REFERENCES academic_classes(workspace_id, id),
  UNIQUE (workspace_id, id)
);
CREATE INDEX academic_assessments_class_idx ON academic_assessment_sessions(workspace_id, class_id, academic_year);

CREATE TABLE academic_subject_marks (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  assessment_id UUID NOT NULL,
  learner_id UUID NOT NULL,
  subject_code TEXT NOT NULL CHECK (length(trim(subject_code)) BETWEEN 1 AND 32),
  score NUMERIC(6,2) CHECK (score >= 0 AND score <= 100),
  absent BOOLEAN NOT NULL DEFAULT FALSE,
  entered_by UUID NOT NULL REFERENCES accounts(id),
  entered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  FOREIGN KEY (workspace_id, assessment_id) REFERENCES academic_assessment_sessions(workspace_id, id),
  FOREIGN KEY (workspace_id, learner_id) REFERENCES academic_learners(workspace_id, id),
  CHECK (NOT (absent AND score IS NOT NULL)),
  UNIQUE (workspace_id, assessment_id, learner_id, subject_code)
);
CREATE INDEX academic_marks_assessment_idx ON academic_subject_marks(workspace_id, assessment_id, learner_id);
