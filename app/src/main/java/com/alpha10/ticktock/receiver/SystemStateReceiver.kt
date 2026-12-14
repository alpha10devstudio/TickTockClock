package com.alpha10.ticktock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alpha10.ticktock.logic.HomeVisibilityTracker
import com.alpha10.ticktock.widget.TickTockWidgetProvider

class SystemStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                TickTockWidgetProvider.refreshAllWidgets(context)
                HomeVisibilityTracker.evaluateAndApply(context)
            }
        }
    }
}
