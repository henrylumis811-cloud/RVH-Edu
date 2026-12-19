from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
start = source.index("private fun cachedAttachmentsAreValid(")
end = source.index("private fun reconcileDownloadedCache(", start)
verify = source[start:end]
download_start = source.index("private fun cacheLibraryResource(")
download_end = source.index("private fun authenticatedGet(", download_start)
download = source[download_start:download_end]
checks = {
    "download persists encrypted local attachment manifest": '"assets.rvh"' in download and 'writeEncrypted(context' in download and 'cachedAssetManifest' in download,
    "manifest stores asset identifier, expected byte size and SHA-256": all(x in download for x in ['"id"', '"byteSize"', '"sha256"']),
    "manifest is encrypted before it reaches disk": 'writeEncrypted(context, java.io.File(staging, "assets.rvh")' in download,
    "legacy caches without a manifest remain compatible": 'if (!manifestFile.exists()) return true' in verify,
    "manifest itself is decrypted and authenticated": 'decryptCachedBytes(manifestFile)' in verify,
    "asset IDs are constrained before filesystem use": 'Regex("[A-Za-z0-9_-]{1,128}")' in verify,
    "asset size is bounded to the download limit": 'expectedSize !in 1..(12L * 1024 * 1024)' in verify,
    "SHA-256 metadata must be well formed": 'Regex("[a-f0-9]{64}")' in verify,
    "missing and truncated attachments fail validation": '!encryptedAsset.isFile || encryptedAsset.length() <= 12L' in verify,
    "encrypted attachment must successfully decrypt": 'val plain = decryptCachedBytes(encryptedAsset)' in verify,
    "decrypted size is checked": 'plain.size.toLong() != expectedSize' in verify,
    "decrypted content SHA-256 is checked": 'actualHash.equals(expectedHash, ignoreCase = true)' in verify,
    "reconciliation checks attachments alongside notes": 'inspectCachedAttachmentReason(directory)' in source,
    "cache reconciliation does not delete suspect files": 'delete' not in verify.lower(),
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\n{sum(checks.values())}/{len(checks)} checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
