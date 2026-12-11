package dev.`fun`.dot

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.widget.RemoteViews

/** The large home-screen widget: the buds, the mode, the battery and two buttons. */
open class DotWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context)

    companion object {
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            listOf(
                DotWidget::class.java to R.layout.widget_wide,
                DotSquareWidget::class.java to R.layout.widget_square,
            ).forEach { (widget, layout) ->
                val ids = manager.getAppWidgetIds(ComponentName(context, widget))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, build(context, layout))
            }
        }

        private fun build(context: Context, layout: Int): RemoteViews {
            val views = RemoteViews(context.packageName, layout)
            val name = BudsService.earbuds(context)
            val prefs = context.getSharedPreferences(DotService.PREFS, Context.MODE_PRIVATE)
            val known = name ?: prefs.getString("name", null)
            val product = if (known == null) Products.byKey(null) else Products.find(known)

            // The square one has no room for a picture.
            if (layout == R.layout.widget_wide) {
                val picture = product?.let {
                    val colour = prefs.getInt("colour_${it.key}", 0).coerceIn(0, it.colours.lastIndex)
                    if (name == null && it.closed.isNotEmpty()) it.closed[colour] else it.colours[colour].second
                } ?: R.drawable.ic_wheel
                views.setImageViewResource(R.id.picture, picture)
                views.setOnClickPendingIntent(R.id.picture, open(context))
            }

            val mode = DotService.instance?.tool ?: Tool.MUSIC
            views.setImageViewBitmap(R.id.mode, dotText(context, mode.title.uppercase()))
            val battery = name?.let { Buds.battery(context, it) }
            val paused = DotService.paused(context)
            views.setTextViewText(
                R.id.status,
                when {
                    paused -> "○ Paused"
                    name == null -> "○ Not connected"
                    battery == null -> "● Connected"
                    else -> "● $battery%"
                },
            )
            views.setTextColor(R.id.status, if (paused || name == null) Dots.GREY else Color.WHITE)
            views.setInt(R.id.power, "setColorFilter", if (paused) Dots.GREY else Color.WHITE)

            views.setOnClickPendingIntent(R.id.wheel, BudsService.command(context, BudsService.WHEEL))
            views.setOnClickPendingIntent(R.id.power, BudsService.command(context, BudsService.TOGGLE))
            views.setOnClickPendingIntent(R.id.mode, open(context))
            return views
        }

        private fun open(context: Context) = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )

        /** Widgets cannot draw their own views, so the dot lettering is sent as a picture. */
        private fun dotText(context: Context, text: String): Bitmap {
            val pitch = 3 * context.resources.displayMetrics.density
            val bitmap = Bitmap.createBitmap(
                Dots.width(text, pitch).toInt(), (7 * pitch).toInt(), Bitmap.Config.ARGB_8888,
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            Dots.draw(Canvas(bitmap), text, bitmap.width / 2f, 0f, pitch, paint)
            return bitmap
        }
    }
}

/** The square widget: the mode, the battery and the same two buttons. */
class DotSquareWidget : DotWidget()
