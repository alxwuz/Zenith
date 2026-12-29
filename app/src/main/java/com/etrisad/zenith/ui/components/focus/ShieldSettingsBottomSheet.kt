package com.etrisad.zenith.ui.components.focus

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.etrisad.zenith.data.local.entity.DEFAULT_OPEN_MINUTES
import com.etrisad.zenith.data.local.entity.MAX_OPEN_MINUTES
import com.etrisad.zenith.ui.components.sheetCard
import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.viewmodel.AppInfo
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch
import com.etrisad.zenith.service.WeakerRules
import com.etrisad.zenith.ui.components.WaitSeconds
import com.etrisad.zenith.ui.components.WaitSheet
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldSettingsBottomSheet(
    appInfo: AppInfo,
    usageToday: Long,
    existingShield: ShieldEntity?,
    onDismiss: () -> Unit,
    onSave: (limit: Int, emergency: Int, opens: Int, refresh: Int, period: LimitPeriod, days: Set<Int>, openMinutes: Set<Int>) -> Unit
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.sheetCard,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val screenHeight = configuration.screenHeightDp.dp
    val initialMinutes = existingShield?.timeLimitMinutes ?: 30
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString()) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString()) }
    var maxEmergencyUses by remember { mutableStateOf(existingShield?.maxEmergencyUses?.coerceAtMost(MAX_EMERGENCY_USES)?.toString() ?: "3") }
    var maxUses by remember { mutableStateOf(existingShield?.maxUsesPerPeriod?.coerceAtMost(MAX_OPENINGS)?.toString() ?: "5") }
    var refreshPeriodMinutes by remember { mutableIntStateOf(existingShield?.refreshPeriodMinutes ?: 60) }
    var selectedPeriod by remember { mutableStateOf(existingShield?.limitPeriod ?: LimitPeriod.DAILY) }
    var activeDays by remember { mutableStateOf(existingShield?.activeDays ?: setOf(1, 2, 3, 4, 5, 6, 7)) }
    var times by remember { mutableStateOf((existingShield?.openMinutes ?: DEFAULT_OPEN_MINUTES).sorted().map(Int::toString)) }

    val used = rememberUsedOfLimit(existingShield, usageToday)
    val isPreventEdit = remember(existingShield, used) {
        if (existingShield != null) {
            val limitMillis = existingShield.timeLimitMinutes * 60 * 1000L
            // A daily limit that is off today is not half used, whatever the app was used for.
            val isOffToday = existingShield.limitPeriod == LimitPeriod.DAILY && java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) !in existingShield.activeDays
            limitMillis > 0 && !isOffToday && used >= (limitMillis * 0.5)
        } else false
    }

    val refreshOptions = listOf(
        "Every 30 Minutes" to 30,
        "Every 1 Hour" to 60,
        "Every 2 Hours" to 120,
        "Every 6 Hours" to 360,
        "Every 12 Hours" to 720,
        "Every 24 Hours" to 1440
    )

    var isLockDetailExpanded by remember { mutableStateOf(false) }
    var triedNoDays by remember { mutableStateOf(false) }

    // A weaker limit waits first. 
    var isWaiting by remember { mutableStateOf(false) }
    if (isWaiting) {
        WaitSheet(
            seconds = WaitSeconds.PAUSE,
            line = "Make the limit for ${appInfo.appName} weaker?",
            keep = "Keep my limit",
            anyway = "Change anyway",
            packageName = appInfo.packageName,
            onDismiss = onDismiss,
            onConfirm = {
                onSave(
                    (hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0), maxEmergencyUses.toIntOrNull() ?: 3,
                    maxUses.toIntOrNull() ?: 5, refreshPeriodMinutes, selectedPeriod, activeDays, openMinutes(times) ?: DEFAULT_OPEN_MINUTES
                )
            }
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val scroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(horizontal = 16.dp)
                    ) {
                        val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        val middleShape = RoundedCornerShape(8.dp)
                        val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

                        if (isShortScreen) {
                            Text(
                                "${appInfo.appName} \u00b7 ${formatRemainingTime(usageToday)} today",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            )
                        } else Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val settingsIconShape = CircleShape
                                SubcomposeAsyncImage(
                                    model = "app-icon://${appInfo.packageName}",
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(settingsIconShape),
                                    contentScale = ContentScale.Crop,
                                    error = {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(settingsIconShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ZenithIcon(
                                                ZenithIcons.Android,
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = appInfo.appName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Limit Settings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Today: ${formatRemainingTime(usageToday)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        ZenithGroupedButton(size = ZenithButtonSize.Medium) {
                            val isDaily = selectedPeriod == LimitPeriod.DAILY
                            ZenithButtonWeighted(
                                onClick = { selectedPeriod = LimitPeriod.DAILY },
                                text = "Daily",
                                type = if (isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = isDaily,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                                isLast = false,
                                isDisableWeight = true,
                                containerColor = if (isDaily) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (isDaily) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            ZenithButtonWeighted(
                                onClick = { selectedPeriod = LimitPeriod.WEEKLY },
                                text = "Weekly",
                                type = if (!isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = !isDaily,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp),
                                isFirst = false,
                                isDisableWeight = true,
                                containerColor = if (!isDaily) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (!isDaily) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                color = containerColor
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Hours",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    BasicTextField(
                                        value = hourText,
                                        onValueChange = { newValue ->
                                            if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                                hourText = newValue
                                            }
                                        },
                                        textStyle = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                color = containerColor
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Minutes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    BasicTextField(
                                        value = minuteText,
                                        onValueChange = { newValue ->
                                            if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                                if (newValue.isEmpty() || (newValue.toIntOrNull() ?: 0) < 60) {
                                                    minuteText = newValue
                                                }
                                            }
                                        },
                                        textStyle = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        ZenithGroupedButton(size = ZenithButtonSize.Small) {
                            val presets = when (selectedPeriod) {
                                LimitPeriod.DAILY -> listOf(15, 30, 60, 120)
                                LimitPeriod.WEEKLY -> listOf(60, 120, 300, 600)
                            }
                            presets.forEachIndexed { index, preset ->
                                val isPresetSelected = ((hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)) == preset
                                val pShape = RoundedCornerShape(8.dp)
                                ZenithButtonWeighted(
                                    onClick = {
                                        hourText = (preset / 60).toString()
                                        minuteText = (preset % 60).toString()
                                    },
                                    text = if (preset >= 60) "${preset / 60}h" else "${preset}m",
                                    type = if (isPresetSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    size = ZenithButtonSize.Small,
                                    selected = isPresetSelected,
                                    shape = pShape,
                                    isFirst = index == 0,
                                    isLast = index == presets.lastIndex,
                                    contentScaleEnabled = false
                                )
                            }
                        }

                Spacer(modifier = Modifier.height(4.dp))

                val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")
                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    dayNames.forEachIndexed { index, dayLabel ->
                        val dayNum = index + 1
                        val isSelected = dayNum in activeDays
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            dayNames.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = {
                                triedNoDays = isSelected && activeDays.size == 1
                                activeDays = if (isSelected) {
                                    if (activeDays.size > 1) activeDays - dayNum else activeDays
                                } else {
                                    activeDays + dayNum
                                }
                            },
                            text = dayLabel,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == dayNames.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }

                if (triedNoDays) WhyLine("At least one day")

                Spacer(modifier = Modifier.height(16.dp))

                PreferenceCategory(title = "Limits")

                CardGroup(shape = topShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Opens",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "How often you may open it before a break",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier.width(72.dp).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BasicTextField(
                                    value = maxUses,
                                    onValueChange = { maxUses = typedCount(maxUses, it, MAX_OPENINGS) },
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ZenithIcon(ZenithIcons.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("Open it for", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "The 3 times you can pick, up to $MAX_OPEN_MINUTES min each",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            times.forEachIndexed { index, time ->
                                Surface(Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                                    BasicTextField(
                                        value = time,
                                        onValueChange = { typed -> times = times.mapIndexed { i, old -> if (i == index) typedCount(old, typed, MAX_OPEN_MINUTES) else old } },
                                        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Time ${index + 1} in minutes" },
                                        decorationBox = { field ->
                                            Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                field()
                                                Text("min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    val label: @Composable (Modifier) -> Unit = { labelModifier ->
                        Row(labelModifier, verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                ZenithIcon(
                                    symbol = ZenithIcons.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = "Opens come back",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "How long until you can open it again",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    val choice: @Composable () -> Unit = {
                        ZenithDropdown(
                            options = refreshOptions,
                            selectedOption = refreshPeriodMinutes,
                            onOptionSelected = { refreshPeriodMinutes = it },
                            width = if (hasLargeLetters) 220.dp else 160.dp
                        )
                    }
                    if (hasLargeLetters) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            label(Modifier)
                            Spacer(Modifier.height(8.dp))
                            choice()
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            label(Modifier.weight(1f))
                            choice()
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Emergency Uses",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Extra opens for when you really need it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier.width(72.dp).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BasicTextField(
                                    value = maxEmergencyUses,
                                    onValueChange = { maxEmergencyUses = typedCount(maxEmergencyUses, it, MAX_EMERGENCY_USES) },
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // As high as what lies over the end of the list.
                Spacer(modifier = Modifier.height(if (isPreventEdit) 200.dp else 120.dp))
                    }
                    // Only over text that scrolls away: at the top it made the app icon pale.
                    if (!isShortScreen && scroll.canScrollBackward) Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                                )
                            )
                    )
                }
            }

            val currentLimit = (hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)
            val currentMaxUses = maxUses.toIntOrNull() ?: 5
            val currentTimes = openMinutes(times)
            val currentMaxEmergency = maxEmergencyUses.toIntOrNull() ?: 3

            val isWeaker = existingShield != null && WeakerRules.weakens(
                existingShield, currentLimit, currentMaxUses, currentMaxEmergency, refreshPeriodMinutes, selectedPeriod, activeDays, currentTimes ?: existingShield.openMinutes
            )
            val isChanged = existingShield == null || currentLimit != existingShield.timeLimitMinutes || currentMaxUses != existingShield.maxUsesPerPeriod ||
                currentMaxEmergency != existingShield.maxEmergencyUses || refreshPeriodMinutes != existingShield.refreshPeriodMinutes ||
                selectedPeriod != existingShield.limitPeriod || activeDays != existingShield.activeDays || currentTimes != existingShield.openMinutes
            val problem = if (currentTimes == null) "Set 3 different times to open it" else limitProblem(currentLimit, currentMaxUses, existingShield?.timeLimitMinutes, existingShield?.maxUsesPerPeriod, isChanged, selectedPeriod == LimitPeriod.DAILY)
            // The card above the button already says why a weaker change is refused.
            val canSave = problem == null && !(isPreventEdit && isWeaker)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
                            startY = 0f,
                            endY = 40f
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = if (isShortScreen) 4.dp else 16.dp)
                    .navigationBarsPadding()
            ) {
                if (isPreventEdit) {
                    Card(
                        onClick = { isLockDetailExpanded = !isLockDetailExpanded },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f).compositeOver(MaterialTheme.colorScheme.surface)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ZenithIcon(
                                    symbol = ZenithIcons.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Only stricter changes for now",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                ZenithIcon(
                                    symbol = if (isLockDetailExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            AnimatedVisibility(visible = isLockDetailExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "More than half of this limit is used. Until it starts again you can only make it stricter.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (problem != null) WhyLine(problem)
                ZenithButton(
                    size = if (isShortScreen) ZenithButtonSize.Medium else ZenithButtonSize.ExtraLarge,
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            if (isWeaker) isWaiting = true
                            else onSave(currentLimit, currentMaxEmergency, currentMaxUses, refreshPeriodMinutes, selectedPeriod, activeDays, currentTimes ?: DEFAULT_OPEN_MINUTES)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = "Save Limit",
                    enabled = canSave
                )
            }
        }
    }
}
