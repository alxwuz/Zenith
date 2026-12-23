package com.etrisad.zenith.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** The sky behind the app and the frosted glass that lies on it. */
data class Glass(
    /** From the top of the screen to the horizon. */
    val sky: List<Color>,
    val glow: Color,
    val haze: Color,
    val isNight: Boolean,
    val pane: Color,
    val rimLight: Color,
    val rimShade: Color
) {
    /** Light falls on glass from the top left and leaves at the bottom right. */
    val rim: Brush = Brush.linearGradient(0f to rimLight, 0.35f to rimShade, 0.7f to rimShade, 1f to rimLight.copy(alpha = rimLight.alpha * 0.7f))
}

val LocalGlass = staticCompositionLocalOf<Glass?> { null }
private val LocalSolidScheme = staticCompositionLocalOf<ColorScheme?> { null }

private fun glassOf(scheme: ColorScheme): Glass {
    val isNight = scheme.surface.luminance() < 0.5f
    val isOwn = scheme.primary == DayColors.primary || scheme.primary == NightColors.primary
    val sky = when {
        // Wallpaper colours make their own sky.
        !isOwn -> listOf(scheme.primaryContainer.copy(alpha = 0.75f), scheme.surface, scheme.surface, scheme.tertiaryContainer.copy(alpha = 0.7f)).map { it.compositeOver(scheme.surface) }
        isNight -> listOf(Color(0xFF060A1C), Color(0xFF0E1433), Color(0xFF1D1740), Color(0xFF38214A), Color(0xFF5C3148))
        else -> listOf(Color(0xFF9CC3FF), Color(0xFFBCCBFF), Color(0xFFDFC9F5), Color(0xFFFFCBC4), Color(0xFFFFDDA3))
    }
    return if (isNight) Glass(
        sky, glow = if (isOwn) Color(0xFFFF9A5C) else scheme.tertiary, haze = if (isOwn) Color(0xFF3A56C8) else scheme.primary, isNight = true,
        pane = Color(0x24B9C4FF), rimLight = Color(0x73FFFFFF), rimShade = Color(0x14FFFFFF)
    ) else Glass(
        sky, glow = if (isOwn) Color(0xFFFFC24A) else scheme.tertiary, haze = if (isOwn) Color(0xFF6E9DFF) else scheme.primary, isNight = false,
        pane = Color(0x94FFFFFF), rimLight = Color(0xF2FFFFFF), rimShade = Color(0x4DFFFFFF)
    )
}

/** Pages inside get glass cards on the sky. Sheets and dialogs that open over them stay solid, see [SolidTheme]. */
@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    val solid = LocalSolidScheme.current ?: MaterialTheme.colorScheme
    val glass = remember(solid) { glassOf(solid) }
    val scheme = remember(solid) {
        val tint = if (glass.isNight) Color(0xFFC3CEFF) else Color(0xFF16357F)
        solid.copy(
            onSurfaceVariant = if (glass.isNight) Color(0xFFD3DBF1) else solid.onSurfaceVariant,
            surface = tint.copy(alpha = if (glass.isNight) 0.13f else 0.09f),
            secondaryContainer = tint.copy(alpha = if (glass.isNight) 0.2f else 0.14f),
            surfaceContainerLowest = glass.pane, surfaceContainerLow = glass.pane,
            surfaceContainerHigh = tint.copy(alpha = if (glass.isNight) 0.15f else 0.11f),
            surfaceContainerHighest = tint.copy(alpha = if (glass.isNight) 0.21f else 0.17f),
            surfaceVariant = tint.copy(alpha = if (glass.isNight) 0.2f else 0.16f),
            outlineVariant = tint.copy(alpha = if (glass.isNight) 0.36f else 0.3f)
        )
    }
    CompositionLocalProvider(LocalGlass provides glass, LocalSolidScheme provides solid, LocalContentColor provides scheme.onSurface) {
        MaterialTheme(scheme, MaterialTheme.shapes, MaterialTheme.typography, content)
    }
}

/** For a page whose cards already lie on one sheet of glass: glass on glass would draw boxes. */
@Composable
fun OnGlassSheet(content: @Composable () -> Unit) {
    MaterialTheme(
        MaterialTheme.colorScheme.copy(surfaceContainerLow = Color.Transparent, surfaceContainerLowest = Color.Transparent),
        MaterialTheme.shapes, MaterialTheme.typography, content
    )
}

/** The normal colours again, for everything that opens over a page. */
@Composable
fun SolidTheme(content: @Composable () -> Unit) {
    val solid = LocalSolidScheme.current ?: return content()
    CompositionLocalProvider(LocalGlass provides null, LocalContentColor provides solid.onSurface) { MaterialTheme(solid, MaterialTheme.shapes, MaterialTheme.typography, content) }
}

/** The light edge of a card, or none where cards are solid or lie flat on a sheet. */
@Composable
fun glassBorder(): BorderStroke? {
    val glass = LocalGlass.current ?: return null
    return if (MaterialTheme.colorScheme.surfaceContainerLow.alpha == 0f) null else remember(glass) { BorderStroke(1.dp, glass.rim) }
}

/** A pane of glass with a light edge. */
fun Modifier.glass(shape: Shape): Modifier = composed {
    val glass = LocalGlass.current
    val solid = MaterialTheme.colorScheme.surfaceContainerLow
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val line = 1.2.dp.toPx()
        // Half of the line falls outside of the pane; drawn twice as wide and clipped it would cost more than it shows.
        val inner = shape.createOutline(Size(size.width - line, size.height - line), layoutDirection, this)
        onDrawBehind {
            drawOutline(outline, glass?.pane ?: solid)
            if (glass != null) drawRim(inner, glass, line)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRim(outline: Outline, glass: Glass, line: Float) {
    drawContext.transform.translate(line / 2, line / 2)
    drawOutline(outline, glass.rim, style = androidx.compose.ui.graphics.drawscope.Stroke(line))
    drawContext.transform.translate(-line / 2, -line / 2)
}

private val stars = listOf(0.08f to 0.05f, 0.23f to 0.012f, 0.37f to 0.035f, 0.52f to 0.058f, 0.61f to 0.015f, 0.71f to 0.042f, 0.84f to 0.01f, 0.97f to 0.06f)

/** Zenith's sky: daylight that ends in a sunset, or the night with a last glow at the horizon. The same on every page, so pages can slide over it. */
fun Modifier.sky(): Modifier = composed {
    val glass = LocalGlass.current
    val solid = MaterialTheme.colorScheme.background
    drawWithCache {
        if (glass == null) return@drawWithCache onDrawBehind { drawRect(solid) }
        val day = Brush.verticalGradient(glass.sky)
        val haze = Brush.radialGradient(listOf(glass.haze.copy(alpha = if (glass.isNight) 0.34f else 0.5f), glass.haze.copy(alpha = 0f)), Offset(0f, size.height * 0.1f), size.width * 0.95f)
        val glow = Brush.radialGradient(listOf(glass.glow.copy(alpha = if (glass.isNight) 0.3f else 0.75f), glass.glow.copy(alpha = 0f)), Offset(size.width * 0.72f, size.height * 1.02f), size.width * 1.05f)
        onDrawBehind {
            drawRect(day)
            drawRect(haze)
            drawRect(glow)
            if (glass.isNight) stars.forEachIndexed { index, (x, y) ->
                drawCircle(Color.White, (if (index % 3 == 0) 1.3f else 0.8f) * density, Offset(size.width * x, size.height * y), alpha = if (index % 2 == 0) 0.75f else 0.45f)
            }
        }
    }
}

/** Like copy(alpha), but a colour that is already see-through gets lighter instead of darker. */
fun Color.fainter(share: Float): Color = copy(alpha = alpha * share)
