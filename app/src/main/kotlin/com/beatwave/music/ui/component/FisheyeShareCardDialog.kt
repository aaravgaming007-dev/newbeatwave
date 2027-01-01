/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.beatwave.music.R
import com.beatwave.music.constants.FisheyeHighlightStyle
import com.beatwave.music.ui.ios.compat.Button
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.ui.ios.compat.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

private const val SHARE_CARD_FISHEYE_SHADER = """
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

        float factor = 1.0 + strength * r2 + (strength * 0.80) * r2 * r2;
        float2 warped = centered * factor;

        // Subtle optical prism fringe on outer rim only (center stays pure sharp).
        float edge = smoothstep(0.46, 0.98, r);
        float2 shift = centered * (chromatic * edge);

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

        float vignette = smoothstep(1.10, 0.34, r * 1.04);
        return half4(rChan, colG.g, bChan, colG.a) * vignette;
    }
"""

private const val MAX_SELECTED_LINES = 5

/**
 * Multi-line Fisheye Lyric Share Card dialog:
 * - Select 1–5 consecutive lines directly with `+ Above`, `+ Below`, and `Reset`.
 * - Bakes the live Fisheye barrel warp, rim prism dispersion, custom tint color,
 *   selected highlight style (`Cutout Pill`, `Underline`, `Glow`, `Minimal`),
 *   and static snowflakes (when enabled) straight into the exported PNG Story card.
 */
@Composable
fun FisheyeShareCardDialog(
    allLines: List<String>,
    initialIndex: Int,
    songTitle: String,
    artistName: String,
    thumbnailUrl: String?,
    tintColor: Color,
    highlightStyle: FisheyeHighlightStyle,
    showSnowflakes: Boolean,
    fontFamily: FontFamily,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }
    var lyricAreaSize by remember { mutableStateOf(IntSize.Zero) }

    val safeInitial = initialIndex.coerceIn(0, (allLines.size - 1).coerceAtLeast(0))
    var startIdx by remember(allLines, safeInitial) { mutableIntStateOf(safeInitial) }
    var endIdx by remember(allLines, safeInitial) { mutableIntStateOf(safeInitial) }

    val selectedCount = (endIdx - startIdx + 1).coerceAtLeast(1)
    val canAddAbove = startIdx > 0 && selectedCount < MAX_SELECTED_LINES
    val canAddBelow = endIdx < allLines.lastIndex && selectedCount < MAX_SELECTED_LINES

    val prevContext = allLines.getOrNull(startIdx - 1)
    val nextContext = allLines.getOrNull(endIdx + 1)
    val selectedLines = if (allLines.isEmpty()) emptyList() else allLines.subList(startIdx, endIdx + 1)

    val cardFlakes = remember {
        val rng = Random(42)
        List(28) {
            Triple(rng.nextFloat(), rng.nextFloat(), 1.5f + rng.nextFloat() * 3.0f)
        }
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SHARE_CARD_FISHEYE_SHADER) }.getOrNull()
        } else null
    }
    val fisheyeEffect = remember(shader, lyricAreaSize) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            shader != null &&
            lyricAreaSize.width > 0 &&
            lyricAreaSize.height > 0
        ) {
            shader.setFloatUniform("resolution", lyricAreaSize.width.toFloat(), lyricAreaSize.height.toFloat())
            shader.setFloatUniform("strength", 1.62f)
            shader.setFloatUniform("chromatic", 0.020f)
            AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        } else null
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // 9:16 Story Share Card (captured via rememberGraphicsLayer with all effects baked in)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                    .drawWithCardLayer(cardLayer),
            ) {
                // Blurred album art backdrop
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0E14))) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().blur(36.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.56f),
                                    0.5f to Color.Black.copy(alpha = 0.34f),
                                    1.0f to Color.Black.copy(alpha = 0.80f),
                                )
                            ),
                    )
                    // Static snowflakes baked directly into the card when enabled
                    if (showSnowflakes) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            cardFlakes.forEach { (fx, fy, radius) ->
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.42f),
                                    radius = radius * density,
                                    center = Offset(fx * size.width, fy * size.height),
                                )
                            }
                        }
                    }
                }

                // Song header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(18.dp),
                ) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = null,
                        placeholder = painterResource(R.drawable.beatwave_logo),
                        error = painterResource(R.drawable.beatwave_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = songTitle.ifBlank { "BeatWave" },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (artistName.isNotBlank()) {
                            Text(
                                text = artistName,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Center curved Fisheye lyrics block (all effects baked in!)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .onSizeChanged { lyricAreaSize = it }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            if (fisheyeEffect != null) renderEffect = fisheyeEffect
                        },
                ) {
                    val activeFontSp = when (selectedLines.size) {
                        1 -> 28f
                        2 -> 24f
                        3 -> 21f
                        else -> 18f
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (selectedLines.size <= 2) 14.dp else 10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    ) {
                        if (!prevContext.isNullOrBlank()) {
                            BasicText(
                                text = prevContext,
                                style = TextStyle(
                                    color = tintColor.copy(alpha = 0.36f),
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                ),
                                modifier = Modifier.graphicsLayer {
                                    rotationX = 32f
                                    scaleX = 0.86f
                                    scaleY = 0.84f
                                },
                            )
                        }
                        selectedLines.forEachIndexed { idx, line ->
                            val styleKind = idx % 3
                            val usePill = when (highlightStyle) {
                                FisheyeHighlightStyle.CUTOUT_PILL -> true
                                FisheyeHighlightStyle.ALTERNATING -> styleKind == 0 && selectedLines.size > 1
                                else -> false
                            }
                            val useUnderline = when (highlightStyle) {
                                FisheyeHighlightStyle.UNDERLINE -> true
                                FisheyeHighlightStyle.ALTERNATING -> styleKind == 1 && selectedLines.size > 1
                                else -> false
                            }
                            val useGlow = highlightStyle == FisheyeHighlightStyle.GLOW ||
                                (highlightStyle == FisheyeHighlightStyle.ALTERNATING && !usePill && !useUnderline)

                            Box(
                                modifier = Modifier.then(
                                    if (usePill) {
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(tintColor)
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    } else if (useUnderline) {
                                        Modifier.drawBehind {
                                            val stroke = 4.dp.toPx()
                                            drawLine(
                                                color = tintColor,
                                                start = Offset(0f, size.height - stroke * 0.25f),
                                                end = Offset(size.width, size.height - stroke * 0.25f),
                                                strokeWidth = stroke,
                                            )
                                        }
                                    } else Modifier
                                ),
                            ) {
                                BasicText(
                                    text = line,
                                    style = TextStyle(
                                        color = if (usePill) Color(0xFF0E1116) else tintColor,
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = activeFontSp.sp,
                                        lineHeight = (activeFontSp * 1.15f).sp,
                                        letterSpacing = (-0.4).sp,
                                        textAlign = TextAlign.Center,
                                        shadow = if (useGlow) {
                                            Shadow(
                                                color = tintColor.copy(alpha = 0.55f),
                                                offset = Offset.Zero,
                                                blurRadius = 22f,
                                            )
                                        } else null,
                                    ),
                                )
                            }
                        }
                        if (!nextContext.isNullOrBlank()) {
                            BasicText(
                                text = nextContext,
                                style = TextStyle(
                                    color = tintColor.copy(alpha = 0.36f),
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                ),
                                modifier = Modifier.graphicsLayer {
                                    rotationX = -32f
                                    scaleX = 0.86f
                                    scaleY = 0.84f
                                },
                            )
                        }
                    }
                }

                // Bottom BeatWave watermark
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.beatwave_logo),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "BeatWave",
                        color = Color.White.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.5.sp,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Multi-line selector controls (1–5 lines)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectorChip("+ Above", enabled = canAddAbove) { startIdx = (startIdx - 1).coerceAtLeast(0) }
                SelectorChip("+ Below", enabled = canAddBelow) { endIdx = (endIdx + 1).coerceAtMost(allLines.lastIndex) }
                if (selectedCount > 1) {
                    SelectorChip("Reset", enabled = true) {
                        startIdx = safeInitial
                        endIdx = safeInitial
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = Color.White)
                }
                Button(
                    enabled = !sharing,
                    onClick = {
                        sharing = true
                        scope.launch {
                            runCatching {
                                val bmp = cardLayer.toImageBitmap().asAndroidBitmap()
                                    .copy(Bitmap.Config.ARGB_8888, false)
                                val file = withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
                                    val outFile = File(dir, "beatwave_lyric_${System.currentTimeMillis()}.png")
                                    FileOutputStream(outFile).use { stream ->
                                        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                    }
                                    outFile
                                }
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.FileProvider",
                                    file,
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share lyric card"))
                            }.onFailure { err ->
                                Toast.makeText(context, "Could not share card: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                            sharing = false
                        }
                    },
                ) {
                    Text(if (sharing) "Preparing…" else "Share Card ($selectedCount)")
                }
            }
        }
    }
}

@Composable
private fun SelectorChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (enabled) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = if (enabled) 0.30f else 0.10f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = if (enabled) 0.96f else 0.38f),
        )
    }
}

private fun Modifier.drawWithCardLayer(
    layer: androidx.compose.ui.graphics.layer.GraphicsLayer,
): Modifier = drawWithContent {
    layer.record {
        this@drawWithContent.drawContent()
    }
    drawLayer(layer)
}
