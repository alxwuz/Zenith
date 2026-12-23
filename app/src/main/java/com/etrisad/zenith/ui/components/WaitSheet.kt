package com.etrisad.zenith.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.sun
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** How long to wait before a rule gets weaker. Long enough for the urge to pass, short enough for a day with a good reason. */
object WaitSeconds {
    const val PAUSE = 15
    const val BREAK = 15
    const val DELETE = 30
    const val END_FOCUS = 30
    fun bedtime(isNight: Boolean) = if (isNight) 30 else 15
}

/**
 * Asks once more before a rule gets weaker: nothing to solve or hold, the sun just has to cross the sky first.
 * With [choosePause] it then asks for how many hours; null means until it is resumed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaitSheet(
    seconds: Int,
    line: String,
    keep: String,
    anyway: String,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit,
    packageName: String? = null,
    icon: MaterialSymbol = ZenithIcons.Timer,
    choosePause: Boolean = false
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isChoosing by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }
    // The first answer counts: a second tap while the sheet slides away must not undo it or run it twice.
    fun close(then: () -> Unit) {
        if (isClosing) return
        isClosing = true
        scope.launch { sheet.hide() }.invokeOnCompletion { then() }
    }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { isChoosing = false } }
    ModalBottomSheet(
        onDismissRequest = {
            if (!isClosing) {
                isClosing = true
                onDismiss()
            }
        },
        sheetState = sheet
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().animateContentSize()) {
            if (isChoosing) PauseChoices { hours -> close { onConfirm(hours) } }
            else Waiting(
                seconds, line, keep, anyway, packageName, icon,
                onKeep = { close(onDismiss) },
                onAnyway = { if (choosePause) isChoosing = true else close { onConfirm(null) } }
            )
        }
    }
}

/** The wait itself. It starts again when the person leaves, so it can't run while they do something else. */
@Composable
fun Waiting(
    seconds: Int,
    line: String,
    keep: String,
    anyway: String,
    packageName: String?,
    icon: MaterialSymbol,
    onKeep: () -> Unit,
    onAnyway: () -> Unit
) {
    var passed by remember { mutableFloatStateOf(0f) }
    val isOver = passed >= 1f
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, seconds) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            passed = 0f
            // Real frames, not an animation: those are over at once when animations are switched off on the phone.
            var last = withFrameNanos { it }
            while (passed < 1f) {
                val now = withFrameNanos { it }
                // A long gap means the screen was off: over other apps nothing else tells.
                passed = if (now - last > 1_000_000_000L) 0f else (passed + (now - last) / (seconds * 1e9f)).coerceAtMost(1f)
                last = now
            }
        }
    }
    val view = LocalView.current
    DisposableEffect(view, isOver) {
        view.keepScreenOn = !isOver
        onDispose { view.keepScreenOn = false }
    }

    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val width = minOf(276.dp, (LocalConfiguration.current.screenHeightDp * 0.5f).dp)
        Box(
            Modifier.size(width, width * 0.56f).semantics { contentDescription = if (isOver) "The wait is over" else "Waiting" },
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val sunRadius = 13.dp.toPx()
                val radius = size.width / 2 - sunRadius
                val center = Offset(size.width / 2, size.height - sunRadius)
                val box = Size(radius * 2, radius * 2)
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                val corner = Offset(center.x - radius, center.y - radius)
                // The path stays grey: a yellow one would be a progress bar.
                drawArc(colors.outlineVariant, 180f, 180f, false, corner, box, style = stroke)
                val angle = Math.PI * (1 - passed)
                drawCircle(colors.sun, sunRadius, Offset(center.x + (cos(angle) * radius).toFloat(), center.y - (sin(angle) * radius).toFloat()))
            }
            if (packageName != null) AppIcon(packageName, Modifier.padding(bottom = 20.dp).size(60.dp))
            else ZenithIcon(icon, contentDescription = null, modifier = Modifier.padding(bottom = 22.dp).size(52.dp), tint = colors.onSurface)
        }
        Text(
            line, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = colors.onSurface,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp, bottom = 28.dp)
        )
        Surface(onClick = onKeep, shape = RoundedCornerShape(32.dp), color = colors.primary, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(keep, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onPrimary, textAlign = TextAlign.Center)
            }
        }
        // Its place is kept free from the start, so nothing jumps when it comes.
        val shown by animateFloatAsState(if (isOver) 1f else 0f, label = "anyway")
        Box(
            Modifier.padding(top = 8.dp).heightIn(min = 48.dp).alpha(shown).clip(CircleShape)
                .then(if (isOver) Modifier.clickable(role = Role.Button, onClick = onAnyway) else Modifier).padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isOver) Text(anyway, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun PauseChoices(onPick: (Int?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Pause for how long?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )
        listOf("1 hour" to 1, "6 hours" to 6, "24 hours" to 24, "Until I resume" to null).forEach { (label, hours) ->
            Surface(onClick = { onPick(hours) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.padding(18.dp))
            }
        }
    }
}
