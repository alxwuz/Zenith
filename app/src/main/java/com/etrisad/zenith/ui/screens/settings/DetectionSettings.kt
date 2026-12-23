package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.components.frostCard
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.components.focus.TimePickerDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.screens.settings.SettingsToggle
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.BankingWarningBottomSheet
import com.etrisad.zenith.util.isAccessibilityServiceEnabled
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

/** How Zenith notices which app is open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectionSettings(
    preferences: UserPreferences,
    preferencesRepository: UserPreferencesRepository,
    onAccessibilityRequiredChange: (Boolean) -> Unit,
    onDisableTrackingAtUnusedHoursChange: (Boolean) -> Unit,
    onDisableTrackingStartHourChange: (Int) -> Unit,
    onDisableTrackingEndHourChange: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var showBankingWarning by remember { mutableStateOf(false) }

    var installedBankingApps by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        installedBankingApps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SharedMonitoringState.FINANCIAL_APPS.filter {
                com.etrisad.zenith.util.InstalledAppsCache.isPackageInstalled(context, it)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccessibility = isAccessibilityServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    PreferenceCategory(title = "Instant Detection")
    TuningPermissionItemRow(
        title = "Accessibility Service",
        description = if (hasAccessibility) "Service is active and detecting launches instantly" 
                      else "Zenith notices apps much faster with this",
        isGranted = hasAccessibility,
        onClick = {
            showBankingWarning = true
        },
        onInfoClick = { showBankingWarning = true },
        icon = ZenithIcons.AccessibilityNew,
        position = TuningGroupPosition.Top
    )
    Spacer(modifier = Modifier.height(4.dp))
    SettingsToggle(
        title = "Make as Requirement",
        description = "Require Accessibility Service to be granted for permission checks",
        checked = preferences.accessibilityRequired,
        onCheckedChange = onAccessibilityRequiredChange,
        icon = ZenithIcons.Lock,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    )
    Spacer(modifier = Modifier.height(4.dp))
    SettingsToggle(
        title = "Accessibility Active Notification",
        description = "Show a persistent warning notification when accessibility service is active",
        checked = preferences.accessibilityActiveNotificationEnabled,
        onCheckedChange = { checked ->
            scope.launch {
                preferencesRepository?.setAccessibilityActiveNotificationEnabled(checked)
            }
        },
        icon = ZenithIcons.WarningAmber,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    )
    Spacer(modifier = Modifier.height(16.dp))

    if (showBankingWarning) {
        BankingWarningBottomSheet(
            onDismiss = { showBankingWarning = false },
            onProceed = {
                showBankingWarning = false
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            },
            onDontShowAgain = {
                scope.launch {
                    preferencesRepository?.setBankingWarningDismissed(true)
                }
            }
        )
    }

    PreferenceCategory(title = "Unused Hours")
    SettingsToggle(
        title = "Disable Tracking at Unused Hours",
        description = "Pause monitoring during hours you never use your phone. Works with screen-off to save battery overnight.",
        checked = preferences.disableTrackingAtUnusedHours,
        onCheckedChange = onDisableTrackingAtUnusedHoursChange,
        icon = ZenithIcons.Nightlight,
        shape = if (preferences.disableTrackingAtUnusedHours) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                else RoundedCornerShape(24.dp)
    )
    AnimatedVisibility(
        visible = preferences.disableTrackingAtUnusedHours,
        enter = expandVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)),
        exit = shrinkVertically(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) + fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f))
    ) {
        Column {
            Spacer(modifier = Modifier.height(4.dp))
            var showStartPicker by remember { mutableStateOf(false) }
            var showEndPicker by remember { mutableStateOf(false) }
            val startTimeState = rememberTimePickerState(
                initialHour = preferences.disableTrackingStartHour,
                initialMinute = 0,
                is24Hour = true
            )
            val endTimeState = rememberTimePickerState(
                initialHour = preferences.disableTrackingEndHour,
                initialMinute = 0,
                is24Hour = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f).frostCard(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 8.dp)),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Start Time", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "%02d:00".format(preferences.disableTrackingStartHour),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Surface(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.weight(1f).frostCard(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 28.dp)),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("End Time", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "%02d:00".format(preferences.disableTrackingEndHour),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            if (showStartPicker) {
                TimePickerDialog(
                    onDismiss = { showStartPicker = false },
                    onConfirm = {
                        onDisableTrackingStartHourChange(startTimeState.hour)
                        showStartPicker = false
                    }
                ) {
                    MaterialTheme(
                        typography = MaterialTheme.typography.copy(
                            displayLarge = MaterialTheme.typography.headlineLarge
                        )
                    ) {
                        TimePicker(state = startTimeState)
                    }
                }
            }
            if (showEndPicker) {
                TimePickerDialog(
                    onDismiss = { showEndPicker = false },
                    onConfirm = {
                        onDisableTrackingEndHourChange(endTimeState.hour)
                        showEndPicker = false
                    }
                ) {
                    MaterialTheme(
                        typography = MaterialTheme.typography.copy(
                            displayLarge = MaterialTheme.typography.headlineLarge
                        )
                    ) {
                        TimePicker(state = endTimeState)
                    }
                }
            }
        }
    }
}

private enum class TuningGroupPosition {
    Top, Middle, Bottom, Single
}

@Composable
private fun TuningPermissionItemRow(
    title: String,
    description: String,
    isGranted: Boolean,
    onClick: () -> Unit,
    icon: MaterialSymbol,
    position: TuningGroupPosition = TuningGroupPosition.Middle,
    onInfoClick: (() -> Unit)? = null
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isGranted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "bgColor"
    )

    val shape = when (position) {
        TuningGroupPosition.Top -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        TuningGroupPosition.Middle -> RoundedCornerShape(8.dp)
        TuningGroupPosition.Bottom -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        TuningGroupPosition.Single -> RoundedCornerShape(24.dp)
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isGranted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isGranted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            if (isGranted) {
                ZenithIcon(
                    ZenithIcons.CheckCircle,
                    "Granted",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onInfoClick != null) {
                        IconButton(
                            onClick = onInfoClick,
                            modifier = Modifier.size(24.dp)
                        ) {
                            ZenithIcon(
                                ZenithIcons.Info,
                                contentDescription = "Info",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Grant",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
