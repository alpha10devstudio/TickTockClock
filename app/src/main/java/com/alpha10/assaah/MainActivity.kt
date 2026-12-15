package com.alpha10.assaah

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.alpha10.assaah.audio.TickSoundEngine
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.DhikrCatalogRepository
import com.alpha10.assaah.data.DhikrPlaybackScope
import com.alpha10.assaah.data.DhikrPreset
import com.alpha10.assaah.data.PresetType
import com.alpha10.assaah.data.TasbihCounts
import com.alpha10.assaah.logic.HomeVisibilityTracker
import com.alpha10.assaah.service.AsSaahHomeVisibilityService
import com.alpha10.assaah.service.DhikrPlaybackService
import com.alpha10.assaah.theme.ClockTheme
import com.alpha10.assaah.ui.AnalogClockView
import com.alpha10.assaah.ui.ThemePreviewView
import com.alpha10.assaah.widget.AsSaahWidgetProvider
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

    // Dhikr & Tasbih views
    private lateinit var tvDhikrPlaybackStatus: TextView
    private lateinit var btnDhikrPlayStop: MaterialButton
    private lateinit var btnScopeHomeOnly: MaterialButton
    private lateinit var btnScopeAnywhere: MaterialButton
    private lateinit var tvDhikrScopeHint: TextView
    private lateinit var tvDhikrGap: TextView
    private lateinit var btnResetGap: MaterialButton
    private lateinit var seekDhikrGap: SeekBar
    private lateinit var switchTahlil100: MaterialSwitch
    private lateinit var containerMainPresets: LinearLayout
    private lateinit var btnEditBigMix: MaterialButton
    private lateinit var btnEditSmallMix: MaterialButton

    // Tick sound views
    private lateinit var ivSpeakerIcon: ImageView
    private lateinit var tvSpeakerStatus: TextView
    private lateinit var tvSpeakerHint: TextView
    private lateinit var switchSpeaker: MaterialSwitch
    private lateinit var tvTickVolume: TextView
    private lateinit var seekTickVolume: SeekBar

    // Clock theme & hands views
    private lateinit var containerThemeItems: LinearLayout
    private lateinit var btnSelectHour: MaterialButton
    private lateinit var btnSelectMinute: MaterialButton
    private lateinit var btnSelectSecond: MaterialButton
    private lateinit var containerColorSwatches: LinearLayout
    private lateinit var tvHandThickness: TextView
    private lateinit var seekHandThickness: SeekBar
    private lateinit var btnResetHands: MaterialButton

    // Visibility guard & widget views
    private lateinit var tvVisibilityStatus: TextView
    private lateinit var btnVisibilitySettings: MaterialButton
    private lateinit var tvWidgetCount: TextView
    private lateinit var btnAddWidget: MaterialButton

    private val timeFormat = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault())

    private var suppressSwitchCallback = false
    private var suppressSeekCallback = false
    private var receiversRegistered = false
    private var selectedHandIndex = 0
    private var pendingStartPresetId: String? = null

    private val themeCards = mutableMapOf<ClockTheme, MaterialCardView>()
    private val swatchViews = mutableListOf<Pair<Int, View>>()
    private val presetRowViews = mutableListOf<PresetRowBinding>()

    private data class PresetRowBinding(
        val preset: DhikrPreset,
        val card: MaterialCardView,
        val tvIndex: TextView,
        val tvSubtitle: TextView,
        val ivAction: ImageView
    )

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        val queuedId = pendingStartPresetId
        pendingStartPresetId = null
        if (queuedId != null) {
            DhikrPlaybackService.startPreset(this, queuedId)
            refreshDhikrSectionUi()
        }
    }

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

    private val stateUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                DhikrPlaybackService.ACTION_STATE_CHANGED -> refreshDhikrSectionUi()
                AsSaahWidgetProvider.ACTION_TICK_STATE_CHANGED -> refreshTickSoundUi()
                AsSaahWidgetProvider.ACTION_THEME_CHANGED -> {
                    analogClockView.applyCustomization(AsSaahPrefs.getCustomization(this@MainActivity))
                    refreshThemeSelectionUi()
                    refreshHandCustomizerUi()
                }
                else -> analogClockView.refreshNow()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()

        analogClockView.onSecondTickListener = { calendar ->
            updateDigitalReadout(calendar)
        }

        setupDhikrControls()
        setupTickSoundControls()
        setupThemeCarousel()
        setupHandCustomizer()

        btnVisibilitySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnAddWidget.setOnClickListener {
            requestPinAsSaahWidget()
        }
    }

    private fun bindViews() {
        analogClockView = findViewById(R.id.analog_clock_view)
        tvDigitalTime = findViewById(R.id.tv_digital_time)
        tvDateTimezone = findViewById(R.id.tv_date_timezone)

        tvDhikrPlaybackStatus = findViewById(R.id.tv_dhikr_playback_status)
        btnDhikrPlayStop = findViewById(R.id.btn_dhikr_play_stop)
        btnScopeHomeOnly = findViewById(R.id.btn_scope_home_only)
        btnScopeAnywhere = findViewById(R.id.btn_scope_anywhere)
        tvDhikrScopeHint = findViewById(R.id.tv_dhikr_scope_hint)
        tvDhikrGap = findViewById(R.id.tv_dhikr_gap)
        btnResetGap = findViewById(R.id.btn_reset_gap)
        seekDhikrGap = findViewById(R.id.seek_dhikr_gap)
        switchTahlil100 = findViewById(R.id.switch_tahlil_100)
        containerMainPresets = findViewById(R.id.container_main_presets)
        btnEditBigMix = findViewById(R.id.btn_edit_big_mix)
        btnEditSmallMix = findViewById(R.id.btn_edit_small_mix)

        ivSpeakerIcon = findViewById(R.id.iv_app_speaker_icon)
        tvSpeakerStatus = findViewById(R.id.tv_speaker_status)
        tvSpeakerHint = findViewById(R.id.tv_speaker_hint)
        switchSpeaker = findViewById(R.id.switch_speaker)
        tvTickVolume = findViewById(R.id.tv_tick_volume)
        seekTickVolume = findViewById(R.id.seek_tick_volume)

        containerThemeItems = findViewById(R.id.container_theme_items)
        btnSelectHour = findViewById(R.id.btn_select_hour)
        btnSelectMinute = findViewById(R.id.btn_select_minute)
        btnSelectSecond = findViewById(R.id.btn_select_second)
        containerColorSwatches = findViewById(R.id.container_color_swatches)
        tvHandThickness = findViewById(R.id.tv_hand_thickness)
        seekHandThickness = findViewById(R.id.seek_hand_thickness)
        btnResetHands = findViewById(R.id.btn_reset_hands)

        tvVisibilityStatus = findViewById(R.id.tv_visibility_status)
        btnVisibilitySettings = findViewById(R.id.btn_visibility_settings)
        tvWidgetCount = findViewById(R.id.tv_widget_count)
        btnAddWidget = findViewById(R.id.btn_add_widget)
    }

    override fun onStart() {
        super.onStart()
        registerStateReceivers()
    }

    override fun onResume() {
        super.onResume()
        analogClockView.refreshNow()
        refreshDhikrSectionUi()
        refreshTickSoundUi()
        refreshThemeSelectionUi()
        refreshHandCustomizerUi()
        updateVisibilityStatusUi()
        updateWidgetCountUi()
    }

    override fun onStop() {
        unregisterStateReceivers()
        super.onStop()
    }

    private fun setupDhikrControls() {
        populateMainPresetsList()

        btnDhikrPlayStop.setOnClickListener {
            val isHomeOnly = AsSaahPrefs.getDhikrPlaybackScope(this) == DhikrPlaybackScope.HOME_WIDGET_ONLY
            val isOn = DhikrPlaybackService.isActivelyPlaying ||
                DhikrPlaybackService.isServiceActive ||
                (isHomeOnly && AsSaahPrefs.isDhikrArmed(this))
            if (isOn) {
                DhikrPlaybackService.stopPlayback(this)
                refreshDhikrSectionUi()
            } else {
                startDhikrWithPermissionCheck(AsSaahPrefs.getSelectedPresetId(this))
            }
        }

        btnScopeHomeOnly.setOnClickListener {
            AsSaahPrefs.setDhikrPlaybackScope(this, DhikrPlaybackScope.HOME_WIDGET_ONLY)
            DhikrPlaybackService.onPlaybackScopeChanged(this)
            refreshDhikrSectionUi()
        }

        btnScopeAnywhere.setOnClickListener {
            AsSaahPrefs.setDhikrPlaybackScope(this, DhikrPlaybackScope.ANYWHERE_WITH_NOTIFICATION)
            DhikrPlaybackService.onPlaybackScopeChanged(this)
            refreshDhikrSectionUi()
        }

        seekDhikrGap.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || suppressSeekCallback) return
                val gapMs = progress * 100
                AsSaahPrefs.setDhikrGapMs(this@MainActivity, gapMs)
                tvDhikrGap.text = getString(R.string.dhikr_gap_label, gapMs / 1000f)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        btnResetGap.setOnClickListener {
            val defaultMs = AsSaahPrefs.resetDhikrGapMs(this)
            updateGapUi(defaultMs)
        }

        switchTahlil100.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchCallback) return@setOnCheckedChangeListener
            AsSaahPrefs.setTahlil100PatternEnabled(this, isChecked)
            if (DhikrPlaybackService.activePresetId == AsSaahPrefs.DEFAULT_PRESET_ID) {
                DhikrPlaybackService.reloadIfRunning(this)
            }
        }

        btnEditBigMix.setOnClickListener {
            showTasbihMixEditDialog("preset_15_big_tasbih_mix", getString(R.string.tasbih_big_title))
        }

        btnEditSmallMix.setOnClickListener {
            showTasbihMixEditDialog("preset_16_small_tasbih_mix", getString(R.string.tasbih_small_title))
        }
    }

    private fun populateMainPresetsList() {
        containerMainPresets.removeAllViews()
        presetRowViews.clear()
        val presets = DhikrCatalogRepository.getPresets(this)
        val inflater = LayoutInflater.from(this)

        for (preset in presets) {
            val row = inflater.inflate(R.layout.item_dhikr_preset, containerMainPresets, false)
            val card = row.findViewById<MaterialCardView>(R.id.card_preset_item)
            val tvIndex = row.findViewById<TextView>(R.id.tv_preset_index)
            val tvTitle = row.findViewById<TextView>(R.id.tv_preset_title)
            val tvSubtitle = row.findViewById<TextView>(R.id.tv_preset_subtitle)
            val ivAction = row.findViewById<ImageView>(R.id.iv_preset_action)

            tvIndex.text = preset.index.toString()
            tvTitle.text = preset.titleBn
            tvSubtitle.text = buildPresetSubtitle(preset)

            card.setOnClickListener {
                val isHomeOnly = AsSaahPrefs.getDhikrPlaybackScope(this) == DhikrPlaybackScope.HOME_WIDGET_ONLY
                val isPlayingThis = (DhikrPlaybackService.isActivelyPlaying &&
                    DhikrPlaybackService.activePresetId == preset.id) ||
                    (isHomeOnly && AsSaahPrefs.isDhikrArmed(this) && AsSaahPrefs.getSelectedPresetId(this) == preset.id)
                if (isPlayingThis) {
                    DhikrPlaybackService.stopPlayback(this)
                } else {
                    startDhikrWithPermissionCheck(preset.id)
                }
                refreshDhikrSectionUi()
            }

            presetRowViews.add(PresetRowBinding(preset, card, tvIndex, tvSubtitle, ivAction))
            containerMainPresets.addView(row)
        }
    }

    private fun buildPresetSubtitle(preset: DhikrPreset): String {
        return if (preset.type == PresetType.TASBIH_MIX) {
            val c = AsSaahPrefs.getTasbihMixCounts(this, preset.id)
            "${c.subhanallah} + ${c.alhamdulillah} + ${c.allahuAkbar}"
        } else {
            preset.subtitle
        }
    }

    private fun startDhikrWithPermissionCheck(presetId: String) {
        AsSaahPrefs.setSelectedPresetId(this, presetId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingStartPresetId = presetId
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        DhikrPlaybackService.startPreset(this, presetId)
        refreshDhikrSectionUi()
    }

    private fun refreshDhikrSectionUi() {
        val scope = AsSaahPrefs.getDhikrPlaybackScope(this)
        val isHomeOnly = scope == DhikrPlaybackScope.HOME_WIDGET_ONLY
        val isPlaying = DhikrPlaybackService.isActivelyPlaying
        val isOnVisual = isPlaying || (isHomeOnly && AsSaahPrefs.isDhikrArmed(this))
        val selectedId = DhikrPlaybackService.activePresetId ?: AsSaahPrefs.getSelectedPresetId(this)
        val activePreset = DhikrCatalogRepository.getPresetById(this, selectedId)

        val gold = ContextCompat.getColor(this, R.color.gold_accent)
        val deepEmerald = ContextCompat.getColor(this, R.color.emerald_deep)
        val secondary = ContextCompat.getColor(this, R.color.text_secondary)
        val stroke = ContextCompat.getColor(this, R.color.emerald_card_stroke)

        listOf(
            btnScopeHomeOnly to isHomeOnly,
            btnScopeAnywhere to !isHomeOnly
        ).forEach { (btn, active) ->
            btn.backgroundTintList = ColorStateList.valueOf(if (active) gold else Color.TRANSPARENT)
            btn.setTextColor(if (active) deepEmerald else secondary)
            btn.strokeColor = ColorStateList.valueOf(if (active) gold else stroke)
        }

        val visibilityEnabled = HomeVisibilityTracker.isServiceConnected ||
            AsSaahHomeVisibilityService.isEnabledInSettings(this)
        tvDhikrScopeHint.visibility = if (isHomeOnly && !visibilityEnabled) View.VISIBLE else View.GONE

        tvDhikrPlaybackStatus.text = when {
            isPlaying -> {
                val label = DhikrPlaybackService.currentStepTitle ?: activePreset.titleBn
                getString(R.string.dhikr_status_playing, label)
            }
            isHomeOnly && AsSaahPrefs.isDhikrArmed(this) -> {
                "${activePreset.titleBn} • ${getString(R.string.dhikr_scope_home_waiting)}"
            }
            else -> activePreset.titleBn
        }

        btnDhikrPlayStop.setText(if (isOnVisual) R.string.dhikr_stop else R.string.dhikr_play)

        updateGapUi(AsSaahPrefs.getDhikrGapMs(this))

        suppressSwitchCallback = true
        switchTahlil100.isChecked = AsSaahPrefs.isTahlil100PatternEnabled(this)
        suppressSwitchCallback = false

        val goldStroke = ContextCompat.getColor(this, R.color.gold_accent)
        val normalStroke = ContextCompat.getColor(this, R.color.emerald_card_stroke)
        val dp = resources.displayMetrics.density

        for (binding in presetRowViews) {
            binding.tvSubtitle.text = buildPresetSubtitle(binding.preset)
            val isSelected = binding.preset.id == selectedId
            val isPlayingRow = (isPlaying && binding.preset.id == DhikrPlaybackService.activePresetId) ||
                (isHomeOnly && AsSaahPrefs.isDhikrArmed(this) && isSelected)

            binding.card.strokeColor = if (isSelected) goldStroke else normalStroke
            binding.card.strokeWidth = ((if (isSelected) 2f else 1f) * dp).roundToInt()
            binding.ivAction.setImageResource(if (isPlayingRow) R.drawable.ic_stop else R.drawable.ic_play)
            binding.ivAction.setBackgroundResource(
                if (isPlayingRow) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            )
            binding.tvIndex.setBackgroundResource(
                if (isSelected) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            )
        }
    }

    private fun updateGapUi(gapMs: Int) {
        val clamped = gapMs.coerceIn(0, 5000)
        suppressSeekCallback = true
        seekDhikrGap.max = 50
        seekDhikrGap.progress = (clamped / 100f).roundToInt()
        suppressSeekCallback = false
        tvDhikrGap.text = getString(R.string.dhikr_gap_label, clamped / 1000f)
    }

    private fun showTasbihMixEditDialog(presetId: String, title: String) {
        val current = AsSaahPrefs.getTasbihMixCounts(this, presetId)
        val dp = resources.displayMetrics.density
        val pad = (16 * dp).roundToInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad / 2)
        }

        fun makeInputRow(label: String, initialValue: Int): EditText {
            val tv = TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
            }
            val et = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(initialValue.toString())
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
            }
            container.addView(tv)
            container.addView(et)
            return et
        }

        val etSubhan = makeInputRow(getString(R.string.tasbih_subhanallah), current.subhanallah)
        val etHamd = makeInputRow(getString(R.string.tasbih_alhamdulillah), current.alhamdulillah)
        val etAkbar = makeInputRow(getString(R.string.tasbih_allahu_akbar), current.allahuAkbar)

        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(container)
            .setPositiveButton(R.string.apply_label) { _, _ ->
                val s = etSubhan.text.toString().toIntOrNull()?.coerceIn(1, 999) ?: current.subhanallah
                val h = etHamd.text.toString().toIntOrNull()?.coerceIn(1, 999) ?: current.alhamdulillah
                val a = etAkbar.text.toString().toIntOrNull()?.coerceIn(1, 999) ?: current.allahuAkbar
                AsSaahPrefs.setTasbihMixCounts(this, presetId, TasbihCounts(s, h, a))
                if (DhikrPlaybackService.activePresetId == presetId) {
                    DhikrPlaybackService.reloadIfRunning(this)
                }
                refreshDhikrSectionUi()
            }
            .setNeutralButton(R.string.tasbih_reset_counts) { _, _ ->
                AsSaahPrefs.resetTasbihMixCounts(this, presetId)
                if (DhikrPlaybackService.activePresetId == presetId) {
                    DhikrPlaybackService.reloadIfRunning(this)
                }
                refreshDhikrSectionUi()
            }
            .setNegativeButton(R.string.cancel_label, null)
            .show()
    }

    private fun setupTickSoundControls() {
        switchSpeaker.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchCallback) return@setOnCheckedChangeListener
            AsSaahPrefs.setTickSoundEnabled(this, isChecked)
            HomeVisibilityTracker.evaluateAndApply(this)
            AsSaahWidgetProvider.refreshAllWidgets(this)
            refreshTickSoundUi()
        }

        seekTickVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || suppressSeekCallback) return
                val vol = (progress / 100f).coerceIn(0f, 1f)
                AsSaahPrefs.setTickVolume(this@MainActivity, vol)
                tvTickVolume.text = getString(R.string.tick_volume_label, progress)
                TickSoundEngine.updateLiveVolume(this@MainActivity)
                HomeVisibilityTracker.evaluateAndApply(this@MainActivity)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun refreshTickSoundUi() {
        val enabled = AsSaahPrefs.isTickSoundEnabled(this)
        val volumePercent = (AsSaahPrefs.getTickVolume(this) * 100f).roundToInt().coerceIn(0, 100)

        suppressSwitchCallback = true
        switchSpeaker.isChecked = enabled
        suppressSwitchCallback = false

        suppressSeekCallback = true
        seekTickVolume.max = 100
        seekTickVolume.progress = volumePercent
        suppressSeekCallback = false

        ivSpeakerIcon.setImageResource(if (enabled) R.drawable.ic_tick_sound_on else R.drawable.ic_tick_sound_off)
        ivSpeakerIcon.setBackgroundResource(
            if (enabled) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
        )
        tvSpeakerStatus.setText(if (enabled) R.string.speaker_on_label else R.string.speaker_off_label)
        tvSpeakerHint.setText(if (enabled) R.string.speaker_on_hint else R.string.speaker_off_hint)
        tvTickVolume.text = getString(R.string.tick_volume_label, volumePercent)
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
                AsSaahPrefs.setTheme(this, theme)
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
        val activeTheme = AsSaahPrefs.getCustomization(this).theme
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
                AsSaahPrefs.setHandWidth(this@MainActivity, selectedHandIndex, newWidth)
                tvHandThickness.text = getString(R.string.hand_thickness_label, newWidth.roundToInt())
                analogClockView.applyCustomization(AsSaahPrefs.getCustomization(this@MainActivity))
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                AsSaahWidgetProvider.refreshAllWidgets(this@MainActivity)
            }
        })

        btnResetHands.setOnClickListener {
            AsSaahPrefs.resetHandsToThemeDefaults(this)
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
                    AsSaahPrefs.setHandColor(this@MainActivity, selectedHandIndex, color)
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
        val customization = AsSaahPrefs.getCustomization(this)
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
        val customization = AsSaahPrefs.getCustomization(this)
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
                AsSaahPrefs.setHandColor(this, selectedHandIndex, Color.rgb(r, g, b))
                applyAndSyncClockCustomization()
                refreshHandCustomizerUi()
            }
            .setNegativeButton(R.string.cancel_label, null)
            .show()
    }

    private fun applyAndSyncClockCustomization() {
        val updated = AsSaahPrefs.getCustomization(this)
        analogClockView.applyCustomization(updated)
        AsSaahWidgetProvider.refreshAllWidgets(this)
    }

    private fun updateDigitalReadout(calendar: Calendar) {
        val tz = TimeZone.getDefault()
        timeFormat.timeZone = tz
        dateFormat.timeZone = tz
        tvDigitalTime.text = timeFormat.format(calendar.time)
        tvDateTimezone.text = "${dateFormat.format(calendar.time)} • ${tz.id}"
    }

    private fun updateVisibilityStatusUi() {
        val active = HomeVisibilityTracker.isServiceConnected ||
            AsSaahHomeVisibilityService.isEnabledInSettings(this)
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
        val count = AsSaahWidgetProvider.getWidgetIds(this).size
        tvWidgetCount.text = if (count == 0) {
            getString(R.string.widget_count_none)
        } else {
            getString(R.string.widget_count_active, count)
        }
    }

    private fun requestPinAsSaahWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, AsSaahWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                val callbackIntent = Intent(this, AsSaahWidgetProvider::class.java).apply {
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

    private fun registerStateReceivers() {
        if (receiversRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(DhikrPlaybackService.ACTION_STATE_CHANGED)
            addAction(AsSaahWidgetProvider.ACTION_TICK_STATE_CHANGED)
            addAction(AsSaahWidgetProvider.ACTION_THEME_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(stateUpdateReceiver, filter)
        }
        receiversRegistered = true
    }

    private fun unregisterStateReceivers() {
        if (!receiversRegistered) return
        try {
            unregisterReceiver(stateUpdateReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            receiversRegistered = false
        }
    }
}
