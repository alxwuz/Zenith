package com.etrisad.zenith.ui.components.overlay

import android.annotation.SuppressLint
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeTonalSpot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.toArgb
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

fun effectivePeriodUses(
    currentPeriodUses: Int,
    lastPeriodResetTimestamp: Long,
    refreshPeriodMinutes: Int,
    nowMillis: Long = System.currentTimeMillis()
): Int {
    if (refreshPeriodMinutes <= 0) return currentPeriodUses
    val expired = nowMillis - lastPeriodResetTimestamp > refreshPeriodMinutes * 60 * 1000L
    return if (expired) 0 else currentPeriodUses
}

internal fun hasSpentShieldBudget(
    shield: ShieldEntity?,
    totalUsageToday: Long,
    nowMillis: Long = System.currentTimeMillis()
): Boolean {
    if (shield == null || shield.type != FocusType.SHIELD) return false

    val periodUses = effectivePeriodUses(
        currentPeriodUses = shield.currentPeriodUses,
        lastPeriodResetTimestamp = shield.lastPeriodResetTimestamp,
        refreshPeriodMinutes = shield.refreshPeriodMinutes,
        nowMillis = nowMillis
    )
    val usesSpent = periodUses >= shield.maxUsesPerPeriod

    val limitMillis = shield.timeLimitMinutes * 60 * 1000L
    val timeSpent = limitMillis > 0 && totalUsageToday >= limitMillis

    return usesSpent || timeSpent
}

// shortcut: these colour classes are internal to the Material library; check them when its version (fixed in libs.versions.toml) changes.
@SuppressLint("RestrictedApi")
private val materialDynamicColors = MaterialDynamicColors()

@SuppressLint("RestrictedApi")
fun createM3ColorSchemeFromSeed(
    seed: Color,
    isDark: Boolean,
    forceMonochrome: Boolean = false
): ColorScheme {
    val effectiveSeed = if (seed == Color.Transparent || seed.alpha == 0f) {
        Color(0xFF4D568D)
    } else {
        seed
    }
    val seedArgb = effectiveSeed.toArgb()
    val hct = Hct.fromInt(seedArgb)
    val isMonochrome = forceMonochrome || hct.chroma < 5.0
    val scheme: DynamicScheme = if (isMonochrome) {
        SchemeMonochrome(hct, isDark, 0.0)
    } else {
        SchemeTonalSpot(hct, isDark, 0.0)
    }

    val mdc = materialDynamicColors

    return if (isDark) {
        darkColorScheme(
            primary = Color(mdc.primary().getArgb(scheme)),
            onPrimary = Color(mdc.onPrimary().getArgb(scheme)),
            primaryContainer = Color(mdc.primaryContainer().getArgb(scheme)),
            onPrimaryContainer = Color(mdc.onPrimaryContainer().getArgb(scheme)),
            inversePrimary = Color(mdc.inversePrimary().getArgb(scheme)),
            secondary = Color(mdc.secondary().getArgb(scheme)),
            onSecondary = Color(mdc.onSecondary().getArgb(scheme)),
            secondaryContainer = Color(mdc.secondaryContainer().getArgb(scheme)),
            onSecondaryContainer = Color(mdc.onSecondaryContainer().getArgb(scheme)),
            tertiary = Color(mdc.tertiary().getArgb(scheme)),
            onTertiary = Color(mdc.onTertiary().getArgb(scheme)),
            tertiaryContainer = Color(mdc.tertiaryContainer().getArgb(scheme)),
            onTertiaryContainer = Color(mdc.onTertiaryContainer().getArgb(scheme)),
            background = Color(mdc.background().getArgb(scheme)),
            onBackground = Color(mdc.onBackground().getArgb(scheme)),
            surface = Color(mdc.surface().getArgb(scheme)),
            onSurface = Color(mdc.onSurface().getArgb(scheme)),
            surfaceVariant = Color(mdc.surfaceVariant().getArgb(scheme)),
            onSurfaceVariant = Color(mdc.onSurfaceVariant().getArgb(scheme)),
            surfaceTint = Color(mdc.surfaceTint().getArgb(scheme)),
            inverseSurface = Color(mdc.inverseSurface().getArgb(scheme)),
            inverseOnSurface = Color(mdc.inverseOnSurface().getArgb(scheme)),
            error = Color(mdc.error().getArgb(scheme)),
            onError = Color(mdc.onError().getArgb(scheme)),
            errorContainer = Color(mdc.errorContainer().getArgb(scheme)),
            onErrorContainer = Color(mdc.onErrorContainer().getArgb(scheme)),
            outline = Color(mdc.outline().getArgb(scheme)),
            outlineVariant = Color(mdc.outlineVariant().getArgb(scheme)),
            scrim = Color(mdc.scrim().getArgb(scheme)),
            surfaceBright = Color(mdc.surfaceBright().getArgb(scheme)),
            surfaceDim = Color(mdc.surfaceDim().getArgb(scheme)),
            surfaceContainer = Color(mdc.surfaceContainer().getArgb(scheme)),
            surfaceContainerHigh = Color(mdc.surfaceContainerHigh().getArgb(scheme)),
            surfaceContainerHighest = Color(mdc.surfaceContainerHighest().getArgb(scheme)),
            surfaceContainerLow = Color(mdc.surfaceContainerLow().getArgb(scheme)),
            surfaceContainerLowest = Color(mdc.surfaceContainerLowest().getArgb(scheme))
        )
    } else {
        lightColorScheme(
            primary = Color(mdc.primary().getArgb(scheme)),
            onPrimary = Color(mdc.onPrimary().getArgb(scheme)),
            primaryContainer = Color(mdc.primaryContainer().getArgb(scheme)),
            onPrimaryContainer = Color(mdc.onPrimaryContainer().getArgb(scheme)),
            inversePrimary = Color(mdc.inversePrimary().getArgb(scheme)),
            secondary = Color(mdc.secondary().getArgb(scheme)),
            onSecondary = Color(mdc.onSecondary().getArgb(scheme)),
            secondaryContainer = Color(mdc.secondaryContainer().getArgb(scheme)),
            onSecondaryContainer = Color(mdc.onSecondaryContainer().getArgb(scheme)),
            tertiary = Color(mdc.tertiary().getArgb(scheme)),
            onTertiary = Color(mdc.onTertiary().getArgb(scheme)),
            tertiaryContainer = Color(mdc.tertiaryContainer().getArgb(scheme)),
            onTertiaryContainer = Color(mdc.onTertiaryContainer().getArgb(scheme)),
            background = Color(mdc.background().getArgb(scheme)),
            onBackground = Color(mdc.onBackground().getArgb(scheme)),
            surface = Color(mdc.surface().getArgb(scheme)),
            onSurface = Color(mdc.onSurface().getArgb(scheme)),
            surfaceVariant = Color(mdc.surfaceVariant().getArgb(scheme)),
            onSurfaceVariant = Color(mdc.onSurfaceVariant().getArgb(scheme)),
            surfaceTint = Color(mdc.surfaceTint().getArgb(scheme)),
            inverseSurface = Color(mdc.inverseSurface().getArgb(scheme)),
            inverseOnSurface = Color(mdc.inverseOnSurface().getArgb(scheme)),
            error = Color(mdc.error().getArgb(scheme)),
            onError = Color(mdc.onError().getArgb(scheme)),
            errorContainer = Color(mdc.errorContainer().getArgb(scheme)),
            onErrorContainer = Color(mdc.onErrorContainer().getArgb(scheme)),
            outline = Color(mdc.outline().getArgb(scheme)),
            outlineVariant = Color(mdc.outlineVariant().getArgb(scheme)),
            scrim = Color(mdc.scrim().getArgb(scheme)),
            surfaceBright = Color(mdc.surfaceBright().getArgb(scheme)),
            surfaceDim = Color(mdc.surfaceDim().getArgb(scheme)),
            surfaceContainer = Color(mdc.surfaceContainer().getArgb(scheme)),
            surfaceContainerHigh = Color(mdc.surfaceContainerHigh().getArgb(scheme)),
            surfaceContainerHighest = Color(mdc.surfaceContainerHighest().getArgb(scheme)),
            surfaceContainerLow = Color(mdc.surfaceContainerLow().getArgb(scheme)),
            surfaceContainerLowest = Color(mdc.surfaceContainerLowest().getArgb(scheme))
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BedtimeAlertPill(
    userPreferences: UserPreferences,
    modifier: Modifier = Modifier
) {
    val bedtimeInfo = remember(userPreferences) {
        val now = Calendar.getInstance()
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val currentDay = now.get(Calendar.DAY_OF_WEEK)
        now.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayDay = now.get(Calendar.DAY_OF_WEEK)
        
        val startParts = userPreferences.bedtimeStartTime.split(":")
        val endParts = userPreferences.bedtimeEndTime.split(":")
        val startMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0)
        val endMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0)

        var isBedtime = false
        if (userPreferences.bedtimeEnabled) {
            if (startMinutes <= endMinutes) {
                if (currentDay in userPreferences.bedtimeDays) {
                    isBedtime = currentMinutes in startMinutes until endMinutes
                }
            } else {
                if (currentDay in userPreferences.bedtimeDays && currentMinutes >= startMinutes) {
                    isBedtime = true
                } else if (yesterdayDay in userPreferences.bedtimeDays && currentMinutes < endMinutes) {
                    isBedtime = true
                }
            }
        }

        if (!isBedtime) return@remember Triple(0f, "", false)

        val totalDuration = if (endMinutes > startMinutes) {
            endMinutes - startMinutes
        } else {
            (1440 - startMinutes) + endMinutes
        }

        val elapsed = if (startMinutes <= endMinutes) {
            (currentMinutes - startMinutes).coerceAtLeast(0)
        } else {
            if (currentMinutes >= startMinutes) {
                currentMinutes - startMinutes
            } else {
                (1440 - startMinutes) + currentMinutes
            }
        }

        val progress = (elapsed.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
        val remaining = (totalDuration - elapsed).coerceAtLeast(0)
        val h = remaining / 60
        val m = remaining % 60
        
        val formattedTime = if (h > 0) "${h}h ${m}m" else "${m}m"

        Triple(progress, formattedTime, true)
    }

    if (!bedtimeInfo.third) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        tonalElevation = 1.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.itSBedtime),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.finishUpSoon),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                    lineHeight = 14.sp
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = bedtimeInfo.second,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.tertiary
            )

            Spacer(modifier = Modifier.width(12.dp))
            
            CircularWavyProgressIndicator(
                progress = { bedtimeInfo.first },
                modifier = Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                stroke = Stroke(width = 6.dp.value),
                trackStroke = Stroke(width = 6.dp.value),
                wavelength = 12.dp
            )
        }
    }
}

@Composable
fun OverlayDragHandleWithIndicators(
    modifier: Modifier = Modifier,
    currentUses: Int? = null,
    maxUses: Int? = null,
    emergencyCount: Int? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.weight(1f)) {
            val hasUses = currentUses != null && maxUses != null
            if (hasUses) {
                ZenithButton(
                    onClick = { },
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.remainingOverMax, (maxUses - currentUses).coerceAtLeast(0), maxUses),
                    icon = Icons.Outlined.Timer,
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Small,
                    modifier = Modifier.padding(start = 16.dp).widthIn(max = 110.dp),
                    isDisableExpand = true,
                    backgroundProgressProvider = { ((maxUses - currentUses).toFloat() / maxUses.toFloat()).coerceIn(0f, 1f) },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary
                )
             }
        }

        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )

        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (emergencyCount != null) {
                ZenithButton(
                    onClick = { },
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.emergencyCount, emergencyCount),
                    icon = Icons.Outlined.Bolt,
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Small,
                    modifier = Modifier.padding(end = 16.dp).widthIn(max = 110.dp),
                    isDisableExpand = true,
                    backgroundProgressProvider = { (emergencyCount.toFloat() / 3f).coerceIn(0f, 1f) },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun EmergencyButton(onEmergencyUse: () -> Unit, onHoldingChange: (Boolean) -> Unit = {}) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val holdProgress = remember { Animatable(0f) }

    LaunchedEffect(isPressed) {
        onHoldingChange(isPressed)
        if (isPressed) {
            val startTime = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startTime
                val p = (elapsed.toFloat() / 5000f).coerceIn(0f, 1f)
                holdProgress.snapTo(p)
                if (p >= 1f) break
                delay(16)
            }
            onEmergencyUse()
            holdProgress.snapTo(0f)
        } else {
            holdProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }

    ZenithButton(
        onClick = {},
        type = ZenithButtonType.Filled,
        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        backgroundProgressProvider = { holdProgress.value },
        interactionSource = interactionSource,
        fillMaxWidth = true,
        size = ZenithButtonSize.ExtraLarge,
        content = {
            Icon(
                imageVector = Icons.Outlined.Bolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.width(8.dp))
            val secondsRemaining = kotlin.math.ceil(5 * (1f - holdProgress.value)).toInt()
            Text(
                text = if (isPressed) AppStringsHolder.current.t(StringKey.Text.holdForS, secondsRemaining) else AppStringsHolder.current.t(StringKey.Text.holdFor5sToUseEmergency),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
    )
}

@Composable
fun CloseAppTextButton(
    onCloseApp: () -> Unit,
    autoKickProgress: () -> Float = { 0f },
    size: ZenithButtonSize = ZenithButtonSize.ExtraLarge,
    isWebsite: Boolean = false
) {
    ZenithButton(
        onClick = onCloseApp,
        text = if (isWebsite) AppStringsHolder.current.t(StringKey.Text.quitWeb) else AppStringsHolder.current.t(StringKey.General.closeApp),
        type = ZenithButtonType.Text,
        contentColor = MaterialTheme.colorScheme.error,
        backgroundProgressProvider = autoKickProgress,
        fillMaxWidth = true,
        size = size
    )
}

@Composable
fun DurationButtonsGrid(
    remainingMinutes: Int?,
    onAllowUse: (Int) -> Unit
) {
    @Suppress("NAME_SHADOWING")
    val remainingMinutes = remainingMinutes?.coerceAtLeast(1) // never offer "0 minutes"
    val b20 = if (remainingMinutes != null && remainingMinutes < 20) remainingMinutes else 20
    val b10 = if (remainingMinutes != null && remainingMinutes < 10) (remainingMinutes * 0.5).toInt().coerceAtLeast(1) else 10
    val b5 = if (remainingMinutes != null && remainingMinutes < 5) {
        (remainingMinutes * 0.75).toInt().coerceAtLeast(1)
    } else 5
    val b2 = if (remainingMinutes != null && remainingMinutes < 2) remainingMinutes else 2

    val outerRadius = 24.dp
    val innerRadius = 4.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DurationButton(
                minutes = b2,
                delaySeconds = 0,
                onAllowUse = onAllowUse,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(topStart = outerRadius, topEnd = innerRadius, bottomStart = innerRadius, bottomEnd = innerRadius)
            )
            DurationButton(
                minutes = b5,
                delaySeconds = 3,
                onAllowUse = onAllowUse,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(topStart = innerRadius, topEnd = outerRadius, bottomStart = innerRadius, bottomEnd = innerRadius)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DurationButton(
                minutes = b10,
                delaySeconds = 6,
                onAllowUse = onAllowUse,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(topStart = innerRadius, topEnd = innerRadius, bottomStart = outerRadius, bottomEnd = innerRadius)
            )
            DurationButton(
                minutes = b20,
                delaySeconds = 10,
                onAllowUse = onAllowUse,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(topStart = innerRadius, topEnd = innerRadius, bottomStart = innerRadius, bottomEnd = outerRadius)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DurationButton(
    minutes: Int,
    delaySeconds: Int,
    onAllowUse: (Int) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large
) {
    var startAnimation by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { startAnimation = true }

    val progressState = remember { Animatable(0f) }
    var isEnabled by remember { mutableStateOf(delaySeconds <= 0) }

    LaunchedEffect(startAnimation) {
        if (startAnimation) {
            if (delaySeconds > 0) {
                val totalMillis = delaySeconds * 1000L
                val startTime = System.currentTimeMillis()
                while (true) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val p = (elapsed.toFloat() / totalMillis).coerceIn(0f, 1f)
                    progressState.snapTo(p)
                    if (p >= 1f) break
                    delay(16)
                }
                isEnabled = true
            } else {
                progressState.snapTo(1f)
                isEnabled = true
            }
        }
    }
    val buttonScale = remember { Animatable(1f) }

    LaunchedEffect(isEnabled) {
        if (isEnabled) {
            buttonScale.animateTo(
                targetValue = 1f,
                initialVelocity = 1.5f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    val loadingContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest

    FilledTonalButton(
        onClick = { if (isEnabled) onAllowUse(minutes) },
        enabled = isEnabled,
        modifier = modifier
            .height(64.dp)
            .graphicsLayer {
                scaleX = buttonScale.value
                scaleY = buttonScale.value
                alpha = 1f
            },
        shape = shape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            disabledContainerColor = loadingContainerColor,
            disabledContentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        AnimatedContent(
            targetState = isEnabled,
            transitionSpec = {
                fadeIn(animationSpec = tween(400))
                    .togetherWith(fadeOut(animationSpec = tween(200)))
            },
            label = "buttonContent"
        ) { enabled ->
            if (!enabled) {
                Box(contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator(
                        progress = { progressState.value },
                        modifier = Modifier.size(36.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                        stroke = Stroke(width = 6.dp.value),
                        trackStroke = Stroke(width = 6.dp.value),
                        wavelength = 12.dp
                    )
                    val secondsLeft by remember(delaySeconds) {
                        derivedStateOf {
                            if (delaySeconds > 0) {
                                kotlin.math.ceil(delaySeconds * (1f - progressState.value)).toInt().coerceAtLeast(1)
                            } else 0
                        }
                    }

                    if (secondsLeft > 0) {
                        Text(
                            text = secondsLeft.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            } else {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.minutesMins, minutes),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

fun formatMillis(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val hours = minutes / 60
    return if (hours > 0) {
        "${hours}h ${minutes % 60}m"
    } else {
        "${minutes}m"
    }
}

fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
}

