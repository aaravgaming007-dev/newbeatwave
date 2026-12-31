/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens.settings

import android.content.Intent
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val SuggestionCategories = listOf("Feature", "Bug", "Design", "Other")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (storedUrl) = rememberPreference(BeatWaveSupabaseUrlKey, BuildConfig.SUPABASE_URL)
    val (storedKey) = rememberPreference(BeatWaveSupabaseAnonKeyKey, BuildConfig.SUPABASE_PUBLISHABLE_KEY)

    val backendUrl = storedUrl.ifBlank { BuildConfig.SUPABASE_URL }.trim().trimEnd('/')
    val backendKey = storedKey.ifBlank { BuildConfig.SUPABASE_PUBLISHABLE_KEY }.trim()

    var category by remember { mutableStateOf("Feature") }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val isDark = AppTheme.colorScheme.surface.luminance() <= 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val hairline = AppTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val hintColor = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)

    SettingsPage(
        navController = navController,
        title = "Feedback & Suggestions",
        pageColor = AppTheme.colorScheme.background,
        horizontalPadding = 16.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.75.dp, hairline, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share ideas, bugs, or design feedback for BeatWave.",
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colorScheme.onSurfaceVariant,
            )

            // Category picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SuggestionCategories.forEach { cat ->
                    val selected = cat == category
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) AppTheme.colorScheme.onSurface else AppTheme.colorScheme.background)
                            .border(0.75.dp, hairline, RoundedCornerShape(9.dp))
                            .clickable { category = cat },
                    ) {
                        Text(
                            text = cat,
                            style = AppTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                            color = if (selected) AppTheme.colorScheme.surface else AppTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Title", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it; statusText = null },
                    singleLine = true,
                    textStyle = TextStyle(color = AppTheme.colorScheme.onSurface, fontSize = 15.sp),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Short summary of your idea or bug",
                                    style = TextStyle(color = hintColor, fontSize = 15.sp),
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
                Text("Details", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = details,
                    onValueChange = { if (it.length <= 1500) details = it; statusText = null },
                    textStyle = TextStyle(color = AppTheme.colorScheme.onSurface, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (details.isEmpty()) {
                                Text(
                                    text = "Describe steps to reproduce, expected behavior, or feature details…",
                                    style = TextStyle(color = hintColor, fontSize = 14.sp),
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppTheme.colorScheme.background)
                        .border(0.75.dp, hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Contact (optional)", style = AppTheme.typography.labelMedium, color = AppTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = contact,
                    onValueChange = { if (it.length <= 120) contact = it },
                    singleLine = true,
                    textStyle = TextStyle(color = AppTheme.colorScheme.onSurface, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (contact.isEmpty()) {
                                Text(
                                    text = "Email, Discord, or handle (for follow-up)",
                                    style = TextStyle(color = hintColor, fontSize = 14.sp),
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

            statusText?.let { msg ->
                Text(
                    text = msg,
                    style = AppTheme.typography.bodySmall,
                    color = if (statusIsError) Color(0xFFFF453A) else AppTheme.colorScheme.primary,
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppTheme.colorScheme.onSurface)
                    .clickable(enabled = !submitting) {
                        val cleanTitle = title.trim()
                        val cleanDetails = details.trim()
                        val cleanContact = contact.trim()
                        if (cleanTitle.isBlank() || cleanDetails.isBlank()) {
                            Toast.makeText(context, "Please add a title and details", Toast.LENGTH_SHORT).show()
                            return@clickable
                        }
                        if (!backendUrl.startsWith("https://") || backendKey.isBlank()) {
                            // Graceful fallback if Supabase backend isn't configured yet.
                            val payload = "[$category] $cleanTitle\n" +
                                "App version: ${BuildConfig.VERSION_NAME}\n\n" +
                                cleanDetails +
                                (if (cleanContact.isNotBlank()) "\n\nContact: $cleanContact" else "")
                            val share = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "BeatWave Feedback: $cleanTitle")
                                .putExtra(Intent.EXTRA_TEXT, payload)
                            context.startActivity(Intent.createChooser(share, "Send feedback & suggestion"))
                            return@clickable
                        }

                        submitting = true
                        statusText = null
                        statusIsError = false
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val body = JSONObject().apply {
                                        put("category", category)
                                        put("title", cleanTitle)
                                        put("details", cleanDetails)
                                        if (cleanContact.isNotBlank()) put("contact", cleanContact)
                                        put("app_version", BuildConfig.VERSION_NAME)
                                    }.toString()
                                    val conn = (URL("$backendUrl/rest/v1/suggestions").openConnection() as HttpURLConnection).apply {
                                        requestMethod = "POST"
                                        connectTimeout = 8000
                                        readTimeout = 8000
                                        doOutput = true
                                        useCaches = false
                                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                                        setRequestProperty("apikey", backendKey)
                                        setRequestProperty("Authorization", "Bearer $backendKey")
                                        setRequestProperty("Prefer", "return=minimal")
                                    }
                                    try {
                                        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                                        val code = conn.responseCode
                                        val errorBody = if (code !in 200..299) {
                                            conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                                        } else {
                                            ""
                                        }
                                        code to errorBody
                                    } finally {
                                        conn.disconnect()
                                    }
                                }
                            }
                            submitting = false
                            result.onSuccess { (code, errorBody) ->
                                if (code in 200..299) {
                                    title = ""
                                    details = ""
                                    contact = ""
                                    statusIsError = false
                                    statusText = "Thanks — your feedback was sent."
                                } else {
                                    statusIsError = true
                                    val detail = extractServerError(errorBody)
                                    statusText = if (detail != null) {
                                        "Could not send (HTTP $code): $detail"
                                    } else {
                                        "Could not send (HTTP $code). Try again later."
                                    }
                                }
                            }.onFailure { err ->
                                statusIsError = true
                                statusText = err.message?.take(80) ?: "Network error"
                            }
                        }
                    },
            ) {
                Text(
                    text = if (submitting) "Sending..." else "Send feedback",
                    style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colorScheme.surface,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun extractServerError(rawBody: String): String? {
    val trimmed = rawBody.trim()
    if (trimmed.isEmpty()) return null
    val parsed = runCatching {
        val json = JSONObject(trimmed)
        listOf("message", "error_description", "error", "details")
            .firstNotNullOfOrNull { key ->
                if (json.isNull(key)) null else json.optString(key).trim().takeIf { it.isNotEmpty() }
            }
    }.getOrNull()
    return (parsed ?: trimmed).take(120)
}
