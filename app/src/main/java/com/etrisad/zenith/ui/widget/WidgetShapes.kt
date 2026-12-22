package com.etrisad.zenith.ui.widget

import androidx.core.graphics.createBitmap
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

private val bitmapCache = android.util.LruCache<String, Bitmap>(30)

fun clearWidgetShapes() = bitmapCache.evictAll()

/** [shape] as a white bitmap for tinting, or [sourceBitmap] cut to that shape. */
internal fun createShapeBitmap(
    context: Context,
    sizeDp: Int,
    shape: RoundedPolygon,
    alpha: Int = 255,
    sourceBitmap: Bitmap? = null
): Bitmap {
    val uiMode = context.resources.configuration.uiMode
    val cacheKey = if (sourceBitmap != null) {
        "pkg_${sourceBitmap.hashCode()}_${sizeDp}_${shape.hashCode()}_$uiMode"
    } else {
        "shape_${sizeDp}_${shape.hashCode()}_$uiMode"
    }

    bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

    val density = context.resources.displayMetrics.density
    val sizePx = (sizeDp * density).toInt().coerceAtLeast(1)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val path = shape.toPath()
    val matrix = Matrix()
    matrix.setScale(sizePx.toFloat(), sizePx.toFloat())
    path.transform(matrix)

    val paint = Paint().apply {
        color = Color.WHITE
        this.alpha = alpha
        isAntiAlias = true
        isFilterBitmap = true
        style = Paint.Style.FILL
    }
    canvas.drawPath(path, paint)

    sourceBitmap?.let {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(it, null, Rect(0, 0, sizePx, sizePx), paint)
    }

    bitmapCache.put(cacheKey, bitmap)
    return bitmap
}
