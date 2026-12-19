package com.henrylumis.rvhgrader.ui

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private data class CentralWorkspace(val id: String, val type: String, val name: String, val role: String, val code: String?, val district: String?)
private data class CentralAccountState(val message: String, val accountName: String? = null, val email: String? = null, val workspaces: List<CentralWorkspace> = emptyList())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CentralAccountScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rvh_central_session", Context.MODE_PRIVATE) }
    var apiBase by remember { mutableStateOf(prefs.getString("api_base", "") ?: "") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(CentralAccountState("Sign in to RVH Central to view your account workspaces.")) }
    var busy by remember { mutableStateOf(false) }
    var selectedWorkspace by remember { mutableStateOf("") }
    var showLearningLibrary by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            busy = true
            val token = CentralSessionVault.read(context)
            val result = withContext(Dispatchers.IO) { if (token == null) CentralAccountState("Sign in to continue.") else loadCentralWorkspaces(apiBase, token) }
            state = result
            if (selectedWorkspace.isBlank()) selectedWorkspace = result.workspaces.firstOrNull()?.id.orEmpty()
            busy = false
        }
    }

    LaunchedEffect(Unit) {
        val token = CentralSessionVault.read(context)
        if (token != null && apiBase.startsWith("https://")) refresh()
    }

    if (showLearningLibrary) {
        val token = CentralSessionVault.read(context)
        if (token != null && selectedWorkspace.isNotBlank()) {
            LearningLibraryScreen(apiBase, selectedWorkspace, token, canAuthor = state.workspaces.firstOrNull { it.id == selectedWorkspace }?.role in listOf("owner", "school_admin", "teacher", "content_editor")) { showLearningLibrary = false }
        } else {
            LaunchedEffect(Unit) { showLearningLibrary = false }
        }
        return
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("RVH Central account") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(apiBase, { apiBase = it.trim(); prefs.edit().putString("api_base", apiBase.trimEnd('/')).apply() }, label = { Text("RVH Central HTTPS address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            if (state.email == null) {
                item { OutlinedTextField(email, { email = it }, label = { Text("Email address") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
                item {
                    Button(onClick = {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { centralLogin(apiBase, email, password) }
                            if (result.token != null) {
                                prefs.edit().putString("api_base", apiBase.trimEnd('/')).apply()
                                runCatching { CentralSessionVault.save(context, result.token) }
                                password = ""
                                state = CentralAccountState(result.message, result.name, result.email)
                                refresh()
                            } else state = CentralAccountState(result.message)
                            busy = false
                        }
                    }, enabled = !busy && apiBase.startsWith("https://") && email.contains("@") && password.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp)) else Text("Sign in")
                    }
                }
            } else {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(state.accountName ?: "RVH account", style = MaterialTheme.typography.titleMedium)
                                Text(state.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.CloudDone, contentDescription = "Connected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item { Text("Your workspaces", style = MaterialTheme.typography.titleLarge) }
                item {
                    Button(onClick = { showLearningLibrary = true }, enabled = selectedWorkspace.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Open learning library")
                    }
                }
                items(state.workspaces, key = { it.id }) { workspace ->
                    Card(Modifier.fillMaxWidth().clickable { selectedWorkspace = workspace.id }, colors = CardDefaults.cardColors(containerColor = if (selectedWorkspace == workspace.id) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(if (workspace.type == "personal") Icons.Filled.AccountCircle else Icons.Filled.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(workspace.name, style = MaterialTheme.typography.titleMedium)
                                Text("${workspace.type.replaceFirstChar { it.uppercase() }} · ${workspace.role}" + (workspace.code?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
                                workspace.district?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            RadioButton(selected = selectedWorkspace == workspace.id, onClick = { selectedWorkspace = workspace.id })
                        }
                    }
                }
                item {
                    Text("Selecting a workspace here records your current choice only. It does not move, merge or upload offline learner records. School-specific academic data isolation will be connected before shared school records are enabled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    OutlinedButton(onClick = {
                        busy = true
                        scope.launch {
                            val token = CentralSessionVault.read(context)
                            if (token != null) withContext(Dispatchers.IO) { centralLogout(apiBase, token) }
                            CentralSessionVault.clear(context)
                            state = CentralAccountState("You have signed out. Your offline grading records remain on this device.")
                            selectedWorkspace = ""
                            busy = false
                        }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Logout, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Sign out of RVH Central") }
                }
            }
            item { Text(state.message, color = if (state.email != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
            if (busy && state.email != null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
    }
}

private data class CentralLoginResult(val token: String? = null, val name: String? = null, val email: String? = null, val message: String)

private fun centralLogin(base: String, email: String, password: String): CentralLoginResult {
    var c: HttpURLConnection? = null
    return try {
        val root = base.trim().trimEnd('/')
        if (!root.startsWith("https://")) return CentralLoginResult(message = "Use the official HTTPS address for RVH Central.")
        c = (URL("$root/api/v1/auth/login").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 15000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8"); setRequestProperty("Accept", "application/json")
        }
        c.outputStream.use { it.write(JSONObject().put("email", email.trim()).put("password", password).put("deviceLabel", "RVH Edu Android").toString().toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        val json = JSONObject(body)
        if (code in 200..299) {
            val account = json.optJSONObject("account")
            val token = json.optJSONObject("session")?.optString("token")?.takeIf { it.isNotBlank() }
            if (token == null) CentralLoginResult(message = "RVH Central did not return a valid session.")
            else CentralLoginResult(token, account?.optString("displayName"), account?.optString("email"), "Signed in successfully.")
        } else CentralLoginResult(message = if (code == 401) "Email or password is incorrect, or the account is unavailable." else "Sign-in failed (HTTP $code). Try again later.")
    } catch (_: Exception) { CentralLoginResult(message = "Couldn't reach RVH Central. Check your connection and API address.") }
    finally { c?.disconnect() }
}

private fun loadCentralWorkspaces(base: String, token: String): CentralAccountState {
    var c: HttpURLConnection? = null
    return try {
        if (!base.startsWith("https://")) return CentralAccountState("RVH Central connections must use HTTPS.")
        c = (URL("${base.trimEnd('/')}/api/v1/auth/workspaces").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 15000; setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code == 401) return CentralAccountState("Your RVH session has expired. Sign in again.")
        if (code !in 200..299) return CentralAccountState("Couldn't load workspaces (HTTP $code).", accountName = "RVH account", email = "Session active")
        val json = JSONObject(body)
        val accountRequest = (URL("${base.trimEnd('/')}/api/v1/auth/me").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 8000; readTimeout = 10000; setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
        }
        val accountJson = try { JSONObject(accountRequest.inputStream.bufferedReader().use { it.readText() }) } finally { accountRequest.disconnect() }
        val account = accountJson.optJSONObject("account")
        val list = json.optJSONArray("workspaces")
        val workspaces = (0 until (list?.length() ?: 0)).mapNotNull { i ->
            val item = list?.optJSONObject(i) ?: return@mapNotNull null
            val school = item.optJSONObject("school")
            CentralWorkspace(item.optString("id"), item.optString("type"), item.optString("name"), item.optString("role"), school?.optString("code")?.takeIf { it.isNotBlank() }, school?.optString("district")?.takeIf { it.isNotBlank() })
        }
        CentralAccountState(if (workspaces.isEmpty()) "Your account has no active workspaces yet." else "Your RVH workspaces are up to date.", accountName = account?.optString("displayName"), email = account?.optString("email"), workspaces = workspaces)
    } catch (_: Exception) { CentralAccountState("Couldn't load workspaces. Your local grading app remains available.", accountName = "RVH account", email = "Session active") }
    finally { c?.disconnect() }
}

private fun centralLogout(base: String, token: String) {
    if (!base.startsWith("https://")) return
    var c: HttpURLConnection? = null
    try {
        c = (URL("${base.trimEnd('/')}/api/v1/auth/logout").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 5000; readTimeout = 5000; setRequestProperty("Authorization", "Bearer $token")
        }
        c.responseCode
    } catch (_: Exception) { } finally { c?.disconnect() }
}

internal object CentralSessionVault {
    private const val PREFS = "rvh_central_session"
    private const val KEY_ALIAS = "rvh_central_session_key"
    fun save(context: Context, token: String) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = (store.getKey(KEY_ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        }.generateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("session_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).putString("session_ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }
    fun read(context: Context): String? {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val ivText = prefs.getString("session_iv", null) ?: return null
            val dataText = prefs.getString("session_ciphertext", null) ?: return null
            val iv = Base64.decode(ivText, Base64.NO_WRAP)
            val data = Base64.decode(dataText, Base64.NO_WRAP)
            val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(KEY_ALIAS, null) as? SecretKey ?: return null
            Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)); String(doFinal(data), Charsets.UTF_8) }
        } catch (_: Exception) { null }
    }
    fun clear(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("session_iv").remove("session_ciphertext").apply() }
}
