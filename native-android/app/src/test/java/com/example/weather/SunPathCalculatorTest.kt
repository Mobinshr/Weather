package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class SunPathCalculatorTest {
    @Test
    fun usesTheSelectedCityTimezoneRatherThanTheDeviceTimezone() {
        val now = Instant.parse("2026-12-23T09:00:00Z").toEpochMilli()

        val tehran = sunPathProgress("2026-12-23T07:00", "2026-12-23T17:00", now, "Asia/Tehran")
        val berlin = sunPathProgress("2026-12-23T07:00", "2026-12-23T17:00", now, "Europe/Berlin")

        assertEquals(0.55f, tehran!!, 0.0001f)
        assertEquals(0.30f, berlin!!, 0.0001f)
    }

    @Test
    fun clampsPositionOutsideDaylightWindow() {
        val beforeSunrise = Instant.parse("2026-12-23T02:00:00Z").toEpochMilli()
        val afterSunset = Instant.parse("2026-12-23T20:00:00Z").toEpochMilli()

        assertEquals(0f, sunPathProgress("07:00", "17:00", beforeSunrise, "Europe/Berlin")!!, 0f)
        assertEquals(1f, sunPathProgress("07:00", "17:00", afterSunset, "Europe/Berlin")!!, 0f)
    }

    @Test
    fun rejectsInvalidTimesTimezoneAndDaylightRange() {
        val now = Instant.parse("2026-12-23T09:00:00Z").toEpochMilli()
        assertNull(sunPathProgress("not-a-time", "17:00", now, "Europe/Berlin"))
        assertNull(sunPathProgress("07:00", "17:00", now, "Not/A-Timezone"))
        assertNull(sunPathProgress("18:00", "06:00", now, "Europe/Berlin"))
    }
}
