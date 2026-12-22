package com.etrisad.zenith.data.local.database

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

data class LogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val level: Level,
    val tag: String,
    val message: String
) {
    enum class Level { D, I, W, E }

    fun format(): String =
        "${SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))} ${level.name} $tag: $message"
}

/** The newest [maxEntries] log lines, kept in memory for the developer pages and the diagnostic report. */
sealed class LogBuffer(private val name: String, private val maxEntries: Int, private val legend: String? = null) {
    private val entries = CopyOnWriteArrayList<LogEntry>()

    fun d(tag: String, message: String) = add(LogEntry(level = LogEntry.Level.D, tag = tag, message = message))
    fun w(tag: String, message: String) = add(LogEntry(level = LogEntry.Level.W, tag = tag, message = message))
    fun e(tag: String, message: String) = add(LogEntry(level = LogEntry.Level.E, tag = tag, message = message))

    private fun add(entry: LogEntry) {
        entries.add(entry)
        repeat(entries.size - maxEntries) { entries.removeAt(0) }
    }

    fun getAll(): List<LogEntry> = entries.toList()

    fun getFiltered(tag: String? = null, level: LogEntry.Level? = null): List<LogEntry> =
        entries.filter { (tag == null || it.tag == tag) && (level == null || it.level == level) }

    fun clear() = entries.clear()

    fun copyAll(): String = buildString {
        appendLine("=== Zenith $name Log Dump ===")
        appendLine("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
        appendLine("Entries: ${entries.size}")
        legend?.let(::appendLine)
        appendLine("==========================")
        entries.forEach { appendLine(it.format()) }
    }
}

object DbLogBuffer : LogBuffer("DB", 2_000)
object OverlayLogBuffer : LogBuffer("Overlay", 500)
object UsageGraphLogBuffer : LogBuffer(
    "Usage Graph", 500,
    "Legend: <date>:t=<shown bar total>,db=<database TOTAL or ->,sys=<system TOTAL or ->\n" +
        "        ,ZERO_BUT_SYS marks a bar showing 0 while system usage has data for that day"
)
