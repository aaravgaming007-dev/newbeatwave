/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beatwave.music.BuildConfig
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class GitHubReleaseInfo(
    val tag: String,
    val body: String,
    val url: String,
)

private fun isNewerReleaseTag(remoteTag: String, currentVersion: String): Boolean {
    val cleanRemote = remoteTag.trim().removePrefix("v").substringBefore("-")
    val cleanLocal = currentVersion.trim().removePrefix("v").substringBefore("-")
    if (cleanRemote.isBlank() || cleanRemote == cleanLocal) return false
    val rParts = cleanRemote.split(".").map { it.toIntOrNull() ?: 0 }
    val lParts = cleanLocal.split(".").map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(rParts.size, lParts.size)
    for (i in 0 until maxLen) {
        val rv = rParts.getOrElse(i) { 0 }
        val lv = lParts.getOrElse(i) { 0 }
        if (rv != lv) return rv > lv
    }
    return false
}

/**
 * In-app GitHub Release Update Banner:
 * Checks `releases/latest` silently on Home and shows a crisp dismissible card with
 * release notes preview when a newer version is available.
 */
@Composable
fun HomeUpdateBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("beatwave_update_banner", Context.MODE_PRIVATE) }
    var dismissedTag by remember { mutableStateOf(prefs.getString("dismissed_tag", "").orEmpty()) }
    var release by remember { mutableStateOf<GitHubReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("https://api.github.com/repos/aaravgaming007-dev/newbeatwave/releases/latest")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val json = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    val tag = json.optString("tag_name")
                    val htmlUrl = json.optString("html_url")
                    val notes = json.optString("body").lineSequence()
                        .map { it.trim().trimStart('#', '*', '-', ' ') }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()
                    if (isNewerReleaseTag(tag, BuildConfig.VERSION_NAME) && htmlUrl.startsWith("https://")) {
                        GitHubReleaseInfo(tag = tag, body = notes, url = htmlUrl)
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        release = loaded
    }

    val active = release?.takeIf { it.tag != dismissedTag } ?: return
    val accent = Color(0xFF22C55E)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.75.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(active.url)))
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Update available · ${active.tag}",
                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
            )
            Text(
                text = active.body.ifBlank { "Tap to view changelog & download on GitHub" },
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    dismissedTag = active.tag
                    prefs.edit().putString("dismissed_tag", active.tag).apply()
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
