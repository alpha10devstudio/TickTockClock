package com.alpha10.assaah.widget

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
import com.alpha10.assaah.DhikrPopupActivity
import com.alpha10.assaah.MainActivity
import com.alpha10.assaah.R
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.ClockCustomization
import com.alpha10.assaah.logic.HomeVisibilityTracker
import com.alpha10.assaah.service.DhikrPlaybackService
import com.alpha10.assaah.ui.ClockFaceRenderer

class AsSaahWidgetProvider : AppWidgetProvider() {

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
            ACTION_TOGGLE_DHIKR -> {
                DhikrPlaybackService.toggleFromExternal(context)
                refreshAllWidgets(context)
            }

            ACTION_REFRESH_WIDGETS,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                refreshAllWidgets(context)
                HomeVisibilityTracker.evaluateAndApply(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_DHIKR = "com.alpha10.assaah.ACTION_TOGGLE_DHIKR"
        const val ACTION_REFRESH_WIDGETS = "com.alpha10.assaah.ACTION_REFRESH_WIDGETS"

        fun getWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, AsSaahWidgetProvider::class.java)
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
            val isDhikrPlaying = DhikrPlaybackService.isActivelyPlaying
            val customization = AsSaahPrefs.getCustomization(context)

            for (appWidgetId in appWidgetIds) {
                val views = buildRemoteViews(context, isDhikrPlaying, customization)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            isDhikrPlaying: Boolean,
            customization: ClockCustomization
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_assaah)

            applyThemeAndHandsToRemoteViews(context, views, customization)

            // Right-side playback button (toggles active Dhikr / Tasbih / 99 Names)
            val speakerIconRes = if (isDhikrPlaying) R.drawable.ic_speaker_on else R.drawable.ic_speaker_off
            val speakerBgRes = if (isDhikrPlaying) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            views.setImageViewResource(R.id.btn_widget_speaker, speakerIconRes)
            views.setInt(R.id.btn_widget_speaker, "setBackgroundResource", speakerBgRes)
            views.setContentDescription(
                R.id.btn_widget_speaker,
                context.getString(R.string.speaker_toggle_cd)
            )

            val toggleIntent = Intent(context, AsSaahWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_DHIKR
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_speaker, togglePendingIntent)

            // Left-side list icon button (opens quick Dhikr / Tasbih popup overlay)
            val popupIntent = Intent(context, DhikrPopupActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val popupPendingIntent = PendingIntent.getActivity(
                context,
                1003,
                popupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_list, popupPendingIntent)

            // Tapping clock face opens MainActivity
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
                        "setHourHand",
                        Icon.createWithResource(context, R.drawable.clock_hour)
                    )
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setMinuteHand",
                        Icon.createWithResource(context, R.drawable.clock_minute)
                    )
                    views.setIcon(
                        R.id.widget_analog_clock,
                        "setSecondHand",
                        Icon.createWithResource(context, R.drawable.clock_second)
                    )
                } else {
                    // Always render dial + all 3 hands with identical 200px @ 80dpi (400dp intrinsic)
                    // bitmaps whenever customized, preventing both dial-shrinking and hand-shrinking bugs.
                    val size = ClockFaceRenderer.WIDGET_BITMAP_SIZE_PX
                    val dialIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderDialBitmap(context, customization.theme, size)
                    )
                    val hourIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = size,
                            handIndex = 0,
                            color = customization.effectiveHourColor,
                            strokeWidth1254 = customization.effectiveHourWidth
                        )
                    )
                    val minuteIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = size,
                            handIndex = 1,
                            color = customization.effectiveMinuteColor,
                            strokeWidth1254 = customization.effectiveMinuteWidth
                        )
                    )
                    val secondIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = size,
                            handIndex = 2,
                            color = customization.effectiveSecondColor,
                            strokeWidth1254 = customization.effectiveSecondWidth,
                            capColor = customization.effectiveSecondColor
                        )
                    )
                    views.setIcon(R.id.widget_analog_clock, "setDial", dialIcon)
                    views.setIcon(R.id.widget_analog_clock, "setHourHand", hourIcon)
                    views.setIcon(R.id.widget_analog_clock, "setMinuteHand", minuteIcon)
                    views.setIcon(R.id.widget_analog_clock, "setSecondHand", secondIcon)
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
