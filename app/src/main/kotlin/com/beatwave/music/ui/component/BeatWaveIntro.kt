/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.beatwave.music.R
import kotlinx.coroutines.delay

/**
 * BeatWave cold-start video intro (`R.raw.beatwave_intro`):
 * Plays centered and aspect-fit on pure black (no logo cropping), muted so it never takes
 * audio focus from music playback. Tap anywhere to skip. Smoothly fades out on completion.
 * Skipped outright when system animator scale is 0 (reduced motion).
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

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            safeDismiss()
            return@LaunchedEffect
        }
        // Safety ceiling so startup can never hang if video playback stalls or errors.
        delay(8_000L)
        isVisible = false
    }

    if (reducedMotion) return

    val alphaAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "splashVideoAlpha",
        finishedListener = { if (!isVisible) safeDismiss() },
    )

    val videoUri = remember(context.packageName) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.beatwave_intro}")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaAnim }
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                isVisible = false
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    val videoView = VideoView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            Gravity.CENTER,
                        )
                        setZOrderOnTop(false)
                        setVideoURI(videoUri)
                        setOnPreparedListener { mp ->
                            mp.setVolume(0f, 0f)
                            mp.isLooping = false
                            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                            start()
                        }
                        setOnCompletionListener {
                            isVisible = false
                        }
                        setOnErrorListener { _, _, _ ->
                            isVisible = false
                            true
                        }
                    }
                    addView(videoView)
                }
            },
            onRelease = { container ->
                val videoView = container.getChildAt(0) as? VideoView
                runCatching { videoView?.stopPlayback() }
            },
        )
    }
}
