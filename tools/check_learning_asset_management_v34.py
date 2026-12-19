from pathlib import Path
root = Path(__file__).resolve().parents[1]
ui = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
server = (root / "server/src/routes/learning-resources.ts").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
 "draft detail parses attachment metadata": "DraftAsset(a.optString(\"id\")" in ui and "optJSONArray(\"assets\")" in ui,
 "teacher workspace displays attachment list": "Attachments (${selected!!.assets.size})" in ui,
 "remove control invokes authenticated delete helper": "removeLearningResourceAsset(apiBase" in ui and "requestMethod = \"DELETE\"" in ui,
 "server exposes attachment deletion": "app.delete('/api/v1/workspaces/:workspaceId/learning-resources/:resourceId/assets/:assetId'" in server,
 "deletion restricted to editable review states": "!['not_submitted','changes_requested'].includes(reviewStatus)" in server,
 "deletion records audit event": "content.resource.asset_removed" in server,
 "server detail returns current-version assets": "COALESCE(asset_list.assets,'[]'::json) AS assets" in server,
 "version bumped": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for name, ok in checks.items(): print(("PASS" if ok else "FAIL") + " " + name)
print(f"{sum(checks.values())}/{len(checks)} checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
