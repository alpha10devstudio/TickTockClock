package com.alpha10.assaah.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.alpha10.assaah.R
import com.alpha10.assaah.data.ClockCustomization
import com.alpha10.assaah.logic.ClockAngleCalculator
import com.alpha10.assaah.theme.ClockTheme
import com.alpha10.assaah.theme.DialNumeralStyle
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object ClockFaceRenderer {

    private const val VIEWPORT = 1254f

    // Uniform 400dp intrinsic size across ALL densities (density = sizePx * 160 / 400):
    // - Dial: 600px @ 240 dpi -> razor-sharp numerals & ticks on FHD+/QHD+ screens (1.44 MB)
    // - Hands: 400px @ 160 dpi -> crisp edges with low total RemoteViews memory (0.64 MB each)
    const val WIDGET_DIAL_SIZE_PX = 600
    const val WIDGET_HAND_SIZE_PX = 400
    const val WIDGET_COMPOSITE_SIZE_PX = 520

    private val DECIMAL_NUMERALS = arrayOf("12", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11")
    private val ROMAN_NUMERALS = arrayOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    private val BENGALI_NUMERALS = arrayOf("১২", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "১০", "১১")
    private val CHRONO_NUMERALS = arrayOf("60", "05", "10", "15", "20", "25", "30", "35", "40", "45", "50", "55")

    fun drawDial(
        canvas: Canvas,
        left: Int,
        top: Int,
        size: Int,
        context: Context,
        theme: ClockTheme,
        cachedDefaultDial: Drawable? = null
    ) {
        if (size <= 0) return

        if (theme.numeralStyle == DialNumeralStyle.VECTOR_DEFAULT) {
            val dial = cachedDefaultDial ?: ContextCompat.getDrawable(context, R.drawable.clock_dial)
            dial?.setBounds(left, top, left + size, top + size)
            dial?.draw(canvas)
            return
        }

        val scale = size / VIEWPORT
        val cx = left + size / 2f
        val cy = top + size / 2f
        val outerRadius = (size / 2f) - (16f * scale)

        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx,
                cy,
                outerRadius,
                theme.faceCenterColor,
                theme.faceEdgeColor,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, outerRadius, facePaint)

        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.bezelColor
            strokeWidth = 26f * scale
        }
        canvas.drawCircle(cx, cy, outerRadius - 6f * scale, bezelPaint)

        val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.innerRingColor
            strokeWidth = 5f * scale
        }
        canvas.drawCircle(cx, cy, outerRadius * 0.89f, innerRingPaint)

        if (theme.numeralStyle == DialNumeralStyle.ROMAN || theme.numeralStyle == DialNumeralStyle.BENGALI) {
            val innerChapterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = theme.innerRingColor
                alpha = 140
                strokeWidth = 3f * scale
            }
            canvas.drawCircle(cx, cy, outerRadius * 0.58f, innerChapterPaint)
        }

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.tickColor
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 60) {
            val angleRad = Math.toRadians((i * 6.0) - 90.0)
            val isHourMark = i % 5 == 0
            val rOuter = outerRadius * 0.87f
            val rInner = if (isHourMark) outerRadius * 0.81f else outerRadius * 0.84f
            tickPaint.strokeWidth = if (isHourMark) 6.5f * scale else 2.6f * scale
            tickPaint.alpha = if (isHourMark) 255 else 170

            val x1 = cx + (rInner * cos(angleRad)).toFloat()
            val y1 = cy + (rInner * sin(angleRad)).toFloat()
            val x2 = cx + (rOuter * cos(angleRad)).toFloat()
            val y2 = cy + (rOuter * sin(angleRad)).toFloat()
            canvas.drawLine(x1, y1, x2, y2, tickPaint)
        }

        drawHourIndices(canvas, cx, cy, outerRadius, scale, theme)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.DITHER_FLAG).apply {
            color = theme.numeralColor
            alpha = 195
            textSize = 44f * scale
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("As-Sa'ah", cx, cy - outerRadius * 0.34f, brandPaint)

        val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.bezelColor
        }
        canvas.drawCircle(cx, cy, 24f * scale, hubPaint)
    }

    private fun drawHourIndices(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        scale: Float,
        theme: ClockTheme
    ) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.DITHER_FLAG).apply {
            color = theme.numeralColor
            textAlign = Paint.Align.CENTER
            typeface = when (theme.numeralStyle) {
                DialNumeralStyle.ROMAN, DialNumeralStyle.ROMAN_HYBRID ->
                    Typeface.create(Typeface.SERIF, Typeface.BOLD)
                else ->
                    Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            textSize = when (theme.numeralStyle) {
                DialNumeralStyle.CHRONO_60 -> 64f * scale
                DialNumeralStyle.ROMAN, DialNumeralStyle.ROMAN_HYBRID -> 72f * scale
                DialNumeralStyle.BENGALI, DialNumeralStyle.BENGALI_HYBRID -> 84f * scale
                else -> 80f * scale
            }
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.numeralColor
        }

        val batonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.numeralColor
            strokeCap = Paint.Cap.ROUND
        }

        val numeralRadius = outerRadius * 0.69f
        val fontMetrics = textPaint.fontMetrics
        val textVerticalOffset = -(fontMetrics.ascent + fontMetrics.descent) / 2f

        for (hourIndex in 0 until 12) {
            val angleRad = Math.toRadians((hourIndex * 30.0) - 90.0)
            val x = cx + (numeralRadius * cos(angleRad)).toFloat()
            val y = cy + (numeralRadius * sin(angleRad)).toFloat()
            val isCardinal = hourIndex % 3 == 0

            when (theme.numeralStyle) {
                DialNumeralStyle.VECTOR_DEFAULT -> Unit
                DialNumeralStyle.DECIMAL -> {
                    canvas.drawText(DECIMAL_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                }
                DialNumeralStyle.ROMAN -> {
                    canvas.drawText(ROMAN_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                }
                DialNumeralStyle.BENGALI -> {
                    canvas.drawText(BENGALI_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                }
                DialNumeralStyle.DOTS_ONLY -> {
                    val dotRadius = if (isCardinal) 24f * scale else 12f * scale
                    dotPaint.color = if (isCardinal) theme.bezelColor else theme.numeralColor
                    canvas.drawCircle(x, y, dotRadius, dotPaint)
                }
                DialNumeralStyle.BENGALI_HYBRID -> {
                    if (isCardinal) {
                        canvas.drawText(BENGALI_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                    } else {
                        dotPaint.color = theme.bezelColor
                        canvas.drawCircle(x, y, 13f * scale, dotPaint)
                    }
                }
                DialNumeralStyle.ROMAN_HYBRID -> {
                    if (isCardinal) {
                        canvas.drawText(ROMAN_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                    } else {
                        dotPaint.color = theme.bezelColor
                        canvas.drawCircle(x, y, 12f * scale, dotPaint)
                    }
                }
                DialNumeralStyle.CHRONO_60 -> {
                    if (isCardinal) {
                        batonPaint.strokeWidth = 22f * scale
                        val r1 = outerRadius * 0.62f
                        val r2 = outerRadius * 0.76f
                        canvas.drawLine(
                            cx + (r1 * cos(angleRad)).toFloat(),
                            cy + (r1 * sin(angleRad)).toFloat(),
                            cx + (r2 * cos(angleRad)).toFloat(),
                            cy + (r2 * sin(angleRad)).toFloat(),
                            batonPaint
                        )
                    } else {
                        canvas.drawText(CHRONO_NUMERALS[hourIndex], x, y + textVerticalOffset, textPaint)
                    }
                }
                DialNumeralStyle.BATON_DOTS -> {
                    if (isCardinal) {
                        batonPaint.strokeWidth = 24f * scale
                        val r1 = outerRadius * 0.60f
                        val r2 = outerRadius * 0.77f
                        canvas.drawLine(
                            cx + (r1 * cos(angleRad)).toFloat(),
                            cy + (r1 * sin(angleRad)).toFloat(),
                            cx + (r2 * cos(angleRad)).toFloat(),
                            cy + (r2 * sin(angleRad)).toFloat(),
                            batonPaint
                        )
                    } else {
                        dotPaint.color = theme.numeralColor
                        canvas.drawCircle(x, y, 18f * scale, dotPaint)
                    }
                }
            }
        }
    }

    fun drawHand(
        canvas: Canvas,
        left: Int,
        top: Int,
        size: Int,
        handIndex: Int,
        color: Int,
        strokeWidth1254: Float,
        angleDegrees: Float,
        capColor: Int? = null
    ) {
        if (size <= 0) return
        val scale = size / VIEWPORT
        val cx = left + size / 2f
        val cy = top + size / 2f

        val (startY1254, endY1254) = when (handIndex) {
            0 -> 667f to 407f
            1 -> 667f to 277f
            else -> 702f to 232f
        }

        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.color = color
            strokeWidth = strokeWidth1254 * scale
            strokeCap = Paint.Cap.ROUND
        }

        canvas.save()
        canvas.rotate(angleDegrees, cx, cy)
        canvas.drawLine(
            cx,
            top + startY1254 * scale,
            cx,
            top + endY1254 * scale,
            handPaint
        )
        canvas.restore()

        if (handIndex == 2 && capColor != null) {
            val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = capColor
            }
            canvas.drawCircle(cx, cy, 12f * scale, capPaint)
        }
    }

    fun renderDialBitmap(context: Context, theme: ClockTheme, sizePx: Int = WIDGET_DIAL_SIZE_PX): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = (sizePx * 160) / 400
        val canvas = Canvas(bitmap)
        drawDial(canvas, 0, 0, sizePx, context, theme)
        return bitmap
    }

    fun renderSingleHandBitmap(
        sizePx: Int = WIDGET_HAND_SIZE_PX,
        handIndex: Int,
        color: Int,
        strokeWidth1254: Float,
        capColor: Int? = null
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = (sizePx * 160) / 400
        val canvas = Canvas(bitmap)
        drawHand(
            canvas = canvas,
            left = 0,
            top = 0,
            size = sizePx,
            handIndex = handIndex,
            color = color,
            strokeWidth1254 = strokeWidth1254,
            angleDegrees = 0f,
            capColor = capColor
        )
        return bitmap
    }

    fun renderCompositeClockBitmap(
        context: Context,
        customization: ClockCustomization,
        calendar: Calendar = Calendar.getInstance(),
        sizePx: Int = WIDGET_COMPOSITE_SIZE_PX
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.density = (sizePx * 160) / 400
        val canvas = Canvas(bitmap)
        val angles = ClockAngleCalculator.calculate(calendar, smoothSeconds = false)

        drawDial(canvas, 0, 0, sizePx, context, customization.theme)
        drawHand(
            canvas, 0, 0, sizePx, 0,
            customization.effectiveHourColor,
            customization.effectiveHourWidth,
            angles.hourDegrees
        )
        drawHand(
            canvas, 0, 0, sizePx, 1,
            customization.effectiveMinuteColor,
            customization.effectiveMinuteWidth,
            angles.minuteDegrees
        )
        drawHand(
            canvas, 0, 0, sizePx, 2,
            customization.effectiveSecondColor,
            customization.effectiveSecondWidth,
            angles.secondDegrees,
            capColor = customization.effectiveSecondColor
        )
        return bitmap
    }
}
