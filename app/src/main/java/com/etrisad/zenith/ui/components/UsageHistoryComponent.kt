package com.etrisad.zenith.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.etrisad.zenith.data.local.database.UsageGraphLogBuffer
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.axisLabel
import com.etrisad.zenith.ui.viewmodel.chartStep
import com.etrisad.zenith.ui.viewmodel.dropEmptyWeeks
import com.etrisad.zenith.ui.viewmodel.hasData
import java.text.SimpleDateFormat
import java.util.Locale

import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun UsageHistoryCard(
    history: List<DailyUsage>,
    targetMillis: Long,
    focusType: FocusType? = null,
    selectedDateMillis: Long? = null,
    formatDuration: (Long) -> String,
    onDaySelected: (DailyUsage?) -> Unit = {},
    onChunkSelected: (Int) -> Unit = {},
    olderWeekLoader: (suspend (chunkOffset: Int) -> List<DailyUsage>)? = null,
    loaderKey: Any? = null,
    axisLabelFormatter: ((Long) -> String)? = null,
    showGoalMarkers: Boolean = true,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    title: String = "History",
    modifier: Modifier = Modifier
) {
    var internalSelectedDate by rememberSaveable { mutableStateOf<Long?>(null) }
    val effectiveSelectedDate = selectedDateMillis ?: internalSelectedDate
    var olderDays by remember(loaderKey) { mutableStateOf(emptyList<DailyUsage>()) }

    val dateFormat = remember { SimpleDateFormat("dd", Locale.getDefault()) }

    val selectedUsage = remember(history, olderDays, effectiveSelectedDate) {
        history.find { it.date == effectiveSelectedDate }
            ?: olderDays.find { it.date == effectiveSelectedDate }
    }

    LaunchedEffect(history) {
        UsageGraphLogBuffer.d(
            "GRAPH_CARD",
            "RECEIVED[$title]: days=${history.size} zero=${history.count { it.totalTime == 0L }} " +
                "withDb=${history.count { it.hasDatabaseRecord }} withSys=${history.count { it.hasSystemData }} " +
                "maxTotal=${history.maxOfOrNull { it.totalTime } ?: 0L} target=$targetMillis selected=$effectiveSelectedDate"
        )
    }

    Card(
        modifier = modifier.fillMaxWidth().then(if (containerColor.alpha > 0f) Modifier.frostCard(shape) else Modifier),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedContent(
                        targetState = selectedUsage,
                        transitionSpec = {
                            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                    slideInVertically { it / 2 })
                                .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                        slideOutVertically { -it / 2 })
                        },
                        label = "SelectedUsageAnim",
                        modifier = Modifier.height(24.dp)
                    ) { usage ->
                        if (usage != null) {
                            Text(
                                text = formatDuration(usage.totalTime),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.wrapContentHeight()
                            )
                        } else {
                            Spacer(modifier = Modifier.fillMaxHeight())
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            UsageGraph(
                history = history,
                targetMillis = targetMillis,
                focusType = focusType,
                selectedDateMillis = effectiveSelectedDate,
                onDaySelected = { 
                    if (selectedDateMillis == null) {
                        internalSelectedDate = it?.date
                    }
                    onDaySelected(it)
                },
                onChunkSelected = onChunkSelected,
                olderWeekLoader = olderWeekLoader,
                loaderKey = loaderKey,
                axisLabelFormatter = axisLabelFormatter,
                showGoalMarkers = showGoalMarkers,
                onOlderDaysChanged = { olderDays = it }
            )
        }
    }
}
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeekStepperIndicator(
    rangeLabel: String,
    showPrevious: Boolean,
    showNext: Boolean,
    isLoading: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prevAlpha by animateFloatAsState(
        targetValue = if (showPrevious) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "WeekPrevAlpha"
    )
    val nextAlpha by animateFloatAsState(
        targetValue = if (showNext) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "WeekNextAlpha"
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(28.dp).offset(x = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading && !showPrevious) {
                    LoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    FilledTonalIconButton(
                        onClick = { if (showPrevious) onPrevious() },
                        enabled = showPrevious,
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                alpha = prevAlpha
                                val scale = 0.8f + 0.2f * prevAlpha
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.KeyboardArrowLeft,
                            contentDescription = "Previous week",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                AnimatedContent(
                    targetState = rangeLabel,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                slideInVertically { it / 2 })
                            .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                    slideOutVertically { -it / 2 })
                            .using(SizeTransform(clip = false))
                    },
                    contentAlignment = Alignment.Center,
                    label = "WeekRangeLabel"
                ) { label ->
                    Text(
                        text = label.ifEmpty { " " },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Box(
                modifier = Modifier.size(28.dp).offset(x = (-1).dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading && !showNext) {
                    LoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    FilledTonalIconButton(
                        onClick = { if (showNext) onNext() },
                        enabled = showNext,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            alpha = nextAlpha
                            val scale = 0.8f + 0.2f * nextAlpha
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.KeyboardArrowRight,
                        contentDescription = "Next week",
                        modifier = Modifier.size(20.dp)
                    )
                }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UsageGraph(
    history: List<DailyUsage>,
    targetMillis: Long,
    focusType: FocusType? = null,
    selectedDateMillis: Long? = null,
    onDaySelected: (DailyUsage?) -> Unit,
    onChunkSelected: (Int) -> Unit,
    olderWeekLoader: (suspend (chunkOffset: Int) -> List<DailyUsage>)? = null,
    loaderKey: Any? = null,
    axisLabelFormatter: ((Long) -> String)? = null,
    showGoalMarkers: Boolean = true,
    onOlderDaysChanged: (List<DailyUsage>) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val sunnyShape = remember {
        GenericShape { size, _ ->
            val path = MaterialShapes.Sunny.toPath().asComposePath()
            val matrix = Matrix()
            matrix.scale(size.width, size.height)
            path.transform(matrix)
            addPath(path)
        }
    }
    val basePages = remember(history) { history.chunked(7) }
    val basePageCount = basePages.size.coerceAtLeast(1)
    var olderChunks by remember(loaderKey) { mutableStateOf(listOf<List<DailyUsage>>()) }
    var loadingOlder by remember(loaderKey) { mutableStateOf(false) }
    var olderExhausted by remember(loaderKey) { mutableStateOf(false) }

    // Weeks from before there was data are not shown.
    val weeks = remember(olderChunks, history) { dropEmptyWeeks(olderChunks + basePages) { it.hasData } }

    val pagerState = key(history.isNotEmpty(), loaderKey) {
        rememberPagerState(
            initialPage = (weeks.size - 1).coerceAtLeast(0),
            pageCount = { weeks.size.coerceAtLeast(1) }
        )
    }

    fun chunkAt(page: Int): List<DailyUsage> = weeks.getOrNull(page) ?: emptyList()
    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        val current = pagerState.currentPage
        onChunkSelected((pagerState.pageCount - 1) - current)
        if (olderWeekLoader != null && !loadingOlder && !olderExhausted &&
            current <= 1 && history.isNotEmpty()
        ) {
            loadingOlder = true
            try {
                // Empty weeks wait until an older week with data shows that they were only a break.
                var gap = emptyList<List<DailyUsage>>()
                while (true) {
                    val week = olderWeekLoader(olderChunks.size + basePageCount + gap.size).take(7)
                    if (week.size == 7 && week.any { it.hasData }) {
                        val before = weeks.size
                        olderChunks = listOf(week) + gap + olderChunks
                        onOlderDaysChanged(olderChunks.flatten())
                        val added = dropEmptyWeeks(olderChunks + basePages) { it.hasData }.size - before
                        if (pagerState.currentPage == current) pagerState.scrollToPage(current + added)
                        break
                    }
                    gap = listOf(week) + gap
                    if (week.size < 7 || gap.size >= 12) {
                        olderExhausted = true
                        break
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                loadingOlder = false
            }
        }
    }
    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, weeks.size) {
        if (pagerState.isScrollInProgress || olderChunks.size <= 4) return@LaunchedEffect
        val current = pagerState.currentPage
        val curOffset = (weeks.size - 1) - current
        var drop = 0
        while (drop < olderChunks.size && ((weeks.size - 1) - drop) > curOffset + 3) drop++
        if (drop > 0) {
            olderChunks = olderChunks.drop(drop)
            onOlderDaysChanged(olderChunks.flatten())
            olderExhausted = false
            val removed = weeks.size - dropEmptyWeeks(olderChunks + basePages) { it.hasData }.size
            pagerState.scrollToPage((current - removed).coerceAtLeast(0))
        }
    }

    var hasInitializedPager by remember(history.isNotEmpty(), loaderKey) { mutableStateOf(false) }
    var lastFollowDate by remember(loaderKey) { mutableStateOf<Long?>(null) }
    val selectionTargetPage = remember(selectedDateMillis, weeks) {
        if (selectedDateMillis == null) -1
        else weeks.indexOfFirst { week -> week.any { it.date == selectedDateMillis } }
    }
    LaunchedEffect(selectionTargetPage, selectedDateMillis) {
        if (!hasInitializedPager) {
            if (history.isNotEmpty()) {
                val initial = if (selectionTargetPage != -1) selectionTargetPage
                else (weeks.size - 1).coerceAtLeast(0)
                pagerState.scrollToPage(initial)
                hasInitializedPager = true
            }
        } else if (selectedDateMillis != lastFollowDate &&
            selectionTargetPage != -1 && selectionTargetPage != pagerState.currentPage
        ) {
            pagerState.animateScrollToPage(
                page = selectionTargetPage,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        lastFollowDate = selectedDateMillis
    }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val todayDate = remember { dateFormat.format(System.currentTimeMillis()) }

    var animateTrigger by remember { mutableStateOf(false) }

    LaunchedEffect(history) {
        if (history.isNotEmpty() && !animateTrigger) {
            kotlinx.coroutines.delay(200)
            animateTrigger = true
        }
    }

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageData = chunkAt(pageIndex)
                val isOlderChunk = pageIndex < olderChunks.size
                var chunkEntered by remember(pageData.firstOrNull()?.date, pageData.size) {
                    mutableStateOf(!isOlderChunk)
                }
                LaunchedEffect(pageData.firstOrNull()?.date, pageData.size) {
                    if (isOlderChunk && !chunkEntered) {
                        kotlinx.coroutines.delay(60)
                        chunkEntered = true
                    }
                }
                val pageAnimate = animateTrigger && chunkEntered

                val pageMax = remember(pageData, targetMillis) {
                    val raw = (pageData.maxOfOrNull { it.totalTime } ?: 0L)
                        .coerceAtLeast(targetMillis)
                        .coerceAtLeast(60 * 1000L)
                    
                    chartStep(raw) * 3
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        repeat(4) { i ->
                            val currentMillis = (pageMax * (3 - i) / 3)
                            val labelText = axisLabelFormatter?.invoke(currentMillis) ?: axisLabel(currentMillis, pageMax / 3)

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.fillMaxWidth(),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }
                    }

                    val goalRatio = (targetMillis.toFloat() / pageMax).coerceIn(0f, 1f)
                    val animatedGoalRatio by animateFloatAsState(
                        targetValue = goalRatio,
                        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow)
                    )

                    val goalLineColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                    if (targetMillis > 0) {
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 32.dp, start = 20.dp)
                        ) {
                            val y = size.height * (1f - animatedGoalRatio)
                            drawLine(
                                color = goalLineColor,
                                start = androidx.compose.ui.geometry.Offset(0f, y),
                                end = androidx.compose.ui.geometry.Offset(size.width, y),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 32.dp, start = 20.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        pageData.forEach { usage ->
                            val isSelected = selectedDateMillis == usage.date
                            val targetHeight = if (pageAnimate) (usage.totalTime.toFloat() / pageMax).coerceIn(0.01f, 1f) else 0.01f
                            val animatedHeight by animateFloatAsState(
                                targetValue = targetHeight,
                                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
                            )

                            val isGoalAchieved = targetMillis > 0 && usage.totalTime <= targetMillis && usage.hasData

                            val isToday = usage.isLive || dateFormat.format(usage.date) == todayDate
                            val baseColor = if (isGoalAchieved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            val currentAlpha = when {
                                isSelected -> 1f
                                isToday -> 0.8f
                                else -> 0.4f
                            }
                            val barColor = baseColor.copy(alpha = currentAlpha)

                            val isInside = animatedHeight > 0.22f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        onDaySelected(if (isSelected) null else usage)
                                    }
                            ) {
                                if (showGoalMarkers && isGoalAchieved && !isInside) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 44.dp)
                                            .fillMaxWidth(0.62f)
                                            .aspectRatio(1f)
                                            .clip(sunnyShape)
                                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = currentAlpha)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ZenithIcon(
                                            symbol = ZenithIcons.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiary,
                                            modifier = Modifier.fillMaxSize(0.6f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        // Sideways and on tablets bars, not blobs.
                                        .widthIn(max = 44.dp)
                                        .fillMaxWidth(0.9f)
                                        .fillMaxHeight(animatedHeight)
                                        .clip(CircleShape)
                                        .background(barColor),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (showGoalMarkers && isGoalAchieved && isInside) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 8.dp)
                                                .fillMaxWidth(0.68f)
                                                .aspectRatio(1f)
                                                .clip(sunnyShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.fillMaxSize(0.6f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(start = 20.dp)
                            .height(26.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        pageData.forEach { usage ->
                            val isSelected = selectedDateMillis == usage.date
                            val indicatorColor = when {
                                usage.totalTime == 0L && !usage.isLive -> MaterialTheme.colorScheme.error
                                usage.isLive -> MaterialTheme.colorScheme.tertiary
                                usage.hasDatabaseRecord -> MaterialTheme.colorScheme.primary
                                usage.hasSystemData -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.error
                            }

                            val animatedIndicatorColor by animateColorAsState(
                                targetValue = if (pageAnimate) indicatorColor else indicatorColor.copy(alpha = 0f),
                                animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessVeryLow)
                            )
                            val animatedWidth by animateDpAsState(
                                targetValue = if (pageAnimate) 12.dp else 0.dp,
                                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
                            )

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = com.etrisad.zenith.util.DateTimeUtils.formatNarrowWeekday(usage.date),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .width(animatedWidth.coerceAtMost(8.dp))
                                            .height(0.dp)
                                            .clip(CircleShape)
                                            .background(Color.Transparent)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val showTodayButton by remember {
                derivedStateOf { pagerState.currentPage < pagerState.pageCount - 1 }
            }

            val buttonAlpha by animateFloatAsState(
                targetValue = if (showTodayButton) 1f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "TodayButtonAlpha"
            )
            val buttonScale by animateFloatAsState(
                targetValue = if (showTodayButton) 1f else 0.8f,
                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                label = "TodayButtonScale"
            )

            if (buttonAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .graphicsLayer {
                            alpha = buttonAlpha
                            scaleX = buttonScale
                            scaleY = buttonScale
                        }
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.pageCount - 1)
                            }
                        },
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 2.dp
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ZenithIcon(
                                symbol = ZenithIcons.Today,
                                contentDescription = "Today",
                                modifier = Modifier.size(16.dp)
                            )
                            ZenithIcon(
                                symbol = ZenithIcons.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        val visibleChunk = chunkAt(pagerState.currentPage)
        val rangeLabel = remember(visibleChunk) {
            if (visibleChunk.isEmpty()) ""
            else com.etrisad.zenith.util.DateTimeUtils.formatDateRange(
                visibleChunk.first().date,
                visibleChunk.last().date
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            WeekStepperIndicator(
                rangeLabel = rangeLabel,
                showPrevious = pagerState.currentPage > 0,
                showNext = pagerState.currentPage < pagerState.pageCount - 1,
                isLoading = loadingOlder,
                onPrevious = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                onNext = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            )
        }
    }
}
