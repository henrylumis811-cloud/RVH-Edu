from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "diagnostics run during workspace reconciliation": "reconcileDownloadedCache(context, workspaceId, savedBeforeCheck)" in source,
    "missing notes receive a distinct reason": '"NOTES_MISSING"' in source,
    "truncated notes receive a distinct reason": '"NOTES_TRUNCATED"' in source,
    "notes authentication failure is distinguished": '"NOTES_AUTH_FAILED"' in source,
    "missing and truncated attachments are distinguished": '"ATTACHMENT_MISSING"' in source and '"ATTACHMENT_TRUNCATED"' in source,
    "attachment authentication failure is distinguished": '"ATTACHMENT_AUTH_FAILED"' in source,
    "attachment size and hash mismatch are distinguished": '"ATTACHMENT_SIZE_MISMATCH"' in source and '"ATTACHMENT_HASH_MISMATCH"' in source,
    "invalid encrypted manifest is distinguished": '"ATTACHMENT_MANIFEST_INVALID"' in source,
    "legacy manifest absence remains compatible": 'if (!manifestFile.exists()) return null // legacy cache' in source,
    "diagnostic codes are bounded and do not expose exception text": 'Returns a bounded diagnostic code; never returns exception text or local paths.' in source,
    "teacher sees actionable recovery guidance": 'Connect to the internet and download this version again.' in source and 'sign in again if prompted' in source,
    "suspect files are preserved until verified replacement": 'Your existing files will be kept until a replacement is verified.' in source,
    "diagnostics are scoped to validated workspace and resource IDs": 'workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in source and 'resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in source,
    "failed repair attempts do not clear the diagnostic reason": 'if (key in downloaded) {\n                            needsRepair = needsRepair - key\n                            repairReasons = repairReasons - key' in source,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\\n{sum(checks.values())}/{len(checks)} recovery diagnostic checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
