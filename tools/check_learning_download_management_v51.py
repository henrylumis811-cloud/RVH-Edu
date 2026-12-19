from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
helper = source[source.index("private fun retryFailedLibraryDownload"):source.index("private fun recoverPendingLibraryDownloads")]
checks = {
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "failed downloads expose a retry control": 'if (failedWorkInfo != null) TextButton' in source and 'Text("Retry download")' in source,
    "retry only accepts terminal failed work": 'failedWork.state != androidx.work.WorkInfo.State.FAILED' in helper,
    "retry validates workspace identifier": 'workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in helper,
    "retry validates durable queue identifier": 'it.matches(Regex("[A-Za-z0-9-]{1,64}"))' in helper,
    "retry verifies workspace and resource identity": 'payloadWorkspace != workspaceId' in helper and '"$id:$version" != resourceKey' in helper,
    "retry reuses the original queue payload": 'failedWork.tags.firstOrNull { it.startsWith("rvh-library-queue:") }' in helper and 'queueFile.readText(Charsets.UTF_8)' in helper,
    "retry preserves network constraint and backoff": 'setRequiredNetworkType(NetworkType.CONNECTED)' in helper and 'BackoffPolicy.EXPONENTIAL' in helper,
    "retry replaces only the unique failed job": 'enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)' in helper,
    "retry does not create or delete queue files": 'UUID.randomUUID' not in helper and 'queueFile.delete()' not in helper,
    "retry leaves existing offline copies intact": 'existing offline copy is kept until the new copy is verified' in helper,
    "failure text is bounded for the teacher": '.take(180)' in source,
    "cancellation remains explicit and scoped": 'workManager.cancelUniqueWork("rvh-library-download:$workspaceId:$key")' in source,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\n{sum(checks.values())}/{len(checks)} download management checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
