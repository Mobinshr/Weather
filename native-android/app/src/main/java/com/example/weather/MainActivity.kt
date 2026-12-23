package com.example.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Network
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val DEFAULT_REFRESH_INTERVAL_MINUTES = 5
private const val DEFAULT_RAIN_ALERT_THRESHOLD = 60
private const val MAX_MANAGED_CITIES = 12
private const val RAIN_WINDOW_HOURS = 6

internal object NumberDisplay {
    @Volatile
    var usePersianDigits: Boolean = true

    @Volatile
    var use24HourClock: Boolean = true
}

private data class CustomizationSetting(
    val group: String,
    val key: String,
    val title: String,
    val description: String
)

private val LAYOUT_SETTINGS = listOf(
    CustomizationSetting("چیدمان صفحه اصلی", "showWeeklyForecast", "پیش‌بینی روزهای آینده", "نمایش پیش‌بینی هفتگی"),
    CustomizationSetting("چیدمان صفحه اصلی", "showWeatherStats", "اطلاعات تکمیلی هوا", "نمایش رطوبت، باد، فشار و شاخص‌های هوا"),
    CustomizationSetting("چیدمان صفحه اصلی", "showHourlyForecast", "پیش‌بینی ساعتی", "نمایش نوار ۲۴ ساعت آینده"),
    CustomizationSetting("چیدمان صفحه اصلی", "showTemperatureChart", "نمودار دمای ۲۴ ساعت", "نمایش روند تغییرات دما"),
    CustomizationSetting("چیدمان صفحه اصلی", "showPrecipitationChart", "نمودار بارش ۲۴ ساعت", "نمایش مقدار بارش در ساعت‌های آینده"),
    CustomizationSetting("چیدمان صفحه اصلی", "showSunPath", "مسیر طلوع و غروب", "نمایش جایگاه فعلی خورشید روی مسیر روز")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!showCrashReportIfAvailable { showWeatherContent() }) {
            showWeatherContent()
        }
    }

    private fun showWeatherContent() {
        setContent { MaterialTheme { QandilWeatherApp() } }
    }
}

@Composable
private fun QandilWeatherApp() {
    val context = LocalContext.current
    val repository = remember { WeatherRepository(context) }
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(repository.loadSavedCity()) }
    val savedCities = remember { mutableStateListOf<CityPlace>().apply { addAll(repository.loadManagedCities()) } }
    var activeScreen by remember { mutableStateOf("home") }
    var menuVisible by remember { mutableStateOf(false) }
    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("در حال آماده‌سازی") }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<CityPlace>>(emptyList()) }
    val displayPreferences = remember {
        context.getSharedPreferences("qandil_native", Context.MODE_PRIVATE)
    }
    var persianDigits by remember {
        val savedPreference = displayPreferences.getBoolean("persian_digits", true)
        NumberDisplay.usePersianDigits = savedPreference
        mutableStateOf(savedPreference)
    }
    var use24Hour by remember {
        val saved = displayPreferences.getBoolean("use_24_hour_clock", true)
        NumberDisplay.use24HourClock = saved
        mutableStateOf(saved)
    }
    var languageCode by remember {
        val saved = displayPreferences.getString("app_language", "fa") ?: "fa"
        AppLanguage.currentLanguage = saved
        mutableStateOf(saved)
    }
    var themeMode by remember { mutableStateOf(displayPreferences.getString("theme_mode", "weather") ?: "weather") }
    var textScale by remember { mutableStateOf(displayPreferences.getFloat("text_scale", 1.0f).coerceIn(0.9f, 1.1f)) }
    var temperatureUnit by remember { mutableStateOf(displayPreferences.getString("temperature_unit", "c") ?: "c") }
    var windUnit by remember { mutableStateOf(displayPreferences.getString("wind_unit", "kmh") ?: "kmh") }
    var precipitationUnit by remember { mutableStateOf(displayPreferences.getString("precipitation_unit", "mm") ?: "mm") }
    var pressureUnit by remember { mutableStateOf(displayPreferences.getString("pressure_unit", "hpa") ?: "hpa") }
    var refreshIntervalMinutes by remember {
        mutableStateOf(displayPreferences.getInt("refresh_interval_minutes", DEFAULT_REFRESH_INTERVAL_MINUTES).coerceIn(5, 30))
    }
    var rainAlertThreshold by remember {
        mutableStateOf(displayPreferences.getInt("rain_alert_threshold", DEFAULT_RAIN_ALERT_THRESHOLD).coerceIn(30, 90))
    }
    val personalization = remember {
        mutableStateMapOf<String, Boolean>().apply {
            LAYOUT_SETTINGS.forEach { setting ->
                this[setting.key] = displayPreferences.getBoolean(setting.key, true)
            }
        }
    }
    var refreshKey by remember { mutableStateOf(0) }
    var notificationsEnabled by remember { mutableStateOf(repository.notificationsEnabled()) }
    var isOnline by remember { mutableStateOf(hasInternet(context)) }
    var statusClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var searchGeneration by remember { mutableStateOf(0) }
    val refreshIntervalMs = refreshIntervalMinutes.toLong() * 60_000L
    var nextRefreshAt by remember { mutableStateOf(System.currentTimeMillis() + refreshIntervalMs) }
    val weatherPalette = weatherPalette(weather?.weatherCode ?: 0, weather?.isDay ?: true)
    val palette = when (themeMode) {
        "ocean" -> WeatherPalette(Color(0xFF10283E), Color(0xFF1D4563))
        "violet" -> WeatherPalette(Color(0xFF211C38), Color(0xFF382B56))
        else -> weatherPalette
    }

    val onAddManagedCity: (CityPlace) -> String = { selected ->
        when {
            savedCities.any { it.cacheKey == selected.cacheKey } -> "این شهر قبلاً به فهرست اضافه شده است."
            savedCities.size >= MAX_MANAGED_CITIES -> "حداکثر ۱۲ شهر قابل ذخیره است."
            else -> {
                savedCities.add(selected)
                repository.saveManagedCities(savedCities.toList())
                "شهر «" + selected.name + "» به فهرست اضافه شد."
            }
        }
    }
    val onSelectManagedCity: (CityPlace) -> Unit = { selected ->
        if (savedCities.none { it.cacheKey == selected.cacheKey } && savedCities.size < MAX_MANAGED_CITIES) {
            savedCities.add(selected)
            repository.saveManagedCities(savedCities.toList())
        }
        city = selected
        repository.saveCity(selected)
        query = ""
        suggestions = emptyList()
        menuVisible = false
        activeScreen = "home"
    }
    val onRemoveManagedCity: (CityPlace) -> Unit = { selected ->
        if (savedCities.size > 1) {
            val wasCurrent = city.cacheKey == selected.cacheKey
            savedCities.removeAll { it.cacheKey == selected.cacheKey }
            repository.saveManagedCities(savedCities.toList())
            if (wasCurrent) {
                city = savedCities.first()
                repository.saveCity(city)
            }
        }
    }

    SideEffect {
        NumberDisplay.usePersianDigits = persianDigits
        NumberDisplay.use24HourClock = use24Hour
        AppLanguage.currentLanguage = languageCode
        (context as? ComponentActivity)?.window?.let { window ->
            window.statusBarColor = palette.top.toArgbInt()
            window.navigationBarColor = palette.bottom.toArgbInt()
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            requestLastOrCurrentLocation(context,
                onLocation = { lat, lon ->
                    scope.launch {
                        status = "در حال تشخیص شهر…"
                        try {
                            onSelectManagedCity(WeatherApi.reverseGeocode(lat, lon, languageCode))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            status = "شهر پیدا شد؛ دریافت نام آن ممکن نشد"
                        }
                    }
                },
                onFailure = { status = "موقعیت GPS در دسترس نیست؛ دوباره تلاش کن" }
            )
        } else status = "مجوز موقعیت مکانی داده نشد"
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
        repository.setNotificationsEnabled(granted)
        status = if (granted) "اعلان بارش فعال شد" else "مجوز اعلان داده نشد"
        if (granted) {
            scheduleRainMonitoring(context)
            weather?.let { sendRainNotifications(context, it) }
        } else {
            cancelRainMonitoring(context)
        }
    }

    LaunchedEffect(Unit) {
        if (notificationsEnabled) scheduleRainMonitoring(context)
    }

    // Only update the data-freshness clock while the city manager is visible.
    // The old five-second polling invalidated the entire home screen repeatedly.
    LaunchedEffect(activeScreen) {
        if (activeScreen == "cities") {
            while (true) {
                statusClockMs = System.currentTimeMillis()
                delay(30_000L)
            }
        }
    }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val handler = Handler(Looper.getMainLooper())
        var disposed = false
        var wasOnline = hasInternet(context)

        fun syncConnectivity() {
            handler.post {
                if (disposed) return@post
                val online = hasInternet(context)
                if (online != wasOnline) {
                    val reconnected = online && !wasOnline
                    wasOnline = online
                    isOnline = online
                    if (reconnected) {
                        status = "اتصال برقرار شد؛ در حال دریافت داده‌های تازه…"
                        refreshKey++
                    }
                }
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = syncConnectivity()
            override fun onLost(network: Network) = syncConnectivity()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                syncConnectivity()
        }

        isOnline = wasOnline
        runCatching { manager.registerDefaultNetworkCallback(callback) }
        syncConnectivity()

        onDispose {
            disposed = true
            runCatching { manager.unregisterNetworkCallback(callback) }
            handler.removeCallbacksAndMessages(null)
        }
    }

    LaunchedEffect(city.cacheKey, refreshKey) {
        nextRefreshAt = System.currentTimeMillis() + refreshIntervalMs
        loading = true
        status = if (weather?.city?.cacheKey == city.cacheKey) "در حال تازه‌سازی اطلاعات…" else "در حال دریافت اطلاعات…"
        error = null
        isOnline = hasInternet(context)
        repository.saveCity(city)
        try {
            val loaded = repository.loadWeather(city, forceRefresh = refreshKey > 0)
            currentCoroutineContext().ensureActive()
            weather = loaded
            val age = (System.currentTimeMillis() - loaded.fetchedAt).coerceAtLeast(0L)
            val networkAvailable = hasInternet(context)
            isOnline = networkAvailable
            status = when {
                !networkAvailable -> "نمایش اطلاعات ذخیره‌شده · آفلاین"
                age > refreshIntervalMs -> "داده تازه دریافت نشد؛ نمایش آخرین اطلاعات ذخیره‌شده"
                else -> "داده‌ها به‌روز هستند"
            }
            if (notificationsEnabled) sendRainNotifications(context, loaded)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            error = exception.message ?: "دریافت اطلاعات آب‌وهوا ناموفق بود"
            status = "اتصال برقرار نشد"
        } finally {
            if (currentCoroutineContext().isActive) {
                loading = false
                isOnline = hasInternet(context)
                nextRefreshAt = System.currentTimeMillis() + refreshIntervalMs
            }
        }
    }

    LaunchedEffect(refreshIntervalMinutes) {
        nextRefreshAt = System.currentTimeMillis() + refreshIntervalMs
    }

    LaunchedEffect(nextRefreshAt) {
        val wait = (nextRefreshAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
        delay(wait)
        refreshKey++
    }

    LaunchedEffect(query, languageCode) {
        val clean = query.trim()
        val searchLanguage = languageCode
        val requestGeneration = searchGeneration
        suggestions = emptyList()
        if (clean.length >= 2) {
            delay(350)
            val results = try {
                WeatherApi.searchCities(clean, searchLanguage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            if (
                requestGeneration == searchGeneration &&
                query.trim() == clean &&
                languageCode == searchLanguage
            ) {
                suggestions = results
            }
        }
    }

    val data = weather?.takeIf { it.city.cacheKey == city.cacheKey }
    val rainInfo = data?.nextSixHourRain
    val nextRainProbability = rainInfo?.first ?: 0
    val nextRainTime = rainInfo?.second
    val todayRain = data?.daily?.firstOrNull()?.rainProbability ?: 0
    val onLocation: () -> Unit = {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            requestLastOrCurrentLocation(context,
                onLocation = { lat, lon ->
                    scope.launch {
                        try {
                            onSelectManagedCity(WeatherApi.reverseGeocode(lat, lon, languageCode))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            status = "نام شهر از موقعیت پیدا نشد"
                        }
                    }
                },
                onFailure = { status = "موقعیت GPS در دسترس نیست" }
            )
        } else {
            locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
    val onNotifications: (Boolean) -> Unit = { enable ->
        if (!enable) {
            notificationsEnabled = false
            repository.setNotificationsEnabled(false)
            cancelRainMonitoring(context)
            status = "اعلان‌ها خاموش شد"
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsEnabled = true
            repository.setNotificationsEnabled(true)
            scheduleRainMonitoring(context)
            status = "اعلان بارش فعال شد"
            data?.let { sendRainNotifications(context, it) }
        }
        Unit
    }
    val onOptionChange: (String, Boolean) -> Unit = { key, enabled ->
        personalization[key] = enabled
        displayPreferences.edit().putBoolean(key, enabled).apply()
    }
    val onDigitsChange: (Boolean) -> Unit = { selected ->
        NumberDisplay.usePersianDigits = selected
        persianDigits = selected
        displayPreferences.edit().putBoolean("persian_digits", selected).apply()
    }
    val onClockFormatChange: (Boolean) -> Unit = { selected ->
        NumberDisplay.use24HourClock = selected
        use24Hour = selected
        displayPreferences.edit().putBoolean("use_24_hour_clock", selected).apply()
    }
    val onLanguageChange: (String) -> Unit = { selected ->
        val safeLanguage = selected.takeIf { it in setOf("fa", "ckb", "en", "ar") } ?: "fa"
        languageCode = safeLanguage
        AppLanguage.currentLanguage = safeLanguage
        val useNativeDigits = safeLanguage != "en"
        persianDigits = useNativeDigits
        NumberDisplay.usePersianDigits = useNativeDigits
        displayPreferences.edit()
            .putString("app_language", safeLanguage)
            .putBoolean("persian_digits", useNativeDigits)
            .apply()
    }
    val onThemeChange: (String) -> Unit = { selected ->
        themeMode = selected
        displayPreferences.edit().putString("theme_mode", selected).apply()
    }
    val onTextScaleChange: (Float) -> Unit = { selected ->
        textScale = selected.coerceIn(0.9f, 1.1f)
        displayPreferences.edit().putFloat("text_scale", textScale).apply()
    }
    val onTemperatureUnitChange: (String) -> Unit = { selected ->
        temperatureUnit = selected
        displayPreferences.edit().putString("temperature_unit", selected).apply()
    }
    val onWindUnitChange: (String) -> Unit = { selected ->
        windUnit = selected
        displayPreferences.edit().putString("wind_unit", selected).apply()
    }
    val onPrecipitationUnitChange: (String) -> Unit = { selected ->
        precipitationUnit = selected
        displayPreferences.edit().putString("precipitation_unit", selected).apply()
    }
    val onPressureUnitChange: (String) -> Unit = { selected ->
        pressureUnit = selected
        displayPreferences.edit().putString("pressure_unit", selected).apply()
    }
    val onRefreshIntervalChange: (Int) -> Unit = { selected ->
        refreshIntervalMinutes = selected.coerceIn(5, 30)
        displayPreferences.edit().putInt("refresh_interval_minutes", refreshIntervalMinutes).apply()
    }
    val onRainThresholdChange: (Int) -> Unit = { selected ->
        rainAlertThreshold = selected.coerceIn(30, 90)
        displayPreferences.edit().putInt("rain_alert_threshold", rainAlertThreshold).apply()
    }
    val onResetSettings: () -> Unit = {
        val editor = displayPreferences.edit()
        LAYOUT_SETTINGS.forEach { setting ->
            personalization[setting.key] = true
            editor.putBoolean(setting.key, true)
        }
        editor.putBoolean("persian_digits", true)
            .putBoolean("use_24_hour_clock", true)
            .putString("app_language", "fa")
            .putString("theme_mode", "weather")
            .putFloat("text_scale", 1.0f)
            .putString("temperature_unit", "c")
            .putString("wind_unit", "kmh")
            .putString("precipitation_unit", "mm")
            .putString("pressure_unit", "hpa")
            .putInt("refresh_interval_minutes", DEFAULT_REFRESH_INTERVAL_MINUTES)
            .putInt("rain_alert_threshold", DEFAULT_RAIN_ALERT_THRESHOLD)
            .apply()
        persianDigits = true
        NumberDisplay.usePersianDigits = true
        use24Hour = true
        NumberDisplay.use24HourClock = true
        languageCode = "fa"
        AppLanguage.currentLanguage = "fa"
        themeMode = "weather"
        textScale = 1.0f
        temperatureUnit = "c"
        windUnit = "kmh"
        precipitationUnit = "mm"
        pressureUnit = "hpa"
        refreshIntervalMinutes = DEFAULT_REFRESH_INTERVAL_MINUTES
        rainAlertThreshold = DEFAULT_RAIN_ALERT_THRESHOLD
        notificationsEnabled = false
        repository.setNotificationsEnabled(false)
        cancelRainMonitoring(context)
        nextRefreshAt = System.currentTimeMillis() + DEFAULT_REFRESH_INTERVAL_MINUTES * 60_000L
    }

    BackHandler(enabled = menuVisible || activeScreen != "home") {
        if (menuVisible) {
            menuVisible = false
        } else {
            activeScreen = "home"
            query = ""
            suggestions = emptyList()
        }
    }

    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density, fontScale = textScale),
        LocalLayoutDirection provides AppLanguage.layoutDirection(languageCode)
    ) {
    if (activeScreen == "settings") {
        SettingsScreen(
            onBack = { activeScreen = "home" },
            notificationsEnabled = notificationsEnabled,
            loading = loading,
            onNotifications = onNotifications,
            onRefresh = { refreshKey++ },
            languageCode = languageCode,
            onLanguageChange = onLanguageChange,
            persianDigits = persianDigits,
            onPersianDigitsChange = onDigitsChange,
            use24Hour = use24Hour,
            on24HourChange = onClockFormatChange,
            themeMode = themeMode,
            onThemeChange = onThemeChange,
            textScale = textScale,
            onTextScaleChange = onTextScaleChange,
            temperatureUnit = temperatureUnit,
            onTemperatureUnitChange = onTemperatureUnitChange,
            windUnit = windUnit,
            onWindUnitChange = onWindUnitChange,
            precipitationUnit = precipitationUnit,
            onPrecipitationUnitChange = onPrecipitationUnitChange,
            pressureUnit = pressureUnit,
            onPressureUnitChange = onPressureUnitChange,
            refreshIntervalMinutes = refreshIntervalMinutes,
            onRefreshIntervalChange = onRefreshIntervalChange,
            rainAlertThreshold = rainAlertThreshold,
            onRainThresholdChange = onRainThresholdChange,
            options = personalization,
            onOptionChange = onOptionChange,
            onResetSettings = onResetSettings
        )
    } else if (activeScreen == "cities") {
        CityManagementScreen(
            onBack = {
                activeScreen = "home"
                query = ""
                suggestions = emptyList()
            },
            cities = savedCities.toList(),
            currentCityKey = city.cacheKey,
            query = query,
            onQueryChange = { query = it; searchGeneration++; suggestions = emptyList() },
            suggestions = suggestions,
            dataCurrent = isWeatherDataCurrent(
                networkAvailable = isOnline,
                fetchedAtMs = data?.fetchedAt ?: 0L,
                nowMs = statusClockMs,
                maxAgeMs = refreshIntervalMs
            ),
            onAddCity = onAddManagedCity,
            onSelectCity = onSelectManagedCity,
            onRemoveCity = onRemoveManagedCity,
            onLocation = onLocation
        )
    } else {
        val backgroundMiddle = lerp(palette.top, palette.bottom, 0.52f)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(palette.top, backgroundMiddle, palette.bottom))
            )
        ) {
            Box(
                Modifier.align(Alignment.TopEnd)
                    .offset(x = 94.dp, y = (-74).dp)
                    .size(250.dp)
                    .background(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.105f), Color.Transparent)),
                        CircleShape
                    )
            )
            Box(
                Modifier.align(Alignment.BottomStart)
                    .offset(x = (-112).dp, y = 116.dp)
                    .size(290.dp)
                    .background(
                        Brush.radialGradient(listOf(palette.bottom.copy(alpha = 0.32f), Color.Transparent)),
                        CircleShape
                    )
            )
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 16.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MenuLauncher(onClick = { menuVisible = true })
                        TopStatusIndicator(
                            networkAvailable = isOnline,
                            fetchedAtMs = data?.fetchedAt ?: 0L,
                            maxAgeMs = refreshIntervalMs,
                            onRefresh = { refreshKey++ }
                        )
                    }
                }

                when {
                    data != null -> {
                        WeatherHero(data, temperatureUnit = temperatureUnit, languageCode = languageCode)
                        if (nextRainProbability >= rainAlertThreshold) {
                            RainBanner(data.city.name, nextRainProbability, nextRainTime?.let { formatTime(it) } ?: "—")
                        }
                        if (notificationsEnabled) {
                            NotificationMonitorBar(nextRainProbability, nextRainTime?.let { formatTime(it) }, todayRain, rainAlertThreshold)
                        }
                        if (personalization["showWeeklyForecast"] != false) {
                            WeatherSectionDivider()
                            WeeklyForecast(data.daily, data.temperature, temperatureUnit = temperatureUnit, precipitationUnit = precipitationUnit, languageCode = languageCode)
                        }
                        if (personalization["showWeatherStats"] != false) {
                            WeatherSectionDivider()
                            WeatherStats(data, windUnit = windUnit, pressureUnit = pressureUnit)
                        }
                        if (personalization["showHourlyForecast"] != false) {
                            WeatherSectionDivider()
                            HourlyForecast(data.next24Hours(), temperatureUnit = temperatureUnit, precipitationUnit = precipitationUnit)
                        }
                        if (personalization["showTemperatureChart"] != false) {
                            WeatherSectionDivider()
                            TemperatureChart(data.next24Hours(), temperatureUnit = temperatureUnit)
                        }
                        if (personalization["showPrecipitationChart"] != false) {
                            WeatherSectionDivider()
                            PrecipitationChart(
                                hours = data.next24Hours(),
                                precipitationUnit = precipitationUnit,
                                currentPrecipitationMm = data.currentPrecipitationMm,
                                currentPrecipitationIntervalSeconds = data.currentPrecipitationIntervalSeconds
                            )
                        }
                        if (personalization["showSunPath"] != false) {
                            WeatherSectionDivider()
                            SunPathCard(data)
                        }
                        WeatherSectionDivider()
                        FooterInfo(
                            showSource = true,
                            showBrand = true,
                            showVersion = true
                        )
                    }
                    loading -> {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color.White)
                                Spacer(Modifier.height(14.dp))
                                Text("در حال دریافت اطلاعات…", color = Color.White)
                            }
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxWidth().padding(vertical = 42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("دریافت اطلاعات آب‌وهوا ممکن نشد", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(faTime(error ?: "اتصال اینترنت را بررسی کن"), color = Color.White.copy(alpha = .82f), textAlign = TextAlign.Center)
                            TextButton(onClick = { refreshKey++ }) { Text("تلاش دوباره", color = Color.White) }
                        }
                    }
                }
            }
            if (menuVisible) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.16f))
                            .clickable { menuVisible = false }
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxSize()) {
                            Column(
                                Modifier.align(Alignment.TopStart)
                                    .padding(start = 18.dp, top = 42.dp)
                                    .width(184.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xF22B3F58), Color(0xF218293D))
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        menuVisible = false
                                        activeScreen = "cities"
                                        query = ""
                                        suggestions = emptyList()
                                    }.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("مدیریت شهرها", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.13f)))
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        menuVisible = false
                                        activeScreen = "settings"
                                    }.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("تنظیمات", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun WeatherSectionDivider() {
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun MenuLauncher(onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier.padding(start = 4.dp).size(42.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.17f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        FourSquareMenuGlyph()
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    languageCode: String,
    onLanguageChange: (String) -> Unit,
    notificationsEnabled: Boolean,
    loading: Boolean,
    onNotifications: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    persianDigits: Boolean,
    onPersianDigitsChange: (Boolean) -> Unit,
    use24Hour: Boolean,
    on24HourChange: (Boolean) -> Unit,
    themeMode: String,
    onThemeChange: (String) -> Unit,
    textScale: Float,
    onTextScaleChange: (Float) -> Unit,
    temperatureUnit: String,
    onTemperatureUnitChange: (String) -> Unit,
    windUnit: String,
    onWindUnitChange: (String) -> Unit,
    precipitationUnit: String,
    onPrecipitationUnitChange: (String) -> Unit,
    pressureUnit: String,
    onPressureUnitChange: (String) -> Unit,
    refreshIntervalMinutes: Int,
    onRefreshIntervalChange: (Int) -> Unit,
    rainAlertThreshold: Int,
    onRainThresholdChange: (Int) -> Unit,
    options: Map<String, Boolean>,
    onOptionChange: (String, Boolean) -> Unit,
    onResetSettings: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF101A2B), Color(0xFF1D2D45), Color(0xFF243A55)))
    )) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("تنظیمات قندیل", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onBack) {
                    Text("بازگشت", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp)
                }
            }
            WeatherCard("ظاهر و نمایش") {
                SettingsChoiceRow("رنگ‌بندی برنامه", themeMode,
                    listOf("weather" to "آب‌وهوا", "ocean" to "آبی تیره", "violet" to "بنفش"),
                    onThemeChange, expanded = true)
                SettingsChoiceRow("اندازه نوشته‌ها",
                    when { textScale < 0.95f -> "small"; textScale > 1.05f -> "large"; else -> "normal" },
                    listOf("small" to "کوچک", "normal" to "معمولی", "large" to "بزرگ"),
                    { selected -> onTextScaleChange(when (selected) { "small" -> 0.9f; "large" -> 1.1f; else -> 1.0f }) },
                    expanded = true)
                SettingsChoiceRow("نمایش اعداد", if (persianDigits) "fa" else "en",
                    listOf("fa" to "فارسی ۱۲۳", "en" to "لاتین 123"),
                    { onPersianDigitsChange(it == "fa") },
                    expanded = true,
                    preserveOptionDigits = true)
                SettingsChoiceRow("قالب ساعت", if (use24Hour) "24" else "12",
                    listOf("24" to "۲۴ ساعته", "12" to "۱۲ ساعته"),
                    { on24HourChange(it == "24") }, expanded = true)
                SettingsChoiceRow(
                    "زبان برنامه",
                    languageCode,
                    listOf("fa" to "فارسی", "ckb" to "کوردی سورانی", "en" to "English", "ar" to "العربية"),
                    onLanguageChange,
                    expanded = true,
                    expandedColumns = 2
                )
            }

            WeatherCard("واحدهای اندازه‌گیری") {
                SettingsChoiceRow("دما", temperatureUnit,
                    listOf("c" to "°C", "f" to "°F"), onTemperatureUnitChange, expanded = true)
                SettingsChoiceRow("سرعت باد", windUnit,
                    listOf("kmh" to "km/h", "ms" to "m/s", "mph" to "mph"),
                    onWindUnitChange, expanded = true)
                SettingsChoiceRow("بارش", precipitationUnit,
                    listOf("mm" to "میلی‌متر", "in" to "اینچ"),
                    onPrecipitationUnitChange, expanded = true)
                SettingsChoiceRow("فشار هوا", pressureUnit,
                    listOf("hpa" to "hPa", "mmhg" to "mmHg"),
                    onPressureUnitChange, expanded = true)
            }

            WeatherCard("تازه‌سازی اطلاعات") {
                Text("فاصله بررسی خودکار اطلاعات وقتی برنامه باز است",
                    color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 6.dp))
                SettingsChoiceRow("بازه تازه‌سازی", refreshIntervalMinutes.toString(),
                    listOf("5" to "۵ دقیقه", "10" to "۱۰ دقیقه", "15" to "۱۵ دقیقه", "30" to "۳۰ دقیقه"),
                    { onRefreshIntervalChange(it.toInt()) }, expanded = true)
                SettingsActionButton("تازه‌سازی همین حالا", "↻", onRefresh, Modifier.fillMaxWidth(), enabled = !loading)
            }

            WeatherCard("هشدار بارش") {
                SettingsToggleRow(
                    setting = CustomizationSetting("هشدار بارش", "rainNotifications", "اعلان بارش", "وقتی احتمال بارش از حد انتخاب‌شده بیشتر شود اعلان دریافت کن"),
                    enabled = notificationsEnabled,
                    onChange = onNotifications
                )
                SettingsChoiceRow("حداقل احتمال بارش", rainAlertThreshold.toString(),
                    listOf("30" to "۳۰٪", "40" to "۴۰٪", "50" to "۵۰٪", "60" to "۶۰٪", "70" to "۷۰٪", "80" to "۸۰٪", "90" to "۹۰٪"),
                    { onRainThresholdChange(it.toInt()) }, expanded = true, expandedColumns = 4)
                Text("اعلان‌های پس‌زمینه ممکن است به‌دلیل محدودیت‌های باتری اندروید با کمی تأخیر ارسال شوند.",
                    color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
            }

            WeatherCard("چیدمان صفحه اصلی") {
                Text("فقط بخش‌های اصلی موردنیازت را فعال نگه دار.",
                    color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    LAYOUT_SETTINGS.forEach { setting ->
                        SettingsToggleRow(setting, options[setting.key] != false) {
                            onOptionChange(setting.key, it)
                        }
                    }
                }
            }

            WeatherCard("برنامه و مدیریت تنظیمات") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("به‌روزرسانی برنامه", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(appDisplayText("نسخه نصب‌شده: " + BuildConfig.VERSION_NAME),
                            color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
                    }
                    AppUpdateControl()
                }
                TextButton(onClick = { confirmReset = true }) {
                    Text("بازگردانی تنظیمات به حالت اولیه", color = Color(0xFFFFC5B8))
                }
            }
            Text("انتخاب‌ها به‌صورت خودکار ذخیره می‌شوند.",
                color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("بازگردانی تنظیمات؟") },
            text = { Text("واحدها، ظاهر، بازه تازه‌سازی، هشدارها و چیدمان به حالت اولیه برمی‌گردند. شهرهای ذخیره‌شده حفظ می‌شوند.") },
            confirmButton = {
                TextButton(onClick = { onResetSettings(); confirmReset = false }) { Text("بازگردانی") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun CityManagementScreen(
    onBack: () -> Unit,
    cities: List<CityPlace>,
    currentCityKey: String,
    query: String,
    onQueryChange: (String) -> Unit,
    suggestions: List<CityPlace>,
    dataCurrent: Boolean,
    onAddCity: (CityPlace) -> String,
    onSelectCity: (CityPlace) -> Unit,
    onRemoveCity: (CityPlace) -> Unit,
    onLocation: () -> Unit
) {
    var message by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF101A2B), Color(0xFF1D2D45), Color(0xFF243A55)))
    )) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("مدیریت شهرها", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onBack) {
                    Text("بازگشت", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp)
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.085f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(start = 13.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(21.dp)
                    )
                    Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        if (query.isEmpty()) {
                            Text("جستجو", color = Color.White.copy(alpha = .70f), fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { onQueryChange(it); message = "" },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier.size(8.dp).clip(CircleShape)
                                .background(if (dataCurrent) Color(0xFF4ADE80) else Color(0xFFEF4444))
                        )
                        IconButton(
                            onClick = onLocation,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                Icons.Default.MyLocation,
                                contentDescription = "استفاده از موقعیت فعلی",
                                tint = Color(0xFF9BCBFF),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        suggestions.take(8).forEach { result ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(faTime(result.name), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    if (result.subtitle.isNotBlank()) {
                                        Text(faTime(result.subtitle), color = Color.White.copy(alpha = .62f), fontSize = 10.sp)
                                    }
                                }
                                TextButton(onClick = { message = onAddCity(result) }) {
                                    Text("＋ افزودن", color = Color(0xFFB7DDFF), fontSize = 12.sp)
                                }
                            }
                            if (result != suggestions.take(8).last()) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .08f)))
                            }
                        }
                    }
                }
                if (message.isNotBlank()) {
                    Text(message, color = Color(0xFFB7DDFF), fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }

            WeatherCard("شهرهای ذخیره‌شده") {
                cities.forEachIndexed { index, place ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCity(place) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(faTime(place.name), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (place.cacheKey == currentCityKey) {
                                    Text(
                                        "اکنون",
                                        color = Color(0xFFB7DDFF),
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                            if (place.subtitle.isNotBlank()) {
                                Text(faTime(place.subtitle), color = Color.White.copy(alpha = .60f), fontSize = 11.sp)
                            }
                        }
                        if (cities.size > 1) {
                            TextButton(onClick = { onRemoveCity(place) }) {
                                Text("حذف", color = Color(0xFFFFC5B8), fontSize = 11.sp)
                            }
                        }
                    }
                    if (index != cities.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .10f)))
                    }
                }
                Text(
                    "برای نمایش آب‌وهوای هر شهر، نام آن را انتخاب کن.",
                    color = Color.White.copy(alpha = .55f),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsChoiceRow(
    title: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    expanded: Boolean = false,
    expandedColumns: Int = 4,
    preserveOptionDigits: Boolean = false
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.80f), fontSize = 12.sp)
        if (expanded) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.chunked(expandedColumns.coerceAtLeast(1)).forEach { rowOptions ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { (value, label) ->
                            NumberStyleChip(
                                label = label,
                                sample = "",
                                selected = value == selected,
                                onClick = { onSelect(value) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                large = true,
                                preserveDigits = preserveOptionDigits
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(top = 7.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                options.forEach { (value, label) ->
                    NumberStyleChip(
                        label = label,
                        sample = "",
                        selected = value == selected,
                        onClick = { onSelect(value) },
                        modifier = Modifier,
                        preserveDigits = preserveOptionDigits
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionButton(
    label: String,
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier.clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.10f else 0.045f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(glyph, color = Color.White, fontSize = 20.sp)
        Text(label, color = Color.White.copy(alpha = if (enabled) 0.90f else 0.45f), fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SettingsToggleRow(
    setting: CustomizationSetting,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.075f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(faTime(setting.title), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(faTime(setting.description), color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
        }
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun NumberStyleChip(
    label: String,
    sample: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    preserveDigits: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.clip(shape)
            .background(
                if (selected) Color(0xFF5C9CD1).copy(alpha = 0.34f)
                else Color.White.copy(alpha = 0.075f)
            )
            .border(
                1.dp,
                if (selected) Color(0xFFB7DDFF).copy(alpha = 0.62f)
                else Color.White.copy(alpha = 0.10f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (large) 10.dp else 7.dp,
                vertical = if (large) 12.dp else 10.dp
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            formatSettingsOptionLabel(label, preserveDigits),
            color = Color.White.copy(alpha = 0.90f),
            fontSize = if (large) 12.sp else 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        if (sample.isNotEmpty()) Text(
            formatSettingsOptionLabel(sample, preserveDigits),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 5.dp)
        )
    }
}

@Composable
private fun FourSquareMenuGlyph() {
    val dot = Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.97f))
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(dot)
            Box(dot)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(dot)
            Box(dot)
        }
    }
}

@Composable
private fun SearchSuggestions(suggestions: List<CityPlace>, onSelect: (CityPlace) -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xF21A2A43))
    ) {
        Column {
            suggestions.take(12).forEach { result ->
                Column(Modifier.fillMaxWidth().clickable { onSelect(result) }.padding(horizontal = 15.dp, vertical = 10.dp)) {
                    Text(faTime(result.name), color = Color.White, fontWeight = FontWeight.Bold)
                    if (result.subtitle.isNotBlank()) Text(faTime(result.subtitle), color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RainBanner(cityName: String, probability: Int, peakTime: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0x66FF8A3D), Color(0x33FFC857))))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🌧️", fontSize = 25.sp)
        Column(Modifier.padding(start = 10.dp)) {
            Text(faTime("هشدار بارش · " + cityName), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("احتمال بارش تا ساعت " + peakTime + " به " + fa(probability) + "٪ می‌رسد. آماده باشید.", color = Color.White.copy(alpha = .9f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun NotificationMonitorBar(probability: Int, time: String?, todayProbability: Int, alertThreshold: Int) {
    val alert = probability >= alertThreshold || todayProbability >= alertThreshold
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
            .background(if (alert) Color(0x44FF9F5A) else Color(0x332CDA89))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔔", fontSize = 15.sp)
        Spacer(Modifier.width(9.dp))
        val line = when {
            probability >= alertThreshold -> "بارش پیش‌بینی‌شده · احتمال " + fa(probability) + "٪ تا ساعت " + (time ?: "—")
            todayProbability >= alertThreshold -> "امروز بارانی است · احتمال " + fa(todayProbability) + "٪"
            else -> "در حال پایش · بیشینه احتمال بارش " + fa(RAIN_WINDOW_HOURS) + " ساعت آینده: " + fa(probability) + "٪"
        }
        Text(line, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun WeatherHero(
    data: WeatherSnapshot,
    temperatureUnit: String = "c",
    languageCode: String = "fa",
    showSubtitle: Boolean = true,
    showDescription: Boolean = true,
    showFeelsLike: Boolean = true,
    showDailyRange: Boolean = true
) {
    val today = data.daily.firstOrNull()
    val high = today?.maxTemperature?.roundToInt()
    val low = today?.minTemperature?.roundToInt()

    val heroShape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp)
            .clip(heroShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.045f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), heroShape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = AppLanguage.text("موقعیت"),
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(19.dp)
            )
            Text(
                faTime(data.city.name),
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 5.dp)
            )
        }
        if (showSubtitle && data.city.subtitle.isNotBlank()) {
            Text(
                faTime(data.city.subtitle),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Box(
            Modifier.padding(top = 7.dp).size(112.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(weatherIcon(data.weatherCode), fontSize = 72.sp)
        }
        Text(
            formatTemperature(data.temperature, temperatureUnit),
            color = Color.White,
            fontSize = 84.sp,
            lineHeight = 88.sp,
            fontWeight = FontWeight.ExtraLight
        )
        if (showDescription) {
            Text(
                weatherDescription(data.weatherCode, languageCode),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        if (showFeelsLike) {
            Text(
                "حس واقعی " + formatTemperature(data.feelsLike, temperatureUnit),
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 5.dp)
            )
        }

        if (showDailyRange && high != null && low != null) {
            Row(
                Modifier.padding(top = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.075f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("بیشینه", color = Color(0xFFFFD18B).copy(alpha = 0.82f), fontSize = 10.sp)
                    Text(formatTemperature(high.toDouble(), temperatureUnit), color = Color(0xFFFFD18B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.width(1.dp).height(28.dp).background(Color.White.copy(alpha = 0.14f)))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("کمینه", color = Color(0xFFB9E4FF).copy(alpha = 0.82f), fontSize = 10.sp)
                    Text(formatTemperature(low.toDouble(), temperatureUnit), color = Color(0xFFB9E4FF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WeatherCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.105f), Color.White.copy(alpha = 0.045f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
            .padding(horizontal = 15.dp, vertical = 15.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(width = 4.dp, height = 18.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFB9E4FF), Color(0xFFFFD18B))
                        )
                    )
            )
            Text(
                faTime(title),
                modifier = Modifier.padding(start = 9.dp),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(13.dp))
        content()
    }
}

@Composable
private fun TemperatureChart(hours: List<HourForecast>, temperatureUnit: String = "c") {
    WeatherCard("🌡️ روند دمای ۲۴ ساعت") {
        if (hours.size < 2) {
            Text("پیش‌بینی دمایی در دسترس نیست", color = Color.White.copy(alpha = .85f), fontSize = 13.sp)
        } else {
            val minHour = hours.minByOrNull { it.temperature }!!
            val maxHour = hours.maxByOrNull { it.temperature }!!

            // Compact high/low summaries make the chart useful at a glance.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                listOf(
                    Triple("کمترین دما", minHour.temperature, Color(0xFF8ED8FF)),
                    Triple("بیشترین دما", maxHour.temperature, Color(0xFFFFCF78))
                ).forEach { (label, value, accent) ->
                    Column(
                        Modifier.weight(1f).padding(vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                            Text(label, color = Color.White.copy(alpha = .72f), fontSize = 10.sp,
                                modifier = Modifier.padding(start = 7.dp))
                        }
                        Text(
                            formatTemperature(value, temperatureUnit),
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(9.dp))
            Canvas(Modifier.fillMaxWidth().height(128.dp)) {
                val left = 7.dp.toPx()
                val right = 7.dp.toPx()
                val top = 10.dp.toPx()
                val bottom = 8.dp.toPx()
                val chartWidth = size.width - left - right
                val chartHeight = size.height - top - bottom
                val values = hours.map { it.temperature }
                val low = (values.minOrNull() ?: 0.0) - 2.0
                val high = (values.maxOrNull() ?: 1.0) + 2.0
                val span = (high - low).coerceAtLeast(1.0)

                // Subtle guide lines keep the plot readable without making it busy.
                repeat(4) { index ->
                    val y = top + chartHeight * index / 3f
                    drawLine(
                        Color.White.copy(alpha = .13f),
                        Offset(left, y),
                        Offset(size.width - right, y),
                        1.dp.toPx()
                    )
                }

                val points = values.mapIndexed { index, value ->
                    Offset(
                        left + chartWidth * index / (values.size - 1).toFloat(),
                        top + chartHeight - (((value - low) / span).toFloat() * chartHeight)
                    )
                }

                val curve = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (index in 0 until points.lastIndex) {
                        val start = points[index]
                        val end = points[index + 1]
                        val distance = end.x - start.x
                        cubicTo(
                            start.x + distance * .38f, start.y,
                            end.x - distance * .38f, end.y,
                            end.x, end.y
                        )
                    }
                }
                val area = Path().apply {
                    addPath(curve)
                    lineTo(points.last().x, top + chartHeight)
                    lineTo(points.first().x, top + chartHeight)
                    close()
                }
                drawPath(
                    area,
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFC66D).copy(alpha = .30f), Color(0xFF8ED8FF).copy(alpha = .015f)),
                        startY = top,
                        endY = top + chartHeight
                    )
                )
                drawPath(
                    curve,
                    Brush.horizontalGradient(listOf(Color(0xFF83D7FF), Color(0xFFFFD078), Color(0xFFFF9B72))),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                points.forEachIndexed { index, point ->
                    if (index == 0 || index == points.lastIndex || index % 6 == 0) {
                        drawCircle(Color.White.copy(alpha = .20f), 7.dp.toPx(), point)
                        drawCircle(Color.White, 3.dp.toPx(), point)
                    }
                }
            }

            val labelIndexes = listOf(
                0,
                hours.lastIndex / 4,
                hours.lastIndex / 2,
                (hours.lastIndex * 3) / 4,
                hours.lastIndex
            ).distinct()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                labelIndexes.forEachIndexed { index, hourIndex ->
                    Text(
                        if (index == 0) "اکنون" else formatTime(hours[hourIndex].time),
                        color = Color.White.copy(alpha = .74f),
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PrecipitationChart(
    hours: List<HourForecast>,
    precipitationUnit: String = "mm",
    currentPrecipitationMm: Double? = null,
    currentPrecipitationIntervalSeconds: Int? = null
) {
    WeatherCard("🌧️ بارش زنده و پیش‌بینی ۲۴ ساعت") {
        if (hours.isEmpty()) {
            Text("اطلاعات مقدار بارش در دسترس نیست", color = Color.White)
        } else {
            val completeRainData = hours.isNotEmpty() && hours.all { it.precipitationMm != null }
            val totalRain = hours.mapNotNull { it.precipitationMm }.sum()
            val peakHour = if (completeRainData) hours.maxByOrNull { it.precipitationMm ?: 0.0 } else null
            val peakAmount = peakHour?.precipitationMm?.coerceAtLeast(0.0) ?: 0.0
            val maxAmount = peakAmount.coerceAtLeast(0.1)
            val intervalMinutes = currentPrecipitationIntervalSeconds
                ?.div(60)?.coerceAtLeast(1)

            Text(
                if (!completeRainData) "اطلاعات مقدار بارش کامل نیست؛ احتمال بارش جداگانه نمایش داده می‌شود"
                else if (totalRain >= 0.1) "مقدار و احتمال بارش برای ساعت‌های آینده"
                else "در ۲۴ ساعت آینده بارش قابل‌توجهی پیش‌بینی نمی‌شود",
                color = Color.White.copy(alpha = .88f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text("بارش در بازه اخیر", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            currentPrecipitationMm?.let { formatPrecipitationValue(it, precipitationUnit) } ?: "—",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (precipitationUnit == "in") " in" else " mm",
                            color = Color.White.copy(alpha = .82f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(start = 3.dp, bottom = 2.dp)
                        )
                    }
                    Text(
                        intervalMinutes?.let { "بازه اخیر · " + fa(it) + " دقیقه" } ?: "مدت بازه در داده موجود نیست",
                        color = Color.White.copy(alpha = .64f),
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text("مجموع پیش‌بینی ۲۴ ساعت", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (completeRainData) formatPrecipitationValue(totalRain, precipitationUnit) else "—",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (precipitationUnit == "in") " in" else " mm",
                            color = Color.White.copy(alpha = .82f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(start = 3.dp, bottom = 2.dp)
                        )
                    }
                    Text("بارش تجمعی", color = Color.White.copy(alpha = .64f), fontSize = 9.sp)
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    Text("بیشترین در یک ساعت", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (completeRainData) formatPrecipitationValue(peakAmount, precipitationUnit) else "—",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (precipitationUnit == "in") " in" else " mm",
                            color = Color.White.copy(alpha = .82f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(start = 3.dp, bottom = 2.dp)
                        )
                    }
                    Text(
                        if (!completeRainData) "اطلاعات مقدار بارش موجود نیست"
                        else if (peakAmount >= 0.1 && peakHour != null) "ساعت " + formatTime(peakHour.time)
                        else "بدون بارش",
                        color = Color.White.copy(alpha = .64f),
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                if (precipitationUnit == "in") "مقدار بارش در هر ساعت · اینچ" else "مقدار بارش در هر ساعت · میلی‌متر",
                color = Color.White.copy(alpha = .78f),
                fontSize = 11.sp
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF54C5F5)))
                Text(" مقدار بارش", color = Color.White.copy(alpha = .68f), fontSize = 9.sp)
                Spacer(Modifier.width(13.dp))
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFFCF78)))
                Text(" احتمال بارش", color = Color.White.copy(alpha = .68f), fontSize = 9.sp)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                hours.forEachIndexed { index, hour ->
                    val amount = hour.precipitationMm?.coerceAtLeast(0.0)
                    val barFraction = if (amount == null || amount <= 0.0) 0f
                        else (0.10 + 0.90 * (amount / maxAmount)).toFloat().coerceIn(0.10f, 1f)
                    val probability = hour.rainProbability.coerceIn(0, 100)
                    Column(
                        Modifier.width(62.dp).padding(horizontal = 4.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            amount?.let { formatPrecipitationValue(it, precipitationUnit) } ?: "—",
                            color = if (amount != null && amount >= 0.1) Color(0xFFCCF1FF) else Color.White.copy(alpha = .65f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (precipitationUnit == "in") "in" else "mm",
                            color = Color.White.copy(alpha = .52f),
                            fontSize = 8.sp
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier.width(30.dp).height(50.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = .10f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (barFraction > 0f) {
                                Box(
                                    Modifier.fillMaxWidth().fillMaxHeight(barFraction)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFFB9EDFF), Color(0xFF54C5F5), Color(0xFF2587D5))
                                            )
                                        )
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            faTime("$probability٪"),
                            color = if (probability >= 50) Color(0xFFFFD58A) else Color.White.copy(alpha = .72f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            Modifier.width(34.dp).height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = .12f)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (probability > 0) {
                                Box(
                                    Modifier.fillMaxWidth(probability / 100f).height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFCF78))
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (index == 0) "اکنون" else formatTime(hour.time),
                            color = Color.White.copy(alpha = .78f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun HourlyForecast(hours: List<HourForecast>, temperatureUnit: String = "c", precipitationUnit: String = "mm") {
    WeatherCard("🕐 پیش‌بینی ساعتی") {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            hours.forEachIndexed { index, hour ->
                val tileShape = RoundedCornerShape(18.dp)
                Column(
                    Modifier.width(68.dp)
                        .clip(tileShape)
                        .background(
                            if (index == 0) Color(0xFFB9E4FF).copy(alpha = 0.18f)
                            else Color.White.copy(alpha = 0.045f),
                            tileShape
                        )
                        .border(
                            1.dp,
                            if (index == 0) Color(0xFFB9E4FF).copy(alpha = 0.28f)
                            else Color.White.copy(alpha = 0.075f),
                            tileShape
                        )
                        .padding(horizontal = 4.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (index == 0) "اکنون" else formatTime(hour.time),
                        color = Color.White.copy(alpha = .84f),
                        fontSize = 10.sp
                    )
                    Text(weatherIcon(hour.weatherCode), fontSize = 23.sp, modifier = Modifier.padding(vertical = 5.dp))
                    Text(
                        formatTemperature(hour.temperature, temperatureUnit),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        hour.precipitationMm?.let { formatPrecipitation(it, precipitationUnit) } ?: "—",
                        color = Color(0xFFD2EDFF),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyForecast(days: List<DayForecast>, currentTemp: Double, temperatureUnit: String = "c", precipitationUnit: String = "mm", languageCode: String = "fa", showGraph: Boolean = true) {
    WeatherCard("پیش‌بینی روزهای آینده") {
        if (days.isEmpty()) {
            Text("پیش‌بینی روزانه در دسترس نیست", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
        } else {
            val visibleDays = days.take(7)
            val dayColumnWidth = 90.dp
            val contentWidth = (visibleDays.size * 90).coerceAtLeast(90).dp
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.width(contentWidth)) {
                    visibleDays.forEachIndexed { index, day ->
                        val dayShape = RoundedCornerShape(18.dp)
                        Column(
                            Modifier.width(dayColumnWidth).padding(horizontal = 3.dp, vertical = 5.dp)
                                .clip(dayShape)
                                .background(
                                    if (index == 0) Color(0xFFFFD18B).copy(alpha = 0.13f)
                                    else Color.White.copy(alpha = 0.045f),
                                    dayShape
                                )
                                .border(
                                    1.dp,
                                    if (index == 0) Color(0xFFFFD18B).copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.07f),
                                    dayShape
                                )
                                .padding(horizontal = 3.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (index == 0) "امروز" else faTime(day.label(languageCode)),
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                weatherIcon(day.weatherCode),
                                fontSize = 22.sp,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                            Text(
                                formatTemperature(day.maxTemperature, temperatureUnit),
                                color = Color(0xFFFFD18B),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                formatTemperature(day.minTemperature, temperatureUnit),
                                color = Color(0xFFB9E4FF),
                                fontSize = 11.sp
                            )
                            day.precipitationSumMm?.takeIf { it >= 0.1 }?.let { amount ->
                                Text(
                                    "💧 " + formatPrecipitationValue(amount, precipitationUnit) + if (precipitationUnit == "in") " in" else " mm",
                                    color = Color(0xFFB9E4FF).copy(alpha = 0.88f),
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                if (showGraph) {
                    val highColor = Color(0xFFFFC56F)
                    val lowColor = Color(0xFF8FD9FF)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 7.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.clip(RoundedCornerShape(20.dp))
                                .background(Color(0x33FFC56F))
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(highColor))
                            Text(" بیشینه", color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp)
                        }
                        Spacer(Modifier.width(7.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(20.dp))
                                .background(Color(0x333DA9E8))
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(lowColor))
                            Text(" کمینه", color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp)
                        }
                    }

                    val graphHeight = 158.dp
                    val graphMin = visibleDays.minOf { it.minTemperature } - 2.0
                    val graphMax = visibleDays.maxOf { it.maxTemperature } + 2.0
                    val graphSpan = (graphMax - graphMin).coerceAtLeast(2.0)
                    val graphTop = 23.dp
                    val graphBottom = 132.dp
                    fun labelY(value: Double): androidx.compose.ui.unit.Dp =
                        graphBottom - ((graphBottom - graphTop) * ((value - graphMin) / graphSpan).toFloat())

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BoxWithConstraints(
                            Modifier.width(contentWidth).height(graphHeight)
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF21354A).copy(alpha = 0.82f),
                                            Color(0xFF17283B).copy(alpha = 0.96f)
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(17.dp))
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val top = graphTop.toPx()
                                val bottom = size.height - 25.dp.toPx()
                                val columnWidth = dayColumnWidth.toPx()
                                fun yFor(value: Double): Float =
                                    bottom - (((value - graphMin) / graphSpan).toFloat() * (bottom - top))

                                val highPoints = visibleDays.mapIndexed { index, day ->
                                    Offset(columnWidth * (index + 0.5f), yFor(day.maxTemperature))
                                }
                                val lowPoints = visibleDays.mapIndexed { index, day ->
                                    Offset(columnWidth * (index + 0.5f), yFor(day.minTemperature))
                                }

                                repeat(4) { index ->
                                    val y = top + (bottom - top) * index / 3f
                                    drawLine(
                                        Color.White.copy(alpha = if (index == 3) 0.18f else 0.10f),
                                        Offset(10.dp.toPx(), y),
                                        Offset(size.width - 10.dp.toPx(), y),
                                        1.dp.toPx()
                                    )
                                }

                                val rangeArea = Path().apply {
                                    moveTo(highPoints.first().x, highPoints.first().y)
                                    highPoints.drop(1).forEach { lineTo(it.x, it.y) }
                                    lowPoints.asReversed().forEach { lineTo(it.x, it.y) }
                                    close()
                                }
                                drawPath(
                                    path = rangeArea,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            highColor.copy(alpha = 0.17f),
                                            Color(0xFF8ABCEB).copy(alpha = 0.11f),
                                            lowColor.copy(alpha = 0.20f)
                                        ),
                                        startY = top,
                                        endY = bottom
                                    )
                                )

                                // A slim vertical range bar makes each day's min/max
                                // immediately readable, even when the trend lines are close.
                                highPoints.zip(lowPoints).forEach { (highPoint, lowPoint) ->
                                    drawLine(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(highColor, lowColor),
                                            startY = highPoint.y,
                                            endY = maxOf(lowPoint.y, highPoint.y + 1f)
                                        ),
                                        start = highPoint,
                                        end = lowPoint,
                                        strokeWidth = 5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }

                                fun smoothLine(points: List<Offset>): Path = Path().apply {
                                    if (points.isEmpty()) return@apply
                                    moveTo(points.first().x, points.first().y)
                                    for (index in 0 until points.lastIndex) {
                                        val current = points[index]
                                        val next = points[index + 1]
                                        val midX = (current.x + next.x) / 2f
                                        cubicTo(midX, current.y, midX, next.y, next.x, next.y)
                                    }
                                }

                                fun drawTrend(points: List<Offset>, color: Color) {
                                    if (points.size < 2) return
                                    val path = smoothLine(points)
                                    drawPath(
                                        path,
                                        color.copy(alpha = 0.22f),
                                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    drawPath(
                                        path,
                                        color,
                                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    points.forEach { point ->
                                        drawCircle(color.copy(alpha = 0.18f), 8.dp.toPx(), point)
                                        drawCircle(color, 3.2.dp.toPx(), point)
                                        drawCircle(Color(0xFF14263A), 1.25.dp.toPx(), point)
                                    }
                                }

                                drawTrend(highPoints, highColor)
                                drawTrend(lowPoints, lowColor)
                            }

                            Text(
                                if (temperatureUnit == "f") "°F" else "°C",
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 9.sp,
                                modifier = Modifier.align(Alignment.TopStart).padding(start = 9.dp, top = 7.dp)
                            )

                            visibleDays.forEachIndexed { index, day ->
                                val labelX = dayColumnWidth * (index + 0.5f) - 22.dp
                                Text(
                                    formattedDecimal(temperatureInUnit(day.maxTemperature, temperatureUnit), 0),
                                    color = highColor,
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.offset(
                                        x = labelX,
                                        y = (labelY(day.maxTemperature) - 18.dp).coerceAtLeast(2.dp)
                                    ).width(44.dp)
                                )
                                Text(
                                    formattedDecimal(temperatureInUnit(day.minTemperature, temperatureUnit), 0),
                                    color = lowColor,
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.offset(
                                        x = labelX,
                                        y = (labelY(day.minTemperature) + 5.dp).coerceAtMost(graphHeight - 20.dp)
                                    ).width(44.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SunPathCard(data: WeatherSnapshot) {
    val today = data.daily.firstOrNull()
    var nowMs by remember(data.city.cacheKey) { mutableStateOf(System.currentTimeMillis()) }

    // A card-local clock avoids invalidating the whole home screen every minute.
    LaunchedEffect(data.city.cacheKey) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(60_000L - (nowMs % 60_000L))
        }
    }

    WeatherCard("☀️ طلوع و غروب خورشید") {
        if (today == null) {
            Text("اطلاعات طلوع و غروب در دسترس نیست", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
        } else {
            val targetProgress = sunPathProgress(today.sunrise, today.sunset, nowMs, data.timezone) ?: 0.5f
            val progress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = tween(durationMillis = 850, easing = LinearEasing),
                label = "sun-path-progress"
            )

            BoxWithConstraints(Modifier.fillMaxWidth().height(112.dp)) {
                val left = 22.dp
                val right = maxWidth - 22.dp
                val baseline = 90.dp
                val arcHeight = 61.dp
                val sunX = left + (right - left) * progress - 15.dp
                val sunY = baseline - arcHeight * kotlin.math.sin(Math.PI * progress).toFloat() - 15.dp

                Canvas(Modifier.fillMaxSize()) {
                    val startX = left.toPx()
                    val endX = right.toPx()
                    val baseY = baseline.toPx()
                    val arc = arcHeight.toPx()

                    fun pointAt(t: Float): Offset {
                        val x = startX + (endX - startX) * t
                        val y = baseY - kotlin.math.sin(Math.PI * t).toFloat() * arc
                        return Offset(x, y)
                    }

                    val fullArc = Path().apply {
                        val first = pointAt(0f)
                        moveTo(first.x, first.y)
                        for (step in 1..96) {
                            val point = pointAt(step / 96f)
                            lineTo(point.x, point.y)
                        }
                    }

                    val progressArc = Path().apply {
                        val first = pointAt(0f)
                        moveTo(first.x, first.y)
                        val completedSteps = (progress * 96f).toInt().coerceIn(0, 96)
                        for (step in 1..completedSteps) {
                            val point = pointAt(step / 96f)
                            lineTo(point.x, point.y)
                        }
                        if (progress > 0f && completedSteps < 96) {
                            val exactPoint = pointAt(progress)
                            lineTo(exactPoint.x, exactPoint.y)
                        }
                    }

                    drawPath(
                        path = fullArc,
                        color = Color.White.copy(alpha = 0.10f),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = fullArc,
                        color = Color.White.copy(alpha = 0.18f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    if (progress > 0f) {
                        drawPath(
                            path = progressArc,
                            color = Color(0xFFFFC16F).copy(alpha = 0.20f),
                            style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = progressArc,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFFFFD99A), Color(0xFFFFBD68), Color(0xFFFF936F)),
                                start = Offset(startX, baseY),
                                end = Offset(endX, baseY)
                            ),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    val sunrisePoint = pointAt(0f)
                    val sunsetPoint = pointAt(1f)
                    drawCircle(Color(0xFF344252), 5.dp.toPx(), sunrisePoint)
                    drawCircle(Color(0xFFFFD18B), 2.5.dp.toPx(), sunrisePoint)
                    drawCircle(Color(0xFF344252), 5.dp.toPx(), sunsetPoint)
                    drawCircle(Color(0xFFFF9C75), 2.5.dp.toPx(), sunsetPoint)

                    val currentPoint = pointAt(progress)
                    drawCircle(Color(0xFFFFC16F).copy(alpha = 0.16f), 19.dp.toPx(), currentPoint)
                    drawCircle(Color(0xFFFFD18B).copy(alpha = 0.22f), 11.dp.toPx(), currentPoint)
                }

                Box(
                    modifier = Modifier
                        .absoluteOffset(x = sunX, y = sunY)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF354352))
                        .border(1.dp, Color(0xFFFFD18B).copy(alpha = 0.90f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("☀️", fontSize = 17.sp)
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFFD18B)))
                            Text(
                                "طلوع خورشید",
                                modifier = Modifier.padding(start = 5.dp),
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 10.sp
                            )
                        }
                        Text(formatTime(today.sunrise), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "غروب خورشید",
                                modifier = Modifier.padding(end = 5.dp),
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 10.sp
                            )
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF9C75)))
                        }
                        Text(formatTime(today.sunset), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherStats(data: WeatherSnapshot, windUnit: String = "kmh", pressureUnit: String = "hpa") {
    val uv = data.daily.firstOrNull()?.uvIndex ?: 0.0
    val uvLabel = when {
        uv < 3 -> "کم"
        uv < 6 -> "متوسط"
        uv < 8 -> "زیاد"
        uv < 11 -> "خیلی زیاد"
        else -> "شدید"
    }
    val feelNote = when {
        data.feelsLike - data.temperature > 1 -> "گرم‌تر از دمای هوا"
        data.feelsLike - data.temperature < -1 -> "سردتر از دمای هوا"
        else -> "نزدیک به دمای واقعی"
    }
    val humidityNote = when {
        data.humidity < 30 -> "هوای خشک"
        data.humidity < 60 -> "رطوبت مطلوب"
        else -> "هوای مرطوب"
    }
    val windNote = when {
        data.windSpeed < 12 -> "نسیم ملایم"
        data.windSpeed < 30 -> "باد متوسط"
        else -> "باد قوی"
    }
    val aqi = data.airQuality
    val aqiLabel = when {
        aqi == null -> "داده موجود نیست"
        aqi <= 20 -> "خوب"
        aqi <= 40 -> "قابل قبول"
        aqi <= 60 -> "متوسط"
        aqi <= 80 -> "ناسالم"
        else -> "بسیار ناسالم"
    }
    val pressureNote = when {
        data.pressure < 1000 -> "کم‌فشار"
        data.pressure > 1020 -> "پرفشار"
        else -> "نرمال"
    }
    WeatherCard("اطلاعات مفید") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetric("💧", "رطوبت", fa(data.humidity) + "٪", humidityNote, Modifier.weight(1f))
                WeatherMetric("💨", "سرعت باد", formatWindSpeed(data.windSpeed, windUnit), windNote, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetric("☀️", "شاخص UV", fa(uv.roundToInt()), uvLabel, Modifier.weight(1f))
                WeatherMetric("🌬️", "کیفیت هوا", aqi?.let { fa(it) } ?: "—", aqiLabel, Modifier.weight(1f))
            }
            WeatherMetric(
                "📊",
                "فشار هوا",
                formatPressure(data.pressure, pressureUnit),
                pressureNote,
                Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WeatherMetric(icon: String, label: String, value: String, note: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(19.dp)
    Column(
        modifier.padding(horizontal = 4.dp, vertical = 3.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.055f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.085f), shape)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .defaultMinSize(minHeight = 96.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 19.sp)
            Text(label, color = Color.White.copy(alpha = 0.76f), fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Text(value, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
        Text(note, color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    level: String,
    note: String,
    modifier: Modifier = Modifier,
    progress: Double? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.padding(top = 8.dp).defaultMinSize(minHeight = 116.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.072f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Text(title, color = Color.White.copy(alpha = 0.76f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(value, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(level, color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (progress != null) {
            Box(Modifier.fillMaxWidth().padding(top = 9.dp).height(7.dp)) {
                Box(
                    Modifier.align(Alignment.CenterStart).fillMaxWidth().height(4.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color(0xFF3EC46D), Color(0xFFF5D63D), Color(0xFFF5963D), Color(0xFFE8453C), Color(0xFFA24BD6))))
                )
                Canvas(Modifier.fillMaxWidth().height(7.dp)) {
                    drawCircle(
                        Color.White,
                        3.5.dp.toPx(),
                        Offset(size.width * progress.toFloat().coerceIn(0f, 1f), size.height / 2)
                    )
                }
            }
        }
        Text(note, color = Color.White.copy(alpha = 0.64f), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun FooterInfo(
    showSource: Boolean,
    showBrand: Boolean,
    showVersion: Boolean
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showSource) Text("منبع داده: Open-Meteo", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
        if (showBrand) Text("ساخته شده توسط mobin", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
        if (showVersion) Text("نسخه برنامه: " + faTime(BuildConfig.VERSION_NAME), color = Color.White.copy(alpha = .65f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}
private fun minutesFromTime(value: String): Int? {
    val match = Regex("(\\d{2}):(\\d{2})").find(value) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

private fun formatTime(value: String): String {
    val match = Regex("(\\d{2}):(\\d{2})").find(value) ?: return "—"
    val hour = match.groupValues[1].toIntOrNull() ?: return "—"
    val minute = match.groupValues[2].toIntOrNull() ?: return "—"
    if (hour !in 0..23 || minute !in 0..59) return "—"
    if (NumberDisplay.use24HourClock) return faTime(String.format(Locale.US, "%02d:%02d", hour, minute))
    val displayHour = when (hour % 12) { 0 -> 12; else -> hour % 12 }
    val suffix = if (hour < 12) "AM" else "PM"
    return faTime(String.format(Locale.US, "%02d:%02d %s", displayHour, minute, suffix))
}

internal fun appDisplayText(value: String): String = faTime(AppLanguage.text(value))

@Composable
private fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    MaterialText(
        text = AppLanguage.text(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style
    )
}

private fun faTime(value: String): String {
    val latin = value.map { char ->
        when (char) {
            '۰', '٠' -> '0'; '۱', '١' -> '1'; '۲', '٢' -> '2'; '۳', '٣' -> '3'
            '۴', '٤' -> '4'; '۵', '٥' -> '5'; '۶', '٦' -> '6'; '۷', '٧' -> '7'
            '۸', '٨' -> '8'; '۹', '٩' -> '9'
            else -> char
        }
    }
    if (!NumberDisplay.usePersianDigits) return latin.joinToString("")
    val nativeDigits = if (AppLanguage.currentLanguage == "ar") "٠١٢٣٤٥٦٧٨٩" else "۰۱۲۳۴۵۶۷۸۹"
    return latin.map { char ->
        if (char in '0'..'9') nativeDigits[char - '0'] else char
    }.joinToString("")
}

private fun fa(value: Int): String = faTime(value.toString())

internal fun formatSettingsOptionLabel(value: String, preserveDigits: Boolean): String =
    if (preserveDigits) value else faTime(value)

private fun formatClock(date: Date): String {
    val pattern = if (NumberDisplay.use24HourClock) "HH:mm" else "hh:mm a"
    return faTime(SimpleDateFormat(pattern, Locale.US).format(date))
}

internal fun temperatureInUnit(celsius: Double, unit: String): Double =
    if (unit == "f") celsius * 9.0 / 5.0 + 32.0 else celsius

internal fun windSpeedInUnit(kmh: Double, unit: String): Double = when (unit) {
    "ms" -> kmh / 3.6
    "mph" -> kmh * 0.621371
    else -> kmh
}

internal fun precipitationInUnit(millimeters: Double, unit: String): Double =
    if (unit == "in") millimeters / 25.4 else millimeters

internal fun pressureInUnit(hpa: Double, unit: String): Double =
    if (unit == "mmhg") hpa * 0.750061683 else hpa

private fun formattedDecimal(value: Double, decimals: Int = 1): String {
    val safeValue = if (value.isFinite()) value else 0.0
    val raw = String.format(Locale.US, "%." + decimals + "f", safeValue)
    val formatted = if (decimals == 0) raw else raw.trimEnd('0').trimEnd('.')
    val decimalMark = if (NumberDisplay.usePersianDigits) '٫' else '.'
    return faTime(formatted.replace('.', decimalMark))
}

private fun formatTemperature(celsius: Double, unit: String): String =
    formattedDecimal(temperatureInUnit(celsius, unit), 0) + if (unit == "f") "°F" else "°C"

private fun formatWindSpeed(kmh: Double, unit: String): String {
    val converted = windSpeedInUnit(kmh, unit)
    val suffix = when (unit) { "ms" -> " m/s"; "mph" -> " mph"; else -> " km/h" }
    return formattedDecimal(converted, if (unit == "kmh") 0 else 1) + suffix
}

private fun formatPrecipitationValue(millimeters: Double, unit: String): String =
    formattedDecimal(precipitationInUnit(millimeters, unit), if (unit == "in") 3 else 2)

private fun formatPrecipitation(millimeters: Double, unit: String): String =
    formatPrecipitationValue(millimeters, unit) + if (unit == "in") " in" else " mm"

private fun formatPressure(hpa: Double, unit: String): String {
    val converted = pressureInUnit(hpa, unit)
    val suffix = if (unit == "mmhg") " mmHg" else " hPa"
    return formattedDecimal(converted, 0) + suffix
}

private fun temperatureColor(value: Double): Color = when {
    value <= 5 -> Color(0xFF64B5F6)
    value <= 15 -> lerp(Color(0xFF64B5F6), Color(0xFF82C878), ((value - 5) / 10).toFloat())
    value <= 25 -> lerp(Color(0xFF82C878), Color(0xFFF5D65D), ((value - 15) / 10).toFloat())
    value <= 35 -> lerp(Color(0xFFF5D65D), Color(0xFFF5963D), ((value - 25) / 10).toFloat())
    else -> Color(0xFFFF6B5E)
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)

private fun hasInternet(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@SuppressLint("MissingPermission")
private fun requestLastOrCurrentLocation(
    context: Context,
    onLocation: (Double, Double) -> Unit,
    onFailure: () -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    // Ask the network provider first for a fast fix, but keep GPS active as a fallback.
    val providers = runCatching { manager.getProviders(true) }
        .getOrDefault(emptyList())
        .filter { it == LocationManager.NETWORK_PROVIDER || it == LocationManager.GPS_PROVIDER }
        .distinct()
        .sortedBy { if (it == LocationManager.NETWORK_PROVIDER) 0 else 1 }

    if (providers.isEmpty()) {
        onFailure()
        return
    }

    // BigDataCloud's free client endpoint only permits the calling device's live location.
    // Ignore cached fixes and accept only a fix generated after this request began.
    val requestStartedElapsedNanos = SystemClock.elapsedRealtimeNanos()
    var completed = false
    var locationListener: LocationListener? = null
    fun removeLocationUpdates() {
        val activeListener = locationListener ?: return
        runCatching { manager.removeUpdates(activeListener) }
    }
    locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (completed) return
            if (
                !isFreshLocationFix(
                    locationElapsedRealtimeNanos = location.elapsedRealtimeNanos,
                    requestStartedElapsedRealtimeNanos = requestStartedElapsedNanos,
                    nowElapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                ) ||
                !location.latitude.isFinite() ||
                !location.longitude.isFinite() ||
                location.latitude !in -90.0..90.0 ||
                location.longitude !in -180.0..180.0
            ) return
            completed = true
            removeLocationUpdates()
            onLocation(location.latitude, location.longitude)
        }
        @Deprecated("Deprecated by Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }
    val activeListener = locationListener ?: run {
        onFailure()
        return
    }

    var requestedProviderCount = 0
    providers.forEach { provider ->
        try {
            manager.requestLocationUpdates(provider, 1000L, 0f, activeListener, Looper.getMainLooper())
            requestedProviderCount++
        } catch (_: Exception) {
            // A disabled or permission-blocked provider must not prevent the other provider from working.
        }
    }

    if (requestedProviderCount == 0) {
        completed = true
        removeLocationUpdates()
        onFailure()
        return
    }

    Handler(Looper.getMainLooper()).postDelayed({
        if (!completed) {
            completed = true
            removeLocationUpdates()
            onFailure()
        }
    }, 18_000L)
}
internal fun sendRainNotifications(context: Context, weather: WeatherSnapshot) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(
            android.app.NotificationChannel(
                "qandil_rain",
                AppLanguage.text("هشدار بارش قندیل", context.getSharedPreferences("qandil_native", Context.MODE_PRIVATE).getString("app_language", "fa") ?: "fa"),
                android.app.NotificationManager.IMPORTANCE_HIGH
            )
        )
    }
    val preferences = context.getSharedPreferences("qandil_native", Context.MODE_PRIVATE)
    val next = weather.nextSixHourRain
    val dailyProbability = weather.daily.firstOrNull()?.rainProbability ?: 0
    val peakTime = next.second.orEmpty()
    val cityKey = weather.city.cacheKey
    val alertThreshold = preferences.getInt("rain_alert_threshold", DEFAULT_RAIN_ALERT_THRESHOLD).coerceIn(30, 90)
    if (next.first >= alertThreshold && peakTime.isNotBlank()) {
        val key = "rain_alert_" + cityKey + "_" + peakTime
        if (!preferences.getBoolean(key, false)) {
            postRainNotification(context, 3501, "بارش در " + weather.city.name,
                "تا ساعت " + formatTime(peakTime) + " احتمال بارش " + fa(next.first) + "٪ پیش‌بینی شده است. ☔")
            preferences.edit().putBoolean(key, true).apply()
        }
    }
    val dayKey = "rain_day_" + cityKey + "_" + weather.daily.firstOrNull()?.date.orEmpty()
    if (dailyProbability >= alertThreshold && !preferences.getBoolean(dayKey, false)) {
        postRainNotification(context, 3502, "امروز در " + weather.city.name + " بارانی است",
            "احتمال بارش امروز تا " + fa(dailyProbability) + "٪ پیش‌بینی شده است. چتر را فراموش نکنید!")
        preferences.edit().putBoolean(dayKey, true).apply()
    }
}

private fun postRainNotification(context: Context, id: Int, title: String, message: String) {
    val preferences = context.getSharedPreferences("qandil_native", Context.MODE_PRIVATE)
    val language = preferences.getString("app_language", "fa") ?: "fa"
    NumberDisplay.usePersianDigits = preferences.getBoolean("persian_digits", language != "en")
    AppLanguage.currentLanguage = language
    val displayedTitle = faTime(AppLanguage.text(title, language))
    val displayedMessage = faTime(AppLanguage.text(message, language))
    val notification = NotificationCompat.Builder(context, "qandil_rain")
        .setSmallIcon(R.drawable.ic_stat_weather)
        .setContentTitle(displayedTitle)
        .setContentText(displayedMessage)
        .setStyle(NotificationCompat.BigTextStyle().bigText(displayedMessage))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()
    runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
}
