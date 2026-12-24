package com.etrisad.zenith.service

import android.content.ComponentName
import android.content.pm.PackageManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Tells a real page of an app from its toasts, pop-ups and keyboards. When a real page opens, the app is in front for sure,
 * and Zenith needs not ask the app about its windows: while an app still starts, it answers that question late.
 */
class ActivityWindows(private val packageManager: PackageManager) {
    private val known = ConcurrentHashMap<String, Boolean>()

    fun isActivity(packageName: String, className: String): Boolean {
        if (className.isEmpty()) return false
        if (known.size > 500) known.clear()
        return known.getOrPut("$packageName/$className") {
            try {
                packageManager.getActivityInfo(ComponentName(packageName, className), 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }
}
