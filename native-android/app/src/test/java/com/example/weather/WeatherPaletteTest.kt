package com.example.weather

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherPaletteTest {
    @Test
    fun clearWeatherUsesDistinctDayAndNightPalettes() {
        val day = weatherPalette(0, isDay = true)
        val night = weatherPalette(0, isDay = false)

        assertNotEquals(day.top, night.top)
        assertNotEquals(day.bottom, night.bottom)
        assertTrue(night.top.blue < day.top.blue)
    }

    @Test
    fun rainyAndSnowyConditionsHaveDistinctPalettes() {
        val rainy = weatherPalette(61, isDay = true)
        val snowy = weatherPalette(71, isDay = true)

        assertNotEquals(rainy.top, snowy.top)
        assertNotEquals(rainy.bottom, snowy.bottom)
    }
}
