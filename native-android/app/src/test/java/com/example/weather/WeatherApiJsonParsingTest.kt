package com.example.weather

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherApiJsonParsingTest {
    @Test
    fun finiteDoubleAtRejectsMissingNullAndMalformedValues() {
        val values = JSONArray().put(12.5).put(0).put(JSONObject.NULL).put("not-a-number")
        assertEquals(12.5, values.finiteDoubleAt(0)!!, 0.0)
        assertEquals(0.0, values.finiteDoubleAt(1)!!, 0.0)
        assertNull(values.finiteDoubleAt(2))
        assertNull(values.finiteDoubleAt(3))
        assertNull(values.finiteDoubleAt(4))
        assertNull(values.finiteDoubleAt(-1))
    }

    @Test
    fun finiteDoubleAtRejectsNonFiniteValues() {
        val values = JSONArray().put("NaN").put("Infinity")
        assertNull(values.finiteDoubleAt(0))
        assertNull(values.finiteDoubleAt(1))
    }

    @Test
    fun currentPrecipitationIntervalSurvivesCacheRoundTrip() {
        val snapshot = WeatherSnapshot(
            city = CityPlace.piranshahr(),
            temperature = 18.0,
            feelsLike = 18.0,
            humidity = 50,
            windSpeed = 8.0,
            pressure = 1012.0,
            weatherCode = 61,
            isDay = true,
            currentTime = "2026-12-07T10:00",
            airQuality = null,
            hourly = emptyList(),
            daily = emptyList(),
            currentPrecipitationMm = 1.25,
            currentPrecipitationIntervalSeconds = 900,
            fetchedAt = 1_786_000_000_000L
        )

        val restored = WeatherSnapshot.fromJson(snapshot.toJson())

        assertEquals(1.25, restored.currentPrecipitationMm!!, 0.0)
        assertEquals(900, restored.currentPrecipitationIntervalSeconds ?: 0)
        assertEquals(snapshot.fetchedAt, restored.fetchedAt)
    }

    @Test
    fun olderWeatherCacheWithoutCurrentPrecipitationRemainsReadable() {
        val json = JSONObject()
            .put("city", "پیرانشهر")
            .put("latitude", 36.6959)
            .put("longitude", 45.1413)
            .put("temperature", 16.0)
            .put("feelsLike", 16.0)
            .put("humidity", 45)
            .put("windSpeed", 4.0)
            .put("pressure", 1015.0)
            .put("weatherCode", 2)
            .put("isDay", true)
            .put("currentTime", "2026-12-07T10:00")
            .put("hourly", JSONArray())
            .put("daily", JSONArray())
            .put("fetchedAt", 1_786_000_000_000L)

        val restored = WeatherSnapshot.fromJson(json)

        assertNull(restored.currentPrecipitationMm)
        assertNull(restored.currentPrecipitationIntervalSeconds)
    }
}
