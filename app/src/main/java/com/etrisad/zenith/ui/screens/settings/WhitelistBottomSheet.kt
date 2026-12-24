package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.components.focus.isShortScreen
import com.etrisad.zenith.ui.components.focus.hasLargeLetters
import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

data class WhitelistAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isPreinstalledApp: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WhitelistBottomSheet(
    initialWhitelisted: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
    title: String = "Apps that skip limits",
    subtitle: String = "Still counted in stats, but never closed.",
    allowedPackages: Set<String>? = null,
    priorityPackages: Set<String> = emptySet(),
    autoSelectSystemApps: Boolean = true
) {
    val context = LocalContext.current
    val pm = context.packageManager
    
    var apps by remember { mutableStateOf<List<WhitelistAppInfo>>(emptyList()) }
    var selectedApps by remember { mutableStateOf(initialWhitelisted) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }

    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val installedApps = com.etrisad.zenith.util.InstalledAppsCache.getAllInstalledApps(context)

            val mappedApps = installedApps
                .filter { allowedPackages == null || it.packageName in allowedPackages }
                // Zenith itself is never closed, whatever is picked here.
                .filter { it.packageName != context.packageName }
                .map { app ->
                    val pkg = app.packageName
                    val isCoreComponent = isCoreSystemPackage(pkg)

                    WhitelistAppInfo(
                        packageName = pkg,
                        appName = app.label,
                        isSystemApp = isFoldedSystemApp(app),
                        isPreinstalledApp = app.isSystemApp && app.hasLauncher && !isCoreComponent
                    )
                }.sortedWith(
                    compareBy(
                        { it.packageName !in priorityPackages },
                        { it.isPreinstalledApp || it.isSystemApp },
                        { it.isSystemApp },
                        { it.appName.lowercase() }
                    )
                )

            apps = mappedApps

            if (initialWhitelisted.isEmpty()) {
                selectedApps = if (allowedPackages != null || !autoSelectSystemApps) {
                    emptySet()
                } else {
                    mappedApps.asSequence().filter { it.isSystemApp }.map { it.packageName }.toSet()
                }
            }
            isLoading = false
        }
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
                // With large letters it would fill the whole sheet, so there it scrolls away with the list.
                val isTight = hasLargeLetters || isShortScreen
                val header = @Composable {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTight) 0.dp else 16.dp)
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

                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                onSearch = { },
                                expanded = false,
                                onExpandedChange = {},
                                placeholder = { Text("Search apps...") },
                                leadingIcon = { ZenithIcon(ZenithIcons.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            ZenithIcon(ZenithIcons.Close, contentDescription = "Clear search")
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
                }
                if (!isTight || isLoading) header()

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
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 100.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isTight) item(key = "header") { header() }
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
                                    onToggle = {
                                        selectedApps = if (app.packageName in selectedApps) {
                                            selectedApps - app.packageName
                                        } else {
                                            selectedApps + app.packageName
                                        }
                                    }
                                )
                            }
                        } else {
                            if (userApps.isNotEmpty()) {
                                item(key = "user_apps_header") {
                                    Text(
                                        "User Apps",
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
                                        onToggle = {
                                            selectedApps = if (app.packageName in selectedApps) {
                                                selectedApps - app.packageName
                                            } else {
                                                selectedApps + app.packageName
                                            }
                                        }
                                    )
                                }
                            }

                            if (preinstalledApps.isNotEmpty()) {
                                item(key = "preinstalled_apps_header") {
                                    Text(
                                        "Preinstalled Apps",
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
                                        onToggle = {
                                            selectedApps = if (app.packageName in selectedApps) {
                                                selectedApps - app.packageName
                                            } else {
                                                selectedApps + app.packageName
                                            }
                                        }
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
                                                    "System Apps",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            supportingContent = {
                                                Text("Hidden by default: ${systemApps.size}")
                                            },
                                            trailingContent = {
                                                ZenithIcon(
                                                    symbol = if (isSystemAppsExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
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
                                            onToggle = {
                                                selectedApps = if (app.packageName in selectedApps) {
                                                    selectedApps - app.packageName
                                                } else {
                                                    selectedApps + app.packageName
                                                }
                                            }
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
                        onSave(selectedApps)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(24.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                ZenithIcon(ZenithIcons.ArrowForward, contentDescription = "Save selection")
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
                            text = "System Core",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (app.isPreinstalledApp) {
                        Text(
                            text = "Preinstalled",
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

private fun isCoreSystemPackage(pkg: String): Boolean =
    pkg == "android" ||
        pkg.startsWith("com.android.settings") ||
        pkg.startsWith("com.android.systemui") ||
        pkg.startsWith("com.android.shell") ||
        pkg.startsWith("com.android.phone") ||
        pkg.startsWith("com.android.angle") ||
        pkg.startsWith("com.android.providers") ||
        pkg.startsWith("com.google.android.angle") ||
        pkg.startsWith("com.google.android.setupwizard") ||
        pkg.contains("restore") ||
        pkg.contains("overlay") ||
        pkg.contains("documentsui")

/** A system tool that the list keeps folded away under "System Apps". */
private fun isFoldedSystemApp(app: com.etrisad.zenith.util.InstalledAppsCache.CachedAppInfo) =
    app.isSystemApp && (!app.hasLauncher || isCoreSystemPackage(app.packageName))

internal fun countShownPicks(installed: List<com.etrisad.zenith.util.InstalledAppsCache.CachedAppInfo>, picked: Set<String>): Int =
    installed.count { it.packageName in picked && !isFoldedSystemApp(it) }
