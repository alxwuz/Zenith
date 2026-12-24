package com.etrisad.zenith.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.etrisad.zenith.ui.components.overlay.BedtimeOverlayContent
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.ui.components.overlay.PomodoroBreakContent
import com.etrisad.zenith.ui.components.overlay.InterceptOverlayContent
import com.etrisad.zenith.ui.components.overlay.ScheduleOverlayContent
import com.etrisad.zenith.ui.components.overlay.WindDownOverlayContent
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.theme.ZenithTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class InterceptOverlayManager(
    private val context: Context,
    private val preferencesRepository: com.etrisad.zenith.data.preferences.UserPreferencesRepository
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val managerScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var overlayUsageState: androidx.compose.runtime.MutableState<Pair<Long, Long>>? = null
    private val sharedPrefs = MutableStateFlow<com.etrisad.zenith.data.preferences.UserPreferences?>(null)
    private var recreateOverlay: (() -> Unit)? = null
    private var overlayWindowParams: WindowManager.LayoutParams? = null
    private val launchablePackageCache = HashMap<String, Boolean>()

    init {
        managerScope.launch {
            preferencesRepository.userPreferencesFlow.collectLatest { sharedPrefs.value = it }
        }
    }

    companion object {
        private const val TAG = "InterceptOverlayManager"
        @Volatile
        var isShowing = false
        private var overlayView: ComposeView? = null
        private var lifecycleOwner: MyLifecycleOwner? = null
        private var viewModelStore: ViewModelStore? = null
        @Volatile
        var currentPackage: String? = null
        @Volatile
        var isScheduleOverlayShowing: Boolean = false
        @Volatile
        private var launcherHideJob: kotlinx.coroutines.Job? = null
        private const val LAUNCHER_CHECKS = 15
        private const val LAUNCHER_CHECK_MS = 80L

        val SYSTEM_UI_PACKAGES = setOf(
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.google.android.packageinstaller",
            "com.android.settings",
            "com.samsung.android.systemui",
            "com.miui.systemui",
            "com.huawei.systemui",
            "com.oppo.systemui",
            "com.coloros.safecenter",
            "com.vivo.systemui",
            "com.oneplus.twspackage",
            "com.android.incallui"
        )
        fun isSystemUiPackage(packageName: String): Boolean = packageName in SYSTEM_UI_PACKAGES
        private var keyboardPackages = emptySet<String>()
        private var lastKeyboardRefreshTime = 0L

        @Volatile
        var activeInstance: InterceptOverlayManager? = null
            private set

    }

    fun showOverlay(
        packageName: String,
        appName: String,
        shield: com.etrisad.zenith.data.local.entity.ShieldEntity,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        onAllowUse: (Int, Boolean) -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            cancelPendingLauncherHide()
            if (isShowing && currentPackage == packageName) return
            if (isShowing && isScheduleOverlayShowing) return
            
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showOverlay(packageName, appName, shield, totalUsageToday, totalGlobalUsageToday, onAllowUse, onCloseApp)
                }
                return
            }

            if (overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            isScheduleOverlayShowing = false
            currentPackage = packageName
        }

        OverlayLogBuffer.d("OverlayMgr", "showOverlay: $packageName (shield=$shield)")

        recreateOverlay = {
            showOverlay(packageName, appName, shield, totalUsageToday, totalGlobalUsageToday, onAllowUse, onCloseApp)
        }

        val usageState = androidx.compose.runtime.mutableStateOf(Pair(totalUsageToday, totalGlobalUsageToday))
        overlayUsageState = usageState

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)
            
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPrefs?.dynamicColor ?: false,
                ) {
                    val (usage, globalUsage) = usageState.value
                    Box(modifier = Modifier.fillMaxSize()) {
                        InterceptOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            shield = shield,
                            totalUsageToday = usage,
                            totalGlobalUsageToday = globalUsage,
                            preferences = userPrefs,
                            onAllowUse = allow@{ minutes, isEmergency ->
                                if (isAnswered(packageName)) return@allow
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            },
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
        OverlayLogBuffer.d("OverlayMgr", "showOverlay SUCCESS: $packageName")
        ShieldLatencyTracker.onShown(packageName, shield.type.name)
    }

    fun showScheduleOverlay(
        packageName: String,
        appName: String,
        schedule: com.etrisad.zenith.data.local.entity.ScheduleEntity,
        totalGlobalUsageToday: Long,
        onAllowUse: (Int, Boolean) -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && isScheduleOverlayShowing && currentPackage == packageName) return
            
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showScheduleOverlay(packageName, appName, schedule, totalGlobalUsageToday, onAllowUse, onCloseApp)
                }
                return
            }
            
            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)
            
            isShowing = true
            isScheduleOverlayShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showScheduleOverlay(packageName, appName, schedule, totalGlobalUsageToday, onAllowUse, onCloseApp)
        }

        val usageState = androidx.compose.runtime.mutableStateOf(Pair(0L, totalGlobalUsageToday))
        overlayUsageState = usageState

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lOwner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = vStore
            })
            setViewTreeSavedStateRegistryOwner(lOwner)

            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPrefs?.dynamicColor ?: false,
                ) {
                    val (_, globalUsage) = usageState.value
                    Box(modifier = Modifier.fillMaxSize()) {
                        ScheduleOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            schedule = schedule,
                            totalGlobalUsageToday = globalUsage,
                            preferences = userPrefs,
                            onAllowUse = allow@{ minutes, isEmergency ->
                                if (isAnswered(packageName)) return@allow
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            },
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showBedtimeOverlay(
        packageName: String,
        appName: String,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showBedtimeOverlay(packageName, appName, onCloseApp)
                }
                return
            }
            
            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)
            
            isNightScreen = true
            isShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showBedtimeOverlay(packageName, appName, onCloseApp)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPrefs?.dynamicColor ?: false,
                ) {
                    val prefs = userPrefs
                    if (prefs != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            BedtimeOverlayContent(
                                packageName = packageName,
                                appName = appName,
                                userPreferences = prefs,
                                onCloseApp = {
                                    onCloseApp()
                                    hideOverlay()
                                }
                            )
                        }
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun showWindDownOverlay(
        packageName: String,
        appName: String,
        sessionUsed: Boolean,
        minutesLeft: Int?,
        onAllowUse: (Int) -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showWindDownOverlay(packageName, appName, sessionUsed, minutesLeft, onAllowUse, onCloseApp)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isNightScreen = true
            isShowing = true
            currentPackage = packageName
        }

        recreateOverlay = {
            showWindDownOverlay(packageName, appName, sessionUsed, minutesLeft, onAllowUse, onCloseApp)
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore
        
        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPrefs?.dynamicColor ?: false,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WindDownOverlayContent(
                            packageName = packageName,
                            appName = appName,
                            sessionUsed = sessionUsed,
                            minutesLeft = minutesLeft,
                            userPreferences = userPrefs ?: com.etrisad.zenith.data.preferences.UserPreferences(),
                            onAllowUse = allow@{ minutes ->
                                if (isAnswered(packageName)) return@allow
                                onAllowUse(minutes)
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            }
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    /** A second quick tap on "allow" lands after the screen was hidden; it must not cost another use. */
    private fun isAnswered(packageName: String) = !isShowing || currentPackage != packageName

    private var lastOverlayError: String? = null
    private var lastOverlayErrorTime = 0L

    private fun setupAndAddView(composeView: ComposeView, lOwner: MyLifecycleOwner) {
        val vStore = viewModelStore ?: return

        @Suppress("DEPRECATION")
        composeView.systemUiVisibility = (android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)

        composeView.setViewTreeLifecycleOwner(lOwner)
        composeView.setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = vStore
        })
        composeView.setViewTreeSavedStateRegistryOwner(lOwner)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.FILL
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            currentPackage?.let { if (sharedPrefs.value?.interceptAudioFocusEnabled != false) MediaPauser.start(context, this, it) }
            
            synchronized(this) {
                if (!isShowing) {
                    composeView.disposeComposition()
                    return
                }
                composeView.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                    override fun onViewDetachedFromWindow(v: android.view.View) {
                        val savedRecreate: (() -> Unit)?
                        val savedPkg: String?
                        synchronized(this@InterceptOverlayManager) {
                            if (v == overlayView) {
                                savedPkg = currentPackage
                                savedRecreate = if (isShowing) recreateOverlay else null
                                isShowing = false
                                currentPackage = null
                                overlayView = null
                                lifecycleOwner = null
                                viewModelStore = null
                                overlayUsageState = null
                            } else {
                                savedPkg = null
                                savedRecreate = null
                            }
                        }
                        if (savedRecreate != null && savedPkg != null) {
                            mainHandler.postDelayed({
                                if (!InterceptOverlayManager.isShowing) {
                                    savedRecreate()
                                }
                            }, 300)
                        }
                    }
                    override fun onViewAttachedToWindow(v: android.view.View) {}
                })
                windowManager.addView(composeView, params)
                overlayView = composeView
                overlayWindowParams = params
                activeInstance = this@InterceptOverlayManager
            }
            currentPackage?.let(ZenithService::watchForHome)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                composeView.post {
                    try {
                        composeView.windowInsetsController?.setSystemBarsAppearance(
                            0,
                            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        )
                    } catch (_: Exception) {}
                }
            }

            lOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        } catch (e: Exception) {
            val currentTime = System.currentTimeMillis()
            if (e.message != lastOverlayError || currentTime - lastOverlayErrorTime > 30000) {
                lastOverlayError = e.message
                lastOverlayErrorTime = currentTime
            }
            synchronized(this) {
                isShowing = false
                currentPackage = null
                overlayView = null
            }
        }
    }

    fun setOverlayFocusable(focusable: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setOverlayFocusable(focusable) }
            return
        }
        val view = overlayView ?: return
        val p = overlayWindowParams ?: return
        try {
            if (focusable) {
                p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            } else {
                p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED
            }
            windowManager.updateViewLayout(view, p)
            if (focusable) view.requestFocus()
        } catch (_: Exception) {}
    }

    private fun isKeyboardApp(packageName: String): Boolean {
        val currentTime = System.currentTimeMillis()
        if (keyboardPackages.isEmpty() || currentTime - lastKeyboardRefreshTime > 600000) {
            try {
                val imm = context.getSystemService(InputMethodManager::class.java)
                keyboardPackages = imm.enabledInputMethodList.map { it.packageName }.toSet()
                lastKeyboardRefreshTime = currentTime
            } catch (_: Exception) {}
        }
        return packageName in keyboardPackages
    }

    private fun isLaunchableUserApp(packageName: String): Boolean {
        launchablePackageCache[packageName]?.let { return it }
        val launchable = try {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        } catch (_: Exception) {
            true
        }
        if (launchablePackageCache.size > 200) launchablePackageCache.clear()
        launchablePackageCache[packageName] = launchable
        return launchable
    }

    fun cancelPendingLauncherHide() {
        launcherHideJob?.cancel()
        launcherHideJob = null
    }

    /**
     * Delays hiding the overlay briefly when a launcher/recents package appears so a
     * cancelled bottom-edge swipe-up-and-down gesture cannot dismiss the block screen.
     */
    fun scheduleHideForLauncher(
        delayMs: Long = 100L,
        shouldStillHide: suspend () -> Boolean,
        onStillBlocked: ((String) -> Unit)? = null,
        /** The closing app is left alone for a moment. Only for who looks soon whether it really went away. */
        recordCooldown: Boolean = false,
        onHidden: () -> Unit = {}
    ) {
        if (!isShowing) return
        val expectedPackage = currentPackage ?: return
        // The home screen is often reported twice; the second time must not start the waiting again.
        if (launcherHideJob?.isActive == true) return
        launcherHideJob = managerScope.launch {
            // The closed app can look visible for a moment longer, so ask more than once: nobody may be stuck with this screen at home.
            var confirmedLauncher = false
            // Often, because every wait can be felt after a swipe.
            for (wait in listOf(delayMs) + List(LAUNCHER_CHECKS) { LAUNCHER_CHECK_MS }) {
                kotlinx.coroutines.delay(wait)
                if (!isShowing || currentPackage != expectedPackage) return@launch
                confirmedLauncher = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    try {
                        shouldStillHide()
                    } catch (_: Exception) {
                        true
                    }
                }
                if (!isShowing || currentPackage != expectedPackage) return@launch
                if (confirmedLauncher) break
            }
            if (confirmedLauncher) {
                OverlayLogBuffer.d("OverlayMgr", "scheduleHideForLauncher confirmed: $expectedPackage")
                hideOverlay(recordCooldown = recordCooldown)
                onHidden()
            } else {
                OverlayLogBuffer.d("OverlayMgr", "scheduleHideForLauncher cancelled: still on $expectedPackage")
                onStillBlocked?.invoke(expectedPackage)
            }
        }
    }

    fun checkAndHide(
        newPackage: String,
        isTargetStillVisible: (String) -> Boolean = { false }
    ) {
        if (!isShowing) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (not showing): $newPackage")
            return
        }

        
        val target = currentPackage ?: return

        if (newPackage == target || newPackage == context.packageName) {
            cancelPendingLauncherHide()
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (same pkg): $newPackage")
            return
        }
        if (SYSTEM_UI_PACKAGES.contains(newPackage) || isKeyboardApp(newPackage)) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (sys/keyboard): $newPackage")
            return
        }
        if (!isLaunchableUserApp(newPackage)) {
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (transient window): $newPackage")
            return
        }
        if (isTargetStillVisible(target)) {
            cancelPendingLauncherHide()
            OverlayLogBuffer.d("OverlayMgr", "checkAndHide SKIP (target still visible): $target alongside $newPackage")
            return
        }

        cancelPendingLauncherHide()
        OverlayLogBuffer.d("OverlayMgr", "checkAndHide: $target -> $newPackage")
        hideOverlay(recordCooldown = false)
    }

    fun letAppBack() = MediaPauser.letAppBack(context)

    /** Bedtime or wind down is on this screen. Only the manager that shows a screen can take it away. */
    @Volatile internal var isNightScreen = false
        private set

    /** The night began or ended: this screen is out of date. */
    fun hideNightScreen() {
        if (isNightScreen) hideOverlay(recordCooldown = false)
    }

    fun hideOverlay(animated: Boolean = true, recordCooldown: Boolean = true) {
        val viewToRemove: ComposeView?
        val lOwnerToDestroy: MyLifecycleOwner?
        val vStoreToClear: ViewModelStore?

        synchronized(this) {
            cancelPendingLauncherHide()
            if (!isShowing && overlayView == null) {
                OverlayLogBuffer.d("OverlayMgr", "hideOverlay SKIP (already hidden)")
                return
            }

            val hiddenPkg = currentPackage
            isShowing = false
            isScheduleOverlayShowing = false
            isNightScreen = false
            if (recordCooldown) JustClosed.onClosed(hiddenPkg)
            currentPackage = null

            OverlayLogBuffer.d("OverlayMgr", "hideOverlay: $hiddenPkg")

            MediaPauser.stop(context, this)

            viewToRemove = overlayView
            lOwnerToDestroy = lifecycleOwner
            vStoreToClear = viewModelStore
            overlayView = null
            lifecycleOwner = null
            viewModelStore = null
            overlayUsageState = null
            recreateOverlay = null
        }

        if (viewToRemove == null) return

        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                if (animated) animateOutAndRemove(viewToRemove, lOwnerToDestroy, vStoreToClear)
                else removeOverlayViewImmediate(viewToRemove, lOwnerToDestroy, vStoreToClear)
            }
            return
        }

        if (animated) animateOutAndRemove(viewToRemove, lOwnerToDestroy, vStoreToClear)
        else removeOverlayViewImmediate(viewToRemove, lOwnerToDestroy, vStoreToClear)
    }
    private fun animateOutAndRemove(
        view: ComposeView,
        lOwner: MyLifecycleOwner?,
        vStore: ViewModelStore?
    ) {
        try {
            view.animate()
                .alpha(0f)
                .setDuration(150)
                .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
                .withLayer()
                .withEndAction {
                    removeOverlayViewImmediate(view, lOwner, vStore)
                }
                .start()
            mainHandler.postDelayed({
                try {
                    if (view.parent != null) {
                        removeOverlayViewImmediate(view, lOwner, vStore)
                    }
                } catch (_: Exception) {}
            }, 600)
        } catch (_: Exception) {
            removeOverlayViewImmediate(view, lOwner, vStore)
        }
    }

    private fun removeOverlayViewImmediate(
        view: ComposeView,
        lOwner: MyLifecycleOwner?,
        vStore: ViewModelStore?
    ) {
        try {
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            view.disposeComposition()
            windowManager.removeViewImmediate(view)
            vStore?.clear()
        } catch (e: Exception) {
            val currentTime = System.currentTimeMillis()
            if (e.message != lastOverlayError || currentTime - lastOverlayErrorTime > 30000) {
                lastOverlayError = e.message
                lastOverlayErrorTime = currentTime
            }
        }
    }

    fun resetState() {
        val viewToRemove: ComposeView?
        val lOwnerToDestroy: MyLifecycleOwner?
        val vStoreToClear: ViewModelStore?

        synchronized(this) {
            cancelPendingLauncherHide()
            if (!isShowing && overlayView == null) return

            viewToRemove = overlayView
            lOwnerToDestroy = lifecycleOwner
            vStoreToClear = viewModelStore
            MediaPauser.stop(context, this)
            isShowing = false
            currentPackage = null
            overlayView = null
            lifecycleOwner = null
            viewModelStore = null
            overlayUsageState = null
            recreateOverlay = null
        }

        if (viewToRemove != null) {
            try {
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lOwnerToDestroy?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                viewToRemove.disposeComposition()
                windowManager.removeViewImmediate(viewToRemove)
                vStoreToClear?.clear()
            } catch (_: Exception) {
            }
        }
    }

    fun showPomodoroOverlay(
        packageName: String,
        appName: String,
        afterContentType: PomodoroAfterType = PomodoroAfterType.BREAK_STARTED,
        skipWait: Boolean = false,
        shield: ShieldEntity? = null,
        totalUsageToday: Long = 0,
        totalGlobalUsageToday: Long = 0,
        onAllowUse: (Int, Boolean) -> Unit = { _, _ -> },
        onComplete: () -> Unit,
        onCloseApp: () -> Unit
    ) {
        synchronized(this) {
            if (isShowing && currentPackage == packageName) return

            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainHandler.post {
                    showPomodoroOverlay(packageName, appName, afterContentType, skipWait, shield, totalUsageToday, totalGlobalUsageToday, onAllowUse, onComplete, onCloseApp)
                }
                return
            }

            if (isShowing || overlayView != null) hideOverlay(animated = false, recordCooldown = false)

            isShowing = true
            currentPackage = packageName
        }

        val vStore = ViewModelStore()
        viewModelStore = vStore

        val lOwner = MyLifecycleOwner()
        lOwner.performRestore(null)
        lOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleOwner = lOwner

        val composeView = ComposeView(context).apply {
            setContent {
                val userPrefs by sharedPrefs.collectAsState(initial = null)
                val darkTheme = when (userPrefs?.themeConfig) {
                    com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                    com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                }

                ZenithTheme(
                    darkTheme = darkTheme,
                    dynamicColor = userPrefs?.dynamicColor ?: false,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        PomodoroBreakContent(
                            userPreferences = userPrefs,
                            afterContentType = afterContentType,
                            skipWait = skipWait,
                            packageName = packageName,
                            appName = appName,
                            shield = shield,
                            totalUsageToday = totalUsageToday,
                            totalGlobalUsageToday = totalGlobalUsageToday,
                            onAllowUse = allow@{ minutes, isEmergency ->
                                if (isAnswered(packageName)) return@allow
                                onAllowUse(minutes, isEmergency)
                                hideOverlay()
                            },
                            onComplete = {
                                onComplete()
                                hideOverlay()
                            },
                            onCloseApp = {
                                onCloseApp()
                                hideOverlay()
                            },
                            onFree = {
                                if (!isAnswered(packageName)) {
                                    letAppBack()
                                    hideOverlay(recordCooldown = false)
                                }
                            }
                        )
                    }
                }
            }
        }
        setupAndAddView(composeView, lOwner)
    }

    fun destroy() {
        hideOverlay(animated = false)
        managerScope.cancel()
        synchronized(this) {
            if (activeInstance === this) activeInstance = null
        }
    }

    private class MyLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }

        fun performRestore(savedState: Bundle?) {
            savedStateRegistryController.performRestore(savedState)
        }
    }
}
