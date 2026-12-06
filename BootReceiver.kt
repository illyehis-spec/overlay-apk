package com.emmy.dayplanner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// When the phone restarts, Android forgets alarms, so put them back
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) AlarmScheduler.restore(ctx)
    }
}
