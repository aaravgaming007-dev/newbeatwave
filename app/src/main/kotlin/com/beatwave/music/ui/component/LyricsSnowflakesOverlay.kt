/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFraction: Float,
    val yOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val driftAmp: Float,
    val driftFreq: Float,
    val alpha: Float,
    val phase: Float,
)

/**
 * Lightweight, zero-allocation 60fps falling snowflake overlay for Lyrics.
 * Purely decorative (does not intercept touch events).
 */
@Composable
fun LyricsSnowflakesOverlay(
    modifier: Modifier = Modifier,
    count: Int = 36,
    tint: Color = Color.White,
) {
    val flakes = remember(count) {
        val rng = Random(2027)
        List(count) {
            Snowflake(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.032f + rng.nextFloat() * 0.055f,
                radiusDp = 1.4f + rng.nextFloat() * 2.6f,
                driftAmp = 0.010f + rng.nextFloat() * 0.022f,
                driftFreq = 0.6f + rng.nextFloat() * 1.4f,
                alpha = 0.22f + rng.nextFloat() * 0.42f,
                phase = rng.nextFloat() * 6.283185f,
            )
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNanos = -1L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                timeSec = (nanos - startNanos) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (flake in flakes) {
            val yFrac = (flake.yOffset + timeSec * flake.speed) % 1.0f
            val xFrac = flake.xFraction + sin(timeSec * flake.driftFreq + flake.phase) * flake.driftAmp
            drawCircle(
                color = tint.copy(alpha = flake.alpha),
                radius = flake.radiusDp * density,
                center = Offset(xFrac * w, yFrac * h),
            )
        }
    }
}
