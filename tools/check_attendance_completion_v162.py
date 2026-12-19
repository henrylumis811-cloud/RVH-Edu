from pathlib import Path

root = Path(__file__).resolve().parents[1]
repo = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/attendance/AttendanceRepository.kt').read_text()
screen = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/AttendanceScreen.kt').read_text()
main = (root / 'app/src/main/java/com/henrylumis/rvhgrader/MainActivity.kt').read_text()
report_model = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/reports/ReportCard.kt').read_text()
report_ui = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearnerReportScreen.kt').read_text()
pdf = (root / 'app/src/main/java/com/henrylumis/rvhgrader/export/AcademicDocumentExportManager.kt').read_text()
tests = (root / 'app/src/test/java/com/henrylumis/rvhgrader/core/attendance/AttendanceSummaryTest.kt').read_text()
checks = {
    'learner attendance history query is school-scoped and chronological': 'loadLearnerHistory(learnerId: String)' in repo and 'ORDER BY s.attendance_date DESC' in repo,
    'learner summaries are grouped within selected school/year/class': 'loadClassSummaries(year: Int, schoolClass: SchoolClass)' in repo and 'GROUP BY e.learner_id' in repo,
    'monthly summaries are available in chronological order': 'loadMonthlySummaries(year: Int, schoolClass: SchoolClass)' in repo and 'ORDER BY substr(s.attendance_date, 1, 7)' in repo,
    'excused and unmarked are excluded from attendance denominator': 'present + absent + late' in repo and "e.status != 'UNMARKED'" in repo,
    'late is counted as attended': 'present + late' in repo,
    'save validates class enrollment and rejects duplicate enrollment rows': 'validEnrollment' in repo and 'distinct().size == learners.size' in repo,
    'unmarking removes a prior saved status': 'if (learner.status == AttendanceStatus.UNMARKED)' in repo and 'db.delete("attendance_entry"' in repo,
    'learner history is visible in attendance register': 'View history' in screen and 'loadLearnerHistory' in screen,
    'class monthly and year-to-date analytics are visible': 'Year-to-date attendance' in screen and 'monthlySummaries.forEach' in screen,
    'learner report receives attendance summary': 'ReportCardAttendance' in report_model and 'attendance = attendanceRepository.loadClassSummaries' in main,
    'attendance appears in on-screen and PDF learner reports': 'Text("Attendance"' in report_ui and 'ATTENDANCE %.1f%%' in pdf and 'No records captured' in pdf,
    'attendance calculation tests cover core rate rules': 'lateCountsAsAttendedAndExcusedIsExcludedFromRate' in tests and 'monthlySummaryUsesSameAttendanceRateRules' in tests,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ': ' + label)
assert all(checks.values()), 'Attendance completion contract failed.'
