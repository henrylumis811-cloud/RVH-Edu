from pathlib import Path
root = Path(__file__).resolve().parents[1]
db = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/database/RvhEduDatabase.kt').read_text()
repo = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/attendance/AttendanceRepository.kt').read_text()
screen = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/AttendanceScreen.kt').read_text()
main = (root / 'app/src/main/java/com/henrylumis/rvhgrader/MainActivity.kt').read_text()
home = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/HomeScreen.kt').read_text()
backup = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/database/AcademicDatabaseBackupManager.kt').read_text()
checks = {
    'additive database migration': 'if (oldVersion < 12)' in db and 'DB_VERSION = 12' in db,
    'attendance stored separately from assessment marks': 'CREATE TABLE IF NOT EXISTS attendance_session' in db and 'CREATE TABLE IF NOT EXISTS attendance_entry' in db,
    'register uniqueness is school/year/class/date scoped': 'UNIQUE(school_id, academic_year, school_class, attendance_date)' in db,
    'unmarked is not absence': "'UNMARKED','PRESENT','ABSENT','LATE','EXCUSED'" in db,
    'save uses a transaction and upserts the unique register': 'db.beginTransaction()' in repo and 'INSERT OR IGNORE INTO attendance_session' in repo,
    'teacher can mark all present and save': 'Mark all present' in screen and 'Save attendance' in screen,
    'attendance route is available from navigation and home': 'Screen.ATTENDANCE -> AttendanceScreen' in main and 'onAttendance = { goTo(Screen.ATTENDANCE) }' in main and 'HomeAction("Attendance"' in home,
    'backup includes attendance and migrates older backups': '"attendance_session", "attendance_entry"' in backup and 'schemaVersion < 11' in backup,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ': ' + label)
assert all(checks.values()), 'Attendance foundation contract failed.'
