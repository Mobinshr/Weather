package com.example.weather

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private fun JSONObject.optionalFiniteDouble(key: String): Double? {
    val value = opt(key)
    val number = when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }
    return number?.takeIf { it.isFinite() }
}

data class CityPlace(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val cacheKey: String
        get() = String.format(Locale.US, "%.4f_%.4f", latitude, longitude)

    val subtitle: String
        get() = listOf(region, country).filter { it.isNotBlank() }.distinct().joinToString("، ")

    companion object {
        fun piranshahr() = CityPlace("پیرانشهر", "آذربایجان غربی", "ایران", 36.6959, 45.1413)
    }
}

/**
 * Offline aliases for nearby cities that can be missing from the remote geocoding index.
 * Coordinates for Oshnavieh point to the city centre, not the county centroid.
 */
object KnownCitySearch {
    private val entries = listOf(
        CityPlace("ارومیه", "آذربایجان غربی", "ایران", 37.5527, 45.0761) to setOf(
            "ارومیه", "اروميه", "اورمیه", "اورميه",
            "urmia", "orumiyeh", "ourmieh", "oroumiyeh", "urmieh"
        ),
        CityPlace("اشنویه", "آذربایجان غربی", "ایران", 37.0397, 45.0983) to setOf(
            "اشنویه", "اشنويە", "اوشنویه",
            "Oshnavieh", "Oshnaviyeh", "Oshnavīeh", "Oshnavīyeh",
            "Oshnaviye", "Oshnoviyeh", "Shino", "Şino", "شنۆ", "شینو"
        )
    )

    fun findExact(query: String): CityPlace? {
        val key = normalize(query)
        if (key.isEmpty()) return null
        return entries.firstOrNull { (_, aliases) ->
            aliases.any { normalize(it) == key }
        }?.first
    }

    fun find(query: String): CityPlace? {
        val key = normalize(query)
        if (key.length < 2) return null
        return findExact(query) ?: entries.firstOrNull { (_, aliases) ->
            aliases.any { alias ->
                val aliasKey = normalize(alias)
                key.length >= 3 && aliasKey.startsWith(key)
            }
        }?.first
    }

    internal fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT)
            .replace('ي', 'ی')
            .replace('ى', 'ی')
            .replace('ك', 'ک')
            .replace("‌", "")
            .replace(Regex("[\\s\\-_'’]"), "")
}

data class HourForecast(
    val time: String,
    val temperature: Double,
    val rainProbability: Int,
    val weatherCode: Int,
    val precipitationMm: Double? = null
)

data class DayForecast(
    val date: String,
    val minTemperature: Double,
    val maxTemperature: Double,
    val rainProbability: Int,
    val weatherCode: Int,
    val uvIndex: Double,
    val sunrise: String,
    val sunset: String,
    val precipitationSumMm: Double? = null,
    val rainSumMm: Double? = null,
    val showersSumMm: Double? = null,
    val precipitationHours: Double? = null
) {
    fun label(languageCode: String = "fa"): String = try {
        LocalDate.parse(date).dayOfWeek.getDisplayName(TextStyle.FULL, AppLanguage.locale(languageCode))
    } catch (_: Exception) {
        date
    }
}

data class WeatherSnapshot(
    val city: CityPlace,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windSpeed: Double,
    val pressure: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val currentTime: String,
    val airQuality: Int?,
    val hourly: List<HourForecast>,
    val daily: List<DayForecast>,
    val currentPrecipitationMm: Double? = null,
    val currentPrecipitationIntervalSeconds: Int? = null,
    val fetchedAt: Long = System.currentTimeMillis(),
    val timezone: String = java.time.ZoneId.systemDefault().id
) {
    val nextSixHourRain: Pair<Int, String?>
        get() {
            val peak = nextSixHours().maxByOrNull { it.rainProbability }
            return (peak?.rainProbability ?: 0) to peak?.time
        }

    fun next24Hours(): List<HourForecast> {
        if (hourly.isEmpty()) return emptyList()
        val hourKey = currentTime.take(13)
        val start = hourly.indexOfFirst { it.time.take(13) >= hourKey }.let { if (it < 0) 0 else it }
        return hourly.drop(start).take(24)
    }

    fun nextSixHours(): List<HourForecast> = next24Hours().take(6)

    fun toJson(): JSONObject {
        val hourlyArray = JSONArray()
        hourly.forEach {
            hourlyArray.put(JSONObject()
                .put("time", it.time)
                .put("temperature", it.temperature)
                .put("rainProbability", it.rainProbability)
                .put("weatherCode", it.weatherCode)
                .put("precipitationMm", it.precipitationMm ?: JSONObject.NULL))
        }
        val dailyArray = JSONArray()
        daily.forEach {
            dailyArray.put(JSONObject()
                .put("date", it.date)
                .put("minTemperature", it.minTemperature)
                .put("maxTemperature", it.maxTemperature)
                .put("rainProbability", it.rainProbability)
                .put("weatherCode", it.weatherCode)
                .put("uvIndex", it.uvIndex)
                .put("sunrise", it.sunrise)
                .put("sunset", it.sunset)
                .put("precipitationSumMm", it.precipitationSumMm ?: JSONObject.NULL)
                .put("rainSumMm", it.rainSumMm ?: JSONObject.NULL)
                .put("showersSumMm", it.showersSumMm ?: JSONObject.NULL)
                .put("precipitationHours", it.precipitationHours ?: JSONObject.NULL))
        }
        return JSONObject()
            .put("city", city.name)
            .put("region", city.region)
            .put("country", city.country)
            .put("latitude", city.latitude)
            .put("longitude", city.longitude)
            .put("temperature", temperature)
            .put("feelsLike", feelsLike)
            .put("humidity", humidity)
            .put("windSpeed", windSpeed)
            .put("pressure", pressure)
            .put("weatherCode", weatherCode)
            .put("isDay", isDay)
            .put("currentTime", currentTime)
            .put("airQuality", airQuality ?: JSONObject.NULL)
            .put("currentPrecipitationMm", currentPrecipitationMm ?: JSONObject.NULL)
            .put("currentPrecipitationIntervalSeconds", currentPrecipitationIntervalSeconds ?: JSONObject.NULL)
            .put("timezone", timezone)
            .put("hourly", hourlyArray)
            .put("daily", dailyArray)
            .put("fetchedAt", fetchedAt)
    }

    companion object {
        fun fromJson(json: JSONObject): WeatherSnapshot {
            val city = CityPlace(
                name = json.optString("city", "پیرانشهر"),
                region = json.optString("region"),
                country = json.optString("country"),
                latitude = json.optDouble("latitude", 36.6959),
                longitude = json.optDouble("longitude", 45.1413)
            )
            val hourlyJson = json.optJSONArray("hourly") ?: JSONArray()
            val hourly = (0 until hourlyJson.length()).mapNotNull { index ->
                val item = hourlyJson.optJSONObject(index) ?: return@mapNotNull null
                HourForecast(
                    item.optString("time"),
                    item.optDouble("temperature", 0.0),
                    item.optInt("rainProbability").coerceIn(0, 100),
                    item.optInt("weatherCode"),
                    item.optionalFiniteDouble("precipitationMm")?.coerceAtLeast(0.0)
                )
            }
            val dailyJson = json.optJSONArray("daily") ?: JSONArray()
            val daily = (0 until dailyJson.length()).mapNotNull { index ->
                val item = dailyJson.optJSONObject(index) ?: return@mapNotNull null
                DayForecast(
                    item.optString("date"),
                    item.optDouble("minTemperature", 0.0),
                    item.optDouble("maxTemperature", 0.0),
                    item.optInt("rainProbability").coerceIn(0, 100),
                    item.optInt("weatherCode"),
                    item.optDouble("uvIndex", 0.0),
                    item.optString("sunrise"),
                    item.optString("sunset"),
                    item.optionalFiniteDouble("precipitationSumMm")?.coerceAtLeast(0.0),
                    item.optionalFiniteDouble("rainSumMm")?.coerceAtLeast(0.0),
                    item.optionalFiniteDouble("showersSumMm")?.coerceAtLeast(0.0),
                    item.optionalFiniteDouble("precipitationHours")?.coerceIn(0.0, 24.0)
                )
            }
            val aqiValue = json.opt("airQuality")
            val currentPrecipitationValue = json.opt("currentPrecipitationMm")
            val currentIntervalValue = json.opt("currentPrecipitationIntervalSeconds")
            val currentPrecipitation = (currentPrecipitationValue as? Number)?.toDouble()
                ?.takeIf { it.isFinite() && it >= 0.0 }
            val currentInterval = (currentIntervalValue as? Number)?.toInt()
                ?.takeIf { it > 0 }
            return WeatherSnapshot(
                city = city,
                temperature = json.optDouble("temperature"),
                feelsLike = json.optDouble("feelsLike", json.optDouble("temperature")),
                humidity = json.optInt("humidity"),
                windSpeed = json.optDouble("windSpeed"),
                pressure = json.optDouble("pressure"),
                weatherCode = json.optInt("weatherCode"),
                isDay = json.optBoolean("isDay", true),
                currentTime = json.optString("currentTime"),
                airQuality = if (aqiValue == null || aqiValue == JSONObject.NULL) null else (aqiValue as? Number)?.toInt(),
                hourly = hourly,
                daily = daily,
                currentPrecipitationMm = currentPrecipitation,
                currentPrecipitationIntervalSeconds = currentInterval,
                fetchedAt = json.optLong("fetchedAt", System.currentTimeMillis()),
                timezone = json.optString("timezone").takeIf { it.isNotBlank() } ?: java.time.ZoneId.systemDefault().id
            )
        }
    }
}

fun weatherIcon(code: Int): String = when (code) {
    0 -> "☀️"
    1 -> "🌤️"
    2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    51, 53, 55 -> "🌦️"
    56, 57, 61, 63, 65, 66, 67 -> "🌧️"
    71, 73 -> "🌨️"
    75, 77, 85, 86 -> "❄️"
    80 -> "🌦️"
    81, 82 -> "🌧️"
    95, 96, 99 -> "⛈️"
    else -> "🌡️"
}

fun weatherDescription(code: Int, languageCode: String = "fa"): String =
    AppLanguage.weatherDescription(code, languageCode)

data class WeatherPalette(val top: androidx.compose.ui.graphics.Color, val bottom: androidx.compose.ui.graphics.Color)

fun weatherPalette(code: Int, isDay: Boolean): WeatherPalette {
    val kind = when (code) {
        0, 1 -> "clear"
        2 -> "partly"
        3, 45, 48 -> "cloud"
        in 51..67, in 80..82 -> "rain"
        in 71..77, 85, 86 -> "snow"
        else -> "storm"
    }
    val values = when (kind) {
        "clear" -> if (isDay) 0xFF23374B to 0xFF1B2C40 else 0xFF101A2B to 0xFF17263A
        "partly" -> if (isDay) 0xFF27394B to 0xFF1F3043 else 0xFF111C2D to 0xFF1A2A3F
        "cloud" -> if (isDay) 0xFF303B4A to 0xFF252F3F else 0xFF121A28 to 0xFF202C3E
        "rain" -> if (isDay) 0xFF21364A to 0xFF1A2C40 else 0xFF0D1726 to 0xFF17263A
        "snow" -> if (isDay) 0xFF2C4154 to 0xFF20354A else 0xFF142033 to 0xFF22344B
        else -> if (isDay) 0xFF262D43 to 0xFF1D2940 else 0xFF0D1323 to 0xFF181C31
    }
    return WeatherPalette(
        androidx.compose.ui.graphics.Color(values.first),
        androidx.compose.ui.graphics.Color(values.second)
    )
}
