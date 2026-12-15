package dev.moonmark.launcher

import dev.moonmark.launcher.data.WeatherJsonParser
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.model.CompassSnapshot
import dev.moonmark.launcher.model.CountdownLogic
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.HabitCodec
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HabitLogic
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Phase1WidgetsLogicTest {

    @Test
    fun habitStreakAndSevenDayStripComputeAccurately() {
        val today = LocalDate.of(2026, 12, 14)
        val habit = HabitItem(
            id = "h1",
            title = "30M WALK",
            completedDates = setOf("2026-12-11", "2026-12-12", "2026-12-13")
        )
        assertEquals(3, HabitLogic.currentStreak(habit, today))
        assertFalse(HabitLogic.isCompletedOn(habit, today))

        val toggled = HabitLogic.toggleDate(habit, today)
        assertTrue(HabitLogic.isCompletedOn(toggled, today))
        assertEquals(4, HabitLogic.currentStreak(toggled, today))

        val strip = HabitLogic.lastSevenDays(toggled, today)
        assertEquals(listOf(false, false, false, true, true, true, true), strip)
    }

    @Test
    fun habitCodecRoundTripsIdsTitlesAndDates() {
        val items = listOf(
            HabitItem("a-1", "READ\t20P", setOf("2026-12-12", "2026-12-14"), 10L),
            HabitItem("a-2", "WALK\\OUTSIDE", emptySet(), 20L)
        )
        val decoded = HabitCodec.decode(HabitCodec.encode(items))
        assertEquals(items, decoded)
    }

    @Test
    fun countdownCalculatesFutureTodayAndPastBadges() {
        val today = LocalDate.of(2026, 12, 14)
        assertEquals("D-10", CountdownLogic.formatBadge(CountdownLogic.daysRemaining("2026-12-24", today)))
        assertEquals("D-DAY", CountdownLogic.formatBadge(CountdownLogic.daysRemaining("2026-12-14", today)))
        assertEquals("D+3", CountdownLogic.formatBadge(CountdownLogic.daysRemaining("2026-12-11", today)))
        assertEquals("D---", CountdownLogic.formatBadge(CountdownLogic.daysRemaining("bad-date", today)))
    }

    @Test
    fun weatherJsonParserDecodesOpenMeteoForecastAndCity() {
        val forecastJson = """
            {
              "latitude": 51.5,
              "current": {
                "temperature_2m": 12.6,
                "relative_humidity_2m": 71,
                "weather_code": 61
              },
              "daily": {
                "temperature_2m_max": [15.4],
                "temperature_2m_min": [7.2]
              }
            }
        """.trimIndent()
        val parsed = WeatherJsonParser.parseForecast(forecastJson, "London", 1234L)
        assertNotNull(parsed)
        assertEquals("LONDON", parsed!!.cityName)
        assertEquals(12.6, parsed.tempCelsius, 0.01)
        assertEquals(15.4, parsed.tempMaxCelsius, 0.01)
        assertEquals(7.2, parsed.tempMinCelsius, 0.01)
        assertEquals(71, parsed.humidityPercent)
        assertEquals(WeatherCondition.RAIN, parsed.condition)
        assertEquals("13°C", parsed.formattedTemp(fahrenheit = false))
        assertEquals("55°F", parsed.formattedTemp(fahrenheit = true))

        val geoJson = """{"results":[{"id":1,"name":"Tehran","latitude":35.6944,"longitude":51.4215}]}"""
        val city = WeatherJsonParser.parseFirstCity(geoJson)
        assertNotNull(city)
        assertEquals("TEHRAN", city!!.name)
        assertEquals(35.6944, city.latitude, 0.001)
    }

    @Test
    fun focusLockEnforcesFrictionEvenWhenGlobalModeIsOff() {
        val settings = LauncherSettings(
            frictionMode = FrictionMode.OFF,
            pinnedComponents = listOf("com.phone/.Dialer")
        )
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.social/.App", settings, focusLockActive = false))
        assertTrue(FrictionGateLogic.shouldRequireFriction("com.social/.App", settings, focusLockActive = true))
        assertFalse(FrictionGateLogic.shouldRequireFriction("com.phone/.Dialer", settings, focusLockActive = true))
    }

    @Test
    fun compassCardinalMappingHandlesWrapAround() {
        assertEquals("N", CompassSnapshot(355f, true).cardinalLabel)
        assertEquals("NE", CompassSnapshot(45f, true).cardinalLabel)
        assertEquals("E", CompassSnapshot(90f, true).cardinalLabel)
        assertEquals("SW", CompassSnapshot(225f, true).cardinalLabel)
    }
}
