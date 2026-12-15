package dev.zoltex.reelease.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class DmMode { SINGLE, BLOCK }

data class Settings(
    val language: String?,
    val onboardingDone: Boolean,
    val notificationAsked: Boolean,
    val streakStart: Long,
    val longestStreak: Int,
    val pauseUntil: Long,
    val igReelsTab: Boolean,
    val igExplore: Boolean,
    val igFeedReels: Boolean,
    val igFeedVideosOnly: Boolean,
    val igDmMode: DmMode,
    val youtube: Boolean,
    val tiktok: Boolean,
    val snapchat: Boolean,
    val facebook: Boolean,
    val changedApps: Set<TargetApp>,
) {
    fun isPaused(now: Long) = now < pauseUntil

    fun protects(app: TargetApp) = when (app) {
        TargetApp.INSTAGRAM -> igReelsTab || igExplore || igFeedReels
        TargetApp.YOUTUBE -> youtube
        TargetApp.TIKTOK -> tiktok
        TargetApp.SNAPCHAT -> snapchat
        TargetApp.FACEBOOK -> facebook
    }
}

class SettingsStore(context: Context) {
    private val store = context.dataStore

    val settings: Flow<Settings> = store.data.map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    suspend fun setLanguage(tag: String) = store.edit { it[LANGUAGE] = tag }

    suspend fun completeOnboarding() = store.edit { it[ONBOARDING_DONE] = true }

    suspend fun markNotificationAsked() = store.edit { it[NOTIFICATION_ASKED] = true }

    suspend fun ensureStreakStart(now: Long) = store.edit {
        if (it[STREAK_START] == null) it[STREAK_START] = now
    }

    suspend fun selectApps(selected: Set<TargetApp>) = store.edit {
        val instagram = TargetApp.INSTAGRAM in selected
        it[IG_REELS_TAB] = instagram
        it[IG_EXPLORE] = instagram
        it[IG_FEED_REELS] = instagram
        it[YOUTUBE] = TargetApp.YOUTUBE in selected
        it[TIKTOK] = TargetApp.TIKTOK in selected
        it[SNAPCHAT] = TargetApp.SNAPCHAT in selected
        it[FACEBOOK] = TargetApp.FACEBOOK in selected
    }

    suspend fun setAppEnabled(app: TargetApp, enabled: Boolean) = store.edit {
        when (app) {
            TargetApp.INSTAGRAM -> {
                it[IG_REELS_TAB] = enabled
                it[IG_EXPLORE] = enabled
                it[IG_FEED_REELS] = enabled
            }
            TargetApp.YOUTUBE -> it[YOUTUBE] = enabled
            TargetApp.TIKTOK -> it[TIKTOK] = enabled
            TargetApp.SNAPCHAT -> it[SNAPCHAT] = enabled
            TargetApp.FACEBOOK -> it[FACEBOOK] = enabled
        }
    }

    suspend fun markRecognized(app: TargetApp, version: Long) = store.edit {
        it[longPreferencesKey(VERIFIED_PREFIX + app.name)] = version
        it[intPreferencesKey(MISS_PREFIX + app.name)] = 0
        it[CHANGED_APPS] = (it[CHANGED_APPS] ?: emptySet()) - app.name
    }

    suspend fun recordUnrecognized(app: TargetApp, version: Long, threshold: Int): Boolean {
        var flagged = false
        store.edit {
            if (it[longPreferencesKey(VERIFIED_PREFIX + app.name)] == version) return@edit
            val changed = it[CHANGED_APPS] ?: emptySet()
            if (app.name in changed) return@edit
            val misses = (it[intPreferencesKey(MISS_PREFIX + app.name)] ?: 0) + 1
            it[intPreferencesKey(MISS_PREFIX + app.name)] = misses
            if (misses >= threshold) {
                it[CHANGED_APPS] = changed + app.name
                flagged = true
            }
        }
        return flagged
    }

    suspend fun dismissChanged(app: TargetApp) = store.edit {
        it[intPreferencesKey(MISS_PREFIX + app.name)] = 0
        it[CHANGED_APPS] = (it[CHANGED_APPS] ?: emptySet()) - app.name
    }

    suspend fun setInstagramReelsTab(on: Boolean) = store.edit { it[IG_REELS_TAB] = on }

    suspend fun setInstagramExplore(on: Boolean) = store.edit { it[IG_EXPLORE] = on }

    suspend fun setInstagramFeedReels(on: Boolean) = store.edit { it[IG_FEED_REELS] = on }

    suspend fun setInstagramFeedVideosOnly(on: Boolean) = store.edit { it[IG_FEED_VIDEOS_ONLY] = on }

    suspend fun setInstagramDmMode(mode: DmMode) = store.edit { it[IG_DM_MODE] = mode.name }

    suspend fun startPause(until: Long, longestStreak: Int) = store.edit {
        it[PAUSE_UNTIL] = until
        it[STREAK_START] = until
        it[LONGEST_STREAK] = longestStreak
    }

    suspend fun endPause() = store.edit { it[PAUSE_UNTIL] = 0L }

    suspend fun barColors(): Map<String, Int> = store.data.first().asMap()
        .filterKeys { it.name.startsWith(BAR_PREFIX) }
        .map { (key, value) -> key.name.removePrefix(BAR_PREFIX) to value as Int }
        .toMap()

    suspend fun saveBarColor(key: String, color: Int) = store.edit {
        it[intPreferencesKey(BAR_PREFIX + key)] = color
    }

    private fun Preferences.toSettings() = Settings(
        language = this[LANGUAGE],
        onboardingDone = this[ONBOARDING_DONE] ?: false,
        notificationAsked = this[NOTIFICATION_ASKED] ?: false,
        streakStart = this[STREAK_START] ?: 0L,
        longestStreak = this[LONGEST_STREAK] ?: 0,
        pauseUntil = this[PAUSE_UNTIL] ?: 0L,
        igReelsTab = this[IG_REELS_TAB] ?: true,
        igExplore = this[IG_EXPLORE] ?: true,
        igFeedReels = this[IG_FEED_REELS] ?: true,
        igFeedVideosOnly = this[IG_FEED_VIDEOS_ONLY] ?: false,
        igDmMode = this[IG_DM_MODE]?.let(DmMode::valueOf) ?: DmMode.SINGLE,
        youtube = this[YOUTUBE] ?: true,
        tiktok = this[TIKTOK] ?: true,
        snapchat = this[SNAPCHAT] ?: true,
        facebook = this[FACEBOOK] ?: true,
        changedApps = this[CHANGED_APPS].orEmpty().mapNotNull { name -> TargetApp.entries.firstOrNull { it.name == name } }.toSet(),
    )

    private companion object {
        const val BAR_PREFIX = "bar:"
        const val VERIFIED_PREFIX = "verified:"
        const val MISS_PREFIX = "miss:"
        val LANGUAGE = stringPreferencesKey("language")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val NOTIFICATION_ASKED = booleanPreferencesKey("notification_asked")
        val STREAK_START = longPreferencesKey("streak_start")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val PAUSE_UNTIL = longPreferencesKey("pause_until")
        val IG_REELS_TAB = booleanPreferencesKey("ig_reels_tab")
        val IG_EXPLORE = booleanPreferencesKey("ig_explore")
        val IG_FEED_REELS = booleanPreferencesKey("ig_feed_reels")
        val IG_FEED_VIDEOS_ONLY = booleanPreferencesKey("ig_feed_videos_only")
        val IG_DM_MODE = stringPreferencesKey("ig_dm_mode")
        val YOUTUBE = booleanPreferencesKey("youtube")
        val TIKTOK = booleanPreferencesKey("tiktok")
        val SNAPCHAT = booleanPreferencesKey("snapchat")
        val FACEBOOK = booleanPreferencesKey("facebook")
        val CHANGED_APPS = stringSetPreferencesKey("changed_apps")
    }
}
