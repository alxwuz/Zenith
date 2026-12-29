package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.data.local.entity.MAX_OPEN_MINUTES
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

const val MAX_EMERGENCY_USES = 10
const val MAX_OPENINGS = 99

/** What a number field holds after typing: digits only, no more of them than [max] has, never above it. */
fun typedCount(old: String, new: String, max: Int): String = when {
    !new.all(Char::isDigit) -> old
    // A number saved before there was a largest one can still be deleted.
    new.length > max.toString().length -> if (new.length < old.length) new else old
    (new.toIntOrNull() ?: 0) > max -> max.toString()
    else -> new
}

/** "My schedule", or "My schedule 2" and so on when that is taken. */
fun freeScheduleName(taken: Collection<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) "My schedule" else "My schedule $it" }
        .first { name -> taken.none { it.trim().equals(name, ignoreCase = true) } }

/** Why a limit can't be saved, or null. An old limit that already has no minutes or no openings can keep it that way. */
fun limitProblem(minutes: Int, opens: Int, oldMinutes: Int?, oldOpens: Int?, isChanged: Boolean, isDaily: Boolean = true): String? = when {
    !isChanged -> "Nothing changed yet"
    minutes <= 0 && oldMinutes != 0 -> "Set more than 0 minutes"
    isDaily && minutes > 1440 -> "A day has 24 hours"
    opens <= 0 && oldOpens != 0 -> "At least 1 opening"
    else -> null
}

/** Three times to choose from, as typed. Null while one is missing or twice there. */
fun openMinutes(typed: List<String>): Set<Int>? =
    typed.mapNotNull { it.toIntOrNull()?.takeIf { minutes -> minutes in 1..MAX_OPEN_MINUTES } }.sorted().toSet().takeIf { it.size == typed.size }

/** A schedule that ends the minute it starts would never run. */
fun sameTimes(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) = startHour == endHour && startMinute == endMinute

/** Large letters: controls go under their text. */
val hasLargeLetters: Boolean
    @Composable @ReadOnlyComposable get() = LocalDensity.current.fontScale > 1.2f

/** A phone on its side: sheets have little height. */
val isShortScreen: Boolean
    @Composable @ReadOnlyComposable get() = LocalConfiguration.current.screenHeightDp < 480

/** The one short line that says why something is greyed or did nothing. */
@Composable
fun WhyLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}
