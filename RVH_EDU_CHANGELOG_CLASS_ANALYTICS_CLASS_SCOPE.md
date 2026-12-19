# Class analytics — class membership isolation

- Restricted subject analytics to learner IDs present in the selected class assessment results.
- Prevents a broader school-wide marks map from leaking marks from other classes into subject averages, pass rates, AMGP, coverage, and grade counts.
- Keeps the expected class denominator tied to the selected result roster.
- Added a regression test proving an out-of-class learner is excluded from subject analytics.
- No database schema, UI, grading, or export behavior changed.
