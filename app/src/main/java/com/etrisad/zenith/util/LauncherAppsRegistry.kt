package com.etrisad.zenith.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Process-wide cache of launchable apps and home-screen (launcher) packages.
 *
 * Querying the package manager for every launchable app shows up as "Get installed apps" in the
 * Android privacy dashboard and costs battery (#126). Previously six places queried it on their
 * own schedules (some on every refresh). Everything now reads this cache, which is refreshed only
 * when an app is installed, removed or changed, with a long safety TTL for missed broadcasts.
 */
object LauncherAppsRegistry {

    data class Snapshot(
        /** Packages that have a launcher icon (CATEGORY_LAUNCHER). */
        val launchableApps: Set<String>,
        /** Every installed home-screen app (CATEGORY_HOME). */
        val homePackages: Set<String>,
        /** The home-screen app the user has set as default, if resolvable. */
        val defaultHomePackage: String?,
        val loadedAt: Long,
    )

    /** Safety net in case a package broadcast is missed. */
    private const val SNAPSHOT_TTL_MS = 6 * 60 * 60 * 1000L

    /** The default launcher can change without any package broadcast, so resolve it more often. */
    private const val DEFAULT_HOME_TTL_MS = 10 * 60 * 1000L

    @Volatile
    private var snapshot: Snapshot? = null

    @Volatile
    private var defaultHomeResolvedAt = 0L

    @Volatile
    private var receiverRegistered = false

    private val lock = Any()

    /** Returns the cached snapshot, loading it if absent or stale. Safe to call from any thread. */
    fun get(context: Context, now: Long = System.currentTimeMillis()): Snapshot {
        val current = snapshot
        if (current != null && now - current.loadedAt < SNAPSHOT_TTL_MS) {
            if (now - defaultHomeResolvedAt < DEFAULT_HOME_TTL_MS) return current
            return refreshDefaultHome(context, current, now)
        }
        synchronized(lock) {
            snapshot?.let { if (now - it.loadedAt < SNAPSHOT_TTL_MS) return it }
            return load(context.applicationContext, now).also {
                if (it.launchableApps.isEmpty()) return it // the package manager failed; ask again next time
                snapshot = it
                defaultHomeResolvedAt = now
            }
        }
    }

    /** Drops the cache; the next [get] reloads from the package manager. */
    fun invalidate() {
        snapshot = null
        defaultHomeResolvedAt = 0L
    }

    /** Registers a receiver that invalidates the cache when apps are installed or removed. */
    fun registerPackageChangeReceiver(context: Context) {
        if (receiverRegistered) return
        synchronized(lock) {
            if (receiverRegistered) return
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            try {
                ContextCompat.registerReceiver(
                    context.applicationContext,
                    object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) = invalidate()
                    },
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                receiverRegistered = true
            } catch (_: Exception) {
                // Fall back to TTL-based refresh.
            }
        }
    }

    private fun load(context: Context, now: Long): Snapshot {
        val pm = context.packageManager
        val launchable = try {
            pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).mapTo(HashSet()) { it.activityInfo.packageName }
        } catch (_: Exception) {
            emptySet()
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homes = try {
            pm.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL)
                .mapTo(HashSet()) { it.activityInfo.packageName }
        } catch (_: Exception) {
            emptySet()
        }
        return Snapshot(launchable, homes, resolveDefaultHome(context), now)
    }

    private fun refreshDefaultHome(context: Context, current: Snapshot, now: Long): Snapshot {
        val updated = current.copy(defaultHomePackage = resolveDefaultHome(context))
        snapshot = updated
        defaultHomeResolvedAt = now
        return updated
    }

    private fun resolveDefaultHome(context: Context): String? = try {
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
    } catch (_: Exception) {
        null
    }
}

/** Parts of Android itself that app lists keep apart from normal apps, even when they have an icon. */
fun isCoreSystemPackage(pkg: String): Boolean = pkg == "android" ||
    listOf(
        "com.android.settings", "com.android.systemui", "com.android.shell", "com.android.phone", "com.android.angle",
        "com.android.providers", "com.google.android.angle", "com.google.android.setupwizard"
    ).any { pkg.startsWith(it) } ||
    listOf("restore", "overlay", "documentsui").any { it in pkg }
