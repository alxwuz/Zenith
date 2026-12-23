package com.etrisad.zenith

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import com.etrisad.zenith.crash.SafeMode
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.AppUsageMonitorService
import com.etrisad.zenith.ui.screens.MainScreen
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.FocusViewModelFactory
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.HomeViewModelFactory

import com.etrisad.zenith.service.DailyUsageWorker
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var initialPackageName by mutableStateOf<String?>(null)
    private var isAskedToEndFocus by mutableStateOf(false)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        initialPackageName = intent.getStringExtra("package_name")
        if (savedInstanceState == null) isAskedToEndFocus = intent.getBooleanExtra(EXTRA_END_FOCUS, false)

        val app = application as ZenithApplication
        val shieldRepository = app.shieldRepository
        val userPreferencesRepository = app.userPreferencesRepository
        val safeMode = SafeMode.isEnabled(this)

        if (!safeMode) {
            DailyUsageWorker.schedule(applicationContext)
        }

        val homeViewModelFactory = HomeViewModelFactory(applicationContext, shieldRepository, userPreferencesRepository)
        val homeViewModel = ViewModelProvider(this, homeViewModelFactory)[HomeViewModel::class.java]

        val focusViewModelFactory = FocusViewModelFactory(applicationContext, shieldRepository, userPreferencesRepository)
        val focusViewModel = ViewModelProvider(this, focusViewModelFactory)[FocusViewModel::class.java]

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    homeViewModel.setActive(true)
                    focusViewModel.setActive(true)
                }
                Lifecycle.Event.ON_STOP -> {
                    homeViewModel.setActive(false)
                    focusViewModel.setActive(false)
                }
                else -> {}
            }
        })

        if (!safeMode) {
            AppUsageMonitorService.startMonitorService(this, fromForeground = true)
        }

        setContent {
            val appearance by userPreferencesRepository.appearanceFlow.collectAsState(
                initial = com.etrisad.zenith.data.preferences.UserPreferencesRepository.AppearancePrefs()
            )

            val darkTheme = when (appearance.themeConfig) {
                com.etrisad.zenith.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            ZenithTheme(
                darkTheme = darkTheme,
                dynamicColor = appearance.dynamicColor,
            ) {
                val windowSizeClass = calculateWindowSizeClass(this)
                androidx.compose.runtime.CompositionLocalProvider(
                    com.etrisad.zenith.i18n.LocalAppStrings provides com.etrisad.zenith.i18n.AppStringsHolder.current
                ) {
                MainScreen(
                    homeViewModel = homeViewModel,
                    focusViewModel = focusViewModel,
                    shieldRepository = shieldRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    windowSizeClass = windowSizeClass,
                    initialPackageName = initialPackageName,
                    onInitialPackageHandled = { initialPackageName = null },
                    isAskedToEndFocus = isAskedToEndFocus,
                    onEndFocusAsked = { isAskedToEndFocus = false },
                )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val pkg = intent.getStringExtra("package_name")
        if (pkg != null) {
            initialPackageName = pkg
        }
        if (intent.getBooleanExtra(EXTRA_END_FOCUS, false)) isAskedToEndFocus = true
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val uiMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val uiModeStr = when (uiMode) {
            Configuration.UI_MODE_NIGHT_YES -> "DARK"
            Configuration.UI_MODE_NIGHT_NO -> "LIGHT"
            else -> "UNDEFINED"
        }
        com.etrisad.zenith.data.local.database.DbLogBuffer.d("ZenithDB", "CONFIG_CHANGED: uiMode=$uiModeStr orientation=${newConfig.orientation} locale=${newConfig.locale} fontScale=${newConfig.fontScale} density=${newConfig.densityDpi}")
    }

    companion object {
        /** Opens Pomodoro with the question whether to end the focus early. */
        const val EXTRA_END_FOCUS = "end_focus"
    }
}
