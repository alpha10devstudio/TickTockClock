package com.alpha10.assaah.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.alpha10.assaah.MainActivity
import com.alpha10.assaah.R
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.DhikrCatalogRepository
import com.alpha10.assaah.data.DhikrPreset
import com.alpha10.assaah.data.PlaybackTrackStep
import com.alpha10.assaah.widget.AsSaahWidgetProvider

class DhikrPlaybackService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var currentPreset: DhikrPreset? = null
    private var trackQueue: List<PlaybackTrackStep> = emptyList()
    private var trackIndex: Int = 0
    private var activeSession: Boolean = false
    private var paused: Boolean = false

    private val nextTrackRunnable = Runnable {
        if (!activeSession || paused || trackQueue.isEmpty()) return@Runnable
        trackIndex = (trackIndex + 1) % trackQueue.size
        playCurrentTrack()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndService()
                return START_NOT_STICKY
            }

            ACTION_PAUSE -> {
                pausePlayback()
                return START_NOT_STICKY
            }

            ACTION_RESUME -> {
                if (activeSession && trackQueue.isNotEmpty()) {
                    resumePlayback()
                } else {
                    startPresetPlayback(AsSaahPrefs.getSelectedPresetId(this))
                }
                return START_STICKY
            }

            ACTION_RELOAD_QUEUE -> {
                if (activeSession) {
                    val presetId = currentPreset?.id ?: AsSaahPrefs.getSelectedPresetId(this)
                    startPresetPlayback(presetId)
                }
                return START_STICKY
            }

            ACTION_PLAY, null -> {
                val presetId = intent?.getStringExtra(EXTRA_PRESET_ID)
                    ?: AsSaahPrefs.getSelectedPresetId(this)
                AsSaahPrefs.setSelectedPresetId(this, presetId)
                startPresetPlayback(presetId)
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        clearActivePlaybackState()
        super.onDestroy()
    }

    private fun startPresetPlayback(presetId: String) {
        handler.removeCallbacks(nextTrackRunnable)
        releasePlayer()

        val preset = DhikrCatalogRepository.getPresetById(this, presetId)
        val queue = DhikrCatalogRepository.buildPlaybackQueue(this, preset)
        if (queue.isEmpty()) {
            stopPlaybackAndService()
            return
        }

        currentPreset = preset
        trackQueue = queue
        trackIndex = 0
        activeSession = true
        paused = false

        isServiceActive = true
        isActivelyPlaying = true
        isPausedState = false
        activePresetId = preset.id
        currentStepTitle = queue.first().label

        promoteToForeground(buildNotification(preset, queue.first(), isPlayingNow = true))
        notifyStateChanged()
        playCurrentTrack()
    }

    private fun playCurrentTrack() {
        if (!activeSession || paused || trackQueue.isEmpty()) return
        val preset = currentPreset ?: return
        val step = trackQueue[trackIndex]

        currentStepTitle = step.label
        updateNotification(buildNotification(preset, step, isPlayingNow = true))
        notifyStateChanged()

        releasePlayer()
        val player = MediaPlayer()
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            player.setAudioAttributes(attrs)

            assets.openFd(step.audioAssetPath).use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }

            player.setOnCompletionListener {
                handler.removeCallbacks(nextTrackRunnable)
                releasePlayer()
                if (!activeSession || paused) return@setOnCompletionListener
                val gapMs = AsSaahPrefs.getDhikrGapMs(this@DhikrPlaybackService).toLong()
                if (gapMs <= 0L) {
                    handler.post(nextTrackRunnable)
                } else {
                    handler.postDelayed(nextTrackRunnable, gapMs)
                }
            }

            player.setOnErrorListener { _, _, _ ->
                releasePlayer()
                if (activeSession && !paused) {
                    handler.postDelayed(nextTrackRunnable, 600L)
                }
                true
            }

            player.prepare()
            player.start()
            mediaPlayer = player
        } catch (_: Exception) {
            try {
                player.release()
            } catch (_: Exception) {
            }
            if (activeSession && !paused) {
                handler.postDelayed(nextTrackRunnable, 800L)
            }
        }
    }

    private fun pausePlayback() {
        if (!activeSession || paused) return
        paused = true
        handler.removeCallbacks(nextTrackRunnable)
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: IllegalStateException) {
        }

        isServiceActive = true
        isActivelyPlaying = false
        isPausedState = true

        val preset = currentPreset
        val step = trackQueue.getOrNull(trackIndex)
        if (preset != null && step != null) {
            updateNotification(buildNotification(preset, step, isPlayingNow = false))
        }
        notifyStateChanged()
    }

    private fun resumePlayback() {
        if (!activeSession) return
        paused = false
        isServiceActive = true
        isActivelyPlaying = true
        isPausedState = false

        val preset = currentPreset
        val step = trackQueue.getOrNull(trackIndex)
        if (preset != null && step != null) {
            updateNotification(buildNotification(preset, step, isPlayingNow = true))
        }
        notifyStateChanged()

        val existing = mediaPlayer
        if (existing != null) {
            try {
                existing.start()
                return
            } catch (_: IllegalStateException) {
            }
        }
        playCurrentTrack()
    }

    private fun stopPlaybackAndService() {
        clearActivePlaybackState()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun clearActivePlaybackState() {
        activeSession = false
        paused = false
        handler.removeCallbacks(nextTrackRunnable)
        releasePlayer()

        isServiceActive = false
        isActivelyPlaying = false
        isPausedState = false
        activePresetId = null
        currentStepTitle = null

        notifyStateChanged()
    }

    private fun releasePlayer() {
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

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(notification: Notification) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        preset: DhikrPreset,
        step: PlaybackTrackStep,
        isPlayingNow: Boolean
    ): Notification {
        val openMainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            3001,
            openMainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = Intent(this, DhikrPlaybackService::class.java).apply {
            action = if (isPlayingNow) ACTION_PAUSE else ACTION_RESUME
        }
        val toggleActionPi = PendingIntent.getService(
            this,
            3002,
            toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DhikrPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            3003,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPlayingNow) {
            getString(R.string.dhikr_status_playing, preset.titleBn)
        } else {
            getString(R.string.dhikr_status_paused, preset.titleBn)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_speaker_on)
            .setContentTitle(title)
            .setContentText(step.label)
            .setContentIntent(contentPi)
            .setOngoing(isPlayingNow)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (isPlayingNow) R.drawable.ic_stop else R.drawable.ic_play,
                if (isPlayingNow) "Pause" else "Resume",
                toggleActionPi
            )
            .addAction(
                R.drawable.ic_close,
                getString(R.string.dhikr_stop),
                stopPi
            )
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun notifyStateChanged() {
        val stateIntent = Intent(ACTION_STATE_CHANGED).apply {
            setPackage(packageName)
        }
        sendBroadcast(stateIntent)
        AsSaahWidgetProvider.refreshAllWidgets(this)
    }

    companion object {
        const val CHANNEL_ID = "assaah_dhikr_playback"
        const val NOTIFICATION_ID = 4401

        const val ACTION_PLAY = "com.alpha10.assaah.service.ACTION_PLAY"
        const val ACTION_PAUSE = "com.alpha10.assaah.service.ACTION_PAUSE"
        const val ACTION_RESUME = "com.alpha10.assaah.service.ACTION_RESUME"
        const val ACTION_STOP = "com.alpha10.assaah.service.ACTION_STOP"
        const val ACTION_RELOAD_QUEUE = "com.alpha10.assaah.service.ACTION_RELOAD_QUEUE"
        const val ACTION_STATE_CHANGED = "com.alpha10.assaah.ACTION_PLAYBACK_STATE_CHANGED"

        const val EXTRA_PRESET_ID = "extra_preset_id"

        @Volatile
        var isServiceActive: Boolean = false
            private set

        @Volatile
        var isActivelyPlaying: Boolean = false
            private set

        @Volatile
        var isPausedState: Boolean = false
            private set

        @Volatile
        var activePresetId: String? = null
            private set

        @Volatile
        var currentStepTitle: String? = null
            private set

        fun startPreset(context: Context, presetId: String) {
            AsSaahPrefs.setSelectedPresetId(context, presetId)
            val intent = Intent(context, DhikrPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_PRESET_ID, presetId)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun toggleFromExternal(context: Context) {
            if (isActivelyPlaying || isServiceActive) {
                stopPlayback(context)
            } else {
                startPreset(context, AsSaahPrefs.getSelectedPresetId(context))
            }
        }

        fun reloadIfRunning(context: Context) {
            if (!isServiceActive) return
            val intent = Intent(context, DhikrPlaybackService::class.java).apply {
                action = ACTION_RELOAD_QUEUE
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stopPlayback(context: Context) {
            val intent = Intent(context, DhikrPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            context.applicationContext.startService(intent)
        }
    }
}
