package dev.zoltex.reelease.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import dev.zoltex.reelease.app
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.pause.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class AppHealth(private val context: Context, private val scope: CoroutineScope) {
    private class Session(val app: TargetApp, val packageName: String, val startedAt: Long) {
        var checked = false
        var recognized = false
    }

    private var session: Session? = null

    val needsAnchor: Boolean
        get() = session?.let { it.checked && !it.recognized } ?: false

    fun onForeground(app: TargetApp?, packageName: String?) {
        finish()
        session = if (app != null && packageName != null) Session(app, packageName, SystemClock.elapsedRealtime()) else null
    }

    fun onChecked() {
        session?.checked = true
    }

    fun onRecognized() {
        val current = session ?: return
        if (current.recognized) return
        current.recognized = true
        val version = version(current.packageName) ?: return
        scope.launch { context.app.settings.markRecognized(current.app, version) }
    }

    fun finish() {
        val ended = session ?: return
        session = null
        if (!ended.checked || ended.recognized) return
        if (SystemClock.elapsedRealtime() - ended.startedAt < MIN_SESSION_MS) return
        val version = version(ended.packageName) ?: return
        scope.launch {
            val store = context.app.settings
            if (store.recordUnrecognized(ended.app, version, MISS_THRESHOLD)) {
                Notifications.appChanged(context, ended.app, store.current().language)
            }
        }
    }

    private fun version(packageName: String): Long? = try {
        context.packageManager.getPackageInfo(packageName, 0).longVersionCode
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        const val MIN_SESSION_MS = 20_000L
        const val MISS_THRESHOLD = 3
    }
}
