package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ZenithSearchBar
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MultiAppPickerBottomSheet(
    uiState: FocusUiState,
    onDismiss: () -> Unit,
    onAppToggled: (String) -> Unit,
    onConfirm: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    title: String = "Select Apps for Schedule",
    maxSelection: Int? = null,
    allowEmptySelection: Boolean = false
) {
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectionCount = uiState.selectedAppsForSchedule.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (maxSelection != null) {
                            Text(
                                text = "$selectionCount/$maxSelection",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ZenithSearchBar(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = "Search apps..."
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    MultiAppsContent(
                        uiState = uiState,
                        onAppToggled = onAppToggled
                    )
                }
            }

            val canConfirm = allowEmptySelection || selectionCount > 0
            if (!canConfirm) {
                Surface(
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.BottomStart).windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 24.dp, end = 96.dp, bottom = 34.dp)
                ) {
                    Text("Pick at least one app", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            FloatingActionButton(
                onClick = {
                    if (!canConfirm) return@FloatingActionButton
                    scope.launch {
                        sheetState.hide()
                        onConfirm()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(24.dp),
                containerColor = if (canConfirm) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
            ) {
                ZenithIcon(
                    ZenithIcons.ArrowForward,
                    contentDescription = "Next",
                    tint = if (canConfirm) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal fun filterPickerApps(apps: List<AppInfo>, query: String): List<AppInfo> {
    val search = query.trim()
    if (search.isEmpty()) return apps
    return apps.filter {
        it.appName.contains(search, ignoreCase = true) ||
            it.packageName.contains(search, ignoreCase = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MultiAppsContent(
    uiState: FocusUiState,
    onAppToggled: (String) -> Unit
) {
    val installedPackageSet = remember(uiState.installedApps, uiState.installedPackages) {
        uiState.installedPackages + uiState.installedApps.map { it.packageName }
    }

    val deletedSelectedApps = remember(uiState.selectedAppsForSchedule, installedPackageSet) {
        if (installedPackageSet.isEmpty()) {
            emptyList()
        } else {
            uiState.selectedAppsForSchedule
                .filterNot { it in installedPackageSet || it.startsWith("zenith-web:") }
                .sorted()
                .map { pkg ->
                    AppInfo(
                        packageName = pkg,
                        appName = "Deleted App"
                    )
                }
        }
    }

    val baseApps = (uiState.topApps + uiState.installedApps).distinctBy { it.packageName }
    val allAppsUnfiltered = remember(baseApps, deletedSelectedApps) {
        (deletedSelectedApps + baseApps).distinctBy { it.packageName }
    }

    val allApps = filterPickerApps(
        allAppsUnfiltered,
        uiState.searchQuery
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 100.dp
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (allApps.isEmpty() && uiState.searchQuery.isNotBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(32.dp).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No apps found for \"${uiState.searchQuery.trim()}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
        itemsIndexed(
            allApps,
            key = { _, app -> app.packageName }
        ) { index, app ->
            val isSelected = app.packageName in uiState.selectedAppsForSchedule
            val itemScale by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0.98f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "itemScale"
            )

            val containerColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "containerColor"
            )

            val shape = when {
                allApps.size == 1 -> RoundedCornerShape(24.dp)
                index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                index == allApps.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                else -> RoundedCornerShape(8.dp)
            }

            Box(
                modifier = Modifier.animateItem(
                    fadeInSpec = spring(stiffness = Spring.StiffnessLow),
                    fadeOutSpec = spring(stiffness = Spring.StiffnessLow),
                    placementSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)
                )
            ) {
                AppPickerItem(
                    app = app,
                    shape = shape,
                    onClick = { onAppToggled(app.packageName) },
                    isSelected = isSelected,
                    itemScale = itemScale,
                    containerColor = containerColor,
                    showCheckbox = true
                )
            }
        }
    }
}


