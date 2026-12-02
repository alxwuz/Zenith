package com.etrisad.zenith.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.R
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.recap.RecapApp
import com.etrisad.zenith.data.model.recap.RecapStats
import com.etrisad.zenith.ui.components.appCategoryIcon
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal val ReceiptMono: androidx.compose.ui.text.TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FontFamily.Monospace,
        color = LocalRecapColors.current.ink,
        textAlign = TextAlign.Center
    )

@Composable
internal fun Receipt(period: String, stats: RecapStats?, colors: RecapColors, modifier: Modifier = Modifier, fitContent: Boolean = false) {
    val now = remember { LocalDateTime.now() }
    val dashes = "-".repeat(64)
    val ink = colors.ink
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val contentWidthDp = with(density) { textMeasurer.measure(dashes, style = ReceiptMono).size.width.toDp() + 52.dp }
    val widthModifier = if (fitContent) Modifier.width(contentWidthDp) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier
            .then(widthModifier)
            .background(colors.paper, ZigzagShape)
            .padding(horizontal = 26.dp, vertical = 40.dp)
    ) {
        ReceiptLine(dashes)
        ReceiptLine("ZENITH")
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptPeriodRecap, period))
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptPrintedAt, "${now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}/${now.format(DateTimeFormatter.ofPattern("HH:mm"))}"))
        ReceiptLine(dashes)
        Spacer(Modifier.height(18.dp))
        ReceiptHeading(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptTopApps), ink)
        stats?.topApps?.take(10)?.forEachIndexed { i, app ->
            ReceiptItem(app, null, "${i + 1}x ${app.appName}", "${formatHoursDecimal(app.totalMs)}h", colors)
        }
        Spacer(Modifier.height(18.dp))
        ReceiptHeading(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.categories), ink)
        stats?.categories?.forEach { share ->
            ReceiptItem(null, share.category, share.category.label, "${(share.fraction * 100).roundToInt()}%", colors)
        }
        Spacer(Modifier.height(18.dp))
        ReceiptHeading(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptHighlights), ink)
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptLongestStreak, stats?.longestStreak ?: 0))
        ReceiptLine(
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptBusiestDay, stats?.busiestDay?.format(DateTimeFormatter.ofPattern("d MMM")) ?: "-", formatHoursMinutes(stats?.busiestDayMs ?: 0L))
        )
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptAvgDay, formatHoursMinutes(stats?.averageActiveDayMs ?: 0L)))
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptGoalApps, formatHoursMinutes(stats?.goalTimeMs ?: 0L)))
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptShielded, formatHoursMinutes(stats?.shieldTimeMs ?: 0L)))
        Spacer(Modifier.height(36.dp))
        Text(
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptTotal, formatHoursMinutes(stats?.totalMs ?: 0L)),
            style = ReceiptMono.copy(textAlign = TextAlign.Start, fontWeight = FontWeight.Bold, color = ink)
        )
        Text(
            "${daysLabel(stats?.daysActive ?: 0)} · ${appsLabel(stats?.appCount ?: 0)}",
            style = ReceiptMono.copy(textAlign = TextAlign.Start, color = ink.copy(alpha = 0.70f))
        )
        Spacer(Modifier.height(10.dp))
        ReceiptLine(dashes)
        ReceiptLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.receiptEndOfLine))
        ReceiptLine(dashes)
    }
}

@Composable
internal fun ReceiptLine(text: String) {
    Text(
        text,
        style = ReceiptMono,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        softWrap = false,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun ReceiptHeading(text: String, ink: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = ink),
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
internal fun ReceiptItem(app: RecapApp?, category: AppCategory?, title: String, value: String, colors: RecapColors) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        if (app != null) {
            RecapIcon(
                pkg = app.packageName,
                shape = recapShapeOf(app.packageName),
                modifier = Modifier.size(20.dp)
            )
        } else if (category != null) {
            val catColor = recapCategoryColor(category)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(recapShapeOf(category.id))
                    .background(catColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = appCategoryIcon(category),
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        } else {
            androidx.compose.foundation.layout.Box(Modifier.size(20.dp).clip(CircleShape).background(colors.ink.copy(alpha = 0.2f)))
        }
        Text(
            title,
            style = ReceiptMono.copy(
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                textAlign = TextAlign.Start
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "- $value",
            style = ReceiptMono.copy(
                fontWeight = FontWeight.Bold,
                color = colors.ink
            )
        )
    }
}
