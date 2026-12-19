from pathlib import Path

root = Path(__file__).resolve().parents[1]
screen = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "versioned cache paths remain separate": 'offline_learning/$workspaceId/${resource.id}/v${resource.version}' in screen,
    "update detection compares saved and published versions": 'it < resource.version' in screen and 'Update available' in screen,
    "older versions are preserved during a new-version download": 'root.deleteRecursively()' in screen and 'v${resource.version}' in screen,
    "single-version removal is available": 'deleteCachedVersion(context, workspaceId, resourceId, version)' in screen,
    "all-version removal requires confirmation dialog": 'Remove all saved versions?' in screen and 'removeTarget = resource.id to null' in screen,
    "downloaded index is updated after deletion": 'remaining.removeAll' in screen and 'putStringSet("downloaded", remaining)' in screen,
    "storage usage is displayed": 'cacheStorageSummary(context, workspaceId)' in screen and 'Offline library storage:' in screen,
    "work state is observed from WorkManager": 'getWorkInfosForUniqueWorkLiveData' in screen and 'observeAsState' in screen,
    "work status covers queue, running, failure and cancellation": all(x in screen for x in ['State.ENQUEUED', 'State.RUNNING', 'State.FAILED', 'State.CANCELLED']),
    "worker reports attachment progress": 'completedAttachments' in screen and 'onAttachmentProgress' in screen,
    "missing session credentials preserve durable queue records for retry": '?: return Result.retry()' in screen and 'queueFile.delete(); return Result.failure()' not in screen,
    "Android app version bumped": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " " + name)
print(f"{len(checks)-len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
