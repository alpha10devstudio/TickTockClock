package com.alpha10.ticktock.data

import android.annotation.SuppressLint
import android.content.Context

object TickTockPrefs {

    private const val PREFS_NAME = "ticktock_widget_prefs"
    private const val KEY_SPEAKER_ENABLED = "speaker_enabled"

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
}
