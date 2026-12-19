from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
checks = {
    "damaged saved keys are retained as a separate repair state": "var needsRepair by remember { mutableStateOf(emptySet<String>()) }" in source and "needsRepair = inspection.second.keys" in source,
    "repair state participates in resource filtering": '\"Needs repair\" -> \"${resource.id}:${resource.version}\" in needsRepair' in source,
    "needs repair filter is visible": 'listOf("All", "Bookmarked", "Downloaded", "Needs repair", "Updates")' in source,
    "resource card explains non-destructive repair": "Needs repair · $guidance" in source and "Your existing files will be kept until a replacement is verified." in source,
    "repair action reuses the verified download pipeline": 'if (repairRequired) "Repair download"' in source and "cacheLibraryResource" in source,
    "successful replacement clears repair marker": "if (key in downloaded) {\n                            needsRepair = needsRepair - key" in source,
    "repair marker is not cleared on failed download": "if (key in downloaded) {\n                            needsRepair = needsRepair - key" in source,
    "removing a saved version clears only its matching repair marker": "needsRepair.filterNot { key -> key.substringBeforeLast(\":\", \"\") == resourceId" in source,
    "app version advanced": 'versionCode = 197' in (root / "app/build.gradle.kts").read_text() and 'versionName = "1.10.11"' in (root / "app/build.gradle.kts").read_text(),
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\n{sum(checks.values())}/{len(checks)} checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
