package com.alpha10.assaah

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.DhikrCatalogRepository
import com.alpha10.assaah.data.DhikrPreset
import com.alpha10.assaah.data.PresetType
import com.alpha10.assaah.service.DhikrPlaybackService
import com.alpha10.assaah.widget.AsSaahWidgetProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import kotlin.math.roundToInt

class DhikrPopupActivity : AppCompatActivity() {

    private lateinit var switchPopupPlayback: MaterialSwitch
    private lateinit var btnPopupClose: ImageButton
    private lateinit var tvPopupActiveStatus: TextView
    private lateinit var containerPopupPresets: LinearLayout
    private lateinit var btnPopupOpenMain: MaterialButton

    private var suppressSwitch = false
    private var receiverRegistered = false
    private val presetRowViews = mutableListOf<PresetRowBinding>()

    private data class PresetRowBinding(
        val preset: DhikrPreset,
        val card: MaterialCardView,
        val tvIndex: TextView,
        val tvTitle: TextView,
        val tvSubtitle: TextView,
        val ivAction: ImageView
    )

    private val playbackStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshPlaybackUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dhikr_popup)

        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )

        switchPopupPlayback = findViewById(R.id.switch_popup_playback)
        btnPopupClose = findViewById(R.id.btn_popup_close)
        tvPopupActiveStatus = findViewById(R.id.tv_popup_active_status)
        containerPopupPresets = findViewById(R.id.container_popup_presets)
        btnPopupOpenMain = findViewById(R.id.btn_popup_open_main)

        populatePresetList()

        switchPopupPlayback.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitch) return@setOnCheckedChangeListener
            if (isChecked) {
                val selectedId = AsSaahPrefs.getSelectedPresetId(this)
                DhikrPlaybackService.startPreset(this, selectedId)
            } else {
                DhikrPlaybackService.stopPlayback(this)
            }
            AsSaahWidgetProvider.refreshAllWidgets(this)
            refreshPlaybackUi()
        }

        btnPopupClose.setOnClickListener { finish() }

        btnPopupOpenMain.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(intent)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        registerPlaybackReceiver()
    }

    override fun onResume() {
        super.onResume()
        refreshPlaybackUi()
    }

    override fun onStop() {
        unregisterPlaybackReceiver()
        super.onStop()
    }

    private fun populatePresetList() {
        containerPopupPresets.removeAllViews()
        presetRowViews.clear()
        val presets = DhikrCatalogRepository.getPresets(this)
        val inflater = LayoutInflater.from(this)

        for (preset in presets) {
            val row = inflater.inflate(R.layout.item_dhikr_preset, containerPopupPresets, false)
            val card = row.findViewById<MaterialCardView>(R.id.card_preset_item)
            val tvIndex = row.findViewById<TextView>(R.id.tv_preset_index)
            val tvTitle = row.findViewById<TextView>(R.id.tv_preset_title)
            val tvSubtitle = row.findViewById<TextView>(R.id.tv_preset_subtitle)
            val ivAction = row.findViewById<ImageView>(R.id.iv_preset_action)

            tvIndex.text = preset.index.toString()
            tvTitle.text = preset.titleBn
            tvSubtitle.text = buildPresetSubtitle(preset)

            card.setOnClickListener {
                val isAlreadyPlayingThis =
                    DhikrPlaybackService.isActivelyPlaying &&
                        DhikrPlaybackService.activePresetId == preset.id
                if (isAlreadyPlayingThis) {
                    DhikrPlaybackService.stopPlayback(this)
                } else {
                    AsSaahPrefs.setSelectedPresetId(this, preset.id)
                    DhikrPlaybackService.startPreset(this, preset.id)
                }
                refreshPlaybackUi()
            }

            presetRowViews.add(PresetRowBinding(preset, card, tvIndex, tvTitle, tvSubtitle, ivAction))
            containerPopupPresets.addView(row)
        }
    }

    private fun buildPresetSubtitle(preset: DhikrPreset): String {
        return if (preset.type == PresetType.TASBIH_MIX) {
            val counts = AsSaahPrefs.getTasbihMixCounts(this, preset.id)
            "${counts.subhanallah} + ${counts.alhamdulillah} + ${counts.allahuAkbar}"
        } else {
            preset.subtitle
        }
    }

    private fun refreshPlaybackUi() {
        val isPlaying = DhikrPlaybackService.isActivelyPlaying
        val selectedId = DhikrPlaybackService.activePresetId ?: AsSaahPrefs.getSelectedPresetId(this)
        val selectedPreset = DhikrCatalogRepository.getPresetById(this, selectedId)

        suppressSwitch = true
        switchPopupPlayback.isChecked = isPlaying
        suppressSwitch = false

        tvPopupActiveStatus.text = if (isPlaying) {
            val stepInfo = DhikrPlaybackService.currentStepTitle ?: selectedPreset.titleBn
            getString(R.string.dhikr_status_playing, stepInfo)
        } else {
            getString(R.string.dhikr_status_paused, selectedPreset.titleBn)
        }

        val goldStroke = ContextCompat.getColor(this, R.color.gold_accent)
        val normalStroke = ContextCompat.getColor(this, R.color.emerald_card_stroke)
        val dp = resources.displayMetrics.density

        for (binding in presetRowViews) {
            binding.tvSubtitle.text = buildPresetSubtitle(binding.preset)
            val isSelected = binding.preset.id == selectedId
            val isThisPlaying = isPlaying && binding.preset.id == DhikrPlaybackService.activePresetId

            binding.card.strokeColor = if (isSelected) goldStroke else normalStroke
            binding.card.strokeWidth = ((if (isSelected) 2f else 1f) * dp).roundToInt()

            binding.ivAction.setImageResource(if (isThisPlaying) R.drawable.ic_stop else R.drawable.ic_play)
            binding.ivAction.setBackgroundResource(
                if (isThisPlaying) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            )
            binding.tvIndex.setBackgroundResource(
                if (isSelected) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            )
        }
    }

    private fun registerPlaybackReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(DhikrPlaybackService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(playbackStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(playbackStateReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun unregisterPlaybackReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(playbackStateReceiver)
        } catch (_: IllegalArgumentException) {
        } finally {
            receiverRegistered = false
        }
    }
}
