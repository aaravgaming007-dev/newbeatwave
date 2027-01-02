/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beatwave.music.BuildConfig
import com.beatwave.music.constants.BeatWaveSupabaseAnonKeyKey
import com.beatwave.music.constants.BeatWaveSupabaseUrlKey
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Live Maintenance / Outage Notice strip driven by Supabase `public.site_status`
 * (key = 'maintenance'). Silently hidden when disabled, offline, or unconfigured.
 */
@Composable
fun HomeMaintenanceBanner(modifier: Modifier = Modifier) {
    val (storedUrl) = rememberPreference(BeatWaveSupabaseUrlKey, "")
    val (storedKey) = rememberPreference(BeatWaveSupabaseAnonKeyKey, "")
    val backendUrl = storedUrl.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
    val backendKey = storedKey.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()

    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(backendUrl, backendKey) {
        if (!backendUrl.startsWith("https://") || backendKey.isBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("$backendUrl/rest/v1/site_status?key=eq.maintenance&select=enabled,message&limit=1")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    useCaches = false
                    setRequestProperty("apikey", backendKey)
                    setRequestProperty("Authorization", "Bearer $backendKey")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val arr = JSONArray(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    if (arr.length() == 0) return@runCatching null
                    val obj = arr.getJSONObject(0)
                    if (obj.optBoolean("enabled", false)) {
                        obj.optString("message").trim().ifBlank { "Some services may be temporarily slow." }
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        notice = loaded
    }

    val text = notice ?: return
    val amber = Color(0xFFF59E0B)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(amber.copy(alpha = 0.16f))
            .border(0.75.dp, amber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = "STATUS",
            style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = amber,
        )
        Text(
            text = text,
            style = AppTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = AppTheme.colorScheme.onSurface,
        )
    }
}
