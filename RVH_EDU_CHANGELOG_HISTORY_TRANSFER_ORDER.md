# RVH Edu change: transfer history ordering

- Academic history now orders same-year enrolments by their recorded enrolment timestamp before using class/stream/ID as deterministic tie-breakers.
- This prevents class-name alphabetical order from placing a later transfer before an earlier class history.
- Added a regression test for a learner transferred between differently named classes.
- No records are modified; this affects timeline presentation and derived chronology only.
- Android compilation and tests were not run in this environment.
