package com.alpha10.ticktock

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.alpha10.ticktock.data.TickTockPrefs
import com.alpha10.ticktock.logic.HomeVisibilityTracker
import com.alpha10.ticktock.service.TickTockHomeVisibilityService
import com.alpha10.ticktock.theme.ClockTheme
import com.alpha10.ticktock.ui.AnalogClockView
import com.alpha10.ticktock.ui.ThemePreviewView
import com.alpha10.ticktock.widget.TickTockWidgetProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var analogClockView: AnalogClockView
    private lateinit var tvDigitalTime: TextView
    private lateinit var tvDateTimezone: TextView
    private lateinit var containerThemeItems: LinearLayout
    private lateinit var btnSelectHour: MaterialButton
    private lateinit var btnSelectMinute: MaterialButton
    private lateinit var btnSelectSecond: MaterialButton
    private lateinit var containerColorSwatches: LinearLayout
    private lateinit var tvHandThickness: TextView
    private lateinit var seekHandThickness: SeekBar
    private lateinit var btnResetHands: MaterialButton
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
    private var suppressSeekCallback = false
    private var timeReceiverRegistered = false
    private var selectedHandIndex = 0

    private val themeCards = mutableMapOf<ClockTheme, MaterialCardView>()
    private val swatchViews = mutableListOf<Pair<Int, View>>()

    private val curatedHandColors = intArrayOf(
        Color.parseColor("#D99A00"), // Royal Gold
        Color.parseColor("#075B35"), // Deep Islamic Green
        Color.parseColor("#173B72"), // Royal Navy Blue
        Color.parseColor("#FFFFFF"), // Pure White
        Color.parseColor("#FF8A00"), // Bright Orange
        Color.parseColor("#2F80ED"), // Vivid Blue
        Color.parseColor("#DC2626"), // Crimson Red
        Color.parseColor("#00E676"), // Bright Emerald
        Color.parseColor("#00E5FF"), // Electric Cyan
        Color.parseColor("#FACC15"), // Bright Yellow
        Color.parseColor("#FB7185"), // Rose
        Color.parseColor("#C084FC"), // Violet
        Color.parseColor("#0F172A")  // Deep Slate
    )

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
        containerThemeItems = findViewById(R.id.container_theme_items)
        btnSelectHour = findViewById(R.id.btn_select_hour)
        btnSelectMinute = findViewById(R.id.btn_select_minute)
        btnSelectSecond = findViewById(R.id.btn_select_second)
        containerColorSwatches = findViewById(R.id.container_color_swatches)
        tvHandThickness = findViewById(R.id.tv_hand_thickness)
        seekHandThickness = findViewById(R.id.seek_hand_thickness)
        btnResetHands = findViewById(R.id.btn_reset_hands)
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

        setupThemeCarousel()
        setupHandCustomizer()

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
        refreshThemeSelectionUi()
        refreshHandCustomizerUi()
        updateSpeakerUi(TickTockPrefs.isSpeakerEnabled(this))
        updateVisibilityStatusUi()
        updateWidgetCountUi()
    }

    override fun onStop() {
        unregisterTimeChangeReceiver()
        super.onStop()
    }

    private fun setupThemeCarousel() {
        containerThemeItems.removeAllViews()
        themeCards.clear()
        val inflater = LayoutInflater.from(this)

        for (theme in ClockTheme.entries) {
            val itemView = inflater.inflate(R.layout.item_clock_theme, containerThemeItems, false)
            val card = itemView.findViewById<MaterialCardView>(R.id.card_theme_item)
            val preview = itemView.findViewById<ThemePreviewView>(R.id.theme_preview_view)
            val nameTv = itemView.findViewById<TextView>(R.id.tv_theme_name)
            val badgeTv = itemView.findViewById<TextView>(R.id.tv_theme_badge)

            preview.setTheme(theme)
            nameTv.text = theme.displayName
            badgeTv.text = theme.styleBadge

            card.setOnClickListener {
                TickTockPrefs.setTheme(this, theme)
                applyAndSyncClockCustomization()
                refreshThemeSelectionUi()
                refreshHandCustomizerUi()
            }

            themeCards[theme] = card
            containerThemeItems.addView(itemView)
        }
        refreshThemeSelectionUi()
    }

    private fun refreshThemeSelectionUi() {
        val activeTheme = TickTockPrefs.getCustomization(this).theme
        val activeStroke = ContextCompat.getColor(this, R.color.gold_accent)
        val normalStroke = ContextCompat.getColor(this, R.color.emerald_card_stroke)
        val dp = resources.displayMetrics.density

        for ((theme, card) in themeCards) {
            val selected = theme == activeTheme
            card.strokeColor = if (selected) activeStroke else normalStroke
            card.strokeWidth = ((if (selected) 2.5f else 1.5f) * dp).roundToInt()
        }
    }

    private fun setupHandCustomizer() {
        btnSelectHour.setOnClickListener { selectHandTab(0) }
        btnSelectMinute.setOnClickListener { selectHandTab(1) }
        btnSelectSecond.setOnClickListener { selectHandTab(2) }

        buildColorSwatches()

        seekHandThickness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || suppressSeekCallback) return
                val (minWidth, _) = getThicknessRange(selectedHandIndex)
                val newWidth = (minWidth + progress).toFloat()
                TickTockPrefs.setHandWidth(this@MainActivity, selectedHandIndex, newWidth)
                tvHandThickness.text = getString(R.string.hand_thickness_label, newWidth.roundToInt())
                analogClockView.applyCustomization(TickTockPrefs.getCustomization(this@MainActivity))
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                TickTockWidgetProvider.refreshAllWidgets(this@MainActivity)
            }
        })

        btnResetHands.setOnClickListener {
            TickTockPrefs.resetHandsToThemeDefaults(this)
            applyAndSyncClockCustomization()
            refreshHandCustomizerUi()
        }

        refreshHandCustomizerUi()
    }

    private fun buildColorSwatches() {
        containerColorSwatches.removeAllViews()
        swatchViews.clear()
        val dp = resources.displayMetrics.density
        val sizePx = (34 * dp).roundToInt()
        val marginPx = (8 * dp).roundToInt()

        for (color in curatedHandColors) {
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    marginEnd = marginPx
                }
                setOnClickListener {
                    TickTockPrefs.setHandColor(this@MainActivity, selectedHandIndex, color)
                    applyAndSyncClockCustomization()
                    refreshHandCustomizerUi()
                }
            }
            swatchViews.add(color to swatch)
            containerColorSwatches.addView(swatch)
        }

        val customBtn = MaterialButton(
            this,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = getString(R.string.custom_color_button)
            textSize = 11f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.gold_bright))
            strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.gold_accent))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                (36 * dp).roundToInt()
            )
            insetTop = 0
            insetBottom = 0
            setOnClickListener { showCustomColorPickerDialog() }
        }
        containerColorSwatches.addView(customBtn)
    }

    private fun selectHandTab(index: Int) {
        selectedHandIndex = index
        refreshHandCustomizerUi()
    }

    private fun refreshHandCustomizerUi() {
        val customization = TickTockPrefs.getCustomization(this)
        val gold = ContextCompat.getColor(this, R.color.gold_accent)
        val deepEmerald = ContextCompat.getColor(this, R.color.emerald_deep)
        val secondary = ContextCompat.getColor(this, R.color.text_secondary)
        val stroke = ContextCompat.getColor(this, R.color.emerald_card_stroke)

        val tabs = listOf(btnSelectHour, btnSelectMinute, btnSelectSecond)
        tabs.forEachIndexed { idx, btn ->
            val active = idx == selectedHandIndex
            btn.backgroundTintList = ColorStateList.valueOf(if (active) gold else Color.TRANSPARENT)
            btn.setTextColor(if (active) deepEmerald else secondary)
            btn.strokeColor = ColorStateList.valueOf(if (active) gold else stroke)
        }

        val activeColor = when (selectedHandIndex) {
            0 -> customization.effectiveHourColor
            1 -> customization.effectiveMinuteColor
            else -> customization.effectiveSecondColor
        }
        val dp = resources.displayMetrics.density
        for ((swatchColor, view) in swatchViews) {
            val isSelected = swatchColor == activeColor
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(swatchColor)
                setStroke(
                    ((if (isSelected) 3f else 1.2f) * dp).roundToInt(),
                    if (isSelected) gold else Color.parseColor("#64748B")
                )
            }
        }

        val activeWidth = when (selectedHandIndex) {
            0 -> customization.effectiveHourWidth
            1 -> customization.effectiveMinuteWidth
            else -> customization.effectiveSecondWidth
        }.roundToInt()

        val (minW, maxW) = getThicknessRange(selectedHandIndex)
        val clamped = activeWidth.coerceIn(minW, maxW)

        suppressSeekCallback = true
        seekHandThickness.max = maxW - minW
        seekHandThickness.progress = clamped - minW
        suppressSeekCallback = false

        tvHandThickness.text = getString(R.string.hand_thickness_label, clamped)
    }

    private fun getThicknessRange(handIndex: Int): Pair<Int, Int> {
        return when (handIndex) {
            0 -> 8 to 38
            1 -> 5 to 28
            else -> 2 to 14
        }
    }

    private fun showCustomColorPickerDialog() {
        val customization = TickTockPrefs.getCustomization(this)
        val initialColor = when (selectedHandIndex) {
            0 -> customization.effectiveHourColor
            1 -> customization.effectiveMinuteColor
            else -> customization.effectiveSecondColor
        }

        var r = Color.red(initialColor)
        var g = Color.green(initialColor)
        var b = Color.blue(initialColor)

        val dp = resources.displayMetrics.density
        val pad = (16 * dp).roundToInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad / 2)
        }

        val preview = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (44 * dp).roundToInt()
            ).apply { bottomMargin = (12 * dp).roundToInt() }
        }
        val hexLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
        }

        fun updatePreview() {
            val c = Color.rgb(r, g, b)
            preview.background = GradientDrawable().apply {
                cornerRadius = 10 * dp
                setColor(c)
                setStroke((1 * dp).roundToInt(), Color.GRAY)
            }
            hexLabel.text = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        }

        fun addChannelSlider(label: String, initial: Int, onChange: (Int) -> Unit) {
            val tv = TextView(this).apply {
                text = "$label: $initial"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
            }
            val bar = SeekBar(this).apply {
                max = 255
                progress = initial
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        tv.text = "$label: $p"
                        onChange(p)
                        updatePreview()
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) = Unit
                    override fun onStopTrackingTouch(s: SeekBar?) = Unit
                })
            }
            container.addView(tv)
            container.addView(bar)
        }

        container.addView(preview)
        container.addView(hexLabel)
        addChannelSlider("Red", r) { r = it }
        addChannelSlider("Green", g) { g = it }
        addChannelSlider("Blue", b) { b = it }
        updatePreview()

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.custom_color_dialog_title)
            .setView(container)
            .setPositiveButton(R.string.apply_label) { _, _ ->
                TickTockPrefs.setHandColor(this, selectedHandIndex, Color.rgb(r, g, b))
                applyAndSyncClockCustomization()
                refreshHandCustomizerUi()
            }
            .setNegativeButton(R.string.cancel_label, null)
            .show()
    }

    private fun applyAndSyncClockCustomization() {
        val updated = TickTockPrefs.getCustomization(this)
        analogClockView.applyCustomization(updated)
        TickTockWidgetProvider.refreshAllWidgets(this)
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
