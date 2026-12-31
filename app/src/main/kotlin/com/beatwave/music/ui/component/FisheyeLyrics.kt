/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableStateOf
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
 * Premium thick convex-glass fisheye AGSL shader (API 33+):
 * - Strong radial barrel-sphere warp that bends the actual lyric glyph pixels
 * - Edge-only radial depth-of-field blur (center stays razor-sharp)
 * - Dynamic chromatic dispersion (R/G/B prism split) near the outer lens rim
 * - Animated glass fresnel sheen + deep optical vignette
 */
private const val FISHEYE_AGSL_SHADER = """
    uniform shader content;
    uniform float2 resolution;
    uniform float strength;
    uniform float chromatic;
    uniform float pulse;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float2 centered = uv - 0.5;
        float aspect = resolution.x / max(resolution.y, 1.0);
        float2 p = float2(centered.x * aspect, centered.y);
        float r2 = dot(p, p);
        float r = sqrt(r2);

        // Thick spherical barrel warp with subtle animated center breathing.
        float k1 = strength + pulse * 0.16;
        float k2 = (strength * 0.85) + pulse * 0.12;
        float factor = 1.0 + k1 * r2 + k2 * r2 * r2;
        float2 warped = centered * factor;

        // Edge-only optical chromatic aberration (prism fringe grows toward rim).
        float edge = clamp(pow(max(r, 0.0001), 1.6) * 2.15, 0.0, 1.0);
        float2 shift = centered * ((chromatic + pulse * 0.010) * edge);

        float2 uvR = warped + shift + 0.5;
        float2 uvG = warped + 0.5;
        float2 uvB = warped - shift + 0.5;

        if (uvG.x < -0.02 || uvG.x > 1.02 || uvG.y < -0.02 || uvG.y > 1.02) {
            return half4(0.0);
        }

        // Light edge-only depth-of-field blur (4-tap radial kernel).
        float blurAmt = edge * 2.6;
        float2 tOff = float2(blurAmt, blurAmt * 0.6);
        half4 colCenter = content.eval(clamp(uvG, 0.0, 1.0) * resolution);
        half4 colB1 = content.eval(clamp(uvG * resolution + tOff, float2(0.0), resolution));
        half4 colB2 = content.eval(clamp(uvG * resolution - tOff, float2(0.0), resolution));
        half4 colG = mix(colCenter, (colCenter * 0.5 + colB1 * 0.25 + colB2 * 0.25), edge * 0.65);

        half rChan = (uvR.x >= 0.0 && uvR.x <= 1.0 && uvR.y >= 0.0 && uvR.y <= 1.0)
            ? content.eval(uvR * resolution).r : colG.r;
        half bChan = (uvB.x >= 0.0 && uvB.x <= 1.0 && uvB.y >= 0.0 && uvB.y <= 1.0)
            ? content.eval(uvB * resolution).b : colG.b;

        // Luminous center lift + smooth convex lens vignette.
        float centerBoost = 1.0 + (1.0 - clamp(r * 1.6, 0.0, 1.0)) * (0.08 + pulse * 0.12);
        float vignette = smoothstep(1.06, 0.28, r * 1.12);
        half4 outCol = half4(rChan, colG.g, bChan, colG.a) * centerBoost;

        return outCol * vignette;
    }
"""

/**
 * Premium animated fisheye-lens lyrics renderer:
 * - Android 13+ (API 33+): real AGSL RuntimeShader barrel warp with animated breathing pulse,
 *   edge-only optical depth-of-field blur, prismatic chromatic fringes, and a crystal glass
 *   dome highlight overlay.
 * - Android 12 and below: enhanced thick spherical Compose projection with ExtraBold active
 *   typography, spring pop, stronger 3D tilt, and deep radial falloff.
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
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val viewportHeightPx = viewportSize.height

    val supportsShader = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val fisheyeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FISHEYE_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }

    // Subtle continuous glass-lens breathing wave.
    val infiniteTransition = rememberInfiniteTransition(label = "fisheyeBreath")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fisheyeBreathVal",
    )
    val rimShimmer by infiniteTransition.animateFloat(
        initialValue = -0.15f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fisheyeShimmer",
    )

    // Spring-kicked lens pulse whenever the active lyric line advances.
    val linePulse = remember { Animatable(0f) }

    LaunchedEffect(lines, isSynced) {
        if (!isSynced) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val next = primaryLyricLineIndex(lines, positionMs())
            if (next != currentIndex) currentIndex = next
        }
    }

    LaunchedEffect(currentIndex) {
        if (currentIndex < 0) return@LaunchedEffect
        linePulse.snapTo(1f)
        linePulse.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }

    LaunchedEffect(currentIndex, autoScrollEnabled, viewportHeightPx) {
        if (!autoScrollEnabled || !isSynced || currentIndex < 0 || viewportHeightPx <= 0) return@LaunchedEffect
        listState.animateScrollToItem(
            index = currentIndex,
            scrollOffset = -(viewportHeightPx / 3),
        )
    }

    val verticalPadDp = with(density) { (viewportHeightPx * 0.44f).toDp() }.coerceAtLeast(180.dp)
    val combinedPulse = (breath * 0.35f + linePulse.value * 0.85f).coerceIn(0f, 1.25f)

    // Build updated RenderEffect when size or animated lens pulse changes (API 33+).
    val lensRenderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        fisheyeShader != null &&
        viewportSize.width > 0 &&
        viewportSize.height > 0
    ) {
        fisheyeShader.setFloatUniform(
            "resolution",
            viewportSize.width.toFloat(),
            viewportSize.height.toFloat(),
        )
        fisheyeShader.setFloatUniform("strength", 1.38f)
        fisheyeShader.setFloatUniform("chromatic", 0.032f)
        fisheyeShader.setFloatUniform("pulse", combinedPulse)
        AndroidRenderEffect.createRuntimeShaderEffect(fisheyeShader, "content")
            .asComposeRenderEffect()
    } else {
        null
    }

    Box(modifier = modifier.onSizeChanged { viewportSize = it }) {
        // Warped thick fisheye lyrics layer
        Box(
            modifier = Modifier
                .fillMaxSize()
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
                            0.14f to Color.Black,
                            0.86f to Color.Black,
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = verticalPadDp),
                verticalArrangement = Arrangement.spacedBy(if (supportsShader) 22.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = lines,
                    key = { idx, item -> "${idx}_${item.time}" },
                ) { index, entry ->
                    val isActive = isSynced && index == currentIndex
                    val activeBoost by animateFloatAsState(
                        targetValue = if (isActive) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.62f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "fisheyeActiveBoost",
                    )
                    val inkColor by animateColorAsState(
                        targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.62f),
                        animationSpec = tween(durationMillis = 180),
                        label = "fisheyeInk",
                    )

                    val baseSize = fontSize.coerceIn(20f, 40f)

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
                            val normDist = ((itemCenterY - centerY) / (vh * 0.46f)).coerceIn(-1.4f, 1.4f)
                            val absDist = abs(normDist).coerceIn(0f, 1f)
                            val barrel = absDist * absDist

                            if (lensRenderEffect != null) {
                                // Shader warps the pixels; layer transform adds tactile spring pop & thickness.
                                val pop = (1.22f - 0.34f * barrel) + activeBoost * (0.08f + linePulse.value * 0.05f)
                                scaleX = pop.coerceIn(0.84f, 1.38f)
                                scaleY = pop.coerceIn(0.84f, 1.38f)
                                alpha = (1f - absDist.pow(1.4f) * 0.70f).coerceIn(0.30f, 1f)
                            } else {
                                // Enhanced thick spherical fallback for Android 12 and below.
                                val lensScale = (1.38f - 0.82f * barrel) + activeBoost * (0.08f + linePulse.value * 0.04f)
                                scaleX = lensScale.coerceIn(0.50f, 1.48f)
                                scaleY = (lensScale * (1f - 0.30f * barrel)).coerceIn(0.36f, 1.48f)
                                rotationX = (-normDist * 56f).coerceIn(-66f, 66f)
                                translationY = -(normDist * barrel) * (vh * 0.19f)
                                cameraDistance = 9f * density.density
                                transformOrigin = TransformOrigin.Center
                                alpha = (1f - absDist.pow(1.18f) * 0.88f).coerceIn(0.12f, 1f)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            onSeek(entry.time.toInt())
                        }
                        .padding(vertical = 5.dp)

                    BasicText(
                        text = entry.text,
                        style = TextStyle(
                            color = inkColor,
                            fontFamily = fontFamily,
                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = baseSize.sp,
                            lineHeight = (baseSize * 1.15f).sp,
                            letterSpacing = if (isActive) (-0.4).sp else (-0.1).sp,
                            textAlign = TextAlign.Center,
                            shadow = if (isActive) {
                                Shadow(
                                    color = Color.White.copy(alpha = 0.68f + linePulse.value * 0.22f),
                                    offset = Offset.Zero,
                                    blurRadius = 34f + linePulse.value * 14f,
                                )
                            } else {
                                Shadow(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 8f,
                                )
                            },
                        ),
                        modifier = itemModifier,
                    )
                }
            }
        }

        // Subtle animated crystal-glass dome sheen & fresnel rim overlay (purely visual, non-blocking).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@drawWithContent
                    val radius = (w.coerceAtLeast(h)) * 0.62f
                    val center = Offset(w * 0.5f, h * 0.5f)

                    // Faint curved glass highlight drifting slowly across the upper dome.
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.045f + linePulse.value * 0.035f),
                                Color.Transparent,
                            ),
                            center = Offset(w * (0.28f + rimShimmer * 0.14f), h * 0.30f),
                            radius = radius * 0.58f,
                        ),
                    )

                    // Soft circular lens rim glow framing the thick fisheye sphere.
                    drawRect(
                        brush = Brush.radialGradient(
                            0.0f to Color.Transparent,
                            0.68f to Color.Transparent,
                            0.88f to Color.White.copy(alpha = 0.045f + breath * 0.025f),
                            1.0f to Color.Black.copy(alpha = 0.34f),
                            center = center,
                            radius = radius,
                        ),
                    )
                },
        )
    }
}
