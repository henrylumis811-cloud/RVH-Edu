from pathlib import Path

source = Path(__file__).parents[1] / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt"
text = source.read_text(encoding="utf-8")
checks = {
    "PDF rendering uses Android PdfRenderer": "PdfRenderer(fd)" in text,
    "cached PDF is decrypted with Android Keystore AES-GCM": "Cipher.DECRYPT_MODE, offlineCacheKey()" in text,
    "PDF file signature is validated before rendering": '"%PDF-"' in text,
    "PDF page navigation is present": "NavigateBefore" in text and "NavigateNext" in text,
    "temporary decrypted PDF is deleted on disposal": "tempFile?.delete()" in text,
    "PDF descriptor is read-only": "ParcelFileDescriptor.MODE_READ_ONLY" in text,
    "worker checks cancellation between attachments": "if (shouldStop()) return fail(\"Download cancelled.\")" in text,
    "worker preserves queued metadata on interruption": "override fun onStopped()" not in text and "queueFile.delete()" in text,
    "explicit cancellation removes only its matching queue record": 'activeWork.tags.firstOrNull { it.startsWith("rvh-library-queue:") }' in text and 'learning_download_queue/$queueId.json' in text,
    "resource cancellation targets its unique work name": 'cancelUniqueWork("rvh-library-download:$workspaceId:$key")' in text,
    "PDF controls are limited to PDF attachments": 'it.filename.endsWith(".pdf", true)' in text,
}
for label, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'} {label}")
if not all(checks.values()):
    raise SystemExit(1)
