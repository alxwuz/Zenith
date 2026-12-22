package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class AppExclusionMode {
    PRIVATE,
    USAGE_ONLY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppExclusionsBottomSheet(
    initialPrivateApps: Set<String>,
    initialUsageOnlyApps: Set<String>,
    onDismiss: () -> Unit,
    onSave: (privateApps: Set<String>, usageOnlyApps: Set<String>) -> Unit
) {
    var privateApps by remember { mutableStateOf(initialPrivateApps) }
    var usageOnlyApps by remember { mutableStateOf(initialUsageOnlyApps - initialPrivateApps) }
    var mode by remember { mutableStateOf(AppExclusionMode.PRIVATE) }
    val isPrivate = mode == AppExclusionMode.PRIVATE

    AppListSheet(
        title = AppStringsHolder.current.t(StringKey.AppExclusions.privateHiddenApps),
        subtitle = AppStringsHolder.current.t(StringKey.AppExclusions.privateHiddenDesc),
        selectedApps = if (isPrivate) privateApps else usageOnlyApps,
        onToggle = { pkg ->
            // An app is in one group at most.
            val add = pkg !in (if (isPrivate) privateApps else usageOnlyApps)
            privateApps = if (add && isPrivate) privateApps + pkg else privateApps - pkg
            usageOnlyApps = if (add && !isPrivate) usageOnlyApps + pkg else usageOnlyApps - pkg
        },
        onDismiss = onDismiss,
        onSave = { onSave(privateApps, usageOnlyApps) },
        searchPlaceholder = AppStringsHolder.current.t(if (isPrivate) StringKey.Text.searchPrivateApps else StringKey.Text.searchHiddenApps),
        saveDescription = AppStringsHolder.current.t(StringKey.General.saveAppExclusions)
    ) {
        PrimaryTabRow(
            selectedTabIndex = mode.ordinal,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            Tab(
                selected = mode == AppExclusionMode.PRIVATE,
                onClick = { mode = AppExclusionMode.PRIVATE },
                text = { Text(AppStringsHolder.current.t(StringKey.Text.privateCount, privateApps.size), fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = mode == AppExclusionMode.USAGE_ONLY,
                onClick = { mode = AppExclusionMode.USAGE_ONLY },
                text = { Text(AppStringsHolder.current.t(StringKey.Text.hiddenCount, usageOnlyApps.size), fontWeight = FontWeight.Bold) }
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (mode == AppExclusionMode.PRIVATE) {
                        Icons.Outlined.Security
                    } else {
                        Icons.Outlined.VisibilityOff
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (mode == AppExclusionMode.PRIVATE) {
                        AppStringsHolder.current.t(StringKey.Text.noTrackingShieldsOrNotificationAccess)
                    } else {
                        AppStringsHolder.current.t(StringKey.Text.excludedFromUsageTotalsHistoryAnd)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
