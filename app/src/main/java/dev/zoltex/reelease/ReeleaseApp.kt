package dev.zoltex.reelease

import android.app.Application
import android.content.Context
import androidx.room.Room
import dev.zoltex.reelease.data.ReeleaseDatabase
import dev.zoltex.reelease.data.SettingsStore
import dev.zoltex.reelease.data.StatsRepository
import dev.zoltex.reelease.pause.Notifications
import dev.zoltex.reelease.pause.Schedules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReeleaseApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { SettingsStore(this) }
    val database by lazy { Room.databaseBuilder(this, ReeleaseDatabase::class.java, "reelease.db").build() }
    val stats by lazy { StatsRepository(settings, database.dao()) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        Schedules.scheduleMidnight(this)
        Schedules.scheduleServiceCheck(this)
        scope.launch { settings.ensureStreakStart(System.currentTimeMillis()) }
    }
}

val Context.app: ReeleaseApp get() = applicationContext as ReeleaseApp
