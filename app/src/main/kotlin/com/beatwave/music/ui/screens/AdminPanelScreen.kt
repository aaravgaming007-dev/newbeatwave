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
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (supabaseUrl, onSupabaseUrlChange) = rememberPreference(BeatWaveSupabaseUrlKey, "")
    val (supabaseAnonKey, onSupabaseAnonKeyChange) = rememberPreference(BeatWaveSupabaseAnonKeyKey, "")
    val (cloudSyncEnabled, onCloudSyncEnabledChange) = rememberPreference(BeatWaveCloudSyncEnabledKey, false)
    val (glassMode) = rememberEnumPreference(LiquidGlassPerformanceModeKey, GlassPerformanceMode.AUTO)

    var urlDraft by remember(supabaseUrl) { mutableStateOf(supabaseUrl) }
    var keyDraft by remember(supabaseAnonKey) { mutableStateOf(supabaseAnonKey) }
    var pingStatus by remember { mutableStateOf("Not tested") }
    var pingOk by remember { mutableStateOf<Boolean?>(null) }
    var pinging by remember { mutableStateOf(false) }

    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val hairline = AppTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val isLowRam = remember {
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice ?: false
    }

    SettingsPage(
        navController = navController,
        title = "Admin panel",
        pageColor = AppTheme.colorScheme.background,
        horizontalPadding = 16.dp,
    ) {
        // Backend connection block
        Text(
            text = "BeatWave backend",
            style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = AppTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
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
                Text("Supabase URL", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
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
                Text("Anon key", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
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
                            onSupabaseUrlChange(urlDraft.trim())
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
                            if (baseUrl.isBlank()) {
                                pingOk = false
                                pingStatus = "Enter a backend URL first"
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
                                            if (key.isNotBlank()) {
                                                setRequestProperty("apikey", key)
                                                setRequestProperty("Authorization", "Bearer $key")
                                            }
                                        }
                                        val code = conn.responseCode
                                        conn.disconnect()
                                        val ms = System.currentTimeMillis() - start
                                        code to ms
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
