package com.alpha10.assaah.data

import android.annotation.SuppressLint
import android.content.Context
import com.alpha10.assaah.theme.ClockTheme

data class ClockCustomization(
    val theme: ClockTheme,
    val customHourColor: Int?,
    val customMinuteColor: Int?,
    val customSecondColor: Int?,
    val customHourWidth: Float?,
    val customMinuteWidth: Float?,
    val customSecondWidth: Float?
) {
    val effectiveHourColor: Int get() = customHourColor ?: theme.defaultHourColor
    val effectiveMinuteColor: Int get() = customMinuteColor ?: theme.defaultMinuteColor
    val effectiveSecondColor: Int get() = customSecondColor ?: theme.defaultSecondColor

    val effectiveHourWidth: Float get() = customHourWidth ?: theme.defaultHourWidth
    val effectiveMinuteWidth: Float get() = customMinuteWidth ?: theme.defaultMinuteWidth
    val effectiveSecondWidth: Float get() = customSecondWidth ?: theme.defaultSecondWidth

    val isPureDefaultXmlMode: Boolean
        get() = theme == ClockTheme.ISLAMIC_DEFAULT &&
            customHourColor == null &&
            customMinuteColor == null &&
            customSecondColor == null &&
            customHourWidth == null &&
            customMinuteWidth == null &&
            customSecondWidth == null
}

data class TasbihCounts(
    val subhanallah: Int,
    val alhamdulillah: Int,
    val allahuAkbar: Int
)

enum class DhikrPlaybackScope(val id: String) {
    HOME_WIDGET_ONLY("home_widget_only"),
    ANYWHERE_WITH_NOTIFICATION("anywhere_with_notification");

    companion object {
        fun fromId(id: String?): DhikrPlaybackScope {
            return entries.firstOrNull { it.id == id } ?: ANYWHERE_WITH_NOTIFICATION
        }
    }
}

object AsSaahPrefs {

    private const val PREFS_NAME = "assaah_prefs"

    // Clock tick sound preferences
    private const val KEY_TICK_SOUND_ENABLED = "tick_sound_enabled"
    private const val KEY_TICK_VOLUME = "tick_sound_volume"

    // Clock dial & hand customization
    private const val KEY_THEME_ID = "clock_theme_id"
    private const val KEY_HOUR_COLOR = "hour_hand_color"
    private const val KEY_MINUTE_COLOR = "minute_hand_color"
    private const val KEY_SECOND_COLOR = "second_hand_color"
    private const val KEY_HOUR_WIDTH = "hour_hand_width"
    private const val KEY_MINUTE_WIDTH = "minute_hand_width"
    private const val KEY_SECOND_WIDTH = "second_hand_width"

    // Dhikr & Tasbih playback preferences
    private const val KEY_SELECTED_PRESET_ID = "selected_dhikr_preset_id"
    private const val KEY_DHIKR_GAP_MS = "dhikr_gap_ms"
    private const val KEY_DHIKR_PLAYBACK_SCOPE = "dhikr_playback_scope"
    private const val KEY_DHIKR_ARMED = "dhikr_playback_armed"
    private const val KEY_WIDGET_CARD_MINIMIZED = "widget_card_minimized"
    private const val KEY_TAHLIL_100_PATTERN = "tahlil_100_pattern_enabled"
    private const val KEY_BIG_MIX_SUBHAN = "big_mix_subhan"
    private const val KEY_BIG_MIX_HAMD = "big_mix_hamd"
    private const val KEY_BIG_MIX_AKBAR = "big_mix_akbar"
    private const val KEY_SMALL_MIX_SUBHAN = "small_mix_subhan"
    private const val KEY_SMALL_MIX_HAMD = "small_mix_hamd"
    private const val KEY_SMALL_MIX_AKBAR = "small_mix_akbar"

    const val DEFAULT_PRESET_ID = "preset_01_la_ilaha_illallah"
    const val DEFAULT_GAP_MS = 1200
    const val DEFAULT_TICK_VOLUME = 0.65f

    fun isTickSoundEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_TICK_SOUND_ENABLED, true)
    }

    @SuppressLint("ApplySharedPref")
    fun setTickSoundEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_TICK_SOUND_ENABLED, enabled).commit()
    }

    fun getTickVolume(context: Context): Float {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_TICK_VOLUME, DEFAULT_TICK_VOLUME).coerceIn(0f, 1f)
    }

    @SuppressLint("ApplySharedPref")
    fun setTickVolume(context: Context, volume: Float) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putFloat(KEY_TICK_VOLUME, volume.coerceIn(0f, 1f)).commit()
    }

    fun getDhikrPlaybackScope(context: Context): DhikrPlaybackScope {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DhikrPlaybackScope.fromId(
            prefs.getString(KEY_DHIKR_PLAYBACK_SCOPE, DhikrPlaybackScope.ANYWHERE_WITH_NOTIFICATION.id)
        )
    }

    @SuppressLint("ApplySharedPref")
    fun setDhikrPlaybackScope(context: Context, scope: DhikrPlaybackScope) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DHIKR_PLAYBACK_SCOPE, scope.id).commit()
    }

    fun isDhikrArmed(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DHIKR_ARMED, false)
    }

    @SuppressLint("ApplySharedPref")
    fun setDhikrArmed(context: Context, armed: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DHIKR_ARMED, armed).commit()
    }

    fun isWidgetCardMinimized(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_WIDGET_CARD_MINIMIZED, false)
    }

    @SuppressLint("ApplySharedPref")
    fun setWidgetCardMinimized(context: Context, minimized: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_WIDGET_CARD_MINIMIZED, minimized).commit()
    }

    fun getSelectedPresetId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SELECTED_PRESET_ID, DEFAULT_PRESET_ID) ?: DEFAULT_PRESET_ID
    }

    @SuppressLint("ApplySharedPref")
    fun setSelectedPresetId(context: Context, presetId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_PRESET_ID, presetId).commit()
    }

    fun getDhikrGapMs(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_DHIKR_GAP_MS, DEFAULT_GAP_MS).coerceIn(0, 5000)
    }

    @SuppressLint("ApplySharedPref")
    fun setDhikrGapMs(context: Context, gapMs: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_DHIKR_GAP_MS, gapMs.coerceIn(0, 5000)).commit()
    }

    @SuppressLint("ApplySharedPref")
    fun resetDhikrGapMs(context: Context): Int {
        setDhikrGapMs(context, DEFAULT_GAP_MS)
        return DEFAULT_GAP_MS
    }

    fun isTahlil100PatternEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_TAHLIL_100_PATTERN, false)
    }

    @SuppressLint("ApplySharedPref")
    fun setTahlil100PatternEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_TAHLIL_100_PATTERN, enabled).commit()
    }

    fun getTasbihMixCounts(context: Context, presetId: String): TasbihCounts {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (presetId == "preset_16_small_tasbih_mix") {
            TasbihCounts(
                subhanallah = prefs.getInt(KEY_SMALL_MIX_SUBHAN, 10).coerceIn(1, 999),
                alhamdulillah = prefs.getInt(KEY_SMALL_MIX_HAMD, 10).coerceIn(1, 999),
                allahuAkbar = prefs.getInt(KEY_SMALL_MIX_AKBAR, 10).coerceIn(1, 999)
            )
        } else {
            TasbihCounts(
                subhanallah = prefs.getInt(KEY_BIG_MIX_SUBHAN, 33).coerceIn(1, 999),
                alhamdulillah = prefs.getInt(KEY_BIG_MIX_HAMD, 33).coerceIn(1, 999),
                allahuAkbar = prefs.getInt(KEY_BIG_MIX_AKBAR, 34).coerceIn(1, 999)
            )
        }
    }

    @SuppressLint("ApplySharedPref")
    fun setTasbihMixCounts(context: Context, presetId: String, counts: TasbihCounts) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val s = counts.subhanallah.coerceIn(1, 999)
        val h = counts.alhamdulillah.coerceIn(1, 999)
        val a = counts.allahuAkbar.coerceIn(1, 999)
        prefs.edit().apply {
            if (presetId == "preset_16_small_tasbih_mix") {
                putInt(KEY_SMALL_MIX_SUBHAN, s)
                putInt(KEY_SMALL_MIX_HAMD, h)
                putInt(KEY_SMALL_MIX_AKBAR, a)
            } else {
                putInt(KEY_BIG_MIX_SUBHAN, s)
                putInt(KEY_BIG_MIX_HAMD, h)
                putInt(KEY_BIG_MIX_AKBAR, a)
            }
        }.commit()
    }

    @SuppressLint("ApplySharedPref")
    fun resetTasbihMixCounts(context: Context, presetId: String): TasbihCounts {
        val defaults = if (presetId == "preset_16_small_tasbih_mix") {
            TasbihCounts(10, 10, 10)
        } else {
            TasbihCounts(33, 33, 34)
        }
        setTasbihMixCounts(context, presetId, defaults)
        return defaults
    }

    fun getCustomization(context: Context): ClockCustomization {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val theme = ClockTheme.fromId(prefs.getString(KEY_THEME_ID, ClockTheme.ISLAMIC_DEFAULT.id))
        val hourColor = if (prefs.contains(KEY_HOUR_COLOR)) prefs.getInt(KEY_HOUR_COLOR, 0) else null
        val minuteColor = if (prefs.contains(KEY_MINUTE_COLOR)) prefs.getInt(KEY_MINUTE_COLOR, 0) else null
        val secondColor = if (prefs.contains(KEY_SECOND_COLOR)) prefs.getInt(KEY_SECOND_COLOR, 0) else null
        val hourWidth = prefs.getFloat(KEY_HOUR_WIDTH, -1f).takeIf { it > 0f }
        val minuteWidth = prefs.getFloat(KEY_MINUTE_WIDTH, -1f).takeIf { it > 0f }
        val secondWidth = prefs.getFloat(KEY_SECOND_WIDTH, -1f).takeIf { it > 0f }

        return ClockCustomization(
            theme = theme,
            customHourColor = hourColor,
            customMinuteColor = minuteColor,
            customSecondColor = secondColor,
            customHourWidth = hourWidth,
            customMinuteWidth = minuteWidth,
            customSecondWidth = secondWidth
        )
    }

    @SuppressLint("ApplySharedPref")
    fun setTheme(context: Context, theme: ClockTheme) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_ID, theme.id).commit()
    }

    @SuppressLint("ApplySharedPref")
    fun setHandColor(context: Context, handIndex: Int, color: Int?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = when (handIndex) {
            0 -> KEY_HOUR_COLOR
            1 -> KEY_MINUTE_COLOR
            else -> KEY_SECOND_COLOR
        }
        prefs.edit().apply {
            if (color == null) remove(key) else putInt(key, color)
        }.commit()
    }

    @SuppressLint("ApplySharedPref")
    fun setHandWidth(context: Context, handIndex: Int, width: Float?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = when (handIndex) {
            0 -> KEY_HOUR_WIDTH
            1 -> KEY_MINUTE_WIDTH
            else -> KEY_SECOND_WIDTH
        }
        prefs.edit().apply {
            if (width == null || width <= 0f) remove(key) else putFloat(key, width)
        }.commit()
    }

    @SuppressLint("ApplySharedPref")
    fun resetHandsToThemeDefaults(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_HOUR_COLOR)
            .remove(KEY_MINUTE_COLOR)
            .remove(KEY_SECOND_COLOR)
            .remove(KEY_HOUR_WIDTH)
            .remove(KEY_MINUTE_WIDTH)
            .remove(KEY_SECOND_WIDTH)
            .commit()
    }
}
