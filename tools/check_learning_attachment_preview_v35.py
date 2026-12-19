from pathlib import Path
root = Path(__file__).resolve().parents[1]
screen = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "draft asset metadata includes SHA-256": "private data class DraftAsset(val id: String, val filename: String, val mediaType: String, val byteSize: Long, val sha256: String" in screen,
    "draft detail parses SHA-256": 'a.optString("sha256")' in screen,
    "teacher workspace exposes preview action": 'Text("Preview")' in screen and 'previewAsset = asset' in screen,
    "preview fetch uses authenticated asset endpoint": '/learning-resources/$resourceId/assets/${asset.id}' in screen and 'authenticatedGet(url, token)' in screen,
    "preview verifies byte length and digest": 'bytes.size.toLong() == asset.byteSize' in screen and 'digest.equals(asset.sha256, true)' in screen,
    "PDF preview validates signature and uses PdfRenderer": '"%PDF-"' in screen and 'PdfRenderer(fd)' in screen,
    "image preview validates JPEG and PNG signatures": 'isPng' in screen and 'isJpeg' in screen and 'BitmapFactory.decodeByteArray' in screen,
    "temporary PDF file is removed on disposal": 'tempFile?.delete()' in screen,
    "network and file preparation run off the UI thread": "withContext(Dispatchers.IO)" in screen[screen.index("private fun DraftAttachmentPreviewDialog("):screen.index("private fun OfflinePdfDialog(")],
    "preview limits attachment size": '12L * 1024 * 1024' in screen,
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for label, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}: {label}")
print(f"{sum(checks.values())}/{len(checks)} checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
