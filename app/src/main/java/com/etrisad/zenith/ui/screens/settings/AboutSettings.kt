package com.etrisad.zenith.ui.screens.settings

import androidx.compose.material.icons.automirrored.outlined.Chat
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.R

@Composable
fun AboutSettings(
    developerModeEnabled: Boolean,
    onDeveloperModeChange: (Boolean) -> Unit,
    checkUpdateOnStart: Boolean,
    onCheckUpdateOnStartChange: (Boolean) -> Unit,
    isCheckingForUpdate: Boolean,
    onCheckForUpdate: () -> Unit,
    onViewChangelog: () -> Unit,
    onViewMajorChangelog: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onHelpTranslate: () -> Unit = {}
) {
    val context = LocalContext.current
    val versionName = BuildConfig.VERSION_NAME
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current

    Column {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.About.title))

        AppInfoCard(
            versionName = versionName,
            developerModeEnabled = developerModeEnabled,
            onDeveloperModeChange = onDeveloperModeChange,
            onViewMajorChangelog = onViewMajorChangelog,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        if (BuildConfig.SHOW_UPDATES) {
            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = if (isCheckingForUpdate) strings.t(com.etrisad.zenith.i18n.StringKey.About.checkingForUpdate)
                else strings.t(com.etrisad.zenith.i18n.StringKey.About.checkForUpdate),
                icon = Icons.Outlined.Update,
                shape = RoundedCornerShape(8.dp),
                onClick = onCheckForUpdate
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.About.checkUpdateOnStart),
                description = strings.t(com.etrisad.zenith.i18n.StringKey.About.checkUpdateOnStartDesc),
                checked = checkUpdateOnStart,
                onCheckedChange = onCheckUpdateOnStartChange,
                icon = Icons.Outlined.SystemUpdate,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.About.viewChangelog),
                icon = Icons.Outlined.History,
                shape = RoundedCornerShape(8.dp),
                onClick = onViewChangelog
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        DeveloperCard(
            name = strings.t(com.etrisad.zenith.i18n.StringKey.About.createdBy, "1372Slash"),
            role = strings.t(com.etrisad.zenith.i18n.StringKey.About.creditOriginalAuthor),
            icon = Icons.Outlined.Person,
            links = listOf(
                Icons.Outlined.Code to { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.etrisad.zenith.util.ForkLinks.UPSTREAM_AUTHOR))) },
                Icons.Outlined.Language to { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://1372slash.vercel.app"))) },
                Icons.AutoMirrored.Outlined.Chat to { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://whatsapp.com/channel/0029VbAKkhlAojYyegxvV83V"))) }
            ),
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        DeveloperCard(
            name = strings.t(com.etrisad.zenith.i18n.StringKey.About.forkedBy, "alxwuz"),
            role = strings.t(com.etrisad.zenith.i18n.StringKey.About.creditMaintainer),
            icon = Icons.Outlined.Person,
            links = listOf(Icons.Outlined.Code to { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.etrisad.zenith.util.ForkLinks.MAINTAINER))) }),
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        DeveloperCard(
            name = "Claude (Anthropic)",
            role = strings.t(com.etrisad.zenith.i18n.StringKey.About.creditAssistant),
            icon = Icons.Outlined.AutoAwesome,
            links = listOf(Icons.Outlined.Language to { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://claude.ai"))) }),
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.reportBug),
            icon = Icons.Outlined.BugReport,
            shape = RoundedCornerShape(8.dp),
            onClick = onExportDiagnostics
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.viewRepository),
            icon = Icons.Outlined.Code,
            shape = RoundedCornerShape(8.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.etrisad.zenith.util.ForkLinks.REPO))
                context.startActivity(intent)
            }
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.helpTranslate),
            icon = Icons.Outlined.Translate,
            shape = RoundedCornerShape(8.dp),
            onClick = onHelpTranslate
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.license),
            icon = Icons.Outlined.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.etrisad.zenith.util.ForkLinks.LICENSE))
                context.startActivity(intent)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppInfoCard(
    versionName: String,
    developerModeEnabled: Boolean,
    onDeveloperModeChange: (Boolean) -> Unit,
    onViewMajorChangelog: () -> Unit,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var clickCount by remember { mutableIntStateOf(0) }
    
    val logoShape = remember {
        GenericShape { size, _ ->
            val materialPath = MaterialShapes.Sunny.toPath()
            val composePath = materialPath.asComposePath()
            val matrix = Matrix()
            matrix.scale(size.width, size.height)
            composePath.transform(matrix)
            addPath(composePath)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable {
                clickCount++
                if (!developerModeEnabled) {
                    if (clickCount >= 3) {
                        onDeveloperModeChange(true)
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        Toast.makeText(context, "Developer mode enabled!", Toast.LENGTH_SHORT).show()
                        clickCount = 0
                    } else {
                        val remaining = 3 - clickCount
                        Toast.makeText(context, "Tap $remaining more times for Developer Mode", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = logoShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.About.zenith),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = if (BuildConfig.SHOW_UPDATES) {
                            Modifier.clickable { onViewMajorChangelog() }
                        } else {
                            Modifier
                        }
                    ) {
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.About.gleam),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.versionLabel, versionName),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** One credits row: who, their role, and up to three link buttons. */
@Composable
fun DeveloperCard(
    name: String,
    role: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    links: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>>,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
        border = com.etrisad.zenith.ui.theme.hairlineBorder
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.etrisad.zenith.ui.theme.RowIcon(icon)

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = role,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                links.forEachIndexed { i, (linkIcon, onClick) ->
                    val first = i == 0
                    val last = i == links.lastIndex
                    QuickLinkButton(
                        icon = linkIcon,
                        shape = RoundedCornerShape(
                            topStart = if (first) 20.dp else 6.dp, bottomStart = if (first) 20.dp else 6.dp,
                            topEnd = if (last) 20.dp else 6.dp, bottomEnd = if (last) 20.dp else 6.dp
                        ),
                        onClick = onClick
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickLinkButton(
    icon: ImageVector,
    shape: Shape,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "quickLinkScale"
    )

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
