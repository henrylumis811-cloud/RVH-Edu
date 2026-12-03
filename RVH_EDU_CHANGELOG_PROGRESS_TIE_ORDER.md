# Learner progress deterministic ordering

- Added assessment ID as a deterministic tie-breaker when learner snapshots share the same academic year, term, and section.
- Prevents database/input ordering from changing the selected latest and previous snapshots for tied periods.
- No analytics thresholds or period definitions changed.
- Android build and tests were not run in this environment.
