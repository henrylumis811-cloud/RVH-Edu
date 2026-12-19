from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "storage summary model": "data class CacheStorageSummary" in source,
    "saved version count": "savedVersions" in source and 'Regex("v[1-9][0-9]*")' in source,
    "temporary workspace count": "temporaryDirectories" in source and 'endsWith(".staging")' in source,
    "temporary bytes measured": "temporaryBytes" in source,
    "workspace storage remains scoped": 'offline_learning/$workspaceId' in source,
    "inventory is read only": "Read-only inventory" in source and "deleteRecursively" not in source[source.index("private fun cacheStorageSummary"):source.index("private fun cleanupAbandonedStaging")],
    "UI explains retention": "Only abandoned staging folders can be cleaned" in source,
    "total storage shown": 'formatStorageBytes(storageSummary.totalBytes)' in source,
}
for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + name)
assert all(checks.values()), "Storage inventory regression failure"
print(f"{len(checks)} storage inventory checks passed")
