package com.etrisad.zenith.ui.viewmodel

enum class ShieldSortType {
    ALPHABETICAL, REMAINING_TIME
}

/** Limits with the least time left first. The ones that only count opens come later, and paused ones last. */
fun runningOutFirst(shields: List<com.etrisad.zenith.data.local.entity.ShieldEntity>) =
    shields.sortedBy { if (it.isPaused) Long.MAX_VALUE else if (it.timeLimitMinutes > 0) it.remainingTimeMillis else Long.MAX_VALUE - 1 }
