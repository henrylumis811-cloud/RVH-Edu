from pathlib import Path

root = Path(__file__).resolve().parents[1]
route = (root / "server/src/routes/platform-overview.ts").read_text()
app = (root / "server/src/app.ts").read_text()
admin = (root / "admin-app/src/main/java/com/henrylumis/rvhadmin/MainActivity.kt").read_text()
gradle = (root / "admin-app/build.gradle.kts").read_text()

assert "authenticateRequest(request)" in route
assert "role = 'root_admin' AND status = 'active'" in route
assert "root_admin_required" in route
for table in ("accounts", "auth_sessions", "workspaces", "workspace_memberships", "learning_resources", "subscriptions", "audit_events"):
    assert f"FROM {table}" in route, table
assert "registerPlatformOverviewRoutes" in app
assert "/api/v1/admin/platform/overview" in admin
assert 'add("Activity" to Icons.Default.Timeline)' in admin
assert "Recent platform activity" in admin
assert 'versionCode = 5' in gradle and 'versionName = "0.5.0"' in gradle
print("RVH Admin platform overview contract checks passed.")
