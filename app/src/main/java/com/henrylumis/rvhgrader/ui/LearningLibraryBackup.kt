package com.henrylumis.rvhgrader.ui

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Composable
internal fun LearningLibraryBackupDialog(
    workspaceId: String,
    downloadedKeys: Set<String>,
    onDismiss: () -> Unit,
    onRestored: (Set<String>, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Back up only downloaded learning materials. The archive is encrypted with a password you choose; RVH cannot recover a forgotten password.") }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { runCatching { createPortableLearningBackup(context, workspaceId, downloadedKeys, password) } }
            result.onSuccess { bytes ->
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Couldn't open the selected backup destination.") }
                    .onSuccess { message = "Encrypted learning-library backup saved. Keep the password somewhere safe." }
                    .onFailure { message = it.message ?: "Backup could not be saved." }
            }.onFailure { message = it.message ?: "Backup could not be created." }
            busy = false
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream(); val buffer = ByteArray(8192); var total = 0
                    while (true) { val count = input.read(buffer); if (count < 0) break; total += count; require(total <= 120 * 1024 * 1024) { "Backup file is too large." }; out.write(buffer, 0, count) }
                    out.toByteArray()
                } ?: error("Couldn't read the selected backup file.")
                restorePortableLearningBackup(context, workspaceId, bytes, password)
            } }
            result.onSuccess { restored ->
                val summary = if (restored.isEmpty()) "No new versions were restored; matching offline copies already exist on this device." else "Restored ${restored.size} learning-resource version(s). Existing offline copies were left unchanged."
                onRestored(restored, summary)
            }
                .onFailure { message = it.message ?: "Backup could not be restored." }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Offline library backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(message, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Backup password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Text("Use at least 10 characters. This password encrypts the backup independently of this phone, so it can be restored after reinstalling RVH Edu or changing devices.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                TextButton(enabled = !busy && password.length >= 10 && downloadedKeys.isNotEmpty(), onClick = { createBackup.launch("RVH-learning-library-backup.rvhb") }) { Text("Create encrypted backup") }
                TextButton(enabled = !busy && password.length >= 10, onClick = { openBackup.launch(arrayOf("application/octet-stream", "application/zip", "application/x-zip-compressed")) }) { Text("Restore from backup") }
                TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") }
            }
        }
    )
}

private fun createPortableLearningBackup(context: Context, workspaceId: String, keys: Set<String>, password: String): ByteArray {
    require(password.length >= 10) { "Use a backup password of at least 10 characters." }
    require(workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) { "Invalid workspace." }
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId")
    val zipBytes = ByteArrayOutputStream()
    val included = JSONArray()
    var totalPlainBytes = 0L
    require(keys.size <= 2000) { "The backup contains too many saved versions." }
    ZipOutputStream(zipBytes).use { zip ->
        keys.sorted().forEach { key ->
            val parts = key.split(":")
            require(parts.size == 2 && parts[0].matches(Regex("[A-Za-z0-9_-]{1,128}"))) { "A saved resource identifier is invalid." }
            val version = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: error("A saved resource version is invalid.")
            val directory = java.io.File(root, "${parts[0]}/v$version").canonicalFile
            require(directory.isDirectory && directory.path.startsWith(root.canonicalPath + java.io.File.separator)) { "A saved resource is missing or unsafe." }
            val content = java.io.File(directory, "content.rvh")
            require(content.isFile) { "A saved resource is incomplete. Repair it before backing it up." }
            // Validate every encrypted file before exporting any plaintext into the archive.
            val plainFiles = linkedMapOf<String, ByteArray>()
            directory.listFiles()?.filter { it.isFile && it.extension == "rvh" }?.forEach { file ->
                val safeName = file.name
                require(safeName == "content.rvh" || safeName == "assets.rvh" || safeName.matches(Regex("[A-Za-z0-9_-]{1,128}\\.rvh"))) { "A cached attachment name is invalid." }
                val plain = decryptDeviceCache(file.readBytes())
                totalPlainBytes += plain.size
                require(totalPlainBytes <= 100L * 1024 * 1024) { "The backup exceeds the 100 MB export limit." }
                plainFiles[safeName] = plain
            }
            require("content.rvh" in plainFiles) { "A saved resource has no readable notes." }
            val manifestBytes = plainFiles["assets.rvh"]
            if (manifestBytes != null) {
                val manifest = JSONArray(String(manifestBytes, Charsets.UTF_8))
                for (i in 0 until manifest.length()) {
                    val item = manifest.getJSONObject(i); val id = item.getString("id")
                    require(id.matches(Regex("[A-Za-z0-9_-]{1,128}")))
                    val asset = plainFiles["$id.rvh"] ?: error("A saved attachment is missing.")
                    require(asset.size.toLong() == item.getLong("byteSize"))
                    require(sha256(asset).equals(item.getString("sha256"), true))
                }
            }
            plainFiles.forEach { (name, bytes) -> zip.putNextEntry(ZipEntry("payload/${parts[0]}/v$version/$name")); zip.write(bytes); zip.closeEntry() }
            included.put(key)
        }
        val manifest = JSONObject().put("format", "RVH_LEARNING_BACKUP_1").put("workspaceId", workspaceId).put("versions", included)
        zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray(Charsets.UTF_8)); zip.closeEntry()
    }
    require(zipBytes.size() <= 100 * 1024 * 1024) { "The backup exceeds the 100 MB export limit." }
    return encryptPortableBackup(zipBytes.toByteArray(), password)
}

private fun restorePortableLearningBackup(context: Context, workspaceId: String, encrypted: ByteArray, password: String): Set<String> {
    require(password.length >= 10) { "Enter the backup password used when it was created." }
    require(workspaceId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) { "Invalid workspace." }
    val zipBytes = decryptPortableBackup(encrypted, password)
    require(zipBytes.size <= 100 * 1024 * 1024) { "The backup contents exceed the restore limit." }
    val files = linkedMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
        var total = 0L; var count = 0
        while (true) {
            val entry = zip.nextEntry ?: break
            count++; require(count <= 2500) { "The backup contains too many files." }
            require(!entry.isDirectory && !entry.name.startsWith("/") && !entry.name.contains("\\") && !entry.name.split("/").any { it == ".." }) { "The backup contains an unsafe path." }
            val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
            while (true) { val n = zip.read(buffer); if (n < 0) break; total += n; require(total <= 100L * 1024 * 1024) { "The backup expands beyond the restore limit." }; out.write(buffer, 0, n) }
            require(files.put(entry.name, out.toByteArray()) == null) { "The backup contains duplicate file names." }
            zip.closeEntry()
        }
    }
    val manifest = JSONObject(String(files["manifest.json"] ?: error("Backup manifest is missing."), Charsets.UTF_8))
    require(manifest.optString("format") == "RVH_LEARNING_BACKUP_1") { "This backup format is not supported." }
    require(manifest.optString("workspaceId") == workspaceId) { "This backup belongs to a different school workspace." }
    val versions = manifest.optJSONArray("versions") ?: error("Backup version list is missing.")
    require(versions.length() in 1..2000) { "The backup version list is empty or too large." }
    val declaredKeys = linkedSetOf<String>()
    for (i in 0 until versions.length()) {
        val key = versions.optString(i)
        val parts = key.split(":")
        val numericVersion = parts.getOrNull(1)?.toIntOrNull() ?: 0
        require(parts.size == 2 && parts[0].matches(Regex("[A-Za-z0-9_-]{1,128}")) && numericVersion > 0 && parts[1] == numericVersion.toString()) { "Backup resource version is invalid." }
        require(declaredKeys.add(key)) { "Backup contains a duplicate resource version." }
    }
    // Reject payloads that are not explicitly represented in the manifest. This prevents
    // hidden or orphaned files from being silently carried into the device cache.
    files.keys.filter { it != "manifest.json" }.forEach { path ->
        val parts = path.split("/")
        require(parts.size == 4 && parts[0] == "payload" && parts[1].matches(Regex("[A-Za-z0-9_-]{1,128}")) && parts[2].matches(Regex("v[1-9][0-9]*"))) { "Backup contains an unexpected payload path." }
        val version = parts[2].removePrefix("v")
        require("${parts[1]}:$version" in declaredKeys) { "Backup contains an undeclared resource version." }
        require(parts[3] == "content.rvh" || parts[3] == "assets.rvh" || parts[3].matches(Regex("[A-Za-z0-9_-]{1,128}\\.rvh"))) { "Backup contains an invalid cache filename." }
    }
    declaredKeys.forEach { key ->
        val (resourceId, version) = key.split(":")
        require("payload/$resourceId/v$version/content.rvh" in files) { "A backup version is missing its notes." }
        val prefix = "payload/$resourceId/v$version/"
        val assetManifestBytes = files["${prefix}assets.rvh"]
        if (assetManifestBytes != null) {
            val assetManifest = JSONArray(String(assetManifestBytes, Charsets.UTF_8))
            val declaredAssets = hashSetOf<String>()
            for (j in 0 until assetManifest.length()) {
                val item = assetManifest.optJSONObject(j) ?: error("A backup attachment record is invalid.")
                val id = item.optString("id")
                val expectedSize = item.optLong("byteSize", -1L)
                val expectedHash = item.optString("sha256")
                require(id.matches(Regex("[A-Za-z0-9_-]{1,128}")) && declaredAssets.add(id)) { "A backup attachment identifier is invalid." }
                require(expectedSize in 1..(12L * 1024 * 1024) && expectedHash.matches(Regex("[a-fA-F0-9]{64}"))) { "A backup attachment record is invalid." }
                val bytes = files["$prefix$id.rvh"] ?: error("A backup attachment is missing.")
                require(bytes.size.toLong() == expectedSize && sha256(bytes).equals(expectedHash, true)) { "A backup attachment failed its integrity check." }
            }
            files.keys.filter { it.startsWith(prefix) && it != "${prefix}content.rvh" && it != "${prefix}assets.rvh" }.forEach { path ->
                require(path.removePrefix(prefix).removeSuffix(".rvh") in declaredAssets) { "Backup contains an undeclared attachment." }
            }
        }
    }
    val root = java.io.File(context.filesDir, "offline_learning/$workspaceId")
    require(root.exists() || root.mkdirs()) { "Couldn't prepare private offline storage." }
    val staged = mutableListOf<Pair<String, Pair<java.io.File, java.io.File>>>()
    val committed = mutableListOf<java.io.File>()
    try {
        for (key in declaredKeys) {
            val parts = key.split(":")
            val version = parts[1].toInt()
            val destination = java.io.File(root, "${parts[0]}/v$version").canonicalFile
            require(destination.path.startsWith(root.canonicalPath + java.io.File.separator))
            if (destination.exists()) continue // Never overwrite an existing offline copy.
            val prefix = "payload/${parts[0]}/v$version/"
            val payload = files.filterKeys { it.startsWith(prefix) }
            val parent = destination.parentFile ?: error("Invalid restore destination.")
            require(parent.exists() || parent.mkdirs()) { "Could not prepare the resource folder." }
            val staging = java.io.File(parent, ".${destination.name}.restore-${System.nanoTime()}.staging")
            require(staging.mkdirs()) { "Couldn't prepare a restore workspace." }
            try {
                payload.forEach { (path, bytes) -> writeDeviceCache(java.io.File(staging, path.removePrefix(prefix)), bytes) }
                staged += key to (staging to destination)
            } catch (failure: Exception) {
                staging.deleteRecursively()
                throw failure
            }
        }
        staged.forEach { (_, pair) ->
            val (staging, destination) = pair
            require(!destination.exists() && staging.renameTo(destination)) { "Couldn't safely commit a restored offline version." }
            committed += destination
        }
        return staged.map { it.first }.toSet()
    } catch (failure: Exception) {
        committed.asReversed().forEach { it.deleteRecursively() }
        staged.forEach { it.second.first.deleteRecursively() }
        throw failure
    }
}

private fun decryptDeviceCache(payload: ByteArray): ByteArray {
    require(payload.size > 12) { "Encrypted cache file is incomplete." }
    val iv = payload.copyOfRange(0, 12); val encrypted = payload.copyOfRange(12, payload.size)
    return Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.DECRYPT_MODE, deviceCacheKey(), GCMParameterSpec(128, iv)); doFinal(encrypted) }
}
private fun writeDeviceCache(file: java.io.File, plain: ByteArray) {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, deviceCacheKey()) }
    file.writeBytes(cipher.iv + cipher.doFinal(plain))
}
private fun deviceCacheKey(): javax.crypto.SecretKey {
    val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey("rvh_offline_resource_cache_key", null) as? javax.crypto.SecretKey)?.let { return it }
    return javax.crypto.KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
        init(KeyGenParameterSpec.Builder("rvh_offline_resource_cache_key", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
    }.generateKey()
}
private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
private fun encryptPortableBackup(plain: ByteArray, password: String): ByteArray {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }; val key = deriveBackupKey(password, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
    return "RVHBK001".toByteArray(Charsets.US_ASCII) + salt + cipher.iv + cipher.doFinal(plain)
}
private fun decryptPortableBackup(payload: ByteArray, password: String): ByteArray {
    require(payload.size > 36 && String(payload.copyOfRange(0, 8), Charsets.US_ASCII) == "RVHBK001") { "This is not a supported RVH learning-library backup." }
    val salt = payload.copyOfRange(8, 24); val iv = payload.copyOfRange(24, 36); val ciphertext = payload.copyOfRange(36, payload.size)
    return runCatching {
        Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.DECRYPT_MODE, deriveBackupKey(password, salt), GCMParameterSpec(128, iv)); doFinal(ciphertext) }
    }.getOrElse { throw IllegalArgumentException("The backup password is incorrect or the file is damaged.") }
}
private fun deriveBackupKey(password: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, 210000, 256)
    return try { SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") } finally { spec.clearPassword() }
}
