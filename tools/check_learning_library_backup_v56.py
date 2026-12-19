from pathlib import Path
root = Path(__file__).resolve().parents[1]
backup = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryBackup.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "backup format and workspace binding retained": 'RVH_LEARNING_BACKUP_1' in backup and 'manifest.optString("workspaceId") == workspaceId' in backup,
    "manifest version count bounded": 'versions.length() in 1..2000' in backup,
    "duplicate versions rejected": 'declaredKeys.add(key)' in backup,
    "resource IDs constrained": 'parts[0].matches(Regex("[A-Za-z0-9_-]{1,128}"))' in backup,
    "version identifiers canonical": 'parts[1] == numericVersion.toString()' in backup,
    "payload paths strictly shaped": 'parts.size == 4 && parts[0] == "payload"' in backup,
    "undeclared payload versions rejected": 'in declaredKeys' in backup,
    "unexpected archive entries rejected": 'Backup contains an unexpected payload path.' in backup,
    "notes required for every declared version": 'payload/$resourceId/v$version/content.rvh' in backup,
    "attachment IDs unique": 'declaredAssets.add(id)' in backup,
    "attachment size bounded": 'expectedSize in 1..(12L * 1024 * 1024)' in backup,
    "attachment SHA-256 format validated": 'expectedHash.matches(Regex("[a-fA-F0-9]{64}"))' in backup,
    "attachment content integrity checked": 'sha256(bytes).equals(expectedHash, true)' in backup,
    "undeclared attachments rejected": 'Backup contains an undeclared attachment.' in backup,
    "legacy no-manifest caches remain supported": 'if (assetManifestBytes != null)' in backup,
    "existing copies not overwritten": 'if (destination.exists()) continue' in backup,
    "restore uses device encryption": 'writeDeviceCache(java.io.File(staging, path.removePrefix(prefix)), bytes)' in backup,
    "atomic commit and rollback retained": 'staging.renameTo(destination)' in backup and 'committed.asReversed().forEach' in backup,
    "unsafe zip paths rejected": 'entry.name.split("/").any { it == ".." }' in backup,
}
for name, passed in checks.items(): print(("PASS " if passed else "FAIL ") + name)
assert all(checks.values()), "Learning Library backup restore hardening regression failure"
print(f"{len(checks)} learning-library backup restore hardening checks passed")
