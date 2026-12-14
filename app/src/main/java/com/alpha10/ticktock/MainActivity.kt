package com.alpha10.ticktock

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.alpha10.ticktock.data.TickTockPrefs
import com.alpha10.ticktock.logic.HomeVisibilityTracker
import com.alpha10.ticktock.service.TickTockHomeVisibilityService
import com.alpha10.ticktock.ui.AnalogClockView
import com.alpha10.ticktock.widget.TickTockWidgetProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class MainActivity : AppCompatActivity() {

    private lateinit var analogClockView: AnalogClockView
    private lateinit var tvDigitalTime: TextView
    private lateinit var tvDateTimezone: TextView
    private lateinit var ivSpeakerIcon: ImageView
    private lateinit var tvSpeakerStatus: TextView
    private lateinit var tvSpeakerHint: TextView
    private lateinit var switchSpeaker: MaterialSwitch
    private lateinit var tvVisibilityStatus: TextView
    private lateinit var btnVisibilitySettings: MaterialButton
    private lateinit var tvWidgetCount: TextView
    private lateinit var btnAddWidget: MaterialButton

    private val timeFormat = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault())

    private var suppressSwitchCallback = false
    private var timeReceiverRegistered = false

    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            analogClockView.refreshNow()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        analogClockView = findViewById(R.id.analog_clock_view)
        tvDigitalTime = findViewById(R.id.tv_digital_time)
        tvDateTimezone = findViewById(R.id.tv_date_timezone)
        ivSpeakerIcon = findViewById(R.id.iv_app_speaker_icon)
        tvSpeakerStatus = findViewById(R.id.tv_speaker_status)
        tvSpeakerHint = findViewById(R.id.tv_speaker_hint)
        switchSpeaker = findViewById(R.id.switch_speaker)
        tvVisibilityStatus = findViewById(R.id.tv_visibility_status)
        btnVisibilitySettings = findViewById(R.id.btn_visibility_settings)
        tvWidgetCount = findViewById(R.id.tv_widget_count)
        btnAddWidget = findViewById(R.id.btn_add_widget)

        analogClockView.onSecondTickListener = { calendar ->
            updateDigitalReadout(calendar)
        }

        switchSpeaker.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchCallback) return@setOnCheckedChangeListener
            TickTockPrefs.setSpeakerEnabled(this, isChecked)
            TickTockWidgetProvider.refreshAllWidgets(this)
            HomeVisibilityTracker.evaluateAndApply(this)
            updateSpeakerUi(isChecked)
        }

        btnVisibilitySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnAddWidget.setOnClickListener {
            requestPinTickTockWidget()
        }
    }

    override fun onStart() {
        super.onStart()
        registerTimeChangeReceiver()
    }

    override fun onResume() {
        super.onResume()
        analogClockView.refreshNow()
        updateSpeakerUi(TickTockPrefs.isSpeakerEnabled(this))
        updateVisibilityStatusUi()
        updateWidgetCountUi()
    }

    override fun onStop() {
        unregisterTimeChangeReceiver()
        super.onStop()
    }

    private fun updateDigitalReadout(calendar: Calendar) {
        val tz = TimeZone.getDefault()
        timeFormat.timeZone = tz
        dateFormat.timeZone = tz
        tvDigitalTime.text = timeFormat.format(calendar.time)
        tvDateTimezone.text = "${dateFormat.format(calendar.time)} • ${tz.id}"
    }

    private fun updateSpeakerUi(enabled: Boolean) {
        suppressSwitchCallback = true
        switchSpeaker.isChecked = enabled
        suppressSwitchCallback = false

        ivSpeakerIcon.setImageResource(if (enabled) R.drawable.ic_speaker_on else R.drawable.ic_speaker_off)
        ivSpeakerIcon.setBackgroundResource(
            if (enabled) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
        )
        tvSpeakerStatus.setText(if (enabled) R.string.speaker_on_label else R.string.speaker_off_label)
        tvSpeakerHint.setText(if (enabled) R.string.speaker_on_hint else R.string.speaker_off_hint)
    }

    private fun updateVisibilityStatusUi() {
        val active = HomeVisibilityTracker.isServiceConnected ||
            TickTockHomeVisibilityService.isEnabledInSettings(this)
        if (active) {
            tvVisibilityStatus.setText(R.string.visibility_active)
            tvVisibilityStatus.setTextColor(ContextCompat.getColor(this, R.color.status_active))
            btnVisibilitySettings.setText(R.string.visibility_button_manage)
        } else {
            tvVisibilityStatus.setText(R.string.visibility_inactive)
            tvVisibilityStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            btnVisibilitySettings.setText(R.string.visibility_button_enable)
        }
    }

    private fun updateWidgetCountUi() {
        val count = TickTockWidgetProvider.getWidgetIds(this).size
        tvWidgetCount.text = if (count == 0) {
            getString(R.string.widget_count_none)
        } else {
            getString(R.string.widget_count_active, count)
        }
    }

    private fun requestPinTickTockWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, TickTockWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                val callbackIntent = Intent(this, TickTockWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                }
                val successCallback = PendingIntent.getBroadcast(
                    this,
                    2001,
                    callbackIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                appWidgetManager.requestPinAppWidget(provider, null, successCallback)
                return
            }
        }
        Toast.makeText(this, R.string.add_widget_manual_hint, Toast.LENGTH_LONG).show()
    }

    private fun registerTimeChangeReceiver() {
        if (timeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(timeChangeReceiver, filter)
        }
        timeReceiverRegistered = true
    }

    private fun unregisterTimeChangeReceiver() {
        if (!timeReceiverRegistered) return
        try {
            unregisterReceiver(timeChangeReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            timeReceiverRegistered = false
        }
    }
}
