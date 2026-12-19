from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
manifest = (root / 'app/src/main/AndroidManifest.xml').read_text()
paths = (root / 'app/src/main/res/xml/file_paths.xml').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
checks = {
    'DOCX identified by MIME type and extension': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' in source and 'endsWith(".docx", true)' in source,
    'DOCX ZIP package signature checked': 'bytes[0] == 0x50.toByte()' in source and 'bytes[1] == 0x4b.toByte()' in source,
    'required Word package parts checked': '[Content_Types].xml' in source and 'word/document.xml' in source,
    'archive inspected without extracting entries': 'ZipFile(file)' in source and 'ZipInputStream' not in source,
    'verified bytes handed off through FileProvider': 'FileProvider.getUriForFile' in source and 'fileprovider' in manifest,
    'read permission and ClipData granted': 'FLAG_GRANT_READ_URI_PERMISSION' in source and 'ClipData.newUri' in source,
    'explicit external-viewer warning shown': 'receiving app may keep its own copy' in source,
    'DOCX handoff cache path scoped': 'path="docx-handoff/"' in paths,
    'handoff file deleted on dialog disposal': 'docxHandoffFile?.delete()' in source,
    'current app version is 1.10.11 build 197': 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' - ' + name)
print(f'RESULT: {sum(checks.values())}/{len(checks)} checks passed')
if not all(checks.values()):
    raise SystemExit(1)
