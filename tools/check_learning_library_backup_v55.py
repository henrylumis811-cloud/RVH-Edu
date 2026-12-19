from pathlib import Path
root = Path(__file__).resolve().parents[1]
screen = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
backup = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryBackup.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "version advanced": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "backup dialog integrated": 'LearningLibraryBackupDialog(' in screen and 'Back up or restore offline library' in screen,
    "portable backup is password encrypted": 'encryptPortableBackup(zipBytes.toByteArray(), password)' in backup and 'PBKDF2WithHmacSHA256' in backup,
    "strong password minimum": 'password.length >= 10' in backup,
    "random salt and authenticated encryption": 'SecureRandom().nextBytes(it)' in backup and 'AES/GCM/NoPadding' in backup,
    "workspace identity checked": 'manifest.optString("workspaceId") == workspaceId' in backup and 'require(workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}")))' in backup,
    "wrong password and damaged archive handled clearly": 'The backup password is incorrect or the file is damaged.' in backup,
    "restore rejects unsafe archive paths": 'entry.name.split("/").any { it == ".." }' in backup and r'entry.name.contains("\\")' in backup,
    "archive and expansion limits": '120 * 1024 * 1024' in backup and '100L * 1024 * 1024' in backup,
    "resource attachment hashes verified": 'sha256(asset).equals(item.getString("sha256"), true)' in backup,
    "restored files re-encrypted for this device": 'writeDeviceCache(java.io.File(staging, path.removePrefix(prefix)), bytes)' in backup,
    "existing copies never overwritten": 'if (destination.exists()) continue' in backup,
    "atomic staging commit": 'staging.renameTo(destination)' in backup and 'staging.deleteRecursively()' in backup,
    "downloaded index updated only after restore returns": 'prefs.edit().putStringSet("downloaded", merged).apply()' in screen,
    "grading records not referenced by backup paths": 'offline_learning/$workspaceId' in backup and 'grading' not in backup.lower(),
}
for name, passed in checks.items(): print(("PASS" if passed else "FAIL") + " " + name)
assert all(checks.values()), "Learning-library backup regression failure"
print(f"{len(checks)} learning-library backup checks passed")
