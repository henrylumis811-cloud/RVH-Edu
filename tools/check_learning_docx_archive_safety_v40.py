from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
checks = {
    'DOCX uses dedicated archive validator': 'validateDocxPackage(file)' in source,
    'archive entry count remains bounded': 'entryCount <= 4096' in source,
    'duplicate package names rejected': 'names.add(name)' in source and 'duplicate package entries' in source,
    'absolute and traversal paths rejected': 'normalizedName.startsWith(\'/\')' in source and 'it == ".."' in source,
    'per-entry expanded size bounded': 'uncompressed <= 64L * 1024L * 1024L' in source,
    'total expanded size bounded with overflow checking': 'Math.addExact(totalUncompressedBytes, uncompressed)' in source and 'totalUncompressedBytes <= 128L * 1024L * 1024L' in source,
    'extreme compression ratios rejected': 'uncompressed <= compressed * 200L' in source,
    'required Word parts remain required': 'hasContentTypes && hasMainDocument' in source,
    'current app version is 1.10.11 build 197': 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' - ' + name)
print(f'RESULT: {sum(checks.values())}/{len(checks)} checks passed')
if not all(checks.values()):
    raise SystemExit(1)
