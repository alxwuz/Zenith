package com.etrisad.zenith.ui.components

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class SmoothedHeaderValues(
    val alpha: State<Float>,
    val offset: State<Float>
)

@Composable
private fun rememberSmoothedHeaderValues(state: TopAppBarState): SmoothedHeaderValues {
    val alpha = animateFloatAsState(
        targetValue = (1f - state.collapsedFraction).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.smoothedheaderalpha)
    )
    val offset = animateFloatAsState(
        targetValue = state.heightOffset,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.smoothedheaderoffset)
    )
    return SmoothedHeaderValues(alpha, offset)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithHeader(
    currentRoute: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    isNavRailVisible: Boolean = false,
    userName: String = AppStringsHolder.current.t(StringKey.Text.user),
    categoryName: String? = null,
    categoryDetailName: String? = null,
    pausePointTypeName: String? = null,
    onBack: () -> Unit,
    navigationIcon: @Composable (() -> Unit)? = null,
    info: FeatureInfo? = null,
    infoNextToAction: Boolean = false,
    overMedia: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isHome = currentRoute == Screen.Home.route
    val isDeepScreen =
        currentRoute == Screen.UsageStats.route || 
        currentRoute == Screen.Bedtime.route ||
        currentRoute == Screen.GracePeriod.route ||
        currentRoute == Screen.EyeCare.route ||
        currentRoute == Screen.ReelsShield.route ||
        currentRoute == Screen.RedirectShield.route ||
        currentRoute == Screen.AppCategories.route ||
        currentRoute == Screen.Lockdown.route ||
        currentRoute == Screen.TamperProtection.route ||
        currentRoute == Screen.DatabaseDebug.route ||
        currentRoute == Screen.DataRepairment.route ||
        currentRoute == Screen.FontTest.route ||
        currentRoute == Screen.GSFlexCustomizer.route ||
        currentRoute == Screen.SystemUsageDebug.route ||
        currentRoute == Screen.OverlayAppearance.route ||
        currentRoute == Screen.Pomodoro.route ||
        currentRoute == Screen.PausePoint.route ||
        currentRoute?.startsWith("pause_point_type") == true ||
        currentRoute?.startsWith("settings_category") == true ||
        currentRoute == Screen.LanguageSettings.route ||
        currentRoute?.startsWith("translation_") == true ||
        currentRoute?.startsWith("app_detail") == true ||
        currentRoute?.startsWith("category_detail") == true ||
        currentRoute == Screen.Profile.route ||
        currentRoute == Screen.Recap.route

    val sideSlotWidth = 68.dp

    val smoothed = rememberSmoothedHeaderValues(scrollBehavior.state)
    val smoothedAlpha = smoothed.alpha
    val smoothedOffset = smoothed.offset

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = smoothedAlpha.value }
            .background(
                if (overMedia) {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                } else {
                    // Solid behind the title so scrolled rows don't show through it.
                    androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surface)
                }
            )
    ) {
        CenterAlignedTopAppBar(
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            navigationIcon = {},
            title = {},
            actions = {},
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            )
        )

        val titleBias by animateFloatAsState(
            targetValue = if (isDeepScreen) -1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.titlealignment)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.08f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(1f),
            contentAlignment = BiasAlignment(horizontalBias = titleBias, verticalBias = 0f)
        ) {
            val titleXOffset by animateDpAsState(
                targetValue = if (isDeepScreen) 80.dp else 0.dp,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.titleoffset)
            )

            val title = when {
                isHome -> "home_header"
                currentRoute == Screen.Focus.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleFocus)
                currentRoute == Screen.Settings.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.settings)
                currentRoute == Screen.UsageStats.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Permission.usageStats)
                currentRoute == Screen.Bedtime.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleBedtime)
                currentRoute == Screen.GracePeriod.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.gracePeriod)
                currentRoute == Screen.EyeCare.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.eyeCare)
                currentRoute == Screen.ReelsShield.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.reelsShield)
                currentRoute == Screen.RedirectShield.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.redirectShield)
                currentRoute == Screen.AppCategories.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.appCategories)
                currentRoute == Screen.Lockdown.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.lockdown)
                currentRoute == Screen.TamperProtection.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.tamperProtection)
                currentRoute == Screen.DatabaseDebug.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.DataRepairment.database)
                currentRoute == Screen.DataRepairment.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleDataRepairment)
                currentRoute == Screen.FontTest.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.m3ExpressiveEditor)
                currentRoute == Screen.GSFlexCustomizer.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.gsFlexDesigner)
                currentRoute == Screen.SystemUsageDebug.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.systemUsageFetch)
                currentRoute == Screen.OverlayAppearance.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Appearance.overlayAppearance)
                currentRoute == Screen.Pomodoro.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.pomodoro)
                currentRoute == Screen.PausePoint.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.pausePoint)
        currentRoute == Screen.Profile.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleProfile)
                currentRoute == Screen.Recap.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.recap)
                currentRoute?.startsWith("pause_point_type") == true ->
                    pausePointTypeName?.ifEmpty { null } ?: com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.pausePoint)
                currentRoute?.startsWith("settings_category") == true -> {
                    val raw = categoryName ?: ""
                    when (raw.lowercase()) {
                        "developer" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.developer)
                        "features" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.features)
                        "appearance" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.appearance)
                        "performance" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.performance)
                        "data management" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.data)
                        else -> raw.replaceFirstChar { if (it.isLowerCase()) it.uppercase() else it.toString() }
                    }.ifEmpty { AppStringsHolder.current.t(StringKey.Features.settings) }
                }
                currentRoute == Screen.LanguageSettings.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Appearance.languageCard)
                currentRoute == Screen.TranslationLanguages.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.translations)
                currentRoute?.startsWith("translation_strings") == true -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.strings)
                currentRoute?.startsWith("app_detail") == true -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appDetail)
                currentRoute?.startsWith("category_detail") == true -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.titleCategoryDetail)
                else -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.zenith)
            }

            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.92f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.92f))
                },
                label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.headertitleanimation),
                modifier = Modifier.offset(x = titleXOffset)
            ) { state ->
                if (state == "home_header") {
                    val greeting = remember {
                        listOf(
                            AppStringsHolder.current.t(StringKey.Text.welcomeBack),
                            AppStringsHolder.current.t(StringKey.Ui.stayFocused),
                            AppStringsHolder.current.t(StringKey.Text.keepGoing),
                            AppStringsHolder.current.t(StringKey.Text.stayStrong),
                            AppStringsHolder.current.t(StringKey.Text.youGotThis)
                        ).random()
                    }
                    var stage by remember { mutableStateOf(0) }
                    LaunchedEffect(Unit) {
                        delay(1700)
                        stage = 1
                        delay(1700)
                        stage = 2
                    }

                    AnimatedContent(
                        targetState = stage,
                        transitionSpec = {
                            (fadeIn() + slideInVertically { it / 2 })
                                .togetherWith(fadeOut() + slideOutVertically { -it / 2 })
                        },
                        label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.homeappnameanimation),
                        // Clear of the icons on both sides (equal, so the title stays centred).
                        modifier = Modifier.padding(horizontal = 104.dp)
                    ) { currentStage ->
                        // Long greetings or names shrink to fit instead of running into the icons.
                        var fontScale by remember(currentStage) { mutableFloatStateOf(1f) }
                        val base = MaterialTheme.typography.headlineSmall
                        Text(
                            text = when (currentStage) {
                                0 -> greeting
                                1 -> userName
                                else -> "Zenith"
                            },
                            style = base.copy(fontSize = base.fontSize * fontScale),
                            fontWeight = if (currentStage == 2) FontWeight.Medium else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { if (it.hasVisualOverflow && fontScale > 0.6f) fontScale *= 0.9f }
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (isDeepScreen) TextAlign.Start else TextAlign.Center,
                            maxLines = 1
                        )
                        if (currentRoute == Screen.ReelsShield.route) {
                            val coroutineScope = rememberCoroutineScope()
                            val tooltipState = rememberTooltipState(isPersistent = true)
                            ZenithTooltipBox(
                                tooltipText = AppStringsHolder.current.t(StringKey.Text.beta),
                                state = tooltipState,
                                arrowPosition = TooltipArrowPosition.TopCenter
                            ) {
                                Surface(
                                    onClick = {
                                        coroutineScope.launch {
                                            if (tooltipState.isVisible) tooltipState.dismiss() else tooltipState.show()
                                        }
                                    },
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "β",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(2f),
            contentAlignment = Alignment.CenterStart
        ) {
            navigationIcon?.invoke()

            AnimatedVisibility(
                visible = isDeepScreen,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                        scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) +
                        slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                       scaleOut(targetScale = 0.92f) +
                       slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessLow))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, smoothedOffset.value.roundToInt()) }
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
                .graphicsLayer {
                    val alpha = smoothedAlpha.value
                    this.alpha = alpha
                    val scale = 1f - ((1f - alpha) * 0.12f)
                    scaleX = scale
                    scaleY = scale
                }
                .zIndex(3f),
            contentAlignment = Alignment.CenterEnd
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnimatedVisibility(
                    visible = info != null,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(
                                initialScale = 0.7f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) +
                            slideInHorizontally(
                                initialOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleOut(
                                targetScale = 0.7f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            slideOutHorizontally(
                                targetOffsetX = { it / 2 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                ) {
                    // Keeps the last text so the button can still fade out.
                    var shown by remember { mutableStateOf(info) }
                    if (info != null) shown = info
                    InfoButton(
                        title = shown?.title.orEmpty(),
                        text = shown?.summary.orEmpty(),
                        modifier = Modifier.size(48.dp),
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.screenInfo)
                    )
                }
                actions()
            }
        }
    }
}
