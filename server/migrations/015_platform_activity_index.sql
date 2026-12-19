-- Supports the Root Admin's global, newest-first audit activity feed.
CREATE INDEX IF NOT EXISTS audit_events_global_time_idx
  ON audit_events(created_at DESC);
