package com.henrylumis.rvhadmin

import android.app.Activity
import android.os.Bundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private val Navy = Color(0xFF102A56)
private val Blue = Color(0xFF2457C5)
private val Teal = Color(0xFF078B83)
private val Page = Color(0xFFF4F7FC)
private val Ink = Color(0xFF18243A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RvhAdminApp(this) }
    }
}

private data class AdminAccount(val id: String, val name: String, val email: String, val roles: Set<String>)
private data class SchoolSummary(val id: String, val name: String, val code: String, val type: String, val district: String, val status: String)
private data class SchoolInvitation(val id: String, val email: String, val role: String, val status: String, val expiresAt: String)
private data class InvitationCreation(val token: String?, val delivery: String)
private data class PlatformMetrics(
    val totalUsers: Int, val activeUsers: Int, val suspendedUsers: Int, val activeUsers30d: Int,
    val totalSchools: Int, val activeSchools: Int, val activeMemberships: Int,
    val publishedResources: Int, val activeSubscriptions: Int, val auditEvents24h: Int
)
private data class PlatformActivityEvent(
    val id: String, val eventType: String, val targetType: String?,
    val actorName: String, val workspaceName: String?, val createdAt: String
)
private data class PlatformOverview(val metrics: PlatformMetrics, val activity: List<PlatformActivityEvent>)
private data class ApiResult<T>(val value: T? = null, val error: String? = null)

@Composable
private fun RvhAdminApp(activity: Activity) {
    val scope = rememberCoroutineScope()
    var baseUrl by remember { mutableStateOf("https://") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<AdminAccount?>(null) }
    var sessionToken by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("Overview") }

    LaunchedEffect(Unit) {
        val saved = SessionVault.read(activity)
        if (saved != null) {
            baseUrl = saved.first
            loading = true
            val me = withContext(Dispatchers.IO) { AdminApi.me(saved.first, saved.second) }
            account = me.value
            sessionToken = saved.second
            if (me.error != null) {
                SessionVault.clear(activity)
                message = "Your session expired. Please sign in again."
            }
            loading = false
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(primary = Blue, secondary = Teal, background = Page, surface = Color.White)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Page) {
            if (account == null) {
                LoginScreen(
                    baseUrl = baseUrl, onBaseUrl = { baseUrl = it }, email = email, onEmail = { email = it },
                    password = password, onPassword = { password = it }, loading = loading, message = message,
                    onLogin = {
                        loading = true; message = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { AdminApi.login(baseUrl, email, password) }
                            loading = false
                            if (result.value != null) {
                                SessionVault.save(activity, baseUrl, result.value.second)
                                account = result.value.first
                                sessionToken = result.value.second
                                password = ""
                            } else message = result.error ?: "Sign-in failed."
                        }
                    }
                )
            } else {
                AdminHome(
                    account = account!!, apiBase = baseUrl, sessionToken = sessionToken, selected = selected, onSelect = { selected = it },
                    onLogout = {
                        val session = SessionVault.read(activity)
                        loading = true
                        scope.launch {
                            if (session != null) withContext(Dispatchers.IO) { AdminApi.logout(session.first, session.second) }
                            SessionVault.clear(activity)
                            account = null; sessionToken = ""; loading = false; selected = "Overview"
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LoginScreen(
    baseUrl: String, onBaseUrl: (String) -> Unit, email: String, onEmail: (String) -> Unit,
    password: String, onPassword: (String) -> Unit, loading: Boolean, message: String, onLogin: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(58.dp).background(Navy, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Text("RVH", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text("RVH Admin", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("Secure platform control", color = Color(0xFF64748B), fontSize = 15.sp)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(value = baseUrl, onValueChange = onBaseUrl, label = { Text("Central API URL (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = email, onValueChange = onEmail, label = { Text("Email address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = password, onValueChange = onPassword, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        if (message.isNotBlank()) {
            Spacer(Modifier.height(10.dp)); Text(message, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = onLogin, enabled = !loading && email.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Sign in securely")
        }
        Spacer(Modifier.height(14.dp))
        Text("Administrator access is verified by the RVH server. Installing or modifying this app cannot grant privileges.", color = Color(0xFF64748B), fontSize = 12.sp)
    }
}

@Composable
private fun AdminHome(account: AdminAccount, apiBase: String, sessionToken: String, selected: String, onSelect: (String) -> Unit, onLogout: () -> Unit) {
    val roles = account.roles
    val root = "root_admin" in roles
    val scope = rememberCoroutineScope()
    var schools by remember { mutableStateOf<List<SchoolSummary>>(emptyList()) }
    var schoolLoading by remember { mutableStateOf(false) }
    var schoolError by remember { mutableStateOf("") }
    var platformOverview by remember { mutableStateOf<PlatformOverview?>(null) }
    var overviewLoading by remember { mutableStateOf(false) }
    var overviewError by remember { mutableStateOf("") }
    var selectedSchool by remember { mutableStateOf<SchoolSummary?>(null) }
    var invitations by remember { mutableStateOf<List<SchoolInvitation>>(emptyList()) }
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf("teacher") }
    var inviteReason by remember { mutableStateOf("School staff onboarding") }
    var inviteMessage by remember { mutableStateOf("") }
    var inviteLoading by remember { mutableStateOf(false) }
    var lastInviteToken by remember { mutableStateOf("") }
    var showRegisterSchool by remember { mutableStateOf(false) }
    var schoolName by remember { mutableStateOf("") }
    var schoolCode by remember { mutableStateOf("") }
    var schoolType by remember { mutableStateOf("primary") }
    var schoolDistrict by remember { mutableStateOf("") }
    var schoolSubcounty by remember { mutableStateOf("") }
    var schoolAddress by remember { mutableStateOf("") }
    var schoolPhone by remember { mutableStateOf("") }
    var schoolContactEmail by remember { mutableStateOf("") }
    var registerLoading by remember { mutableStateOf(false) }
    var registerMessage by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(selected, apiBase, sessionToken) {
        if (selected == "Schools" || selected == "Overview") {
            schoolLoading = true; schoolError = ""
            val result = withContext(Dispatchers.IO) { AdminApi.schools(apiBase, sessionToken) }
            schools = result.value.orEmpty(); schoolError = result.error.orEmpty(); schoolLoading = false
            selectedSchool = null
        }
        if (root && (selected == "Overview" || selected == "Activity")) {
            overviewLoading = true; overviewError = ""
            val result = withContext(Dispatchers.IO) { AdminApi.platformOverview(apiBase, sessionToken) }
            platformOverview = result.value
            overviewError = result.error.orEmpty()
            overviewLoading = false
        }
    }
    val sections = buildList {
        add("Overview" to Icons.Default.Dashboard)
        if (root || "platform_admin" in roles) add("Schools" to Icons.Default.School)
        if (root || "billing_admin" in roles) add("Billing" to Icons.Default.Payments)
        if (root || "content_admin" in roles) add("Content" to Icons.Default.LibraryBooks)
        if (root || "support_admin" in roles) add("Support" to Icons.Default.SupportAgent)
        if (root || "infrastructure_admin" in roles) add("Infrastructure" to Icons.Default.Dns)
        if (root) {
            add("Activity" to Icons.Default.Timeline)
            add("Administrators" to Icons.Default.AdminPanelSettings)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("RVH ADMIN", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("Platform control centre", color = Color(0xFFCBD5E1), fontSize = 12.sp)
            }
            IconButton(onClick = onLogout) { Icon(Icons.Default.Logout, contentDescription = "Sign out", tint = Color.White) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text("Good day, ${account.name}", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(if (root) "Root administrator" else "Delegated administrator", color = Teal, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            Text(selected, color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (selected == "Overview") {
                if (root) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Total accounts", platformOverview?.metrics?.totalUsers?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.People, Modifier.weight(1f))
                        MetricCard("Active accounts · 30d", platformOverview?.metrics?.activeUsers30d?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.Person, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Schools", platformOverview?.metrics?.totalSchools?.toString() ?: if (schoolLoading) "…" else schools.size.toString(), Icons.Default.School, Modifier.weight(1f))
                        MetricCard("Subscriptions", platformOverview?.metrics?.activeSubscriptions?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.Payments, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Active schools", platformOverview?.metrics?.activeSchools?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.Domain, Modifier.weight(1f))
                        MetricCard("Memberships", platformOverview?.metrics?.activeMemberships?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.Groups, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Published content", platformOverview?.metrics?.publishedResources?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.LibraryBooks, Modifier.weight(1f))
                        MetricCard("Events · 24h", platformOverview?.metrics?.auditEvents24h?.toString() ?: if (overviewLoading) "…" else "—", Icons.Default.Timeline, Modifier.weight(1f))
                    }
                    if (overviewError.isNotBlank()) Text("Platform analytics: $overviewError", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    TextButton(onClick = { onSelect("Activity") }) { Text("View platform activity") }
                    Text("Recent platform activity", color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    platformOverview?.activity?.take(5)?.forEach { event -> ActivityCard(event) }
                    if (!overviewLoading && platformOverview?.activity.isNullOrEmpty()) Text("No audit activity has been recorded yet.", color = Color(0xFF64748B), fontSize = 12.sp)
                } else {
                    MetricCard("Schools", if (schoolLoading) "…" else schools.size.toString(), Icons.Default.School)
                    MetricCard("Access", "Delegated", Icons.Default.VerifiedUser)
                }
                InfoCard("Your access", "${roles.joinToString().ifBlank { "No active admin role" }}", Icons.Default.VerifiedUser)
                InfoCard("Security", "Your permissions are loaded from the central server for this signed-in account.", Icons.Default.Security)
                InfoCard("Platform connection", "Connected securely as ${account.email}.", Icons.Default.CloudDone)
            } else if (selected == "Activity") {
                Text("Audited platform events", color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Latest 25 events recorded by RVH Edu. This feed is visible to the Root Admin only.", color = Color(0xFF64748B), fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                if (overviewLoading) CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                if (overviewError.isNotBlank()) Text(overviewError, color = MaterialTheme.colorScheme.error)
                platformOverview?.activity?.forEach { event -> ActivityCard(event) }
                if (!overviewLoading && platformOverview?.activity.isNullOrEmpty() && overviewError.isBlank()) Text("No audit events have been recorded yet.", color = Color(0xFF64748B))
            } else if (selected == "Schools") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("School registry", color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${schools.size} registered", color = Color(0xFF64748B), fontSize = 12.sp)
                    }
                    if (root) Button(onClick = { registerMessage = ""; showRegisterSchool = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text("Register school")
                    }
                }
                Text("Select a school to manage staff invitations. Invitations use secure one-time tokens when email delivery is unavailable.", color = Color(0xFF64748B), fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                if (schoolLoading) CircularProgressIndicator(modifier = Modifier.padding(18.dp))
                if (schoolError.isNotBlank()) Text(schoolError, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
                if (!schoolLoading && schoolError.isBlank() && schools.isEmpty()) Text("No schools have been registered yet.", color = Color(0xFF64748B), modifier = Modifier.padding(12.dp))
                schools.forEach { school ->
                    Card(onClick = { selectedSchool = school; invitations = emptyList(); inviteMessage = ""; lastInviteToken = "" }, modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = if (selectedSchool?.id == school.id) Color(0xFFEAF1FF) else Color.White)) {
                        Column(Modifier.padding(15.dp)) {
                            Text(school.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${school.code} · ${school.type.replaceFirstChar { it.uppercase() }}", color = Blue, fontSize = 12.sp)
                            Text(listOf(school.district, school.status).filter { it.isNotBlank() }.joinToString(" · "), color = Color(0xFF64748B), fontSize = 12.sp)
                        }
                    }
                }
                selectedSchool?.let { school ->
                    LaunchedEffect(school.id, apiBase, sessionToken) {
                        inviteLoading = true
                        val result = withContext(Dispatchers.IO) { AdminApi.invitations(apiBase, sessionToken, school.id) }
                        invitations = result.value.orEmpty(); inviteMessage = result.error.orEmpty(); inviteLoading = false
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Invitations · ${school.name}", color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(value = inviteEmail, onValueChange = { inviteEmail = it }, label = { Text("Invitee email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = inviteRole, onValueChange = { inviteRole = it.trim().lowercase() }, label = { Text("Role (teacher, learner, content_editor, viewer, school_admin)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = inviteReason, onValueChange = { inviteReason = it }, label = { Text("Reason for invitation") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        inviteLoading = true; inviteMessage = ""; lastInviteToken = ""
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { AdminApi.createInvitation(apiBase, sessionToken, school.id, inviteEmail, inviteRole, inviteReason) }
                            inviteLoading = false
                            if (result.value != null) {
                                lastInviteToken = result.value.token.orEmpty()
                                inviteMessage = when (result.value.delivery) {
                                    "email_queued" -> "Invitation created and accepted by the email provider for delivery."
                                    "email_failed_manual_fallback" -> "Email delivery failed. Use the one-time token below through a trusted channel."
                                    else -> "Invitation created. Share the one-time token only with the intended recipient through a trusted channel."
                                }
                                val refreshed = withContext(Dispatchers.IO) { AdminApi.invitations(apiBase, sessionToken, school.id) }
                                invitations = refreshed.value.orEmpty()
                            } else inviteMessage = result.error ?: "Could not create invitation."
                        }
                    }, enabled = !inviteLoading && inviteEmail.contains("@") && inviteReason.length >= 3 && inviteRole in setOf("teacher", "learner", "content_editor", "viewer", "school_admin"), modifier = Modifier.fillMaxWidth()) {
                        if (inviteLoading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) else Text("Create invitation")
                    }
                    if (inviteMessage.isNotBlank()) Text(inviteMessage, color = if (inviteMessage.contains("created", ignoreCase = true)) Teal else MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    if (lastInviteToken.isNotBlank()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF7F5)), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("One-time invitation token", fontWeight = FontWeight.Bold, color = Ink)
                                Text(lastInviteToken, color = Ink, fontSize = 12.sp)
                                TextButton(onClick = { clipboard.setText(AnnotatedString(lastInviteToken)) }) { Text("Copy token") }
                            }
                        }
                    }
                    if (inviteLoading) CircularProgressIndicator(Modifier.padding(8.dp))
                    invitations.forEach { invitation ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(invitation.email, fontWeight = FontWeight.SemiBold, color = Ink)
                                Text("${invitation.role} · ${invitation.status} · expires ${invitation.expiresAt}", color = Color(0xFF64748B), fontSize = 11.sp)
                                if (invitation.status == "pending") TextButton(onClick = {
                                    inviteLoading = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { AdminApi.revokeInvitation(apiBase, sessionToken, school.id, invitation.id) }
                                        inviteMessage = result.error ?: "Invitation revoked."
                                        val refreshed = withContext(Dispatchers.IO) { AdminApi.invitations(apiBase, sessionToken, school.id) }
                                        invitations = refreshed.value.orEmpty(); inviteLoading = false
                                    }
                                }) { Text("Revoke invitation") }
                            }
                        }
                    }
                }
                if (showRegisterSchool) {
                    SchoolRegistrationDialog(
                        name = schoolName, onName = { schoolName = it },
                        code = schoolCode, onCode = { schoolCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' }.take(20) },
                        type = schoolType, onType = { schoolType = it },
                        district = schoolDistrict, onDistrict = { schoolDistrict = it },
                        subcounty = schoolSubcounty, onSubcounty = { schoolSubcounty = it },
                        address = schoolAddress, onAddress = { schoolAddress = it },
                        phone = schoolPhone, onPhone = { schoolPhone = it },
                        contactEmail = schoolContactEmail, onContactEmail = { schoolContactEmail = it },
                        loading = registerLoading, message = registerMessage,
                        onDismiss = { if (!registerLoading) showRegisterSchool = false },
                        onCreate = {
                            registerLoading = true; registerMessage = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    AdminApi.createSchool(apiBase, sessionToken, schoolName, schoolCode, schoolType,
                                        schoolDistrict, schoolSubcounty, schoolAddress, schoolPhone, schoolContactEmail)
                                }
                                registerLoading = false
                                if (result.value != null) {
                                    schools = listOf(result.value) + schools.filterNot { it.id == result.value.id }
                                    selectedSchool = null
                                    schoolName = ""; schoolCode = ""; schoolType = "primary"
                                    schoolDistrict = ""; schoolSubcounty = ""; schoolAddress = ""
                                    schoolPhone = ""; schoolContactEmail = ""
                                    showRegisterSchool = false
                                } else registerMessage = result.error ?: "School registration failed."
                            }
                        }
                    )
                }
            } else if (selected == "Administrators") {
                InfoCard("Administrator governance", "The server API supports Root Admin-only administrator grants and revocations. The management screen will be connected after the remaining API workflows and live database tests are complete.", Icons.Default.AdminPanelSettings)
            } else {
                InfoCard(selected, "This workspace is visible because your server-issued role permits access. Its management actions will appear as the corresponding server APIs are completed.", sections.firstOrNull { it.first == selected }?.second ?: Icons.Default.Apps)
            }
            Spacer(Modifier.height(10.dp))
            Text("Available workspaces", fontWeight = FontWeight.Bold, color = Ink)
            sections.forEach { (name, icon) ->
                NavigationRow(name, icon, selected == name) { onSelect(name) }
            }
        }
        Text("RVH EDU · ADMINISTRATION", modifier = Modifier.fillMaxWidth().background(Color.White).padding(14.dp), color = Color(0xFF64748B), fontSize = 11.sp)
    }
}

@Composable
private fun ActivityCard(event: PlatformActivityEvent) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(13.dp)) {
            Text(event.eventType.replace('.', ' ').replace('_', ' '), color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${event.actorName}${event.workspaceName?.let { " · $it" }.orEmpty()}", color = Color(0xFF475569), fontSize = 12.sp)
            Text(event.createdAt, color = Color(0xFF94A3B8), fontSize = 10.sp)
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier.padding(bottom = 10.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(15.dp)) {
            Icon(icon, contentDescription = null, tint = Teal, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, color = Navy, fontWeight = FontWeight.Bold, fontSize = 23.sp)
            Text(title, color = Color(0xFF64748B), fontSize = 12.sp)
        }
    }
}

@Composable
private fun SchoolRegistrationDialog(
    name: String, onName: (String) -> Unit, code: String, onCode: (String) -> Unit,
    type: String, onType: (String) -> Unit, district: String, onDistrict: (String) -> Unit,
    subcounty: String, onSubcounty: (String) -> Unit, address: String, onAddress: (String) -> Unit,
    phone: String, onPhone: (String) -> Unit, contactEmail: String, onContactEmail: (String) -> Unit,
    loading: Boolean, message: String, onDismiss: () -> Unit, onCreate: () -> Unit
) {
    val validCode = code.matches(Regex("^[A-Z0-9][A-Z0-9-]{2,19}$"))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register a school", color = Navy, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Create a school workspace in RVH Edu. You can invite its administrator after registration.", color = Color(0xFF64748B), fontSize = 12.sp)
                OutlinedTextField(name, onName, label = { Text("School name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(code, onCode, label = { Text("School code *") }, supportingText = { Text("3–20 letters, numbers or hyphens") }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = code.isNotBlank() && !validCode)
                Text("School type", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("primary", "secondary").forEach { option ->
                        FilterChip(selected = type == option, onClick = { onType(option) }, label = { Text(option.replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("mixed", "other").forEach { option ->
                        FilterChip(selected = type == option, onClick = { onType(option) }, label = { Text(option.replaceFirstChar { it.uppercase() }) })
                    }
                }
                OutlinedTextField(district, onDistrict, label = { Text("District") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subcounty, onSubcounty, label = { Text("Subcounty") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, onAddress, label = { Text("Address / location") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, onPhone, label = { Text("Phone (+256…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(contactEmail, onContactEmail, label = { Text("School contact email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = onCreate, enabled = !loading && name.trim().length >= 2 && validCode && (phone.isBlank() || phone.matches(Regex("^\\+[1-9]\\d{7,14}$"))) && (contactEmail.isBlank() || contactEmail.contains("@"))) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) else Text("Create school")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancel") } }
    )
}

@Composable
private fun InfoCard(title: String, body: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = Teal, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(13.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Text(body, color = Color(0xFF64748B), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun NavigationRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Icon(icon, contentDescription = null, tint = if (active) Blue else Color(0xFF64748B))
        Spacer(Modifier.width(12.dp))
        Text(label, modifier = Modifier.weight(1f), color = if (active) Blue else Ink)
        if (active) Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Blue)
    }
}

private object AdminApi {
    private fun request(base: String, path: String, method: String, token: String? = null, body: JSONObject? = null): JSONObject {
        val normalized = base.trim().trimEnd('/')
        require(normalized.startsWith("https://", true)) { "Use an HTTPS API address." }
        val connection = (URL(normalized + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (code !in 200..299) throw IllegalStateException(json.optString("error", "Server request failed ($code)."))
            return json
        } finally { connection.disconnect() }
    }

    fun login(base: String, email: String, password: String): ApiResult<Pair<AdminAccount, String>> = try {
        val body = JSONObject().put("email", email.trim()).put("password", password).put("deviceLabel", "RVH Admin Android")
        val json = request(base, "/api/v1/auth/login", "POST", body = body)
        val session = json.getJSONObject("session").getString("token")
        val account = loadAccount(json.getJSONObject("account"), request(base, "/api/v1/auth/me", "GET", session))
        if (account.roles.isEmpty()) throw IllegalStateException("This account has no active administrator permissions.")
        ApiResult(account to session)
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun me(base: String, token: String): ApiResult<AdminAccount> = try {
        val json = request(base, "/api/v1/auth/me", "GET", token)
        ApiResult(loadAccount(json.getJSONObject("account"), json))
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun logout(base: String, token: String) { runCatching { request(base, "/api/v1/auth/logout", "POST", token) } }

    fun schools(base: String, token: String): ApiResult<List<SchoolSummary>> = try {
        val json = request(base, "/api/v1/admin/schools", "GET", token)
        val array = json.optJSONArray("schools")
        val result = buildList {
            if (array != null) for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(SchoolSummary(item.getString("id"), item.getString("name"), item.optString("schoolCode"),
                    item.optString("schoolType"), item.optString("district"), item.optString("status")))
            }
        }
        ApiResult(result)
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun platformOverview(base: String, token: String): ApiResult<PlatformOverview> = try {
        val json = request(base, "/api/v1/admin/platform/overview", "GET", token)
        val m = json.getJSONObject("metrics")
        val metrics = PlatformMetrics(
            m.optInt("totalUsers"), m.optInt("activeUsers"), m.optInt("suspendedUsers"), m.optInt("activeUsers30d"),
            m.optInt("totalSchools"), m.optInt("activeSchools"), m.optInt("activeMemberships"),
            m.optInt("publishedResources"), m.optInt("activeSubscriptions"), m.optInt("auditEvents24h")
        )
        val events = buildList {
            val array = json.optJSONArray("activity")
            if (array != null) for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(PlatformActivityEvent(
                    item.getString("id"), item.getString("eventType"), item.optString("targetType").takeIf { it.isNotBlank() },
                    item.optString("actorName", "System"), item.optString("workspaceName").takeIf { it.isNotBlank() },
                    item.optString("createdAt")
                ))
            }
        }
        ApiResult(PlatformOverview(metrics, events))
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun createSchool(
        base: String, token: String, name: String, code: String, type: String,
        district: String, subcounty: String, address: String, phone: String, contactEmail: String
    ): ApiResult<SchoolSummary> = try {
        val body = JSONObject().put("name", name.trim()).put("schoolCode", code.trim().uppercase())
            .put("schoolType", type).put("countryCode", "UG")
        if (district.isNotBlank()) body.put("district", district.trim())
        if (subcounty.isNotBlank()) body.put("subcounty", subcounty.trim())
        if (address.isNotBlank()) body.put("address", address.trim())
        if (phone.isNotBlank()) body.put("phoneE164", phone.trim())
        if (contactEmail.isNotBlank()) body.put("contactEmail", contactEmail.trim())
        val item = request(base, "/api/v1/admin/schools", "POST", token, body).getJSONObject("school")
        ApiResult(SchoolSummary(item.getString("id"), item.getString("name"), item.getString("schoolCode"),
            item.getString("schoolType"), item.optString("district"), item.optString("status")))
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun invitations(base: String, token: String, schoolId: String): ApiResult<List<SchoolInvitation>> = try {
        val json = request(base, "/api/v1/admin/schools/$schoolId/invitations", "GET", token)
        val array = json.optJSONArray("invitations")
        val result = buildList {
            if (array != null) for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(SchoolInvitation(item.getString("id"), item.getString("email"), item.getString("role"), item.getString("status"), item.optString("expiresAt")))
            }
        }
        ApiResult(result)
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun createInvitation(base: String, token: String, schoolId: String, email: String, role: String, reason: String): ApiResult<InvitationCreation> = try {
        val body = JSONObject().put("email", email.trim()).put("role", role).put("reason", reason.trim())
        val invitation = request(base, "/api/v1/admin/schools/$schoolId/invitations", "POST", token, body).getJSONObject("invitation")
        ApiResult(InvitationCreation(if (invitation.has("inviteToken")) invitation.getString("inviteToken") else null,
            invitation.optString("delivery", "manual_secure_delivery_required")))
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    fun revokeInvitation(base: String, token: String, schoolId: String, invitationId: String): ApiResult<Boolean> = try {
        val body = JSONObject().put("reason", "Revoked by authorized school manager in RVH Admin")
        request(base, "/api/v1/admin/schools/$schoolId/invitations/$invitationId", "DELETE", token, body)
        ApiResult(true)
    } catch (e: Exception) { ApiResult(error = friendly(e)) }

    private fun loadAccount(account: JSONObject, response: JSONObject): AdminAccount {
        val rolesJson = response.optJSONArray("platformRoles")
        val roles = buildSet { if (rolesJson != null) for (i in 0 until rolesJson.length()) add(rolesJson.getString(i)) }
        return AdminAccount(account.getString("id"), account.optString("displayName", "Administrator"), account.optString("email", ""), roles)
    }
    private fun friendly(error: Exception): String = when (error.message) {
        "invalid_credentials" -> "Email or password is incorrect."
        "unauthorized" -> "Sign-in was not accepted. Check your credentials."
        "root_admin_required" -> "This action requires Root Admin permission."
        else -> error.message ?: "Unable to reach the RVH server."
    }
}

private object SessionVault {
    private const val PREFS = "rvh_admin_session"
    private const val KEY_ALIAS = "rvh_admin_session_key"
    private const val CIPHER = "AES/GCM/NoPadding"

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    fun save(activity: Activity, base: String, token: String) {
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val encrypted = cipher.doFinal("$base\n$token".toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
        activity.getSharedPreferences(PREFS, 0).edit().putString("session", encoded).apply()
    }

    fun read(activity: Activity): Pair<String, String>? = runCatching {
        val encoded = activity.getSharedPreferences(PREFS, 0).getString("session", null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = packed.copyOfRange(0, 12)
        val encrypted = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv)) }
        val parts = String(cipher.doFinal(encrypted), Charsets.UTF_8).split('\n', limit = 2)
        parts[0] to parts[1]
    }.getOrNull()

    fun clear(activity: Activity) { activity.getSharedPreferences(PREFS, 0).edit().clear().apply() }
}
