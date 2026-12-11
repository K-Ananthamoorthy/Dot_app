package dev.`fun`.dot

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout

class Choice(val title: String, val selected: Boolean, val onClick: () -> Unit)

/** A short sheet from the bottom: a title, a few words, then choices or one button. */
class Popup(context: Context, private val onShut: () -> Unit) : FrameLayout(context) {
    private val scrim = View(context).apply {
        setBackgroundColor(0xB3000000.toInt())
        setOnClickListener { shut() }
    }
    private val sheet = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        background = GradientDrawable().apply {
            setColor(0xFF121212.toInt())
            val r = context.dp(24).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
    }
    private var bottomInset = 0

    var isOpen = false
        private set

    init {
        visibility = GONE
        addView(scrim)
        addView(sheet, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    fun setInsets(bottom: Int) {
        bottomInset = bottom
    }

    fun show(
        title: String,
        body: String? = null,
        rows: List<Pair<String, String>> = emptyList(),
        note: String? = null,
        choices: List<Choice> = emptyList(),
        button: String? = null,
        onButton: () -> Unit = {},
    ) {
        sheet.removeAllViews()
        sheet.setPadding(context.dp(28), context.dp(26), context.dp(28), bottomInset + context.dp(18))
        sheet.addView(context.body(title, 20, Color.WHITE))
        body?.let {
            sheet.add(context.body(it, 15, 0xFFBDBDBD.toInt()).apply { setLineSpacing(0f, 1.25f) }, 12)
        }
        rows.forEachIndexed { i, (what, does) ->
            val line = LinearLayout(context)
            line.addView(context.body(what, 15, Color.WHITE), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(
                context.body(does, 15, Dots.GREY).apply { gravity = Gravity.END },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            sheet.add(line, if (i == 0) 20 else 16)
        }
        note?.let {
            sheet.add(context.body(it, 13, Dots.GREY).apply { setLineSpacing(0f, 1.25f) }, 18)
        }
        choices.forEach { choice ->
            val row = LinearLayout(context).apply {
                setPadding(0, context.dp(13), 0, context.dp(13))
                setOnClickListener {
                    choice.onClick()
                    shut()
                }
            }
            row.addView(
                context.body(choice.title, 16, if (choice.selected) Color.WHITE else Dots.GREY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            row.addView(context.label(if (choice.selected) "✓" else "", 15, Dots.RED))
            sheet.add(row, 4)
        }
        button?.let {
            val pill = context.body(it, 15, Color.BLACK).apply {
                gravity = Gravity.CENTER
                setPadding(0, context.dp(15), 0, context.dp(15))
                background = GradientDrawable().apply {
                    cornerRadius = context.dp(30).toFloat()
                    setColor(Color.WHITE)
                }
                setOnClickListener {
                    shut()
                    onButton()
                }
            }
            sheet.add(pill, 22)
        }

        isOpen = true
        visibility = VISIBLE
        scrim.alpha = 0f
        scrim.animate().alpha(1f).setDuration(220).start()
        sheet.translationY = context.dp(420).toFloat()
        sheet.animate().translationY(0f).setDuration(300).setInterpolator(DecelerateInterpolator(2f))
            .withEndAction(null).start()
    }

    fun shut() {
        if (!isOpen) return
        isOpen = false
        scrim.animate().alpha(0f).setDuration(180).start()
        sheet.animate().translationY(sheet.height.toFloat()).setDuration(180)
            .withEndAction { visibility = GONE }.start()
        onShut()
    }
}
