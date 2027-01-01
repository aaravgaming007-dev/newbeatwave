/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

private data class PinnedAnnouncement(
    val id: Long,
    val title: String,
    val body: String,
    val tag: String,
)

/**
 * Soft, dismissible Home screen banner showing the latest pinned announcement
 * posted from the Admin Panel (`public.announcements` where `pinned = true`).
 * Silently renders nothing when offline, unconfigured, empty, or dismissed.
 */
@Composable
fun HomeAnnouncementBanner(
    onOpenAnnouncements: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val (storedUrl) = rememberPreference(BeatWaveSupabaseUrlKey, "")
    val (storedKey) = rememberPreference(BeatWaveSupabaseAnonKeyKey, "")
    val backendUrl = storedUrl.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
    val backendKey = storedKey.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()

    val prefs = remember(context) { context.getSharedPreferences("beatwave_announcement_banner", Context.MODE_PRIVATE) }
    var dismissedId by remember { mutableStateOf(prefs.getLong("dismissed_id", -1L)) }
    var banner by remember { mutableStateOf<PinnedAnnouncement?>(null) }

    LaunchedEffect(backendUrl, backendKey) {
        if (!backendUrl.startsWith("https://") || backendKey.isBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("$backendUrl/rest/v1/announcements?select=id,title,body,tag&pinned=eq.true&order=created_at.desc&limit=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    useCaches = false
                    setRequestProperty("apikey", backendKey)
                    setRequestProperty("Authorization", "Bearer $backendKey")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val arr = JSONArray(raw)
                    if (arr.length() == 0) return@runCatching null
                    val obj = arr.getJSONObject(0)
                    PinnedAnnouncement(
                        id = obj.optLong("id", -1L),
                        title = obj.optString("title"),
                        body = obj.optString("body"),
                        tag = obj.optString("tag", "Update"),
                    ).takeIf { it.id > 0 && it.title.isNotBlank() }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        banner = loaded
    }

    val active = banner?.takeIf { it.id != dismissedId } ?: return
    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val accent = AppTheme.colorScheme.primary
    val bg = if (isDark) accent.copy(alpha = 0.14f) else accent.copy(alpha = 0.10f)
    val border = accent.copy(alpha = 0.36f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenAnnouncements)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = active.tag.uppercase(),
                    style = AppTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
                Text(
                    text = active.title,
                    style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (active.body.isNotBlank()) {
                Text(
                    text = active.body,
                    style = AppTheme.typography.bodySmall,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    dismissedId = active.id
                    prefs.edit().putLong("dismissed_id", active.id).apply()
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Text(
                text = "✕",
                style = AppTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
