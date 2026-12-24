package com.etrisad.zenith.ui.screens.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.etrisad.zenith.ui.components.frostCard
import com.etrisad.zenith.util.hasUsageStatsPermission
import com.etrisad.zenith.util.isAccessibilityServiceEnabled

/** What keeps Zenith from blocking well. */
internal enum class ShieldTrouble { CANNOT_BLOCK, SLOW }

internal fun shieldTrouble(mayWatch: Boolean, mayCover: Boolean, accessibilityWasOn: Boolean, isAccessibilityOn: Boolean): ShieldTrouble? = when {
    !mayWatch || !mayCover -> ShieldTrouble.CANNOT_BLOCK
    accessibilityWasOn && !isAccessibilityOn -> ShieldTrouble.SLOW
    else -> null
}

/** Looks again every time the page comes back, so the card is gone after the repair. */
@Composable
internal fun rememberShieldTrouble(accessibilityWasOn: Boolean): ShieldTrouble? {
    val context = LocalContext.current
    var trouble by remember { mutableStateOf<ShieldTrouble?>(null) }
    LifecycleResumeEffect(accessibilityWasOn) {
        trouble = shieldTrouble(hasUsageStatsPermission(context), Settings.canDrawOverlays(context), accessibilityWasOn, isAccessibilityServiceEnabled(context))
        onPauseOrDispose { }
    }
    return trouble
}

internal fun openAccessibilitySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}
}

/** Opens the list of permissions, from any page. */
val LocalOpenPermissions = staticCompositionLocalOf<() -> Unit> { {} }

/** On every page with rules: they do nothing while a permission is missing, so nobody should believe they do. */
@Composable
fun CannotBlockCard(modifier: Modifier = Modifier) {
    if (rememberShieldTrouble(accessibilityWasOn = false) != ShieldTrouble.CANNOT_BLOCK) return
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.fillMaxWidth().clip(shape).frostCard(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        BrokenShield(ShieldTrouble.CANNOT_BLOCK, onFix = LocalOpenPermissions.current, onLeave = {})
    }
}

/** Says that blocking is broken, with one button that repairs it. [onLeave] is there when Zenith still works without. */
@Composable
internal fun BrokenShield(trouble: ShieldTrouble, onFix: () -> Unit, onLeave: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isBroken = trouble == ShieldTrouble.CANNOT_BLOCK
    val words: @Composable () -> Unit = {
        Text(
            if (isBroken) "Zenith can't block right now" else "Zenith got slower",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (isBroken) colors.error else colors.onSurface
        )
        Text(
            if (isBroken) "A permission is missing." else "Accessibility was switched off.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
        )
    }
    val buttons: @Composable () -> Unit = {
        if (!isBroken) Box(
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onLeave).heightIn(min = 48.dp).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text("Leave it", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = colors.onSurface) }
        Box(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (isBroken) colors.error else colors.primary).clickable(role = Role.Button, onClick = onFix).padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) { Text("Fix", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (isBroken) colors.onError else colors.onPrimary) }
    }
    val around = Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)
    // Large letters need the whole width.
    if (LocalDensity.current.fontScale > 1.3f) Column(around) {
        words()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) { buttons() }
    } else Row(around, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { words() }
        buttons()
    }
}
