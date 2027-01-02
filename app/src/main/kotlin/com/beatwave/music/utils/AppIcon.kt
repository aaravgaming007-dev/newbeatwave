/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.beatwave.music.R
import com.beatwave.music.WelcomeActivity

/**
 * Launcher icon aliases; one is enabled at a time and the selection is mirrored in DataStore.
 * [previewRes] is the foreground layer shown over [R.color.ic_launcher_tile] in the picker.
 */
enum class AppIcon(
    val id: String,
    val alias: String,
    @DrawableRes val previewRes: Int,
    @StringRes val labelRes: Int,
    val isFullBleed: Boolean = false,
) {
    AURORA("aurora", ".LauncherAurora", R.drawable.ic_icon_aurora, R.string.app_icon_aurora, isFullBleed = true),
    CRIMSON("crimson", ".LauncherCrimson", R.drawable.ic_icon_crimson, R.string.app_icon_crimson, isFullBleed = true),
    SUNSET("sunset", ".LauncherSunset", R.drawable.ic_icon_sunset, R.string.app_icon_sunset, isFullBleed = true),
    ROYAL_VIOLET("royal_violet", ".LauncherRoyalViolet", R.drawable.ic_icon_royal_violet, R.string.app_icon_royal_violet, isFullBleed = true),
    EMERALD("emerald", ".LauncherEmerald", R.drawable.ic_icon_emerald, R.string.app_icon_emerald, isFullBleed = true),
    LIQUID_SILVER("liquid_silver", ".LauncherLiquidSilver", R.drawable.ic_icon_liquid_silver, R.string.app_icon_liquid_silver, isFullBleed = true),
    WHITE("white", ".LauncherWhite", R.drawable.ic_launcher_mono, R.string.app_icon_white, isFullBleed = true),
    AZURE("azure", ".LauncherAzure", R.drawable.ic_icon_azure, R.string.app_icon_azure, isFullBleed = true),
    SKY("sky", ".LauncherSky", R.drawable.ic_icon_sky, R.string.app_icon_sky, isFullBleed = true),
    TEAL("teal", ".LauncherTeal", R.drawable.ic_icon_teal, R.string.app_icon_teal, isFullBleed = true),
    SLATE("slate", ".LauncherSlate", R.drawable.ic_icon_slate, R.string.app_icon_slate, isFullBleed = true),
    SILVER("silver", ".LauncherSilver", R.drawable.ic_icon_silver, R.string.app_icon_silver, isFullBleed = true),
    PERIWINKLE(
        "periwinkle",
        ".LauncherPeriwinkle",
        R.drawable.ic_icon_periwinkle,
        R.string.app_icon_periwinkle,
        isFullBleed = true,
    ),
    VIOLET("violet", ".LauncherViolet", R.drawable.ic_icon_violet, R.string.app_icon_violet, isFullBleed = true),
    MIDNIGHT(
        "midnight",
        ".LauncherMidnight",
        R.drawable.ic_icon_midnight,
        R.string.app_icon_midnight,
        isFullBleed = true,
    ),
    MAUVE("mauve", ".LauncherMauve", R.drawable.ic_icon_mauve, R.string.app_icon_mauve, isFullBleed = true),
    ROSE("rose", ".LauncherRose", R.drawable.ic_icon_rose, R.string.app_icon_rose, isFullBleed = true),
    COPPER("copper", ".LauncherCopper", R.drawable.ic_icon_copper, R.string.app_icon_copper, isFullBleed = true),
    RUST("rust", ".LauncherRust", R.drawable.ic_icon_rust, R.string.app_icon_rust, isFullBleed = true),
    ;

    companion object {
        val DEFAULT = WHITE

        fun fromId(id: String?): AppIcon = entries.firstOrNull { it.id == id } ?: DEFAULT

        /** Enables the new alias before disabling the old one, keeping a launcher entry active. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                componentFor(context, icon),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            for (otherIcon in entries) {
                if (otherIcon == icon) continue
                pm.setComponentEnabledSetting(
                    componentFor(context, otherIcon),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }

        /** Aliases resolve against the namespace, which can differ from applicationId in debug builds. */
        private fun componentFor(context: Context, icon: AppIcon): ComponentName {
            val namespace = WelcomeActivity::class.java.name.substringBeforeLast('.')
            return ComponentName(context.packageName, namespace + icon.alias)
        }
    }
}
