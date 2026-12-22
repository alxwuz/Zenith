package com.etrisad.zenith.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.navigation.Screen

/** The floating bar with the main pages. The page fades out under it instead of being cut off. */
@Composable
fun TabBar(tabs: List<Screen>, selectedRoute: String?, label: @Composable (Screen) -> String, onSelect: (Screen) -> Unit, modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    Box(
        modifier.fillMaxWidth().background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.55f to page.copy(alpha = 0.88f), 1f to page)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 10.dp,
            modifier = Modifier.navigationBarsPadding().padding(top = 28.dp, bottom = 16.dp),
        ) {
            Row(Modifier.selectableGroup().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEach { tab ->
                    val selected = tab.route == selectedRoute
                    val fill by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tab")
                    val ink by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tabInk")
                    Row(
                        Modifier
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .selectable(selected, role = Role.Tab) { onSelect(tab) }
                            .testTag("nav_${tab.route}")
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = if (selected) null else label(tab), tint = ink, modifier = Modifier.size(24.dp))
                        AnimatedVisibility(selected, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                            Text(label(tab), style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
        }
    }
}
