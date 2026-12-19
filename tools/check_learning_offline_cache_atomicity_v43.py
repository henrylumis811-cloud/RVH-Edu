from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt').read_text()
start = source.index('private fun cacheLibraryResource(')
end = source.index('/** Executes downloads outside the screen lifecycle.', start)
block = source[start:end]
checks = {
    'download uses a unique staging directory': '.staging' in block and 'UUID.randomUUID()' in block,
    'existing cache is not deleted at download start': 'root.deleteRecursively()' not in block,
    'content is written to staging': 'java.io.File(staging, "content.rvh")' in block,
    'attachments are written to staging': 'java.io.File(staging, "${asset.id}.rvh")' in block,
    'asset hashes are verified before acknowledgement': block.index('if (!digest.equals(asset.sha256') < block.index('authenticatedPost('),
    'server acknowledgement precedes cache replacement': block.index('authenticatedPost(') < block.index('root.renameTo(backup)'),
    'prior cache is moved to backup before commit': 'root.renameTo(backup)' in block and 'oldCacheMoved = true' in block,
    'staging directory is renamed into final cache': 'staging.renameTo(root)' in block,
    'failed commit restores the previous cache': 'if (oldCacheMoved && !root.exists()) backup.renameTo(root)' in block,
    'failed downloads discard only staging data': 'staging.deleteRecursively()' in block and 'root.deleteRecursively()' not in block,
    'app version advanced': 'versionCode = 197' in (root / 'app/build.gradle.kts').read_text() and 'versionName = "1.10.11"' in (root / 'app/build.gradle.kts').read_text(),
}
for label, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + label)
print(f'\n{sum(checks.values())}/{len(checks)} checks passed')
raise SystemExit(0 if all(checks.values()) else 1)
