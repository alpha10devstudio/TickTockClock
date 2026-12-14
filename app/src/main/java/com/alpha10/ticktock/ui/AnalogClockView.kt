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

    private val mainHandler = Handler(Looper.getMainLooper())
    private var isTicking = false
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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h)
        val left = (w - size) / 2
        val top = (h - size) / 2
        val right = left + size
        val bottom = top + size

        pivotX = w / 2f
        pivotY = h / 2f

        dialDrawable?.setBounds(left, top, right, bottom)
        hourDrawable?.setBounds(left, top, right, bottom)
        minuteDrawable?.setBounds(left, top, right, bottom)
        secondDrawable?.setBounds(left, top, right, bottom)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = Calendar.getInstance()
        val angles = ClockAngleCalculator.calculate(now, smoothSeconds = false)

        dialDrawable?.draw(canvas)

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
