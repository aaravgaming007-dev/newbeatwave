/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens.wrapped

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.beatwave.music.ui.ios.compat.Icon
import com.beatwave.music.ui.ios.compat.Text
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import java.text.NumberFormat

sealed class WrappedScreenType {
    object Welcome : WrappedScreenType()
    object MinutesTease : WrappedScreenType()
    object MinutesReveal : WrappedScreenType()
    object TotalSongs : WrappedScreenType()
    object TopSongReveal : WrappedScreenType()
    object Top5Songs : WrappedScreenType()
    object TotalArtists : WrappedScreenType()
    object TopArtistReveal : WrappedScreenType()
    object Top5Artists : WrappedScreenType()
    object TotalAlbums : WrappedScreenType()
    object TopAlbumReveal : WrappedScreenType()
    object Top5Albums : WrappedScreenType()
    object Playlist : WrappedScreenType()
    object Conclusion : WrappedScreenType()
}

private val SpotifyWrappedPages: List<WrappedScreenType> = listOf(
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

private data class WrappedTheme(
    val bgTop: Color,
    val bgBottom: Color,
    val accent: Color,
    val accent2: Color,
    val ink: Color,
    val inkMuted: Color,
)

private fun themeForPage(page: WrappedScreenType): WrappedTheme = when (page) {
    WrappedScreenType.Welcome -> WrappedTheme(
        bgTop = Color(0xFF19E68C), bgBottom = Color(0xFF121212),
        accent = Color(0xFFFF2E88), accent2 = Color(0xFFFFD60A),
        ink = Color(0xFF121212), inkMuted = Color(0xFF1E1E1E),
    )
    WrappedScreenType.MinutesTease -> WrappedTheme(
        bgTop = Color(0xFFFF2E88), bgBottom = Color(0xFF1E0A2E),
        accent = Color(0xFFD1F841), accent2 = Color(0xFF00E5FF),
        ink = Color.White, inkMuted = Color.White.copy(alpha = 0.80f),
    )
    WrappedScreenType.MinutesReveal -> WrappedTheme(
        bgTop = Color(0xFFD1F841), bgBottom = Color(0xFF0D2818),
        accent = Color(0xFF121212), accent2 = Color(0xFF1DB954),
        ink = Color(0xFF121212), inkMuted = Color(0xFF1A2E20),
    )
    WrappedScreenType.TotalSongs -> WrappedTheme(
        bgTop = Color(0xFF2B5CFF), bgBottom = Color(0xFF090D24),
        accent = Color(0xFFFF6A3D), accent2 = Color(0xFFFFD60A),
        ink = Color.White, inkMuted = Color.White.copy(alpha = 0.82f),
    )
    WrappedScreenType.TopSongReveal -> WrappedTheme(
        bgTop = Color(0xFFFF5C35), bgBottom = Color(0xFF1A080C),
        accent = Color(0xFFFFD60A), accent2 = Color(0xFFFF2E88),
        ink = Color.White, inkMuted = Color.White.copy(alpha = 0.82f),
    )
    WrappedScreenType.Top5Songs -> WrappedTheme(
        bgTop = Color(0xFF121212), bgBottom = Color(0xFF1A1025),
        accent = Color(0xFF1DB954), accent2 = Color(0xFFFF2E88),
        ink = Color.White, inkMuted = Color.White.copy(alpha = 0.72f),
    )
    WrappedScreenType.TotalArtists -> WrappedTheme(
        bgTop = Color(0xFF7B2EFF), bgBottom = Color(0xFF120624),
        accent = Color(0xFF00E5FF), accent2 = Color(0xFFD1F841),
        ink = Color.White, inkMuted = Color.White.copy(alpha = 0.80f),
    )
    WrappedScreenType.TopArtistReveal -> WrappedTheme(
        bgTop = Color(0xFF00D1FF), bgBottom = Color(0xFF061B29),
        accent = Color(0xFFFFD60A), accent2 = Color(0xFFFF2E88),
        ink = Color(0xFF0A0F14), inkMuted = Color(0xFF182836),
    )
    else -> WrappedTheme(
        bgTop = Color(0xFFFFD60A), bgBottom = Color(0xFF121212),
        accent = Color(0xFFFF2E88), accent2 = Color(0xFF1DB954),
        ink = Color(0xFF121212), inkMuted = Color(0xFF282828),
    )
}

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
    var isPaused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        manager.prepare()
    }

    LaunchedEffect(pageIndex, state.trackMap) {
        audioService.playTrack(state.trackMap[SpotifyWrappedPages[pageIndex]])
    }

    // Auto-advance like Spotify Wrapped stories (6.5s per slide, pauses while holding)
    LaunchedEffect(pageIndex, isPaused) {
        if (isPaused || pageIndex >= SpotifyWrappedPages.lastIndex) return@LaunchedEffect
        delay(6500L)
        if (pageIndex < SpotifyWrappedPages.lastIndex) pageIndex++
    }

    val currentPage = SpotifyWrappedPages[pageIndex]
    val theme = themeForPage(currentPage)
    val nf = remember { NumberFormat.getIntegerInstance() }
    val shareSummary: () -> Unit = {
        val text = buildString {
            append("My 2026 BeatWave Wrapped\n")
            append("${nf.format(state.totalMinutes)} minutes listened\n")
            append("${nf.format(state.uniqueSongCount)} songs • ${nf.format(state.uniqueArtistCount)} artists")
            state.topSongs.firstOrNull()?.let { append("\n#1 Song: ${it.title}") }
            state.topArtists.firstOrNull()?.let { append("\n#1 Artist: ${it.artist.name}") }
        }
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
        view.context.startActivity(Intent.createChooser(send, null))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom)))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.32f) {
                            if (pageIndex > 0) pageIndex--
                        } else {
                            if (pageIndex < SpotifyWrappedPages.lastIndex) pageIndex++ else onClose()
                        }
                    },
                )
            },
    ) {
        // Bold Spotify Wrapped geometric poster shapes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (pageIndex % 3) {
                0 -> {
                    val ribbon = Path().apply {
                        moveTo(-w * 0.1f, h * 0.72f)
                        lineTo(w * 1.1f, h * 0.48f)
                        lineTo(w * 1.1f, h * 0.62f)
                        lineTo(-w * 0.1f, h * 0.86f)
                        close()
                    }
                    drawPath(ribbon, color = theme.accent.copy(alpha = 0.28f))
                    drawCircle(
                        color = theme.accent2.copy(alpha = 0.24f),
                        radius = w * 0.42f,
                        center = Offset(w * 0.88f, h * 0.18f),
                    )
                }
                1 -> {
                    for (i in 0..4) {
                        drawCircle(
                            color = theme.accent.copy(alpha = 0.16f - i * 0.025f),
                            radius = w * (0.25f + i * 0.15f),
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = Stroke(width = 18.dp.toPx()),
                        )
                    }
                }
                else -> {
                    drawRect(
                        color = theme.accent.copy(alpha = 0.22f),
                        topLeft = Offset(0f, h * 0.78f),
                        size = Size(w * 0.55f, h * 0.28f),
                    )
                    drawCircle(
                        color = theme.accent2.copy(alpha = 0.28f),
                        radius = w * 0.30f,
                        center = Offset(w * 0.10f, h * 0.12f),
                    )
                }
            }
        }

        // Story progress bar + header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpotifyWrappedPages.indices.forEach { idx ->
                    val fill by animateFloatAsState(
                        targetValue = if (idx <= pageIndex) 1f else 0f,
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        label = "spBar",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(theme.ink.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(theme.ink),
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
                        contentDescription = "BeatWave",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Text(
                        text = "2026 Wrapped",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = theme.ink,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = if (isMuted) "Muted" else "Playing",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = theme.inkMuted,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { audioService.toggleMute() },
                    )
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = "Close",
                        tint = theme.ink,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onClose() },
                    )
                }
            }
        }

        // Slide body
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 14 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it / 16 })
            },
            label = "spSlide",
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 92.dp),
        ) { page ->
            when (page) {
                WrappedScreenType.Welcome -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF121212))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "BEATWAVE • 2026",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 2.sp,
                            color = Color(0xFF19E68C),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Your\nWrapped\nis here.",
                        fontWeight = FontWeight.Black,
                        fontSize = 54.sp,
                        lineHeight = 56.sp,
                        letterSpacing = (-1.5).sp,
                        color = theme.ink,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Tap right to dive into the songs, artists, and minutes that defined your year.",
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = theme.inkMuted,
                    )
                }

                WrappedScreenType.MinutesTease -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "You didn't just listen.",
                        fontWeight = FontWeight.Black,
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        color = theme.ink,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "You lived in your headphones.",
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = theme.accent,
                    )
                }

                WrappedScreenType.MinutesReveal -> {
                    val animatedMinutes by animateIntAsState(
                        targetValue = state.totalMinutes.toInt().coerceAtLeast(0),
                        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                        label = "minCount",
                    )
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("You spent", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = theme.inkMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = nf.format(animatedMinutes),
                            fontWeight = FontWeight.Black,
                            fontSize = 72.sp,
                            lineHeight = 74.sp,
                            letterSpacing = (-2).sp,
                            fontFamily = FontFamily.Monospace,
                            color = theme.ink,
                        )
                        Text(
                            text = "minutes",
                            fontWeight = FontWeight.Black,
                            fontSize = 44.sp,
                            color = theme.ink,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "That's ${nf.format((state.totalMinutes / 60L).coerceAtLeast(0))} hours of pure BeatWave.",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.inkMuted,
                        )
                    }
                }

                WrappedScreenType.TotalSongs -> {
                    val animatedSongs by animateIntAsState(
                        targetValue = state.uniqueSongCount.coerceAtLeast(0),
                        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                        label = "songCount",
                    )
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("You played", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = theme.inkMuted)
                        Text(
                            text = nf.format(animatedSongs),
                            fontWeight = FontWeight.Black,
                            fontSize = 74.sp,
                            lineHeight = 78.sp,
                            fontFamily = FontFamily.Monospace,
                            color = theme.accent2,
                        )
                        Text("different songs", fontWeight = FontWeight.Black, fontSize = 36.sp, color = theme.ink)
                        Spacer(Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.topSongs.take(4).forEach { song ->
                                AsyncImage(
                                    model = song.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
                                )
                            }
                        }
                    }
                }

                WrappedScreenType.TopSongReveal -> {
                    val top = state.topSongs.firstOrNull()
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(theme.accent)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Text("#1 TOP SONG", fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.5.sp, color = Color(0xFF121212))
                        }
                        Spacer(Modifier.height(20.dp))
                        AsyncImage(
                            model = top?.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(240.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(3.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = top?.title ?: "Keep playing",
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            textAlign = TextAlign.Center,
                            color = theme.ink,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = top?.artistName ?: "BeatWave",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = theme.inkMuted,
                        )
                        if (top != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "${nf.format(top.songCountListened)} plays",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = theme.accent,
                            )
                        }
                    }
                }

                WrappedScreenType.Top5Songs -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Top 5 Songs",
                            fontWeight = FontWeight.Black,
                            fontSize = 36.sp,
                            color = theme.ink,
                        )
                        Spacer(Modifier.height(20.dp))
                        state.topSongs.take(5).forEachIndexed { idx, song ->
                            SpotifyPosterRow(
                                rank = idx + 1,
                                title = song.title,
                                subtitle = song.artistName ?: "Unknown artist",
                                artUrl = song.thumbnailUrl,
                                badge = "${song.songCountListened} plays",
                                accent = if (idx == 0) theme.accent else Color.White.copy(alpha = 0.85f),
                                ink = theme.ink,
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }

                WrappedScreenType.TotalArtists -> {
                    val animatedArtists by animateIntAsState(
                        targetValue = state.uniqueArtistCount.coerceAtLeast(0),
                        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                        label = "artistCount",
                    )
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Your soundtrack came from", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = theme.inkMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = nf.format(animatedArtists),
                            fontWeight = FontWeight.Black,
                            fontSize = 76.sp,
                            lineHeight = 78.sp,
                            fontFamily = FontFamily.Monospace,
                            color = theme.accent2,
                        )
                        Text("artists", fontWeight = FontWeight.Black, fontSize = 42.sp, color = theme.ink)
                        Spacer(Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.topArtists.take(4).forEach { artist ->
                                AsyncImage(
                                    model = artist.artist.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, theme.accent, CircleShape),
                                )
                            }
                        }
                    }
                }

                WrappedScreenType.TopArtistReveal -> {
                    val top = state.topArtists.firstOrNull()
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF0A0F14))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Text("#1 TOP ARTIST", fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.5.sp, color = Color(0xFF00E5FF))
                        }
                        Spacer(Modifier.height(22.dp))
                        AsyncImage(
                            model = top?.artist?.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(220.dp)
                                .clip(CircleShape)
                                .border(4.dp, Color(0xFF0A0F14), CircleShape),
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = top?.artist?.name ?: "Keep listening",
                            fontWeight = FontWeight.Black,
                            fontSize = 36.sp,
                            textAlign = TextAlign.Center,
                            color = theme.ink,
                        )
                        if (top != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${top.songCount} tracks played",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = theme.inkMuted,
                            )
                        }
                    }
                }

                WrappedScreenType.Top5Artists -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF121212))
                                .padding(20.dp),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "BeatWave Wrapped",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                        color = Color(0xFFFFD60A),
                                    )
                                    Text(
                                        text = "2026",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White,
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                state.topArtists.take(5).forEachIndexed { idx, artist ->
                                    SpotifyPosterRow(
                                        rank = idx + 1,
                                        title = artist.artist.name,
                                        subtitle = "${artist.songCount} tracks",
                                        artUrl = artist.artist.thumbnailUrl,
                                        badge = "#${idx + 1}",
                                        accent = Color(0xFFFFD60A),
                                        ink = Color.White,
                                        roundArt = true,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "${nf.format(state.totalMinutes)} minutes listened",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF19E68C),
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF121212))
                                .clickable { shareSummary() },
                        ) {
                            Text(
                                text = "Share your Wrapped",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = Color(0xFFFFD60A),
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        // Bottom page counter
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = if (isPaused) "Paused" else "${pageIndex + 1} / ${SpotifyWrappedPages.size}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = theme.ink.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun SpotifyPosterRow(
    rank: Int,
    title: String,
    subtitle: String,
    artUrl: String?,
    badge: String,
    accent: Color,
    ink: Color,
    roundArt: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$rank",
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            fontFamily = FontFamily.Monospace,
            color = accent,
            modifier = Modifier.width(26.dp),
        )
        AsyncImage(
            model = artUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(if (roundArt) CircleShape else RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = ink.copy(alpha = 0.70f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = badge,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = accent,
        )
    }
}
