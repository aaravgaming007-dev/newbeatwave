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
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Switch
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.ui.screens.settings.SettingsPage
import com.beatwave.music.utils.PlaybackLogManager
import com.beatwave.music.utils.rememberEnumPreference
import com.beatwave.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

// Peak-security gate: only a salted SHA-256 digest is stored — never the plaintext password.
private const val ADMIN_PASSWORD_SALT = "bw_admin_v1_salt:"
private const val ADMIN_PASSWORD_SHA256_HEX = "b66b06829c247b754b899e2d971659fd4a1d7d28ba639bf8213c96cf0c821abb"
private const val MAX_FAILED_ATTEMPTS = 5
private const val LOCKOUT_DURATION_MS = 30_000L

private fun verifyAdminPasscode(input: String): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest((ADMIN_PASSWORD_SALT + input).toByteArray(Charsets.UTF_8))
    val expected = ByteArray(ADMIN_PASSWORD_SHA256_HEX.length / 2) { i ->
        ADMIN_PASSWORD_SHA256_HEX.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
    return MessageDigest.isEqual(digest, expected)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val hairline = AppTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    // Session-only unlock: automatically re-locks whenever leaving the Admin Panel.
    var unlocked by remember { mutableStateOf(false) }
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
                    text = "Protected with salted SHA-256 verification and brute-force lockout.",
                    style = AppTheme.typography.bodySmall,
                    color = AppTheme.colorScheme.onSurfaceVariant,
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
                            val candidate = passwordInput
                            passwordInput = ""
                            if (verifyAdminPasscode(candidate)) {
                                failedAttempts = 0
                                authError = null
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
                modifier = Modifier.clickable { unlocked = false },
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
                                        val code = conn.responseCode
                                        conn.disconnect()
                                        code to (System.currentTimeMillis() - start)
                                    }
                                }
                                pinging = false
                                result.onSuccess { (code, ms) ->
                                    pingOk = code in 200..499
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

        IosSettingsGroup(
            title = "Actions",
            items = listOf(
                IosSettingsItem(
                    icon = painterResource(R.drawable.info),
                    title = { Text("Suggestions") },
                    onClick = { navController.navigate("settings/suggestions") },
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
