/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.beatwave.music.BuildConfig
import com.beatwave.music.constants.BeatWaveSupabaseAnonKeyKey
import com.beatwave.music.constants.BeatWaveSupabaseUrlKey
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class PublicAnnouncement(
    val id: Long,
    val title: String,
    val body: String,
    val tag: String,
    val createdAt: String,
)

/**
 * Public Changelog / Announcements feed backed by Supabase `public.announcements`.
 */
@Composable
fun AnnouncementsScreen(navController: NavController) {
    val (storedUrl) = rememberPreference(BeatWaveSupabaseUrlKey, "")
    val (storedKey) = rememberPreference(BeatWaveSupabaseAnonKeyKey, "")
    val backendUrl = storedUrl.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
    val backendKey = storedKey.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()

    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val hairline = AppTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<PublicAnnouncement>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun load() {
        if (!backendUrl.startsWith("https://") || backendKey.isBlank()) {
            errorText = "Announcements are not configured yet."
            return
        }
        loading = true
        errorText = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL("$backendUrl/rest/v1/announcements?select=id,title,body,tag,created_at&order=created_at.desc&limit=50")
                        .openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        useCaches = false
                        setRequestProperty("apikey", backendKey)
                        setRequestProperty("Authorization", "Bearer $backendKey")
                    }
                    try {
                        val code = conn.responseCode
                        val body = if (code in 200..299) {
                            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        } else {
                            throw IllegalStateException("HTTP $code")
                        }
                        val arr = JSONArray(body)
                        buildList {
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                add(
                                    PublicAnnouncement(
                                        id = obj.optLong("id"),
                                        title = obj.optString("title"),
                                        body = obj.optString("body"),
                                        tag = obj.optString("tag", "Update"),
                                        createdAt = obj.optString("created_at").take(10),
                                    )
                                )
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
            }
            loading = false
            result.onSuccess { items = it }
                .onFailure { errorText = it.message ?: "Failed to load announcements" }
        }
    }

    LaunchedEffect(backendUrl, backendKey) { load() }

    SettingsPage(
        navController = navController,
        title = "Announcements",
        horizontalPadding = 16.dp,
        pageColor = AppTheme.colorScheme.background,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Latest updates from the BeatWave team",
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (loading) "Loading…" else "Refresh",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colorScheme.primary,
                modifier = Modifier.clickable(enabled = !loading) { load() },
            )
        }

        if (errorText != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                    .padding(16.dp),
            ) {
                Text(errorText.orEmpty(), style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.error)
            }
        } else if (!loading && items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                    .padding(16.dp),
            ) {
                Text("No announcements yet.", style = AppTheme.typography.bodyMedium, color = AppTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(AppTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = item.tag,
                                    style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = AppTheme.colorScheme.primary,
                                )
                            }
                            if (item.createdAt.isNotBlank()) {
                                Text(
                                    text = item.createdAt,
                                    style = AppTheme.typography.labelSmall,
                                    color = AppTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = item.title,
                            style = AppTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AppTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = item.body,
                            style = AppTheme.typography.bodyMedium,
                            color = AppTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
