# Export filename collision hardening

- Added a deterministic SHA-256 identity suffix to learner report-card and certificate PDF filenames.
- The suffix uses the raw learner ID, assessment ID, and academic year, so distinct IDs that sanitize to the same visible filename cannot overwrite one another in the shared export cache.
- Human-readable learner, term, section, and assessment labels remain in filenames.
- No document content, grading, ranking, persistence, or database behavior changed.
