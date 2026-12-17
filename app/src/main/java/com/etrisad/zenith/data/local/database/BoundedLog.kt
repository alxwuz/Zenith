package com.etrisad.zenith.data.local.database

/** Thread-safe ring of the last [max] entries; adding is O(1) with no array copy. */
internal class BoundedLog<T>(private val max: Int) {
    private val items = ArrayDeque<T>(max)

    @Synchronized fun add(item: T) {
        if (items.size >= max) items.removeFirst()
        items.addLast(item)
    }

    @Synchronized fun snapshot(): List<T> = items.toList()

    @Synchronized fun clear() = items.clear()
}
