/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.constants.FisheyeHighlightStyle
import com.beatwave.music.lyrics.LyricsEntry
import com.beatwave.music.lyrics.primaryLyricLineIndex
import com.beatwave.music.lyrics.wordsWithSpacing
import kotlin.math.abs
import kotlin.math.pow

/**
 * Wide, thick convex-lens fisheye AGSL shader (API 33+):
 * - Keeps the entire active center region (r < 0.44) 100% razor-sharp pure white
 *   with ZERO orange/blue chromatic fringe.
 * - Curves far outer lines symmetrically top and bottom with smooth barrel distortion,
 *   soft depth-of-field blur, and subtle rim-only chromatic dispersion.
 * - Strictly transparent outside [0, 1] bounds so corners never show white artifacts.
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

        // Strong wide-angle convex dome curve.
        float k1 = strength + pulse * 0.12;
        float k2 = (strength * 0.85) + pulse * 0.10;
        float factor = 1.0 + k1 * r2 + k2 * r2 * r2;
        float2 warped = centered * factor;

        // Rim-only prism fringe: ZERO color split anywhere near the active center line.
        float edge = smoothstep(0.50, 0.98, r);
        float2 shift = centered * ((chromatic + pulse * 0.005) * edge);

        float2 uvR = warped + shift + 0.5;
        float2 uvG = warped + 0.5;
        float2 uvB = warped - shift + 0.5;

        if (uvG.x <= 0.0 || uvG.x >= 1.0 || uvG.y <= 0.0 || uvG.y >= 1.0) {
            return half4(0.0);
        }

        half4 colG = content.eval(uvG * resolution);
        half rChan = (edge > 0.01 && uvR.x > 0.0 && uvR.x < 1.0 && uvR.y > 0.0 && uvR.y < 1.0)
            ? content.eval(uvR * resolution).r : colG.r;
        half bChan = (edge > 0.01 && uvB.x > 0.0 && uvB.x < 1.0 && uvB.y > 0.0 && uvB.y < 1.0)
            ? content.eval(uvB * resolution).b : colG.b;

        float vignette = smoothstep(1.08, 0.36, r * 1.06);
        return half4(rChan, colG.g, bChan, colG.a) * vignette;
    }
"""

/** Maps English + Hinglish + Devanagari keywords to crisp monochrome vector icons (Lucide-style). */
private val KEYWORD_ICONS: List<Pair<Regex, ImageVector>> = listOf(
    Regex("""\b(suitcase|luggage|bag|bags|baggage|pack|packing|packed|basta|samaan)\b|सूटकेस|बैग|सामान|बस्ता""", RegexOption.IGNORE_CASE) to Icons.Rounded.Luggage,
    Regex("""\b(airplane|aeroplane|plane|flight|fly|flying|flew|wings|airport|hawai|udaan|udna|udd|safar|travel|journey|trip)\b|जहाज़|जहाज|उड़ान|हवाई|सफ़र|सफर""", RegexOption.IGNORE_CASE) to Icons.Rounded.Flight,
    Regex("""\b(sun|sunny|sunlight|sunshine|sooraj|suraj|dhoop)\b|सूरज|धूप""", RegexOption.IGNORE_CASE) to Icons.Rounded.WbSunny,
    Regex("""\b(sunset|sunrise|dawn|dusk|shaam|subah)\b|शाम|सुबह""", RegexOption.IGNORE_CASE) to Icons.Rounded.WbTwilight,
    Regex("""\b(moon|moonlight|chaand|chand|chandni)\b|चाँद|चांद|चांदनी""", RegexOption.IGNORE_CASE) to Icons.Rounded.NightlightRound,
    Regex("""\b(star|stars|starlight|tara|taara|sitara|sitare)\b|तारा|तारे|सितारा|सितारे""", RegexOption.IGNORE_CASE) to Icons.Rounded.Star,
    Regex("""\b(love|heart|loved|loving|dil|pyaar|pyar|ishq|mohabbat)\b|दिल|प्यार|इश्क़|इश्क|मोहब्बत|छाती""", RegexOption.IGNORE_CASE) to Icons.Rounded.Favorite,
    Regex("""\b(heartbreak|broken|cry|tears|dard|aansu|ansu|rona|toota|tanhai)\b|दर्द|आँसू|आंसू|रोना|तन्हाई|टूटा""", RegexOption.IGNORE_CASE) to Icons.Rounded.HeartBroken,
    Regex("""\b(fire|flame|burn|burning|lit|aag|jwal|jal)\b|आग|जल""", RegexOption.IGNORE_CASE) to Icons.Rounded.LocalFireDepartment,
    Regex("""\b(rain|rainy|raining|storm|baarish|barish|barsaat|boond)\b|बारिश|बरसात|बूँद""", RegexOption.IGNORE_CASE) to Icons.Rounded.WaterDrop,
    Regex("""\b(thunder|lightning|bijli|toofan)\b|बिजली|तूफ़ान|तूफान""", RegexOption.IGNORE_CASE) to Icons.Rounded.Bolt,
    Regex("""\b(snow|winter|cold|ice|barf|sardi|thand)\b|बर्फ़|बर्फ|सर्दी|ठंड""", RegexOption.IGNORE_CASE) to Icons.Rounded.AcUnit,
    Regex("""\b(city|lights|street|town|shehar|shahar|gali)\b|शहर|गली""", RegexOption.IGNORE_CASE) to Icons.Rounded.LocationCity,
    Regex("""\b(home|house|ghar|aashiyana)\b|घर""", RegexOption.IGNORE_CASE) to Icons.Rounded.Home,
    Regex("""\b(dream|dreams|dreaming|sapna|sapne|khwaab|khwab|magic|jadoo)\b|सपना|सपने|ख़्वाब|ख्वाब|जादू""", RegexOption.IGNORE_CASE) to Icons.Rounded.AutoAwesome,
    Regex("""\b(ocean|sea|waves|wave|beach|samundar|saagar|sagar|lehar|kinara)\b|समुंदर|सागर|लहर|किनारा""", RegexOption.IGNORE_CASE) to Icons.Rounded.Waves,
    Regex("""\b(mountain|mountains|hill|hills|peak|pahaad|pahad|parvat)\b|पहाड़|पर्वत""", RegexOption.IGNORE_CASE) to Icons.Rounded.Terrain,
    Regex("""\b(wind|breeze|air|hawa|hawaa)\b|हवा""", RegexOption.IGNORE_CASE) to Icons.Rounded.Air,
    Regex("""\b(flower|rose|bloom|phool|gulab)\b|फूल|गुलाब""", RegexOption.IGNORE_CASE) to Icons.Rounded.LocalFlorist,
    Regex("""\b(smile|happy|laugh|joy|khushi|hansi|muskaan|muskan)\b|खुशी|हँसी|मुस्कान""", RegexOption.IGNORE_CASE) to Icons.Rounded.SentimentSatisfied,
    Regex("""\b(eye|eyes|aankh|aankhein|naina|nazar)\b|आँख|आंख|नैन|नज़र""", RegexOption.IGNORE_CASE) to Icons.Rounded.Visibility,
    Regex("""\b(music|song|melody|beat|gaana|geet|dhun|sangeet)\b|गीत|गाना|धुन|संगीत|गीताँ""", RegexOption.IGNORE_CASE) to Icons.Rounded.MusicNote,
    Regex("""\b(dance|party|vibe|nach|naach|bhangra)\b|नाच""", RegexOption.IGNORE_CASE) to Icons.Rounded.Nightlife,
    Regex("""\b(phone|call|ring|text|message)\b|फ़ोन|फोन""", RegexOption.IGNORE_CASE) to Icons.Rounded.Smartphone,
    Regex("""\b(photo|picture|camera|tasveer|yaad|yaadein|memories)\b|याद|यादें|तस्वीर""", RegexOption.IGNORE_CASE) to Icons.Rounded.PhotoCamera,
    Regex("""\b(coffee|chai|tea|cup)\b|चाय|कॉफ़ी""", RegexOption.IGNORE_CASE) to Icons.Rounded.LocalCafe,
    Regex("""\b(time|clock|forever|waqt|samay|pal)\b|वक़्त|वक्त|समय|पल""", RegexOption.IGNORE_CASE) to Icons.Rounded.HourglassEmpty,
    Regex("""\b(world|earth|duniya|jahaan|jahan)\b|दुनिया|जहाँ|जहान""", RegexOption.IGNORE_CASE) to Icons.Rounded.Public,
    Regex("""\b(sky|cloud|clouds|aasman|aasmaan|badal|baadal)\b|आसमान|बादल""", RegexOption.IGNORE_CASE) to Icons.Rounded.Cloud,
    Regex("""\b(car|drive|driving|road|highway|gaadi|sadak)\b|गाड़ी|सड़क""", RegexOption.IGNORE_CASE) to Icons.Rounded.DirectionsCar,
    Regex("""\b(train|rail|station|track)\b|ट्रेन|रेल""", RegexOption.IGNORE_CASE) to Icons.Rounded.Train,
    Regex("""\b(rocket|space|galaxy|universe)\b|रॉकेट""", RegexOption.IGNORE_CASE) to Icons.Rounded.RocketLaunch,
    Regex("""\b(king|crown|queen|raja|rani|boss)\b|राजा|रानी""", RegexOption.IGNORE_CASE) to Icons.Rounded.WorkspacePremium,
    Regex("""\b(money|cash|gold|diamond|paisa|sona|heera)\b|पैसा|सोना|हीरा""", RegexOption.IGNORE_CASE) to Icons.Rounded.Diamond,
    Regex("""\b(sleep|night|midnight|raat|raatein|neend)\b|रात|नींद""", RegexOption.IGNORE_CASE) to Icons.Rounded.Bedtime,
)

private val INDIC_SCRIPT_REGEX = Regex("""[\u0900-\u0D7F]""")

private fun hasIndicScript(text: String): Boolean = INDIC_SCRIPT_REGEX.containsMatchIn(text)

private fun lyricIconFor(text: String): ImageVector? {
    for ((regex, icon) in KEYWORD_ICONS) {
        if (regex.containsMatchIn(text)) return icon
    }
    return null
}

/**
 * Editorial kinetic fisheye-lens lyrics renderer:
 * - Dead-center vertical lock (re-centers even after the active line expands to multiple rows).
 * - Razor-sharp pure white active line; surrounding lines softly blurred & spherically curved.
 * - Kinetic word-by-word spotlight inspired by poster typography: alternating solid white
 *   cutout pill (inverted ink), crisp underline sweep, and oversized bold scale pop.
 * - Clean monochrome vector icons matched to English, Hinglish, and Devanagari keywords.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    tintColor: Color = Color.White,
    highlightStyle: FisheyeHighlightStyle = FisheyeHighlightStyle.ALTERNATING,
    onLongPressLine: ((Int) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var currentIndex by remember(lines, isSynced) { mutableIntStateOf(-1) }
    var currentPositionMs by remember(lines, isSynced) { mutableLongStateOf(0L) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var activeItemHeightPx by remember { mutableIntStateOf(0) }
    val viewportHeightPx = viewportSize.height

    val fisheyeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FISHEYE_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }
    // Cache quantized blur RenderEffects so scrolling never allocates native objects per frame.
    val blurCache = remember {
        mutableMapOf<Int, androidx.compose.ui.graphics.RenderEffect>()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "fisheyeBreath")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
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
                dampingRatio = 0.60f,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }

    // Auto-scroll controller:
    // - Snaps dead-center immediately on first valid line so opening a mid-song lyric never starts at line 0.
    // - Smoothly centers every subsequent line change (and re-centers if the active line wraps taller).
    // - Respects active finger drags and automatically resumes centering once idle.
    var hasSnappedInitial by remember(lines, isSynced) { mutableStateOf(false) }
    var lastUserScrollMs by remember { mutableLongStateOf(0L) }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(isDragged) {
        if (isDragged) {
            lastUserScrollMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(currentIndex, autoScrollEnabled, viewportHeightPx, activeItemHeightPx, isSynced) {
        if (!autoScrollEnabled || !isSynced || currentIndex < 0 || viewportHeightPx <= 0) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (hasSnappedInitial && (isDragged || now - lastUserScrollMs < 2_200L)) return@LaunchedEffect
        val itemSize = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == currentIndex }?.size
            ?.takeIf { it > 0 }
            ?: activeItemHeightPx.takeIf { it > 0 }
            ?: with(density) { (fontSize * 1.6f).dp.roundToPx() }
        if (!hasSnappedInitial) {
            listState.scrollToItem(index = currentIndex, scrollOffset = itemSize / 2)
            hasSnappedInitial = true
        } else {
            listState.animateScrollToItem(index = currentIndex, scrollOffset = itemSize / 2)
        }
    }

    val verticalPadDp = with(density) { (viewportHeightPx * 0.50f).toDp() }
    val combinedPulse = (breath * 0.25f + linePulse.value * 0.75f).coerceIn(0f, 1.15f)

    val pulseStep = (combinedPulse * 12f).toInt()
    val lensRenderEffect = remember(fisheyeShader, viewportSize, pulseStep) {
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
            fisheyeShader.setFloatUniform("strength", 1.65f)
            fisheyeShader.setFloatUniform("chromatic", 0.016f)
            fisheyeShader.setFloatUniform("pulse", pulseStep / 12f)
            AndroidRenderEffect.createRuntimeShaderEffect(fisheyeShader, "content")
                .asComposeRenderEffect()
        } else {
            null
        }
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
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
                            0.12f to Color.Black,
                            0.88f to Color.Black,
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = verticalPadDp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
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
                    targetValue = if (isActive) tintColor else tintColor.copy(alpha = 0.44f),
                    animationSpec = tween(durationMillis = 180),
                    label = "fisheyeInk",
                )

                val baseSize = fontSize.coerceIn(28f, 46f)
                val timedWords = remember(entry) { entry.wordsWithSpacing() }
                val fallbackWords = remember(entry.text) {
                    entry.text.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
                }
                val iconVec = remember(entry.text) { lyricIconFor(entry.text) }

                val lineStartMs = entry.time
                val lineEndMs = lines.getOrNull(index + 1)?.time ?: (entry.time + 3_500L)
                val lineDurationMs = (lineEndMs - lineStartMs).coerceAtLeast(400L)

                val itemModifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isActive) {
                            Modifier.onSizeChanged { size ->
                                if (size.height > 0 && abs(size.height - activeItemHeightPx) > 4) {
                                    activeItemHeightPx = size.height
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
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
                            val pop = (1.16f - 0.30f * barrel) + activeBoost * (0.08f + linePulse.value * 0.04f)
                            scaleX = pop.coerceIn(0.80f, 1.32f)
                            scaleY = pop.coerceIn(0.80f, 1.32f)
                            alpha = if (isActive) 1f else (0.78f - absDist.pow(1.25f) * 0.56f).coerceIn(0.18f, 0.78f)
                        } else {
                            val lensScale = (1.38f - 0.86f * barrel) + activeBoost * (0.08f + linePulse.value * 0.04f)
                            scaleX = lensScale.coerceIn(0.48f, 1.48f)
                            scaleY = (lensScale * (1f - 0.28f * barrel)).coerceIn(0.34f, 1.48f)
                            rotationX = (-normDist * 58f).coerceIn(-68f, 68f)
                            translationY = -(normDist * barrel) * (vh * 0.20f)
                            cameraDistance = 9f * density.density
                            transformOrigin = TransformOrigin.Center
                            alpha = if (isActive) 1f else (0.76f - absDist.pow(1.18f) * 0.62f).coerceIn(0.14f, 0.76f)
                        }

                        // Cached optical depth-of-field blur on non-active lines (Android 12+).
                        renderEffect = if (!isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val blurLevel = ((absDist * 5f).toInt() + 1).coerceIn(1, 6)
                            blurCache.getOrPut(blurLevel) {
                                val px = blurLevel * 1.6f
                                AndroidRenderEffect
                                    .createBlurEffect(px, px, Shader.TileMode.DECAL)
                                    .asComposeRenderEffect()
                            }
                        } else {
                            null
                        }
                    }
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSeek(entry.time.toInt()) },
                        onLongClick = { onLongPressLine?.invoke(index) },
                    )
                    .padding(vertical = 4.dp)

                if (isActive && hasIndicScript(entry.text)) {
                    // Indic/Devanagari lines MUST render inside a single unified BasicText with
                    // AnnotatedString spans so conjuncts, matras, and baselines stay 100% flat
                    // (zero letters jumping up and down when active words switch).
                    val lineWords = remember(entry.text) {
                        entry.text.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
                    }
                    val progressFraction = ((currentPositionMs - lineStartMs).toFloat() / lineDurationMs.toFloat())
                        .coerceIn(0f, 0.999f)
                    val activeWordIdx = (progressFraction * lineWords.size.coerceAtLeast(1)).toInt()
                    val annotated = remember(entry.text, activeWordIdx) {
                        buildAnnotatedString {
                            lineWords.forEachIndexed { wIdx, word ->
                                if (wIdx > 0) append(" ")
                                val isWordActive = wIdx == activeWordIdx
                                val isWordPast = wIdx < activeWordIdx
                                val styleKind = (index + wIdx) % 3
                                val usePill = isWordActive && when (highlightStyle) {
                                    FisheyeHighlightStyle.CUTOUT_PILL -> true
                                    FisheyeHighlightStyle.ALTERNATING -> styleKind == 0
                                    else -> false
                                }
                                val useUnderline = isWordActive && when (highlightStyle) {
                                    FisheyeHighlightStyle.UNDERLINE -> true
                                    FisheyeHighlightStyle.ALTERNATING -> styleKind == 1
                                    else -> false
                                }
                                val spanStyle = when {
                                    usePill -> SpanStyle(
                                        color = Color(0xFF0E1116),
                                        background = tintColor,
                                        fontWeight = FontWeight.Black,
                                    )
                                    useUnderline -> SpanStyle(
                                        color = tintColor,
                                        fontWeight = FontWeight.Black,
                                        textDecoration = TextDecoration.Underline,
                                    )
                                    isWordActive -> SpanStyle(
                                        color = tintColor,
                                        fontWeight = FontWeight.Black,
                                    )
                                    isWordPast -> SpanStyle(
                                        color = tintColor.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.Black,
                                    )
                                    else -> SpanStyle(
                                        color = tintColor.copy(alpha = 0.48f),
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                pushStyle(spanStyle)
                                append(word)
                                pop()
                            }
                        }
                    }
                    Row(
                        modifier = itemModifier,
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = annotated,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = (baseSize * 1.04f).sp,
                                lineHeight = (baseSize * 1.24f).sp,
                                textAlign = TextAlign.Center,
                                shadow = Shadow(
                                    color = Color.White.copy(alpha = 0.38f),
                                    offset = Offset.Zero,
                                    blurRadius = 18f,
                                ),
                            ),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (iconVec != null) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size((baseSize * 0.68f).dp),
                            )
                        }
                    }
                } else if (isActive && (timedWords.isNotEmpty() || fallbackWords.isNotEmpty())) {
                    val wordsCount = if (timedWords.isNotEmpty()) timedWords.size else fallbackWords.size
                    val progressFraction = ((currentPositionMs - lineStartMs).toFloat() / lineDurationMs.toFloat())
                        .coerceIn(0f, 0.999f)
                    val estimatedActiveWordIdx = (progressFraction * wordsCount).toInt()
                    val posSec = currentPositionMs / 1000.0

                    FlowRow(
                        modifier = itemModifier,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                    ) {
                        val renderWord: @Composable (Int, String, Boolean, Boolean) -> Unit =
                            { wIdx, wordText, isWordActive, isWordPast ->
                                val cleanWord = wordText.trim()
                                if (cleanWord.isNotEmpty()) {
                                    val wordScale by animateFloatAsState(
                                        targetValue = if (isWordActive) 1.22f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.56f,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                        label = "kineticWordScale",
                                    )
                                    // Alternate kinetic poster styles matching the reference video:
                                    // 0 = solid white cutout pill (inverted ink), 1 = bold white underline, 2 = clean bold pop.
                                val styleKind = (index + wIdx) % 3
                                val usePill = isWordActive && when (highlightStyle) {
                                    FisheyeHighlightStyle.CUTOUT_PILL -> true
                                    FisheyeHighlightStyle.ALTERNATING -> styleKind == 0
                                    else -> false
                                }
                                val useUnderline = isWordActive && when (highlightStyle) {
                                    FisheyeHighlightStyle.UNDERLINE -> true
                                    FisheyeHighlightStyle.ALTERNATING -> styleKind == 1
                                    else -> false
                                }
                                val useGlow = isWordActive && when (highlightStyle) {
                                    FisheyeHighlightStyle.GLOW -> true
                                    FisheyeHighlightStyle.ALTERNATING -> styleKind == 2
                                    else -> false
                                }

                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = wordScale
                                                scaleY = wordScale
                                            }
                                            .then(
                                                if (usePill) {
                                                    Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(tintColor)
                                                        .padding(horizontal = 8.dp)
                                                } else if (useUnderline) {
                                                    Modifier.drawBehind {
                                                        val stroke = 5.dp.toPx()
                                                        drawLine(
                                                            color = tintColor,
                                                            start = Offset(0f, size.height - stroke * 0.35f),
                                                            end = Offset(size.width, size.height - stroke * 0.35f),
                                                            strokeWidth = stroke,
                                                        )
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                    ) {
                                        BasicText(
                                            text = cleanWord,
                                            style = TextStyle(
                                                color = when {
                                                    usePill -> Color(0xFF0E1116)
                                                    isWordActive -> tintColor
                                                    isWordPast -> tintColor.copy(alpha = 0.92f)
                                                    else -> tintColor.copy(alpha = 0.48f)
                                                },
                                                fontFamily = fontFamily,
                                                fontWeight = FontWeight.Black,
                                                fontSize = baseSize.sp,
                                                lineHeight = (baseSize * 1.10f).sp,
                                                letterSpacing = if (isWordActive) (-0.6).sp else (-0.3).sp,
                                                shadow = if (useGlow) {
                                                    Shadow(
                                                        color = tintColor.copy(alpha = 0.62f),
                                                        offset = Offset.Zero,
                                                        blurRadius = 26f,
                                                    )
                                                } else null,
                                            ),
                                        )
                                    }
                                }
                            }

                        if (timedWords.isNotEmpty()) {
                            timedWords.forEachIndexed { wIdx, w ->
                                val isWordActive = posSec in w.startTime..w.endTime ||
                                    (posSec >= w.startTime && wIdx == timedWords.lastIndex)
                                val isWordPast = posSec > w.endTime
                                renderWord(wIdx, w.text, isWordActive, isWordPast)
                            }
                        } else {
                            fallbackWords.forEachIndexed { wIdx, wordText ->
                                val isWordActive = wIdx == estimatedActiveWordIdx
                                val isWordPast = wIdx < estimatedActiveWordIdx
                                renderWord(wIdx, "$wordText ", isWordActive, isWordPast)
                            }
                        }

                        if (iconVec != null) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .size((baseSize * 0.72f).dp)
                                    .align(Alignment.CenterVertically),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = itemModifier,
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = entry.text,
                            style = TextStyle(
                                color = inkColor,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = (baseSize * 0.94f).sp,
                                lineHeight = (baseSize * 1.10f).sp,
                                letterSpacing = (-0.3).sp,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (iconVec != null) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = inkColor,
                                modifier = Modifier.size((baseSize * 0.58f).dp),
                            )
                        }
                    }
                }
            }
        }
        }

        // Un-warped frosted "Share" pill in the bottom-right corner for one-tap lyric card sharing.
        if (onLongPressLine != null && lines.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 14.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onLongPressLine(currentIndex.coerceAtLeast(0)) },
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = "Share lyric card",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                BasicText(
                    text = "Share",
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}
