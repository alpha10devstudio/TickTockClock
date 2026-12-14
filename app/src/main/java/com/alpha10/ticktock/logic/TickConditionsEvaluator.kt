package com.alpha10.ticktock.logic

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.alpha10.ticktock.data.TickTockPrefs
import com.alpha10.ticktock.widget.TickTockWidgetProvider

object TickConditionsEvaluator {

    fun hasActiveWidgets(context: Context): Boolean {
        return TickTockWidgetProvider.getWidgetIds(context).isNotEmpty()
    }

    fun isScreenInteractive(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isInteractive
    }

    fun isDeviceUnlocked(context: Context): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return !keyguardManager.isKeyguardLocked
    }

    fun canPlayTickSound(context: Context): Boolean {
        if (!TickTockPrefs.isSpeakerEnabled(context)) return false
        if (!hasActiveWidgets(context)) return false
        if (!isScreenInteractive(context)) return false
        if (!isDeviceUnlocked(context)) return false
        if (!HomeVisibilityTracker.isServiceConnected) return false
        if (!HomeVisibilityTracker.isHomeWidgetVisible) return false
        return true
    }
}
