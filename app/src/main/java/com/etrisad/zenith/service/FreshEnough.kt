package com.etrisad.zenith.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps numbers that take long to add up. The first time of a day it waits for them; later it lets the caller go on with
 * the last ones and adds up new ones in the background, so a block screen never waits for statistics.
 */
class FreshEnough(private val maxAgeMillis: Long, private val scope: CoroutineScope, private val load: () -> Unit) {
    private val lock = Any()
    private val isLoading = AtomicBoolean(false)
    @Volatile private var day: String? = null
    @Volatile private var loadedAt = 0L
    @Volatile private var timesForgotten = 0

    fun ensure(today: String, now: Long, hasNumbers: Boolean = true, onFresh: () -> Unit = {}) {
        if (day != today || !hasNumbers) {
            synchronized(lock) { if (day != today || !hasNumbers) run(today, now) }
        } else if (now - loadedAt > maxAgeMillis && isLoading.compareAndSet(false, true)) {
            scope.launch {
                try {
                    synchronized(lock) { run(today, now) }
                    onFresh()
                } finally {
                    isLoading.set(false)
                }
            }
        }
    }

    /** The old numbers are wrong, for example because another app counts now. */
    fun forget() {
        timesForgotten++
        day = null
    }

    private fun run(today: String, now: Long) {
        val before = timesForgotten
        load()
        day = today.takeIf { before == timesForgotten }
        loadedAt = now
    }
}
