package dev.zoltex.reelease.pause

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import dev.zoltex.reelease.MainActivity
import dev.zoltex.reelease.R
import dev.zoltex.reelease.app
import dev.zoltex.reelease.data.Locales
import dev.zoltex.reelease.data.PauseRecord
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.data.streakDays
import dev.zoltex.reelease.service.ReeleaseService
import dev.zoltex.reelease.widget.Widgets
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PauseController {
    val durations = listOf(5, 15, 30, 60)
    const val MIN_REASON_LENGTH = 40

    suspend fun start(context: Context, minutes: Int, reason: String) {
        val app = context.app
        val now = System.currentTimeMillis()
        val until = now + minutes * 60_000L
        val settings = app.settings.current()
        app.settings.startPause(until, maxOf(settings.longestStreak, streakDays(settings, now)))
        app.stats.recordPause(PauseRecord(startedAt = now, durationMinutes = minutes, reason = reason))
        Schedules.schedulePauseEnd(context, until)
        Widgets.updateAll(context)
    }

    suspend fun finishIfDue(context: Context) {
        val settings = context.app.settings.current()
        if (settings.pauseUntil == 0L) return
        if (settings.isPaused(System.currentTimeMillis())) {
            Schedules.schedulePauseEnd(context, settings.pauseUntil)
            return
        }
        context.app.settings.endPause()
        Notifications.protectionBack(context, settings.language)
        Widgets.updateAll(context)
    }
}

object Schedules {
    fun schedulePauseEnd(context: Context, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = broadcast(context, PauseEndReceiver::class.java, 1)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    fun scheduleMidnight(context: Context) {
        val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, next, broadcast(context, MidnightReceiver::class.java, 2))
    }

    fun scheduleServiceCheck(context: Context) {
        context.getSystemService(AlarmManager::class.java).setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_HOUR,
            AlarmManager.INTERVAL_HOUR,
            broadcast(context, ServiceCheckReceiver::class.java, 3),
        )
    }

    private fun broadcast(context: Context, receiver: Class<out BroadcastReceiver>, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, receiver),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

object Notifications {
    private const val CHANNEL = "protection"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.notify_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canPost(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private const val ID_BACK = 1
    private const val ID_SERVICE_OFF = 2
    private const val ID_APP_CHANGED = 10

    fun protectionBack(context: Context, language: String?) {
        val localized = Locales.wrap(context, language)
        post(context, ID_BACK, localized.getString(R.string.notify_back), null, openApp(context))
    }

    fun appChanged(context: Context, app: TargetApp, language: String?) {
        val localized = Locales.wrap(context, language)
        val name = localized.getString(app.label)
        post(
            context,
            ID_APP_CHANGED + app.ordinal,
            localized.getString(R.string.notify_app_changed_title, name),
            localized.getString(R.string.notify_app_changed_body),
            openApp(context),
        )
    }

    fun serviceOff(context: Context, language: String?, stalled: Boolean) {
        val localized = Locales.wrap(context, language)
        val settings = PendingIntent.getActivity(
            context,
            1,
            Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        post(
            context,
            ID_SERVICE_OFF,
            localized.getString(R.string.home_service_off),
            localized.getString(if (stalled) R.string.notify_service_stalled_body else R.string.notify_service_off_body),
            settings,
        )
    }

    fun cancelServiceOff(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_SERVICE_OFF)
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, title: String, body: String?, intent: PendingIntent) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_flower)
            .setContentTitle(title)
            .apply { if (body != null) setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body)) }
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

object ServiceCheck {
    private const val PREFS = "service_check"
    private const val NOTIFIED = "notified"
    private const val BOOT_GRACE_MS = 3 * 60_000L
    private const val BIND_WAIT_MS = 5_000L

    suspend fun run(context: Context) {
        val settings = context.app.settings.current()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!settings.onboardingDone) return
        val enabled = isEnabled(context)
        if (enabled && !ReeleaseService.isRunning.value) {
            if (SystemClock.elapsedRealtime() < BOOT_GRACE_MS) return
            delay(BIND_WAIT_MS)
        }
        if (enabled && ReeleaseService.isRunning.value) {
            prefs.edit { putBoolean(NOTIFIED, false) }
            Notifications.cancelServiceOff(context)
            return
        }
        if (prefs.getBoolean(NOTIFIED, false)) return
        prefs.edit { putBoolean(NOTIFIED, true) }
        Notifications.serviceOff(context, settings.language, stalled = enabled)
    }

    fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java)
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            val info = it.resolveInfo.serviceInfo
            info.packageName == context.packageName && info.name == ReeleaseService::class.java.name
        }
    }
}

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

class PauseEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync { PauseController.finishIfDue(context) }
}

class MidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync {
        Schedules.scheduleMidnight(context)
        Widgets.updateAll(context)
        ServiceCheck.run(context)
    }
}

class ServiceCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync { ServiceCheck.run(context) }
}

class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        runAsync {
            PauseController.finishIfDue(context)
            Schedules.scheduleMidnight(context)
            Schedules.scheduleServiceCheck(context)
            Widgets.updateAll(context)
        }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
