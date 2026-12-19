import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
db = (root / 'app/src/main/java/com/henrylumis/rvhgrader/core/database/RvhEduDatabase.kt').read_text()
gradle = (root / 'app/build.gradle.kts').read_text()
workflow = (root / '.github/workflows/android-build.yml').read_text()
checks = {
    'WAL enabled on shared helper': 'setWriteAheadLoggingEnabled(true)' in db,
    'SQLite busy timeout configured': 'PRAGMA busy_timeout = 5000' in db,
    'foreign-key enforcement retained': 'setForeignKeyConstraintsEnabled(true)' in db,
    'schema version unchanged to avoid destructive migration': 'private const val DB_VERSION = 12' in db,
    'release version remains newer than V180 baseline': bool(re.search(r'versionCode\s*=\s*(\d+)', gradle)) and int(re.search(r'versionCode\s*=\s*(\d+)', gradle).group(1)) > 162 and bool(re.search(r'versionName\s*=\s*"([^"]+)"', gradle)),
    'release artifact filename derives from current version': 'RVHEdu-${APP_VERSION_NAME}-release.apk' in workflow,
    'release artifact records current build metadata': 'RVH Edu version: ${APP_VERSION_NAME}' in workflow and 'RVH Edu version code: ${APP_VERSION_CODE}' in workflow,
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' - ' + label)
if not all(checks.values()):
    raise SystemExit(1)
print(f'SQLITE_BUSY_V180_OK ({len(checks)} checks)')
