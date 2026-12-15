package com.alpha10.ticktock

import com.alpha10.ticktock.logic.ClockAngleCalculator
import com.alpha10.ticktock.theme.ClockTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ClockAngleCalculatorTest {

    @Test
    fun calculatesMidnightAnglesAtZero() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val angles = ClockAngleCalculator.calculate(cal)
        assertEquals(0f, angles.hourDegrees, 0.001f)
        assertEquals(0f, angles.minuteDegrees, 0.001f)
        assertEquals(0f, angles.secondDegrees, 0.001f)
    }

    @Test
    fun calculatesSynchronizedQuarterPastThree() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 15)
            set(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 30)
            set(Calendar.MILLISECOND, 0)
        }

        val angles = ClockAngleCalculator.calculate(cal)
        assertEquals(180f, angles.secondDegrees, 0.001f)
        assertEquals(93f, angles.minuteDegrees, 0.001f)
        assertEquals(97.75f, angles.hourDegrees, 0.001f)
    }

    @Test
    fun providesTwelveThemesAndRoyalDefaultHandColors() {
        assertTrue(ClockTheme.entries.size >= 12)
        val defaultTheme = ClockTheme.ISLAMIC_DEFAULT
        assertEquals(0xFFD99A00.toInt(), defaultTheme.defaultHourColor)
        assertEquals(0xFF075B35.toInt(), defaultTheme.defaultMinuteColor)
        assertEquals(0xFF173B72.toInt(), defaultTheme.defaultSecondColor)
    }
}
