package com.alpha10.assaah.logic

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.widget.AsSaahWidgetProvider

object TickConditionsEvaluator {

    fun hasActiveWidgets(context: Context): Boolean {
        return AsSaahWidgetProvider.getWidgetIds(context).isNotEmpty()
    }

    fun isScreenInteractive(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isInteractive
    }

    fun isDeviceUnlocked(context: Context): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return !keyguardManager.isKeyguardLocked
    }

    fun isHomeWidgetReady(context: Context): Boolean {
        if (!hasActiveWidgets(context)) return false
        if (!isScreenInteractive(context)) return false
        if (!isDeviceUnlocked(context)) return false
        if (!HomeVisibilityTracker.isServiceConnected) return false
        if (!HomeVisibilityTracker.isHomeWidgetVisible) return false
        if (!HomeVisibilityTracker.isHomeSettled) return false
        return true
    }

    fun canPlayTickSound(context: Context): Boolean {
        if (!AsSaahPrefs.isTickSoundEnabled(context)) return false
        if (AsSaahPrefs.getTickVolume(context) <= 0.01f) return false
        return isHomeWidgetReady(context)
    }

    fun canPlayHomeScopedDhikr(context: Context): Boolean {
        if (!AsSaahPrefs.isDhikrArmed(context)) return false
        return isHomeWidgetReady(context)
    }
}
