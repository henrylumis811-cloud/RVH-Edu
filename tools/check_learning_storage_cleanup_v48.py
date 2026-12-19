from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "cleanup is explicit user action": 'Clean abandoned downloads' in source and 'Clean safely' in source,
    "confirmation explains scope": 'Clean abandoned download workspaces?' in source,
    "workspace identifier validated": 'workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in source,
    "queue files block cleanup": 'learning_download_queue' in source and 'Cleanup skipped because a download is queued' in source,
    "staging age threshold is 24 hours": 'TimeUnit.HOURS.toMillis(24)' in source,
    "only staging directories selected": 'it.isDirectory && it.name.endsWith(".staging")' in source,
    "canonical path is constrained": 'canonical.path.startsWith(canonicalRoot.path + java.io.File.separator)' in source,
    "backup directories are excluded": "Backup directories\n * are deliberately excluded" in source and 'name.endsWith(".backup")' not in source[source.index("private fun cleanupAbandonedStaging"):source.index("private fun deleteCachedVersion")],
    "saved resources are preserved": 'Saved resources and recovery backups were preserved.' in source,
    "storage summary refreshed": 'storageSummary = withContext(Dispatchers.IO) { cacheStorageSummary(context, workspaceId) }' in source,
}
for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + name)
assert all(checks.values()), "Storage cleanup regression failure"
print(f"{len(checks)} storage cleanup checks passed")
