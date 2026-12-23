package com.example.weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

object WeatherApi {
    private const val MAX_RESPONSE_CHARS = 2 * 1024 * 1024
    suspend fun fetch(city: CityPlace): WeatherSnapshot = withContext(Dispatchers.IO) {
        val forecastUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,pressure_msl,is_day,precipitation,rain,showers" +
            "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,uv_index_max,sunrise,sunset,precipitation_probability_max,precipitation_sum,rain_sum,showers_sum,precipitation_hours" +
            "&timezone=auto&forecast_days=7"

        // Fetch the baseline and independent data sources concurrently.
        val forecastRequest = async { requestJsonCancellable(forecastUrl) }
        val usePiranshahrBlend = PiranshahrForecastBlend.isPiranshahr(city)
        val iconModelRequest = if (usePiranshahrBlend) async {
            optionalRequest {
                requestJsonCancellable("$forecastUrl&models=icon_global", connectTimeoutMs = 5_000, readTimeoutMs = 7_000)
            }
        } else null
        val ecmwfModelRequest = if (usePiranshahrBlend) async {
            optionalRequest {
                requestJsonCancellable("$forecastUrl&models=ecmwf_ifs025", connectTimeoutMs = 5_000, readTimeoutMs = 7_000)
            }
        } else null
        val airQualityRequest = async {
            optionalRequest {
                requestJsonCancellable(
                    "https://air-quality-api.open-meteo.com/v1/air-quality" +
                        "?latitude=${city.latitude}&longitude=${city.longitude}&current=european_aqi&timezone=auto"
                ).getJSONObject("current").optDouble("european_aqi")
                    .takeIf { it.isFinite() }?.roundToInt()
            }
        }
        val json = forecastRequest.await()
        val aqi = airQualityRequest.await()
        val iconModelJson = iconModelRequest?.await()
        val ecmwfModelJson = ecmwfModelRequest?.await()
        val current = json.getJSONObject("current")
        val currentPrecipitationMm = current.optDouble("precipitation", Double.NaN)
            .takeIf { it.isFinite() && it >= 0.0 }
        val currentPrecipitationIntervalSeconds = current.optInt("interval", 0)
            .takeIf { it > 0 }
        val reportedWeatherCode = current.optInt("weather_code", -1)
        require(reportedWeatherCode in 0..99) { "کد وضعیت هوای فعلی در پاسخ سرویس معتبر نیست" }
        val currentHumidity = current.optDouble("relative_humidity_2m", Double.NaN)
        val currentWindSpeed = current.optDouble("wind_speed_10m", Double.NaN)
        val currentPressure = current.optDouble("pressure_msl", Double.NaN)
        require(currentHumidity.isFinite()) { "رطوبت فعلی در پاسخ سرویس معتبر نیست" }
        require(currentWindSpeed.isFinite() && currentWindSpeed >= 0.0) { "سرعت باد فعلی در پاسخ سرویس معتبر نیست" }
        require(currentPressure.isFinite()) { "فشار فعلی در پاسخ سرویس معتبر نیست" }
        val recentRainMm = current.optDouble("rain", 0.0).coerceAtLeast(0.0) +
            current.optDouble("showers", 0.0).coerceAtLeast(0.0)
        // Prefer recent measured precipitation over a clear/cloudy code when the model disagrees.
        val weatherCode = if (reportedWeatherCode in 0..3 || reportedWeatherCode == 45 || reportedWeatherCode == 48) {
            when {
                recentRainMm >= 2.0 -> 65
                recentRainMm >= 0.5 -> 63
                recentRainMm >= 0.1 -> 61
                else -> reportedWeatherCode
            }
        } else reportedWeatherCode
        val hourlyJson = json.getJSONObject("hourly")
        val dailyJson = json.getJSONObject("daily")

        val times = hourlyJson.optJSONArray("time") ?: JSONArray()
        val temperatures = hourlyJson.optJSONArray("temperature_2m") ?: JSONArray()
        val probabilities = hourlyJson.optJSONArray("precipitation_probability") ?: JSONArray()
        val precipitation = hourlyJson.optJSONArray("precipitation") ?: JSONArray()
        val codes = hourlyJson.optJSONArray("weather_code") ?: JSONArray()
        // Missing provider values must not be presented as plausible zero forecasts.
        val hourly = (0 until times.length()).mapNotNull { index ->
            val time = times.optString(index).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val temperature = temperatures.finiteDoubleAt(index) ?: return@mapNotNull null
            val probability = probabilities.finiteDoubleAt(index) ?: return@mapNotNull null
            val code = codes.finiteDoubleAt(index)?.roundToInt() ?: return@mapNotNull null
            val precipitationMm = precipitation.finiteDoubleAt(index)?.coerceAtLeast(0.0)
            HourForecast(time, temperature, probability.roundToInt().coerceIn(0, 100), code, precipitationMm)
        }

        val dayTimes = dailyJson.optJSONArray("time") ?: JSONArray()
        val minTemps = dailyJson.optJSONArray("temperature_2m_min") ?: JSONArray()
        val maxTemps = dailyJson.optJSONArray("temperature_2m_max") ?: JSONArray()
        val dayProbabilities = dailyJson.optJSONArray("precipitation_probability_max") ?: JSONArray()
        val dayCodes = dailyJson.optJSONArray("weather_code") ?: JSONArray()
        val uv = dailyJson.optJSONArray("uv_index_max") ?: JSONArray()
        val sunrises = dailyJson.optJSONArray("sunrise") ?: JSONArray()
        val sunsets = dailyJson.optJSONArray("sunset") ?: JSONArray()
        val precipitationSums = dailyJson.optJSONArray("precipitation_sum") ?: JSONArray()
        val rainSums = dailyJson.optJSONArray("rain_sum") ?: JSONArray()
        val showersSums = dailyJson.optJSONArray("showers_sum") ?: JSONArray()
        val precipitationHours = dailyJson.optJSONArray("precipitation_hours") ?: JSONArray()
        // Required daily fields must be finite; optional precipitation totals can be absent.
        val daily = (0 until dayTimes.length()).mapNotNull { index ->
            val date = dayTimes.optString(index).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val minTemperature = minTemps.finiteDoubleAt(index) ?: return@mapNotNull null
            val maxTemperature = maxTemps.finiteDoubleAt(index) ?: return@mapNotNull null
            val probability = dayProbabilities.finiteDoubleAt(index) ?: return@mapNotNull null
            val code = dayCodes.finiteDoubleAt(index)?.roundToInt() ?: return@mapNotNull null
            val uvIndex = uv.finiteDoubleAt(index) ?: return@mapNotNull null
            val sunrise = sunrises.optString(index).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sunset = sunsets.optString(index).takeIf { it.isNotBlank() } ?: return@mapNotNull null
            DayForecast(
                date = date,
                minTemperature = minTemperature,
                maxTemperature = maxTemperature,
                rainProbability = probability.roundToInt().coerceIn(0, 100),
                weatherCode = code,
                uvIndex = uvIndex,
                sunrise = sunrise,
                sunset = sunset,
                precipitationSumMm = precipitationSums.finiteDoubleAt(index)?.coerceAtLeast(0.0),
                rainSumMm = rainSums.finiteDoubleAt(index)?.coerceAtLeast(0.0),
                showersSumMm = showersSums.finiteDoubleAt(index)?.coerceAtLeast(0.0),
                precipitationHours = precipitationHours.finiteDoubleAt(index)?.coerceIn(0.0, 24.0)
            )
        }

        val adjustedDaily = if (usePiranshahrBlend) {
            PiranshahrForecastBlend.apply(
                bestMatch = daily,
                iconDaily = parseModelDailyValues(iconModelJson),
                ecmwfDaily = parseModelDailyValues(ecmwfModelJson)
            )
        } else daily

        val currentTemperature = current.optDouble("temperature_2m", Double.NaN)
        require(currentTemperature.isFinite()) { "دمای فعلی در پاسخ سرویس معتبر نیست" }
        require(hourly.isNotEmpty()) { "پیش‌بینی ساعتی معتبر از سرویس دریافت نشد" }
        require(daily.isNotEmpty()) { "پیش‌بینی روزانه معتبر از سرویس دریافت نشد" }
        val currentTime = current.optString("time").takeIf { it.isNotBlank() }
            ?: throw IOException("زمان محلی فعلی در پاسخ سرویس موجود نیست")

        val snapshot = WeatherSnapshot(
            city = city,
            temperature = currentTemperature,
            feelsLike = current.optDouble("apparent_temperature", currentTemperature).let {
                if (it.isFinite()) it else currentTemperature
            },
            humidity = currentHumidity.roundToInt().coerceIn(0, 100),
            windSpeed = currentWindSpeed,
            pressure = currentPressure,
            weatherCode = weatherCode,
            isDay = current.optInt("is_day", 1) == 1,
            currentTime = currentTime,
            airQuality = aqi,
            hourly = hourly,
            daily = adjustedDaily,
            currentPrecipitationMm = currentPrecipitationMm,
            currentPrecipitationIntervalSeconds = currentPrecipitationIntervalSeconds,
            timezone = json.optString("timezone").takeIf { it.isNotBlank() } ?: java.util.TimeZone.getDefault().id
        )
        snapshot
    }

    suspend fun searchCities(query: String, preferredLanguage: String = "fa"): List<CityPlace> = withContext(Dispatchers.IO) {
        val normalized = query.trim().take(80)
        if (normalized.length < 2) return@withContext emptyList()
        // Exact known aliases return immediately, so common local cities do not depend on geocoding uptime.
        KnownCitySearch.findExact(normalized)?.let { return@withContext listOf(it) }
        val queryKey = normalizeCitySearchText(normalized)
        val knownCity = KnownCitySearch.find(normalized)
        val languages = geocodingSearchLanguages(preferredLanguage)
        val merged = LinkedHashMap<String, CityPlace>()
        knownCity?.let { merged[it.cacheKey] = it }
        var hadSuccess = false
        var lastFailure: Exception? = null
        for (language in languages) {
            val encoded = URLEncoder.encode(normalized, "UTF-8")
            val response = try {
                requestJsonCancellable(
                    "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=100&language=$language&format=json",
                    connectTimeoutMs = 5_000,
                    readTimeoutMs = 7_000
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (lastFailure == null) lastFailure = error
                continue
            }
            hadSuccess = true
            val results = response.optJSONArray("results") ?: JSONArray()
            for (index in 0 until results.length()) {
                val item = results.optJSONObject(index) ?: continue
                val lat = item.optDouble("latitude", Double.NaN)
                val lon = item.optDouble("longitude", Double.NaN)
                val name = item.optString("name").trim()
                if (name.isBlank() || !lat.isFinite() || !lon.isFinite()) continue
                val place = CityPlace(name, item.optString("admin1"), item.optString("country"), lat, lon)
                val old = merged[place.cacheKey]
                if (old == null || (old.name.none { it.code in 0x0600..0x06FF } && name.any { it.code in 0x0600..0x06FF })) {
                    merged[place.cacheKey] = place
                }
            }
            // The second language is only a fallback when the preferred search is empty.
            if (results.length() > 0) break
        }
        if (!hadSuccess && knownCity == null) {
            throw IOException("جستجوی شهرها در دسترس نیست", lastFailure)
        }
        merged.values
            .sortedWith(compareByDescending<CityPlace> { place ->
                val nameKey = normalizeCitySearchText(place.name)
                when {
                    knownCity?.cacheKey == place.cacheKey -> 1000
                    nameKey == queryKey -> 100
                    nameKey.startsWith(queryKey) -> 50
                    nameKey.contains(queryKey) -> 10
                    else -> 0
                }
            })
            .take(100)
    }

    private fun normalizeCitySearchText(value: String): String = KnownCitySearch.normalize(value)

    private suspend fun <T> optionalRequest(block: suspend () -> T): T? {
        return try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun parseModelDailyValues(json: JSONObject?): Map<String, ModelDailyValues> {
        val daily = json?.optJSONObject("daily") ?: return emptyMap()
        val times = daily.optJSONArray("time") ?: return emptyMap()
        val minTemps = daily.optJSONArray("temperature_2m_min") ?: JSONArray()
        val maxTemps = daily.optJSONArray("temperature_2m_max") ?: JSONArray()
        val rainProbabilities = daily.optJSONArray("precipitation_probability_max") ?: JSONArray()
        val weatherCodes = daily.optJSONArray("weather_code") ?: JSONArray()
        val precipitationSums = daily.optJSONArray("precipitation_sum") ?: JSONArray()
        val rainSums = daily.optJSONArray("rain_sum") ?: JSONArray()
        val showersSums = daily.optJSONArray("showers_sum") ?: JSONArray()
        val precipitationHours = daily.optJSONArray("precipitation_hours") ?: JSONArray()

        return buildMap {
            for (index in 0 until times.length()) {
                val date = times.optString(index).takeIf { it.isNotBlank() } ?: continue
                put(
                    date,
                    ModelDailyValues(
                        minTemperature = nullableDouble(minTemps, index),
                        maxTemperature = nullableDouble(maxTemps, index),
                        rainProbability = nullableDouble(rainProbabilities, index)?.roundToInt()?.coerceIn(0, 100),
                        weatherCode = nullableDouble(weatherCodes, index)?.roundToInt(),
                        precipitationSumMm = nullableDouble(precipitationSums, index)?.coerceAtLeast(0.0),
                        rainSumMm = nullableDouble(rainSums, index)?.coerceAtLeast(0.0),
                        showersSumMm = nullableDouble(showersSums, index)?.coerceAtLeast(0.0),
                        precipitationHours = nullableDouble(precipitationHours, index)?.coerceIn(0.0, 24.0)
                    )
                )
            }
        }
    }

    private fun nullableDouble(values: JSONArray, index: Int): Double? {
        if (index !in 0 until values.length() || values.isNull(index)) return null
        return runCatching { values.optDouble(index, Double.NaN) }.getOrNull()?.takeIf { it.isFinite() }
    }

    suspend fun reverseGeocode(latitude: Double, longitude: Double, preferredLanguage: String = "fa"): CityPlace = withContext(Dispatchers.IO) {
        val url = "https://api.bigdatacloud.net/data/reverse-geocode-client" +
            "?latitude=$latitude&longitude=$longitude&localityLanguage=${AppLanguage.apiLanguage(preferredLanguage)}"
        val result = requestJsonCancellable(url)
        val name = sequenceOf(
            result.optString("city"),
            result.optString("locality"),
            result.optString("principalSubdivision")
        ).firstOrNull { it.isNotBlank() } ?: "موقعیت من"
        CityPlace(
            name = name,
            region = result.optString("principalSubdivision"),
            country = result.optString("countryName"),
            latitude = latitude,
            longitude = longitude
        )
    }

    private fun requestJson(
        address: String,
        connectTimeoutMs: Int = 12_000,
        readTimeoutMs: Int = 18_000
    ): JSONObject {
        val connection = openJsonConnection(address, connectTimeoutMs, readTimeoutMs)
        return try {
            readJsonResponse(connection)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Executes a blocking HttpURLConnection request on Dispatchers.IO and disconnects it
     * immediately when the awaiting coroutine is cancelled (for example, when search text changes).
     */
    internal suspend fun requestJsonCancellable(
        address: String,
        connectTimeoutMs: Int = 12_000,
        readTimeoutMs: Int = 18_000
    ): JSONObject = suspendCancellableCoroutine { continuation ->
        val activeConnection = AtomicReference<HttpURLConnection?>(null)
        continuation.invokeOnCancellation {
            activeConnection.getAndSet(null)?.disconnect()
        }
        Dispatchers.IO.dispatch(continuation.context, Runnable {
            if (!continuation.isActive) return@Runnable
            var connection: HttpURLConnection? = null
            try {
                connection = openJsonConnection(address, connectTimeoutMs, readTimeoutMs)
                activeConnection.set(connection)
                if (!continuation.isActive) {
                    activeConnection.compareAndSet(connection, null)
                    connection.disconnect()
                    return@Runnable
                }
                val result = readJsonResponse(connection)
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(result))
                }
            } catch (error: Throwable) {
                if (continuation.isActive) {
                    continuation.resumeWith(Result.failure(error))
                }
            } finally {
                connection?.let {
                    activeConnection.compareAndSet(it, null)
                    it.disconnect()
                }
            }
        })
    }

    private fun openJsonConnection(
        address: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "QandilNative/${BuildConfig.VERSION_NAME}")
        return connection
    }

    private fun readJsonResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                val output = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (output.length + count > MAX_RESPONSE_CHARS) {
                        throw IOException("پاسخ سرور بیش از حد بزرگ است")
                    }
                    output.append(buffer, 0, count)
                }
                output.toString()
            }
        }.orEmpty()
        if (body.isBlank()) throw IOException("پاسخ خالی از سرور دریافت شد")
        if (status !in 200..299) throw IOException("HTTP $status")
        return JSONObject(body)
    }
}

/** Primary geocoding language plus at most one fallback; Sorani uses the Persian API locale. */
internal fun geocodingSearchLanguages(preferredLanguage: String): List<String> {
    val preferred = AppLanguage.apiLanguage(preferredLanguage).ifBlank { "en" }
    val fallback = if (preferred == "en") "fa" else "en"
    return listOf(preferred, fallback).distinct()
}

/** Returns only finite JSON numbers; missing, null, and malformed values stay missing. */
internal fun JSONArray.finiteDoubleAt(index: Int): Double? {
    if (index !in 0 until length() || isNull(index)) return null
    return runCatching { optDouble(index, Double.NaN) }.getOrNull()?.takeIf { it.isFinite() }
}
