package com.md.gallery.ui.screens.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Original", null), SQUARE("1:1", 1f), R4_3("4:3", 4f / 3f), R3_4("3:4", 3f / 4f), R16_9("16:9", 16f / 9f)
}

/** Color-matrix presets only. There is deliberately no color picker anywhere in the app. */
enum class FilterPreset(val label: String) {
    NONE("Original"), MONO("Monochrome"), CINEMATIC("Cinematic"), VIVID("Vivid"), FILM("Film"), BLUE("Blue")
}

data class DrawStroke(val color: Int, val width: Float, val points: List<Offset>)
data class TextLayer(val text: String, val x: Float, val y: Float, val color: Int, val size: Float)

data class EditState(
    val rotation90: Int = 0,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val straighten: Float = 0f,
    val cropAspect: CropAspect = CropAspect.FREE,
    val cropZoom: Float = 1f,
    val filter: FilterPreset = FilterPreset.NONE,
    val brightness: Float = 0f,   // -0.5..0.5
    val contrast: Float = 1f,     // 0.5..1.5
    val saturation: Float = 1f,   // 0..2
    val strokes: List<DrawStroke> = emptyList(),
    val texts: List<TextLayer> = emptyList(),
) {
    val canUndo get() = strokes.isNotEmpty() || texts.isNotEmpty()
}

/** One pipeline for preview (downscaled source) and export (full-size source). Overlays use normalized coords. */
object EditEngine {
    private fun scale(r: Float, g: Float, b: Float) = ColorMatrix(floatArrayOf(
        r, 0f, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f))

    private fun contrastBrightness(c: Float, brightness255: Float): ColorMatrix {
        val off = brightness255 + 128f * (1f - c)
        return ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, off, 0f, c, 0f, 0f, off, 0f, 0f, c, 0f, off, 0f, 0f, 0f, 1f, 0f))
    }

    private fun sat(s: Float) = ColorMatrix().apply { setSaturation(s) }

    private fun preset(p: FilterPreset): ColorMatrix? = when (p) {
        FilterPreset.NONE -> null
        FilterPreset.MONO -> sat(0f)
        FilterPreset.CINEMATIC -> sat(0.85f).apply { postConcat(scale(0.95f, 1f, 1.08f)); postConcat(contrastBrightness(1.12f, 0f)) }
        FilterPreset.VIVID -> sat(1.4f).apply { postConcat(contrastBrightness(1.1f, 0f)) }
        FilterPreset.FILM -> sat(0.8f).apply { postConcat(scale(1.06f, 1f, 0.92f)); postConcat(contrastBrightness(0.95f, 8f)) }
        FilterPreset.BLUE -> sat(0.9f).apply { postConcat(scale(0.8f, 0.9f, 1.2f)) }
    }

    fun colorMatrix(s: EditState): ColorMatrix = ColorMatrix().apply {
        preset(s.filter)?.let { postConcat(it) }
        postConcat(sat(s.saturation))
        postConcat(contrastBrightness(s.contrast, s.brightness * 255f))
    }

    fun render(src: Bitmap, s: EditState): Bitmap {
        // 1) crop (centered, by aspect + zoom)
        var cw = src.width.toFloat()
        var ch = src.height.toFloat()
        s.cropAspect.ratio?.let { r -> if (cw / ch > r) cw = ch * r else ch = cw / r }
        val z = s.cropZoom.coerceAtLeast(1f)
        cw /= z; ch /= z
        val w = cw.roundToInt().coerceIn(1, src.width)
        val h = ch.roundToInt().coerceIn(1, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - w) / 2, (src.height - h) / 2, w, h)

        // 2) rotate / flip / straighten, with the color filter applied while drawing
        val odd = s.rotation90 % 2 != 0
        val outW = if (odd) cropped.height else cropped.width
        val outH = if (odd) cropped.width else cropped.height
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        val theta = Math.toRadians(abs(s.straighten).toDouble())
        val fill = (cos(theta) + sin(theta) * max(outW.toFloat() / outH, outH.toFloat() / outW)).toFloat()
        val m = Matrix().apply {
            postTranslate(-cropped.width / 2f, -cropped.height / 2f)
            postScale(if (s.flipH) -1f else 1f, if (s.flipV) -1f else 1f)
            postRotate(s.rotation90 * 90f + s.straighten)
            postScale(fill, fill)
            postTranslate(outW / 2f, outH / 2f)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(s)) }
        canvas.drawBitmap(cropped, m, paint)

        // 3) overlays
        val base = min(outW, outH).toFloat()
        s.strokes.forEach { st ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.color; style = Paint.Style.STROKE; strokeWidth = st.width * base
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            }
            if (st.points.size == 1) canvas.drawPoint(st.points[0].x * outW, st.points[0].y * outH, p)
            else {
                val path = Path()
                st.points.forEachIndexed { i, pt -> if (i == 0) path.moveTo(pt.x * outW, pt.y * outH) else path.lineTo(pt.x * outW, pt.y * outH) }
                canvas.drawPath(path, p)
            }
        }
        s.texts.forEach { t ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.color; textSize = t.size * base; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText(t.text, t.x * outW, t.y * outH, p)
        }
        return out
    }
}
