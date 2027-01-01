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
    WHITE("white", ".LauncherWhite", R.mipmap.ic_launcher_foreground, R.string.app_icon_white),
    AZURE("azure", ".LauncherAzure", R.mipmap.ic_launcher_foreground, R.string.app_icon_azure),
    SKY("sky", ".LauncherSky", R.mipmap.ic_launcher_foreground, R.string.app_icon_sky),
    TEAL("teal", ".LauncherTeal", R.mipmap.ic_launcher_foreground, R.string.app_icon_teal),
    SLATE("slate", ".LauncherSlate", R.mipmap.ic_launcher_foreground, R.string.app_icon_slate),
    SILVER("silver", ".LauncherSilver", R.mipmap.ic_launcher_foreground, R.string.app_icon_silver),
    PERIWINKLE(
        "periwinkle",
        ".LauncherPeriwinkle",
        R.mipmap.ic_launcher_foreground,
        R.string.app_icon_periwinkle,
    ),
    VIOLET("violet", ".LauncherViolet", R.mipmap.ic_launcher_foreground, R.string.app_icon_violet),
    MIDNIGHT(
        "midnight",
        ".LauncherMidnight",
        R.mipmap.ic_launcher_foreground,
        R.string.app_icon_midnight,
    ),
    MAUVE("mauve", ".LauncherMauve", R.mipmap.ic_launcher_foreground, R.string.app_icon_mauve),
    ROSE("rose", ".LauncherRose", R.mipmap.ic_launcher_foreground, R.string.app_icon_rose),
    COPPER("copper", ".LauncherCopper", R.mipmap.ic_launcher_foreground, R.string.app_icon_copper),
    RUST("rust", ".LauncherRust", R.mipmap.ic_launcher_foreground, R.string.app_icon_rust),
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
