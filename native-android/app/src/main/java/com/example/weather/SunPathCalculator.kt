package com.example.weather

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Calculates the sun's progress using the selected city's local timezone. */
internal fun sunPathProgress(
    sunrise: String,
    sunset: String,
    nowEpochMillis: Long,
    timezone: String
): Float? {
    val formatter = DateTimeFormatter.ofPattern("HH:mm")

    fun parseTime(value: String): LocalTime? {
        val timeText = value.substringAfter('T', value).take(5)
        return runCatching { LocalTime.parse(timeText, formatter) }.getOrNull()
    }

    val sunriseTime = parseTime(sunrise) ?: return null
    val sunsetTime = parseTime(sunset) ?: return null
    val zone = runCatching { ZoneId.of(timezone) }.getOrNull() ?: return null
    val daylightMillis = Duration.between(sunriseTime, sunsetTime).toMillis()
    if (daylightMillis <= 0L) return null

    val localTime = Instant.ofEpochMilli(nowEpochMillis).atZone(zone).toLocalTime()
    val elapsedMillis = Duration.between(sunriseTime, localTime).toMillis()
    return (elapsedMillis.toDouble() / daylightMillis.toDouble()).toFloat().coerceIn(0f, 1f)
}
