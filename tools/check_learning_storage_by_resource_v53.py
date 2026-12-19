from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "resource usage model": "data class CacheResourceUsage" in source,
    "workspace scoped root": 'offline_learning/$workspaceId' in source,
    "only saved keys enumerated": "downloadedKeys.mapNotNull" in source,
    "resource and version identifiers validated": 'Regex("[A-Za-z0-9_-]{1,128}")' in source and 'toIntOrNull()?.takeIf { it > 0 }' in source,
    "canonical path containment checked": "canonicalPath" in source and "rootPath" in source,
    "directory sizes measured": "versionDir.walkTopDown()" in source and "bytes += it.length()" in source,
    "inventory sorted by size": "compareByDescending<CacheResourceUsage> { it.bytes }" in source,
    "storage details UI": "Offline storage details" in source and "View storage by resource and manage copies" in source,
    "remove routes to existing confirmation": "removeTarget = row.resourceId to row.version" in source,
    "online originals protected": "published materials and grading records stay unchanged" in source,
    "inventory does not delete": "private fun cacheResourceUsage" in source and "deleteRecursively" not in source[source.index("private fun cacheResourceUsage"):source.index("private data class CacheStorageSummary")],
}
for name, passed in checks.items(): print(("PASS" if passed else "FAIL") + " " + name)
assert all(checks.values()), "Storage-by-resource regression failure"
print(f"{len(checks)} storage-by-resource checks passed")
