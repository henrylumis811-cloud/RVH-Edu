from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
worker = source[source.index("class LibraryResourceDownloadWorker"):source.index("private fun authenticatedGet")]
recovery = source[source.index("private fun recoverPendingLibraryDownloads"):source.index("private fun authenticatedGet")]
checks = {
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "queue payload records its workspace": '.put("workspaceId", workspaceId)' in source,
    "startup performs workspace-scoped queue recovery": 'recoverPendingLibraryDownloads(context, workspaceId)' in source,
    "recovery validates workspace identifiers": 'workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in recovery,
    "recovery validates queue filename identifiers": 'queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))' in recovery,
    "recovery validates resource identifiers and versions": 'resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in recovery and 'version <= 0' in recovery,
    "foreign workspace queue records are ignored": 'payloadWorkspaceId != workspaceId' in recovery,
    "legacy records require exact WorkManager queue association": 'existing.none { "rvh-library-queue:$queueId" in it.tags }' in recovery,
    "unfinished work is not duplicated": 'existing.any { !it.state.isFinished }' in recovery,
    "recovered work requires network connectivity": 'setRequiredNetworkType(NetworkType.CONNECTED)' in recovery,
    "worker preserves queue on missing session": '?: return Result.retry()' in worker,
    "worker upgrades legacy queue records safely": 'queuedWorkspaceId.isBlank()' in worker and 'json.put("workspaceId", workspaceId)' in worker,
    "queue is removed only after verified success": worker.index('if (result.success)') < worker.index('queueFile.delete()') and 'queueFile.delete()' not in worker[worker.index('} else {'):],
    "worker no longer deletes queue on stop": 'override fun onStopped' not in worker,
    "explicit cancellation removes its matching queue file": 'activeWork.tags.firstOrNull { it.startsWith("rvh-library-queue:") }' in source and 'learning_download_queue/$queueId.json' in source,
    "recovery reports resumed jobs to the teacher": 'Resumed $recoveredQueueCount interrupted download(s).' in source,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\n{sum(checks.values())}/{len(checks)} queue recovery checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
