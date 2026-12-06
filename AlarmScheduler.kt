package com.emmy.dayplanner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject

// Keeps the list of upcoming alarms and hands each one to Android's AlarmManager
object AlarmScheduler {

    private const val PREFS = "alarms"
    private const val KEY = "list"

    // The page sends a JSON list: [{id, at (epoch millis), title, body}, ...]
    fun replaceAll(ctx: Context, json: String) {
        cancelAll(ctx)
        val now = System.currentTimeMillis()
        val keep = JSONArray()
        val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getLong("at") > now) {
                keep.put(o)
                schedule(ctx, o)
            }
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, keep.toString()).apply()
    }

    // After a phone restart, put every saved alarm back
    fun restore(ctx: Context) {
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val now = System.currentTimeMillis()
        val arr = JSONArray(saved)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getLong("at") > now) schedule(ctx, o)
        }
    }

    private fun pending(ctx: Context, o: JSONObject): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .putExtra("title", o.optString("title"))
            .putExtra("body", o.optString("body"))
            .putExtra("id", o.optString("id"))
            .putExtra("mode", o.optString("mode", "alarm"))
        return PendingIntent.getBroadcast(
            ctx, o.getString("id").hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun schedule(ctx: Context, o: JSONObject) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx, o)
        val at = o.getLong("at")
        try {
            if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, pi), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelAll(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(saved)
        for (i in 0 until arr.length()) am.cancel(pending(ctx, arr.getJSONObject(i)))
    }
}
