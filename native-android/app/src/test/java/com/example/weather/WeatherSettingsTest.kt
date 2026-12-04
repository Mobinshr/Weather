package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherSettingsTest {
    @Test
    fun convertsTemperatureBetweenCelsiusAndFahrenheit() {
        assertEquals(32.0, temperatureInUnit(0.0, "f"), 0.0001)
        assertEquals(212.0, temperatureInUnit(100.0, "f"), 0.0001)
        assertEquals(20.0, temperatureInUnit(20.0, "c"), 0.0001)
    }

    @Test
    fun convertsWindSpeedToMetricAndImperialUnits() {
        assertEquals(10.0, windSpeedInUnit(36.0, "ms"), 0.0001)
        assertEquals(22.369356, windSpeedInUnit(36.0, "mph"), 0.0001)
        assertEquals(36.0, windSpeedInUnit(36.0, "kmh"), 0.0001)
    }

    @Test
    fun convertsPrecipitationAndPressureUnits() {
        assertEquals(1.0, precipitationInUnit(25.4, "in"), 0.0001)
        assertEquals(25.4, precipitationInUnit(25.4, "mm"), 0.0001)
        assertEquals(760.0, pressureInUnit(1013.25, "mmhg"), 0.1)
        assertEquals(1013.25, pressureInUnit(1013.25, "hpa"), 0.0001)
    }
}
