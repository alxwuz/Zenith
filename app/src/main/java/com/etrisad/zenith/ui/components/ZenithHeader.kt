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
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.navigation.Screen
import kotlinx.coroutines.launch

/** Colour of the icons in the page header: white over a sky, quiet over a plain page. */
val LocalHeaderInk = androidx.compose.runtime.compositionLocalOf { Color.Unspecified }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithHeader(
    currentRoute: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    categoryName: String? = null,
    onBack: () -> Unit,
    navigationIcon: @Composable (() -> Unit)? = null,
    info: FeatureInfo? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isDeepScreen = com.etrisad.zenith.ui.navigation.isDeepRoute(currentRoute)

    val sideSlotWidth = 68.dp

    val skyBar = com.etrisad.zenith.ui.sky.LocalSkyBar.current
    val overSky = skyBar.share
    val page = MaterialTheme.colorScheme
    val view = androidx.compose.ui.platform.LocalView.current
    val lightPage = !com.etrisad.zenith.ui.theme.isDarkTheme
    LaunchedEffect(overSky > 0.5f, lightPage) {
        (view.context as? android.app.Activity)?.window?.let {
            androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = lightPage && overSky <= 0.5f
        }
    }

    val ink = androidx.compose.ui.graphics.lerp(page.onSurfaceVariant, Color.White, overSky)
    CompositionLocalProvider(LocalHeaderInk provides ink) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                // Solid behind the title so scrolled rows don't show through it.
                androidx.compose.ui.graphics.SolidColor(page.surface.copy(alpha = 1f - overSky))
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
            animationSpec = snap(delayMillis = 60),
            label = "titlealignment"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .zIndex(1f),
            contentAlignment = BiasAlignment(horizontalBias = titleBias, verticalBias = 0f)
        ) {
            val titleXOffset by animateDpAsState(
                targetValue = if (isDeepScreen) 80.dp else 0.dp,
                animationSpec = snap(delayMillis = 60),
                label = "titleoffset"
            )

            val title = when {
                currentRoute == Screen.Focus.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleFocus)
                currentRoute == Screen.Settings.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.settings)
                currentRoute == Screen.UsageStats.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Permission.usageStats)
                currentRoute == Screen.Bedtime.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.moduleBedtime)
                currentRoute == Screen.GracePeriod.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.gracePeriod)
                currentRoute == Screen.ReelsShield.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.reelsShield)
                currentRoute == Screen.AppCategories.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.appCategories)
                currentRoute == Screen.Lockdown.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.lockdown)
                currentRoute == Screen.TamperProtection.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.tamperProtection)
                currentRoute == Screen.Pomodoro.route -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.pomodoro)
                currentRoute?.startsWith("settings_category") == true -> {
                    val raw = categoryName ?: ""
                    when (raw.lowercase()) {
                        "features" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.features)
                        "appearance" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.appearance)
                        "privacy" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.privacy)
                        "data management" -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.data)
                        else -> raw.replaceFirstChar { if (it.isLowerCase()) it.uppercase() else it.toString() }
                    }.ifEmpty { AppStringsHolder.current.t(StringKey.Features.settings) }
                }
                currentRoute?.startsWith("app_detail") == true -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appDetail)
                currentRoute?.startsWith("category_detail") == true -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.titleCategoryDetail)
                else -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.zenith)
            }

            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    fadeIn(tween(160, delayMillis = 60)).togetherWith(fadeOut(tween(60))).using(SizeTransform(clip = false) { _, _ -> snap() })
                },
                label = "headertitleanimation",
                modifier = Modifier.offset { IntOffset(titleXOffset.roundToPx(), 0) }
            ) { state ->
                val saysItself = remember { !isDeepScreen } // kept while this title fades out
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = state,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Normal,
                        // The main pages say it in their sky.
                        color = androidx.compose.ui.graphics.lerp(page.onSurface, Color.White, overSky).copy(alpha = if (saysItself) 1f - overSky else 1f),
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
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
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
                        .background(ink.copy(alpha = 0.14f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AppStringsHolder.current.t(StringKey.Text.back),
                        tint = ink,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(64.dp)
                .widthIn(min = sideSlotWidth)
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
}
