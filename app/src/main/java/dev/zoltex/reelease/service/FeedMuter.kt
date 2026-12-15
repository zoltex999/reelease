package dev.zoltex.reelease.service

import android.content.Context
import android.media.AudioManager
import androidx.core.content.edit

class FeedMuter(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
    private var muted = prefs.getBoolean(MUTED, false)

    init {
        set(false)
    }

    fun set(mute: Boolean) {
        if (mute == muted) return
        if (mute) {
            if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) return
            prefs.edit(commit = true) { putBoolean(MUTED, true) }
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            muted = true
        } else {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            prefs.edit(commit = true) { putBoolean(MUTED, false) }
            muted = false
        }
    }

    private companion object {
        const val MUTED = "muted_by_reelease"
    }
}
