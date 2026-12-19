# RVH Edu — Attendance completion work (working checkpoint)

This checkpoint extends the V161 attendance foundation. It is not yet a release package.

- Added learner-level attendance summaries for the selected school, academic year and class.
- Added month-by-month class attendance summaries.
- Attendance rate is `(Present + Late) / (Present + Absent + Late)`. Excused and unmarked entries are excluded; late counts as attended.
- Added expandable per-learner attendance history, including dated class/status records across academic years within the active school.
- Added attendance summary to the on-screen learner report and exported learner-report PDF when attendance records exist.
- Revalidates that every saved attendance entry still belongs to the selected school, year and class.
- Duplicate enrollment rows in a submitted register are rejected.
- Saving `Not marked` removes any previously saved status for that learner/date instead of persisting a false attendance mark.
- Validates calendar dates strictly and excludes legacy unmarked entries from analytics/history.
- Added unit tests for attendance-rate calculation rules.

No database schema change is required; V161's attendance tables and backup integration are reused.
