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
import android.widget.Toast
import com.alpha10.assaah.DhikrPopupActivity
import com.alpha10.assaah.MainActivity
import com.alpha10.assaah.R
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.data.ClockCustomization
import com.alpha10.assaah.data.DhikrCatalogRepository
import com.alpha10.assaah.data.DhikrPlaybackScope
import com.alpha10.assaah.logic.HomeVisibilityTracker
import com.alpha10.assaah.service.DhikrPlaybackService
import com.alpha10.assaah.theme.ClockTheme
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
                val turningOn = !DhikrPlaybackService.isActivelyPlaying &&
                    !(AsSaahPrefs.getDhikrPlaybackScope(context) == DhikrPlaybackScope.HOME_WIDGET_ONLY &&
                        AsSaahPrefs.isDhikrArmed(context))
                DhikrPlaybackService.toggleFromExternal(context)
                if (turningOn &&
                    AsSaahPrefs.getDhikrPlaybackScope(context) == DhikrPlaybackScope.HOME_WIDGET_ONLY &&
                    !HomeVisibilityTracker.isServiceConnected
                ) {
                    Toast.makeText(
                        context.applicationContext,
                        R.string.dhikr_scope_guard_warning,
                        Toast.LENGTH_LONG
                    ).show()
                }
                refreshAllWidgets(context)
            }

            ACTION_TOGGLE_TICK_SOUND -> {
                val newEnabled = !AsSaahPrefs.isTickSoundEnabled(context)
                AsSaahPrefs.setTickSoundEnabled(context, newEnabled)
                HomeVisibilityTracker.evaluateAndApply(context)
                refreshAllWidgets(context)
                context.sendBroadcast(
                    Intent(ACTION_TICK_STATE_CHANGED).setPackage(context.packageName)
                )
                if (newEnabled && !HomeVisibilityTracker.isServiceConnected) {
                    Toast.makeText(
                        context.applicationContext,
                        R.string.toast_enable_visibility_tick,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            ACTION_CYCLE_THEME -> {
                val themes = ClockTheme.entries
                val current = AsSaahPrefs.getCustomization(context).theme
                val next = themes[(themes.indexOf(current) + 1) % themes.size]
                AsSaahPrefs.setTheme(context, next)
                refreshAllWidgets(context)
                context.sendBroadcast(
                    Intent(ACTION_THEME_CHANGED).setPackage(context.packageName)
                )
                Toast.makeText(
                    context.applicationContext,
                    context.getString(R.string.toast_theme_switched, next.displayName),
                    Toast.LENGTH_SHORT
                ).show()
            }

            ACTION_TOGGLE_CARD_SIZE -> {
                val nextMinimized = !AsSaahPrefs.isWidgetCardMinimized(context)
                AsSaahPrefs.setWidgetCardMinimized(context, nextMinimized)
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
        const val ACTION_TOGGLE_TICK_SOUND = "com.alpha10.assaah.ACTION_TOGGLE_TICK_SOUND"
        const val ACTION_CYCLE_THEME = "com.alpha10.assaah.ACTION_CYCLE_THEME"
        const val ACTION_TOGGLE_CARD_SIZE = "com.alpha10.assaah.ACTION_TOGGLE_CARD_SIZE"
        const val ACTION_TICK_STATE_CHANGED = "com.alpha10.assaah.ACTION_TICK_STATE_CHANGED"
        const val ACTION_THEME_CHANGED = "com.alpha10.assaah.ACTION_THEME_CHANGED"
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

        private data class LiveCardDisplay(
            val headerStatus: String,
            val arabicText: String,
            val meaningBn: String,
            val minimized: Boolean
        )

        private fun resolveLiveCardDisplay(
            context: Context,
            isHomeOnly: Boolean,
            isDhikrPlaying: Boolean
        ): LiveCardDisplay {
            val selectedId = AsSaahPrefs.getSelectedPresetId(context)
            val preset = DhikrCatalogRepository.getPresetById(context, selectedId)
            val (defaultArabic, defaultMeaningBn) = DhikrCatalogRepository.getDefaultDisplayForPreset(context, selectedId)

            val matchesActive = DhikrPlaybackService.activePresetId == selectedId &&
                (DhikrPlaybackService.isActivelyPlaying || DhikrPlaybackService.isPausedState)
            val arabicText = if (matchesActive) {
                DhikrPlaybackService.currentStepArabic?.takeIf { it.isNotBlank() } ?: defaultArabic
            } else {
                defaultArabic
            }
            val meaningBn = if (matchesActive) {
                DhikrPlaybackService.currentStepMeaningBn?.takeIf { it.isNotBlank() } ?: defaultMeaningBn
            } else {
                defaultMeaningBn
            }

            val headerStatus = when {
                isDhikrPlaying && DhikrPlaybackService.isActivelyPlaying -> {
                    val label = DhikrPlaybackService.currentStepTitle ?: preset.titleBn
                    context.getString(R.string.widget_card_state_playing, label)
                }

                isHomeOnly && AsSaahPrefs.isDhikrArmed(context) -> {
                    context.getString(R.string.widget_card_state_waiting, preset.titleBn)
                }

                else -> {
                    context.getString(R.string.widget_card_state_paused, preset.titleBn)
                }
            }

            return LiveCardDisplay(
                headerStatus = headerStatus,
                arabicText = arabicText,
                meaningBn = meaningBn,
                minimized = AsSaahPrefs.isWidgetCardMinimized(context)
            )
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val isHomeOnly = AsSaahPrefs.getDhikrPlaybackScope(context) == DhikrPlaybackScope.HOME_WIDGET_ONLY
            val isDhikrOn = DhikrPlaybackService.isActivelyPlaying ||
                (isHomeOnly && AsSaahPrefs.isDhikrArmed(context))
            val isTickOn = AsSaahPrefs.isTickSoundEnabled(context)
            val customization = AsSaahPrefs.getCustomization(context)
            val liveCard = resolveLiveCardDisplay(context, isHomeOnly, isDhikrOn)

            for (appWidgetId in appWidgetIds) {
                val views = buildRemoteViews(context, isDhikrOn, isTickOn, customization, liveCard)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            isDhikrPlaying: Boolean,
            isTickEnabled: Boolean,
            customization: ClockCustomization,
            liveCard: LiveCardDisplay
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_assaah)

            applyThemeAndHandsToRemoteViews(context, views, customization)

            // Top-left button: cycles through the 12 clock themes
            views.setImageViewResource(R.id.btn_widget_theme, R.drawable.ic_theme_palette)
            views.setInt(R.id.btn_widget_theme, "setBackgroundResource", R.drawable.bg_speaker_button_on)
            views.setContentDescription(
                R.id.btn_widget_theme,
                context.getString(R.string.theme_toggle_cd)
            )

            val themeIntent = Intent(context, AsSaahWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_THEME
            }
            val themePendingIntent = PendingIntent.getBroadcast(
                context,
                1005,
                themeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_theme, themePendingIntent)

            // Top-right button: toggles Dua-Dhikr / Tasbih / 99 Names playback
            val dhikrIconRes = if (isDhikrPlaying) R.drawable.ic_dhikr_stop else R.drawable.ic_dhikr_play
            val dhikrBgRes = if (isDhikrPlaying) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            views.setImageViewResource(R.id.btn_widget_dhikr_toggle, dhikrIconRes)
            views.setInt(R.id.btn_widget_dhikr_toggle, "setBackgroundResource", dhikrBgRes)
            views.setContentDescription(
                R.id.btn_widget_dhikr_toggle,
                context.getString(R.string.dhikr_toggle_cd)
            )

            val dhikrIntent = Intent(context, AsSaahWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_DHIKR
            }
            val dhikrPendingIntent = PendingIntent.getBroadcast(
                context,
                1004,
                dhikrIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_dhikr_toggle, dhikrPendingIntent)

            // Bottom-right button: toggles Clock Tick-Tick Sound independently
            val speakerIconRes = if (isTickEnabled) R.drawable.ic_tick_sound_on else R.drawable.ic_tick_sound_off
            val speakerBgRes = if (isTickEnabled) R.drawable.bg_speaker_button_on else R.drawable.bg_speaker_button_off
            views.setImageViewResource(R.id.btn_widget_speaker, speakerIconRes)
            views.setInt(R.id.btn_widget_speaker, "setBackgroundResource", speakerBgRes)
            views.setContentDescription(
                R.id.btn_widget_speaker,
                context.getString(R.string.tick_toggle_cd)
            )

            val tickIntent = Intent(context, AsSaahWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TICK_SOUND
            }
            val tickPendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                tickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_speaker, tickPendingIntent)

            // Bottom-left list icon button (opens quick Dhikr / Tasbih popup overlay)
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

            // Live Dhikr Card below clock (Arabic + Bengali meaning + Minimize/Maximize toggle)
            if (liveCard.minimized) {
                views.setViewVisibility(R.id.layout_widget_card_expanded, View.GONE)
                views.setTextViewText(
                    R.id.tv_widget_card_header,
                    "${liveCard.arabicText} — ${liveCard.meaningBn}"
                )
                views.setImageViewResource(R.id.btn_widget_card_toggle, R.drawable.ic_card_maximize)
                views.setInt(R.id.btn_widget_card_toggle, "setBackgroundResource", R.drawable.bg_speaker_button_off)
            } else {
                views.setViewVisibility(R.id.layout_widget_card_expanded, View.VISIBLE)
                views.setTextViewText(R.id.tv_widget_card_header, liveCard.headerStatus)
                views.setTextViewText(R.id.tv_widget_card_arabic, liveCard.arabicText)
                views.setTextViewText(R.id.tv_widget_card_meaning_bn, liveCard.meaningBn)
                views.setImageViewResource(R.id.btn_widget_card_toggle, R.drawable.ic_card_minimize)
                views.setInt(R.id.btn_widget_card_toggle, "setBackgroundResource", R.drawable.bg_speaker_button_on)
            }

            val toggleCardIntent = Intent(context, AsSaahWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_CARD_SIZE
            }
            val toggleCardPendingIntent = PendingIntent.getBroadcast(
                context,
                1006,
                toggleCardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_card_toggle, toggleCardPendingIntent)

            // Tapping the Live Dhikr Card opens the quick Dhikr popup selector
            val cardPopupPendingIntent = PendingIntent.getActivity(
                context,
                1007,
                Intent(context, DhikrPopupActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_live_card, cardPopupPendingIntent)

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
            views.setOnClickPendingIntent(R.id.widget_clock_container, openAppPendingIntent)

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
                    // Render dial at 600px @ 240dpi and hands at 400px @ 160dpi (both 400dp intrinsic)
                    // for razor-sharp visuals without shrinking dial or hands.
                    val dialSize = ClockFaceRenderer.WIDGET_DIAL_SIZE_PX
                    val handSize = ClockFaceRenderer.WIDGET_HAND_SIZE_PX
                    val dialIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderDialBitmap(context, customization.theme, dialSize)
                    )
                    val hourIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = handSize,
                            handIndex = 0,
                            color = customization.effectiveHourColor,
                            strokeWidth1254 = customization.effectiveHourWidth
                        )
                    )
                    val minuteIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = handSize,
                            handIndex = 1,
                            color = customization.effectiveMinuteColor,
                            strokeWidth1254 = customization.effectiveMinuteWidth
                        )
                    )
                    val secondIcon = Icon.createWithBitmap(
                        ClockFaceRenderer.renderSingleHandBitmap(
                            sizePx = handSize,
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
