package com.alpha10.assaah.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min

class ClockLoaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x33F5B400
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFF5B400.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFFFC928.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF35D25C.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFF5B400.toInt()
    }

    private val arcBounds = RectF()
    private var sweepAngleOffset = 0f

    private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            sweepAngleOffset = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        val cx = width / 2f
        val cy = height / 2f
        val radius = size * 0.42f
        val stroke = size * 0.055f

        ringPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke
        hourPaint.strokeWidth = stroke * 0.9f
        minutePaint.strokeWidth = stroke * 0.65f

        canvas.drawCircle(cx, cy, radius, ringPaint)

        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(arcBounds, sweepAngleOffset - 90f, 95f, false, arcPaint)

        // Rotating minute hand
        canvas.save()
        canvas.rotate(sweepAngleOffset, cx, cy)
        canvas.drawLine(cx, cy + radius * 0.14f, cx, cy - radius * 0.68f, minutePaint)
        canvas.restore()

        // Slower rotating hour hand
        canvas.save()
        canvas.rotate(sweepAngleOffset / 12f + 300f, cx, cy)
        canvas.drawLine(cx, cy + radius * 0.12f, cx, cy - radius * 0.44f, hourPaint)
        canvas.restore()

        canvas.drawCircle(cx, cy, stroke * 0.85f, centerDotPaint)
    }
}
