package com.alpha10.ticktock.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.alpha10.ticktock.R
import com.alpha10.ticktock.theme.ClockTheme
import kotlin.math.min

class ThemePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var theme: ClockTheme = ClockTheme.ISLAMIC_DEFAULT
    private val defaultDial: Drawable? = ContextCompat.getDrawable(context, R.drawable.clock_dial)

    fun setTheme(clockTheme: ClockTheme) {
        theme = clockTheme
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height)
        if (size <= 0) return
        val left = (width - size) / 2
        val top = (height - size) / 2

        ClockFaceRenderer.drawDial(
            canvas = canvas,
            left = left,
            top = top,
            size = size,
            context = context,
            theme = theme,
            cachedDefaultDial = defaultDial
        )

        // Render classic 10:10 preview hands
        ClockFaceRenderer.drawHand(
            canvas, left, top, size, 0,
            theme.defaultHourColor, theme.defaultHourWidth, 305f
        )
        ClockFaceRenderer.drawHand(
            canvas, left, top, size, 1,
            theme.defaultMinuteColor, theme.defaultMinuteWidth, 55f
        )
        ClockFaceRenderer.drawHand(
            canvas, left, top, size, 2,
            theme.defaultSecondColor, theme.defaultSecondWidth, 180f,
            capColor = theme.defaultSecondColor
        )
    }
}
