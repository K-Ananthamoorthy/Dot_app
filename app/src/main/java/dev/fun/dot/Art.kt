package dev.`fun`.dot

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** A dial drawn in dots, for earbuds there is no picture of. */
class DialArt(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) * 0.36f
        val dot = radius * 0.025f
        fun ring(distance: Float, count: Int, size: Float, color: Int) {
            paint.color = color
            for (i in 0 until count) {
                val a = Math.toRadians(i * 360.0 / count - 90)
                canvas.drawCircle(cx + distance * cos(a).toFloat(), cy + distance * sin(a).toFloat(), size, paint)
            }
        }
        ring(radius, 48, dot, Color.WHITE)
        ring(radius * 0.82f, 36, dot * 0.8f, 0xFF555555.toInt())
        ring(radius * 0.64f, 28, dot * 0.7f, 0xFF333333.toInt())
        paint.color = Dots.RED
        canvas.drawCircle(cx, cy, radius * 0.12f, paint)
    }
}

/**
 * The opening: DOT comes into focus, a red dot lands beside it, and the view
 * dives through the red dot into the app.
 */
class Splash(context: Context, private val done: () -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dp = resources.displayMetrics.density
    private var time = 0f
    private val pitch = 11 * dp

    init {
        isClickable = true
    }

    fun play() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1700
            interpolator = LinearInterpolator()
            addUpdateListener {
                time = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = done()
            })
            start()
        }
    }

    /** How far [time] is between [start] and [end], from 0 to 1. */
    private fun phase(start: Float, end: Float) = ((time - start) / (end - start)).coerceIn(0f, 1f)

    private fun ease(t: Float) = 1 - (1 - t).pow(3)

    override fun onDraw(canvas: Canvas) {
        val appear = ease(phase(0f, 0.32f))
        val land = ease(phase(0.3f, 0.5f))
        val dive = phase(0.64f, 1f).pow(3)

        // The word sits a little left of centre, so word and dot are centred together.
        val wordX = width / 2f - pitch
        val top = height / 2f - 3.5f * pitch
        val dotX = wordX + Dots.width("DOT", pitch) / 2 + 1.6f * pitch
        val dotY = height / 2f + 2.5f * pitch

        canvas.drawColor(Color.argb((255 * (1 - phase(0.9f, 1f))).toInt(), 0, 0, 0))
        canvas.save()
        val zoom = 1 + dive * 90
        canvas.scale(zoom, zoom, dotX, dotY)

        canvas.save()
        val grow = 0.92f + 0.08f * appear
        canvas.scale(grow, grow, width / 2f, height / 2f)
        paint.color = Color.WHITE
        paint.alpha = (255 * appear * (1 - phase(0.68f, 0.84f))).toInt()
        Dots.draw(canvas, "DOT", wordX, top, pitch, paint)
        canvas.restore()

        if (land > 0) {
            paint.color = Dots.RED
            paint.alpha = (255 * land * (1 - phase(0.9f, 1f))).toInt()
            val drop = (1 - land) * 6 * pitch
            canvas.drawCircle(dotX, dotY - drop, pitch * 0.9f, paint)
        }
        canvas.restore()
    }
}
