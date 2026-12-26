package com.etrisad.zenith.ui.screens.home

import com.etrisad.zenith.ui.components.sheetCard
import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.focus.TimeFields
import com.etrisad.zenith.ui.components.focus.hasLargeLetters
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.icons.ZenithIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTimeTargetBottomSheet(
    initialMinutes: Int,
    initialBlockOnTargetReached: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (minutes: Int, blocks: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString()) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString()) }
    var blockOnTargetReached by remember(initialBlockOnTargetReached) { mutableStateOf(initialBlockOnTargetReached) }

    // With large letters "Remove" has no room beside "Save".
    val stacked = hasLargeLetters && initialMinutes > 0

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.sheetCard,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = if (stacked) 180.dp else 100.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.t(StringKey.Home.dailyTargetTitle),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.t(StringKey.Home.dailyTargetSubtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                TimeFields(hourText, minuteText, { hourText = it }, { minuteText = it }, presets = listOf(120, 240, 360, 480))

                Spacer(modifier = Modifier.height(24.dp))
                com.etrisad.zenith.ui.components.focus.PreferenceCategory(title = strings.t(StringKey.Home.settings))
                val toggleShape = RoundedCornerShape(24.dp)
                com.etrisad.zenith.ui.components.focus.CardGroup(
                    shape = toggleShape,
                    containerColor = containerColor
                ) {
                    com.etrisad.zenith.ui.components.focus.SettingsToggle(
                        title = strings.t(StringKey.Home.blockOnLimit),
                        description = strings.t(StringKey.Home.blockOnLimitDesc),
                        checked = blockOnTargetReached,
                        onCheckedChange = { enabled ->
                            blockOnTargetReached = enabled
                        },
                        icon = ZenithIcons.Block,
                        shape = toggleShape
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                val remove = {
                    scope.launch {
                        sheetState.hide()
                        onSave(0, blockOnTargetReached)
                    }
                    Unit
                }
                val save = {
                    scope.launch {
                        sheetState.hide()
                        onSave((hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0), blockOnTargetReached)
                    }
                    Unit
                }
                if (stacked) {
                    ZenithButton(
                        onClick = save, modifier = Modifier.fillMaxWidth(), size = ZenithButtonSize.Large,
                        text = strings.t(StringKey.Home.saveTarget)
                    )
                    Spacer(Modifier.height(4.dp))
                    ZenithButton(
                        onClick = remove, modifier = Modifier.fillMaxWidth(), size = ZenithButtonSize.Large,
                        type = ZenithButtonType.Tonal, text = strings.t(StringKey.Home.remove),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else ZenithGroupedButton {
                    if (initialMinutes > 0) {
                        ZenithButtonWeighted(
                            onClick = remove,
                            text = strings.t(StringKey.Home.remove),
                            type = ZenithButtonType.Tonal,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            weight = 1f,
                            isFirst = true,
                            isLast = false
                        )
                    }
                    ZenithButtonWeighted(
                        onClick = save,
                        text = strings.t(StringKey.Home.saveTarget),
                        weight = 1.5f,
                        isFirst = initialMinutes <= 0,
                        isLast = true
                    )
                }
            }
        }
    }
}
