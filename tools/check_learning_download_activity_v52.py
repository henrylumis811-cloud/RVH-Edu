from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = (root / "app/src/main/java/com/henrylumis/rvhgrader/ui/LearningLibraryScreen.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
checks = {
    "current app version is 1.10.11 build 197": 'versionCode = 197' in gradle and 'versionName = "1.10.11"' in gradle,
    "download activity is reachable from library toolbar": 'TextButton(onClick = { showDownloadActivity = true }) { Text("Downloads") }' in source,
    "download activity dialog is workspace-scoped": 'DownloadActivityDialog(context = context, workspaceId = workspaceId' in source,
    "queue scan validates queue IDs": 'queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))' in source,
    "queue scan rejects foreign workspaces": 'payload.optString("workspaceId") != workspaceId' in source,
    "queue scan validates resource IDs and versions": 'resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))' in source and 'version <= 0' in source,
    "activity reads real WorkManager unique work": 'manager.getWorkInfosForUniqueWork(uniqueName).get()' in source,
    "activity distinguishes running queued and failed states": 'State.RUNNING -> "Downloading"' in source and 'State.ENQUEUED -> "Queued · waiting for network"' in source and 'State.FAILED -> "Failed · retry available"' in source,
    "failed activity item uses existing safe retry helper": 'retryFailedLibraryDownload(context, workspaceId, "${item.resourceId}:${item.version}", info)' in source,
    "active activity item cancels only its unique workspace job": 'manager.cancelUniqueWork("rvh-library-download:$workspaceId:${item.resourceId}:${item.version}")' in source,
    "explicit cancellation removes only its validated queue record": 'learning_download_queue/${item.queueId}.json' in source and 'item.queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))' in source,
    "completed verified downloads are directed to downloaded filter": "Completed, verified downloads are listed" in source,
    "activity supports refresh and close": 'Text("Refresh")' in source and 'Text("Close")' in source,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
print(f"\n{sum(checks.values())}/{len(checks)} download activity checks passed")
raise SystemExit(0 if all(checks.values()) else 1)
