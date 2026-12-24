package com.etrisad.zenith.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.service.WeakerRules
import com.etrisad.zenith.ui.icons.ZenithIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The one way a setting can make a rule weaker: never during Lockdown, and otherwise after a short wait. */
class WeakerGate(private val scope: CoroutineScope, private val isLocked: suspend () -> Boolean, private val hasRules: () -> Boolean) {
    internal var asked by mutableStateOf<Pair<String, () -> Unit>?>(null)

    /** Runs [apply] at once when it makes nothing weaker, or when there is no rule yet that could get weaker. */
    fun change(isWeaker: Boolean, line: String, apply: () -> Unit) {
        scope.launch {
            if (isLocked()) return@launch
            if (isWeaker && hasRules()) asked = line to apply else apply()
        }
    }

    /** For what no wait makes right: [onRefused] says why. Without any rule it is just done. */
    fun refuseOr(isWrong: Boolean, onRefused: () -> Unit, otherwise: () -> Unit) = if (isWrong && hasRules()) onRefused() else otherwise()

    /** After the wait. Lockdown may have begun in the meantime. */
    internal fun answer(isYes: Boolean) {
        val (_, apply) = asked ?: return
        asked = null
        if (isYes) scope.launch { if (!isLocked()) apply() }
    }
}

@Composable
fun rememberWeakerGate(): WeakerGate {
    val app = LocalContext.current.applicationContext as ZenithApplication
    val scope = rememberCoroutineScope()
    // Until they are read there may be rules.
    val shields by app.shieldRepository.allShields.collectAsState(initial = null)
    val schedules by app.shieldRepository.allSchedules.collectAsState(initial = null)
    val preferences by app.userPreferencesRepository.userPreferencesFlow.collectAsState(initial = null)
    val isLoaded by app.shieldRepository.isShieldsLoaded.collectAsState(initial = false)
    val hasRules by rememberUpdatedState(WeakerRules.exist(preferences, shields.takeIf { isLoaded }, schedules))
    val gate = remember { WeakerGate(scope, app.userPreferencesRepository::refusedByLockdown) { hasRules } }
    gate.asked?.let { (line, _) ->
        WaitSheet(
            seconds = WaitSeconds.PAUSE,
            line = line,
            keep = "Keep it as it was",
            anyway = "Change anyway",
            icon = ZenithIcons.Lock,
            onDismiss = { gate.answer(isYes = false) },
            onConfirm = { gate.answer(isYes = true) }
        )
    }
    return gate
}
