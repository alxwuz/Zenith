package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.scrollIndicator
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.util.isCoreSystemPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WhitelistAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isPreinstalledApp: Boolean = false
)

@Composable
fun WhitelistBottomSheet(
    initialWhitelisted: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
    title: String = AppStringsHolder.current.t(StringKey.General.bypassRestrictions),
    subtitle: String = AppStringsHolder.current.t(StringKey.Text.stillTrackedInStatsButSkips),
    allowedPackages: Set<String>? = null,
    priorityPackages: Set<String> = emptySet(),
    autoSelectSystemApps: Boolean = true,
    include: (WhitelistAppInfo) -> Boolean = { allowedPackages == null || it.packageName in allowedPackages }
) {
    var selectedApps by remember { mutableStateOf(initialWhitelisted) }
    AppListSheet(
        title = title,
        subtitle = subtitle,
        selectedApps = selectedApps,
        onToggle = { pkg -> selectedApps = if (pkg in selectedApps) selectedApps - pkg else selectedApps + pkg },
        onDismiss = onDismiss,
        onSave = { onSave(selectedApps) },
        priorityPackages = priorityPackages,
        include = include,
        onLoaded = { apps ->
            if (initialWhitelisted.isEmpty() && allowedPackages == null && autoSelectSystemApps) {
                selectedApps = apps.filter { it.isSystemApp }.mapTo(HashSet()) { it.packageName }
            }
        }
    )
}

private fun loadApps(pm: PackageManager, priorityPackages: Set<String>, include: (WhitelistAppInfo) -> Boolean): List<WhitelistAppInfo> {
    val installedApps = try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
    } catch (_: Exception) {
        emptyList()
    }
    return installedApps.map {
        val isSystemFlag = (it.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        val isNormalApp = pm.getLaunchIntentForPackage(it.packageName) != null && !isCoreSystemPackage(it.packageName)
        WhitelistAppInfo(
            packageName = it.packageName,
            appName = pm.getApplicationLabel(it).toString(),
            isSystemApp = isSystemFlag && !isNormalApp,
            isPreinstalledApp = isSystemFlag && isNormalApp
        )
    }.filter(include).sortedWith(
        compareBy(
            { it.packageName !in priorityPackages },
            { it.isPreinstalledApp || it.isSystemApp },
            { it.isSystemApp },
            { it.appName.lowercase() }
        )
    )
}

/** The searchable app list behind every "pick apps" sheet. [header] sits between the text and the search field. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppListSheet(
    title: String,
    subtitle: String,
    selectedApps: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    searchPlaceholder: String = AppStringsHolder.current.t(StringKey.Focus.searchApps),
    saveDescription: String = AppStringsHolder.current.t(StringKey.General.saveSelection),
    priorityPackages: Set<String> = emptySet(),
    include: (WhitelistAppInfo) -> Boolean = { true },
    onLoaded: (List<WhitelistAppInfo>) -> Unit = {},
    header: @Composable () -> Unit = {}
) {
    val pm = LocalContext.current.packageManager
    var apps by remember { mutableStateOf<List<WhitelistAppInfo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadApps(pm, priorityPackages, include) }
        onLoaded(apps)
        isLoading = false
    }

    val filteredApps = remember(searchQuery, apps) {
        if (searchQuery.isBlank()) apps
        else apps.filter { it.appName.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true) }
    }

    val userApps = remember(filteredApps) { filteredApps.filter { !it.isSystemApp && !it.isPreinstalledApp } }
    val preinstalledApps = remember(filteredApps) { filteredApps.filter { it.isPreinstalledApp } }
    val systemApps = remember(filteredApps) { filteredApps.filter { it.isSystemApp } }
    var isSystemAppsExpanded by remember { mutableStateOf(false) }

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
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    header()

                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                onSearch = { },
                                expanded = false,
                                onExpandedChange = {},
                                placeholder = { Text(searchPlaceholder) },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Outlined.Close, contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.clearSearch))
                                        }
                                    }
                                }
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        content = {}
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithContainedLoadingIndicator()
                    }
                } else {
                    val scrollIndicatorState = rememberLazyListState()
                    LazyColumn(
                        state = scrollIndicatorState,
                        modifier = Modifier.scrollIndicator(scrollIndicatorState).weight(1f, fill = false),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 100.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (searchQuery.isNotEmpty()) {
                            itemsIndexed(
                                filteredApps,
                                key = { _, app -> app.packageName }
                            ) { index, app ->
                                WhitelistAppItem(
                                    app = app,
                                    isSelected = app.packageName in selectedApps,
                                    shape = getAdaptiveShape(index, filteredApps.size),
                                    modifier = Modifier.animateItem(),
                                    onToggle = { onToggle(app.packageName) }
                                )
                            }
                        } else {
                            if (userApps.isNotEmpty()) {
                                item(key = "user_apps_header") {
                                    Text(
                                        com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.userApps),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp, start = 4.dp)
                                    )
                                }
                                itemsIndexed(
                                    userApps,
                                    key = { _, app -> app.packageName }
                                ) { index, app ->
                                    WhitelistAppItem(
                                        app = app,
                                        isSelected = app.packageName in selectedApps,
                                        shape = getAdaptiveShape(index, userApps.size),
                                        modifier = Modifier.animateItem(),
                                        onToggle = { onToggle(app.packageName) }
                                    )
                                }
                            }

                            if (preinstalledApps.isNotEmpty()) {
                                item(key = "preinstalled_apps_header") {
                                    Text(
                                        com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.preinstalledApps),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp)
                                    )
                                }
                                itemsIndexed(
                                    preinstalledApps,
                                    key = { _, app -> app.packageName }
                                ) { index, app ->
                                    WhitelistAppItem(
                                        app = app,
                                        isSelected = app.packageName in selectedApps,
                                        shape = getAdaptiveShape(index, preinstalledApps.size),
                                        modifier = Modifier.animateItem(),
                                        onToggle = { onToggle(app.packageName) }
                                    )
                                }
                            }

                            if (systemApps.isNotEmpty()) {
                                item(key = "system_apps_header") {
                                    Surface(
                                        onClick = { isSystemAppsExpanded = !isSystemAppsExpanded },
                                        shape = RoundedCornerShape(24.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                    ) {
                                        ListItem(
                                            headlineContent = {
                                                Text(
                                                    com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.systemApps),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            supportingContent = {
                                                Text(AppStringsHolder.current.t(StringKey.Text.appsHiddenByDefault, systemApps.size))
                                            },
                                            trailingContent = {
                                                Icon(
                                                    imageVector = if (isSystemAppsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                                    contentDescription = null
                                                )
                                            },
                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                        )
                                    }
                                }

                                if (isSystemAppsExpanded) {
                                    itemsIndexed(
                                        systemApps,
                                        key = { _, app -> app.packageName }
                                    ) { index, app ->
                                        WhitelistAppItem(
                                            app = app,
                                            isSelected = app.packageName in selectedApps,
                                            shape = getAdaptiveShape(index, systemApps.size),
                                            modifier = Modifier.animateItem(),
                                            onToggle = { onToggle(app.packageName) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onSave()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(24.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = saveDescription)
            }
        }
    }
}

@Composable
private fun getAdaptiveShape(index: Int, size: Int): RoundedCornerShape {
    return when {
        size == 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 24.dp,
            bottomStart = 8.dp,
            bottomEnd = 8.dp
        )
        index == size - 1 -> RoundedCornerShape(
            topStart = 8.dp,
            topEnd = 8.dp,
            bottomStart = 24.dp,
            bottomEnd = 24.dp
        )
        else -> RoundedCornerShape(8.dp)
    }
}

@Composable
fun WhitelistAppItem(
    app: WhitelistAppInfo,
    isSelected: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.98f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "scale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    Card(
        onClick = onToggle,
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        ListItem(
            headlineContent = { Text(app.appName, fontWeight = FontWeight.Bold) },
            supportingContent = {
                Column {
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                    if (app.isSystemApp) {
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Whitelist.systemCore),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (app.isPreinstalledApp) {
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Whitelist.preinstalled),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            },
            leadingContent = {
                com.etrisad.zenith.ui.components.AppIconImage(
                    packageName = app.packageName,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    contentDescription = app.appName
                )
            },
            trailingContent = {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    )
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}
