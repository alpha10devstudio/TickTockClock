package com.alpha10.ticktock.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.alpha10.ticktock.R
import com.alpha10.ticktock.data.ClockCustomization
import com.alpha10.ticktock.data.TickTockPrefs
import com.alpha10.ticktock.logic.ClockAngleCalculator
import java.util.Calendar
import kotlin.math.min

class AnalogClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val dialDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.clock_dial)
    private val hourDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.clock_hour)
    private val minuteDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.clock_minute)
    private val secondDrawable: Drawable? = ContextCompat.getDrawable(context, R.drawable.clock_second)

    private var customization: ClockCustomization = TickTockPrefs.getCustomization(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isTicking = false
    private var drawLeft = 0
    private var drawTop = 0
    private var drawSize = 0
    private var pivotX = 0f
    private var pivotY = 0f

    var onSecondTickListener: ((Calendar) -> Unit)? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isTicking) return
            invalidate()
            onSecondTickListener?.invoke(Calendar.getInstance())
            scheduleNextSecond()
        }
    }

    fun applyCustomization(newCustomization: ClockCustomization) {
        customization = newCustomization
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        drawSize = min(w, h)
        drawLeft = (w - drawSize) / 2
        drawTop = (h - drawSize) / 2
        val right = drawLeft + drawSize
        val bottom = drawTop + drawSize

        pivotX = w / 2f
        pivotY = h / 2f

        dialDrawable?.setBounds(drawLeft, drawTop, right, bottom)
        hourDrawable?.setBounds(drawLeft, drawTop, right, bottom)
        minuteDrawable?.setBounds(drawLeft, drawTop, right, bottom)
        secondDrawable?.setBounds(drawLeft, drawTop, right, bottom)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (drawSize <= 0) return

        val now = Calendar.getInstance()
        val angles = ClockAngleCalculator.calculate(now, smoothSeconds = false)

        ClockFaceRenderer.drawDial(
            canvas = canvas,
            left = drawLeft,
            top = drawTop,
            size = drawSize,
            context = context,
            theme = customization.theme,
            cachedDefaultDial = dialDrawable
        )

        if (customization.isPureDefaultXmlMode) {
            hourDrawable?.let { hand ->
                canvas.save()
                canvas.rotate(angles.hourDegrees, pivotX, pivotY)
                hand.draw(canvas)
                canvas.restore()
            }
            minuteDrawable?.let { hand ->
                canvas.save()
                canvas.rotate(angles.minuteDegrees, pivotX, pivotY)
                hand.draw(canvas)
                canvas.restore()
            }
            secondDrawable?.let { hand ->
                canvas.save()
                canvas.rotate(angles.secondDegrees, pivotX, pivotY)
                hand.draw(canvas)
                canvas.restore()
            }
        } else {
            ClockFaceRenderer.drawHand(
                canvas = canvas,
                left = drawLeft,
                top = drawTop,
                size = drawSize,
                handIndex = 0,
                color = customization.effectiveHourColor,
                strokeWidth1254 = customization.effectiveHourWidth,
                angleDegrees = angles.hourDegrees
            )
            ClockFaceRenderer.drawHand(
                canvas = canvas,
                left = drawLeft,
                top = drawTop,
                size = drawSize,
                handIndex = 1,
                color = customization.effectiveMinuteColor,
                strokeWidth1254 = customization.effectiveMinuteWidth,
                angleDegrees = angles.minuteDegrees
            )
            ClockFaceRenderer.drawHand(
                canvas = canvas,
                left = drawLeft,
                top = drawTop,
                size = drawSize,
                handIndex = 2,
                color = customization.effectiveSecondColor,
                strokeWidth1254 = customization.effectiveSecondWidth,
                angleDegrees = angles.secondDegrees,
                capColor = customization.effectiveSecondColor
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateTickState()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateTickState()
    }

    override fun onDetachedFromWindow() {
        stopTicking()
        super.onDetachedFromWindow()
    }

    fun refreshNow() {
        customization = TickTockPrefs.getCustomization(context)
        invalidate()
        onSecondTickListener?.invoke(Calendar.getInstance())
    }

    private fun updateTickState() {
        if (isAttachedToWindow && windowVisibility == VISIBLE) {
            startTicking()
        } else {
            stopTicking()
        }
    }

    private fun startTicking() {
        if (isTicking) return
        isTicking = true
        refreshNow()
        scheduleNextSecond()
    }

    private fun stopTicking() {
        isTicking = false
        mainHandler.removeCallbacks(tickRunnable)
    }

    private fun scheduleNextSecond() {
        mainHandler.removeCallbacks(tickRunnable)
        val nowMillis = System.currentTimeMillis()
        val delayMillis = 1000L - (nowMillis % 1000L)
        mainHandler.postAtTime(tickRunnable, SystemClock.uptimeMillis() + delayMillis)
    }
}
