package com.alpha10.ticktock.logic

import android.content.Context
import com.alpha10.ticktock.audio.TickSoundEngine

object HomeVisibilityTracker {

    @Volatile
    var isServiceConnected: Boolean = false
        private set

    @Volatile
    var isHomeWidgetVisible: Boolean = false
        private set

    fun updateServiceState(context: Context, connected: Boolean) {
        isServiceConnected = connected
        if (!connected) {
            isHomeWidgetVisible = false
        }
        evaluateAndApply(context)
    }

    fun updateVisibility(context: Context, visible: Boolean) {
        isHomeWidgetVisible = visible
        evaluateAndApply(context)
    }

    fun evaluateAndApply(context: Context) {
        val appContext = context.applicationContext
        if (TickConditionsEvaluator.canPlayTickSound(appContext)) {
            TickSoundEngine.start(appContext)
        } else {
            TickSoundEngine.stop()
        }
    }
}
