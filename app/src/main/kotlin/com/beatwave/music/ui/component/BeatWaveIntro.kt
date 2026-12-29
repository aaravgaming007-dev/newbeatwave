/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.R
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Text
import kotlinx.coroutines.delay

/**
 * BeatWave cold-start splash animation: springs in the BeatWave logo tile with a soft glow,
 * displays "BEATWAVE" and "SOUND IN MOTION" with hairline dividers and a loading progress bar,
 * then smoothly fades and scales out to reveal the live app underneath.
 *
 * Tap anywhere to dismiss early. Skipped outright when system animator scale is 0 (reduced motion).
 */
@Composable
fun BeatWaveIntro(onFinished: () -> Unit) {
    val context = LocalContext.current
    val currentOnFinished by rememberUpdatedState(onFinished)
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    var dismissed by remember { mutableStateOf(false) }
    val safeDismiss = remember {
        {
            if (!dismissed) {
                dismissed = true
                currentOnFinished()
            }
        }
    }

    var isVisible by remember { mutableStateOf(true) }
    var emblemEntered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            safeDismiss()
            return@LaunchedEffect
        }
        emblemEntered = true
        delay(850L)
        isVisible = false
        delay(450L)
        safeDismiss()
    }

    if (reducedMotion) return

    val alphaAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "splashAlpha",
        finishedListener = { if (!isVisible) safeDismiss() }
    )

    val scaleAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 1.15f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "splashScale"
    )

    val emblemScale by animateFloatAsState(
        targetValue = if (emblemEntered) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "emblemScale"
    )
    val emblemAlpha by animateFloatAsState(
        targetValue = if (emblemEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "emblemAlpha"
    )

    // Fills over the time the splash is on screen, so it reads as loading.
    val loadProgress by animateFloatAsState(
        targetValue = if (emblemEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "splashProgress"
    )

    val primary = AppTheme.colorScheme.primary
    val onBackground = AppTheme.colorScheme.onBackground

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = alphaAnim
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .background(AppTheme.colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isVisible = false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = emblemScale
                scaleY = emblemScale
                alpha = emblemAlpha
            }
        ) {
            val tileShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .shadow(
                        elevation = 28.dp,
                        shape = tileShape,
                        ambientColor = primary,
                        spotColor = primary
                    )
                    .clip(tileShape)
                    .background(Color.Black)
                    .border(1.5.dp, primary.copy(alpha = 0.7f), tileShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.beatwave_logo),
                    contentDescription = "BeatWave Logo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(Modifier.height(32.dp))

            Text(
                text = "BEATWAVE",
                style = AppTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
                color = onBackground
            )

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(28.dp).height(1.dp).background(primary.copy(alpha = 0.7f)))
                Text(
                    text = "SOUND IN MOTION",
                    style = AppTheme.typography.labelSmall,
                    letterSpacing = 3.sp,
                    color = onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                Box(Modifier.width(28.dp).height(1.dp).background(primary.copy(alpha = 0.7f)))
            }

            Spacer(Modifier.height(40.dp))

            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(onBackground.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(loadProgress)
                        .clip(CircleShape)
                        .background(primary)
                )
            }
        }
    }
}
