/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.geometry.Offset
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
import com.beatwave.music.ui.ios.compat.Button
import com.beatwave.music.ui.ios.compat.Text
import com.beatwave.music.ui.ios.compat.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val SHARE_CARD_FISHEYE_SHADER = """
    uniform shader content;
    uniform float2 resolution;
    uniform float strength;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float2 centered = uv - 0.5;
        float aspect = resolution.x / max(resolution.y, 1.0);
        float2 p = float2(centered.x * aspect, centered.y);
        float r2 = dot(p, p);
        float factor = 1.0 + strength * r2 + (strength * 0.72) * r2 * r2;
        float2 warped = centered * factor + 0.5;
        if (warped.x <= 0.0 || warped.x >= 1.0 || warped.y <= 0.0 || warped.y >= 1.0) {
            return half4(0.0);
        }
        return content.eval(warped * resolution);
    }
"""

/**
 * Live Fisheye Lyric Share Card dialog:
 * Renders the selected lyric line with its neighboring context curved through the
 * real Fisheye lens effect over a blurred album-art backdrop + BeatWave watermark,
 * ready to share straight to Instagram/WhatsApp Stories.
 */
@Composable
fun FisheyeShareCardDialog(
    prevLine: String?,
    activeLine: String,
    nextLine: String?,
    songTitle: String,
    artistName: String,
    thumbnailUrl: String?,
    tintColor: Color,
    fontFamily: FontFamily,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }
    var lyricAreaSize by remember { mutableStateOf(IntSize.Zero) }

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
            shader.setFloatUniform("strength", 1.55f)
            AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        } else null
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // 9:16 Story Share Card (captured via rememberGraphicsLayer)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                    .graphicsLayer {
                        // Record this exact node for crisp PNG export.
                    }
                    .drawWithCardLayer(cardLayer),
            ) {
                // Blurred album art backdrop
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0E14))) {
                    if (!thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().blur(34.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.56f),
                                    0.5f to Color.Black.copy(alpha = 0.34f),
                                    1.0f to Color.Black.copy(alpha = 0.78f),
                                )
                            ),
                    )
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

                // Center curved Fisheye lyrics block (visible lens warp on the card!)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .onSizeChanged { lyricAreaSize = it }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            if (fisheyeEffect != null) renderEffect = fisheyeEffect
                        },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    ) {
                        if (!prevLine.isNullOrBlank()) {
                            BasicText(
                                text = prevLine,
                                style = TextStyle(
                                    color = tintColor.copy(alpha = 0.42f),
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    textAlign = TextAlign.Center,
                                ),
                                modifier = Modifier.graphicsLayer {
                                    rotationX = 28f
                                    scaleX = 0.88f
                                    scaleY = 0.86f
                                },
                            )
                        }
                        BasicText(
                            text = activeLine,
                            style = TextStyle(
                                color = tintColor,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 27.sp,
                                lineHeight = 31.sp,
                                letterSpacing = (-0.5).sp,
                                textAlign = TextAlign.Center,
                                shadow = Shadow(
                                    color = tintColor.copy(alpha = 0.45f),
                                    offset = Offset.Zero,
                                    blurRadius = 20f,
                                ),
                            ),
                        )
                        if (!nextLine.isNullOrBlank()) {
                            BasicText(
                                text = nextLine,
                                style = TextStyle(
                                    color = tintColor.copy(alpha = 0.42f),
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    textAlign = TextAlign.Center,
                                ),
                                modifier = Modifier.graphicsLayer {
                                    rotationX = -28f
                                    scaleX = 0.88f
                                    scaleY = 0.86f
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
                        .padding(bottom = 20.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.beatwave_logo),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "BeatWave",
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.6.sp,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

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
                    Text(if (sharing) "Preparing…" else "Share Card")
                }
            }
        }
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
