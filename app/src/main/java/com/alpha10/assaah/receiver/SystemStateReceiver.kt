package com.alpha10.assaah.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alpha10.assaah.logic.HomeVisibilityTracker
import com.alpha10.assaah.widget.AsSaahWidgetProvider

class SystemStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                AsSaahWidgetProvider.refreshAllWidgets(context)
                HomeVisibilityTracker.evaluateAndApply(context)
            }
        }
    }
}
