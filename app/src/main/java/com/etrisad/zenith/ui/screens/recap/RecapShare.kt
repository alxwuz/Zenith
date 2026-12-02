package com.etrisad.zenith.ui.screens.recap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.etrisad.zenith.data.model.recap.RecapStats
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal fun recapShareText(stats: RecapStats): String = buildString {
    appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareCaption, stats.range.label))
    appendLine()
    appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareScreenTime, formatHoursMinutes(stats.totalMs)))
    appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareTracked, daysLabel(stats.daysActive), appsLabel(stats.appCount)))
    appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareUsualDay, formatHoursMinutes(stats.averageActiveDayMs)))
    stats.heroApp?.let { app ->
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareTopApp, app.appName, formatHoursMinutes(app.totalMs)))
    }
    stats.heroCategory?.let { share ->
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareTopCategory, share.category.label, "${(share.fraction * 100).roundToInt()}%"))
    }
    if (stats.longestStreak > 0) {
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareStreak, stats.longestStreak))
    }
    stats.busiestDay?.let { day ->
        val label = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareBusiestDay, label, formatHoursMinutes(stats.busiestDayMs)))
    }
    if (stats.peakHour >= 0) {
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.sharePeakHour, hourLabel(stats.peakHour)))
    }
    if (stats.goalTimeMs > 0L) {
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareGoalApps, formatHoursMinutes(stats.goalTimeMs)))
    }
    if (stats.shieldTimeMs > 0L) {
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareShielded, formatHoursMinutes(stats.shieldTimeMs)))
    }
    stats.firstTrackedDate?.let { first ->
        appendLine(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareTrackingSince, first.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))))
    }
    appendLine()
    append(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.sharePrivateNote))
}

internal fun shareRecap(context: Context, stats: RecapStats) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareLabel, stats.range.label))
        putExtra(Intent.EXTRA_TEXT, recapShareText(stats))
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(send, com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareRecap))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

internal fun copyRecap(context: Context, stats: RecapStats) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.shareLabel, stats.range.label), recapShareText(stats)))
    Toast.makeText(context, com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.copied), Toast.LENGTH_SHORT).show()
}
