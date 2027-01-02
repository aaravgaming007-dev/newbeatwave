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
import com.beatwave.music.constants.LyricsAtmosphere
import kotlin.math.sin
import kotlin.random.Random

private data class AtmosphereParticle(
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
 * Lightweight, zero-allocation 60fps particle overlay for Lyrics.
 * Supports falling Snowflakes, twinkling Floating Stars, and rising Warm Embers.
 */
@Composable
fun LyricsAtmosphereOverlay(
    atmosphere: LyricsAtmosphere,
    modifier: Modifier = Modifier,
    count: Int = 36,
) {
    if (atmosphere == LyricsAtmosphere.OFF) return
    val particles = remember(atmosphere, count) {
        val rng = Random(2027 + atmosphere.ordinal * 31)
        List(count) {
            AtmosphereParticle(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = when (atmosphere) {
                    LyricsAtmosphere.SNOWFLAKES -> 0.032f + rng.nextFloat() * 0.055f
                    LyricsAtmosphere.FLOATING_STARS -> 0.006f + rng.nextFloat() * 0.012f
                    LyricsAtmosphere.WARM_EMBERS -> 0.038f + rng.nextFloat() * 0.062f
                    LyricsAtmosphere.OFF -> 0f
                },
                radiusDp = when (atmosphere) {
                    LyricsAtmosphere.SNOWFLAKES -> 1.4f + rng.nextFloat() * 2.6f
                    LyricsAtmosphere.FLOATING_STARS -> 1.0f + rng.nextFloat() * 2.2f
                    LyricsAtmosphere.WARM_EMBERS -> 1.4f + rng.nextFloat() * 2.8f
                    LyricsAtmosphere.OFF -> 0f
                },
                driftAmp = 0.010f + rng.nextFloat() * 0.024f,
                driftFreq = 0.6f + rng.nextFloat() * 1.5f,
                alpha = 0.24f + rng.nextFloat() * 0.48f,
                phase = rng.nextFloat() * 6.283185f,
            )
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(atmosphere) {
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
        for (p in particles) {
            val rawY = (p.yOffset + timeSec * p.speed) % 1.0f
            val yFrac = if (atmosphere == LyricsAtmosphere.WARM_EMBERS) 1.0f - rawY else rawY
            val xFrac = p.xFraction + sin(timeSec * p.driftFreq + p.phase) * p.driftAmp
            val twinkle = when (atmosphere) {
                LyricsAtmosphere.FLOATING_STARS -> 0.45f + 0.55f * ((sin(timeSec * 2.4f + p.phase) + 1f) * 0.5f)
                LyricsAtmosphere.WARM_EMBERS -> (yFrac * 1.15f).coerceIn(0f, 1f)
                else -> 1f
            }
            val color = when (atmosphere) {
                LyricsAtmosphere.WARM_EMBERS -> if (p.phase > 3.1f) Color(0xFFFF8A3D) else Color(0xFFFACC15)
                LyricsAtmosphere.FLOATING_STARS -> if (p.phase > 4.2f) Color(0xFFBAE6FD) else Color.White
                else -> Color.White
            }
            drawCircle(
                color = color.copy(alpha = (p.alpha * twinkle).coerceIn(0f, 0.9f)),
                radius = p.radiusDp * density,
                center = Offset(xFrac * w, yFrac * h),
            )
        }
    }
}

/** Backwards-compatible wrapper used by About screen snow burst. */
@Composable
fun LyricsSnowflakesOverlay(
    modifier: Modifier = Modifier,
    count: Int = 36,
    tint: Color = Color.White,
) {
    LyricsAtmosphereOverlay(
        atmosphere = LyricsAtmosphere.SNOWFLAKES,
        modifier = modifier,
        count = count,
    )
}
