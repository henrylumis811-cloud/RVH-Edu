# Subject decline signals

- Added per-subject historical direction signals derived from consecutive finalized, complete class snapshots.
- Highlights consistently declining and improving subjects, while distinguishing mixed/stable history and insufficient history.
- Shows the longest consecutive decline run and net percentage-point change.
- Added a regression test for a subject declining over consecutive assessment periods.
- Signals use the existing class-scoped subject trend data; no missing marks are converted to zero.
