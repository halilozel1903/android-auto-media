package io.github.halilozel1903.automedia.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the sample's artwork on a [Canvas]: abstract covers with the title's initials and a "DEMO" tag for shows and
 * albums, and white glyphs on a transparent background for genre categories (Android Auto tints category icons).
 * Nothing is downloaded or bundled.
 */
object DemoArt {

    fun draw(spec: DemoCatalog.ArtSpec, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        when (spec) {
            is DemoCatalog.ArtSpec.Cover -> cover(canvas, size.toFloat(), spec)
            is DemoCatalog.ArtSpec.Icon -> icon(canvas, size.toFloat(), spec.glyph)
        }
        return bitmap
    }

    private fun hsv(hue: Float, saturation: Float, value: Float): Int =
        Color.HSVToColor(floatArrayOf(((hue % 360f) + 360f) % 360f, saturation, value))

    private fun cover(canvas: Canvas, s: Float, spec: DemoCatalog.ArtSpec.Cover) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, s, s, hsv(spec.hue, 0.55f, 0.88f), hsv(spec.hue + 40f, 0.75f, 0.42f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, s, s, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.color = Color.WHITE
        if (spec.rings) {
            // Podcast covers: sound rings from the lower right corner.
            for (i in 1..5) {
                paint.alpha = 70 - i * 10
                paint.strokeWidth = s * 0.035f
                val r = s * 0.16f * i
                canvas.drawCircle(s * 0.82f, s * 0.78f, r, paint)
            }
        } else {
            // Album covers: a low sun over horizon lines.
            paint.style = Paint.Style.FILL
            paint.alpha = 60
            canvas.drawCircle(s * 0.68f, s * 0.46f, s * 0.2f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = s * 0.02f
            for (i in 0..4) {
                paint.alpha = 90 - i * 14
                val y = s * (0.6f + i * 0.055f)
                canvas.drawLine(s * 0.1f, y, s * 0.9f, y, paint)
            }
        }

        paint.style = Paint.Style.FILL
        paint.alpha = 255
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = s * 0.3f
        val initials = spec.title.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }
        canvas.drawText(initials, s * 0.08f, s * 0.9f, paint)

        // The tag that marks generated demo art.
        paint.textSize = s * 0.055f
        val tag = "DEMO"
        val width = paint.measureText(tag)
        val box = RectF(s * 0.06f, s * 0.06f, s * 0.06f + width + s * 0.06f, s * 0.06f + s * 0.09f)
        paint.color = Color.WHITE
        paint.alpha = 215
        canvas.drawRoundRect(box, s * 0.045f, s * 0.045f, paint)
        paint.color = hsv(spec.hue + 40f, 0.75f, 0.32f)
        canvas.drawText(tag, box.left + s * 0.03f, box.bottom - s * 0.027f, paint)
    }

    private fun icon(canvas: Canvas, s: Float, glyph: DemoCatalog.Glyph) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        when (glyph) {
            DemoCatalog.Glyph.Waves -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = s * 0.07f
                paint.strokeCap = Paint.Cap.ROUND
                for (row in 0..2) {
                    val path = Path()
                    val baseline = s * (0.32f + row * 0.18f)
                    path.moveTo(s * 0.15f, baseline)
                    var x = s * 0.15f
                    while (x <= s * 0.85f) {
                        path.lineTo(x, baseline + sin((x / s) * 4 * PI).toFloat() * s * 0.05f)
                        x += s * 0.01f
                    }
                    canvas.drawPath(path, paint)
                }
            }
            DemoCatalog.Glyph.Note -> {
                paint.style = Paint.Style.FILL
                canvas.drawOval(RectF(s * 0.22f, s * 0.62f, s * 0.48f, s * 0.82f), paint)
                canvas.drawRect(s * 0.42f, s * 0.2f, s * 0.48f, s * 0.72f, paint)
                val flag = Path().apply {
                    moveTo(s * 0.48f, s * 0.2f)
                    cubicTo(s * 0.62f, s * 0.26f, s * 0.78f, s * 0.32f, s * 0.7f, s * 0.5f)
                    cubicTo(s * 0.7f, s * 0.38f, s * 0.6f, s * 0.34f, s * 0.48f, s * 0.32f)
                    close()
                }
                canvas.drawPath(flag, paint)
            }
            DemoCatalog.Glyph.Moon -> {
                paint.style = Paint.Style.FILL
                val moon = Path().apply { addCircle(s * 0.5f, s * 0.5f, s * 0.32f, Path.Direction.CW) }
                val cut = Path().apply { addCircle(s * 0.66f, s * 0.38f, s * 0.28f, Path.Direction.CW) }
                moon.op(cut, Path.Op.DIFFERENCE)
                canvas.drawPath(moon, paint)
            }
            DemoCatalog.Glyph.Sun -> {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.17f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = s * 0.06f
                paint.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 8) {
                    val angle = i * PI / 4
                    val inner = s * 0.26f
                    val outer = s * 0.38f
                    canvas.drawLine(
                        s * 0.5f + cos(angle).toFloat() * inner,
                        s * 0.5f + sin(angle).toFloat() * inner,
                        s * 0.5f + cos(angle).toFloat() * outer,
                        s * 0.5f + sin(angle).toFloat() * outer,
                        paint,
                    )
                }
            }
        }
    }
}
