from pathlib import Path
root = Path(__file__).resolve().parents[1]
ui = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
server = (root / 'server/src/routes/learning-resources.ts').read_text()
checks = {
    'Android document picker is wired': 'ActivityResultContracts.OpenDocument()' in ui,
    'PDF DOCX JPEG PNG picker filters': all(x in ui for x in ['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', 'image/jpeg', 'image/png']),
    'Upload requires HTTPS': 'if (!base.startsWith("https://")) return false to "RVH Central must use HTTPS."' in ui,
    'Upload sends bearer authentication': 'setRequestProperty("Authorization", "Bearer $token")' in ui,
    'Upload sends original filename metadata': 'setRequestProperty("X-File-Name", name)' in ui,
    'Upload is bounded to 12 MiB on client': 'total > 12 * 1024 * 1024' in ui,
    'Upload targets versioned resource asset endpoint': '/learning-resources/$resourceId/assets' in ui,
    'Server independently checks editor permission': 'if (!canEdit(role)) return reply.code(404)' in server,
    'Server checks content signatures': "bytes.subarray(0,5).toString('ascii') === '%PDF-'" in server and 'bytes.subarray(0,8).equals' in server,
    'Server locks reviewed and approved versions': "!['not_submitted','changes_requested'].includes(current.review_status)" in server,
    'Server cleans up rejected uploaded bytes': "await rm(storagePath, { force: true })" in server,
    'Version bumped': 'versionCode = 197' in (root / 'app/build.gradle.kts').read_text() and 'versionName = "1.10.11"' in (root / 'app/build.gradle.kts').read_text(),
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + name)
print(f'{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
