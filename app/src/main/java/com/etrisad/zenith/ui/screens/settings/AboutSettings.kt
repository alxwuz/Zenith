package com.etrisad.zenith.ui.screens.settings


import com.etrisad.zenith.ui.components.frostCard
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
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
import com.etrisad.zenith.BuildConfig
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.etrisad.zenith.R
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun AboutSettings(
    checkUpdateOnStart: Boolean,
    onCheckUpdateOnStartChange: (Boolean) -> Unit,
    isCheckingForUpdate: Boolean,
    onCheckForUpdate: () -> Unit,
    onViewChangelog: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    val context = LocalContext.current
    val versionName = BuildConfig.VERSION_NAME
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current

    Column {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.About.title))

        AppInfoCard(
            versionName = versionName,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        if (BuildConfig.SHOW_UPDATES) {
            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = if (isCheckingForUpdate) strings.t(com.etrisad.zenith.i18n.StringKey.About.checkingForUpdate)
                else strings.t(com.etrisad.zenith.i18n.StringKey.About.checkForUpdate),
                icon = ZenithIcons.Update,
                shape = RoundedCornerShape(8.dp),
                onClick = onCheckForUpdate
            )

            Spacer(modifier = Modifier.height(4.dp))
            SettingsToggle(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.About.checkUpdateOnStart),
                description = strings.t(com.etrisad.zenith.i18n.StringKey.About.checkUpdateOnStartDesc),
                checked = checkUpdateOnStart,
                onCheckedChange = onCheckUpdateOnStartChange,
                icon = ZenithIcons.SystemUpdate,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))
            AboutActionCard(
                title = strings.t(com.etrisad.zenith.i18n.StringKey.About.viewChangelog),
                icon = ZenithIcons.History,
                shape = RoundedCornerShape(8.dp),
                onClick = onViewChangelog
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        DeveloperCard(
            name = "alxwuz",
            onGithubClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/alxwuz"))
                context.startActivity(intent)
            },
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.reportBug),
            icon = ZenithIcons.BugReport,
            shape = RoundedCornerShape(8.dp),
            onClick = onExportDiagnostics
        )

        Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.viewRepository),
            icon = ZenithIcons.Code,
            shape = RoundedCornerShape(8.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/alxwuz/Zenith"))
                context.startActivity(intent)
            }
        )
Spacer(modifier = Modifier.height(4.dp))
        AboutActionCard(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.About.license),
            icon = ZenithIcons.Description,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            onClick = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/alxwuz/Zenith/blob/master/LICENSE"))
                context.startActivity(intent)
            }
        )

        // The licence asks every copy to say whose work it builds on.
        Text(
            "Based on Zenith by 1372Slash. Free software under the GPL, without any warranty.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppInfoCard(
    versionName: String,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val context = LocalContext.current
    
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
            .frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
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
                    text = "Zenith",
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
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "v$versionName",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeveloperCard(
    name: String,
    onGithubClick: () -> Unit,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth().frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = "Forked by $name",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            QuickLinkButton(icon = ZenithIcons.Code, shape = CircleShape, onClick = onGithubClick)
        }
    }
}

@Composable
private fun QuickLinkButton(
    icon: MaterialSymbol,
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
            ZenithIcon(
                symbol = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
