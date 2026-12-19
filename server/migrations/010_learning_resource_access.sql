-- Workspace-scoped learner/teacher bookmarks and efficient catalogue lookup.
ALTER TABLE learning_resources
  ADD CONSTRAINT learning_resources_workspace_resource_uq UNIQUE (workspace_id, id);

CREATE INDEX learning_resources_workspace_catalog_idx
  ON learning_resources(workspace_id, publication_status, resource_type, updated_at DESC);
CREATE INDEX learning_resources_workspace_subject_idx
  ON learning_resources(workspace_id, subject_id, level_id, topic_id);
CREATE INDEX learning_resource_versions_published_idx
  ON learning_resource_versions(resource_id, version DESC) WHERE published_at IS NOT NULL;

CREATE TABLE learning_resource_bookmarks (
  workspace_id UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  resource_id UUID NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (workspace_id, account_id, resource_id),
  FOREIGN KEY (workspace_id, resource_id)
    REFERENCES learning_resources(workspace_id, id) ON DELETE CASCADE
);
CREATE INDEX learning_resource_bookmarks_account_idx
  ON learning_resource_bookmarks(account_id, workspace_id, created_at DESC);

-- Keep the last published revision available while an editor prepares a new draft.
ALTER TABLE learning_resources ADD COLUMN published_version INTEGER;
ALTER TABLE learning_resources
  ADD CONSTRAINT learning_resources_published_version_fk
  FOREIGN KEY (id, published_version)
  REFERENCES learning_resource_versions(resource_id, version);
CREATE INDEX learning_resources_published_lookup_idx
  ON learning_resources(workspace_id, published_version, updated_at DESC)
  WHERE published_version IS NOT NULL;

-- Initial Uganda education-level scaffold only. Subject and topic catalogues are
-- intentionally not fabricated; they require verified curriculum source material.
INSERT INTO curriculum_frameworks(country_code, code, name, version_label, active)
VALUES
  ('UG','UG-PRIMARY','Uganda Primary Education Levels','RVH-STRUCTURE-1',TRUE),
  ('UG','UG-LOWER-SECONDARY','Uganda Lower Secondary Education Levels','RVH-STRUCTURE-1',TRUE),
  ('UG','UG-UPPER-SECONDARY','Uganda Upper Secondary Education Levels','RVH-STRUCTURE-1',TRUE)
ON CONFLICT (country_code, code, version_label) DO NOTHING;

INSERT INTO curriculum_levels(framework_id, code, name, sort_order)
SELECT f.id, levels.code, levels.name, levels.sort_order
  FROM curriculum_frameworks f
  JOIN (VALUES
    ('UG-PRIMARY','P1','Primary 1',1),('UG-PRIMARY','P2','Primary 2',2),
    ('UG-PRIMARY','P3','Primary 3',3),('UG-PRIMARY','P4','Primary 4',4),
    ('UG-PRIMARY','P5','Primary 5',5),('UG-PRIMARY','P6','Primary 6',6),
    ('UG-PRIMARY','P7','Primary 7',7),
    ('UG-LOWER-SECONDARY','S1','Senior 1',1),('UG-LOWER-SECONDARY','S2','Senior 2',2),
    ('UG-LOWER-SECONDARY','S3','Senior 3',3),('UG-LOWER-SECONDARY','S4','Senior 4',4),
    ('UG-UPPER-SECONDARY','S5','Senior 5',1),('UG-UPPER-SECONDARY','S6','Senior 6',2)
  ) AS levels(framework_code,code,name,sort_order) ON levels.framework_code=f.code
 WHERE f.country_code='UG' AND f.version_label='RVH-STRUCTURE-1'
ON CONFLICT (framework_id, code) DO NOTHING;
