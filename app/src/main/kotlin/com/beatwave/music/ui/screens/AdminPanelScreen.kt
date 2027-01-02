/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens

import android.app.ActivityManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.beatwave.music.BuildConfig
import com.beatwave.music.R
import com.beatwave.music.constants.BeatWaveCloudSyncEnabledKey
import com.beatwave.music.constants.BeatWaveSupabaseAnonKeyKey
import com.beatwave.music.constants.BeatWaveSupabaseUrlKey
import com.beatwave.music.constants.LiquidGlassPerformanceModeKey
import com.beatwave.music.ui.component.GlassPerformanceMode
import com.beatwave.music.ui.component.IosSettingsGroup
import com.beatwave.music.ui.component.IosSettingsItem
import com.beatwave.music.ui.component.isGlassSupported
import com.beatwave.music.ui.ios.compat.AlertDialog
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Switch
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.ui.ios.compat.TextButton
import com.beatwave.music.ui.screens.settings.SettingsPage
import com.beatwave.music.utils.PlaybackLogManager
import com.beatwave.music.utils.rememberEnumPreference
import com.beatwave.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Peak-security gate: only a build-time salted SHA-256 digest from BuildConfig is used — never plaintext.
private const val ADMIN_PASSWORD_SALT = "bw_admin_v1_salt:"
private const val MAX_FAILED_ATTEMPTS = 5
private const val LOCKOUT_DURATION_MS = 30_000L

private val CategoryFilters = listOf("All", "Feature", "Bug", "Design", "Other")
private val StatusFilters = listOf("All", "Open", "Reviewed", "Resolved")
private val StatusValues = listOf("open", "reviewed", "resolved")

private val SubmissionTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm")
    .withZone(ZoneId.systemDefault())

private data class AdminSubmission(
    val id: String,
    val category: String,
    val title: String,
    val details: String,
    val contact: String?,
    val appVersion: String?,
    val status: String,
    val createdAt: String,
)

private fun verifyAdminPasscode(input: String): Boolean {
    val expectedHex = BuildConfig.ADMIN_PASSWORD_HASH.trim().lowercase()
    if (input.isBlank() || expectedHex.isEmpty() || expectedHex.length % 2 != 0) return false
    val expected = runCatching {
        ByteArray(expectedHex.length / 2) { i ->
            expectedHex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull() ?: return false
    val digest = MessageDigest.getInstance("SHA-256")
        .digest((ADMIN_PASSWORD_SALT + input).toByteArray(Charsets.UTF_8))
    return MessageDigest.isEqual(digest, expected)
}

private fun JSONObject.optNullableString(key: String): String? =
    if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }

private fun extractRpcError(rawBody: String): String? {
    val trimmed = rawBody.trim()
    if (trimmed.isEmpty()) return null
    val parsed = runCatching {
        val json = JSONObject(trimmed)
        listOf("message", "error_description", "error", "details")
            .firstNotNullOfOrNull { key -> json.optNullableString(key) }
    }.getOrNull()
    return (parsed ?: trimmed).take(140)
}

private fun formatIsoTimestamp(iso: String): String =
    runCatching { SubmissionTimeFormatter.format(Instant.parse(iso)) }
        .getOrElse { iso.take(19).replace('T', ' ') }

private suspend fun postSupabaseRpc(
    baseUrl: String,
    apiKey: String,
    rpcName: String,
    payload: JSONObject,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL("$baseUrl/rest/v1/rpc/$rpcName").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 8000
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = extractRpcError(body)
                throw IllegalStateException(if (detail != null) "HTTP $code: $detail" else "HTTP $code")
            }
            body
        } finally {
            conn.disconnect()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val hairline = AppTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val hintColor = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val isAdminConfigured = BuildConfig.ADMIN_PASSWORD_HASH.isNotBlank()

    // Session-only unlock: automatically re-locks whenever leaving the Admin Panel.
    var unlocked by remember { mutableStateOf(false) }
    var sessionPasscode by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutUntilMs by remember { mutableLongStateOf(0L) }
    var remainingLockSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockoutUntilMs) {
        while (lockoutUntilMs > System.currentTimeMillis()) {
            remainingLockSeconds = ((lockoutUntilMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(1)
            delay(500L)
        }
        remainingLockSeconds = 0
    }

    if (!unlocked) {
        SettingsPage(
            navController = navController,
            title = "Admin panel",
            pageColor = AppTheme.colorScheme.background,
            horizontalPadding = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Authentication required",
                    style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isAdminConfigured) {
                        "Protected with salted SHA-256 verification and brute-force lockout."
                    } else {
                        "Admin password is not configured in this build. Set ADMIN_PASSWORD in .env and rebuild."
                    },
                    style = AppTheme.typography.bodySmall,
                    color = if (isAdminConfigured) AppTheme.colorScheme.onSurfaceVariant else Color(0xFFFF9F0A),
                )
                BasicTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it; authError = null },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(
                        color = AppTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (passwordInput.isEmpty()) {
                                Text(
                                    text = "Enter admin password",
                                    style = TextStyle(
                                        color = hintColor,
                                        fontSize = 15.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.background)
                        .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                authError?.let { msg ->
                    Text(msg, style = AppTheme.typography.bodySmall, color = Color(0xFFFF453A))
                }
                if (remainingLockSeconds > 0) {
                    Text(
                        text = "Locked for ${remainingLockSeconds}s due to failed attempts",
                        style = AppTheme.typography.bodySmall,
                        color = Color(0xFFFF9F0A),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (remainingLockSeconds > 0) AppTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            else AppTheme.colorScheme.onSurface
                        )
                        .clickable(enabled = remainingLockSeconds == 0) {
                            if (!isAdminConfigured) {
                                passwordInput = ""
                                authError = "Admin password is not configured in this build"
                                return@clickable
                            }
                            val candidate = passwordInput
                            passwordInput = ""
                            if (verifyAdminPasscode(candidate)) {
                                failedAttempts = 0
                                authError = null
                                sessionPasscode = candidate
                                unlocked = true
                            } else {
                                failedAttempts++
                                if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                                    lockoutUntilMs = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                                    failedAttempts = 0
                                    authError = "Too many failed attempts"
                                } else {
                                    val left = MAX_FAILED_ATTEMPTS - failedAttempts
                                    authError = "Invalid password ($left attempt${if (left == 1) "" else "s"} left)"
                                }
                            }
                        },
                ) {
                    Text(
                        text = if (remainingLockSeconds > 0) "Locked (${remainingLockSeconds}s)" else "Unlock",
                        style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = AppTheme.colorScheme.surface,
                    )
                }
            }
        }
        return
    }

    val (supabaseUrl, onSupabaseUrlChange) = rememberPreference(BeatWaveSupabaseUrlKey, BuildConfig.SUPABASE_URL)
    val (supabaseAnonKey, onSupabaseAnonKeyChange) = rememberPreference(BeatWaveSupabaseAnonKeyKey, BuildConfig.SUPABASE_PUBLISHABLE_KEY)
    val (cloudSyncEnabled, onCloudSyncEnabledChange) = rememberPreference(BeatWaveCloudSyncEnabledKey, false)
    val (glassMode) = rememberEnumPreference(LiquidGlassPerformanceModeKey, GlassPerformanceMode.AUTO)

    var urlDraft by remember(supabaseUrl) { mutableStateOf(supabaseUrl.ifBlank { BuildConfig.SUPABASE_URL }) }
    var keyDraft by remember(supabaseAnonKey) { mutableStateOf(supabaseAnonKey.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }) }
    var pingStatus by remember { mutableStateOf("Not tested") }
    var pingOk by remember { mutableStateOf<Boolean?>(null) }
    var pinging by remember { mutableStateOf(false) }

    val activeBaseUrl = urlDraft.trim().trimEnd('/')
    val activeKey = keyDraft.trim()

    // Suggestions & Bug Reports admin state
    var categoryFilter by remember { mutableStateOf("All") }
    var statusFilter by remember { mutableStateOf("All") }
    var submissions by remember { mutableStateOf<List<AdminSubmission>>(emptyList()) }
    var loadingSubmissions by remember { mutableStateOf(false) }
    var submissionsError by remember { mutableStateOf<String?>(null) }
    var busySubmissionId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<AdminSubmission?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var latestLoadRequestId by remember { mutableIntStateOf(0) }

    fun loadSubmissions() {
        val requestId = ++latestLoadRequestId
        val baseUrl = activeBaseUrl
        val apiKey = activeKey
        if (!baseUrl.startsWith("https://") || apiKey.isBlank()) {
            loadingSubmissions = false
            submissions = emptyList()
            submissionsError = "Configure Supabase URL and publishable key above to view submissions."
            return
        }
        if (sessionPasscode.isBlank()) {
            loadingSubmissions = false
            submissionsError = "Session locked. Re-unlock to load submissions."
            return
        }
        loadingSubmissions = true
        submissionsError = null
        scope.launch {
            val payload = JSONObject().apply {
                put("p_passcode", sessionPasscode)
                put("p_category", if (categoryFilter == "All") JSONObject.NULL else categoryFilter)
                put("p_status", if (statusFilter == "All") JSONObject.NULL else statusFilter.lowercase())
            }
            val result = postSupabaseRpc(baseUrl, apiKey, "admin_list_suggestions", payload)
            if (requestId != latestLoadRequestId) return@launch
            loadingSubmissions = false
            result.onSuccess { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { i ->
                        val obj = arr.getJSONObject(i)
                        AdminSubmission(
                            id = obj.optString("id"),
                            category = obj.optString("category", "Other"),
                            title = obj.optString("title", ""),
                            details = obj.optString("details", ""),
                            contact = obj.optNullableString("contact"),
                            appVersion = obj.optNullableString("app_version"),
                            status = obj.optString("status", "open").lowercase(),
                            createdAt = obj.optString("created_at", ""),
                        )
                    }
                }.onSuccess { list ->
                    submissions = list
                    submissionsError = null
                }.onFailure { err ->
                    submissionsError = "Invalid server response: ${err.message?.take(80) ?: "parse error"}"
                }
            }.onFailure { err ->
                submissionsError = err.message ?: "Failed to load submissions"
            }
        }
    }

    LaunchedEffect(unlocked, categoryFilter, statusFilter, refreshNonce) {
        if (unlocked) {
            loadSubmissions()
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete submission?") },
            text = {
                Text("Remove \"${item.title}\" permanently? This cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        busySubmissionId = item.id
                        scope.launch {
                            val payload = JSONObject().apply {
                                put("p_passcode", sessionPasscode)
                                put("p_id", item.id)
                            }
                            val result = postSupabaseRpc(activeBaseUrl, activeKey, "admin_delete_suggestion", payload)
                            busySubmissionId = null
                            result.onSuccess { raw ->
                                val deleted = raw.trim().equals("true", ignoreCase = true)
                                submissions = submissions.filterNot { it.id == item.id }
                                Toast.makeText(
                                    context,
                                    if (deleted) "Submission deleted" else "Submission was already deleted or not found",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Delete failed: ${err.message?.take(80) ?: "unknown error"}",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                ) {
                    Text("Delete", color = Color(0xFFFF453A))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    val isLowRam = remember {
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice ?: false
    }

    SettingsPage(
        navController = navController,
        title = "Admin panel",
        pageColor = AppTheme.colorScheme.background,
        horizontalPadding = 16.dp,
    ) {
        // Backend connection block (publishable key only — never store secret service-role keys in APK)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "BeatWave backend",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Lock",
                style = AppTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.primary,
                modifier = Modifier.clickable {
                    latestLoadRequestId++
                    loadingSubmissions = false
                    busySubmissionId = null
                    pendingDelete = null
                    sessionPasscode = ""
                    submissions = emptyList()
                    submissionsError = null
                    unlocked = false
                },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (pingOk) {
                                    true -> Color(0xFF34C759)
                                    false -> Color(0xFFFF453A)
                                    null -> AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                    )
                    Text(
                        text = pingStatus,
                        style = AppTheme.typography.bodySmall,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (cloudSyncEnabled) "Sync on" else "Sync off",
                    style = AppTheme.typography.labelMedium,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Supabase URL (HTTPS only)", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = AppTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (urlDraft.isEmpty()) {
                                Text(
                                    text = "https://your-project.supabase.co",
                                    style = TextStyle(
                                        color = hintColor,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.background)
                        .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Publishable key (public client key)", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(
                        color = AppTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (keyDraft.isEmpty()) {
                                Text(
                                    text = "Paste Supabase anon / publishable key",
                                    style = TextStyle(
                                        color = hintColor,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.background)
                        .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.onSurface)
                        .clickable {
                            val cleanUrl = urlDraft.trim().trimEnd('/')
                            if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
                                Toast.makeText(context, "HTTPS URL required", Toast.LENGTH_SHORT).show()
                                return@clickable
                            }
                            onSupabaseUrlChange(cleanUrl)
                            onSupabaseAnonKeyChange(keyDraft.trim())
                            Toast.makeText(context, "Backend config saved", Toast.LENGTH_SHORT).show()
                            refreshNonce++
                        },
                ) {
                    Text(
                        text = "Save",
                        style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = AppTheme.colorScheme.surface,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.background)
                        .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                        .clickable(enabled = !pinging) {
                            val baseUrl = urlDraft.trim().trimEnd('/')
                            val key = keyDraft.trim()
                            if (!baseUrl.startsWith("https://")) {
                                pingOk = false
                                pingStatus = "Enter a valid https:// URL"
                                return@clickable
                            }
                            pinging = true
                            pingStatus = "Checking..."
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val start = System.currentTimeMillis()
                                        val conn = (URL("$baseUrl/rest/v1/").openConnection() as HttpURLConnection).apply {
                                            requestMethod = "GET"
                                            connectTimeout = 6000
                                            readTimeout = 6000
                                            useCaches = false
                                            if (key.isNotBlank()) {
                                                setRequestProperty("apikey", key)
                                                setRequestProperty("Authorization", "Bearer $key")
                                            }
                                        }
                                        try {
                                            val code = conn.responseCode
                                            code to (System.currentTimeMillis() - start)
                                        } finally {
                                            conn.disconnect()
                                        }
                                    }
                                }
                                pinging = false
                                result.onSuccess { (code, ms) ->
                                    pingOk = code in 200..299
                                    pingStatus = "HTTP $code • ${ms} ms"
                                }.onFailure { err ->
                                    pingOk = false
                                    pingStatus = err.message?.take(48) ?: "Connection failed"
                                }
                            }
                        },
                ) {
                    Text(
                        text = if (pinging) "Testing..." else "Test connection",
                        style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = AppTheme.colorScheme.onSurface,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Text("Enable cloud sync", style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurface)
                Switch(checked = cloudSyncEnabled, onCheckedChange = onCloudSyncEnabledChange)
            }
        }

        Spacer(Modifier.height(24.dp))

        // Suggestions & Bug Reports triage section
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Suggestions & Bug Reports",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (loadingSubmissions) "Loading..." else "Refresh",
                style = AppTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (loadingSubmissions) AppTheme.colorScheme.onSurfaceVariant else AppTheme.colorScheme.primary,
                modifier = Modifier.clickable(enabled = !loadingSubmissions) { refreshNonce++ },
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryFilters.forEach { cat ->
                    FilterChipButton(
                        label = cat,
                        selected = categoryFilter == cat,
                        hairline = hairline,
                        onClick = { categoryFilter = cat },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusFilters.forEach { st ->
                    FilterChipButton(
                        label = st,
                        selected = statusFilter == st,
                        hairline = hairline,
                        onClick = { statusFilter = st },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            submissionsError != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                ) {
                    Text(
                        text = submissionsError.orEmpty(),
                        style = AppTheme.typography.bodySmall,
                        color = Color(0xFFFF453A),
                    )
                }
            }
            loadingSubmissions && submissions.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Loading submissions...",
                        style = AppTheme.typography.bodySmall,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            submissions.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No submissions match the current filters.",
                        style = AppTheme.typography.bodySmall,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    submissions.forEach { item ->
                        val isBusy = busySubmissionId == item.id
                        SubmissionCard(
                            item = item,
                            cardBg = cardBg,
                            hairline = hairline,
                            busy = isBusy,
                            onStatusChange = { newStatus ->
                                if (newStatus == item.status || isBusy) return@SubmissionCard
                                busySubmissionId = item.id
                                scope.launch {
                                    val payload = JSONObject().apply {
                                        put("p_passcode", sessionPasscode)
                                        put("p_id", item.id)
                                        put("p_status", newStatus)
                                    }
                                    val result = postSupabaseRpc(activeBaseUrl, activeKey, "admin_update_suggestion_status", payload)
                                    busySubmissionId = null
                                    result.onSuccess { raw ->
                                        val updated = raw.trim().equals("true", ignoreCase = true)
                                        if (!updated) {
                                            submissions = submissions.filterNot { it.id == item.id }
                                            Toast.makeText(
                                                context,
                                                "Submission no longer exists",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            return@onSuccess
                                        }
                                        submissions = submissions.map {
                                            if (it.id == item.id) it.copy(status = newStatus) else it
                                        }
                                        if (statusFilter != "All" && statusFilter.lowercase() != newStatus) {
                                            submissions = submissions.filterNot { it.id == item.id }
                                        }
                                        Toast.makeText(
                                            context,
                                            "Marked as ${newStatus.replaceFirstChar { it.uppercase() }}",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            "Status update failed: ${err.message?.take(80) ?: "unknown error"}",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                            },
                            onDeleteClick = { pendingDelete = item },
                            onSaveNote = { noteText ->
                                busySubmissionId = item.id
                                scope.launch {
                                    val payload = JSONObject().apply {
                                        put("p_passcode", sessionPasscode)
                                        put("p_id", item.id)
                                        put("p_note", noteText.trim())
                                    }
                                    val result = postSupabaseRpc(activeBaseUrl, activeKey, "admin_set_suggestion_note", payload)
                                    busySubmissionId = null
                                    result.onSuccess {
                                        Toast.makeText(
                                            context,
                                            if (noteText.isBlank()) "Reply note cleared" else "Reply note saved!",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            "Note save failed: ${err.message?.take(80) ?: "unknown error"}",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Diagnostics table
        Text(
            text = "Diagnostics",
            style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = AppTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.75.dp, hairline, RoundedCornerShape(14.dp)),
        ) {
            val rows = listOf(
                "Version" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "Package" to context.packageName,
                "Android API" to "${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})",
                "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "ABI" to Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
                "RAM tier" to if (isLowRam) "Low RAM" else "Standard",
                "Glass live blur" to if (isGlassSupported()) "Supported" else "Lite fallback",
                "Glass mode" to glassMode.name.lowercase().replaceFirstChar { it.uppercase() },
            )
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(0.75.dp).background(hairline))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        value,
                        style = AppTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = AppTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Post public announcement to Supabase `public.announcements`
        var annTag by remember { mutableStateOf("Update") }
        var annTitle by remember { mutableStateOf("") }
        var annBody by remember { mutableStateOf("") }
        var annPinned by remember { mutableStateOf(true) }
        var annPosting by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Post Announcement",
                    style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.onSurface,
                )
                Text(
                    "View feed",
                    style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.primary,
                    modifier = Modifier.clickable { navController.navigate("settings/announcements") },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Update", "Feature", "Fix", "Notice").forEach { tag ->
                    FilterChipButton(
                        label = tag,
                        selected = annTag == tag,
                        hairline = hairline,
                        onClick = { annTag = tag },
                    )
                }
            }
            FilterChipButton(
                label = if (annPinned) "Pinned to Home banner" else "Pin to Home banner",
                selected = annPinned,
                hairline = hairline,
                onClick = { annPinned = !annPinned },
            )
            androidx.compose.foundation.text.BasicTextField(
                value = annTitle,
                onValueChange = { annTitle = it.take(120) },
                singleLine = true,
                textStyle = AppTheme.typography.bodyMedium.copy(color = AppTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(AppTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colorScheme.background)
                    .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (annTitle.isEmpty()) {
                        Text("Announcement title", style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                },
            )
            androidx.compose.foundation.text.BasicTextField(
                value = annBody,
                onValueChange = { annBody = it.take(2000) },
                minLines = 3,
                textStyle = AppTheme.typography.bodyMedium.copy(color = AppTheme.colorScheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(AppTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colorScheme.background)
                    .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (annBody.isEmpty()) {
                        Text("Write what's new for users…", style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                },
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colorScheme.onSurface)
                    .clickable(enabled = !annPosting && annTitle.isNotBlank() && annBody.isNotBlank()) {
                        val activeUrl = urlDraft.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
                        val activeKey = keyDraft.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()
                        if (!activeUrl.startsWith("https://") || activeKey.isBlank()) {
                            Toast.makeText(context, "Supabase URL/key not configured", Toast.LENGTH_SHORT).show()
                            return@clickable
                        }
                        annPosting = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val payload = JSONObject().apply {
                                        put("p_passcode", sessionPasscode)
                                        put("p_title", annTitle.trim())
                                        put("p_body", annBody.trim())
                                        put("p_tag", annTag)
                                        put("p_pinned", annPinned)
                                    }.toString()
                                    val conn = (URL("$activeUrl/rest/v1/rpc/admin_create_announcement").openConnection() as HttpURLConnection).apply {
                                        requestMethod = "POST"
                                        connectTimeout = 8000
                                        readTimeout = 8000
                                        doOutput = true
                                        useCaches = false
                                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                                        setRequestProperty("apikey", activeKey)
                                        setRequestProperty("Authorization", "Bearer $activeKey")
                                    }
                                    try {
                                        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                                        val code = conn.responseCode
                                        if (code !in 200..299) {
                                            val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                            throw IllegalStateException("HTTP $code: ${err.take(80)}")
                                        }
                                    } finally {
                                        conn.disconnect()
                                    }
                                }
                            }
                            annPosting = false
                            result.onSuccess {
                                annTitle = ""
                                annBody = ""
                                Toast.makeText(context, "Announcement published!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Failed to publish", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
            ) {
                Text(
                    if (annPosting) "Publishing…" else "Publish announcement",
                    style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.surface,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Manage posted announcements (pin/unpin + delete)
        AdminAnnouncementsManagerCard(
            baseUrl = urlDraft.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/'),
            anonKey = keyDraft.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim(),
            sessionPasscode = sessionPasscode,
            cardBg = cardBg,
            hairline = hairline,
        )

        Spacer(Modifier.height(24.dp))

        // Live Maintenance / Outage Notice Toggle
        AdminMaintenanceNoticeCard(
            baseUrl = urlDraft.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/'),
            anonKey = keyDraft.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim(),
            sessionPasscode = sessionPasscode,
            cardBg = cardBg,
            hairline = hairline,
        )

        Spacer(Modifier.height(24.dp))

        // Confirm resetting all feature voting counts to 0
        var showResetVotesDialog by remember { mutableStateOf(false) }
        var resettingVotes by remember { mutableStateOf(false) }
        if (showResetVotesDialog) {
            AlertDialog(
                onDismissRequest = { showResetVotesDialog = false },
                title = { Text("Reset all votes?") },
                text = { Text("This sets every suggestion's upvote count on the public voting board back to 0.") },
                confirmButton = {
                    TextButton(
                        enabled = !resettingVotes,
                        onClick = {
                            val activeUrl = urlDraft.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
                            val activeKey = keyDraft.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()
                            if (!activeUrl.startsWith("https://") || activeKey.isBlank()) {
                                Toast.makeText(context, "Supabase URL/key not configured", Toast.LENGTH_SHORT).show()
                                showResetVotesDialog = false
                                return@TextButton
                            }
                            resettingVotes = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val payload = JSONObject().put("p_passcode", sessionPasscode).toString()
                                        val conn = (URL("$activeUrl/rest/v1/rpc/admin_reset_suggestion_votes").openConnection() as HttpURLConnection).apply {
                                            requestMethod = "POST"
                                            connectTimeout = 8000
                                            readTimeout = 8000
                                            doOutput = true
                                            useCaches = false
                                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                                            setRequestProperty("apikey", activeKey)
                                            setRequestProperty("Authorization", "Bearer $activeKey")
                                        }
                                        try {
                                            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                                            val code = conn.responseCode
                                            if (code !in 200..299) {
                                                val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                                throw IllegalStateException("HTTP $code: ${err.take(80)}")
                                            }
                                            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
                                        } finally {
                                            conn.disconnect()
                                        }
                                    }
                                }
                                resettingVotes = false
                                showResetVotesDialog = false
                                result.onSuccess { count ->
                                    Toast.makeText(context, "Reset votes ($count updated)", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Reset failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) { Text(if (resettingVotes) "Resetting…" else "Reset") }
                },
                dismissButton = {
                    TextButton(onClick = { showResetVotesDialog = false }) { Text("Cancel") }
                },
            )
        }

        IosSettingsGroup(
            title = "Actions",
            items = listOf(
                IosSettingsItem(
                    icon = painterResource(R.drawable.info),
                    title = { Text("Feedback & Suggestions") },
                    onClick = { navController.navigate("settings/suggestions") },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.restore),
                    title = { Text("Reset all feature votes") },
                    onClick = { showResetVotesDialog = true },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.history),
                    title = { Text("Open BeatWave Wrapped") },
                    onClick = { navController.navigate("wrapped") },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.restore),
                    title = { Text("Sync & Backup") },
                    onClick = { navController.navigate("settings/backup_restore") },
                ),
                IosSettingsItem(
                    icon = painterResource(R.drawable.bug_report),
                    title = { Text("Clear playback logs") },
                    onClick = {
                        PlaybackLogManager.clearLogs()
                        Toast.makeText(context, "Playback logs cleared", Toast.LENGTH_SHORT).show()
                    },
                ),
            ),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    hairline: Color,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) AppTheme.colorScheme.onSurface else AppTheme.colorScheme.background)
            .border(0.75.dp, hairline, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = label,
            style = AppTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) AppTheme.colorScheme.surface else AppTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SubmissionCard(
    item: AdminSubmission,
    cardBg: Color,
    hairline: Color,
    busy: Boolean,
    onStatusChange: (String) -> Unit,
    onDeleteClick: () -> Unit,
    onSaveNote: (String) -> Unit,
) {
    val statusColor = when (item.status) {
        "resolved" -> Color(0xFF34C759)
        "reviewed" -> Color(0xFFFF9F0A)
        else -> Color(0xFF0A84FF)
    }
    val categoryColor = when (item.category.lowercase()) {
        "bug" -> Color(0xFFFF453A)
        "feature" -> Color(0xFF30D158)
        "design" -> Color(0xFFBF5AF2)
        else -> AppTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgePill(text = item.category, color = categoryColor)
                BadgePill(
                    text = item.status.replaceFirstChar { it.uppercase() },
                    color = statusColor,
                )
            }
            Text(
                text = "Delete",
                style = AppTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (busy) AppTheme.colorScheme.onSurfaceVariant else Color(0xFFFF453A),
                modifier = Modifier.clickable(enabled = !busy, onClick = onDeleteClick),
            )
        }

        Text(
            text = item.title,
            style = AppTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = AppTheme.colorScheme.onSurface,
        )

        Text(
            text = item.details,
            style = AppTheme.typography.bodySmall,
            color = AppTheme.colorScheme.onSurfaceVariant,
        )

        if (!item.contact.isNullOrBlank()) {
            Text(
                text = "Contact: ${item.contact}",
                style = AppTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
        }

        val metaParts = buildList {
            if (!item.appVersion.isNullOrBlank()) add("v${item.appVersion}")
            if (item.createdAt.isNotBlank()) add(formatIsoTimestamp(item.createdAt))
        }
        if (metaParts.isNotEmpty()) {
            Text(
                text = metaParts.joinToString(" • "),
                style = AppTheme.typography.labelSmall,
                color = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusValues.forEach { st ->
                val selected = item.status == st
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) statusColor.copy(alpha = 0.2f)
                            else AppTheme.colorScheme.background
                        )
                        .border(
                            0.75.dp,
                            if (selected) statusColor.copy(alpha = 0.6f) else hairline,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable(enabled = !busy && !selected) { onStatusChange(st) },
                ) {
                    Text(
                        text = st.replaceFirstChar { it.uppercase() },
                        style = AppTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) statusColor else AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        var noteDraft by remember(item.id) { mutableStateOf("") }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it.take(240) },
                singleLine = true,
                textStyle = AppTheme.typography.bodySmall.copy(color = AppTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppTheme.colorScheme.background)
                    .border(0.75.dp, hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                decorationBox = { inner ->
                    if (noteDraft.isEmpty()) {
                        Text(
                            "Public reply note (shown on voting board)",
                            style = AppTheme.typography.labelSmall,
                            color = AppTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    inner()
                },
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppTheme.colorScheme.onSurface)
                    .clickable(enabled = !busy) { onSaveNote(noteDraft) }
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    "Reply",
                    style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.surface,
                )
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}

private data class ManagedAnnouncement(
    val id: Long,
    val title: String,
    val tag: String,
    val pinned: Boolean,
)

@Composable
private fun AdminAnnouncementsManagerCard(
    baseUrl: String,
    anonKey: String,
    sessionPasscode: String,
    cardBg: Color,
    hairline: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ManagedAnnouncement>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    fun loadList() {
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return
        loading = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL("$baseUrl/rest/v1/announcements?select=id,title,tag,pinned&order=created_at.desc&limit=25")
                        .openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        useCaches = false
                        setRequestProperty("apikey", anonKey)
                        setRequestProperty("Authorization", "Bearer $anonKey")
                    }
                    try {
                        if (conn.responseCode !in 200..299) return@runCatching emptyList()
                        val arr = JSONArray(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                        buildList {
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                add(
                                    ManagedAnnouncement(
                                        id = o.optLong("id"),
                                        title = o.optString("title"),
                                        tag = o.optString("tag", "Update"),
                                        pinned = o.optBoolean("pinned", false),
                                    )
                                )
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrDefault(emptyList())
            }
            loading = false
            items = loaded
        }
    }

    LaunchedEffect(baseUrl, anonKey) { loadList() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Manage Announcements",
                style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.onSurface,
            )
            Text(
                if (loading) "Loading…" else "Refresh",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.primary,
                modifier = Modifier.clickable(enabled = !loading) { loadList() },
            )
        }
        if (items.isEmpty() && !loading) {
            Text("No posted announcements yet.", style = AppTheme.typography.bodySmall, color = AppTheme.colorScheme.onSurfaceVariant)
        }
        items.forEach { ann ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colorScheme.background)
                    .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${ann.tag}${if (ann.pinned) " · Pinned" else ""}",
                        style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (ann.pinned) AppTheme.colorScheme.primary else AppTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        ann.title,
                        style = AppTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = AppTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                Text(
                    if (ann.pinned) "Unpin" else "Pin",
                    style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val payload = JSONObject().apply {
                                put("p_passcode", sessionPasscode)
                                put("p_id", ann.id)
                                put("p_pinned", !ann.pinned)
                            }
                            postSupabaseRpc(baseUrl, anonKey, "admin_set_announcement_pinned", payload)
                                .onSuccess {
                                    items = items.map { if (it.id == ann.id) it.copy(pinned = !ann.pinned) else it }
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Pin update failed", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                )
                Text(
                    "Delete",
                    style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.error,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val payload = JSONObject().apply {
                                put("p_passcode", sessionPasscode)
                                put("p_id", ann.id)
                            }
                            postSupabaseRpc(baseUrl, anonKey, "admin_delete_announcement", payload)
                                .onSuccess {
                                    items = items.filterNot { it.id == ann.id }
                                    Toast.makeText(context, "Announcement deleted", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AdminMaintenanceNoticeCard(
    baseUrl: String,
    anonKey: String,
    sessionPasscode: String,
    cardBg: Color,
    hairline: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(baseUrl, anonKey) {
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("$baseUrl/rest/v1/site_status?key=eq.maintenance&select=enabled,message&limit=1")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    useCaches = false
                    setRequestProperty("apikey", anonKey)
                    setRequestProperty("Authorization", "Bearer $anonKey")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val arr = JSONArray(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    if (arr.length() == 0) return@runCatching null
                    val o = arr.getJSONObject(0)
                    o.optBoolean("enabled", false) to o.optString("message")
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            enabled = loaded.first
            message = loaded.second
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Maintenance / Outage Notice",
                style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.onSurface,
            )
            FilterChipButton(
                label = if (enabled) "LIVE" else "Off",
                selected = enabled,
                hairline = hairline,
                onClick = { enabled = !enabled },
            )
        }
        BasicTextField(
            value = message,
            onValueChange = { message = it.take(240) },
            singleLine = true,
            textStyle = AppTheme.typography.bodySmall.copy(color = AppTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(AppTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AppTheme.colorScheme.background)
                .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            decorationBox = { inner ->
                if (message.isEmpty()) {
                    Text(
                        "e.g. YouTube streams may be slow right now…",
                        style = AppTheme.typography.bodySmall,
                        color = AppTheme.colorScheme.onSurfaceVariant,
                    )
                }
                inner()
            },
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AppTheme.colorScheme.onSurface)
                .clickable(enabled = !saving) {
                    saving = true
                    scope.launch {
                        val payload = JSONObject().apply {
                            put("p_passcode", sessionPasscode)
                            put("p_enabled", enabled)
                            put("p_message", message.trim())
                        }
                        postSupabaseRpc(baseUrl, anonKey, "admin_set_maintenance_notice", payload)
                            .onSuccess {
                                Toast.makeText(
                                    context,
                                    if (enabled) "Maintenance notice is LIVE" else "Maintenance notice turned off",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            .onFailure { err ->
                                Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                            }
                        saving = false
                    }
                },
        ) {
            Text(
                if (saving) "Saving…" else "Save status",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.surface,
            )
        }
    }
}
