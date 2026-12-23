package com.example.weather

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class ModelDailyValues(
    val minTemperature: Double? = null,
    val maxTemperature: Double? = null,
    val rainProbability: Int? = null,
    val weatherCode: Int? = null,
    val precipitationSumMm: Double? = null,
    val rainSumMm: Double? = null,
    val showersSumMm: Double? = null,
    val precipitationHours: Double? = null
)

/**
 * A conservative, validation-guided blend for Piranshahr.
 *
 * 180-day back-testing against gridded reanalysis showed lower temperature MAE
 * for ICON on days 1-4 and ECMWF on day 7. ECMWF also improved precipitation
 * amount MAE and wet-day F1 on days 2, 4, 5, 6 and 7.
 *
 * Best Match remains the fallback for missing model data, other forecast fields,
 * and all other locations.
 */
object PiranshahrForecastBlend {
    private const val CENTER_LATITUDE = 36.6959
    private const val CENTER_LONGITUDE = 45.1413
    private const val MAX_DISTANCE_KM = 15.0
    private const val EARTH_RADIUS_KM = 6371.0
    private val iconTemperatureDays = 0..3
    private val ecmwfPrecipitationDays = setOf(1, 3, 4, 5, 6)

    fun isPiranshahr(city: CityPlace): Boolean =
        distanceKm(city.latitude, city.longitude, CENTER_LATITUDE, CENTER_LONGITUDE) <= MAX_DISTANCE_KM

    fun apply(
        bestMatch: List<DayForecast>,
        iconDaily: Map<String, ModelDailyValues>,
        ecmwfDaily: Map<String, ModelDailyValues>
    ): List<DayForecast> {
        return bestMatch.mapIndexed { index, original ->
            var day = original

            val useIconTemperature = index in iconTemperatureDays
            val useEcmwfTemperature = index == 6
            val icon = if (useIconTemperature) iconDaily[original.date] else null
            val ecmwf = if (useEcmwfTemperature || index in ecmwfPrecipitationDays) {
                ecmwfDaily[original.date]
            } else null

            if (icon?.minTemperature != null && icon.maxTemperature != null) {
                day = day.copy(
                    minTemperature = icon.minTemperature,
                    maxTemperature = icon.maxTemperature
                )
            }

            if (useEcmwfTemperature && ecmwf?.minTemperature != null && ecmwf.maxTemperature != null) {
                day = day.copy(
                    minTemperature = ecmwf.minTemperature,
                    maxTemperature = ecmwf.maxTemperature
                )
            }

            if (index in ecmwfPrecipitationDays && ecmwf != null) {
                day = day.copy(
                    rainProbability = ecmwf.rainProbability?.coerceIn(0, 100) ?: day.rainProbability,
                    weatherCode = ecmwf.weatherCode ?: day.weatherCode,
                    precipitationSumMm = ecmwf.precipitationSumMm?.coerceAtLeast(0.0) ?: day.precipitationSumMm,
                    rainSumMm = ecmwf.rainSumMm?.coerceAtLeast(0.0) ?: day.rainSumMm,
                    showersSumMm = ecmwf.showersSumMm?.coerceAtLeast(0.0) ?: day.showersSumMm,
                    precipitationHours = ecmwf.precipitationHours?.coerceIn(0.0, 24.0) ?: day.precipitationHours
                )
            }

            day
        }
    }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val latDelta = Math.toRadians(lat2 - lat1)
        val lonDelta = Math.toRadians(lon2 - lon1)
        val first = Math.toRadians(lat1)
        val second = Math.toRadians(lat2)
        val haversine = sin(latDelta / 2) * sin(latDelta / 2) +
            cos(first) * cos(second) * sin(lonDelta / 2) * sin(lonDelta / 2)
        return 2.0 * EARTH_RADIUS_KM * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
    }
}
