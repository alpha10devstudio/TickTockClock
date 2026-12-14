package com.alpha10.ticktock.logic

import java.util.Calendar

data class ClockAngles(
    val hourDegrees: Float,
    val minuteDegrees: Float,
    val secondDegrees: Float
)

object ClockAngleCalculator {

    fun calculate(calendar: Calendar, smoothSeconds: Boolean = false): ClockAngles {
        val hour12 = calendar.get(Calendar.HOUR)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        val millis = if (smoothSeconds) calendar.get(Calendar.MILLISECOND) else 0

        val effectiveSecond = second + (millis / 1000f)
        val secondDegrees = effectiveSecond * 6f
        val minuteDegrees = (minute + (effectiveSecond / 60f)) * 6f
        val hourDegrees = (hour12 + (minute / 60f) + (effectiveSecond / 3600f)) * 30f

        return ClockAngles(
            hourDegrees = hourDegrees,
            minuteDegrees = minuteDegrees,
            secondDegrees = secondDegrees
        )
    }
}
