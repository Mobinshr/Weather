package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class HourlyPrecipitationTest {
    @Test
    fun precipitationAmountSurvivesWeatherCacheRoundTrip() {
        val snapshot = WeatherSnapshot(
            city = CityPlace.piranshahr(),
            temperature = 8.0,
            feelsLike = 6.0,
            humidity = 80,
            windSpeed = 5.0,
            pressure = 1012.0,
            weatherCode = 61,
            isDay = true,
            currentTime = "2026-12-02T10:00",
            airQuality = null,
            hourly = listOf(
                HourForecast(
                    time = "2026-12-02T10:00",
                    temperature = 8.0,
                    rainProbability = 90,
                    weatherCode = 61,
                    precipitationMm = 1.6
                )
            ),
            daily = listOf(
                DayForecast(
                    date = "2026-12-02",
                    minTemperature = 4.0,
                    maxTemperature = 9.0,
                    rainProbability = 90,
                    weatherCode = 61,
                    uvIndex = 1.0,
                    sunrise = "2026-12-02T07:20",
                    sunset = "2026-12-02T16:50"
                )
            )
        )

        val restored = WeatherSnapshot.fromJson(snapshot.toJson())

        assertEquals(1.6, restored.next24Hours().single().precipitationMm, 0.0001)
    }

    @Test
    fun missingPrecipitationAmountDefaultsToZeroForOlderCachedData() {
        val snapshot = HourForecast(
            time = "2026-12-02T10:00",
            temperature = 8.0,
            rainProbability = 90,
            weatherCode = 61
        )

        assertEquals(0.0, snapshot.precipitationMm, 0.0)
    }
}
