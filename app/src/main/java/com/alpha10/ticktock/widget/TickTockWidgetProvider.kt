package com.alpha10.ticktock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.alpha10.ticktock.MainActivity
import com.alpha10.ticktock.R
import com.alpha10.ticktock.data.ClockCustomization
import com.alpha10.ticktock.data.TickTockPrefs
import com.alpha10.ticktock.logic.HomeVisibilityTracker
import com.alpha10.ticktock.theme.ClockTheme
import com.alpha10.ticktock.ui.ClockFaceRenderer

class TickTockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
        HomeVisibilityTracker.evaluateAndApply(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        HomeVisibilityTracker.evaluateAndApply(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        HomeVisibilityTracker.evaluateAndApply(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        HomeVisibilityTracker.updateVisibility(context, false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_SPEAKER -> {
                val isSpeakerOn = TickTockPrefs.toggleSpeakerEnabled(context)
                refreshAllWidgets(context)
                HomeVisibilityTracker.evaluateAndApply(context)

                if (isSpeakerOn && !HomeVisibilityTracker.isServiceConnected) {
                    Toast.makeText(
                        context.applicationContext,
                        R.string.toast_enable_visibility,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                refreshAllWidgets(context)
                HomeVisibilityTracker.evaluateAndApply(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_SPEAKER = "com.alpha10.ticktock.ACTION_TOGGLE_SPEAKER"

        fun getWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TickTockWidgetProvider::class.java)
            return manager.getAppWidgetIds(component)
        }

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = getWidgetIds(context)
            if (ids.isNotEmpty()) {
                updateWidgets(context, manager, ids)
            }
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val isSpeakerOn = TickTockPrefs.isSpeakerEnabled(context)
            val customization = TickTockPrefs.getCustomization(context)

            for (appWidgetId in appWidgetIds) {
                val views = buildRemoteViews(context, isSpeakerOn, customization)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            isSpeakerOn: Boolean,
            customization: ClockCustomization
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_ticktock)

            applyThemeAndHandsToRemoteViews(context, views, customization)

            val speakerIconRes = if (isSpeakerOn) R.drawable.ic_speaker_on else R.drawable.ic_speaker_off
            val speakerBgRes = if (isSpeakerOn) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            val speakerLabel = context.getString(
                if (isSpeakerOn) R.string.speaker_on_label else R.string.speaker_off_label
            )

            views.setImageViewResource(R.id.btn_widget_speaker, speakerIconRes)
            views.setInt(R.id.btn_widget_speaker, "setBackgroundResource", speakerBgRes)
            views.setContentDescription(R.id.btn_widget_speaker, speakerLabel)

            val toggleIntent = Intent(context, TickTockWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_SPEAKER
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_speaker, togglePendingIntent)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                1002,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

            return views
        }

        private fun applyThemeAndHandsToRemoteViews(
            context: Context,
            views: RemoteViews,
            customization: ClockCustomization
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (customization.isPureDefaultXmlMode) {
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setDial",
                        Icon.createWithResource(context, R.drawable.clock_dial)
                    )
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setHandHour",
                        Icon.createWithResource(context, R.drawable.clock_hour)
                    )
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setHandMinute",
                        Icon.createWithResource(context, R.drawable.clock_minute)
                    )
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setHandSecond",
                        Icon.createWithResource(context, R.drawable.clock_second)
                    )
                } else {
                    val dialIcon = if (customization.theme == ClockTheme.ISLAMIC_DEFAULT) {
                        Icon.createWithResource(context, R.drawable.clock_dial)
                    } else {
                        Icon.createWithBitmap(
                            ClockFaceRenderer.renderDialBitmap(context, customization.theme, 240)
                        )
                    }
                    val hourIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = 180,
                            handIndex = 0,
                            color = customization.effectiveHourColor,
                            strokeWidth1254 = customization.effectiveHourWidth
                        )
                    )
                    val minuteIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = 180,
                            handIndex = 1,
                            color = customization.effectiveMinuteColor,
                            strokeWidth1254 = customization.effectiveMinuteWidth
                        )
                    )
                    val secondIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = 180,
                            handIndex = 2,
                            color = customization.effectiveSecondColor,
                            strokeWidth1254 = customization.effectiveSecondWidth,
                            capColor = customization.effectiveSecondColor
                        )
                    )
                    views.setIcon(R.id.widget_analog_clock, "setDial", dialIcon)
                    views.setIcon(R.id.widget_analog_clock, "setHandHour", hourIcon)
                    views.setIcon(R.id.widget_analog_clock, "setHandMinute", minuteIcon)
                    views.setIcon(R.id.widget_analog_clock, "setHandSecond", secondIcon)
                }
            } else {
                if (customization.isPureDefaultXmlMode) {
                    views.setViewVisibility(R.id.widget_analog_clock, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_second_hand_overlay, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_custom_clock_canvas, View.GONE)
                    WidgetSecondHandRenderer.renderSecondHandBitmap(context)?.let { bitmap ->
                        views.setImageViewBitmap(R.id.widget_second_hand_overlay, bitmap)
                    }
                } else {
                    views.setViewVisibility(R.id.widget_analog_clock, View.GONE)
                    views.setViewVisibility(R.id.widget_second_hand_overlay, View.GONE)
                    views.setViewVisibility(R.id.widget_custom_clock_canvas, View.VISIBLE)
                    val composite = ClockFaceRenderer.renderCompositeClockBitmap(context, customization)
                    views.setImageViewBitmap(R.id.widget_custom_clock_canvas, composite)
                }
            }
        }
    }
}
