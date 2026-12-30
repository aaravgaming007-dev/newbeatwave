/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.R
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Icon
import com.beatwave.music.ui.ios.compat.Text
import org.koin.compose.koinInject
import java.text.NumberFormat

sealed class WrappedScreenType {
    object Welcome : WrappedScreenType()
    object MinutesTease : WrappedScreenType()
    object MinutesReveal : WrappedScreenType()
    object TotalSongs : WrappedScreenType()
    object TopSongReveal : WrappedScreenType()
    object Top5Songs : WrappedScreenType()
    object TotalAlbums : WrappedScreenType()
    object TopAlbumReveal : WrappedScreenType()
    object Top5Albums : WrappedScreenType()
    object TotalArtists : WrappedScreenType()
    object TopArtistReveal : WrappedScreenType()
    object Top5Artists : WrappedScreenType()
    object Playlist : WrappedScreenType()
    object Conclusion : WrappedScreenType()
}

private val BeatWaveWrappedPages: List<WrappedScreenType> = listOf(
    WrappedScreenType.Welcome,
    WrappedScreenType.MinutesTease,
    WrappedScreenType.MinutesReveal,
    WrappedScreenType.TotalSongs,
    WrappedScreenType.TopSongReveal,
    WrappedScreenType.Top5Songs,
    WrappedScreenType.TotalArtists,
    WrappedScreenType.TopArtistReveal,
    WrappedScreenType.Top5Artists,
)

@Composable
fun WrappedScreen(navController: NavController) {
    WrappedScreenContent(navController = navController)
}

@Composable
fun WrappedScreenContent(navController: NavController) {
    val onClose: () -> Unit = {
        navController.previousBackStackEntry?.savedStateHandle?.set("wrapped_seen", true)
        navController.popBackStack()
    }
    BackHandler(onBack = onClose)

    val manager = koinInject<WrappedManager>()
    val view = LocalView.current
    val audioService = remember { WrappedAudioService(view.context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        val window = (view.context as android.app.Activity).window
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> audioService.pause()
                Lifecycle.Event.ON_RESUME -> audioService.resume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioService.release()
        }
    }

    val state by manager.state.collectAsStateWithLifecycle()
    val isMuted by audioService.isMuted.collectAsStateWithLifecycle()
    var pageIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        manager.prepare()
    }

    LaunchedEffect(pageIndex, state.trackMap) {
        val current = BeatWaveWrappedPages[pageIndex]
        audioService.playTrack(state.trackMap[current])
    }

    val nf = remember { NumberFormat.getIntegerInstance() }
    val shareSummary: () -> Unit = {
        val text = buildString {
            append("My 2026 BeatWave Wrapped\n")
            append("${nf.format(state.totalMinutes)} minutes listened\n")
            append("${nf.format(state.uniqueSongCount)} songs • ${nf.format(state.uniqueArtistCount)} artists")
            state.topSongs.firstOrNull()?.let { append("\nTop song: ${it.title}") }
            state.topArtists.firstOrNull()?.let { append("\nTop artist: ${it.artist.name}") }
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, text)
        view.context.startActivity(android.content.Intent.createChooser(send, null))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (offset.x < size.width * 0.32f) {
                        if (pageIndex > 0) pageIndex--
                    } else {
                        if (pageIndex < BeatWaveWrappedPages.lastIndex) pageIndex++ else onClose()
                    }
                }
            },
    ) {
        // Subtle calm monochrome depth backdrop (artwork carries the color on reveal slides)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xFF141418),
                        0.5f to Color(0xFF0C0C0E),
                        1.0f to Color(0xFF070709),
                    )
                ),
        )

        // Top story progress bar + controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BeatWaveWrappedPages.indices.forEach { idx ->
                    val fill by animateFloatAsState(
                        targetValue = if (idx <= pageIndex) 1f else 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        label = "wrappedBar",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(Color.White),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.beatwave_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)),
                    )
                    Text(
                        text = "BeatWave Wrapped",
                        style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isMuted) "Muted" else "Audio on",
                        style = AppTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { audioService.toggleMute() },
                    )
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = "Close",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onClose() },
                    )
                }
            }
        }

        // Slide content
        AnimatedContent(
            targetState = BeatWaveWrappedPages[pageIndex],
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "wrappedSlide",
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 96.dp),
        ) { page ->
            when (page) {
                WrappedScreenType.Welcome -> CenteredWrappedStat(
                    kicker = "2026 in sound",
                    title = "Your BeatWave\nWrapped",
                    subtitle = "Tap right to step through your year",
                    logo = true,
                )
                WrappedScreenType.MinutesTease -> CenteredWrappedStat(
                    kicker = "Listening time",
                    title = "You stayed for\nthe whole set",
                    subtitle = "Here is how long you pressed play",
                )
                WrappedScreenType.MinutesReveal -> CenteredWrappedStat(
                    kicker = "Total minutes",
                    title = nf.format(state.totalMinutes),
                    subtitle = "About ${nf.format((state.totalMinutes / 60L).coerceAtLeast(0))} hours of music",
                    monoNumber = true,
                )
                WrappedScreenType.TotalSongs -> CenteredWrappedStat(
                    kicker = "Songs played",
                    title = nf.format(state.uniqueSongCount),
                    subtitle = "Unique tracks in your rotation",
                    monoNumber = true,
                )
                WrappedScreenType.TopSongReveal -> {
                    val top = state.topSongs.firstOrNull()
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Your top song", style = AppTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.68f))
                        Spacer(Modifier.height(20.dp))
                        AsyncImage(
                            model = top?.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = top?.title ?: "Keep listening",
                            style = AppTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = top?.artistName ?: "No top song yet",
                            style = AppTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                WrappedScreenType.Top5Songs -> {
                    val maxPlays = (state.topSongs.firstOrNull()?.songCountListened ?: 1).coerceAtLeast(1)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Top 5 songs", style = AppTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                        Spacer(Modifier.height(20.dp))
                        state.topSongs.take(5).forEachIndexed { i, item ->
                            WrappedRankedRow(
                                rank = i + 1,
                                title = item.title,
                                subtitle = item.artistName ?: "Unknown artist",
                                artUrl = item.thumbnailUrl,
                                value = "${item.songCountListened}",
                                ratio = item.songCountListened.toFloat() / maxPlays.toFloat(),
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
                WrappedScreenType.TotalArtists -> CenteredWrappedStat(
                    kicker = "Artists discovered",
                    title = nf.format(state.uniqueArtistCount),
                    subtitle = "Voices across your playlists",
                    monoNumber = true,
                )
                WrappedScreenType.TopArtistReveal -> {
                    val top = state.topArtists.firstOrNull()
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Your top artist", style = AppTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.68f))
                        Spacer(Modifier.height(20.dp))
                        AsyncImage(
                            model = top?.artist?.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(200.dp)
                                .clip(CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = top?.artist?.name ?: "Keep listening",
                            style = AppTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                WrappedScreenType.Top5Artists -> {
                    val maxSongs = (state.topArtists.firstOrNull()?.songCount ?: 1).coerceAtLeast(1)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Top 5 artists", style = AppTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                        Spacer(Modifier.height(20.dp))
                        state.topArtists.take(5).forEachIndexed { i, item ->
                            WrappedRankedRow(
                                rank = i + 1,
                                title = item.artist.name,
                                subtitle = "${item.songCount} tracks",
                                artUrl = item.artist.thumbnailUrl,
                                value = "${item.songCount}",
                                ratio = item.songCount.toFloat() / maxSongs.toFloat(),
                                roundArt = true,
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                        Spacer(Modifier.height(24.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .clickable { shareSummary() },
                        ) {
                            Text(
                                text = "Share Wrapped",
                                style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.Black,
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        // Bottom hint
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "${pageIndex + 1} / ${BeatWaveWrappedPages.size}",
                style = AppTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = Color.White.copy(alpha = 0.50f),
            )
        }
    }
}

@Composable
private fun CenteredWrappedStat(
    kicker: String,
    title: String,
    subtitle: String,
    logo: Boolean = false,
    monoNumber: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (logo) {
            Image(
                painter = painterResource(R.drawable.beatwave_logo),
                contentDescription = "BeatWave",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp)),
            )
            Spacer(Modifier.height(24.dp))
        }
        Text(
            text = kicker,
            style = AppTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.65f),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = AppTheme.typography.displayMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (monoNumber) FontFamily.Monospace else FontFamily.Default,
                fontSize = if (monoNumber) 52.sp else 36.sp,
                lineHeight = if (monoNumber) 56.sp else 42.sp,
            ),
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = subtitle,
            style = AppTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WrappedRankedRow(
    rank: Int,
    title: String,
    subtitle: String,
    artUrl: String?,
    value: String,
    ratio: Float,
    roundArt: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$rank",
                style = AppTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                color = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.width(22.dp),
            )
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(if (roundArt) CircleShape else RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = AppTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = AppTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, style = AppTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), color = Color.White.copy(alpha = 0.85f))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0.05f, 1f))
                    .background(Color.White.copy(alpha = 0.78f)),
            )
        }
    }
}
