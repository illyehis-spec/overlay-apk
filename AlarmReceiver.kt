package com.emmy.dayplanner

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat

// Runs at the alarm time, even if the app is closed: sound, vibration, full-screen alert
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Day Planner"
        val body = intent.getStringExtra("body") ?: ""
        val id = intent.getStringExtra("id") ?: "x"
        val mode = intent.getStringExtra("mode") ?: "alarm"   // alarm, beep or both

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Two separate channels so the alarm and the beep are truly independent.
        // "alarm" uses the loud alarm tone + vibration; "beep" uses a short notification tone.
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val beepSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val alarmChannel = NotificationChannel(
            "planner_alarms", "Planner alarms", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Loud alarms for your planned tasks"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 500)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        val beepChannel = NotificationChannel(
            "planner_beeps", "Planner beeps", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Short beeps for your planned tasks"
            enableVibration(false)
            setSound(
                beepSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        nm.createNotificationChannel(alarmChannel)
        nm.createNotificationChannel(beepChannel)

        val open = PendingIntent.getActivity(
            ctx, id.hashCode(),
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("alarmTitle", title)
                .putExtra("alarmBody", body),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // "both" posts one notification on each channel so each sound plays on its own.
        // Each notification gets its own id, so none replaces another.
        if (mode == "alarm" || mode == "both") {
            nm.notify(id.hashCode(), build(ctx, "planner_alarms", title, body, open, true))
        }
        if (mode == "beep" || mode == "both") {
            nm.notify(("beep-" + id).hashCode(), build(ctx, "planner_beeps", title, body, open, false))
        }
    }

    private fun build(
        ctx: Context, channel: String, title: String, body: String,
        open: PendingIntent, loud: Boolean
    ): android.app.Notification {
        val b = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(open)
        if (loud) {
            b.setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(open, true)
        } else {
            b.setPriority(NotificationCompat.PRIORITY_HIGH)
        }
        return b.build()
    }
}
