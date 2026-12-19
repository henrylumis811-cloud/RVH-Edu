from pathlib import Path

root = Path(__file__).resolve().parents[1]
ui = (root / "admin-app/src/main/java/com/henrylumis/rvhadmin/MainActivity.kt").read_text()
api = (root / "server/src/routes/schools.ts").read_text()
build = (root / "admin-app/build.gradle.kts").read_text()

checks = {
    "Root-only registration control": 'if (root) Button(onClick = { registerMessage = ""; showRegisterSchool = true })' in ui,
    "Registration form": 'SchoolRegistrationDialog(' in ui and 'Text("Register a school"' in ui,
    "Android uses school creation endpoint": '"/api/v1/admin/schools", "POST"' in ui,
    "School type values match server schema": all(f'"{x}"' in ui for x in ["primary", "secondary", "mixed", "other"]),
    "Server enforces Root Admin": "if (!(await isRootAdmin(actor.id))) return reply.code(403).send({ error: 'root_admin_required' });" in api,
    "School creation is audited": "'school.created'" in api,
    "Admin version incremented": 'versionCode = 5' in build and 'versionName = "0.5.0"' in build,
    "Live active-account metric is connected": '"/api/v1/admin/platform/overview", "GET"' in ui and 'activeUsers30d' in ui,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " - " + label)
if not all(checks.values()):
    raise SystemExit(1)
