package dev.`fun`.dot

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

enum class Tool(val title: String, val forward: String, val back: String) {
    MUSIC("Music", "next", "previous"),
    SCROLL("Scroll", "next", "previous"),
    SWIPE("Swipe", "next", "previous"),
    TORCH("Torch", "on", "off"),
}

class WheelView(context: Context, start: Int, private val onPick: (Tool?) -> Unit) : View(context) {
    var selected = start
        private set
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
    }

    /** Where the highlight is, in item steps. It keeps counting so it never spins the long way round. */
    private var position = start.toFloat()
    private var target = start
    private var shown = 0f
    private var slide: ValueAnimator? = null

    private val cx get() = width / 2f
    private val cy get() = height / 2f
    private val radius get() = min(width, height) * 0.36f

    private fun point(step: Float, distance: Float): Pair<Float, Float> {
        val angle = Math.toRadians(step * 360.0 / Tool.entries.size - 90)
        return cx + distance * cos(angle).toFloat() to cy + distance * sin(angle).toFloat()
    }

    fun enter() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                shown = it.animatedValue as Float
                alpha = shown.coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    fun leave(done: () -> Unit) {
        animate().alpha(0f).scaleX(1.06f).scaleY(1.06f).setDuration(140).withEndAction(done).start()
    }

    fun move(step: Int) {
        target += step
        selected = Math.floorMod(target, Tool.entries.size)
        slide?.cancel()
        slide = ValueAnimator.ofFloat(position, target.toFloat()).apply {
            duration = 240
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener {
                position = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xF5000000.toInt())
        val spread = radius * (0.7f + 0.3f * shown)

        paint.color = 0xFF2A2A2A.toInt()
        for (i in 0 until 90) {
            val (x, y) = point(i * Tool.entries.size / 90f, spread)
            canvas.drawCircle(x, y, 1.4f * dp, paint)
        }

        val (hx, hy) = point(position, spread)
        paint.color = Color.WHITE
        canvas.drawCircle(hx, hy, 36 * dp, paint)

        Tool.entries.forEachIndexed { i, tool ->
            val (x, y) = point(i.toFloat(), spread)
            val under = hypot(x - hx, y - hy) < 28 * dp
            if (!under) {
                paint.color = 0xFF111111.toInt()
                canvas.drawCircle(x, y, 32 * dp, paint)
            }
            paint.color = if (under) Color.BLACK else Color.WHITE
            paint.textSize = 12 * dp
            canvas.drawText(tool.title, x, y + 4 * dp, paint)
        }

        val tool = Tool.entries[selected]
        paint.color = Color.WHITE
        Dots.draw(canvas, tool.title.uppercase(), cx, cy - 18 * dp, 4 * dp, paint)
        paint.color = Dots.GREY
        paint.textSize = 11 * dp
        // The two actions, with the red dot between them.
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(tool.forward, cx - 14 * dp, cy + 34 * dp, paint)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(tool.back, cx + 14 * dp, cy + 34 * dp, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.color = Dots.RED
        canvas.drawCircle(cx, cy + 30 * dp, 4 * dp, paint)
        paint.color = Dots.GREY
        canvas.drawText("●● next    ●●● back    ● pick", cx, height - 128 * dp, paint)

        // Close button.
        paint.color = 0xFF1C1C1C.toInt()
        canvas.drawCircle(cx, height - 72 * dp, 28 * dp, paint)
        paint.color = Color.WHITE
        paint.strokeWidth = 2 * dp
        val arm = 8 * dp
        canvas.drawLine(cx - arm, height - 72 * dp - arm, cx + arm, height - 72 * dp + arm, paint)
        canvas.drawLine(cx - arm, height - 72 * dp + arm, cx + arm, height - 72 * dp - arm, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val hit = Tool.entries.indices.firstOrNull {
                val (x, y) = point(it.toFloat(), radius)
                hypot(event.x - x, event.y - y) < 44 * dp
            }
            onPick(hit?.let { Tool.entries[it] })
        }
        return true
    }
}
