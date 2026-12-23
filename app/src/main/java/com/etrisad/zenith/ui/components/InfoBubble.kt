package com.etrisad.zenith.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class FeatureInfo(val title: String, val lines: List<String>) {
    constructor(title: String, vararg lines: String) : this(title, lines.toList())
}

/** A small note of frosted glass that grows out of the info button. A tap anywhere, or going back, closes it. */
@Composable
fun InfoBubble(info: FeatureInfo?, behind: GraphicsLayer, top: Dp, onClose: () -> Unit) {
    var last by remember { mutableStateOf(info) }
    if (info != null) last = info
    BackHandler(enabled = info != null, onBack = onClose)
    if (info != null) Box(Modifier.fillMaxSize().pointerInput(onClose) { detectTapGestures(onPress = { onClose() }) })
    Box(Modifier.fillMaxSize().padding(top = top, end = 16.dp, start = 16.dp), contentAlignment = Alignment.TopEnd) {
        AnimatedVisibility(
            visible = info != null,
            enter = fadeIn(spring(stiffness = 700f)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 480f), 0.4f, Corner),
            exit = fadeOut(spring(stiffness = 900f)) + scaleOut(spring(stiffness = 700f), 0.6f, Corner)
        ) {
            last?.let { Note(it, behind) }
        }
    }
}

private val Corner = TransformOrigin(0.92f, 0f)

@Composable
private fun Note(info: FeatureInfo, behind: GraphicsLayer) {
    val colors = MaterialTheme.colorScheme
    val isNight = colors.background.luminance() < 0.5f
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            // Room for the shadow while the note grows.
            .padding(bottom = 24.dp)
            .widthIn(max = 270.dp)
            .shadow(14.dp, shape, ambientColor = Color(0x59000000), spotColor = Color(0x59000000))
            .clip(shape)
            .frosted(behind, if (isNight) Color(0xFF262523) else Color(0xFFFAFAF9), density = 0.62f)
            .border(1.dp, if (isNight) Color(0x26FFFFFF) else Color(0x14000000), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(info.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.onSurface)
        info.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurface) }
    }
}
