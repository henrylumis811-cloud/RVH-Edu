# RVH Edu 1.7.5 / build 161 — Attendance foundation

- Added an additive SQLite migration for offline attendance sessions and per-enrollment attendance entries.
- Attendance is stored independently from assessments and marks.
- Added a daily class register with date and class selection, learner-level Present / Absent / Late / Excused / Not marked statuses, Mark all present, and explicit Save attendance.
- A saved register is uniquely identified by school, academic year, class, and date; re-saving edits the existing register rather than creating a duplicate.
- Unmarked learners remain distinct from absent learners.

This is the first attendance milestone. Learner history, attendance percentages, monthly summaries, and report-card integration are not yet included.
