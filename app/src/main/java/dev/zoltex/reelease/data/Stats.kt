package dev.zoltex.reelease.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

data class Stats(
    val streakDays: Int,
    val longestStreak: Int,
    val totalBlocked: Int,
    val week: List<Int>,
    val todayIndex: Int,
    val pauseUntil: Long,
    val byHour: List<Int> = List(24) { 0 },
    val byApp: List<Pair<TargetApp, Int>> = emptyList(),
) {
    val savedMinutes: Int get() = totalBlocked * SECONDS_PER_REEL / 60
}

const val SECONDS_PER_REEL = 30
const val BREAKDOWN_DAYS = 30

fun streakDays(settings: Settings, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    if (settings.isPaused(now) || settings.streakStart == 0L) return 0
    val start = Instant.ofEpochMilli(settings.streakStart).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(start, today).toInt().coerceAtLeast(0)
}

class StatsRepository(private val settings: SettingsStore, private val dao: ReeleaseDao) {

    fun observe(): Flow<Stats> {
        SampleData.stats?.let { return flowOf(it) }
        val from = System.currentTimeMillis() - BREAKDOWN_DAYS * 24 * 3_600_000L
        return combine(settings.settings, dao.eventCount(), dao.eventsSince(from), clock()) { s, total, events, now ->
            compute(s, total, events, now)
        }
    }

    suspend fun current(): Stats = observe().first()

    suspend fun record(packageName: String, type: BlockType) {
        dao.insertEvent(BlockEvent(timestamp = System.currentTimeMillis(), packageName = packageName, type = type.key))
    }

    suspend fun recordPause(pause: PauseRecord) = dao.insertPause(pause)

    private fun compute(s: Settings, total: Int, events: List<EventStamp>, now: Long): Stats {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = IntArray(7)
        val hours = IntArray(24)
        val apps = mutableMapOf<TargetApp, Int>()
        val since = now - BREAKDOWN_DAYS * 24 * 3_600_000L
        events.forEach { event ->
            val time = Instant.ofEpochMilli(event.timestamp).atZone(zone)
            val day = ChronoUnit.DAYS.between(monday, time.toLocalDate()).toInt()
            if (day in 0..6) week[day]++
            if (event.timestamp >= since) {
                hours[time.hour]++
                TargetApp.of(event.packageName)?.let { apps[it] = (apps[it] ?: 0) + 1 }
            }
        }
        val streak = streakDays(s, now, zone)
        return Stats(
            streakDays = streak,
            longestStreak = maxOf(s.longestStreak, streak),
            totalBlocked = total,
            week = week.toList(),
            todayIndex = today.dayOfWeek.value - 1,
            pauseUntil = s.pauseUntil,
            byHour = hours.toList(),
            byApp = apps.toList().sortedByDescending { it.second },
        )
    }

    private fun clock(): Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }
}
