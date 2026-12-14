package com.alpha10.ticktock.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.alpha10.ticktock.R
import com.alpha10.ticktock.logic.TickConditionsEvaluator
import com.alpha10.ticktock.widget.TickTockWidgetProvider
import com.alpha10.ticktock.widget.WidgetSecondHandRenderer

object TickSoundEngine {

    private const val LOUDNESS_GAIN_MB = 900
    private const val TRACK_DURATION_MS = 60_000L

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isRunning = false

    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val guardRunnable = object : Runnable {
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

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                val ids = TickTockWidgetProvider.getWidgetIds(ctx)
                WidgetSecondHandRenderer.updateSecondHandOverlayIfLegacy(ctx, ids)
            }

            scheduleNextSecondCheck()
        }
    }

    @Synchronized
    fun start(context: Context) {
        val ctx = context.applicationContext
        if (!TickConditionsEvaluator.canPlayTickSound(ctx)) {
            stop()
            return
        }

        if (isRunning && mediaPlayer != null) {
            return
        }

        stop()
        appContext = ctx

        if (startMediaPlayer(ctx)) {
            isRunning = true
            scheduleNextSecondCheck()
        } else {
            stop()
        }
    }

    @Synchronized
    fun stop() {
        isRunning = false
        mainHandler.removeCallbacks(guardRunnable)
        releaseAudioResources()
        appContext = null
    }

    private fun startMediaPlayer(context: Context): Boolean {
        val player = MediaPlayer()
        return try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            player.setAudioAttributes(attributes)

            context.resources.openRawResourceFd(R.raw.tick_clean_synced).use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }

            player.isLooping = true
            player.setVolume(1.0f, 1.0f)
            player.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            player.prepare()

            val offsetMs = (System.currentTimeMillis() % TRACK_DURATION_MS).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                player.seekTo(offsetMs.toLong(), MediaPlayer.SEEK_CLOSEST)
            } else {
                player.seekTo(offsetMs)
            }

            attachLoudnessEnhancer(player.audioSessionId)
            player.start()
            mediaPlayer = player
            true
        } catch (_: Exception) {
            try {
                player.release()
            } catch (_: Exception) {
            }
            false
        }
    }

    private fun attachLoudnessEnhancer(audioSessionId: Int) {
        try {
            val enhancer = LoudnessEnhancer(audioSessionId)
            enhancer.setTargetGain(LOUDNESS_GAIN_MB)
            enhancer.enabled = true
            loudnessEnhancer = enhancer
        } catch (_: Exception) {
            loudnessEnhancer = null
        }
    }

    private fun scheduleNextSecondCheck() {
        mainHandler.removeCallbacks(guardRunnable)
        if (!isRunning) return
        val nowMillis = System.currentTimeMillis()
        val delayMillis = 1000L - (nowMillis % 1000L)
        mainHandler.postAtTime(guardRunnable, SystemClock.uptimeMillis() + delayMillis)
    }

    @Synchronized
    private fun releaseAudioResources() {
        try {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        } finally {
            loudnessEnhancer = null
        }

        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            try {
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: IllegalStateException) {
            }
            try {
                player.release()
            } catch (_: Exception) {
            }
        }
    }
}
