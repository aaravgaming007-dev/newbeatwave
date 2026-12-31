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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableLongStateOf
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
import com.beatwave.music.lyrics.wordsWithSpacing
import kotlin.math.abs
import kotlin.math.pow

/**
 * Clean thick barrel-lens fisheye AGSL shader (API 33+):
 * - Strong radial spherical warp bending the actual lyric glyph pixels
 * - Edge-only radial depth-of-field blur (active center stays razor-sharp)
 * - Subtle chromatic dispersion near the outer lens rim only
 * - Strict bounds clamping so corners NEVER turn white or bleed artifacts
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

        // Thick convex spherical warp with gentle animated breathing.
        float k1 = strength + pulse * 0.14;
        float k2 = (strength * 0.78) + pulse * 0.10;
        float factor = 1.0 + k1 * r2 + k2 * r2 * r2;
        float2 warped = centered * factor;

        // Edge-only optical chromatic aberration (zero white corners).
        float edge = clamp(pow(max(r, 0.0001), 1.7) * 2.0, 0.0, 1.0);
        float2 shift = centered * ((chromatic + pulse * 0.008) * edge);

        float2 uvR = warped + shift + 0.5;
        float2 uvG = warped + 0.5;
        float2 uvB = warped - shift + 0.5;

        // Strictly transparent outside the lens bounds — prevents any white corner artifacts.
        if (uvG.x <= 0.0 || uvG.x >= 1.0 || uvG.y <= 0.0 || uvG.y >= 1.0) {
            return half4(0.0);
        }

        // Light edge-only radial depth-of-field blur.
        float blurAmt = edge * 2.2;
        float2 tOff = float2(blurAmt, blurAmt * 0.55);
        half4 colCenter = content.eval(uvG * resolution);
        half4 colB1 = content.eval(clamp(uvG * resolution + tOff, float2(0.0), resolution));
        half4 colB2 = content.eval(clamp(uvG * resolution - tOff, float2(0.0), resolution));
        half4 colG = mix(colCenter, (colCenter * 0.5 + colB1 * 0.25 + colB2 * 0.25), edge * 0.60);

        half rChan = (uvR.x > 0.0 && uvR.x < 1.0 && uvR.y > 0.0 && uvR.y < 1.0)
            ? content.eval(uvR * resolution).r : colG.r;
        half bChan = (uvB.x > 0.0 && uvB.x < 1.0 && uvB.y > 0.0 && uvB.y < 1.0)
            ? content.eval(uvB * resolution).b : colG.b;

        float vignette = smoothstep(1.02, 0.30, r * 1.10);
        return half4(rChan, colG.g, bChan, colG.a) * vignette;
    }
"""

/** Maps English + Hindi/Hinglish lyric keywords to a small subtle accent emoji. */
private val KEYWORD_EMOJIS: List<Pair<Regex, String>> = listOf(
    Regex("""\b(suitcase|luggage|bag|bags|baggage|pack|packing|packed|basta|samaan)\b""", RegexOption.IGNORE_CASE) to "🧳",
    Regex("""\b(airplane|aeroplane|plane|flight|fly|flying|flew|wings|airport|hawai|udaan|udna|udd)\b""", RegexOption.IGNORE_CASE) to "✈️",
    Regex("""\b(passport|ticket|visa|travel|trip|journey|tour|safar|musafir|raahi)\b""", RegexOption.IGNORE_CASE) to "🎫",
    Regex("""\b(sun|sunny|sunlight|sunshine|sooraj|suraj|dhoop)\b""", RegexOption.IGNORE_CASE) to "☀️",
    Regex("""\b(sunset|sunrise|dawn|dusk|shaam|subah)\b""", RegexOption.IGNORE_CASE) to "🌅",
    Regex("""\b(moon|moonlight|chaand|chand|chandni)\b""", RegexOption.IGNORE_CASE) to "🌙",
    Regex("""\b(star|stars|starlight|tara|taara|sitara|sitare)\b""", RegexOption.IGNORE_CASE) to "⭐",
    Regex("""\b(love|heart|loved|loving|dil|pyaar|pyar|ishq|mohabbat)\b""", RegexOption.IGNORE_CASE) to "❤️",
    Regex("""\b(heartbreak|broken|cry|tears|dard|aansu|ansu|rona|toota)\b""", RegexOption.IGNORE_CASE) to "💔",
    Regex("""\b(fire|flame|burn|burning|lit|aag|jwal|jal)\b""", RegexOption.IGNORE_CASE) to "🔥",
    Regex("""\b(rain|rainy|raining|storm|baarish|barish|barsaat|boond)\b""", RegexOption.IGNORE_CASE) to "🌧️",
    Regex("""\b(thunder|lightning|bijli|toofan)\b""", RegexOption.IGNORE_CASE) to "⚡",
    Regex("""\b(snow|winter|cold|ice|barf|sardi|thand)\b""", RegexOption.IGNORE_CASE) to "❄️",
    Regex("""\b(night|midnight|raat|raatein|andhera)\b""", RegexOption.IGNORE_CASE) to "🌃",
    Regex("""\b(city|lights|street|town|shehar|shahar|gali)\b""", RegexOption.IGNORE_CASE) to "🏙️",
    Regex("""\b(home|house|ghar|aashiyana)\b""", RegexOption.IGNORE_CASE) to "🏠",
    Regex("""\b(dream|dreams|dreaming|sapna|sapne|khwaab|khwab)\b""", RegexOption.IGNORE_CASE) to "✨",
    Regex("""\b(ocean|sea|waves|wave|beach|samundar|saagar|sagar|lehar|kinara)\b""", RegexOption.IGNORE_CASE) to "🌊",
    Regex("""\b(mountain|mountains|hill|hills|peak|pahaad|pahad|parvat)\b""", RegexOption.IGNORE_CASE) to "⛰️",
    Regex("""\b(wind|breeze|air|hawa|hawaa)\b""", RegexOption.IGNORE_CASE) to "🌬️",
    Regex("""\b(flower|rose|bloom|phool|gulab)\b""", RegexOption.IGNORE_CASE) to "🌹",
    Regex("""\b(butterfly|butterflies|titli)\b""", RegexOption.IGNORE_CASE) to "🦋",
    Regex("""\b(bird|birds|parinda|panchi)\b""", RegexOption.IGNORE_CASE) to "🕊️",
    Regex("""\b(smile|happy|laugh|joy|khushi|hansi|muskaan|muskan)\b""", RegexOption.IGNORE_CASE) to "😊",
    Regex("""\b(eye|eyes|aankh|aankhein|naina|nazar)\b""", RegexOption.IGNORE_CASE) to "👀",
    Regex("""\b(kiss|lips|honth|chumma)\b""", RegexOption.IGNORE_CASE) to "💋",
    Regex("""\b(music|song|melody|beat|gaana|geet|dhun|sangeet)\b""", RegexOption.IGNORE_CASE) to "🎵",
    Regex("""\b(dance|party|vibe|nach|naach|bhangra)\b""", RegexOption.IGNORE_CASE) to "💃",
    Regex("""\b(phone|call|ring|text|message)\b""", RegexOption.IGNORE_CASE) to "📱",
    Regex("""\b(photo|picture|camera|tasveer|yaad|yaadein|memories)\b""", RegexOption.IGNORE_CASE) to "📸",
    Regex("""\b(coffee|chai|tea|cup)\b""", RegexOption.IGNORE_CASE) to "☕",
    Regex("""\b(wine|drink|cheers|jaam|nashaa|nasha)\b""", RegexOption.IGNORE_CASE) to "🥂",
    Regex("""\b(time|clock|forever|waqt|samay|pal)\b""", RegexOption.IGNORE_CASE) to "⏳",
    Regex("""\b(world|earth|duniya|jahaan|jahan)\b""", RegexOption.IGNORE_CASE) to "🌍",
    Regex("""\b(life|alive|zindagi|jeena)\b""", RegexOption.IGNORE_CASE) to "💫",
    Regex("""\b(sky|cloud|clouds|aasman|aasmaan|badal|baadal)\b""", RegexOption.IGNORE_CASE) to "☁️",
    Regex("""\b(rainbow|rang|indradhanush)\b""", RegexOption.IGNORE_CASE) to "🌈",
    Regex("""\b(car|drive|driving|road|highway|gaadi|sadak)\b""", RegexOption.IGNORE_CASE) to "🚗",
    Regex("""\b(train|rail|station|track)\b""", RegexOption.IGNORE_CASE) to "🚆",
    Regex("""\b(rocket|space|galaxy|mars|universe)\b""", RegexOption.IGNORE_CASE) to "🚀",
    Regex("""\b(king|crown|queen|raja|rani|boss)\b""", RegexOption.IGNORE_CASE) to "👑",
    Regex("""\b(money|cash|gold|diamond|paisa|sona|heera)\b""", RegexOption.IGNORE_CASE) to "💎",
    Regex("""\b(angel|heaven|jannat|farishta)\b""", RegexOption.IGNORE_CASE) to "👼",
    Regex("""\b(magic|spell|jadoo|jadu)\b""", RegexOption.IGNORE_CASE) to "🪄",
    Regex("""\b(ghost|shadow|saaya|saya)\b""", RegexOption.IGNORE_CASE) to "👻",
    Regex("""\b(sleep|bed|tired|neend|soja|sone)\b""", RegexOption.IGNORE_CASE) to "😴",
)

private fun lyricEmojiFor(text: String): String? {
    for ((regex, emoji) in KEYWORD_EMOJIS) {
        if (regex.containsMatchIn(text)) return emoji
    }
    return null
}

/**
 * Thick animated fisheye-lens lyrics renderer with:
 * - Zero white-corner artifacts (strict AGSL bounds + clean dark edge fade)
 * - Word-by-word enlarged pop synced to real word timestamps (or proportional fallback)
 * - Small contextual English + Hinglish keyword emojis (e.g. `sun`/`sooraj` → ☀️)
 */
@OptIn(ExperimentalLayoutApi::class)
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
    var currentPositionMs by remember(lines, isSynced) { mutableLongStateOf(0L) }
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

    val linePulse = remember { Animatable(0f) }

    LaunchedEffect(lines, isSynced) {
        if (!isSynced) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val pos = positionMs()
            currentPositionMs = pos
            val next = primaryLyricLineIndex(lines, pos)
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
        val itemSize = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == currentIndex }?.size
            ?: with(density) { (fontSize * 1.4f).dp.roundToPx() }
        // Scroll so the active lyric line sits dead-center in the fisheye lens.
        listState.animateScrollToItem(
            index = currentIndex,
            scrollOffset = -((viewportHeightPx - itemSize) / 2),
        )
    }

    val verticalPadDp = with(density) { (viewportHeightPx * 0.44f).toDp() }.coerceAtLeast(180.dp)
    val combinedPulse = (breath * 0.30f + linePulse.value * 0.80f).coerceIn(0f, 1.2f)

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
        fisheyeShader.setFloatUniform("strength", 1.32f)
        fisheyeShader.setFloatUniform("chromatic", 0.026f)
        fisheyeShader.setFloatUniform("pulse", combinedPulse)
        AndroidRenderEffect.createRuntimeShaderEffect(fisheyeShader, "content")
            .asComposeRenderEffect()
    } else {
        null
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
                        0.15f to Color.Black,
                        0.85f to Color.Black,
                        1.0f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = verticalPadDp),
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
                    targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.56f),
                    animationSpec = tween(durationMillis = 180),
                    label = "fisheyeInk",
                )

                val baseSize = fontSize.coerceIn(20f, 38f)
                val timedWords = remember(entry) { entry.wordsWithSpacing() }
                val fallbackWords = remember(entry.text) {
                    entry.text.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
                }
                val emoji = remember(entry.text) { lyricEmojiFor(entry.text) }

                val lineStartMs = entry.time
                val lineEndMs = lines.getOrNull(index + 1)?.time ?: (entry.time + 3_500L)
                val lineDurationMs = (lineEndMs - lineStartMs).coerceAtLeast(400L)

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
                            val pop = (1.18f - 0.30f * barrel) + activeBoost * (0.08f + linePulse.value * 0.04f)
                            scaleX = pop.coerceIn(0.84f, 1.34f)
                            scaleY = pop.coerceIn(0.84f, 1.34f)
                            alpha = (1f - absDist.pow(1.4f) * 0.72f).coerceIn(0.28f, 1f)
                        } else {
                            val lensScale = (1.36f - 0.80f * barrel) + activeBoost * (0.08f + linePulse.value * 0.04f)
                            scaleX = lensScale.coerceIn(0.50f, 1.46f)
                            scaleY = (lensScale * (1f - 0.28f * barrel)).coerceIn(0.36f, 1.46f)
                            rotationX = (-normDist * 54f).coerceIn(-64f, 64f)
                            translationY = -(normDist * barrel) * (vh * 0.18f)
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

                if (isActive && (timedWords.isNotEmpty() || fallbackWords.isNotEmpty())) {
                    val wordsCount = if (timedWords.isNotEmpty()) timedWords.size else fallbackWords.size
                    val progressFraction = ((currentPositionMs - lineStartMs).toFloat() / lineDurationMs.toFloat())
                        .coerceIn(0f, 0.999f)
                    val estimatedActiveWordIdx = (progressFraction * wordsCount).toInt()
                    val posSec = currentPositionMs / 1000.0

                    FlowRow(
                        modifier = itemModifier,
                        horizontalArrangement = Arrangement.Center,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (timedWords.isNotEmpty()) {
                            timedWords.forEachIndexed { wIdx, w ->
                                val isWordActive = posSec in w.startTime..w.endTime ||
                                    (posSec >= w.startTime && wIdx == timedWords.lastIndex)
                                val isWordPast = posSec > w.endTime
                                val wordScale by animateFloatAsState(
                                    targetValue = if (isWordActive) 1.24f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.56f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                    label = "wordScale",
                                )
                                BasicText(
                                    text = w.text,
                                    style = TextStyle(
                                        color = when {
                                            isWordActive -> Color.White
                                            isWordPast -> Color.White.copy(alpha = 0.88f)
                                            else -> Color.White.copy(alpha = 0.52f)
                                        },
                                        fontFamily = fontFamily,
                                        fontWeight = if (isWordActive) FontWeight.ExtraBold else FontWeight.Bold,
                                        fontSize = baseSize.sp,
                                        lineHeight = (baseSize * 1.22f).sp,
                                        letterSpacing = if (isWordActive) (-0.3).sp else 0.sp,
                                        shadow = if (isWordActive) {
                                            Shadow(
                                                color = Color.White.copy(alpha = 0.72f),
                                                offset = Offset.Zero,
                                                blurRadius = 30f,
                                            )
                                        } else null,
                                    ),
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = wordScale
                                            scaleY = wordScale
                                        }
                                        .padding(horizontal = 2.dp),
                                )
                            }
                        } else {
                            fallbackWords.forEachIndexed { wIdx, wordText ->
                                val isWordActive = wIdx == estimatedActiveWordIdx
                                val isWordPast = wIdx < estimatedActiveWordIdx
                                val wordScale by animateFloatAsState(
                                    targetValue = if (isWordActive) 1.22f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.58f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                    label = "wordScaleFallback",
                                )
                                BasicText(
                                    text = "$wordText ",
                                    style = TextStyle(
                                        color = when {
                                            isWordActive -> Color.White
                                            isWordPast -> Color.White.copy(alpha = 0.88f)
                                            else -> Color.White.copy(alpha = 0.55f)
                                        },
                                        fontFamily = fontFamily,
                                        fontWeight = if (isWordActive) FontWeight.ExtraBold else FontWeight.Bold,
                                        fontSize = baseSize.sp,
                                        lineHeight = (baseSize * 1.22f).sp,
                                        shadow = if (isWordActive) {
                                            Shadow(
                                                color = Color.White.copy(alpha = 0.70f),
                                                offset = Offset.Zero,
                                                blurRadius = 28f,
                                            )
                                        } else null,
                                    ),
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = wordScale
                                            scaleY = wordScale
                                        }
                                        .padding(horizontal = 1.dp),
                                )
                            }
                        }
                        if (emoji != null) {
                            BasicText(
                                text = " $emoji",
                                style = TextStyle(
                                    fontSize = (baseSize * 0.72f).sp,
                                    lineHeight = (baseSize * 1.15f).sp,
                                ),
                                modifier = Modifier.padding(start = 3.dp),
                            )
                        }
                    }
                } else {
                    val displayText = if (emoji != null) "${entry.text} $emoji" else entry.text
                    BasicText(
                        text = displayText,
                        style = TextStyle(
                            color = inkColor,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = baseSize.sp,
                            lineHeight = (baseSize * 1.18f).sp,
                            textAlign = TextAlign.Center,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.35f),
                                offset = Offset(0f, 2f),
                                blurRadius = 8f,
                            ),
                        ),
                        modifier = itemModifier,
                    )
                }
            }
        }
    }
}
