package com.alpha10.assaah.logic

import android.content.Context
import com.alpha10.assaah.audio.TickSoundEngine
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.DhikrPlaybackScope
import com.alpha10.assaah.service.DhikrPlaybackService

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

        if (AsSaahPrefs.getDhikrPlaybackScope(appContext) == DhikrPlaybackScope.HOME_WIDGET_ONLY &&
            AsSaahPrefs.isDhikrArmed(appContext)
        ) {
            if (TickConditionsEvaluator.canPlayHomeScopedDhikr(appContext)) {
                DhikrPlaybackService.resumeOrStartForHome(appContext)
            } else {
                DhikrPlaybackService.pauseForHomeHide(appContext)
            }
        }
    }
}
