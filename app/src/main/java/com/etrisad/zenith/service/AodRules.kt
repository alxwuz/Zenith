package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.AodMode

/** When the always-on screen may light up. A screen that stays on costs battery, so "always" has limits; a Pomodoro was asked for just now. */
object AodRules {
    private const val LOW_BATTERY = 15

    fun mayShow(mode: AodMode, isPomodoro: Boolean, isBedtime: Boolean, batteryPercent: Int, isCharging: Boolean, isPowerSave: Boolean): Boolean {
        if (mode == AodMode.OFF) return false
        if (isPomodoro) return true
        if (mode != AodMode.ALWAYS || isBedtime) return false
        return isCharging || (batteryPercent > LOW_BATTERY && !isPowerSave)
    }
}
