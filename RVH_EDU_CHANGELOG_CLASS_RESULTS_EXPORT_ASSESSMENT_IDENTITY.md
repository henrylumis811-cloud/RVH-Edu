# Class-results export assessment identity

- Added a stable SHA-256-derived suffix to class-results CSV, Excel, and PDF filenames.
- The suffix includes the school name, class, academic year, term, section, and the authoritative assessment-group key (or legacy assessment ID).
- This prevents exports from different assessment groups with identical visible labels from overwriting one another in the shared export cache.
- Raw database assessment IDs are not exposed in the filename.
- Export contents, grading, ranking, validation, and atomic-write behavior are unchanged.

Validation: source archive integrity checked. Full Android build and device testing remain pending.
