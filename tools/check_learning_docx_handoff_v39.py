from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
checks = {
    'external viewer launched for result': 'rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult())' in source and 'docxViewerLauncher.launch(Intent.createChooser' in source,
    'temporary handoff deleted when viewer returns': 'docxHandoffFile?.delete()\n        docxHandoffFile = null' in source,
    'launch failure removes temporary handoff': 'docxHandoffFile?.delete()\n                            docxHandoffFile = null' in source,
    'ZIP package entry scan is bounded': 'entryCount <= 4096' in source,
    'required Word package parts still required': 'hasContentTypes && hasMainDocument' in source,
    'archive entries scanned without extraction': 'val entries = zip.entries()' in source and 'ZipInputStream' not in source,
    'FileProvider grant remains present': 'FLAG_GRANT_READ_URI_PERMISSION' in source and 'ClipData.newUri' in source,
    'current app version is 1.10.11 build 197': 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' - ' + name)
print(f'RESULT: {sum(checks.values())}/{len(checks)} checks passed')
if not all(checks.values()):
    raise SystemExit(1)
