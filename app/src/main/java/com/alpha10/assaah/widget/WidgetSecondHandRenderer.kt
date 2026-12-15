package com.alpha10.assaah.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.alpha10.assaah.R
import com.alpha10.assaah.data.AsSaahPrefs
import com.alpha10.assaah.logic.ClockAngleCalculator
import com.alpha10.assaah.ui.ClockFaceRenderer
import java.util.Calendar

object WidgetSecondHandRenderer {

    private const val BITMAP_SIZE_PX = 400

    fun renderSecondHandBitmap(context: Context, calendar: Calendar = Calendar.getInstance()): Bitmap? {
        val secondDrawable = ContextCompat.getDrawable(context, R.drawable.clock_second) ?: return null
        val bitmap = Bitmap.createBitmap(BITMAP_SIZE_PX, BITMAP_SIZE_PX, Bitmap.Config.ARGB_8888)
        bitmap.density = (BITMAP_SIZE_PX * 160) / 400
        val canvas = Canvas(bitmap)
        val angles = ClockAngleCalculator.calculate(calendar, smoothSeconds = false)
        val center = BITMAP_SIZE_PX / 2f

        secondDrawable.setBounds(0, 0, BITMAP_SIZE_PX, BITMAP_SIZE_PX)
        canvas.save()
        canvas.rotate(angles.secondDegrees, center, center)
        secondDrawable.draw(canvas)
        canvas.restore()
        return bitmap
    }

    fun updateSecondHandOverlayIfLegacy(context: Context, appWidgetIds: IntArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S || appWidgetIds.isEmpty()) return
        val customization = AsSaahPrefs.getCustomization(context)
        val manager = AppWidgetManager.getInstance(context)
        val partialViews = RemoteViews(context.packageName, R.layout.widget_assaah)

        if (customization.isPureDefaultXmlMode) {
            val bitmap = renderSecondHandBitmap(context) ?: return
            partialViews.setImageViewBitmap(R.id.widget_second_hand_overlay, bitmap)
        } else {
            val composite = ClockFaceRenderer.renderCompositeClockBitmap(context, customization)
            partialViews.setImageViewBitmap(R.id.widget_custom_clock_canvas, composite)
        }

        for (appWidgetId in appWidgetIds) {
            manager.partiallyUpdateAppWidget(appWidgetId, partialViews)
        }
    }
}
