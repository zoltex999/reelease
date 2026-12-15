package dev.zoltex.reelease.data

import dev.zoltex.reelease.BuildConfig
import java.time.LocalDate

object SampleData {
    val stats: Stats? = if (BuildConfig.SAMPLE_DATA) {
        Stats(
            streakDays = 6,
            longestStreak = 11,
            totalBlocked = 214,
            week = listOf(52, 41, 38, 29, 24, 18, 12),
            todayIndex = LocalDate.now().dayOfWeek.value - 1,
            pauseUntil = 0L,
            byHour = listOf(1, 0, 0, 0, 0, 0, 1, 3, 6, 4, 3, 5, 9, 7, 4, 5, 8, 11, 14, 18, 22, 26, 19, 8),
            byApp = listOf(TargetApp.INSTAGRAM to 98, TargetApp.YOUTUBE to 61, TargetApp.TIKTOK to 22, TargetApp.SNAPCHAT to 13),
        )
    } else {
        null
    }
}
