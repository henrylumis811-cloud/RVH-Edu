# RVH Edu 1.7.6 / build 162 — Attendance management completion

- Completed the offline attendance workflow on top of the V161 attendance tables.
- Daily class register supports Present, Absent, Late, Excused and Not marked; teachers can mark all present, save, reopen and correct a register.
- Attendance is independent of assessment marks. Unmarked learners are never treated as absent; selecting Not marked removes a previously saved status.
- Register saves validate the learner's current enrollment against the selected school, academic year and class, and reject duplicate learner rows.
- Added learner attendance percentages and dated attendance history across classes and academic years within the active school.
- Added class year-to-date and month-by-month attendance summaries.
- Attendance-rate rule: (Present + Late) / (Present + Absent + Late). Excused and unmarked records are excluded; Late counts as attended.
- Added attendance summary (or an explicit no-records message) to on-screen learner reports and exported learner-report PDFs.
- Existing backup/restore support includes attendance sessions and entries; no additional database migration is required beyond V161 schema 12.
- Added unit tests for learner and monthly attendance calculations, plus a static attendance-completion contract check.

Validation note: static attendance foundation and completion contract checks pass. Android unit tests and release assembly must still be run by CI before installation.
