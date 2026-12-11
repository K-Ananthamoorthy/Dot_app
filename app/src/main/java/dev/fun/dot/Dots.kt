package dev.`fun`.dot

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator

/** A tiny 5x7 dot-matrix alphabet, one 5-bit number per row. */
object Dots {
    const val RED = 0xFFD71921.toInt()
    const val GREY = 0xFF8A8A8A.toInt()

    private val glyphs: Map<Char, IntArray> = mapOf(
        'A' to intArrayOf(14, 17, 17, 31, 17, 17, 17),
        'B' to intArrayOf(30, 17, 17, 30, 17, 17, 30),
        'C' to intArrayOf(14, 17, 16, 16, 16, 17, 14),
        'D' to intArrayOf(30, 17, 17, 17, 17, 17, 30),
        'E' to intArrayOf(31, 16, 16, 30, 16, 16, 31),
        'F' to intArrayOf(31, 16, 16, 30, 16, 16, 16),
        'K' to intArrayOf(17, 18, 20, 24, 20, 18, 17),
        'H' to intArrayOf(17, 17, 17, 31, 17, 17, 17),
        'I' to intArrayOf(14, 4, 4, 4, 4, 4, 14),
        'L' to intArrayOf(16, 16, 16, 16, 16, 16, 31),
        'M' to intArrayOf(17, 27, 21, 21, 17, 17, 17),
        'O' to intArrayOf(14, 17, 17, 17, 17, 17, 14),
        'P' to intArrayOf(30, 17, 17, 30, 16, 16, 16),
        'R' to intArrayOf(30, 17, 17, 30, 20, 18, 17),
        'S' to intArrayOf(15, 16, 16, 14, 1, 1, 30),
        'T' to intArrayOf(31, 4, 4, 4, 4, 4, 4),
        'U' to intArrayOf(17, 17, 17, 17, 17, 17, 14),
        'V' to intArrayOf(17, 17, 17, 17, 17, 10, 4),
        'W' to intArrayOf(17, 17, 17, 21, 21, 21, 10),
        'Y' to intArrayOf(17, 17, 10, 4, 4, 4, 4),
    )

    fun width(text: String, pitch: Float) = (text.length * 6 - 1) * pitch

    /** Where each dot of [text] sits, laid out the same way as [draw]. */
    fun points(text: String, cx: Float, top: Float, pitch: Float): List<Pair<Float, Float>> = buildList {
        var x = cx - width(text, pitch) / 2
        for (c in text) {
            glyphs[c]?.forEachIndexed { row, bits ->
                for (col in 0 until 5) {
                    if (bits and (16 shr col) != 0) add(x + (col + 0.5f) * pitch to top + (row + 0.5f) * pitch)
                }
            }
            x += 6 * pitch
        }
    }

    /** Draws [text] centred on [cx], with its top edge at [top]. */
    fun draw(canvas: Canvas, text: String, cx: Float, top: Float, pitch: Float, paint: Paint) {
        var x = cx - width(text, pitch) / 2
        for (c in text) {
            glyphs[c]?.forEachIndexed { row, bits ->
                for (col in 0 until 5) {
                    if (bits and (16 shr col) != 0) {
                        canvas.drawCircle(x + (col + 0.5f) * pitch, top + (row + 0.5f) * pitch, pitch * 0.4f, paint)
                    }
                }
            }
            x += 6 * pitch
        }
    }
}

/** A number with its icon, over a row of dots that fill up with it. */
class Meter(context: Context, private var kind: Kind) : View(context) {
    enum class Kind(val spoken: String) { BATTERY("Battery"), CASE("Case"), VOLUME("Volume") }

    private var charging = false

    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE }
    private var percent: Int? = null
    private var target: Int? = null
    private var fill: ValueAnimator? = null

    fun show(value: Int?, charging: Boolean = false, kind: Kind = this.kind) {
        contentDescription = "${kind.spoken} ${value ?: "unknown"}${if (charging) ", charging" else ""}"
        if (this.charging != charging || this.kind != kind) {
            this.charging = charging
            this.kind = kind
            invalidate()
        }
        if (value == target) return
        target = value
        fill?.cancel()
        if (value == null) {
            percent = null
            invalidate()
            return
        }
        // Counts up or down to the new value.
        fill = ValueAnimator.ofInt(percent ?: 0, value).apply {
            duration = 600
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                percent = it.animatedValue as Int
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (44 * dp).toInt())

    override fun onDraw(canvas: Canvas) {
        val value = (if (charging) "⚡" else "") + (percent?.let { "$it%" } ?: "--")
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textSize = 20 * dp
        val icon = 24 * dp
        val gap = 8 * dp
        val left = (width - paint.measureText(value) - gap - icon) / 2
        canvas.drawText(value, left, 21 * dp, paint)
        val x = left + paint.measureText(value) + gap
        when (kind) {
            Kind.BATTERY -> drawBattery(canvas, x)
            Kind.CASE -> drawCase(canvas, x)
            Kind.VOLUME -> drawSpeaker(canvas, x)
        }

        paint.style = Paint.Style.FILL
        val lit = ((percent ?: 0) + 5) / 10
        for (i in 0 until 10) {
            paint.color = if (i < lit) Color.WHITE else 0xFF2E2E2E.toInt()
            canvas.drawCircle((i + 0.5f) * width / 10, 38 * dp, 2.5f * dp, paint)
        }
    }

    private fun drawBattery(canvas: Canvas, x: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        canvas.drawRoundRect(x, 8 * dp, x + 20 * dp, 20 * dp, 3 * dp, 3 * dp, paint)
        paint.style = Paint.Style.FILL
        canvas.drawRect(x + 21 * dp, 11.5f * dp, x + 23 * dp, 16.5f * dp, paint)
        val level = (percent ?: 0) / 100f
        canvas.drawRoundRect(x + 2.5f * dp, 10.5f * dp, x + 2.5f * dp + 15 * dp * level, 17.5f * dp, dp, dp, paint)
    }

    /** The shut case with its dial in the corner. */
    private fun drawCase(canvas: Canvas, x: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        canvas.drawRoundRect(x + 2 * dp, 5 * dp, x + 20 * dp, 23 * dp, 5 * dp, 5 * dp, paint)
        canvas.drawCircle(x + 8 * dp, 11 * dp, 3.5f * dp, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSpeaker(canvas: Canvas, x: Float) {
        val cone = Path().apply {
            moveTo(x, 11 * dp)
            lineTo(x + 4 * dp, 11 * dp)
            lineTo(x + 10 * dp, 6 * dp)
            lineTo(x + 10 * dp, 22 * dp)
            lineTo(x + 4 * dp, 17 * dp)
            lineTo(x, 17 * dp)
            close()
        }
        canvas.drawPath(cone, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        paint.strokeCap = Paint.Cap.ROUND
        val level = percent ?: 0
        listOf(1 to 5f, 40 to 9f, 70 to 13f).forEach { (from, r) ->
            if (level >= from) {
                canvas.drawArc(x + (9 - r) * dp, (14 - r) * dp, x + (9 + r) * dp, (14 + r) * dp, -42f, 84f, false, paint)
            }
        }
        paint.strokeCap = Paint.Cap.BUTT
    }
}

/** Left-aligned dot-matrix heading. */
class DotText(context: Context, size: Float) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pitch = size * resources.displayMetrics.density

    var centred = false

    /** Draws a small wheel in the same dots just before the word, as one mark with it. */
    var wheel = false

    var text = ""
        set(value) {
            field = value
            contentDescription = value
            invalidate()
        }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (7 * pitch).toInt())

    override fun onDraw(canvas: Canvas) {
        // The wheel is seven dots wide, with a two-dot gap before the first letter.
        val lead = if (wheel) 9 * pitch else 0f
        val whole = lead + Dots.width(text, pitch)
        val left = if (centred) (width - whole) / 2 else 0f
        if (wheel) {
            WHEEL.forEachIndexed { row, bits ->
                for (col in 0 until 7) {
                    if (bits and (64 shr col) != 0) {
                        canvas.drawCircle(left + (col + 0.5f) * pitch, (row + 0.5f) * pitch, pitch * 0.4f, paint)
                    }
                }
            }
            paint.color = Dots.RED
            canvas.drawCircle(left + 3.5f * pitch, 3.5f * pitch, pitch * 0.75f, paint)
            paint.color = Color.WHITE
        }
        Dots.draw(canvas, text, left + lead + Dots.width(text, pitch) / 2, 0f, pitch, paint)
    }

    private companion object {
        val WHEEL = intArrayOf(28, 34, 65, 65, 65, 34, 28)
    }
}
