/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.beatwave.music.models.toMediaMetadata
import com.beatwave.music.playback.PlayerConnection
import com.beatwave.music.playback.queues.YouTubeQueue
import com.music.innertube.SearchFilter
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Automatically active during December and January 1–19; disappears on January 20. */
fun isChristmasSeason(): Boolean {
    val cal = Calendar.getInstance()
    val month = cal.get(Calendar.MONTH)
    val day = cal.get(Calendar.DAY_OF_MONTH)
    return month == Calendar.DECEMBER || (month == Calendar.JANUARY && day < 20)
}

/**
 * Renders the BeatWave logo with an optional tilted vector Santa cap perched on the top corner.
 */
@Composable
fun BeatWaveLogoWithSantaCap(
    size: Dp,
    showSantaCap: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.then(clickableModifier),
    ) {
        BeatWaveLogo(size = size)
        if (showSantaCap) {
            val capSize = size * 0.62f
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = size * 0.16f, y = -(size * 0.22f))
                    .size(capSize)
                    .graphicsLayer { rotationZ = 22f },
            ) {
                val w = this.size.width
                val h = this.size.height

                // Crimson hat triangle leaning right
                val hatPath = Path().apply {
                    moveTo(w * 0.08f, h * 0.72f)
                    quadraticTo(w * 0.36f, h * 0.04f, w * 0.90f, h * 0.26f)
                    quadraticTo(w * 0.78f, h * 0.44f, w * 0.80f, h * 0.72f)
                    close()
                }
                drawPath(path = hatPath, color = Color(0xFFE11D48))

                // Soft highlight fold
                val highlightPath = Path().apply {
                    moveTo(w * 0.18f, h * 0.66f)
                    quadraticTo(w * 0.38f, h * 0.20f, w * 0.70f, h * 0.28f)
                    quadraticTo(w * 0.44f, h * 0.36f, w * 0.36f, h * 0.66f)
                    close()
                }
                drawPath(path = highlightPath, color = Color(0xFFFB7185).copy(alpha = 0.45f))

                // Fluffy white brim
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, h * 0.64f),
                    size = Size(w * 0.86f, h * 0.22f),
                    cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
                )

                // White pom-pom tip
                drawCircle(
                    color = Color.White,
                    radius = h * 0.14f,
                    center = Offset(w * 0.90f, h * 0.28f),
                )
            }
        }
    }
}

/** Triggers "All I Want for Christmas Is You" via YouTube search. */
fun playChristmasEasterEgg(
    context: Context,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
) {
    if (playerConnection == null) return
    Toast.makeText(context, "Merry Christmas! Playing a classic…", Toast.LENGTH_SHORT).show()
    scope.launch {
        val topSong = withContext(Dispatchers.IO) {
            runCatching {
                YouTube.search("All I Want for Christmas Is You Mariah Carey", SearchFilter.FILTER_SONG)
                    .getOrNull()
                    ?.items
                    ?.filterIsInstance<SongItem>()
                    ?.firstOrNull()
            }.getOrNull()
        }
        if (topSong != null) {
            playerConnection.playQueue(YouTubeQueue.radio(topSong.toMediaMetadata()))
        }
    }
}
