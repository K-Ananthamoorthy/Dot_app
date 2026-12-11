package dev.`fun`.dot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** One line in the side menu: a name on the left, its state on the right. */
class Entry(val title: String, val value: String = "", val warn: Boolean = false, val onClick: (() -> Unit)? = null)

/** The menu that slides in from the left when DOT is tapped. */
class Drawer(context: Context, private val onShut: () -> Unit) : FrameLayout(context) {
    private val scrim = View(context).apply {
        setBackgroundColor(0xF2000000.toInt())
        setOnClickListener { shut() }
    }
    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val panel = ScrollView(context).apply {
        isClickable = true
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        setBackgroundColor(Color.BLACK)
        addView(list)
    }
    private val panelWidth = (resources.displayMetrics.widthPixels * 0.85f).toInt()

    var isOpen = false
        private set

    init {
        visibility = GONE
        addView(scrim)
        addView(panel, LayoutParams(panelWidth, LayoutParams.MATCH_PARENT))
    }

    fun setInsets(top: Int, bottom: Int) =
        list.setPadding(context.dp(28), top + context.dp(20), context.dp(28), bottom + context.dp(20))

    fun fill(sections: List<Pair<String, List<Entry>>>, version: String) {
        list.removeAllViews()
        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        // The title is three letters of four-dp dots; the version sits on its baseline.
        header.addView(
            DotText(context, 4f).apply { text = "DOT" },
            LinearLayout.LayoutParams(context.dp(68), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        val tag = FrameLayout(context)
        tag.addView(
            context.label(version, 10, 0xFF6A6A6A.toInt()).apply { includeFontPadding = false },
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                leftMargin = context.dp(8)
            },
        )
        header.addView(tag, LinearLayout.LayoutParams(0, context.dp(28), 1f))
        header.addView(CloseButton(context).apply { setOnClickListener { shut() } })
        list.add(header, 0)
        sections.forEach { (name, entries) ->
            list.add(context.label(name, 11, Dots.GREY).apply { letterSpacing = 0.2f }, 22)
            entries.forEach { entry ->
                val row = LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, context.dp(8), 0, context.dp(8))
                    entry.onClick?.let { click -> setOnClickListener { click() } }
                }
                row.addView(
                    context.body(entry.title, 16, Color.WHITE),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                )
                row.addView(context.body(entry.value, 14, if (entry.warn) Dots.RED else Dots.GREY))
                list.add(row, 0)
            }
        }
    }

    fun open() {
        if (isOpen) return
        isOpen = true
        visibility = VISIBLE
        panel.translationX = -panelWidth.toFloat()
        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(250).start()
        panel.animate().translationX(0f).setDuration(320).setInterpolator(DecelerateInterpolator(2f))
            .withEndAction(null).start()
    }

    fun shut() {
        if (!isOpen) return
        isOpen = false
        scrim.animate().alpha(0f).setDuration(200).start()
        panel.animate().translationX(-panelWidth.toFloat()).setDuration(200)
            .withEndAction { visibility = GONE }.start()
        onShut()
    }
}

/** A small cross in a circle, so it is plain how to leave. */
class CloseButton(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        contentDescription = "Close"
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) = setMeasuredDimension(context.dp(40), context.dp(40))

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val arm = context.dp(5).toFloat()
        paint.color = 0xFF1C1C1C.toInt()
        canvas.drawCircle(c, c, c, paint)
        paint.color = Color.WHITE
        paint.strokeWidth = context.dp(2).toFloat()
        canvas.drawLine(c - arm, c - arm, c + arm, c + arm, paint)
        canvas.drawLine(c - arm, c + arm, c + arm, c - arm, paint)
    }
}

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

fun Context.label(value: String, size: Int, color: Int) = TextView(this).apply {
    text = value
    textSize = size.toFloat()
    typeface = Typeface.MONOSPACE
    setTextColor(color)
}

/** Running text, which reads and wraps better than the monospace used for labels. */
fun Context.body(value: String, size: Int, color: Int) = TextView(this).apply {
    text = value
    textSize = size.toFloat()
    typeface = Typeface.SANS_SERIF
    setTextColor(color)
}

fun LinearLayout.add(view: View, top: Int) = addView(
    view,
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        .apply { topMargin = context.dp(top) },
)
