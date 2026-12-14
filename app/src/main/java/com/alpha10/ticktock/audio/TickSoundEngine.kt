package com.alpha10.ticktock.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.alpha10.ticktock.R
import com.alpha10.ticktock.logic.TickConditionsEvaluator
import com.alpha10.ticktock.widget.TickTockWidgetProvider
import com.alpha10.ticktock.widget.WidgetSecondHandRenderer

object TickSoundEngine {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isRunning = false

    private var appContext: Context? = null
    private var soundPool: SoundPool? = null
    private var tickSoundId: Int = 0
    private var isSoundLoaded = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            val ctx = appContext
            if (!isRunning || ctx == null) {
                stop()
                return
            }

            if (!TickConditionsEvaluator.canPlayTickSound(ctx)) {
                stop()
                return
            }

            playSingleTick()

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                val ids = TickTockWidgetProvider.getWidgetIds(ctx)
                WidgetSecondHandRenderer.updateSecondHandOverlayIfLegacy(ctx, ids)
            }

            scheduleNextSecond()
        }
    }

    @Synchronized
    fun start(context: Context) {
        val ctx = context.applicationContext
        if (!TickConditionsEvaluator.canPlayTickSound(ctx)) {
            stop()
            return
        }

        if (isRunning) {
            return
        }

        appContext = ctx
        ensureSoundPoolLoaded(ctx)
        isRunning = true
        scheduleNextSecond()
    }

    @Synchronized
    fun stop() {
        isRunning = false
        mainHandler.removeCallbacks(tickRunnable)
        releaseSoundPool()
        appContext = null
    }

    private fun ensureSoundPoolLoaded(context: Context) {
        if (soundPool != null) return

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(attributes)
            .build()

        isSoundLoaded = false
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == tickSoundId) {
                isSoundLoaded = true
            }
        }

        tickSoundId = pool.load(context, R.raw.clock_tick, 1)
        soundPool = pool
    }

    private fun playSingleTick() {
        val pool = soundPool ?: return
        if (!isSoundLoaded || tickSoundId == 0) return
        pool.play(tickSoundId, 0.7f, 0.7f, 1, 0, 1.0f)
    }

    private fun scheduleNextSecond() {
        mainHandler.removeCallbacks(tickRunnable)
        if (!isRunning) return
        val nowMillis = System.currentTimeMillis()
        val delayMillis = 1000L - (nowMillis % 1000L)
        mainHandler.postAtTime(tickRunnable, SystemClock.uptimeMillis() + delayMillis)
    }

    @Synchronized
    private fun releaseSoundPool() {
        isSoundLoaded = false
        tickSoundId = 0
        try {
            soundPool?.release()
        } catch (_: Exception) {
        } finally {
            soundPool = null
        }
    }
}
