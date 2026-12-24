package com.etrisad.zenith.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import androidx.compose.ui.window.DialogWindowProvider

// Frosted glass only for what really lies over something: the menu bar, the top bar, a sheet, and the cards on Home that slide over the sun.

/** Soft, but with little spread: with more, shapes behind the glass grow round and run into each other. */
private val BlurRadius = 8.dp

/** A faint, almost sharp copy over the blur: shapes keep their edges, and text behind the glass can still be read. */
private val EdgeRadius = 1.5.dp
private const val EdgeStrength = 0.3f

/** How milky the glass is. The same everywhere. */
const val VEIL = 0.56f
private val SoftEdge = 22.dp
internal val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Where each picture begins: next to a navigation rail that is not the edge of the window. */
private val origins = java.util.WeakHashMap<GraphicsLayer, androidx.compose.runtime.MutableState<Offset>>()
private fun originOf(layer: GraphicsLayer) = origins.getOrPut(layer) { mutableStateOf(Offset.Zero) }

/** Keeps a picture of the page, so what floats over it can show it blurred. */
fun Modifier.behindGlass(layer: GraphicsLayer): Modifier = if (!canBlur) this else onGloballyPositioned { originOf(layer).value = it.positionInRoot() }.drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * A picture that stands still while cards slide over it, like the sun on Home. It is blurred as a whole and only when it changes;
 * the cards just show their part of it, so scrolling costs next to nothing.
 */
class Backdrop internal constructor(internal val picture: GraphicsLayer, internal val blurred: GraphicsLayer, internal val edges: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val picture = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    val edges = rememberGraphicsLayer()
    return remember(picture, blurred, edges) { Backdrop(picture, blurred, edges) }
}

/** Draws the content and keeps it as the picture for [overBackdrop]. */
fun Modifier.backdrop(backdrop: Backdrop): Modifier = if (!canBlur) this else onGloballyPositioned { backdrop.origin = it.positionInRoot() }.drawWithContent {
    backdrop.picture.record { this@drawWithContent.drawContent() }
    drawLayer(backdrop.picture)
    listOf(backdrop.blurred to BlurRadius, backdrop.edges to EdgeRadius).forEach { (layer, radius) ->
        layer.renderEffect = RenderEffect.createBlurEffect(radius.toPx(), radius.toPx(), Shader.TileMode.CLAMP).asComposeRenderEffect()
        layer.record { drawLayer(backdrop.picture) }
    }
    backdrop.edges.alpha = EdgeStrength
}

/** The part of [backdrop] behind this place, out of focus. Clip to the shape of the card first. */
fun Modifier.overBackdrop(backdrop: Backdrop): Modifier = composed {
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.drawBehind {
        translate(backdrop.origin.x - place.x, backdrop.origin.y - place.y) {
            drawLayer(backdrop.blurred)
            drawLayer(backdrop.edges)
        }
    }
}

/**
 * Draws the page behind this place blurred, under a thin [veil]. With [softEdge] the glass ends softly below this place.
 * Before Android 12 there is no blur, so the veil is almost solid there.
 * [strength] fades it in, from 0 to 1.
 */
fun Modifier.frosted(behind: GraphicsLayer, veil: Color, softEdge: Boolean = false, milk: Float = VEIL, strength: () -> Float = { 1f }): Modifier = composed {
    val blurred = rememberGraphicsLayer()
    val edges = rememberGraphicsLayer()
    val pane = rememberGraphicsLayer()
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.drawBehind {
        val shown = strength()
        if (shown <= 0.01f) return@drawBehind
        val origin = originOf(behind).value
        // The soft part hangs below, so whatever stands on the glass has it fully behind itself.
        // Sizes are worked out here: asking for the density while recording never comes back (Compose 1.7).
        val full = if (softEdge) size.copy(height = size.height + SoftEdge.toPx()) else size
        val solid = size.height / full.height
        val area = IntSize(ceil(full.width).toInt(), ceil(full.height).toInt())
        if (canBlur) {
            blurred.renderEffect = RenderEffect.createBlurEffect(BlurRadius.toPx(), BlurRadius.toPx(), Shader.TileMode.CLAMP).asComposeRenderEffect()
            blurred.record(area) { translate(origin.x - place.x, origin.y - place.y) { drawLayer(behind) } }
            edges.renderEffect = RenderEffect.createBlurEffect(EdgeRadius.toPx(), EdgeRadius.toPx(), Shader.TileMode.CLAMP).asComposeRenderEffect()
            edges.alpha = EdgeStrength
            edges.record(area) { translate(origin.x - place.x, origin.y - place.y) { drawLayer(behind) } }
        }
        if (softEdge) pane.compositingStrategy = CompositingStrategy.Offscreen
        pane.record(area) {
            if (canBlur) {
                drawLayer(blurred)
                drawLayer(edges)
            }
            drawRect(veil, alpha = if (!canBlur) 0.95f else milk)
            if (softEdge) drawRect(Brush.verticalGradient(0f to Color.Black, solid to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }
        pane.alpha = shown
        drawLayer(pane)
    }
}

/** The colour of a card on a sheet. */
val ColorScheme.sheetCard: Color get() = (if (surface.luminance() < 0.5f) surfaceContainer else surfaceContainerLow).copy(alpha = 1f)

/** The Material sheet, with the page behind it out of focus. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor),
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit
) = androidx.compose.material3.ModalBottomSheet(
    onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState, shape = shape, containerColor = containerColor,
    contentColor = contentColor, dragHandle = dragHandle, contentWindowInsets = contentWindowInsets, properties = properties
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurBehindWindow(isOn = sheetState.targetValue != SheetValue.Hidden)
    val column = this
    // On a sheet nothing shines through a card, and at night a card needs a lighter colour to be seen at all.
    val colors = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = colors.copy(surfaceContainerLow = colors.sheetCard)) {
        CompositionLocalProvider(LocalLandscape provides null, LocalBehind provides null) { column.content() }
    }
}

/** The Material dialog, with the page behind it out of focus. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null
) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismissRequest, modifier = modifier, dismissButton = dismissButton, title = title, text = text,
    confirmButton = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            var isOn by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { isOn = true }
            BlurBehindWindow(isOn)
        }
        confirmButton()
    }
)

/** Asks the phone to blur what lies behind this window. Some phones, and battery saver, say no; then only the dark veil shows. */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun BlurBehindWindow(isOn: Boolean) {
    val view = LocalView.current
    val window = remember(view) { view.dialogWindow() } ?: return
    val animated = animateIntAsState(if (isOn) 12 else 0, tween(260), label = "blur behind")
    // Read here and not inside the effect, or the effect would never run again.
    val radius = animated.value
    SideEffect {
        if (radius > 0) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply { blurBehindRadius = radius }
    }
}

private fun View.dialogWindow(): Window? = generateSequence(this as Any?) { (it as? View)?.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
