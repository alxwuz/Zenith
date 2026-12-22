package com.etrisad.zenith.ui.screens.profile

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.scrollIndicator
import com.etrisad.zenith.ui.screens.recap.ExportRatioBottomSheet
import com.etrisad.zenith.ui.screens.recap.exportColorScheme
import androidx.compose.ui.graphics.luminance
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.components.StreakCard
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.levelCardSharedKey
import com.etrisad.zenith.ui.components.levelBadgeSharedKey
import com.etrisad.zenith.ui.components.levelXpSharedKey
import com.etrisad.zenith.ui.components.StaggeredItem
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import com.etrisad.zenith.ui.components.focus.appIconShape
import com.etrisad.zenith.ui.screens.home.GroupedCard
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.graphics.shapes.toPath
import java.io.File
import kotlin.math.sqrt
private suspend fun deleteProfileImage(context: Context, prefix: String) =
    withContext(Dispatchers.IO) {
        try {
            File(context.filesDir, "profile").listFiles()?.forEach { file ->
                if (file.name.startsWith("${prefix}_") || file.name == "$prefix.jpg") {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

private suspend fun persistPickedImage(
    context: Context,
    uri: Uri,
    prefix: String
): String? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val dir = File(context.filesDir, "profile").apply { mkdirs() }
            val out = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            out.outputStream().use { output -> input.copyTo(output) }
            dir.listFiles()?.forEach { file ->
                val stale = file.absolutePath != out.absolutePath &&
                    (file.name.startsWith("${prefix}_") || file.name == "$prefix.jpg")
                if (stale) file.delete()
            }
            out.absolutePath
        }
    } catch (_: Exception) {
        null
    }
}

private const val MAX_PROFILE_NAME_LENGTH = 20
private const val MAX_PROFILE_BIO_LENGTH = 120

private const val PROFILE_SUN_ROTATION_ENABLED = true
private const val PROFILE_SUN_ROTATION_MILLIS = 48_000
private const val PROFILE_SUN_SCALE = 1.45f
private const val PROFILE_SUN_VALLEY_RATIO = 0.4f
private const val PROFILE_HERO_CONTENT_RISE = 0.64f
private val ProfileHeroHeaderHeight = 64.dp
private val ProfileHeroSunTopOffset = 136.dp
private val ProfileHeroContentPadding = 24.dp
private val ProfileHeroContentGap = 12.dp
private val ProfileHeroBottomRoom = 16.dp

private val StatsGroupTopShape = RoundedCornerShape(
    topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp
)
private val StatsGroupMiddleShape = RoundedCornerShape(8.dp)
private val StatsGroupBottomShape = RoundedCornerShape(
    topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    homeViewModel: HomeViewModel,
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onAppClick: (AppClickTarget) -> Unit,
    onOpenRecap: () -> Unit = {}
) {
    val state by profileViewModel.uiState.collectAsState()
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(
        initial = UserPreferences()
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareColors = MaterialTheme.colorScheme
    val shareTypography = MaterialTheme.typography
    val shareShapes = MaterialTheme.shapes

    val hostLifecycleOwner = LocalActivity.current as? LifecycleOwner
    val hostLifecycleFlow = remember(hostLifecycleOwner) {
        hostLifecycleOwner?.lifecycle?.currentStateFlow ?: MutableStateFlow(Lifecycle.State.STARTED)
    }
    val hostState by hostLifecycleFlow.collectAsState()
    val isForeground = hostState.isAtLeast(Lifecycle.State.STARTED)

    var showNameDialog by remember { mutableStateOf(false) }
    var showBioDialog by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var showExportRatioSheet by remember { mutableStateOf(false) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var installedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingLifetimeRemoval by remember { mutableStateOf<LifetimeApp?>(null) }
    LaunchedEffect(Unit) {
        profileViewModel.refresh()
        installedPackages = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledPackages(0)
                }
            }.getOrDefault(emptyList()).map { it.packageName }.toSet()
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = persistPickedImage(context, uri, "avatar")
                if (path != null) {
                    preferencesRepository.setUserAvatarUri(path)
                } else {
                    Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.couldNotSavePhoto), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = persistPickedImage(context, uri, "banner")
                if (path != null) {
                    preferencesRepository.setUserBannerUri(path)
                } else {
                    Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.couldNotSaveBanner), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val listState = rememberLazyListState()

    var hasStaggered by rememberSaveable { mutableStateOf(false) }
    var staggerStage by rememberSaveable { mutableIntStateOf(0) }

    val equippedHeroShapeDef = remember(preferences.userHeroShape) {
        HERO_SHAPES.find { it.id == preferences.userHeroShape } ?: HERO_SHAPES.first()
    }
    val heroShape = equippedHeroShapeDef.resolveShape()

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            staggerStage = 6
        }
    }

    LaunchedEffect(Unit) {
        if (hasStaggered) {
            staggerStage = 6
            return@LaunchedEffect
        }
        hasStaggered = true
        staggerStage = 1
        for (i in 2..6) {
            delay(AppSharedTransition.STAGGER_INTERVAL_MS)
            if (staggerStage < i) {
                staggerStage = i
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.scrollIndicator(listState).fillMaxSize(),
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = innerPadding.calculateBottomPadding() + 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "identity") {
            val equippedBorder = remember(preferences.userAvatarBorder) {
                AVATAR_BORDERS.find { it.id == preferences.userAvatarBorder }
            }
            val equippedShapeDef = remember(preferences.userProfileShape) {
                PROFILE_SHAPES.find { it.id == preferences.userProfileShape } ?: PROFILE_SHAPES.first()
            }
            val equippedShape = equippedShapeDef.shapeResolver()
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
            ) {
                Column {
                    ProfileHero(
                        userName = preferences.userName,
                        userBio = preferences.userBio,
                        avatarUri = preferences.userAvatarUri,
                        bannerUri = preferences.userBannerUri,
                        equippedBorder = equippedBorder,
                        equippedShape = equippedShape,
                        heroShape = heroShape,
                        isEditing = isEditing,
                        rotationEnabled = PROFILE_SUN_ROTATION_ENABLED && isForeground,
                        onEditName = { showNameDialog = true },
                        onEditBio = { showBioDialog = true },
                        onAvatarClick = { avatarPicker.launch("image/*") },
                        onBannerClick = { bannerPicker.launch("image/*") },
                        onDeleteAvatar = {
                            scope.launch {
                                deleteProfileImage(context, "avatar")
                                preferencesRepository.setUserAvatarUri("")
                            }
                        },
                        onDeleteBanner = {
                            scope.launch {
                                deleteProfileImage(context, "banner")
                                preferencesRepository.setUserBannerUri("")
                            }
                        }
                    )
                    AnimatedVisibility(
                        visible = isEditing,
                        enter = expandVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ),
                        exit = shrinkVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) + fadeOut(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 4.dp
                            )
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                SettingsToggle(
                                    title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.showBannerOnHome),
                                    description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.useYourProfileBanner),
                                    checked = preferences.profileBannerOnHome,
                                    onCheckedChange = {
                                        scope.launch {
                                            preferencesRepository.setProfileBannerOnHome(it)
                                        }
                                    },
                                    icon = Icons.Outlined.Image,
                                    shape = RoundedCornerShape(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "stats_group") {
            StaggeredItem(
                index = 1,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column {
                    PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.statistics))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LifetimeTopAppsCard(
                            topApps = state.topApps,
                            lifetimeTotal = state.lifetimeTotal,
                            lifetimeAppCount = state.lifetimeAppCount,
                            isLoading = state.isLoading,
                            formatDuration = homeViewModel::formatLongDuration,
                            onAppClick = onAppClick,
                            isEditing = isEditing,
                            installedPackages = installedPackages,
                            onRemoveApp = { pendingLifetimeRemoval = it },
                            shape = StatsGroupTopShape
                        )
                        ProfileHeatmapCard(
                            homeViewModel = homeViewModel,
                            onAppClick = onAppClick,
                            shape = StatsGroupMiddleShape
                        )
                        StreakCard(
                            currentStreak = state.streakCurrent,
                            bestStreak = state.streakBest,
                            expressiveColors = preferences.expressiveColors,
                            shape = StatsGroupMiddleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        RecapEntryRow(
                            onClick = onOpenRecap,
                            shape = StatsGroupBottomShape
                        )
                    }
                }
            }
        }

        item(key = "share") {
            StaggeredItem(
                index = 2,
                staggerStage = staggerStage,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                val shareColors = MaterialTheme.colorScheme
                val shareTypography = MaterialTheme.typography
                val shareShapes = MaterialTheme.shapes
                ZenithButton(
                    onClick = {
                        showExportRatioSheet = true
                    },
                    text = if (isSharing) AppStringsHolder.current.t(StringKey.Text.renderingCard) else AppStringsHolder.current.t(StringKey.Text.shareYourProfile),
                    icon = Icons.Outlined.Share,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true,
                    enabled = !isSharing
                )
                if (isSharing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }

    FloatingActionButton(
        onClick = { isEditing = !isEditing },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = innerPadding.calculateBottomPadding() + 16.dp),
        containerColor = if (isEditing) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.primary
    ) {
        Icon(
            imageVector = if (isEditing) Icons.Outlined.Close else Icons.Outlined.Edit,
            contentDescription = if (isEditing) AppStringsHolder.current.t(StringKey.Text.doneEditing) else AppStringsHolder.current.t(StringKey.Text.editProfile)
        )
    }

    }

    pendingLifetimeRemoval?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingLifetimeRemoval = null },
            title = { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.removeFromLifetimeStats)) },
            text = {
                Text(
                    AppStringsHolder.current.t(StringKey.Text.isNoLongerInstalledOnThis, app.appName)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profileViewModel.removeLifetimeApp(app.packageName)
                        pendingLifetimeRemoval = null
                    }
                ) {
                    Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.remove), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLifetimeRemoval = null }) {
                    Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.cancel))
                }
            }
        )
    }

    if (showNameDialog) {
        var draft by remember(preferences.userName) {
            mutableStateOf(preferences.userName.take(MAX_PROFILE_NAME_LENGTH))
        }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.displayName)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_PROFILE_NAME_LENGTH) },
                    singleLine = true,
                    placeholder = { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.howShouldWeCallYou)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferencesRepository.setUserName(draft.trim().ifBlank { AppStringsHolder.current.t(StringKey.Text.user) }) }
                    showNameDialog = false
                }) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.cancel)) }
            }
        )
    }

    if (showBioDialog) {
        var draft by remember(preferences.userBio) {
            mutableStateOf(preferences.userBio.take(MAX_PROFILE_BIO_LENGTH))
        }
        AlertDialog(
            onDismissRequest = { showBioDialog = false },
            title = { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.bio)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_PROFILE_BIO_LENGTH) },
                    placeholder = { Text(AppStringsHolder.current.t(StringKey.Text.aLineAboutYouOptional)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferencesRepository.setUserBio(draft.trim()) }
                    showBioDialog = false
                }) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showBioDialog = false }) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.cancel)) }
            }
        )
    }


    if (showExportRatioSheet) {
        ExportRatioBottomSheet(
            title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.shareProfileCard),
            onDismiss = { showExportRatioSheet = false },
            hasBanner = preferences.userBannerUri.isNotBlank(),
            hasBackgroundShape = true,
            onExport = { options ->
                showExportRatioSheet = false
                scope.launch {
                    isSharing = true
                    // Banner colors generate a full Material You scheme for the card, so the
                    // export matches the artwork the user already picked.
                    val exportColors = exportColorScheme(
                        bannerUri = preferences.userBannerUri,
                        isDark = shareColors.background.luminance() < 0.5f,
                        useBannerColors = options.useBannerColors,
                        fallback = shareColors
                    )
                    val ok = shareProfileImage(
                        context = context,
                        colors = exportColors,
                        typography = shareTypography,
                        shapes = shareShapes,
                        userName = preferences.userName.ifBlank { AppStringsHolder.current.t(StringKey.Text.user) },
                        userBio = preferences.userBio,
                        streakBest = state.streakBest,
                        topApps = state.topApps,
                        avatarUri = preferences.userAvatarUri,
                        bannerUri = preferences.userBannerUri,
                        profileShapeId = preferences.userProfileShape,
                        avatarBorderId = preferences.userAvatarBorder,
                        heroShapeId = preferences.userHeroShape,
                        showBackgroundShape = options.showBackgroundShape,
                        showDecorShapes = options.showDecorShapes,
                        isYouTubeMusicRatio = options.isYouTubeMusicRatio
                    )
                    isSharing = false
                    if (!ok) {
                        Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.couldNotShareProfile), Toast.LENGTH_SHORT).show()
                    } else {
                        preferencesRepository.setUserSharedProfile(true)
                    }
                }
            }
        )
    }

}



@Composable
private fun RecapEntryRow(
    onClick: () -> Unit,
    shape: Shape = StatsGroupBottomShape
) {
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Features.recap), fontWeight = FontWeight.Bold)
                Text(
                    com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.yourMonthAndYearTold),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DefaultAvatarIcon() {
    Icon(
        imageVector = Icons.Outlined.Person,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.size(44.dp)
    )
}

@Composable
private fun EditRevealButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    containerColor: Color,
    content: @Composable () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.editalpha)
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.editscale)
    )
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            enabled = visible,
            shape = CircleShape,
            color = containerColor,
            modifier = buttonModifier
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileHero(
    userName: String,
    userBio: String,
    avatarUri: String,
    bannerUri: String,
    equippedBorder: AvatarBorder?,
    equippedShape: Shape = CircleShape,
    heroShape: Shape,
    isEditing: Boolean,
    rotationEnabled: Boolean,
    onEditName: () -> Unit,
    onEditBio: () -> Unit,
    onAvatarClick: () -> Unit,
    onBannerClick: () -> Unit,
    onDeleteAvatar: () -> Unit,
    onDeleteBanner: () -> Unit
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val sunTop = statusBarTop + ProfileHeroSunTopOffset

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val sunSize = maxWidth * PROFILE_SUN_SCALE
        val contentHalfWidth = (maxWidth / 2f) - ProfileHeroContentPadding
        val valleyRadius = sunSize * PROFILE_SUN_VALLEY_RATIO
        val arcDrop = sqrt(
            (valleyRadius.value * valleyRadius.value -
                contentHalfWidth.value * contentHalfWidth.value).coerceAtLeast(0f)
        )
        val contentTop =
            (sunTop + (sunSize / 2f - arcDrop.dp + ProfileHeroContentGap) * PROFILE_HERO_CONTENT_RISE - 26.dp).coerceAtLeast(0.dp)
        val bannerHeight = sunTop + sunSize / 2f

        val sunAngle = rememberInfiniteTransition(label = "profileSunRotation").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = PROFILE_SUN_ROTATION_MILLIS,
                    easing = LinearEasing
                )
            ),
            label = "profileSunAngle"
        )
        val rotation = if (rotationEnabled) sunAngle.value else 0f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
        ) {
            if (bannerUri.isNotEmpty()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(bannerUri).crossfade(300).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { },
                    error = { }
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        start = 8.dp,
                        end = 12.dp,
                        top = statusBarTop + ProfileHeroHeaderHeight + 4.dp
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditRevealButton(
                    visible = isEditing && bannerUri.isNotEmpty(),
                    onClick = onDeleteBanner,
                    buttonModifier = Modifier.size(44.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.removeBanner),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                EditRevealButton(
                    visible = isEditing,
                    onClick = onBannerClick,
                    buttonModifier = Modifier.size(44.dp),
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.changeBanner),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = sunTop)
                    .requiredSize(sunSize)
                    .graphicsLayer { rotationZ = rotation }
                    .background(backgroundColor, heroShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ProfileHeroContentPadding,
                    end = ProfileHeroContentPadding,
                    top = contentTop,
                    bottom = ProfileHeroBottomRoom
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .then(
                            if (equippedBorder != null) {
                                Modifier
                                    .avatarRing(
                                        equippedBorder, 4.dp,
                                        SolidColor(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                        ),
                                        shape = equippedShape
                                    )
                                    .padding(4.dp)
                            } else {
                                Modifier
                                    .border(
                                        2.dp,
                                        SolidColor(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                        ),
                                        equippedShape
                                    )
                                    .padding(2.dp)
                            }
                        )
                        .clip(equippedShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    var imgError by remember(avatarUri) { mutableStateOf(false) }
                    if (avatarUri.isEmpty() || imgError) {
                        DefaultAvatarIcon()
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(avatarUri).crossfade(300).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onError = { imgError = true },
                            modifier = Modifier.fillMaxSize().clip(equippedShape)
                        )
                    }
                }
                EditRevealButton(
                    visible = isEditing,
                    onClick = onAvatarClick,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    buttonModifier = Modifier.size(32.dp),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.changePhoto),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                EditRevealButton(
                    visible = isEditing && avatarUri.isNotEmpty(),
                    onClick = onDeleteAvatar,
                    modifier = Modifier.align(Alignment.TopEnd),
                    buttonModifier = Modifier.size(28.dp),
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.removePhoto),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = userName.ifBlank { AppStringsHolder.current.t(StringKey.Text.user) },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                AnimatedVisibility(
                    visible = isEditing,
                    enter = fadeIn(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + expandHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ),
                    exit = fadeOut(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + shrinkHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    EditRevealButton(
                        visible = true,
                        onClick = onEditName,
                        buttonModifier = Modifier.size(36.dp),
                        containerColor = Color.Transparent
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.editName),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = userBio.ifBlank { AppStringsHolder.current.t(StringKey.Text.addABio) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (userBio.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isEditing) 24.dp else 0.dp)
                )
                EditRevealButton(
                    visible = isEditing,
                    onClick = onEditBio,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    buttonModifier = Modifier.size(36.dp),
                    containerColor = Color.Transparent
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.editBio),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LifetimeTopAppsCard(
    topApps: List<LifetimeApp>,
    lifetimeTotal: Long,
    lifetimeAppCount: Int,
    isLoading: Boolean,
    formatDuration: (Long) -> String,
    onAppClick: (AppClickTarget) -> Unit,
    isEditing: Boolean = false,
    installedPackages: Set<String> = emptySet(),
    onRemoveApp: (LifetimeApp) -> Unit = {},
    shape: Shape = RoundedCornerShape(24.dp)
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.mostUsedLifetime),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (lifetimeAppCount > 0) {
                    AppStringsHolder.current.t(StringKey.Text.appsTotal, AppStringsHolder.current.count(lifetimeAppCount, StringKey.Text.oneApp, StringKey.Text.manyApps), formatDuration(lifetimeTotal))
                } else {
                    AppStringsHolder.current.t(StringKey.Text.cumulativeTotalsBuildUpAsYou)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (topApps.isEmpty() && !isLoading) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.noLifetimeData),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LifetimePodium(
                    topApps = topApps,
                    formatDuration = formatDuration,
                    onAppClick = onAppClick,
                    isEditing = isEditing,
                    installedPackages = installedPackages,
                    onRemoveApp = onRemoveApp
                )
            }
        }
    }
}

@Composable
private fun LifetimePodium(
    topApps: List<LifetimeApp>,
    formatDuration: (Long) -> String,
    onAppClick: (AppClickTarget) -> Unit,
    isEditing: Boolean = false,
    installedPackages: Set<String> = emptySet(),
    onRemoveApp: (LifetimeApp) -> Unit = {}
) {
    val context = LocalContext.current
    val slots = remember(topApps) {
        when {
            topApps.size >= 3 -> listOf(
                2 to topApps[1], 1 to topApps[0], 3 to topApps[2]
            )
            topApps.size == 2 -> listOf(2 to topApps[1], 1 to topApps[0])
            topApps.size == 1 -> listOf(1 to topApps[0])
            else -> emptyList()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slots.forEach { (rank, app) ->
            val isUninstalled = remember(app.packageName, installedPackages) {
                if (installedPackages.isEmpty()) {
                    if (app.packageName.startsWith("zenith-web:")) {
                        false
                    } else {
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                context.packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0L))
                            } else {
                                @Suppress("DEPRECATION")
                                context.packageManager.getPackageInfo(app.packageName, 0)
                            }
                        }.isFailure
                    }
                } else {
                    app.packageName !in installedPackages
                }
            }
            PodiumColumn(
                rank = rank,
                app = app,
                timeLabel = formatDuration(app.totalMillis),
                onClick = {
                    onAppClick(
                        AppClickTarget(
                            packageName = app.packageName,
                            appName = app.appName,
                            sharedOrigin = AppSharedTransition.ORIGIN_PROFILE
                        )
                    )
                },
                canRemove = isEditing && isUninstalled,
                onRemove = { onRemoveApp(app) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PodiumColumn(
    rank: Int,
    app: LifetimeApp,
    timeLabel: String,
    onClick: () -> Unit,
    canRemove: Boolean = false,
    onRemove: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val barHeight = when (rank) {
        1 -> 96.dp
        2 -> 64.dp
        else -> 48.dp
    }
    val barColor = when (rank) {
        1 -> MaterialTheme.colorScheme.primary
        2 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val onBarColor = when (rank) {
        1 -> MaterialTheme.colorScheme.onPrimary
        2 -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onTertiary
    }
    val titleKey = remember(app.packageName) {
        appTitleSharedKey(app.packageName, AppSharedTransition.ORIGIN_PROFILE)
    }
    val iconKey = remember(app.packageName) {
        appIconSharedKey(app.packageName, AppSharedTransition.ORIGIN_PROFILE)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = app.appName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .height(40.dp)
                .appSharedBounds(
                    key = titleKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_TITLE
                )
        )
        Text(
            text = timeLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        val isWebsite = app.packageName.startsWith("zenith-web:")
        val iconShape = appIconShape(isWebsite)
        Box(
            modifier = Modifier
                .size(if (rank == 1) 56.dp else 48.dp)
                .appSharedBounds(
                    key = iconKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_ICON
                )
        ) {
            Surface(
                onClick = onClick,
                shape = iconShape,
                color = Color.Transparent,
                modifier = Modifier.fillMaxSize()
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data("app-icon://${app.packageName}").crossfade(300).build(),
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(iconShape),
                    error = {
                        Box(
                            modifier = Modifier.fillMaxSize().clip(iconShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isWebsite) Icons.Outlined.Language else Icons.Outlined.Android,
                                null, modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                )
            }
            if (canRemove) {
                Surface(
                    onClick = onRemove,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.removeAppAppnameFrom, app.appName),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp, topEnd = 12.dp,
                        bottomStart = 4.dp, bottomEnd = 4.dp
                    )
                )
                .background(barColor),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.rankValue, rank),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = onBarColor,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ProfileHeatmapCard(
    homeViewModel: HomeViewModel,
    onAppClick: (AppClickTarget) -> Unit,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val selectedRange by homeViewModel.selectedStatsRange.collectAsState()
    val offset by homeViewModel.selectedPeriodOffset.collectAsState()
    val longTermUsage by remember(selectedRange, offset) {
        homeViewModel.getLongTermAppUsage(selectedRange, offset)
    }.collectAsState(initial = emptyList())
    val totalPeriod = remember(longTermUsage) { longTermUsage.sumOf { it.totalTimeVisible } }
    val prevTotal by remember(selectedRange, offset) {
        homeViewModel.getLongTermTotal(selectedRange, offset + 1)
    }.collectAsState(initial = 0L)
    val periodLabel = remember(selectedRange, offset) {
        homeViewModel.getPeriodRangeLabel(selectedRange, offset)
    }
    val periodDays = remember(selectedRange, offset) {
        homeViewModel.getPeriodDayMillis(selectedRange, offset)
    }
    val earliestTick by homeViewModel.earliestDataDate.collectAsState()
    val dataNote = remember(earliestTick, periodDays) {
        homeViewModel.dataStartNoteFor(periodDays)
    }
    val dailyHistory by remember(selectedRange, offset) {
        homeViewModel.getLongTermDailyHistory(selectedRange, offset)
    }.collectAsState(initial = emptyList())

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        LongTermSection(
            title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Profile.activityHeatmap),
            accentColor = MaterialTheme.colorScheme.primary,
            highlightColor = MaterialTheme.colorScheme.tertiary,
            selectedRange = selectedRange,
            onRangeSelected = homeViewModel::selectStatsRange,
            rangeLabel = periodLabel,
            canGoNewer = offset > 0,
            onPreviousPeriod = { homeViewModel.prevPeriod() },
            onNextPeriod = { homeViewModel.nextPeriod() },
            totalMillis = totalPeriod,
            prevTotal = prevTotal,
            dailyHistory = dailyHistory,
            heatmapEmptyText = AppStringsHolder.current.t(StringKey.Text.noDailyData),
            formatDuration = homeViewModel::formatLongDuration,
            periodDays = periodDays,
            dayAppLoader = homeViewModel::getDayAppBreakdown,
            onAppClick = { pkg ->
                onAppClick(
                    AppClickTarget(
                        packageName = pkg,
                        appName = pkg,
                        sharedOrigin = AppSharedTransition.ORIGIN_HEATMAP
                    )
                )
            },
            dataNote = dataNote
        )
    }
}











fun prettyProfileDate(raw: String): String {
    return try {
        val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).parse(raw)
            ?: return raw
        java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.ENGLISH).format(parsed)
    } catch (_: Exception) {
        raw
    }
}