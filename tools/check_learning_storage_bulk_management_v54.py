from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "selection state scoped to workspace": 'remember(workspaceId) { mutableStateOf(emptySet<String>()) }' in source,
    "select all and clear controls": 'selectedStorageKeys = if (selectedKeys.size == availableKeys.size) emptySet() else availableKeys' in source,
    "individual selection checkboxes": 'Checkbox(checked = key in selectedKeys' in source,
    "selected storage estimate": 'sumOf { it.bytes }' in source and 'formatStorageBytes(selectedBytes)' in source,
    "explicit bulk confirmation": 'Remove selected offline copies?' in source and 'Estimated space to recover:' in source,
    "fresh saved-set recheck before deletion": 'prefs.getStringSet("downloaded", emptySet())?.toMutableSet()' in source,
    "only selected versions removed": 'deleteCachedVersion(context, workspaceId, row.resourceId, row.version)' in source,
    "only successfully removed keys forgotten": 'if (key in currentSaved && deleteCachedVersion' in source and 'currentSaved.remove(key)' in source,
    "repair markers cleared only for removed versions": 'needsRepair = needsRepair - key' in source and 'repairReasons = repairReasons - key' in source,
    "downloaded index persisted": 'prefs.edit().putStringSet("downloaded", currentSaved).apply()' in source,
    "online and grading data protected in confirmation": 'Published materials, other versions, recovery backups and grading records will not be removed.' in source,
    "storage inventory remains non-destructive": 'private fun cacheResourceUsage' in source and 'deleteRecursively' not in source[source.index('private fun cacheResourceUsage'):source.index('private data class CacheStorageSummary')],
}
for name, passed in checks.items(): print(("PASS" if passed else "FAIL") + " " + name)
assert all(checks.values()), "Bulk storage management regression failure"
print(f"{len(checks)} bulk storage management checks passed")
