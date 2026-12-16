package com.alpha10.assaah.logic

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.alpha10.assaah.audio.TickSoundEngine
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.DhikrPlaybackScope
import com.alpha10.assaah.service.DhikrPlaybackService

object HomeVisibilityTracker {

    const val HOME_SETTLE_DELAY_MS = 2000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingSettleRunnable: Runnable? = null

    @Volatile
    var isServiceConnected: Boolean = false
        private set

    @Volatile
    var isHomeWidgetVisible: Boolean = false
        private set

    @Volatile
    var isHomeSettled: Boolean = false
        private set

    @Synchronized
    fun updateServiceState(context: Context, connected: Boolean) {
        val appContext = context.applicationContext
        isServiceConnected = connected
        if (!connected) {
            cancelPendingSettle()
            isHomeWidgetVisible = false
            isHomeSettled = false
        }
        evaluateAndApply(appContext)
    }

    @Synchronized
    fun updateVisibility(context: Context, visible: Boolean) {
        val appContext = context.applicationContext
        if (!visible) {
            // Leaving Home Screen or locking device must cancel pending settle & pause immediately.
            cancelPendingSettle()
            val changed = isHomeWidgetVisible || isHomeSettled
            isHomeWidgetVisible = false
            isHomeSettled = false
            if (changed) {
                applyAudioState(appContext)
            } else {
                TickSoundEngine.stop()
            }
            return
        }

        if (isHomeWidgetVisible && isHomeSettled) {
            // Already settled on Home Screen; keep playing smoothly.
            applyAudioState(appContext)
            return
        }

        if (isHomeWidgetVisible && pendingSettleRunnable != null) {
            // Countdown is already running; ignore launcher redraw bursts.
            return
        }

        // First arrival (false -> true): require user to stay settled before triggering audio.
        isHomeWidgetVisible = true
        isHomeSettled = false
        scheduleSettledTrigger(appContext)
    }

    @Synchronized
    fun evaluateAndApply(context: Context) {
        val appContext = context.applicationContext
        if (!isHomeWidgetVisible || !isServiceConnected) {
            cancelPendingSettle()
            isHomeSettled = false
        }
        applyAudioState(appContext)
    }

    private fun scheduleSettledTrigger(appContext: Context) {
        cancelPendingSettle()
        val runnable = Runnable {
            synchronized(this@HomeVisibilityTracker) {
                pendingSettleRunnable = null
                if (!isServiceConnected || !isHomeWidgetVisible) {
                    isHomeSettled = false
                    return@Runnable
                }
                if (!TickConditionsEvaluator.isScreenInteractive(appContext) ||
                    !TickConditionsEvaluator.isDeviceUnlocked(appContext) ||
                    !TickConditionsEvaluator.hasActiveWidgets(appContext)
                ) {
                    isHomeWidgetVisible = false
                    isHomeSettled = false
                    applyAudioState(appContext)
                    return@Runnable
                }
                isHomeSettled = true
                applyAudioState(appContext)
            }
        }
        pendingSettleRunnable = runnable
        mainHandler.postDelayed(runnable, HOME_SETTLE_DELAY_MS)
    }

    private fun cancelPendingSettle() {
        pendingSettleRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSettleRunnable = null
    }

    private fun applyAudioState(appContext: Context) {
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
