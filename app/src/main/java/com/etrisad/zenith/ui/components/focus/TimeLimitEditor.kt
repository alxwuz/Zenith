package com.etrisad.zenith.ui.components.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.theme.flatTileColor

/** How long, and per day or per week: type it, or tap one of the [presets] (in minutes). */
@Composable
fun TimeLimitEditor(
    period: LimitPeriod,
    onPeriodChange: (LimitPeriod) -> Unit,
    hourText: String,
    minuteText: String,
    onTimeChange: (hours: String, minutes: String) -> Unit,
    presets: List<Int>,
) {
    val strings = AppStringsHolder.current
    ZenithToggleButtonGroup(
        options = listOf(StringKey.Focus.daily, StringKey.Focus.weekly).map { ZenithToggleOption(text = strings.t(it)) },
        selectedIndices = setOf(if (period == LimitPeriod.DAILY) 0 else 1),
        onToggle = { onPeriodChange(if (it == 0) LimitPeriod.DAILY else LimitPeriod.WEEKLY) },
        isShowingCheck = false,
    )
    Spacer(Modifier.height(12.dp))
    Surface(shape = RoundedCornerShape(28.dp), color = flatTileColor, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Digits(hourText, strings.t(StringKey.Focus.hours)) { onTimeChange(it, minuteText) }
                Unit("h")
                Spacer(Modifier.width(16.dp))
                Digits(minuteText, strings.t(StringKey.Focus.minutes)) { if ((it.toIntOrNull() ?: 0) < 60) onTimeChange(hourText, it) }
                Unit("m")
            }
            Spacer(Modifier.height(16.dp))
            val chosen = (hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)
            ZenithToggleButtonGroup(
                options = presets.map { ZenithToggleOption(text = if (it >= 60) "${it / 60}h" else "${it}m") },
                selectedIndices = setOf(presets.indexOf(chosen)),
                onToggle = { onTimeChange((presets[it] / 60).toString(), (presets[it] % 60).toString()) },
                size = ZenithButtonSize.Small,
                isInsideContainer = true,
                isShowingCheck = false,
            )
        }
    }
}

@Composable
private fun Digits(text: String, name: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = text,
        onValueChange = { new -> if (new.length <= 2 && new.all(Char::isDigit)) onChange(new) },
        textStyle = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Light, textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurface, fontFeatureSettings = "tnum"),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.width(76.dp).semantics { contentDescription = name },
    )
}

@Composable
private fun Unit(letter: String) =
    Text(letter, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
