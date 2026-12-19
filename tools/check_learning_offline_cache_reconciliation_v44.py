from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
start = source.index('private fun reconcileDownloadedCache(')
end = source.index('private fun resourceCacheDirectory(', start)
block = source[start:end]
effects = source[source.index('LaunchedEffect(apiBase, workspaceId, token)'):source.index('removeTarget?.let')]
checks = {
    'startup reconciliation runs when workspace changes': 'LaunchedEffect(workspaceId)' in effects and 'reconcileDownloadedCache(' in effects,
    'reconciliation runs off the main thread': 'withContext(Dispatchers.IO)' in effects,
    'persisted cache keys require exactly two components': 'val parts = key.split(":")' in block and 'parts.size != 2' in block,
    'resource identifiers are constrained before filesystem use': 'Regex("[A-Za-z0-9_-]{1,128}")' in block,
    'invalid or non-positive versions are rejected': 'version <= 0' in block,
    'missing notes files receive a repair reason': '!notes.isFile -> "NOTES_MISSING"' in block,
    'truncated encrypted files receive a repair reason': 'notes.length() <= 12L -> "NOTES_TRUNCATED"' in block,
    'encrypted notes are actually decrypted to detect corruption': 'readCachedResource(context, workspaceId, resourceId, version)' in block,
    'only verified keys are retained': 'if (reason == null) valid.add(key)' in block,
    'reconciled keys are persisted': 'putStringSet("downloaded", reconciled)' in effects,
    'app version advanced': 'versionCode = 197' in (root / 'app/build.gradle.kts').read_text() and 'versionName = "1.10.11"' in (root / 'app/build.gradle.kts').read_text(),
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + label)
print(f'\n{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
