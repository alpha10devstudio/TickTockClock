package com.alpha10.ticktock.data

import android.annotation.SuppressLint
import android.content.Context
import com.alpha10.ticktock.theme.ClockTheme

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

object TickTockPrefs {

    private const val PREFS_NAME = "ticktock_widget_prefs"
    private const val KEY_SPEAKER_ENABLED = "speaker_enabled"
    private const val KEY_THEME_ID = "clock_theme_id"
    private const val KEY_HOUR_COLOR = "hour_hand_color"
    private const val KEY_MINUTE_COLOR = "minute_hand_color"
    private const val KEY_SECOND_COLOR = "second_hand_color"
    private const val KEY_HOUR_WIDTH = "hour_hand_width"
    private const val KEY_MINUTE_WIDTH = "minute_hand_width"
    private const val KEY_SECOND_WIDTH = "second_hand_width"

    fun isSpeakerEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SPEAKER_ENABLED, true)
    }

    @SuppressLint("ApplySharedPref")
    fun setSpeakerEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SPEAKER_ENABLED, enabled).commit()
    }

    fun toggleSpeakerEnabled(context: Context): Boolean {
        val next = !isSpeakerEnabled(context)
        setSpeakerEnabled(context, next)
        return next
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
