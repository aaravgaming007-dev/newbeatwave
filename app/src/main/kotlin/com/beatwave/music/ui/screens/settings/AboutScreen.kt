/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.beatwave.music.ui.utils.bounceClick
import com.beatwave.music.ui.utils.combinedBounceClick
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import com.beatwave.music.ui.ios.compat.AppTheme
import com.beatwave.music.ui.ios.compat.Surface
import com.beatwave.music.ui.ios.compat.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFArrowDownApp
import com.composables.sfsymbols.monochrome.SFChevronLeftForwardslashChevronRight
import com.composables.sfsymbols.monochrome.SFEllipsisBubble
import com.composables.sfsymbols.monochrome.SFHeart
import com.composables.sfsymbols.monochrome.SFInfoCircle
import com.composables.sfsymbols.monochrome.SFPersonCropCircleBadgeExclamationmark
import com.composables.sfsymbols.monochrome.SFTextDocument
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.beatwave.music.BuildConfig
import com.beatwave.music.LocalPlayerAwareWindowInsets
import com.beatwave.music.constants.DonationKofiUrl
import com.beatwave.music.constants.DonationUpiId
import com.beatwave.music.constants.DonationUpiUri
import com.beatwave.music.R
import com.beatwave.music.ui.component.IosSettingsGroup
import com.beatwave.music.ui.component.IosSettingsItem
import com.beatwave.music.ui.utils.backToMain
import com.beatwave.music.ui.utils.safeOpenUri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: (() -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val unknownString = stringResource(R.string.unknown)
    val playerConnection = com.beatwave.music.LocalPlayerConnection.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val (santaCapEnabled, onSantaCapEnabledChange) = com.beatwave.music.utils.rememberPreference(
        com.beatwave.music.constants.SantaCapEnabledKey,
        defaultValue = true,
    )
    val showSantaCap = santaCapEnabled && com.beatwave.music.ui.component.isChristmasSeason()
    var showSnowBurst by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(showSnowBurst) {
        if (showSnowBurst) {
            kotlinx.coroutines.delay(14_000L)
            showSnowBurst = false
        }
    }

    val cookieShape = MaterialShapes.Cookie7Sided.toShape()
    
    val installedDate = remember {
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val installTime = packageInfo.firstInstallTime
            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(installTime))
        } catch (_: Exception) {
            unknownString
        }
    }

    SettingsPage(
        navController = navController,
        title = stringResource(R.string.about),
        onBack = { onBack?.invoke() ?: navController.navigateUp() },
        pageColor = AppTheme.colorScheme.background,
        horizontalPadding = 16.dp,
    ) {
        if (showSnowBurst) {
            com.beatwave.music.ui.component.LyricsSnowflakesOverlay(
                modifier = Modifier.fillMaxWidth().height(260.dp),
                count = 42,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Official full-color BeatWave logo with soft ambient glow + seasonal Santa cap easter egg
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                colors = listOf(
                                    AppTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    androidx.compose.ui.graphics.Color.Transparent,
                                )
                            ),
                            shape = CircleShape,
                        )
                )
                com.beatwave.music.ui.component.BeatWaveLogoWithSantaCap(
                    size = 86.dp,
                    showSantaCap = showSantaCap,
                    onClick = {
                        showSnowBurst = true
                        com.beatwave.music.ui.component.playChristmasEasterEgg(context, playerConnection, scope)
                    },
                )
            }

            Text(
                text = "BeatWave",
                style = AppTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    letterSpacing = 1.sp
                ),
                color = AppTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "SOUND IN MOTION",
                style = AppTheme.typography.labelSmall.copy(letterSpacing = 3.sp),
                color = AppTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .border(
                        width = 1.5.dp,
                        color = AppTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.beatwave_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    contentScale = ContentScale.Crop,
                )

                Text(
                    text = "v${BuildConfig.VERSION_NAME} • ${stringResource(if (BuildConfig.IS_NIGHTLY) R.string.build_nightly else R.string.build_stable)}",
                    style = AppTheme.typography.titleMedium,
                    color = AppTheme.colorScheme.primary
                )
            }
        }
        
        // Developer Section
        IosSettingsGroup(
            title = stringResource(R.string.developer_section),
            items = listOf(
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFPersonCropCircleBadgeExclamationmark),
                    title = { Text(stringResource(R.string.developer_name)) },
                    description = { Text(stringResource(R.string.app_developer), color = AppTheme.colorScheme.primary) },
                    tintIcon = false,
                    iconShape = cookieShape,
                    onClick = { uriHandler.safeOpenUri(context, "https://github.com/vortexapps67") }
                )
            )
        )
        Spacer(modifier = Modifier.height(27.dp))

        // Community Section
        IosSettingsGroup(
            title = stringResource(R.string.community_section),
            items = listOf(
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFChevronLeftForwardslashChevronRight),
                    title = { Text(stringResource(R.string.github_repository)) },
                    description = { Text(stringResource(R.string.view_source_code)) },
                    onClick = { uriHandler.safeOpenUri(context, "https://github.com/beatlabs790/BeatWave") }
                ),
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFEllipsisBubble),
                    title = { Text(stringResource(R.string.discord_channel)) },
                    description = { Text(stringResource(R.string.join_discord)) },
                    onClick = { uriHandler.safeOpenUri(context, "https://discord.gg/spbuDTePSR") }
                )
            )
        )

        Spacer(modifier = Modifier.height(27.dp))

        // Support Section
        IosSettingsGroup(
            title = stringResource(R.string.support_section),
            items = listOf(
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFHeart),
                    title = { Text(stringResource(R.string.support_upi)) },
                    description = { Text(DonationUpiId) },
                    onClick = { uriHandler.safeOpenUri(context, DonationUpiUri) }
                ),
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFTextDocument),
                    title = { Text("The Story Of BeatWave — The Book") },
                    description = { Text("https://beatwavebook.vercel.app") },
                    onClick = { uriHandler.safeOpenUri(context, "https://beatwavebook.vercel.app") }
                ),
            )
        )
        Spacer(modifier = Modifier.height(27.dp))

        // App Information Section
        IosSettingsGroup(
            title = stringResource(R.string.app_info_section),
            items = listOf(
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFArrowDownApp),
                    title = { Text(stringResource(R.string.installed_date_title)) },
                    description = { Text(installedDate) }
                ),
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFInfoCircle),
                    title = { Text(stringResource(R.string.version_code)) },
                    description = { Text(BuildConfig.VERSION_CODE.toString()) }
                ),
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFTextDocument),
                    title = { Text(stringResource(R.string.license)) },
                    description = { Text("GPL-3.0 • Free Open Source Software") },
                    onClick = { uriHandler.safeOpenUri(context, "https://github.com/beatlabs790/BeatWave/blob/main/LICENSE") }
                ),
                IosSettingsItem(
                    icon = rememberVectorPainter(SfSymbols.Monochrome.SFInfoCircle),
                    title = { Text("Christmas Santa cap") },
                    description = { Text("Shows until Jan 20 • Tap logo for snow & music") },
                    trailingContent = {
                        com.beatwave.music.ui.ios.compat.Switch(
                            checked = santaCapEnabled,
                            onCheckedChange = onSantaCapEnabledChange,
                        )
                    },
                    onClick = { onSantaCapEnabledChange(!santaCapEnabled) },
                ),
            )
        )
        Spacer(modifier = Modifier.height(20.dp))
    
    }
}