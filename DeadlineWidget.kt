package com.emmy.dayplanner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import org.json.JSONArray

// Keeps the list of tasks that have deadlines, as sent by the page
object WidgetStore {
    private const val PREFS = "widget"
    private const val KEY_TASKS = "tasks"
    private const val KEY_ON = "on"

    fun saveTasks(ctx: Context, json: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TASKS, json).apply()
        refresh(ctx)
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        refresh(ctx)
    }

    fun enabled(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true)

    fun tasks(ctx: Context): JSONArray {
        if (!enabled(ctx)) return JSONArray()
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TASKS, "[]") ?: "[]"
        return try { JSONArray(saved) } catch (e: Exception) { JSONArray() }
    }

    fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, DeadlineWidget::class.java))
        if (ids.isEmpty()) return
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        for (id in ids) DeadlineWidget.update(ctx, mgr, id)
    }
}

class DeadlineWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(ctx, mgr, id)
    }

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_deadlines)
            val svc = Intent(ctx, DeadlineWidgetService::class.java)
            svc.data = android.net.Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
            views.setRemoteAdapter(R.id.widget_list, svc)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)

            val on = WidgetStore.enabled(ctx)
            views.setTextViewText(
                R.id.widget_empty,
                if (on) "No unfinished tasks.\nAdd one in the app."
                else "Widget is switched off.\nTurn it on in Day Planner settings."
            )

            // Tapping the widget opens the app
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, open)
            views.setOnClickPendingIntent(R.id.widget_empty, open)
            views.setPendingIntentTemplate(R.id.widget_list, open)

            mgr.updateAppWidget(id, views)
        }
    }
}

class DeadlineWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(private val ctx: Context) : RemoteViewsFactory {
        private var items = JSONArray()

        override fun onCreate() {}
        override fun onDataSetChanged() { items = WidgetStore.tasks(ctx) }
        override fun onDestroy() {}
        override fun getCount() = items.length()
        override fun getViewAt(i: Int): RemoteViews {
            val o = items.getJSONObject(i)
            val rv = RemoteViews(ctx.packageName, R.layout.widget_item)
            rv.setTextViewText(R.id.item_title, o.optString("title"))
            if (o.isNull("due")) {
                val pri = o.optString("pri")
                rv.setTextViewText(
                    R.id.item_due,
                    if (pri.isEmpty()) "No deadline" else "No deadline · " + pri.replaceFirstChar { it.uppercase() } + " priority"
                )
                rv.setTextColor(R.id.item_due, 0xFFC6C5D0.toInt())
            } else {
                val left = o.getLong("due") - System.currentTimeMillis()
                rv.setTextViewText(R.id.item_due, countdown(left))
                val colour = when {
                    left < 0 -> 0xFFFFB4AB.toInt()
                    left < 24L * 3600 * 1000 -> 0xFFFFB95C.toInt()
                    else -> 0xFF7ADB9B.toInt()
                }
                rv.setTextColor(R.id.item_due, colour)
            }
            rv.setOnClickFillInIntent(R.id.item_root, Intent())
            return rv
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(i: Int) = i.toLong()
        override fun hasStableIds() = true

        private fun countdown(ms: Long): String {
            val late = ms < 0
            var m = Math.abs(ms) / 60000
            val d = m / 1440; m -= d * 1440
            val h = m / 60; m -= h * 60
            val t = if (d > 0) "${d}d ${h}h" else if (h > 0) "${h}h ${m}m" else "${m}m"
            return if (late) "$t overdue" else "$t left"
        }
    }
}
