package dev.zoltex.reelease.data

import android.content.pm.PackageManager
import androidx.annotation.StringRes
import dev.zoltex.reelease.R

enum class TargetApp(val packages: List<String>, @StringRes val label: Int) {
    INSTAGRAM(listOf("com.instagram.android"), R.string.app_instagram),
    YOUTUBE(listOf("com.google.android.youtube"), R.string.app_youtube),
    TIKTOK(listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), R.string.app_tiktok),
    SNAPCHAT(listOf("com.snapchat.android"), R.string.app_snapchat),
    FACEBOOK(listOf("com.facebook.katana"), R.string.app_facebook);

    fun installedPackage(pm: PackageManager): String? = packages.firstOrNull { pkg ->
        try {
            pm.getApplicationInfo(pkg, 0).enabled
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    companion object {
        fun of(packageName: CharSequence?): TargetApp? {
            val name = packageName?.toString() ?: return null
            return entries.firstOrNull { name in it.packages }
        }
    }
}

enum class BlockType(val key: String) {
    IG_FEED_REEL("ig_feed_reel"),
    IG_EXPLORE("ig_explore"),
    IG_DM_SWIPE("ig_dm_swipe"),
    YT_SHORT("yt_short"),
    YT_SWIPE("yt_swipe"),
    TT_FEED("tt_feed"),
    TT_DM_SWIPE("tt_dm_swipe"),
    SNAP_SPOTLIGHT("snap_spotlight"),
    FB_REEL("fb_reel"),
    TAB_TAP("tab_tap"),
}
