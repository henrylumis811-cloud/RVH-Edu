package com.henrylumis.rvhgrader.ui

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipFile
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private data class LibraryAsset(val id: String, val filename: String, val mediaType: String, val byteSize: Long, val sha256: String)
private data class LibraryResource(val id: String, val title: String, val type: String, val audience: String, val version: Int, val body: String, val assets: List<LibraryAsset>, val frameworkId: String = "", val levelId: String = "", val subjectId: String = "", val topicId: String = "" )
private data class CurriculumOption(val id: String, val name: String, val code: String = "")
private data class CurriculumSubject(val id: String, val name: String, val levelId: String)
private data class CurriculumTopic(val id: String, val title: String, val subjectId: String)
private data class CurriculumData(val frameworks: List<CurriculumOption> = emptyList(), val levels: List<CurriculumOption> = emptyList(), val subjects: List<CurriculumSubject> = emptyList(), val topics: List<CurriculumTopic> = emptyList(), val message: String = "")
private data class LibraryLoad(val resources: List<LibraryResource> = emptyList(), val message: String = "", val nextCursor: String? = null, val hasMore: Boolean = false)
private data class DraftSummary(val id: String, val title: String, val status: String, val version: Int, val reviewStatus: String, val reviewNote: String)
private data class DraftAsset(val id: String, val filename: String, val mediaType: String, val byteSize: Long, val sha256: String = "")
private data class DraftDetail(val id: String, val title: String, val body: String, val version: Int, val status: String, val reviewStatus: String, val reviewNote: String, val assets: List<DraftAsset> = emptyList())
private data class DownloadActivityItem(val queueId: String, val resourceId: String, val title: String, val version: Int, val workInfo: androidx.work.WorkInfo?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningLibraryScreen(apiBase: String, workspaceId: String, token: String, canAuthor: Boolean = false, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(workspaceId) { context.getSharedPreferences("rvh_offline_library_$workspaceId", Context.MODE_PRIVATE) }
    var state by remember { mutableStateOf(LibraryLoad(message = "Loading published learning materials…")) }
    var busy by remember { mutableStateOf(false) }
    var activeDownload by remember { mutableStateOf<String?>(null) }
    var downloaded by remember { mutableStateOf(prefs.getStringSet("downloaded", emptySet())?.toSet() ?: emptySet()) }
    var needsRepair by remember { mutableStateOf(emptySet<String>()) }
    var repairReasons by remember { mutableStateOf(emptyMap<String, String>()) }
    var reading by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf("") }
    var pdfRequest by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var removeTarget by remember { mutableStateOf<Pair<String, Int?>?>(null) }
    var storageSummary by remember { mutableStateOf(cacheStorageSummary(context, workspaceId)) }
    var showCleanupConfirm by remember { mutableStateOf(false) }
    var storageMaintenanceMessage by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var curriculum by remember { mutableStateOf(CurriculumData()) }
    var selectedFramework by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf("") }
    var frameworkMenu by remember { mutableStateOf(false) }
    var levelMenu by remember { mutableStateOf(false) }
    var subjectMenu by remember { mutableStateOf(false) }
    var topicMenu by remember { mutableStateOf(false) }
    var showAuthoring by remember { mutableStateOf(false) }
    var showDraftWorkspace by remember { mutableStateOf(false) }
    var showDownloadActivity by remember { mutableStateOf(false) }
    var showStorageDetails by remember { mutableStateOf(false) }
    var showLibraryBackup by remember { mutableStateOf(false) }
    var selectedStorageKeys by remember(workspaceId) { mutableStateOf(emptySet<String>()) }
    var showBulkStorageConfirm by remember { mutableStateOf(false) }
    val bookmarkPrefs = remember(workspaceId) { context.getSharedPreferences("rvh_library_bookmarks_$workspaceId", Context.MODE_PRIVATE) }
    var bookmarked by remember { mutableStateOf(bookmarkPrefs.getStringSet("resource_ids", emptySet())?.toSet() ?: emptySet()) }
    val visibleResources = remember(state.resources, searchQuery, selectedFilter, downloaded, needsRepair, bookmarked, selectedFramework, selectedLevel, selectedSubject, selectedTopic) {
        state.resources.filter { resource ->
            val query = searchQuery.trim()
            val matchesQuery = query.isBlank() || resource.title.contains(query, true) || resource.type.contains(query, true) || resource.audience.contains(query, true) || resource.body.contains(query, true)
            val isSaved = "${resource.id}:${resource.version}" in downloaded
            val hasOlderCopy = downloaded.any { key -> key.substringBeforeLast(":", "") == resource.id && (key.substringAfterLast(":", "").toIntOrNull() ?: Int.MAX_VALUE) < resource.version }
            val matchesFilter = when (selectedFilter) {
                "Bookmarked" -> resource.id in bookmarked
                "Downloaded" -> isSaved
                "Needs repair" -> "${resource.id}:${resource.version}" in needsRepair
                "Updates" -> hasOlderCopy && !isSaved
                else -> true
            }
            val matchesCurriculum = (selectedFramework.isBlank() || resource.frameworkId == selectedFramework) &&
                (selectedLevel.isBlank() || resource.levelId == selectedLevel) &&
                (selectedSubject.isBlank() || resource.subjectId == selectedSubject) &&
                (selectedTopic.isBlank() || resource.topicId == selectedTopic)
            matchesQuery && matchesFilter && matchesCurriculum
        }
    }

    fun refresh() {
        scope.launch {
            busy = true
            state = withContext(Dispatchers.IO) { fetchOfflineManifest(apiBase, workspaceId, token) }
            curriculum = withContext(Dispatchers.IO) { fetchCurriculum(apiBase, token, selectedFramework.ifBlank { null }) }
            if (selectedFramework.isBlank() && curriculum.frameworks.isNotEmpty()) selectedFramework = curriculum.frameworks.first().id
            busy = false
        }
    }
    LaunchedEffect(apiBase, workspaceId, token) { refresh() }
    LaunchedEffect(workspaceId) {
        // Re-enqueue durable queue records whose WorkManager job was lost, cancelled
        // by process/device interruption, or ended after a transient failure.
        // The queue payload is retained until a verified cache commit succeeds.
        val recoveredQueueCount = withContext(Dispatchers.IO) {
            recoverPendingLibraryDownloads(context, workspaceId)
        }
        if (recoveredQueueCount > 0) {
            storageMaintenanceMessage = "Resumed $recoveredQueueCount interrupted download(s). They will continue when a network connection is available."
        }
        // SharedPreferences can outlive files after storage cleanup, restore, or a
        // partially completed older download. Never advertise a missing/corrupt
        // notes cache as available offline.
        val savedBeforeCheck = prefs.getStringSet("downloaded", emptySet())?.toSet() ?: emptySet()
        val inspection = withContext(Dispatchers.IO) {
            reconcileDownloadedCache(context, workspaceId, savedBeforeCheck)
        }
        val reconciled = inspection.first
        needsRepair = inspection.second.keys
        repairReasons = inspection.second
        if (reconciled != downloaded) {
            prefs.edit().putStringSet("downloaded", reconciled).apply()
            downloaded = reconciled
        }
        storageSummary = withContext(Dispatchers.IO) { cacheStorageSummary(context, workspaceId) }
    }
    LaunchedEffect(downloaded) { storageSummary = withContext(Dispatchers.IO) { cacheStorageSummary(context, workspaceId) } }

    if (showCleanupConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanupConfirm = false },
            title = { Text("Clean abandoned download workspaces?") },
            text = { Text("RVH will remove only staging folders that have had no file activity for at least 24 hours. If any download queue file exists, cleanup is skipped. Saved resources and recovery backups are never removed.") },
            confirmButton = { TextButton(onClick = {
                showCleanupConfirm = false
                scope.launch {
                    val result = withContext(Dispatchers.IO) { cleanupAbandonedStaging(context, workspaceId) }
                    storageSummary = withContext(Dispatchers.IO) { cacheStorageSummary(context, workspaceId) }
                    storageMaintenanceMessage = result.message
                    state = state.copy(message = result.message)
                }
            }) { Text("Clean safely") } },
            dismissButton = { TextButton(onClick = { showCleanupConfirm = false }) { Text("Cancel") } }
        )
    }

    removeTarget?.let { target ->
        val allVersions = target.second == null
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(if (allVersions) "Remove all saved versions?" else "Remove downloaded version?") },
            text = { Text(if (allVersions) "All offline copies of this resource will be removed from this device. The published resource and your grading records will not be affected." else "This offline copy will be removed from this device. Other saved versions will remain.") },
            confirmButton = { TextButton(onClick = {
                val resourceId = target.first
                val version = target.second
                val removed = if (version == null) deleteCachedResource(context, workspaceId, resourceId) else deleteCachedVersion(context, workspaceId, resourceId, version)
                if (removed) {
                    val remaining = prefs.getStringSet("downloaded", emptySet())?.toMutableSet() ?: mutableSetOf()
                    remaining.removeAll { key -> key.substringBeforeLast(":", "") == resourceId && (version == null || key.substringAfterLast(":", "").toIntOrNull() == version) }
                    prefs.edit().putStringSet("downloaded", remaining).apply()
                    downloaded = remaining.toSet()
                    needsRepair = needsRepair.filterNot { key -> key.substringBeforeLast(":", "") == resourceId && (version == null || key.substringAfterLast(":", "").toIntOrNull() == version) }.toSet()
                    repairReasons = repairReasons.filterKeys { key -> key.substringBeforeLast(":", "") != resourceId || (version != null && key.substringAfterLast(":", "").toIntOrNull() != version) }
                    storageSummary = cacheStorageSummary(context, workspaceId)
                    state = state.copy(message = "Offline copy removed. Your online resource remains unchanged.")
                } else state = state.copy(message = "Could not remove the selected offline copy.")
                removeTarget = null
            }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Keep") } }
        )
    }

    if (showStorageDetails) {
        val usageRows = remember(workspaceId, storageSummary.totalBytes, downloaded) {
            cacheResourceUsage(context, workspaceId, downloaded)
        }
        val availableKeys = usageRows.map { "${it.resourceId}:${it.version}" }.toSet()
        val selectedKeys = selectedStorageKeys.intersect(availableKeys)
        val selectedBytes = usageRows.filter { "${it.resourceId}:${it.version}" in selectedKeys }.sumOf { it.bytes }
        AlertDialog(
            onDismissRequest = { showStorageDetails = false },
            title = { Text("Offline storage details") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Storage is grouped by saved resource and version. Removing a copy affects only this device; published materials and grading records stay unchanged.", style = MaterialTheme.typography.bodySmall)
                    if (usageRows.isEmpty()) Text("No saved offline resources.", style = MaterialTheme.typography.bodyMedium)
                    else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${selectedKeys.size} selected · ${formatStorageBytes(selectedBytes)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { selectedStorageKeys = if (selectedKeys.size == availableKeys.size) emptySet() else availableKeys }) { Text(if (selectedKeys.size == availableKeys.size) "Clear" else "Select all") }
                        }
                    }
                    usageRows.forEach { row ->
                        val key = "${row.resourceId}:${row.version}"
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = key in selectedKeys, onCheckedChange = { checked -> selectedStorageKeys = if (checked) selectedKeys + key else selectedKeys - key })
                            Column(Modifier.weight(1f)) {
                                Text(row.resourceId, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Version ${row.version} · ${formatStorageBytes(row.bytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { showStorageDetails = false; selectedStorageKeys = emptySet(); removeTarget = row.resourceId to row.version }) { Text("Remove") }
                        }
                    }
                }
            },
            confirmButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showStorageDetails = false; selectedStorageKeys = emptySet() }) { Text("Done") }
                    TextButton(onClick = { showBulkStorageConfirm = true }, enabled = selectedKeys.isNotEmpty()) { Text("Remove selected") }
                }
            }
        )
    }

    if (showBulkStorageConfirm) {
        val currentRows = cacheResourceUsage(context, workspaceId, downloaded)
        val selectedRows = currentRows.filter { "${it.resourceId}:${it.version}" in selectedStorageKeys }
        val estimate = selectedRows.sumOf { it.bytes }
        AlertDialog(
            onDismissRequest = { showBulkStorageConfirm = false },
            title = { Text("Remove selected offline copies?") },
            text = { Text("${selectedRows.size} saved version(s) will be removed from this device. Estimated space to recover: ${formatStorageBytes(estimate)}. Published materials, other versions, recovery backups and grading records will not be removed.") },
            confirmButton = { TextButton(onClick = {
                showBulkStorageConfirm = false
                val currentSaved = prefs.getStringSet("downloaded", emptySet())?.toMutableSet() ?: mutableSetOf()
                var removedCount = 0
                var removedBytes = 0L
                selectedRows.forEach { row ->
                    val key = "${row.resourceId}:${row.version}"
                    if (key in currentSaved && deleteCachedVersion(context, workspaceId, row.resourceId, row.version)) {
                        currentSaved.remove(key)
                        removedCount++
                        removedBytes += row.bytes
                        needsRepair = needsRepair - key
                        repairReasons = repairReasons - key
                    }
                }
                prefs.edit().putStringSet("downloaded", currentSaved).apply()
                downloaded = currentSaved.toSet()
                selectedStorageKeys = emptySet()
                storageSummary = cacheStorageSummary(context, workspaceId)
                state = state.copy(message = if (removedCount > 0) "Removed $removedCount offline version(s); approximately ${formatStorageBytes(removedBytes)} recovered. Online materials and grading records remain unchanged." else "No selected offline copies could be removed.")
            }) { Text("Remove copies") } },
            dismissButton = { TextButton(onClick = { showBulkStorageConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showLibraryBackup) {
        LearningLibraryBackupDialog(
            workspaceId = workspaceId,
            downloadedKeys = downloaded,
            onDismiss = { showLibraryBackup = false },
            onRestored = { restoredKeys, message ->
                val merged = (prefs.getStringSet("downloaded", emptySet())?.toMutableSet() ?: mutableSetOf()).apply { addAll(restoredKeys) }
                prefs.edit().putStringSet("downloaded", merged).apply()
                downloaded = merged.toSet()
                needsRepair = needsRepair - restoredKeys
                repairReasons = repairReasons - restoredKeys
                storageSummary = cacheStorageSummary(context, workspaceId)
                state = state.copy(message = message)
                showLibraryBackup = false
            }
        )
    }

    if (showDownloadActivity) {
        DownloadActivityDialog(context = context, workspaceId = workspaceId, onDismiss = { showDownloadActivity = false }, onMessage = { state = state.copy(message = it) })
    }

    if (showDraftWorkspace) {
        LearningResourceDraftWorkspaceDialog(
            apiBase = apiBase, workspaceId = workspaceId, token = token,
            onDismiss = { showDraftWorkspace = false },
            onChanged = { message -> state = state.copy(message = message); refresh() }
        )
    }

    if (showAuthoring) {
        LearningResourceAuthoringDialog(
            apiBase = apiBase, workspaceId = workspaceId, token = token, curriculum = curriculum,
            onDismiss = { showAuthoring = false },
            onCreated = { message -> showAuthoring = false; state = state.copy(message = message) }
        )
    }

    if (reading != null) {
        AlertDialog(onDismissRequest = { reading = null }, confirmButton = { TextButton(onClick = { reading = null }) { Text("Close") } }, title = { Text("Offline resource") }, text = { Text(reading.orEmpty()) })
    }
    pdfRequest?.let { request ->
        OfflinePdfDialog(
            context = context,
            workspaceId = workspaceId,
            resourceId = request.first,
            version = request.second.toIntOrNull() ?: 0,
            assetId = request.third,
            onDismiss = { pdfRequest = null }
        )
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Learning library") },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            actions = {
                TextButton(onClick = { showDownloadActivity = true }) { Text("Downloads") }
                if (canAuthor) {
                    TextButton(onClick = { showDraftWorkspace = true }) { Text("My materials") }
                    IconButton(onClick = { showAuthoring = true }, enabled = curriculum.frameworks.isNotEmpty()) { Icon(Icons.Filled.Add, contentDescription = "Create learning material") }
                }
                IconButton(onClick = { refresh() }, enabled = !busy) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh library") }
            }
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Published learning materials", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Downloads are encrypted and kept inside RVH Edu's private app storage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Offline library storage: ${formatStorageBytes(storageSummary.totalBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { showStorageDetails = true }) { Text("View storage by resource and manage copies") }
                            TextButton(onClick = { showLibraryBackup = true }) { Text("Back up or restore offline library") }
                            Text("${storageSummary.savedVersions} saved version(s) · ${storageSummary.temporaryDirectories} temporary workspace(s) (${formatStorageBytes(storageSummary.temporaryBytes)})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Only abandoned staging folders can be cleaned. Recovery backups and saved resources are always preserved.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (storageSummary.temporaryDirectories > 0) {
                                OutlinedButton(onClick = { showCleanupConfirm = true }) { Icon(Icons.Filled.Storage, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Clean abandoned downloads") }
                            }
                            if (storageMaintenanceMessage.isNotBlank()) Text(storageMaintenanceMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            item {
                Text("Browse by curriculum", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                ExposedDropdownMenuBox(expanded = frameworkMenu, onExpandedChange = { frameworkMenu = !frameworkMenu }) {
                    OutlinedTextField(value = curriculum.frameworks.firstOrNull { it.id == selectedFramework }?.name ?: "Choose curriculum", onValueChange = {}, readOnly = true, label = { Text("Curriculum") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = frameworkMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = frameworkMenu, onDismissRequest = { frameworkMenu = false }) {
                        curriculum.frameworks.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = {
                            selectedFramework = option.id; selectedLevel = ""; selectedSubject = ""; selectedTopic = ""; frameworkMenu = false
                            scope.launch { curriculum = withContext(Dispatchers.IO) { fetchCurriculum(apiBase, token, option.id) } }
                        }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = levelMenu, onExpandedChange = { levelMenu = !levelMenu }) {
                    OutlinedTextField(value = curriculum.levels.firstOrNull { it.id == selectedLevel }?.name ?: "All classes / levels", onValueChange = {}, readOnly = true, label = { Text("Class / level") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
                        DropdownMenuItem(text = { Text("All classes / levels") }, onClick = { selectedLevel = ""; selectedSubject = ""; selectedTopic = ""; levelMenu = false })
                        curriculum.levels.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = { selectedLevel = option.id; selectedSubject = ""; selectedTopic = ""; levelMenu = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = subjectMenu, onExpandedChange = { subjectMenu = !subjectMenu }) {
                    OutlinedTextField(value = curriculum.subjects.firstOrNull { it.id == selectedSubject }?.name ?: "All subjects", onValueChange = {}, readOnly = true, label = { Text("Subject") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = subjectMenu, onDismissRequest = { subjectMenu = false }) {
                        DropdownMenuItem(text = { Text("All subjects") }, onClick = { selectedSubject = ""; selectedTopic = ""; subjectMenu = false })
                        curriculum.subjects.filter { selectedLevel.isBlank() || it.levelId == selectedLevel }.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = { selectedSubject = option.id; selectedTopic = ""; subjectMenu = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = topicMenu, onExpandedChange = { topicMenu = !topicMenu }) {
                    OutlinedTextField(value = curriculum.topics.firstOrNull { it.id == selectedTopic }?.title ?: "All topics", onValueChange = {}, readOnly = true, label = { Text("Topic") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = topicMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = topicMenu, onDismissRequest = { topicMenu = false }) {
                        DropdownMenuItem(text = { Text("All topics") }, onClick = { selectedTopic = ""; topicMenu = false })
                        curriculum.topics.filter { selectedSubject.isBlank() || it.subjectId == selectedSubject }.forEach { option -> DropdownMenuItem(text = { Text(option.title) }, onClick = { selectedTopic = option.id; topicMenu = false }) }
                    }
                }
                TextButton(onClick = { selectedLevel = ""; selectedSubject = ""; selectedTopic = ""; selectedFilter = "All"; searchQuery = "" }) { Text("Clear curriculum and search filters") }
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search learning materials") },
                    singleLine = true
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Bookmarked", "Downloaded", "Needs repair", "Updates").forEach { filter ->
                        FilterChip(selected = selectedFilter == filter, onClick = { selectedFilter = filter }, label = { Text(filter) })
                    }
                }
            }
            if (state.resources.isEmpty()) item { Text(state.message.ifBlank { "No published resources are available in this workspace yet." }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else if (visibleResources.isEmpty()) item { Text("No resources match this search or filter.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(visibleResources, key = { "${it.id}:${it.version}" }) { resource ->
                val key = "${resource.id}:${resource.version}"
                val isDownloaded = key in downloaded
                val repairRequired = key in needsRepair
                val olderVersions = downloaded.mapNotNull { saved ->
                    val parts = saved.split(":")
                    if (parts.size == 2 && parts[0] == resource.id) parts[1].toIntOrNull() else null
                }.filter { it < resource.version }
                val workManager = remember(context) { WorkManager.getInstance(context) }
                val workInfos by remember(workManager, workspaceId, key) { workManager.getWorkInfosForUniqueWorkLiveData("rvh-library-download:$workspaceId:$key") }.observeAsState(emptyList())
                val activeWork = workInfos.firstOrNull { !it.state.isFinished }
                val workInfo = activeWork ?: workInfos.lastOrNull()
                val failedWorkInfo = workInfo?.takeIf { it.state == androidx.work.WorkInfo.State.FAILED }
                LaunchedEffect(workInfo?.state) {
                    if (workInfo?.state?.isFinished == true) {
                        downloaded = prefs.getStringSet("downloaded", emptySet())?.toSet() ?: emptySet()
                        if (key in downloaded) {
                            needsRepair = needsRepair - key
                            repairReasons = repairReasons - key
                        }
                        storageSummary = cacheStorageSummary(context, workspaceId)
                    }
                }
                val workStage = when (workInfo?.state) {
                    androidx.work.WorkInfo.State.ENQUEUED -> "Queued — waiting for a network connection"
                    androidx.work.WorkInfo.State.BLOCKED -> "Waiting for another download"
                    androidx.work.WorkInfo.State.RUNNING -> "Downloading securely… ${workInfo.progress.getInt("completedAttachments", 0)}/${workInfo.progress.getInt("attachmentCount", 0)} attachments"
                    androidx.work.WorkInfo.State.SUCCEEDED -> "Download verified and available offline"
                    androidx.work.WorkInfo.State.FAILED -> (workInfo.outputData.getString("reason") ?: "Download could not be completed. Retry when connected.").take(180)
                    androidx.work.WorkInfo.State.CANCELLED -> "Download cancelled"
                    else -> null
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(resource.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${resource.type.replace('_', ' ')} · v${resource.version} · ${resource.audience}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                val next = bookmarked.toMutableSet()
                                if (resource.id in next) next.remove(resource.id) else next.add(resource.id)
                                bookmarkPrefs.edit().putStringSet("resource_ids", next).apply()
                                bookmarked = next.toSet()
                            }) {
                                Icon(if (resource.id in bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = if (resource.id in bookmarked) "Remove bookmark" else "Bookmark resource")
                            }
                            if (isDownloaded) Icon(Icons.Filled.Storage, contentDescription = "Available offline", tint = MaterialTheme.colorScheme.primary)
                        }
                        Text("${resource.assets.size} attachment(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (repairRequired) {
                            val reason = repairReasons[key] ?: "UNKNOWN"
                            val guidance = when (reason) {
                                "NOTES_MISSING" -> "The saved notes file is missing. Connect to the internet and download this version again."
                                "NOTES_TRUNCATED" -> "The saved notes file is incomplete. Download again when your connection is stable."
                                "NOTES_AUTH_FAILED" -> "RVH could not authenticate the saved notes. The copy may be damaged or its local key may be unavailable; sign in again if prompted, then download again."
                                "ATTACHMENT_MISSING" -> "One or more saved attachments are missing. Download again to restore them."
                                "ATTACHMENT_TRUNCATED" -> "A saved attachment is incomplete. Download again to restore it."
                                "ATTACHMENT_AUTH_FAILED" -> "A saved attachment failed its security check. Download again to replace the damaged copy."
                                "ATTACHMENT_SIZE_MISMATCH" -> "A saved attachment does not match its expected size. Download again to restore it."
                                "ATTACHMENT_HASH_MISMATCH" -> "A saved attachment failed its integrity check. Download again to restore it."
                                "ATTACHMENT_MANIFEST_INVALID" -> "The attachment verification record is unreadable. Download again to rebuild a verified copy."
                                else -> "RVH could not verify this saved copy. Connect and download it again."
                            }
                            Text("Needs repair · $guidance Your existing files will be kept until a replacement is verified.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (olderVersions.isNotEmpty() && !isDownloaded) Text("Update available · saved v${olderVersions.maxOrNull()} is still kept until this version is verified.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        workStage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = if (workInfo?.state == androidx.work.WorkInfo.State.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (activeDownload == key) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(downloadProgress.ifBlank { "Preparing secure download…" }, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                activeDownload = key
                                scope.launch {
                                    try {
                                        downloadProgress = "Preparing background download…"
                                        val payload = JSONObject()
                                        .put("workspaceId", workspaceId)
                                        .put("id", resource.id)
                                        .put("title", resource.title)
                                        .put("type", resource.type)
                                        .put("audience", resource.audience)
                                        .put("version", resource.version)
                                        .put("body", resource.body)
                                        .put("assets", JSONArray().also { array -> resource.assets.forEach { asset ->
                                            array.put(JSONObject().put("id", asset.id).put("filename", asset.filename).put("mediaType", asset.mediaType).put("byteSize", asset.byteSize).put("sha256", asset.sha256))
                                        } })
                                    val uniqueWorkName = "rvh-library-download:$workspaceId:$key"
                                    val existingWork = withContext(Dispatchers.IO) {
                                        WorkManager.getInstance(context).getWorkInfosForUniqueWork(uniqueWorkName).get()
                                    }
                                    if (existingWork.any { !it.state.isFinished }) {
                                        state = state.copy(message = "A download for '${resource.title}' is already queued or running.")
                                        return@launch
                                    }
                                    val queueDir = java.io.File(context.filesDir, "learning_download_queue")
                                    val queueId = UUID.randomUUID().toString()
                                    val queuedResource = java.io.File(queueDir, "$queueId.json")
                                    withContext(Dispatchers.IO) {
                                        if (!queueDir.exists() && !queueDir.mkdirs()) throw IllegalStateException("Could not prepare the download queue.")
                                        queuedResource.writeText(payload.toString(), Charsets.UTF_8)
                                    }
                                    val input = Data.Builder()
                                        .putString("workspaceId", workspaceId)
                                        .putString("queueId", queueId)
                                        .build()
                                    val request = OneTimeWorkRequestBuilder<LibraryResourceDownloadWorker>()
                                        .setInputData(input)
                                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                                        .setBackoffCriteria( androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                                        .addTag("rvh-library-download:$key")
                                        .addTag("rvh-library-queue:$queueId")
                                        .build()
                                    WorkManager.getInstance(context).enqueueUniqueWork(uniqueWorkName, ExistingWorkPolicy.KEEP, request)
                                        state = state.copy(message = "'${resource.title}' was queued. You can leave this screen; RVH will retry if the connection is interrupted.")
                                    } catch (error: Exception) {
                                        state = state.copy(message = error.message ?: "Could not queue this download. Please try again.")
                                    } finally {
                                        downloadProgress = ""
                                        activeDownload = null
                                    }
                                }
                            }, enabled = activeDownload == null && !busy && !isDownloaded && activeWork == null) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(if (isDownloaded) "Downloaded" else if (repairRequired) "Repair download" else "Download")
                            }
                            if (isDownloaded) OutlinedButton(onClick = {
                                val text = runCatching { readCachedResource(context, workspaceId, resource.id, resource.version) }.getOrNull()
                                reading = text ?: "This saved resource could not be opened. Connect to the internet and download it again."
                            }) { Text("Read notes") }
                        }
                        if (isDownloaded) {
                            resource.assets.filter { it.mediaType.equals("application/pdf", true) || it.filename.endsWith(".pdf", true) }.forEach { asset ->
                                OutlinedButton(
                                    onClick = { pdfRequest = Triple(resource.id, resource.version.toString(), asset.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open PDF · ${asset.filename}")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (failedWorkInfo != null) TextButton(onClick = {
                                state = state.copy(message = retryFailedLibraryDownload(context, workspaceId, key, failedWorkInfo))
                            }) { Text("Retry download") }
                            if (activeWork != null) TextButton(onClick = {
                                val queueId = activeWork.tags.firstOrNull { it.startsWith("rvh-library-queue:") }?.removePrefix("rvh-library-queue:")
                                    ?: findLibraryQueueId(context, workspaceId, resource.id, resource.version)
                                workManager.cancelUniqueWork("rvh-library-download:$workspaceId:$key")
                                if (!queueId.isNullOrBlank() && queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))) {
                                    java.io.File(context.filesDir, "learning_download_queue/$queueId.json").delete()
                                }
                                state = state.copy(message = "Cancellation requested for '${resource.title}'.")
                            }) { Text("Cancel download") }
                            if (isDownloaded) TextButton(onClick = { removeTarget = resource.id to resource.version }, enabled = activeWork == null) { Text("Remove this copy") }
                            if (olderVersions.isNotEmpty() || isDownloaded) TextButton(onClick = { removeTarget = resource.id to null }, enabled = activeWork == null) { Text("Remove all versions") }
                        }
                    }
                }
            }
            if (state.hasMore && state.nextCursor != null) {
                item {
                    OutlinedButton(onClick = {
                        val cursor = state.nextCursor ?: return@OutlinedButton
                        scope.launch {
                            busy = true
                            val page = withContext(Dispatchers.IO) { fetchOfflineManifest(apiBase, workspaceId, token, cursor) }
                            state = state.copy(resources = (state.resources + page.resources).distinctBy { "${it.id}:${it.version}" }, message = page.message, nextCursor = page.nextCursor, hasMore = page.hasMore)
                            busy = false
                        }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Loading…" else "Load more resources") }
                }
            }
            item { Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun DownloadActivityDialog(context: Context, workspaceId: String, onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val manager = remember(context) { WorkManager.getInstance(context) }
    var items by remember { mutableStateOf<List<DownloadActivityItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Checking this workspace's download queue…") }

    fun refresh() {
        scope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) {
                val directory = java.io.File(context.filesDir, "learning_download_queue")
                val rows = mutableListOf<DownloadActivityItem>()
                directory.listFiles()?.filter { it.isFile && it.extension.equals("json", true) }?.forEach { file ->
                    val queueId = file.nameWithoutExtension
                    if (!queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))) return@forEach
                    val payload = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return@forEach
                    if (payload.optString("workspaceId") != workspaceId) return@forEach
                    val resourceId = payload.optString("id")
                    val version = payload.optInt("version", -1)
                    if (!resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || version <= 0) return@forEach
                    val uniqueName = "rvh-library-download:$workspaceId:$resourceId:$version"
                    val work = runCatching { manager.getWorkInfosForUniqueWork(uniqueName).get() }.getOrNull().orEmpty()
                    val info = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
                    rows.add(DownloadActivityItem(queueId, resourceId, payload.optString("title", "Learning resource"), version, info))
                }
                rows.sortedWith(compareBy<DownloadActivityItem>({
                    when (it.workInfo?.state) {
                        androidx.work.WorkInfo.State.RUNNING -> 0
                        androidx.work.WorkInfo.State.ENQUEUED, androidx.work.WorkInfo.State.BLOCKED -> 1
                        androidx.work.WorkInfo.State.FAILED -> 2
                        else -> 3
                    }
                }, { it.title.lowercase() }))
            }
            items = result
            message = if (result.isEmpty()) "There are no queued or failed downloads in this workspace." else "${result.size} download record(s) need attention or are still in progress."
            loading = false
        }
    }
    LaunchedEffect(workspaceId) { refresh() }

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("Download activity") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Queue status is read from saved download records and WorkManager. Completed, verified downloads are listed in the library's Downloaded filter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (items.isEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
                items.forEach { item ->
                    val info = item.workInfo
                    val status = when (info?.state) {
                        androidx.work.WorkInfo.State.RUNNING -> "Downloading"
                        androidx.work.WorkInfo.State.ENQUEUED -> "Queued · waiting for network"
                        androidx.work.WorkInfo.State.BLOCKED -> "Queued · waiting for another task"
                        androidx.work.WorkInfo.State.FAILED -> "Failed · retry available"
                        androidx.work.WorkInfo.State.CANCELLED -> "Cancelled · saved record retained"
                        androidx.work.WorkInfo.State.SUCCEEDED -> "Verifying saved copy"
                        else -> "Queued · awaiting recovery"
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Version ${item.version} · $status", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (info?.state == androidx.work.WorkInfo.State.FAILED) TextButton(onClick = {
                                    onMessage(retryFailedLibraryDownload(context, workspaceId, "${item.resourceId}:${item.version}", info))
                                    refresh()
                                }) { Text("Retry") }
                                if (info != null && !info.state.isFinished) TextButton(onClick = {
                                    manager.cancelUniqueWork("rvh-library-download:$workspaceId:${item.resourceId}:${item.version}")
                                    if (item.queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))) {
                                        java.io.File(context.filesDir, "learning_download_queue/${item.queueId}.json").delete()
                                    }
                                    onMessage("Cancellation requested for '${item.title}'. This download will not resume automatically.")
                                    refresh()
                                }) { Text("Cancel") }
                            }
                        }
                    }
                }
                Text(message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { refresh() }, enabled = !loading) { Text("Refresh") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Close") } }
    )
}

@Composable
private fun LearningResourceDraftWorkspaceDialog(
    apiBase: String, workspaceId: String, token: String,
    onDismiss: () -> Unit, onChanged: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var drafts by remember { mutableStateOf<List<DraftSummary>>(emptyList()) }
    var selected by remember { mutableStateOf<DraftDetail?>(null) }
    var editedBody by remember { mutableStateOf("") }
    var changeNote by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Loading your workspace materials…") }
    var error by remember { mutableStateOf("") }
    var attachmentMessage by remember { mutableStateOf("") }
    var removingAssetId by remember { mutableStateOf("") }
    val context = LocalContext.current
    var previewAsset by remember { mutableStateOf<DraftAsset?>(null) }
    if (previewAsset != null && selected != null) {
        DraftAttachmentPreviewDialog(
            apiBase = apiBase, workspaceId = workspaceId, resourceId = selected!!.id, token = token,
            asset = previewAsset!!, onDismiss = { previewAsset = null }
        )
    }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val resource = selected
        if (uri != null && resource != null) {
            busy = true
            error = ""
            attachmentMessage = "Uploading attachment…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { uploadLearningResourceAsset(context, apiBase, workspaceId, resource.id, token, uri) }
                busy = false
                if (result.first) attachmentMessage = result.second else error = result.second
            }
        }
    }
    fun reload() {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { fetchDraftSummaries(apiBase, workspaceId, token) }
            drafts = result.first
            message = result.second
            busy = false
        }
    }
    LaunchedEffect(apiBase, workspaceId, token) { reload() }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (selected == null) "Teacher workspace" else "Edit learning material") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (selected == null) {
                    Text("Your drafts, submissions and published materials in this workspace.", style = MaterialTheme.typography.bodySmall)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (drafts.isEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    drafts.forEach { item ->
                        Card(onClick = {
                            busy = true; error = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { fetchDraftDetail(apiBase, workspaceId, item.id, token) }
                                selected = result.first
                                if (result.first != null) { editedBody = result.first!!.body; changeNote = "" }
                                else error = result.second
                                busy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("Version ${item.version} · ${item.status.replace('_', ' ')} · ${item.reviewStatus.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall)
                                if (item.reviewNote.isNotBlank()) Text("Reviewer: ${item.reviewNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                } else {
                    Text(selected!!.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Current version ${selected!!.version} · ${selected!!.status.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall)
                    if (selected!!.reviewNote.isNotBlank()) {
                        Text("Reviewer feedback", style = MaterialTheme.typography.labelLarge)
                        Text(selected!!.reviewNote, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(editedBody, { editedBody = it }, Modifier.fillMaxWidth().heightIn(min = 180.dp), label = { Text("Revised material (Markdown supported)") }, minLines = 6)
                    OutlinedTextField(changeNote, { changeNote = it }, Modifier.fillMaxWidth(), label = { Text("What changed in this version?") }, singleLine = true)
                    Text("Attachments (${selected!!.assets.size})", style = MaterialTheme.typography.labelLarge)
                    if (selected!!.assets.isEmpty()) Text("No files attached to this version yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    selected!!.assets.forEach { asset ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(asset.filename, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("${asset.mediaType} · ${asset.byteSize / 1024} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (asset.mediaType.equals("application/pdf", true) || asset.filename.endsWith(".pdf", true) || asset.mediaType.equals("image/jpeg", true) || asset.mediaType.equals("image/png", true)) {
                                TextButton(enabled = !busy, onClick = { previewAsset = asset }) { Text("Preview") }
                            }
                            TextButton(enabled = !busy && selected!!.reviewStatus in listOf("not_submitted", "changes_requested"), onClick = {
                                busy = true; error = ""; removingAssetId = asset.id
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { removeLearningResourceAsset(apiBase, workspaceId, selected!!.id, asset.id, token) }
                                    if (result.first) {
                                        val refreshed = withContext(Dispatchers.IO) { fetchDraftDetail(apiBase, workspaceId, selected!!.id, token) }
                                        selected = refreshed.first ?: selected
                                        attachmentMessage = "Attachment removed."
                                    } else error = result.second
                                    removingAssetId = ""; busy = false
                                }
                            }) { Text(if (removingAssetId == asset.id) "Removing…" else "Remove") }
                        }
                    }
                    OutlinedButton(onClick = { attachmentPicker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "image/jpeg", "image/png")) }, enabled = !busy && selected!!.reviewStatus in listOf("not_submitted", "changes_requested")) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Attach PDF, DOCX or image")
                    }
                    if (attachmentMessage.isNotBlank()) Text(attachmentMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Attachments are tied to the current version. Add them after saving a new draft version if they belong with that revision.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Saving creates a new version. The previously published version remains available until the new version is independently approved and published.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (selected == null) {
                TextButton(onClick = { reload() }, enabled = !busy) { Text("Refresh") }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(enabled = !busy && editedBody.isNotBlank(), onClick = {
                        busy = true; error = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { createResourceVersion(apiBase, workspaceId, selected!!.id, token, editedBody, changeNote, false) }
                            busy = false
                            if (result.first) { message = result.second; selected = null; reload(); onChanged("A new draft version has been saved.") } else error = result.second
                        }
                    }) { Text("Save new version") }
                    Button(enabled = !busy && editedBody.isNotBlank(), onClick = {
                        busy = true; error = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { createResourceVersion(apiBase, workspaceId, selected!!.id, token, editedBody, changeNote, true) }
                            busy = false
                            if (result.first) { selected = null; reload(); onChanged("The revised material has been submitted for independent review.") } else error = result.second
                        }
                    }) { Text(if (busy) "Saving…" else "Save and submit for review") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (selected != null) { selected = null; error = "" } else onDismiss() }, enabled = !busy) { Text(if (selected != null) "Back to drafts" else "Close") }
        }
    )
}

private fun fetchDraftSummaries(base: String, workspaceId: String, token: String): Pair<List<DraftSummary>, String> {
    if (!base.startsWith("https://")) return emptyList<DraftSummary>() to "RVH Central must use HTTPS."
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return emptyList<DraftSummary>() to "Could not load workspace materials (HTTP $code)."
        val array = JSONObject(response).optJSONArray("resources") ?: JSONArray()
        val items = (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let { obj ->
            DraftSummary(obj.optString("id"), obj.optString("title"), obj.optString("publication_status"), obj.optInt("current_version"), obj.optString("review_status", "not submitted"), obj.optString("review_note"))
        } }
        items to if (items.isEmpty()) "No workspace materials were found." else "${items.size} workspace materials loaded."
    } catch (e: Exception) { emptyList<DraftSummary>() to (e.message ?: "Could not load drafts.") }
    finally { connection?.disconnect() }
}

private fun fetchDraftDetail(base: String, workspaceId: String, resourceId: String, token: String): Pair<DraftDetail?, String> {
    if (!base.startsWith("https://")) return null to "RVH Central must use HTTPS."
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return null to "Could not open material (HTTP $code)."
        val obj = JSONObject(response).optJSONObject("resource") ?: return null to "The server returned no resource details."
        val assetArray = obj.optJSONArray("assets") ?: JSONArray()
        val assets = (0 until assetArray.length()).mapNotNull { i -> assetArray.optJSONObject(i)?.let { a -> DraftAsset(a.optString("id"), a.optString("filename"), a.optString("mediaType"), a.optLong("byteSize"), a.optString("sha256")) } }
        DraftDetail(obj.optString("id"), obj.optString("title"), obj.optString("body_text"), obj.optInt("current_version"), obj.optString("publication_status"), obj.optString("review_status"), obj.optString("review_note"), assets) to ""
    } catch (e: Exception) { null to (e.message ?: "Could not open material.") }
    finally { connection?.disconnect() }
}

private fun removeLearningResourceAsset(base: String, workspaceId: String, resourceId: String, assetId: String, token: String): Pair<Boolean, String> {
    if (!base.startsWith("https://")) return false to "RVH Central must use HTTPS."
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/assets/$assetId").openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"; connectTimeout = 10000; readTimeout = 15000
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) false to "Could not remove attachment (HTTP $code): ${runCatching { JSONObject(response).optString("error") }.getOrDefault("Request failed")}" else true to "Attachment removed."
    } catch (e: Exception) { false to (e.message ?: "Could not remove attachment.") }
    finally { connection?.disconnect() }
}

private fun uploadLearningResourceAsset(context: Context, base: String, workspaceId: String, resourceId: String, token: String, uri: Uri): Pair<Boolean, String> {
    if (!base.startsWith("https://")) return false to "RVH Central must use HTTPS."
    val resolver = context.contentResolver
    val mime = resolver.getType(uri)?.lowercase() ?: return false to "The selected file type could not be identified."
    val allowed = setOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "image/jpeg", "image/png")
    if (mime !in allowed) return false to "Only PDF, DOCX, JPEG and PNG files are supported."
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: "learning-resource-file"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > 12 * 1024 * 1024) return false to "Files must be 12 MB or smaller."
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: return false to "Could not read the selected file."
    if (bytes.isEmpty()) return false to "The selected file is empty."
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/assets").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", mime)
            setRequestProperty("X-File-Name", name)
            setRequestProperty("Accept", "application/json")
        }
        connection.outputStream.use { it.write(bytes) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return false to "Attachment upload failed (HTTP $code): ${runCatching { JSONObject(response).optString("error") }.getOrDefault("Request failed") }"
        val asset = JSONObject(response).optJSONObject("asset")
        true to "Attached ${asset?.optString("original_filename", name) ?: name}."
    } catch (e: Exception) { false to (e.message ?: "Attachment upload failed.") }
    finally { connection?.disconnect() }
}

private fun createResourceVersion(base: String, workspaceId: String, resourceId: String, token: String, body: String, note: String, submit: Boolean): Pair<Boolean, String> {
    if (!base.startsWith("https://")) return false to "RVH Central must use HTTPS."
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/versions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 20000; doOutput = true
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
        }
        val payload = JSONObject().put("body", body.trim()).put("changeNote", note.trim())
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return false to "Could not save new version (HTTP $code): ${runCatching { JSONObject(response).optString("error") }.getOrDefault("Request failed") }"
        if (!submit) return true to "New version saved as a draft."
        connection.disconnect(); connection = null
        val review = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/submit-review").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        try {
            val reviewCode = review.responseCode
            val reviewBody = (if (reviewCode in 200..299) review.inputStream else review.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (reviewCode !in 200..299) return false to "Version saved, but submission failed (HTTP $reviewCode). You can submit it later from your workspace."
        } finally { review.disconnect() }
        true to "New version submitted for independent review."
    } catch (e: Exception) { false to (e.message ?: "Could not save the new version.") }
    finally { connection?.disconnect() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearningResourceAuthoringDialog(
    apiBase: String,
    workspaceId: String,
    token: String,
    curriculum: CurriculumData,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var frameworkId by remember { mutableStateOf(curriculum.frameworks.firstOrNull()?.id.orEmpty()) }
    var levelId by remember { mutableStateOf("") }
    var subjectId by remember { mutableStateOf("") }
    var topicId by remember { mutableStateOf("") }
    var resourceType by remember { mutableStateOf("teacher_notes") }
    var audience by remember { mutableStateOf("teacher") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var changeNote by remember { mutableStateOf("Initial version") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val levels = curriculum.levels
    val subjects = curriculum.subjects.filter { levelId.isBlank() || it.levelId == levelId }
    val topics = curriculum.topics.filter { subjectId.isBlank() || it.subjectId == subjectId }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Create learning material") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create a draft in this workspace. You can submit it for independent review before it becomes visible to learners.", style = MaterialTheme.typography.bodySmall)
                AuthoringDropdown("Curriculum", curriculum.frameworks.map { it.id to it.name }, frameworkId, { frameworkId = it; levelId = ""; subjectId = ""; topicId = "" })
                AuthoringDropdown("Class / level (optional)", listOf("" to "All classes / levels") + levels.map { it.id to it.name }, levelId, { levelId = it; subjectId = ""; topicId = "" })
                AuthoringDropdown("Subject", subjects.map { it.id to it.name }, subjectId, { subjectId = it; topicId = "" })
                AuthoringDropdown("Topic (optional)", listOf("" to "No specific topic") + topics.map { it.id to it.title }, topicId, { topicId = it })
                AuthoringDropdown("Resource type", listOf("teacher_notes" to "Teacher notes", "learner_notes" to "Learner notes", "scheme_of_work" to "Scheme of work", "lesson_plan" to "Lesson plan", "exercise" to "Exercise", "question_set" to "Question set", "marking_guide" to "Marking guide", "answer_explanation" to "Answer explanation", "assessment" to "Assessment"), resourceType, { resourceType = it })
                AuthoringDropdown("Audience", listOf("teacher" to "Teachers", "learner" to "Learners", "both" to "Teachers and learners"), audience, { audience = it })
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
                OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().heightIn(min = 150.dp), label = { Text("Material / notes (Markdown supported)") }, minLines = 5)
                OutlinedTextField(changeNote, { changeNote = it }, Modifier.fillMaxWidth(), label = { Text("Version note") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(enabled = !busy && title.isNotBlank() && body.isNotBlank() && frameworkId.isNotBlank() && subjectId.isNotBlank(), onClick = {
                    busy = true; error = ""
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { createLearningResource(apiBase, workspaceId, token, frameworkId, levelId, subjectId, topicId, resourceType, audience, title, body, changeNote, false) }
                        busy = false
                        if (result.first) onCreated("Draft created. It is saved in this workspace and is not yet published.") else error = result.second
                    }
                }) { Text("Save draft") }
                Button(enabled = !busy && title.isNotBlank() && body.isNotBlank() && frameworkId.isNotBlank() && subjectId.isNotBlank(), onClick = {
                    busy = true; error = ""
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { createLearningResource(apiBase, workspaceId, token, frameworkId, levelId, subjectId, topicId, resourceType, audience, title, body, changeNote, true) }
                        busy = false
                        if (result.first) onCreated("Material created and submitted for independent review. It is not published yet.") else error = result.second
                    }
                }) { Text(if (busy) "Saving…" else "Submit for review") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthoringDropdown(label: String, options: List<Pair<String, String>>, selected: String, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(value = options.firstOrNull { it.first == selected }?.second ?: "Choose $label", onValueChange = {}, readOnly = true, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option.second) }, onClick = { onSelected(option.first); expanded = false }) }
        }
    }
}

private fun createLearningResource(
    base: String, workspaceId: String, token: String, frameworkId: String, levelId: String, subjectId: String,
    topicId: String, resourceType: String, audience: String, title: String, body: String, changeNote: String, submit: Boolean
): Pair<Boolean, String> {
    var connection: HttpURLConnection? = null
    return try {
        if (!base.startsWith("https://")) return false to "RVH Central must use HTTPS."
        val payload = JSONObject().put("frameworkId", frameworkId).put("subjectId", subjectId)
            .put("resourceType", resourceType).put("audience", audience).put("title", title.trim())
            .put("body", body.trim()).put("changeNote", changeNote.trim())
        if (levelId.isNotBlank()) payload.put("levelId", levelId)
        if (topicId.isNotBlank()) payload.put("topicId", topicId)
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 20000; doOutput = true
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
        }
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val response = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return false to when (code) { 401 -> "Your session expired. Sign in again."; 403, 404 -> "Your workspace account does not have permission to create learning materials."; else -> "Could not save material (HTTP $code): ${JSONObject(response).optString("error", "Request failed")}" }
        if (submit) {
            val resourceId = JSONObject(response).optJSONObject("resource")?.optString("id").orEmpty()
            if (resourceId.isBlank()) return true to "Draft created, but its ID was not returned, so automatic review submission could not continue. Check the workspace before creating another copy."
            connection.disconnect(); connection = null
            val submitConnection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/submit-review").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 10000; readTimeout = 20000
                setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
            }
            try {
                val submitCode = submitConnection.responseCode
                val submitBody = (if (submitCode in 200..299) submitConnection.inputStream else submitConnection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (submitCode !in 200..299) return true to "Draft saved, but review submission failed (HTTP $submitCode). Do not recreate it; it can be submitted later from the draft workspace."
            } finally { submitConnection.disconnect() }
            true to "Submitted for review."
        } else true to "Draft saved."
    } catch (error: Exception) { false to (error.message ?: "Could not save learning material.") }
    finally { connection?.disconnect() }
}

private fun fetchCurriculum(base: String, token: String, frameworkId: String? = null): CurriculumData {
    if (!base.startsWith("https://")) return CurriculumData(message = "Curriculum browsing requires HTTPS.")
    fun getJson(path: String): JSONObject {
        val connection = (URL("${base.trimEnd('/')}$path").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "GET"; connection.connectTimeout = 10000; connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer $token"); connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Curriculum request failed (HTTP $code).")
            return JSONObject(body)
        } finally { connection.disconnect() }
    }
    return try {
        val frameworkJson = getJson("/api/v1/curriculum/frameworks")
        val frameworkArray = frameworkJson.optJSONArray("frameworks") ?: JSONArray()
        val frameworks = (0 until frameworkArray.length()).mapNotNull { i -> frameworkArray.optJSONObject(i)?.let { CurriculumOption(it.optString("id"), it.optString("name"), it.optString("code")) } }
        val chosenId = frameworkId ?: frameworks.firstOrNull()?.id ?: return CurriculumData(frameworks = frameworks, message = "No active curriculum is published yet.")
        val structure = getJson("/api/v1/curriculum/frameworks/$chosenId/structure")
        val levelsJson = structure.optJSONArray("levels") ?: JSONArray()
        val levels = (0 until levelsJson.length()).mapNotNull { i -> levelsJson.optJSONObject(i)?.let { CurriculumOption(it.optString("id"), it.optString("name"), it.optString("code")) } }
        val subjectsJson = structure.optJSONArray("subjects") ?: JSONArray()
        val subjects = (0 until subjectsJson.length()).mapNotNull { i -> subjectsJson.optJSONObject(i)?.let { CurriculumSubject(it.optString("id"), it.optString("name"), it.optString("level_id")) } }
        val topicsJson = structure.optJSONArray("topics") ?: JSONArray()
        val topics = (0 until topicsJson.length()).mapNotNull { i -> topicsJson.optJSONObject(i)?.let { CurriculumTopic(it.optString("id"), it.optString("title"), it.optString("subject_id")) } }
        CurriculumData(frameworks, levels, subjects, topics, "Curriculum structure loaded.")
    } catch (error: Exception) { CurriculumData(message = error.message ?: "Could not load curriculum structure.") }
}

private fun fetchOfflineManifest(base: String, workspaceId: String, token: String, cursor: String? = null): LibraryLoad {
    var connection: HttpURLConnection? = null
    return try {
        if (!base.startsWith("https://")) return LibraryLoad(message = "RVH Central must use HTTPS.")
        val cursorQuery = cursor?.let { "&cursor=${java.net.URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        connection = (URL("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/offline-manifest?limit=25$cursorQuery").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val code = connection.responseCode
        val payload = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) return LibraryLoad(message = when (code) { 401 -> "Your RVH Central session has expired. Sign in again."; 404 -> "This workspace is no longer available."; else -> "Couldn't load learning materials (HTTP $code)." })
        val array = JSONObject(payload).optJSONArray("resources") ?: JSONArray()
        val resources = (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val assetArray = item.optJSONArray("assets") ?: JSONArray()
            val assets = (0 until assetArray.length()).mapNotNull { assetIndex ->
                val asset = assetArray.optJSONObject(assetIndex) ?: return@mapNotNull null
                LibraryAsset(asset.optString("id"), asset.optString("filename"), asset.optString("mediaType"), asset.optLong("byteSize"), asset.optString("sha256"))
            }
            LibraryResource(item.optString("id"), item.optString("title"), item.optString("resource_type"), item.optString("audience"), item.optInt("version"), item.optString("body_text"), assets, item.optString("framework_id"), item.optString("level_id"), item.optString("subject_id"), item.optString("topic_id"))
        }
        val manifest = JSONObject(payload)
        val nextCursor = manifest.optString("nextCursor").takeIf { it.isNotBlank() && it != "null" }
        LibraryLoad(resources, if (resources.isEmpty()) "No published learning resources are available yet." else "${resources.size} resource(s) loaded.", nextCursor, manifest.optBoolean("hasMore"))
    } catch (_: Exception) { LibraryLoad(message = "Couldn't reach RVH Central. Your existing offline grading records remain available.") }
    finally { connection?.disconnect() }
}

private data class CacheResult(val success: Boolean, val message: String)

private fun cacheLibraryResource(context: Context, base: String, workspaceId: String, token: String, resource: LibraryResource, shouldStop: () -> Boolean = { false }, onAttachmentProgress: (Int, Int) -> Unit = { _, _ -> }): CacheResult {
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId/${resource.id}/v${resource.version}")
    val parent = root.parentFile ?: return CacheResult(false, "Couldn't prepare private offline storage.")
    val staging = java.io.File(parent, ".${root.name}.${UUID.randomUUID()}.staging")
    val backup = java.io.File(parent, ".${root.name}.${UUID.randomUUID()}.backup")
    var oldCacheMoved = false
    fun fail(message: String): CacheResult {
        staging.deleteRecursively()
        if (oldCacheMoved && !root.exists()) backup.renameTo(root)
        return CacheResult(false, message)
    }
    return try {
        if (!parent.exists() && !parent.mkdirs()) return fail("Couldn't create private offline storage.")
        if (!staging.mkdirs()) return fail("Couldn't prepare a safe download workspace.")
        val bodyBytes = resource.body.toByteArray(Charsets.UTF_8)
        writeEncrypted(context, java.io.File(staging, "content.rvh"), bodyBytes)
        val confirmed = JSONArray()
        for ((assetIndex, asset) in resource.assets.withIndex()) {
            if (shouldStop()) return fail("Download cancelled.")
            val url = "${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/${resource.id}/assets/${asset.id}"
            val bytes = authenticatedGet(url, token) ?: return fail("Couldn't download ${asset.filename}. Please retry.")
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            if (!digest.equals(asset.sha256, ignoreCase = true)) return fail("Integrity check failed for ${asset.filename}. The file was not accepted.")
            writeEncrypted(context, java.io.File(staging, "${asset.id}.rvh"), bytes)
            confirmed.put(JSONObject().put("assetId", asset.id).put("sha256", digest))
            onAttachmentProgress(assetIndex + 1, resource.assets.size)
        }
        // Persist the exact attachment manifest inside the encrypted cache so a later
        // offline startup can verify attachments even when the device has no network.
        val cachedAssetManifest = JSONArray()
        resource.assets.forEach { asset ->
            cachedAssetManifest.put(JSONObject()
                .put("id", asset.id)
                .put("byteSize", asset.byteSize)
                .put("sha256", asset.sha256.lowercase()))
        }
        writeEncrypted(context, java.io.File(staging, "assets.rvh"), cachedAssetManifest.toString().toByteArray(Charsets.UTF_8))
        if (shouldStop()) return fail("Download cancelled.")
        val devicePrefs = context.getSharedPreferences("rvh_offline_device", Context.MODE_PRIVATE)
        val deviceId = devicePrefs.getString("device_id", null) ?: UUID.randomUUID().toString().also { devicePrefs.edit().putString("device_id", it).apply() }
        val ack = JSONObject().put("deviceId", deviceId).put("resourceId", resource.id).put("version", resource.version).put("assets", confirmed)
        val ackCode = authenticatedPost("${base.trimEnd('/')}/api/v1/workspaces/$workspaceId/offline-downloads/ack", token, ack.toString())
        if (ackCode !in 200..299) return fail("RVH Central could not confirm the download (HTTP $ackCode). The incomplete download was discarded; your previous offline copy was preserved.")
        // Replace the visible cache only after every byte is verified and the server
        // acknowledges the exact manifest. Keep the prior complete copy until commit.
        if (root.exists()) {
            if (!root.renameTo(backup)) return fail("Couldn't safely replace the existing offline copy. Your previous copy was preserved.")
            oldCacheMoved = true
        }
        if (!staging.renameTo(root)) return fail("Couldn't finish saving the verified offline copy.")
        if (oldCacheMoved) backup.deleteRecursively()
        oldCacheMoved = false
        CacheResult(true, "Downloaded and verified.")
    } catch (_: Exception) {
        staging.deleteRecursively()
        if (oldCacheMoved && !root.exists()) backup.renameTo(root)
        CacheResult(false, "Download failed. Check your connection and try again. Any previous complete offline copy was preserved.")
    }
}

/** Executes downloads outside the screen lifecycle. WorkManager retries transient failures. */
class LibraryResourceDownloadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val workspaceId = inputData.getString("workspaceId")?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,128}")) } ?: return Result.failure()
        val queueId = inputData.getString("queueId")?.takeIf { it.matches(Regex("[A-Za-z0-9-]{1,64}")) } ?: return Result.failure()
        val queueFile = java.io.File(applicationContext.filesDir, "learning_download_queue/$queueId.json")
        val base = applicationContext.getSharedPreferences("rvh_central_session", Context.MODE_PRIVATE).getString("api_base", null)
            ?: return Result.retry()
        val token = CentralSessionVault.read(applicationContext) ?: return Result.retry()
        return try {
            if (!queueFile.isFile) return Result.failure()
            val json = JSONObject(queueFile.readText(Charsets.UTF_8))
            val queuedWorkspaceId = json.optString("workspaceId")
            if (queuedWorkspaceId.isNotBlank() && queuedWorkspaceId != workspaceId) return Result.failure()
            if (queuedWorkspaceId.isBlank()) {
                // Upgrade a legacy queue record only after WorkManager supplied its
                // workspace-scoped input for this exact queue filename.
                json.put("workspaceId", workspaceId)
                queueFile.writeText(json.toString(), Charsets.UTF_8)
            }
            val assetsJson = json.optJSONArray("assets") ?: JSONArray()
            val assets = (0 until assetsJson.length()).map { index ->
                val asset = assetsJson.getJSONObject(index)
                LibraryAsset(asset.getString("id"), asset.getString("filename"), asset.optString("mediaType"), asset.optLong("byteSize"), asset.getString("sha256"))
            }
            val resource = LibraryResource(json.getString("id"), json.optString("title"), json.optString("type"), json.optString("audience"), json.getInt("version"), json.optString("body"), assets)
            setProgressAsync(Data.Builder().putString("stage", "downloading").putInt("attachmentCount", assets.size).build())
            val result = cacheLibraryResource(applicationContext, base, workspaceId, token, resource, { isStopped }) { completed, total ->
                setProgressAsync(Data.Builder().putString("stage", "downloading").putInt("completedAttachments", completed).putInt("attachmentCount", total).build())
            }
            if (isStopped) return Result.failure()
            if (result.success) {
                val key = "${resource.id}:${resource.version}"
                val prefs = applicationContext.getSharedPreferences("rvh_offline_library_$workspaceId", Context.MODE_PRIVATE)
                val existing = prefs.getStringSet("downloaded", emptySet())?.toMutableSet() ?: mutableSetOf()
                existing.add(key)
                prefs.edit().putStringSet("downloaded", existing).apply()
                queueFile.delete()
                Result.success(Data.Builder().putString("resourceKey", key).build())
            } else {
                if (runAttemptCount < 5) Result.retry() else Result.failure(Data.Builder().putString("reason", result.message).build())
            }
        } catch (_: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure(Data.Builder().putString("reason", "Download could not be completed. Reopen Learning Library to retry.").build())
        }
    }
}

/**
 * Restores valid durable queue records for the current workspace.
 * Invalid or foreign-workspace records are left untouched for safe inspection;
 * only a successful verified cache commit removes a queue file.
 */
/** Requeues the same durable payload after a terminal failure; it never creates a second queue record. */
private fun findLibraryQueueId(context: Context, workspaceId: String, resourceId: String, version: Int): String? {
    if (!workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || !resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || version <= 0) return null
    val directory = java.io.File(context.filesDir, "learning_download_queue")
    return directory.listFiles()?.firstNotNullOfOrNull { file ->
        if (!file.isFile || !file.extension.equals("json", true)) return@firstNotNullOfOrNull null
        val queueId = file.nameWithoutExtension
        if (!queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))) return@firstNotNullOfOrNull null
        val payload = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return@firstNotNullOfOrNull null
        if (payload.optString("workspaceId") == workspaceId && payload.optString("id") == resourceId && payload.optInt("version", -1) == version) queueId else null
    }
}

private fun retryFailedLibraryDownload(context: Context, workspaceId: String, resourceKey: String, failedWork: androidx.work.WorkInfo): String {
    if (failedWork.state != androidx.work.WorkInfo.State.FAILED) return "This download is not in a failed state. Refresh its status before retrying."
    if (!workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return "This workspace could not be verified. Reopen Learning Library."
    val queueId = failedWork.tags.firstOrNull { it.startsWith("rvh-library-queue:") }
        ?.removePrefix("rvh-library-queue:")
        ?.takeIf { it.matches(Regex("[A-Za-z0-9-]{1,64}")) }
        ?: findLibraryQueueId(context, workspaceId, resourceKey.substringBeforeLast(":"), resourceKey.substringAfterLast(":").toIntOrNull() ?: -1)
        ?: return "The saved retry record is unavailable. Use Download to create a fresh request."
    val queueFile = java.io.File(context.filesDir, "learning_download_queue/$queueId.json")
    val payload = runCatching { if (queueFile.isFile) JSONObject(queueFile.readText(Charsets.UTF_8)) else null }.getOrNull()
        ?: return "The saved retry record is missing. Your existing offline copies were not changed."
    val payloadWorkspace = payload.optString("workspaceId")
    val id = payload.optString("id")
    val version = payload.optInt("version", -1)
    if (payloadWorkspace != workspaceId || !id.matches(Regex("[A-Za-z0-9_-]{1,128}")) || version <= 0 || "$id:$version" != resourceKey) {
        return "The saved retry record did not match this resource and workspace. No files were changed."
    }
    val request = OneTimeWorkRequestBuilder<LibraryResourceDownloadWorker>()
        .setInputData(Data.Builder().putString("workspaceId", workspaceId).putString("queueId", queueId).build())
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .addTag("rvh-library-download:$id:$version")
        .addTag("rvh-library-queue:$queueId")
        .build()
    val uniqueName = "rvh-library-download:$workspaceId:$resourceKey"
    return try {
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
        "Retry queued for '${payload.optString("title", "this resource")}'. The existing offline copy is kept until the new copy is verified."
    } catch (_: Exception) {
        "Could not queue the retry. Your saved files and retry record were kept."
    }
}

private fun recoverPendingLibraryDownloads(context: Context, workspaceId: String): Int {
    if (!workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return 0
    val queueDir = java.io.File(context.filesDir, "learning_download_queue")
    if (!queueDir.isDirectory) return 0
    val manager = WorkManager.getInstance(context)
    var recovered = 0
    queueDir.listFiles()?.filter { it.isFile && it.extension.equals("json", true) }?.sortedBy { it.name }?.forEach { file ->
        val queueId = file.nameWithoutExtension
        if (!queueId.matches(Regex("[A-Za-z0-9-]{1,64}"))) return@forEach
        val payload = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return@forEach
        val payloadWorkspaceId = payload.optString("workspaceId")
        if (payloadWorkspaceId.isNotBlank() && payloadWorkspaceId != workspaceId) return@forEach
        val resourceId = payload.optString("id")
        val version = payload.optInt("version", -1)
        if (!resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || version <= 0) return@forEach
        val uniqueName = "rvh-library-download:$workspaceId:$resourceId:$version"
        val existing = runCatching { manager.getWorkInfosForUniqueWork(uniqueName).get() }.getOrNull() ?: return@forEach
        // Older queue files did not include workspaceId. Associate them only when
        // WorkManager still has an exact queueId match under this workspace name.
        if (payloadWorkspaceId.isBlank() && existing.none { "rvh-library-queue:$queueId" in it.tags }) return@forEach
        if (existing.any { !it.state.isFinished }) return@forEach
        val request = OneTimeWorkRequestBuilder<LibraryResourceDownloadWorker>()
            .setInputData(Data.Builder().putString("workspaceId", workspaceId).putString("queueId", queueId).build())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("rvh-library-download:$resourceId:$version")
            .addTag("rvh-library-queue:$queueId")
            .build()
        runCatching { manager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request).result.get() }
            .onSuccess { recovered++ }
    }
    return recovered
}

private fun authenticatedGet(url: String, token: String): ByteArray? {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply { requestMethod = "GET"; connectTimeout = 10000; readTimeout = 30000; setRequestProperty("Authorization", "Bearer $token") }
        if (connection.responseCode !in 200..299) null else connection.inputStream.use { input ->
            val output = ByteArrayOutputStream(); val buffer = ByteArray(16 * 1024); var total = 0
            while (true) { val count = input.read(buffer); if (count < 0) break; total += count; if (total > 12 * 1024 * 1024) throw IllegalStateException("asset too large"); output.write(buffer, 0, count) }
            output.toByteArray()
        }
    } catch (_: Exception) { null } finally { connection?.disconnect() }
}

private fun authenticatedPost(url: String, token: String, body: String): Int {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply { requestMethod = "POST"; connectTimeout = 10000; readTimeout = 15000; doOutput = true; setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json; charset=utf-8") }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }; connection.responseCode
    } catch (_: Exception) { -1 } finally { connection?.disconnect() }
}

private fun writeEncrypted(context: Context, file: java.io.File, bytes: ByteArray) {
    val key = offlineCacheKey()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
    val encrypted = cipher.doFinal(bytes)
    file.writeBytes(cipher.iv + encrypted)
}

private fun readCachedResource(context: Context, workspaceId: String, resourceId: String, version: Int): String {
    val file = java.io.File(context.filesDir, "offline_learning/$workspaceId/$resourceId/v$version/content.rvh")
    val payload = file.readBytes(); require(payload.size > 12)
    val iv = payload.copyOfRange(0, 12); val encrypted = payload.copyOfRange(12, payload.size)
    val plain = Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.DECRYPT_MODE, offlineCacheKey(), GCMParameterSpec(128, iv)); doFinal(encrypted) }
    return String(plain, Charsets.UTF_8)
}

/**
 * Validate DOCX archive metadata before handing the file to another application.
 * Nothing is extracted by RVH; these bounds reduce ZIP-bomb and ambiguous-entry risk.
 */
private fun validateDocxPackage(file: java.io.File) {
    ZipFile(file).use { zip ->
        var entryCount = 0
        var totalUncompressedBytes = 0L
        var hasContentTypes = false
        var hasMainDocument = false
        val names = HashSet<String>()
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            entryCount++
            require(entryCount <= 4096) { "This Word document contains too many package entries." }
            val name = entry.name
            val normalizedName = name.removeSuffix("/")
            require(normalizedName.isNotBlank() && !normalizedName.startsWith('/') && !normalizedName.contains('\\') &&
                normalizedName.split('/').none { it == ".." || it.isBlank() }) {
                "This Word document contains an unsafe package path."
            }
            require(names.add(name)) { "This Word document contains duplicate package entries." }
            if (entry.isDirectory) continue
            val compressed = entry.compressedSize
            val uncompressed = entry.size
            require(compressed >= 0L && uncompressed >= 0L) { "This Word document has incomplete archive metadata." }
            require(uncompressed <= 64L * 1024L * 1024L) { "A Word document component is too large to open safely." }
            totalUncompressedBytes = Math.addExact(totalUncompressedBytes, uncompressed)
            require(totalUncompressedBytes <= 128L * 1024L * 1024L) { "This Word document expands beyond the safe preview limit." }
            require(uncompressed == 0L || compressed > 0L && uncompressed <= compressed * 200L) {
                "This Word document has an unsafe compression ratio."
            }
            if (name == "[Content_Types].xml") hasContentTypes = true
            if (name == "word/document.xml") hasMainDocument = true
        }
        require(hasContentTypes && hasMainDocument) { "This Word document is missing required package parts." }
    }
}

@Composable
private fun DraftAttachmentPreviewDialog(
    apiBase: String,
    workspaceId: String,
    resourceId: String,
    token: String,
    asset: DraftAsset,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var loading by remember(asset.id) { mutableStateOf(true) }
    var error by remember(asset.id) { mutableStateOf("") }
    var imageBitmap by remember(asset.id) { mutableStateOf<Bitmap?>(null) }
    var renderer by remember(asset.id) { mutableStateOf<PdfRenderer?>(null) }
    var descriptor by remember(asset.id) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var tempFile by remember(asset.id) { mutableStateOf<java.io.File?>(null) }
    var docxHandoffFile by remember(asset.id) { mutableStateOf<java.io.File?>(null) }
    val docxViewerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // The receiving activity has returned; RVH no longer needs its temporary handoff copy.
        docxHandoffFile?.delete()
        docxHandoffFile = null
    }
    var pageIndex by remember(asset.id) { mutableIntStateOf(0) }
    var pageCount by remember(asset.id) { mutableIntStateOf(0) }
    var pdfBitmap by remember(asset.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(asset.id, resourceId, workspaceId, apiBase, token) {
        loading = true
        error = ""
        try {
            withContext(Dispatchers.IO) {
                require(apiBase.startsWith("https://")) { "RVH Central must use HTTPS." }
                require(asset.byteSize in 1..(12L * 1024 * 1024)) { "This attachment is too large to preview safely." }
                val url = "${apiBase.trimEnd('/')}/api/v1/workspaces/$workspaceId/learning-resources/$resourceId/assets/${asset.id}"
                val bytes = authenticatedGet(url, token) ?: throw IllegalStateException("Could not download this attachment. Check your connection and permissions.")
                require(bytes.size.toLong() == asset.byteSize) { "Attachment size verification failed." }
                val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                require(asset.sha256.isNotBlank() && digest.equals(asset.sha256, true)) { "Attachment integrity verification failed." }
                when {
                    asset.mediaType.equals("application/pdf", true) || asset.filename.endsWith(".pdf", true) -> {
                        require(bytes.size >= 5 && String(bytes.copyOfRange(0, 5), Charsets.US_ASCII) == "%PDF-") { "This file is not a valid PDF." }
                        val file = java.io.File(context.cacheDir, "rvh_draft_preview_${UUID.randomUUID()}.pdf")
                        file.writeBytes(bytes)
                        tempFile = file
                        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        descriptor = fd
                        val pdf = PdfRenderer(fd)
                        renderer = pdf
                        pageCount = pdf.pageCount
                        require(pageCount in 1..5000) { "This PDF has an unsupported page count." }
                    }
                    asset.mediaType.equals("image/jpeg", true) || asset.mediaType.equals("image/png", true) || asset.filename.endsWith(".jpg", true) || asset.filename.endsWith(".jpeg", true) || asset.filename.endsWith(".png", true) -> {
                        val isPng = bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a))
                        val isJpeg = bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte()
                        require(isPng || isJpeg) { "The image file signature is invalid." }
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        require(bounds.outWidth in 1..100_000 && bounds.outHeight in 1..100_000) { "This image has invalid dimensions." }
                        require(bounds.outWidth.toLong() * bounds.outHeight.toLong() <= 250_000_000L) { "This image has excessive pixel dimensions to preview safely." }
                        var sample = 1
                        while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
                        val options = BitmapFactory.Options().apply { inSampleSize = sample }
                        imageBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                            ?: throw IllegalStateException("This image could not be opened.")
                    }
                    asset.mediaType.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", true) || asset.filename.endsWith(".docx", true) -> {
                        require(bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()) { "This file is not a valid DOCX package." }
                        val handoffDir = java.io.File(context.cacheDir, "docx-handoff").apply { mkdirs() }
                        handoffDir.listFiles()?.filter { it.name.startsWith("rvh_docx_") }?.forEach { stale ->
                            if (System.currentTimeMillis() - stale.lastModified() > 24L * 60L * 60L * 1000L) stale.delete()
                        }
                        val safeName = asset.filename.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "document.docx" }
                        val file = java.io.File(handoffDir, "rvh_docx_${UUID.randomUUID()}_$safeName")
                        file.writeBytes(bytes)
                        try {
                            validateDocxPackage(file)
                            docxHandoffFile = file
                        } catch (failure: Exception) {
                            file.delete()
                            throw failure
                        }
                    }
                    else -> throw IllegalStateException("Preview is available for PDF, JPEG and PNG attachments. This file type is not supported.")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            tempFile?.delete()
            docxHandoffFile?.delete()
            renderer = null
            descriptor = null
            tempFile = null
            imageBitmap?.recycle()
            imageBitmap = null
            error = failure.message ?: "Unable to preview this attachment."
        }
        loading = false
    }

    LaunchedEffect(renderer, pageIndex) {
        val pdf = renderer ?: return@LaunchedEffect
        runCatching {
            val page = pdf.openPage(pageIndex)
            try {
                val scale = minOf(1.6f, 1800f / page.width.coerceAtLeast(1), 2200f / page.height.coerceAtLeast(1))
                val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(AndroidColor.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pdfBitmap?.recycle()
                pdfBitmap = bitmap
            } finally { page.close() }
        }.onFailure { error = it.message ?: "Unable to render this PDF page." }
    }

    DisposableEffect(asset.id) {
        onDispose {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            tempFile?.delete()
            docxHandoffFile?.delete()
            imageBitmap?.recycle()
            pdfBitmap?.recycle()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attachment preview") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 500.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(asset.filename, style = MaterialTheme.typography.labelMedium)
                if (loading) CircularProgressIndicator()
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                imageBitmap?.let { Image(bitmap = it.asImageBitmap(), contentDescription = asset.filename, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) }
                pdfBitmap?.let { Image(bitmap = it.asImageBitmap(), contentDescription = "PDF page ${pageIndex + 1}", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit) }
                if (pageCount > 0 && error.isBlank()) {
                    Text("Page ${pageIndex + 1} of $pageCount", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) }, enabled = pageIndex > 0) { Text("Previous") }
                        TextButton(onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) }, enabled = pageIndex < pageCount - 1) { Text("Next") }
                    }
                }
                docxHandoffFile?.let { file ->
                    Text("This Word document will open in another app. The receiving app may keep its own copy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        runCatching {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                clipData = ClipData.newUri(context.contentResolver, asset.filename, uri)
                            }
                            docxViewerLauncher.launch(Intent.createChooser(intent, "Open Word document"))
                        }.onFailure {
                            docxHandoffFile?.delete()
                            docxHandoffFile = null
                            error = "No compatible document viewer could be opened: ${it.message ?: "unknown error"}"
                        }
                    }) { Text("Open Word document") }
                }
                if (!loading && error.isBlank() && imageBitmap == null && pdfBitmap == null && pageCount == 0) Text("Preview ready.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun OfflinePdfDialog(
    context: Context,
    workspaceId: String,
    resourceId: String,
    version: Int,
    assetId: String,
    onDismiss: () -> Unit
) {
    var pageIndex by remember(resourceId, version, assetId) { mutableIntStateOf(0) }
    var pageCount by remember(resourceId, version, assetId) { mutableIntStateOf(0) }
    var pageBitmap by remember(resourceId, version, assetId) { mutableStateOf<Bitmap?>(null) }
    var error by remember(resourceId, version, assetId) { mutableStateOf<String?>(null) }
    var renderer by remember(resourceId, version, assetId) { mutableStateOf<PdfRenderer?>(null) }
    var descriptor by remember(resourceId, version, assetId) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var tempFile by remember(resourceId, version, assetId) { mutableStateOf<java.io.File?>(null) }

    LaunchedEffect(resourceId, version, assetId) {
        runCatching {
            val encrypted = java.io.File(context.filesDir, "offline_learning/$workspaceId/$resourceId/v$version/$assetId.rvh")
            require(encrypted.isFile) { "The downloaded PDF is missing." }
            val payload = encrypted.readBytes()
            require(payload.size > 12) { "The saved PDF is incomplete." }
            val iv = payload.copyOfRange(0, 12)
            val ciphertext = payload.copyOfRange(12, payload.size)
            val plain = Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, offlineCacheKey(), GCMParameterSpec(128, iv))
                doFinal(ciphertext)
            }
            require(plain.size >= 5 && String(plain.copyOfRange(0, 5), Charsets.US_ASCII) == "%PDF-") { "This attachment is not a valid PDF." }
            val file = java.io.File(context.cacheDir, "rvh_pdf_${UUID.randomUUID()}.pdf")
            file.writeBytes(plain)
            tempFile = file
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor = fd
            val pdf = PdfRenderer(fd)
            renderer = pdf
            pageCount = pdf.pageCount
        }.onFailure { error = it.message ?: "Unable to open this PDF." }
    }

    LaunchedEffect(renderer, pageIndex) {
        val pdf = renderer ?: return@LaunchedEffect
        runCatching {
            val page = pdf.openPage(pageIndex)
            try {
                val width = (page.width * 1.5f).toInt().coerceAtLeast(1)
                val height = (page.height * 1.5f).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(AndroidColor.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pageBitmap = bitmap
            } finally { page.close() }
        }.onFailure { error = it.message ?: "Unable to render this PDF page." }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            tempFile?.delete()
            pageBitmap?.recycle()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Offline PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                else if (pageBitmap == null) CircularProgressIndicator()
                else Image(bitmap = pageBitmap!!.asImageBitmap(), contentDescription = "PDF page ${pageIndex + 1}", modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp), contentScale = ContentScale.Fit)
                if (pageCount > 0) {
                    Text("Page ${pageIndex + 1} of $pageCount", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) }, enabled = pageIndex > 0) { Icon(Icons.Filled.NavigateBefore, contentDescription = "Previous page"); Text("Previous") }
                        TextButton(onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) }, enabled = pageIndex < pageCount - 1) { Text("Next"); Icon(Icons.Filled.NavigateNext, contentDescription = "Next page") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun decryptCachedBytes(file: java.io.File): ByteArray {
    val payload = file.readBytes()
    require(payload.size > 12) { "Encrypted cache file is incomplete." }
    val iv = payload.copyOfRange(0, 12)
    val ciphertext = payload.copyOfRange(12, payload.size)
    return Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.DECRYPT_MODE, offlineCacheKey(), GCMParameterSpec(128, iv))
        doFinal(ciphertext)
    }
}

private fun cachedAttachmentsAreValid(versionDirectory: java.io.File): Boolean {
    val manifestFile = java.io.File(versionDirectory, "assets.rvh")
    // Older cache versions did not persist an attachment manifest. Keep them usable
    // when their notes remain readable; all newly downloaded versions are fully checked.
    if (!manifestFile.exists()) return true
    val manifest = JSONArray(String(decryptCachedBytes(manifestFile), Charsets.UTF_8))
    for (index in 0 until manifest.length()) {
        val item = manifest.optJSONObject(index) ?: return false
        val assetId = item.optString("id")
        val expectedSize = item.optLong("byteSize", -1L)
        val expectedHash = item.optString("sha256").lowercase()
        if (!assetId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || expectedSize !in 1..(12L * 1024 * 1024) || !expectedHash.matches(Regex("[a-f0-9]{64}"))) return false
        val encryptedAsset = java.io.File(versionDirectory, "$assetId.rvh")
        if (!encryptedAsset.isFile || encryptedAsset.length() <= 12L) return false
        val plain = decryptCachedBytes(encryptedAsset)
        if (plain.size.toLong() != expectedSize) return false
        val actualHash = MessageDigest.getInstance("SHA-256").digest(plain).joinToString("") { "%02x".format(it) }
        if (!actualHash.equals(expectedHash, ignoreCase = true)) return false
    }
    return true
}

private fun reconcileDownloadedCache(
    context: Context,
    workspaceId: String,
    savedKeys: Set<String>
): Pair<Set<String>, Map<String, String>> {
    val valid = linkedSetOf<String>()
    val repair = linkedMapOf<String, String>()
    for (key in savedKeys) {
        val parts = key.split(":")
        if (parts.size != 2) { repair[key] = "UNKNOWN"; continue }
        val resourceId = parts[0]
        val version = parts[1].toIntOrNull()
        if (!resourceId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || version == null || version <= 0 || !workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
            repair[key] = "UNKNOWN"; continue
        }
        val directory = java.io.File(context.filesDir, "offline_learning/$workspaceId/$resourceId/v$version")
        val notes = java.io.File(directory, "content.rvh")
        val reason = when {
            !notes.isFile -> "NOTES_MISSING"
            notes.length() <= 12L -> "NOTES_TRUNCATED"
            else -> runCatching { readCachedResource(context, workspaceId, resourceId, version); Unit }
                .fold(onSuccess = { inspectCachedAttachmentReason(directory) }, onFailure = { "NOTES_AUTH_FAILED" })
        }
        if (reason == null) valid.add(key) else repair[key] = reason
    }
    return valid to repair
}

/** Returns a bounded diagnostic code; never returns exception text or local paths. */
private fun inspectCachedAttachmentReason(versionDirectory: java.io.File): String? {
    val manifestFile = java.io.File(versionDirectory, "assets.rvh")
    if (!manifestFile.exists()) return null // legacy cache: attachment manifest was not stored
    val manifest = runCatching { JSONArray(String(decryptCachedBytes(manifestFile), Charsets.UTF_8)) }
        .getOrElse { return "ATTACHMENT_MANIFEST_INVALID" }
    for (index in 0 until manifest.length()) {
        val item = manifest.optJSONObject(index) ?: return "ATTACHMENT_MANIFEST_INVALID"
        val assetId = item.optString("id")
        val expectedSize = item.optLong("byteSize", -1L)
        val expectedHash = item.optString("sha256").lowercase()
        if (!assetId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || expectedSize !in 1..(12L * 1024 * 1024) || !expectedHash.matches(Regex("[a-f0-9]{64}"))) return "ATTACHMENT_MANIFEST_INVALID"
        val encryptedAsset = java.io.File(versionDirectory, "$assetId.rvh")
        if (!encryptedAsset.isFile) return "ATTACHMENT_MISSING"
        if (encryptedAsset.length() <= 12L) return "ATTACHMENT_TRUNCATED"
        val plain = runCatching { decryptCachedBytes(encryptedAsset) }.getOrElse { return "ATTACHMENT_AUTH_FAILED" }
        if (plain.size.toLong() != expectedSize) return "ATTACHMENT_SIZE_MISMATCH"
        val actualHash = MessageDigest.getInstance("SHA-256").digest(plain).joinToString("") { "%02x".format(it) }
        if (!actualHash.equals(expectedHash, ignoreCase = true)) return "ATTACHMENT_HASH_MISMATCH"
    }
    return null
}

private fun resourceCacheDirectory(context: Context, workspaceId: String, resourceId: String) =
    java.io.File(context.filesDir, "offline_learning/$workspaceId/$resourceId")

private data class CacheResourceUsage(val resourceId: String, val version: Int, val bytes: Long)

private data class CacheStorageSummary(
    val totalBytes: Long = 0L,
    val savedVersions: Int = 0,
    val temporaryDirectories: Int = 0,
    val temporaryBytes: Long = 0L
)

/** Read-only, workspace-scoped size inventory for verified saved resource versions. */
private fun cacheResourceUsage(context: Context, workspaceId: String, downloadedKeys: Set<String>): List<CacheResourceUsage> {
    if (!workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return emptyList()
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId")
    if (!root.isDirectory) return emptyList()
    return downloadedKeys.mapNotNull { key ->
        val parts = key.split(":")
        if (parts.size != 2 || !parts[0].matches(Regex("[A-Za-z0-9_-]{1,128}"))) return@mapNotNull null
        val version = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        val resourceDir = java.io.File(root, parts[0]).canonicalFile
        val versionDir = java.io.File(resourceDir, "v$version").canonicalFile
        val rootPath = root.canonicalPath.trimEnd(java.io.File.separatorChar) + java.io.File.separator
        val resourcePath = resourceDir.canonicalPath
        val versionPath = versionDir.canonicalPath
        if (!resourcePath.startsWith(rootPath) || !versionPath.startsWith(resourcePath.trimEnd(java.io.File.separatorChar) + java.io.File.separator) || !versionDir.isDirectory) return@mapNotNull null
        var bytes = 0L
        versionDir.walkTopDown().filter { it.isFile }.forEach { bytes += it.length().coerceAtLeast(0L) }
        CacheResourceUsage(parts[0], version, bytes)
    }.sortedWith(compareByDescending<CacheResourceUsage> { it.bytes }.thenBy { it.resourceId }.thenByDescending { it.version })
}

/** Read-only inventory: never removes staging or backup directories because a worker may still own them. */
private fun cacheStorageSummary(context: Context, workspaceId: String): CacheStorageSummary {
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId")
    if (!root.exists() || !root.isDirectory) return CacheStorageSummary()
    var totalBytes = 0L
    var temporaryBytes = 0L
    var savedVersions = 0
    var temporaryDirectories = 0
    root.walkTopDown().forEach { file ->
        if (file.isFile) {
            val size = file.length().coerceAtLeast(0L)
            totalBytes += size
            if (file.parentFile?.name?.endsWith(".staging") == true || file.parentFile?.name?.endsWith(".backup") == true) {
                temporaryBytes += size
            }
        } else if (file.isDirectory) {
            val name = file.name
            if (name.matches(Regex("v[1-9][0-9]*"))) savedVersions++
            if (name.endsWith(".staging") || name.endsWith(".backup")) temporaryDirectories++
        }
    }
    return CacheStorageSummary(totalBytes, savedVersions, temporaryDirectories, temporaryBytes)
}


private data class StagingCleanupResult(val removed: Int, val message: String)

/**
 * Removes only staging directories with no file activity for 24 hours.
 * Any queued download file blocks cleanup for the workspace. Backup directories
 * are deliberately excluded because they may be the only recoverable old copy.
 */
private fun cleanupAbandonedStaging(
    context: Context,
    workspaceId: String,
    nowMillis: Long = System.currentTimeMillis()
): StagingCleanupResult {
    if (!workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
        return StagingCleanupResult(0, "Cleanup skipped: workspace identifier was not safe.")
    }
    val queueDir = java.io.File(context.filesDir, "learning_download_queue")
    if (queueDir.isDirectory && queueDir.listFiles()?.any { it.isFile && it.extension.equals("json", true) } == true) {
        return StagingCleanupResult(0, "Cleanup skipped because a download is queued or may still be running. Try again after downloads finish.")
    }
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId")
    if (!root.isDirectory) return StagingCleanupResult(0, "No abandoned download workspaces were found.")
    val canonicalRoot = runCatching { root.canonicalFile }.getOrNull()
        ?: return StagingCleanupResult(0, "Cleanup skipped: offline storage path could not be verified.")
    val cutoff = nowMillis - TimeUnit.HOURS.toMillis(24)
    var removed = 0
    root.walkTopDown().filter { it.isDirectory && it.name.endsWith(".staging") }.toList().forEach { candidate ->
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return@forEach
        if (!canonical.path.startsWith(canonicalRoot.path + java.io.File.separator)) return@forEach
        val latestActivity = runCatching { candidate.walkTopDown().maxOfOrNull { it.lastModified() } ?: candidate.lastModified() }.getOrDefault(Long.MAX_VALUE)
        if (latestActivity > 0L && latestActivity < cutoff && candidate.exists() && candidate.deleteRecursively()) removed++
    }
    return StagingCleanupResult(removed, if (removed == 0) "No safely identifiable abandoned staging folders were old enough to remove." else "Removed $removed abandoned staging folder(s). Saved resources and recovery backups were preserved.")
}

private fun deleteCachedVersion(context: Context, workspaceId: String, resourceId: String, version: Int): Boolean {
    val root = java.io.File(resourceCacheDirectory(context, workspaceId, resourceId), "v$version")
    if (!root.exists()) return true
    val deleted = root.deleteRecursively()
    val parent = root.parentFile
    if (parent != null && parent.isDirectory && parent.listFiles().isNullOrEmpty()) parent.delete()
    return deleted
}

private fun deleteCachedResource(context: Context, workspaceId: String, resourceId: String): Boolean {
    val root = resourceCacheDirectory(context, workspaceId, resourceId)
    if (!root.exists()) return true
    return root.deleteRecursively()
}

private fun formatStorageBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

private fun offlineCacheKey(): SecretKey {
    val alias = "rvh_offline_resource_cache_key"
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    return (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
        init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
    }.generateKey()
}
