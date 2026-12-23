package com.etrisad.zenith.ui.viewmodel

enum class ShieldSortType {
    ALPHABETICAL, REMAINING_TIME
}

/** Limits with the least time left first; the ones that only count opens come last. */
fun runningOutFirst(shields: List<com.etrisad.zenith.data.local.entity.ShieldEntity>) =
    shields.sortedBy { if (it.timeLimitMinutes > 0) it.remainingTimeMillis else Long.MAX_VALUE }
