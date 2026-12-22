package com.etrisad.zenith.ui.components

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.SharedMonitoringState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankingWarningBottomSheet(
    onDismiss: () -> Unit,
    onProceed: () -> Unit,
    onDontShowAgain: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    var understandChecked by remember { mutableStateOf(false) }
    var dontShowAgainChecked by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val repository = remember { UserPreferencesRepository(context) }
    val preferences by repository.userPreferencesFlow.collectAsState(initial = UserPreferences())

    val installedBankingApps = remember {
        val allInstalled = context.packageManager.getInstalledApplications(0)
            .map { it.packageName }
            .toSet()
        SharedMonitoringState.FINANCIAL_APPS
            .filter { it in allInstalled }
            .mapNotNull { pkg ->
                try {
                    val info = context.packageManager.getApplicationInfo(pkg, 0)
                    val label = context.packageManager.getApplicationLabel(info).toString()
                    Pair(pkg, label)
                } catch (_: Exception) {
                    null
                }
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                            .verticalScrollWithIndicator(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
            Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.beforeYouContinue),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.zenithIsSafe)) }
                    append(AppStringsHolder.current.t(StringKey.Text.allDataIs))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.processedEntirelyOnYourDevice)) }
                    append(AppStringsHolder.current.t(StringKey.Text.andWord))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.neverLeavesIt)) }
                    append(AppStringsHolder.current.t(StringKey.Text.theAccessibilityServiceIs))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.onlyUsedToDetectWhichApp)) }
                    append(AppStringsHolder.current.t(StringKey.Text.nothingElse))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.someBankingAppsBlock),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.whatYouNeedTo),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "1.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                append(AppStringsHolder.current.t(StringKey.Text.afterEnablingZenith))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.disableItBeforeOpeningAnyMobile)) }
                                append(".")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "2.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                append(AppStringsHolder.current.t(StringKey.Text.ifABankingApp))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.blocksYourAccess)) }
                                append(AppStringsHolder.current.t(StringKey.Text.orShowsASecurityWarningGo))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Developer.settingsAccessibilityZenith)) }
                                append(AppStringsHolder.current.t(StringKey.Text.andTurnItOff))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "3.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                append(AppStringsHolder.current.t(StringKey.Text.youCanSafely))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.reEnableZenithAfterwards)) }
                                append(AppStringsHolder.current.t(StringKey.Text.noDataWasCollectedOrShared))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "4.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                append(AppStringsHolder.current.t(StringKey.Text.youCanAlsoAddSensitiveApps))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.settingsPrivacyDataPrivateHiddenApps)) }
                                append(AppStringsHolder.current.t(StringKey.Text.soZenithWillCompletelyIgnoreThem))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.limitedMode)) }
                                append(AppStringsHolder.current.t(StringKey.Text.underPrivacyDataToReduceAccessibility))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.whyDoesThisHappen)) }
                            append(AppStringsHolder.current.t(StringKey.Text.someBankingAppsDetectThirdParty))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            if (installedBankingApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(AppStringsHolder.current.t(StringKey.Text.bankingAppsDetectedOnYourDevice)) }
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        installedBankingApps.forEach { (pkg, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(260.dp))
                }

                Box(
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
                .padding(16.dp)
                .navigationBarsPadding()
        ) {
            val surfaceColor by animateColorAsState(
                targetValue = if (showError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f),
                label = "errorBg"
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = surfaceColor
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = understandChecked,
                        onCheckedChange = {
                            understandChecked = it
                            showError = false
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = buildAnnotatedString {
                            append(AppStringsHolder.current.t(StringKey.Text.iHaveReadAndUnderstandThe))
                            append(" ")
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            ) { append("*") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedVisibility(
                visible = showError,
                enter = fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f)) + slideInVertically { it / 2 },
                exit = fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f)) + slideOutVertically { it / 2 }
            ) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pleaseCheckThisBox),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = preferences.accessibilityActiveNotificationEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            repository.setAccessibilityActiveNotificationEnabled(checked)
                        }
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.showPersistentWarningNotification),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = dontShowAgainChecked,
                    onCheckedChange = { dontShowAgainChecked = it }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.donTShowThis),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            ZenithGroupedButton(size = ZenithButtonSize.Large) {
                ZenithButtonWeighted(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.back),
                    type = ZenithButtonType.Outlined,
                    isLast = false,
                    size = ZenithButtonSize.ExtraLarge
                )
                ZenithButtonWeighted(
                    onClick = {
                        showError = false
                        if (dontShowAgainChecked) {
                            onDontShowAgain()
                        }
                        onProceed()
                    },
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.proceed),
                    type = ZenithButtonType.Filled,
                    isFirst = false,
                    size = ZenithButtonSize.ExtraLarge,
                    enabled = understandChecked,
                    onDisabledClick = { showError = true }
                )
            }
        }
    }
}
}
