package com.etrisad.zenith.util

import java.time.LocalDate

object PomodoroStreak {
    fun nextStreak(currentStreak: Int, lastStreakDate: String, todayDate: String): Int {
        val current = currentStreak.coerceAtLeast(0)
        if (todayDate.isBlank()) return current
        if (lastStreakDate == todayDate) return current.coerceAtLeast(1)
        if (lastStreakDate.isBlank()) return 1
        val isConsecutive = runCatching {
            LocalDate.parse(todayDate).minusDays(1) == LocalDate.parse(lastStreakDate)
        }.getOrDefault(false)
        return if (isConsecutive) current + 1 else 1
    }

    fun effectiveStreak(currentStreak: Int, lastStreakDate: String, todayDate: String): Int {
        if (currentStreak <= 0 || lastStreakDate.isBlank() || todayDate.isBlank()) return 0
        if (lastStreakDate == todayDate) return currentStreak
        val activeYesterday = runCatching {
            LocalDate.parse(lastStreakDate) == LocalDate.parse(todayDate).minusDays(1)
        }.getOrDefault(false)
        return if (activeYesterday) currentStreak else 0
    }

    fun projectedStreak(currentStreak: Int, lastStreakDate: String, todayDate: String): Int {
        if (lastStreakDate == todayDate) return currentStreak.coerceAtLeast(0)
        return nextStreak(currentStreak, lastStreakDate, todayDate)
    }
}
