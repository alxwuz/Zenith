package com.etrisad.zenith.service

import java.time.LocalDate

/** Remembers which apps "auto quit" already closed today: the first time the app is closed, after that the block screen shows. */
class AutoQuitTracker(private val today: () -> LocalDate = LocalDate::now) {
    private val closed = mutableSetOf<String>()
    private var day: LocalDate? = null

    @Synchronized
    fun wasClosed(packageName: String): Boolean {
        startNewDayIfNeeded()
        return packageName in closed
    }

    @Synchronized
    fun markClosed(packageName: String) {
        startNewDayIfNeeded()
        closed.add(packageName)
    }

    private fun startNewDayIfNeeded() {
        val now = today()
        if (day != now) {
            closed.clear()
            day = now
        }
    }
}
