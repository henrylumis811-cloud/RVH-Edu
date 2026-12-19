package com.henrylumis.rvhgrader

import android.app.Activity
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class InvitationAcceptanceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = intent?.data?.getQueryParameter("token").orEmpty()
        setContent { InvitationAcceptanceScreen(this, token) }
    }
}

@Composable
private fun InvitationAcceptanceScreen(activity: Activity, initialToken: String) {
    val preferences = remember { activity.getSharedPreferences("rvh_central_session", Activity.MODE_PRIVATE) }
    var apiBase by remember { mutableStateOf(preferences.getString("api_base", "") ?: "") }
    var token by remember { mutableStateOf(initialToken) }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF2457C5), secondary = Color(0xFF078B83))) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF4F7FC)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("RVH EDU", color = Color(0xFF102A56), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(10.dp))
                Text(if (completed) "You're connected to your school" else "Accept school invitation", color = Color(0xFF18243A), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Create your RVH account to join the school. Your personal workspace remains separate from your school membership.", color = Color(0xFF64748B))
                Spacer(Modifier.height(20.dp))
                if (!completed) {
                    OutlinedTextField(apiBase, { apiBase = it.trim() }, label = { Text("RVH Central API URL (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(token, { token = it.trim() }, label = { Text("Invitation token") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(displayName, { displayName = it }, label = { Text("Your full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(password, { password = it }, label = { Text("Create password (at least 12 characters)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(confirmPassword, { confirmPassword = it }, label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            busy = true; message = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { acceptInvitation(apiBase, token, displayName, password) }
                                busy = false
                                message = result.message
                                if (result.accepted) {
                                    preferences.edit().putString("api_base", apiBase.trim().trimEnd('/')).apply()
                                    result.sessionToken?.let { session ->
                                        runCatching { InvitationSessionVault.save(activity, apiBase.trim().trimEnd('/'), session) }
                                    }
                                    completed = true
                                }
                            }
                        },
                        enabled = !busy && apiBase.startsWith("https://") && token.length >= 40 && displayName.trim().length >= 2 && password.length >= 12 && password == confirmPassword,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (busy) CircularProgressIndicator() else Text("Create account and join school")
                    }
                }
                if (message.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(message, color = if (completed) Color(0xFF078B83) else MaterialTheme.colorScheme.error)
                }
                if (completed) {
                    Spacer(Modifier.height(16.dp))
                    Text("Your account and school membership have been created. You can now return to RVH Edu. Your local grading data remains available offline.", color = Color(0xFF18243A))
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { activity.finish() }, modifier = Modifier.fillMaxWidth()) { Text("Return to RVH Edu") }
                }
            }
        }
    }
}

private data class InvitationResult(val accepted: Boolean, val message: String, val sessionToken: String? = null)

private fun acceptInvitation(apiBase: String, token: String, displayName: String, password: String): InvitationResult {
    var connection: HttpURLConnection? = null
    return try {
        val base = apiBase.trim().trimEnd('/')
        if (!base.startsWith("https://")) return InvitationResult(false, "Use the official HTTPS address supplied by your RVH administrator.")
        connection = (URL("$base/api/v1/invitations/accept").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        val payload = JSONObject().put("token", token).put("displayName", displayName.trim()).put("password", password).toString()
        connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code in 200..299 && JSONObject(response).optBoolean("accepted")) {
            val schoolName = JSONObject(response).optJSONObject("school")?.optString("name").orEmpty()
            val sessionToken = JSONObject(response).optJSONObject("session")?.optString("token")?.takeIf { it.isNotBlank() }
            InvitationResult(true, if (schoolName.isNotBlank()) "Invitation accepted. Welcome to $schoolName." else "Invitation accepted successfully.", sessionToken)
        } else {
            val error = runCatching { JSONObject(response).optString("error") }.getOrDefault("")
            InvitationResult(false, when (error) {
                "invitation_invalid_or_unavailable", "invitation_expired_or_unavailable" -> "This invitation is invalid, expired or has already been used. Ask the school for a new invitation."
                "account_exists_sign_in_to_accept" -> "An RVH account already exists for this email. Sign in to that account before accepting the invitation."
                "already_active_school_member" -> "This account is already an active member of the school."
                else -> "We couldn't accept this invitation (HTTP $code). Check the API address and try again."
            })
        }
    } catch (_: Exception) {
        InvitationResult(false, "Couldn't reach RVH Central. Check your internet connection and API address, then try again.")
    } finally { connection?.disconnect() }
}

/** Stores the new central session encrypted with a non-exportable Android Keystore key. */
private object InvitationSessionVault {
    private const val PREFS = "rvh_central_session"
    private const val KEY_ALIAS = "rvh_central_session_key"

    fun save(activity: Activity, apiBase: String, token: String) {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        ).apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
        }.generateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
            .putString("api_base", apiBase)
            .putString("session_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("session_ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }
}
