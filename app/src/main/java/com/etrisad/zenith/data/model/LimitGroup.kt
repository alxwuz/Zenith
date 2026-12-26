package com.etrisad.zenith.data.model

import androidx.annotation.Keep

/** Several apps that share one time a day, like all social apps together. */
@Keep
data class LimitGroup(val id: Long, val name: String, val packages: Set<String>, val minutes: Int) {
    /** [usedToday] is the time of every app today, in milliseconds. */
    fun used(usedToday: Map<String, Long>): Long = packages.sumOf { usedToday[it] ?: 0L }

    fun isUsedUp(usedToday: Map<String, Long>): Boolean = used(usedToday) >= minutes * 60_000L

    /** Rounded up, like every "left" in the app. */
    fun minutesLeft(usedToday: Map<String, Long>): Int = ((minutes * 60_000L - used(usedToday) + 59_999L) / 60_000L).toInt().coerceAtLeast(0)

    companion object {
        /** One with fewer is a normal limit. */
        const val FEWEST_APPS = 2

        fun parse(raw: String?): List<LimitGroup> = raw.orEmpty().split(";").mapNotNull { entry ->
            val parts = entry.split("|")
            val id = parts[0].toLongOrNull()
            val minutes = parts.getOrNull(1)?.toIntOrNull()
            val packages = parts.getOrNull(3)?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
            if (id == null || minutes == null || minutes <= 0 || packages.isEmpty()) null
            else LimitGroup(id, runCatching { java.net.URLDecoder.decode(parts[2], "UTF-8") }.getOrDefault(parts[2]), packages, minutes)
        }

        fun encode(groups: List<LimitGroup>): String =
            groups.joinToString(";") { "${it.id}|${it.minutes}|${java.net.URLEncoder.encode(it.name, "UTF-8")}|${it.packages.joinToString(",")}" }
    }
}

/** The group of this app with the least time left. */
fun List<LimitGroup>.tightestFor(packageName: String, usedToday: Map<String, Long>): LimitGroup? =
    filter { packageName in it.packages }.minByOrNull { it.minutesLeft(usedToday) }
