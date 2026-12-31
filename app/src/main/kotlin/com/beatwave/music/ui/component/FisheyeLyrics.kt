/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.lyrics.LyricsEntry
import com.beatwave.music.lyrics.primaryLyricLineIndex
import kotlin.math.abs
import kotlin.math.pow

/**
 * True barrel-lens fisheye AGSL shader (API 33+):
 * Warps the actual rendered lyric glyph pixels radially through a convex glass sphere,
 * with subtle chromatic edge dispersion near the outer lens rim and smooth vignette falloff.
 */
private const val FISHEYE_AGSL_SHADER = """
    uniform shader content;
    uniform float2 resolution;
    uniform float strength;
    uniform float chromatic;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float2 centered = uv - 0.5;
        float aspect = resolution.x / max(resolution.y, 1.0);
        float2 p = float2(centered.x * aspect, centered.y);
        float r2 = dot(p, p);
        float r = sqrt(r2);

        // Convex barrel magnification in the center, spherical bend near the edges.
        float k1 = strength;
        float k2 = strength * 0.65;
        float factor = 1.0 + k1 * r2 + k2 * r2 * r2;
        float2 warped = centered * factor;

        // Subtle chromatic aberration near the rim only (center stays razor crisp).
        float edge = clamp(r2 * 1.9, 0.0, 1.0);
        float2 shift = centered * (chromatic * edge);

        float2 uvR = warped + shift + 0.5;
        float2 uvG = warped + 0.5;
        float2 uvB = warped - shift + 0.5;

        if (uvG.x < 0.0 || uvG.x > 1.0 || uvG.y < 0.0 || uvG.y > 1.0) {
            return half4(0.0);
        }

        half4 colG = content.eval(uvG * resolution);
        half rChan = (uvR.x >= 0.0 && uvR.x <= 1.0 && uvR.y >= 0.0 && uvR.y <= 1.0)
            ? content.eval(uvR * resolution).r : colG.r;
        half bChan = (uvB.x >= 0.0 && uvB.x <= 1.0 && uvB.y >= 0.0 && uvB.y <= 1.0)
            ? content.eval(uvB * resolution).b : colG.b;

        // Soft convex lens vignette toward the outer glass edge.
        float vignette = smoothstep(1.05, 0.32, r * 1.15);
        return half4(rChan, colG.g, bChan, colG.a) * vignette;
    }
"""

/**
 * True fisheye-lens lyrics renderer:
 * - On Android 13+ (API 33+): applies a real AGSL RuntimeShader barrel-lens warp across the
 *   entire lyrics surface so letters themselves bend radially like a convex glass sphere,
 *   paired with subtle chromatic edge dispersion and vignette falloff.
 * - On Android 12 and below: falls back to an enhanced spherical Compose projection with
 *   deeper barrel compression, 3D tilt, and radial alpha fade.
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
    var viewportSize by remember { androidx.compose.runtime.mutableStateOf(IntSize.Zero) }
    val viewportHeightPx = viewportSize.height

    val supportsShader = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val fisheyeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FISHEYE_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }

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

    val lensRenderEffect = remember(fisheyeShader, viewportSize) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            fisheyeShader != null &&
            viewportSize.width > 0 &&
            viewportSize.height > 0
        ) {
            fisheyeShader.setFloatUniform(
                "resolution",
                viewportSize.width.toFloat(),
                viewportSize.height.toFloat(),
            )
            fisheyeShader.setFloatUniform("strength", 0.92f)
            fisheyeShader.setFloatUniform("chromatic", 0.018f)
            AndroidRenderEffect.createRuntimeShaderEffect(fisheyeShader, "content")
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewportSize = it }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                if (lensRenderEffect != null) {
                    renderEffect = lensRenderEffect
                }
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.16f to Color.Black,
                        0.84f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = verticalPadDp),
            verticalArrangement = Arrangement.spacedBy(if (supportsShader) 20.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(
                items = lines,
                key = { idx, item -> "${idx}_${item.time}" },
            ) { index, entry ->
                val isActive = isSynced && index == currentIndex
                val inkColor by animateColorAsState(
                    targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.56f),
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

                        if (lensRenderEffect != null) {
                            // Shader handles the spherical pixel bend; layer transform boosts center pop & depth.
                            val centerPop = (1.16f - 0.30f * barrel).coerceIn(0.86f, 1.16f)
                            scaleX = centerPop
                            scaleY = centerPop
                            alpha = (1f - absDist.pow(1.45f) * 0.72f).coerceIn(0.28f, 1f)
                        } else {
                            // Enhanced geometric spherical fallback for Android 12 and below.
                            val lensScale = (1.34f - 0.78f * barrel).coerceIn(0.52f, 1.34f)
                            scaleX = lensScale
                            scaleY = (lensScale * (1f - 0.28f * barrel)).coerceIn(0.38f, 1.34f)
                            rotationX = (-normDist * 48f).coerceIn(-60f, 60f)
                            translationY = -(normDist * barrel) * (vh * 0.16f)
                            cameraDistance = 10f * density.density
                            transformOrigin = TransformOrigin.Center
                            alpha = (1f - absDist.pow(1.20f) * 0.90f).coerceIn(0.10f, 1f)
                        }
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
                                color = Color.White.copy(alpha = 0.55f),
                                offset = Offset.Zero,
                                blurRadius = 30f,
                            )
                        } else null,
                    ),
                    modifier = itemModifier,
                )
            }
        }
    }
}
