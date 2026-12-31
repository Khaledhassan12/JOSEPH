package com.khaledhassan.joseph.widget

import android.app.PendingIntent
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.Recording

/**
 * The three widgets' faces, drawn from a [WidgetSnapshot].
 *
 * A RemoteViews is rebuilt whole on every update, so nothing painted for one
 * theme can be left over from another. Every tap opens Joseph on its home
 * screen, where the recordings and the recorder's state are.
 */
internal object WidgetViews {

    fun status(context: Context, status: EngineStatus, palette: WidgetPalette?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_status)
        views.setTextViewText(R.id.widget_title, Strings.get(R.string.settings_joseph))
        views.setTextViewText(R.id.widget_status, Strings.get(statusWords(status)))
        dot(views, R.id.widget_dot, status, palette)
        paint(views, palette, texts = listOf(R.id.widget_status), dims = listOf(R.id.widget_title))
        opensJoseph(context, views, 0)
        return views
    }

    /** [rows] is how many of the newest recordings fit the widget's height. */
    fun recordings(
        context: Context,
        latest: List<Recording>,
        status: EngineStatus,
        rows: Int,
        palette: WidgetPalette?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_recordings)
        views.setTextViewText(R.id.widget_title, Strings.get(R.string.widget_recordings_label))
        dot(views, R.id.widget_dot, status, palette)
        val shown = latest.take(rows)
        for (i in ROWS.indices) {
            val row = ROWS[i]
            val recording = shown.getOrNull(i)
            views.setViewVisibility(row.box, if (recording == null) View.GONE else View.VISIBLE)
            if (recording != null) {
                views.setTextViewText(row.name, recording.title)
                views.setTextViewText(row.line, recording.subtitle)
            }
        }
        views.setViewVisibility(
            R.id.widget_empty,
            if (shown.isEmpty()) View.VISIBLE else View.GONE,
        )
        views.setTextViewText(R.id.widget_empty, Strings.get(R.string.home_empty_title))
        paint(
            views,
            palette,
            texts = ROWS.map { it.name },
            dims = ROWS.map { it.line } + R.id.widget_empty,
            accents = listOf(R.id.widget_title),
            cards = ROWS.map { it.box },
        )
        opensJoseph(context, views, 1)
        return views
    }

    fun stats(context: Context, stats: UsageStats, palette: WidgetPalette?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_stats)
        val values = listOf(
            stats.today.toString(),
            stats.lastSevenDays.toString(),
            stats.total.toString(),
            timeWords(stats.totalSeconds),
        )
        val labels = listOf(
            R.string.widget_stat_today,
            R.string.widget_stat_week,
            R.string.widget_stat_total,
            R.string.widget_stat_time,
        )
        for (i in CELLS.indices) {
            views.setTextViewText(CELLS[i].value, values[i])
            views.setTextViewText(CELLS[i].label, Strings.get(labels[i]))
        }
        paint(
            views,
            palette,
            dims = CELLS.map { it.label },
            accents = CELLS.map { it.value },
            cards = CELLS.map { it.box },
        )
        opensJoseph(context, views, 2)
        return views
    }

    /** "9 h 40 min", "25 min": hours only once there is one, in the app's language. */
    internal fun timeWords(totalSeconds: Long): String {
        val minutes = totalSeconds / 60
        return if (minutes >= 60) {
            Strings.get(R.string.widget_hours_minutes, minutes / 60, minutes % 60)
        } else {
            Strings.get(R.string.widget_minutes, minutes)
        }
    }

    private fun statusWords(status: EngineStatus): Int = when (status) {
        EngineStatus.READY -> R.string.header_memo_ready
        EngineStatus.OFF -> R.string.header_memo_off
        EngineStatus.CANNOT -> R.string.header_memo_cannot
        EngineStatus.SETUP -> R.string.widget_setup_needed
    }

    /** The dot's colour is the state's: emerald when ready, dim when off or
     *  not set up, red when it cannot record. */
    private fun dot(views: RemoteViews, id: Int, status: EngineStatus, palette: WidgetPalette?) {
        views.setImageViewResource(
            id,
            when (status) {
                EngineStatus.READY -> R.drawable.widget_dot_ready
                EngineStatus.CANNOT -> R.drawable.widget_dot_alarm
                EngineStatus.OFF, EngineStatus.SETUP -> R.drawable.widget_dot_off
            },
        )
        if (palette != null) {
            val colour = when (status) {
                EngineStatus.READY -> palette.accent
                EngineStatus.CANNOT -> palette.alarm
                EngineStatus.OFF, EngineStatus.SETUP -> palette.dim
            }
            views.setInt(id, "setColorFilter", colour)
        }
    }

    /** Paints the explicit theme over what the layout's resources say; a
     *  System theme ([palette] null) leaves them alone. */
    private fun paint(
        views: RemoteViews,
        palette: WidgetPalette?,
        texts: List<Int> = emptyList(),
        dims: List<Int> = emptyList(),
        accents: List<Int> = emptyList(),
        cards: List<Int> = emptyList(),
    ) {
        if (palette == null) return
        views.setInt(R.id.widget_root, "setBackgroundResource", palette.background)
        cards.forEach { views.setInt(it, "setBackgroundResource", palette.card) }
        texts.forEach { views.setTextColor(it, palette.text) }
        dims.forEach { views.setTextColor(it, palette.dim) }
        accents.forEach { views.setTextColor(it, palette.accent) }
    }

    private fun opensJoseph(context: Context, views: RemoteViews, requestCode: Int) {
        val open = PendingIntent.getActivity(
            context,
            requestCode,
            DeepLink.home(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
    }

    private class Row(val box: Int, val name: Int, val line: Int)

    private class Cell(val box: Int, val value: Int, val label: Int)

    private val ROWS = listOf(
        Row(R.id.widget_row_1, R.id.widget_name_1, R.id.widget_line_1),
        Row(R.id.widget_row_2, R.id.widget_name_2, R.id.widget_line_2),
        Row(R.id.widget_row_3, R.id.widget_name_3, R.id.widget_line_3),
        Row(R.id.widget_row_4, R.id.widget_name_4, R.id.widget_line_4),
    )

    private val CELLS = listOf(
        Cell(R.id.widget_cell_1, R.id.widget_value_1, R.id.widget_label_1),
        Cell(R.id.widget_cell_2, R.id.widget_value_2, R.id.widget_label_2),
        Cell(R.id.widget_cell_3, R.id.widget_value_3, R.id.widget_label_3),
        Cell(R.id.widget_cell_4, R.id.widget_value_4, R.id.widget_label_4),
    )
}
