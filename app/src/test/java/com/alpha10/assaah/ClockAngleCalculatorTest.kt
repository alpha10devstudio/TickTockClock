package com.alpha10.assaah

import com.alpha10.assaah.data.DhikrCatalogRepository
import com.alpha10.assaah.data.PresetType
import com.alpha10.assaah.logic.ClockAngleCalculator
import com.alpha10.assaah.theme.ClockTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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

    @Test
    fun parsesAllSeventeenPresetsAndHundredNamesManifest() {
        val presetsFile = listOf(
            File("src/main/res/raw/assaah_presets.json"),
            File("app/src/main/res/raw/assaah_presets.json")
        ).first { it.exists() }
        val namesFile = listOf(
            File("src/main/res/raw/dhikr_and_names.json"),
            File("app/src/main/res/raw/dhikr_and_names.json")
        ).first { it.exists() }

        DhikrCatalogRepository.parsePresetsJson(presetsFile.readText())
        DhikrCatalogRepository.parseNamesJson(namesFile.readText())

        val tahlilField = DhikrCatalogRepository::class.java.getDeclaredField("cachedTahlilPattern").apply {
            isAccessible = true
        }.get(DhikrCatalogRepository) as com.alpha10.assaah.data.Tahlil100Pattern
        assertEquals(99, tahlilField.baseCount)
        assertEquals(1, tahlilField.finalCount)
        assertEquals("audio/dhikr/01_la_ilaha_illallah.mp3", tahlilField.baseAudio)
        assertEquals("audio/dhikr/02_kalima_tayyiba.mp3", tahlilField.finalAudio)

        @Suppress("UNCHECKED_CAST")
        val presets = DhikrCatalogRepository::class.java.getDeclaredField("cachedPresets").apply {
            isAccessible = true
        }.get(DhikrCatalogRepository) as List<com.alpha10.assaah.data.DhikrPreset>
        assertEquals(17, presets.size)
        assertEquals(14, presets.count { it.type == PresetType.SINGLE_LOOP })
        assertEquals(2, presets.count { it.type == PresetType.TASBIH_MIX })
        assertEquals(1, presets.count { it.type == PresetType.NAMES_SEQUENCE })

        @Suppress("UNCHECKED_CAST")
        val names = DhikrCatalogRepository::class.java.getDeclaredField("cachedNames").apply {
            isAccessible = true
        }.get(DhikrCatalogRepository) as List<com.alpha10.assaah.data.NameItem>
        assertEquals(100, names.size)
    }
}
