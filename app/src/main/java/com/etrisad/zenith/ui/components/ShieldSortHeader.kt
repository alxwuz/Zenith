package com.etrisad.zenith.ui.components

import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.viewmodel.ShieldSortType

@Composable
fun ShieldSortHeader(
    title: String,
    currentSortType: ShieldSortType,
    onSortTypeChange: (ShieldSortType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.etrisad.zenith.ui.theme.SectionTitle(title, Modifier.padding(top = 8.dp))

        val byName = currentSortType == ShieldSortType.ALPHABETICAL
        val strings = com.etrisad.zenith.i18n.AppStringsHolder.current
        val label = strings.t(if (byName) com.etrisad.zenith.i18n.StringKey.Home.sortName else com.etrisad.zenith.i18n.StringKey.Home.sortTimeLeft)
        SortButton(label) { onSortTypeChange(if (byName) ShieldSortType.REMAINING_TIME else ShieldSortType.ALPHABETICAL) }
    }
}

/** Shows how a list is sorted; tapping it switches to the other way. */
@Composable
fun SortButton(label: String, onClick: () -> Unit) {
    val description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.sortBy, label)
    androidx.compose.material3.TextButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Icon(Icons.Outlined.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label)
    }
}
