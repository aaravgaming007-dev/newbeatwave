/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.lyrics.LyricsEntry
import com.beatwave.music.lyrics.primaryLyricLineIndex
import kotlin.math.abs
import kotlin.math.pow

/**
 * True barrel-lens fisheye lyrics renderer (matching Convx's smooth frame-locked feel):
 * the active line in the lens center magnifies crisp and luminous while lines above and below
 * curve cylindrically inward with 3D rotationX tilt, cubic vertical compression toward the
 * center horizon, and radial alpha falloff.
 */
@Composable
fun FisheyeLyrics(
    lines: List<LyricsEntry>,
    fontFamily: FontFamily,
    fontSize: Float,
    positionMs: () -> Long,
    isSynced: Boolean,
    autoScrollEnabled: Boolean,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var currentIndex by remember(lines, isSynced) { mutableIntStateOf(-1) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(lines, isSynced) {
        if (!isSynced) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val next = primaryLyricLineIndex(lines, positionMs())
            if (next != currentIndex) currentIndex = next
        }
    }

    LaunchedEffect(currentIndex, autoScrollEnabled, viewportHeightPx) {
        if (!autoScrollEnabled || !isSynced || currentIndex < 0 || viewportHeightPx <= 0) return@LaunchedEffect
        listState.animateScrollToItem(
            index = currentIndex,
            scrollOffset = -(viewportHeightPx / 3),
        )
    }

    val verticalPadDp = with(density) { (viewportHeightPx * 0.44f).toDp() }.coerceAtLeast(180.dp)

    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.20f to Color.Black,
                        0.80f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            .onSizeChanged { viewportHeightPx = it.height },
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = verticalPadDp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(
                items = lines,
                key = { idx, item -> "${idx}_${item.time}" },
            ) { index, entry ->
                val isActive = isSynced && index == currentIndex
                val inkColor by animateColorAsState(
                    targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.48f),
                    animationSpec = tween(durationMillis = 200),
                    label = "fisheyeInk",
                )

                val itemModifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val vh = viewportHeightPx.toFloat().coerceAtLeast(1f)
                        val centerY = vh / 2f
                        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                        val itemCenterY = if (info != null) {
                            info.offset + info.size / 2f
                        } else {
                            centerY
                        }
                        val normDist = ((itemCenterY - centerY) / (vh * 0.48f)).coerceIn(-1.35f, 1.35f)
                        val absDist = abs(normDist).coerceIn(0f, 1f)
                        val barrel = absDist * absDist

                        // Dramatic sphere/fisheye projection: wide bulge in center, tight compressed arc at edges.
                        val lensScale = (1.30f - 0.72f * barrel).coerceIn(0.56f, 1.30f)
                        scaleX = lensScale
                        scaleY = (lensScale * (1f - 0.22f * barrel)).coerceIn(0.42f, 1.30f)
                        rotationX = (-normDist * 42f).coerceIn(-54f, 54f)
                        translationY = -(normDist * absDist * absDist) * (vh * 0.14f)
                        cameraDistance = 11f * density.density
                        transformOrigin = TransformOrigin.Center
                        alpha = (1f - absDist.pow(1.25f) * 0.90f).coerceIn(0.10f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        onSeek(entry.time.toInt())
                    }
                    .padding(vertical = 4.dp)

                BasicText(
                    text = entry.text,
                    style = TextStyle(
                        color = inkColor,
                        fontFamily = fontFamily,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        fontSize = fontSize.coerceIn(18f, 38f).sp,
                        lineHeight = (fontSize.coerceIn(18f, 38f) * 1.18f).sp,
                        textAlign = TextAlign.Center,
                        shadow = if (isActive) {
                            Shadow(
                                color = Color.White.copy(alpha = 0.50f),
                                offset = Offset.Zero,
                                blurRadius = 28f,
                            )
                        } else null,
                    ),
                    modifier = itemModifier,
                )
            }
        }
    }
}
