package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PiranshahrForecastBlendTest {
    @Test
    fun identifiesPiranshahrByCoordinatesRatherThanCityName() {
        assertTrue(PiranshahrForecastBlend.isPiranshahr(CityPlace.piranshahr()))
        assertTrue(
            PiranshahrForecastBlend.isPiranshahr(
                CityPlace("Nearby", "", "Iran", 36.72, 45.15)
            )
        )
        assertFalse(
            PiranshahrForecastBlend.isPiranshahr(
                CityPlace("Urmia", "", "Iran", 37.5527, 45.0761)
            )
        )
    }

    @Test
    fun appliesIconTemperatureForDaysOneToFourAndEcmwfForDaySeven() {
        val base = sampleDays()
        val icon = base.take(4).associate { it.date to ModelDailyValues(minTemperature = 4.0, maxTemperature = 24.0) }
        val ecmwf = mapOf(
            base[6].date to ModelDailyValues(minTemperature = 7.0, maxTemperature = 27.0)
        )

        val result = PiranshahrForecastBlend.apply(base, icon, ecmwf)

        (0..3).forEach { index ->
            assertEquals(4.0, result[index].minTemperature, 0.0)
            assertEquals(24.0, result[index].maxTemperature, 0.0)
        }
        assertEquals(base[4].minTemperature, result[4].minTemperature, 0.0)
        assertEquals(base[5].maxTemperature, result[5].maxTemperature, 0.0)
        assertEquals(7.0, result[6].minTemperature, 0.0)
        assertEquals(27.0, result[6].maxTemperature, 0.0)
    }

    @Test
    fun appliesEcmwfRainFieldsOnlyOnValidatedLeadDays() {
        val base = sampleDays()
        val ecmwf = listOf(1, 3, 4, 5, 6).associate { index ->
            base[index].date to ModelDailyValues(
                rainProbability = 85,
                weatherCode = 61,
                precipitationSumMm = 3.5,
                rainSumMm = 3.0,
                showersSumMm = 0.5,
                precipitationHours = 4.0
            )
        }

        val result = PiranshahrForecastBlend.apply(base, emptyMap(), ecmwf)

        listOf(1, 3, 4, 5, 6).forEach { index ->
            assertEquals(85, result[index].rainProbability)
            assertEquals(61, result[index].weatherCode)
            assertEquals(3.5, result[index].precipitationSumMm!!, 0.0)
            assertEquals(3.0, result[index].rainSumMm!!, 0.0)
            assertEquals(0.5, result[index].showersSumMm!!, 0.0)
            assertEquals(4.0, result[index].precipitationHours!!, 0.0)
        }
        listOf(0, 2).forEach { index ->
            assertEquals(base[index].rainProbability, result[index].rainProbability)
            assertEquals(base[index].weatherCode, result[index].weatherCode)
            assertEquals(base[index].precipitationSumMm!!, result[index].precipitationSumMm!!, 0.0)
        }
    }

    @Test
    fun missingModelDataFallsBackToBestMatch() {
        val base = sampleDays()
        val result = PiranshahrForecastBlend.apply(base, emptyMap(), emptyMap())
        assertEquals(base, result)
    }

    private fun sampleDays(): List<DayForecast> = (1..7).map { day ->
        DayForecast(
            date = "2026-06-%02d".format(day),
            minTemperature = 10.0 + day,
            maxTemperature = 20.0 + day,
            rainProbability = 30 + day,
            weatherCode = 3,
            uvIndex = 4.0,
            sunrise = "05:00",
            sunset = "19:00",
            precipitationSumMm = 0.2,
            rainSumMm = 0.1,
            showersSumMm = 0.1,
            precipitationHours = 1.0
        )
    }
}
