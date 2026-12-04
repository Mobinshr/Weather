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
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val REFRESH_INTERVAL_MS = 5L * 60L * 1000L
private const val RAIN_ALERT_THRESHOLD = 60
private const val TODAY_RAIN_THRESHOLD = 70
private const val RAIN_WINDOW_HOURS = 6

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
    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("در حال آماده‌سازی") }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<CityPlace>>(emptyList()) }
    var refreshKey by remember { mutableStateOf(0) }
    var notificationsEnabled by remember { mutableStateOf(repository.notificationsEnabled()) }
    var isOnline by remember { mutableStateOf(hasInternet(context)) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    var nextRefreshAt by remember { mutableStateOf(System.currentTimeMillis() + REFRESH_INTERVAL_MS) }
    val palette = weatherPalette(weather?.weatherCode ?: 0, weather?.isDay ?: true)

    SideEffect {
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
                        runCatching { WeatherApi.reverseGeocode(lat, lon) }
                            .onSuccess { city = it; query = ""; suggestions = emptyList() }
                            .onFailure { status = "شهر پیدا شد؛ دریافت نام آن ممکن نشد" }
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
        while (true) {
            clock = System.currentTimeMillis()
            delay(60_000)
        }
    }

    LaunchedEffect(city.cacheKey, refreshKey) {
        nextRefreshAt = System.currentTimeMillis() + REFRESH_INTERVAL_MS
        loading = true
        error = null
        isOnline = hasInternet(context)
        repository.saveCity(city)
        try {
            val loaded = repository.loadWeather(city, forceRefresh = refreshKey > 0)
            weather = loaded
            val age = System.currentTimeMillis() - loaded.fetchedAt
            status = when {
                !hasInternet(context) -> "نمایش اطلاعات ذخیره‌شده · آفلاین"
                age > REFRESH_INTERVAL_MS -> "نمایش آخرین اطلاعات ذخیره‌شده"
                else -> "آخرین دریافت: " + SimpleDateFormat("HH:mm", Locale("fa", "IR")).format(Date(loaded.fetchedAt))
            }
            if (notificationsEnabled) sendRainNotifications(context, loaded)
        } catch (exception: Exception) {
            error = exception.message ?: "دریافت اطلاعات آب‌وهوا ناموفق بود"
            status = "اتصال برقرار نشد"
        } finally {
            loading = false
            isOnline = hasInternet(context)
            nextRefreshAt = System.currentTimeMillis() + REFRESH_INTERVAL_MS
        }
    }

    LaunchedEffect(nextRefreshAt) {
        val wait = (nextRefreshAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
        delay(wait)
        refreshKey++
    }

    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length < 2) suggestions = emptyList()
        else {
            delay(350)
            suggestions = runCatching { WeatherApi.searchCities(clean) }.getOrDefault(emptyList())
        }
    }

    val data = weather
    val rainInfo = data?.nextSixHourRain
    val nextRainProbability = rainInfo?.first ?: 0
    val nextRainTime = rainInfo?.second
    val todayRain = data?.daily?.firstOrNull()?.rainProbability ?: 0
    val remainingMs = if (data != null) (nextRefreshAt - clock).coerceAtLeast(0L) else 0L

    val backgroundMiddle = lerp(palette.top, palette.bottom, 0.52f)
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(palette.top, backgroundMiddle, palette.bottom))
        )
    ) {
        WeatherAtmosphere(palette)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 16.dp)
        ) {
            SearchToolbar(
                query, { query = it }, isOnline, notificationsEnabled,
                onLocation = {
                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) {
                        requestLastOrCurrentLocation(context,
                            onLocation = { lat, lon ->
                                scope.launch {
                                    runCatching { WeatherApi.reverseGeocode(lat, lon) }
                                        .onSuccess { city = it; query = ""; suggestions = emptyList() }
                                        .onFailure { status = "نام شهر از موقعیت پیدا نشد" }
                                }
                            },
                            onFailure = { status = "موقعیت GPS در دسترس نیست" }
                        )
                    } else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                onNotifications = {
                    if (notificationsEnabled) {
                        notificationsEnabled = false
                        repository.setNotificationsEnabled(false)
                        cancelRainMonitoring(context)
                        status = "اعلان‌ها خاموش شد"
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else {
                        notificationsEnabled = true
                        repository.setNotificationsEnabled(true)
                        scheduleRainMonitoring(context)
                        status = "اعلان بارش فعال شد"
                        data?.let { sendRainNotifications(context, it) }
                    }
                },
                onRefresh = { refreshKey++ },
                loading = loading
            )

            if (suggestions.isNotEmpty()) {
                SearchSuggestions(suggestions) {
                    city = it
                    query = ""
                    suggestions = emptyList()
                }
            }

            if (data != null && nextRainProbability >= RAIN_ALERT_THRESHOLD) {
                RainBanner(data.city.name, nextRainProbability, nextRainTime?.let { formatTime(it) } ?: "—")
            }
            if (data != null && notificationsEnabled) {
                NotificationMonitorBar(nextRainProbability, nextRainTime?.let { formatTime(it) }, todayRain)
            }

            when {
                data != null -> {
                    WeatherHero(data)
                    HourlyForecast(data.next24Hours())
                    WeeklyForecast(data.daily, data.temperature)
                    WeatherStats(data)
                    SunPathCard(data)
                    TemperatureChart(data.next24Hours())
                    PrecipitationChart(data.next24Hours())
                    FooterInfo(status, isOnline, data.fetchedAt, remainingMs)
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
                        Text(error ?: "اتصال اینترنت را بررسی کن", color = Color.White.copy(alpha = .82f), textAlign = TextAlign.Center)
                        TextButton(onClick = { refreshKey++ }) { Text("تلاش دوباره", color = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherAtmosphere(palette: WeatherPalette) {
    Canvas(Modifier.fillMaxSize()) {
        val firstCenter = Offset(size.width * 0.72f, size.height * 0.13f)
        val secondCenter = Offset(size.width * 0.12f, size.height * 0.39f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0f)),
                center = firstCenter,
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = firstCenter
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.bottom.copy(alpha = 0.42f), Color.Transparent),
                center = secondCenter,
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = secondCenter
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFB7D7F2).copy(alpha = 0.07f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.62f),
                radius = size.width * 0.68f
            ),
            radius = size.width * 0.68f,
            center = Offset(size.width * 0.88f, size.height * 0.62f)
        )
    }
}

@Composable
private fun SearchToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    online: Boolean,
    notificationsEnabled: Boolean,
    onLocation: () -> Unit,
    onNotifications: () -> Unit,
    onRefresh: () -> Unit,
    loading: Boolean
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = .19f))
            .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (online) Color(0xFF4ADE80) else Color(0xFFEF4444)))
        Text("  🔍", fontSize = 15.sp)
        Box(Modifier.weight(1f).padding(horizontal = 5.dp)) {
            if (query.isEmpty()) Text("جستجوی شهر", color = Color.White.copy(alpha = .67f), fontSize = 14.sp)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp)
            )
        }
        IconButton(onClick = onLocation, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.LocationOn, contentDescription = "موقعیت من", tint = Color.White)
        }
        IconButton(onClick = onNotifications, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.Notifications, contentDescription = "اعلان بارش", tint = if (notificationsEnabled) Color(0xFFFFE082) else Color.White)
        }
        IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = "به‌روزرسانی", tint = Color.White)
        }
        AppUpdateControl()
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
                    Text(result.name, color = Color.White, fontWeight = FontWeight.Bold)
                    if (result.subtitle.isNotBlank()) Text(result.subtitle, color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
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
            Text("هشدار بارش · " + cityName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("احتمال بارش تا ساعت " + peakTime + " به " + fa(probability) + "٪ می‌رسد. آماده باشید.", color = Color.White.copy(alpha = .9f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun NotificationMonitorBar(probability: Int, time: String?, todayProbability: Int) {
    val alert = probability >= RAIN_ALERT_THRESHOLD || todayProbability >= TODAY_RAIN_THRESHOLD
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
            .background(if (alert) Color(0x44FF9F5A) else Color(0x332CDA89))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔔", fontSize = 15.sp)
        Spacer(Modifier.width(9.dp))
        val line = when {
            probability >= RAIN_ALERT_THRESHOLD -> "بارش پیش‌بینی‌شده · احتمال " + fa(probability) + "٪ تا ساعت " + (time ?: "—")
            todayProbability >= TODAY_RAIN_THRESHOLD -> "امروز بارانی است · احتمال " + fa(todayProbability) + "٪"
            else -> "در حال پایش · بیشینه احتمال بارش " + fa(RAIN_WINDOW_HOURS) + " ساعت آینده: " + fa(probability) + "٪"
        }
        Text(line, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun WeatherHero(data: WeatherSnapshot) {
    val today = data.daily.firstOrNull()
    val high = today?.maxTemperature?.roundToInt()
    val low = today?.minTemperature?.roundToInt()

    Column(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 17.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = "موقعیت",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(19.dp)
            )
            Text(
                data.city.name,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 5.dp)
            )
        }
        if (data.city.subtitle.isNotBlank()) {
            Text(
                data.city.subtitle,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Text(
            weatherIcon(data.weatherCode),
            fontSize = 48.sp,
            modifier = Modifier.padding(top = 13.dp)
        )
        Text(
            fa(data.temperature.roundToInt()) + "°",
            color = Color.White,
            fontSize = 82.sp,
            lineHeight = 88.sp,
            fontWeight = FontWeight.ExtraLight
        )
        Text(
            weatherDescription(data.weatherCode),
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 1.dp)
        )
        Text(
            "حس واقعی " + fa(data.feelsLike.roundToInt()) + "°",
            color = Color.White.copy(alpha = 0.70f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 5.dp)
        )

        if (high != null && low != null) {
            Row(
                Modifier.padding(top = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.085f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
                    .padding(horizontal = 17.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("بیشینه  " + fa(high) + "°", color = Color(0xFFFFD18B), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("کمینه  " + fa(low) + "°", color = Color(0xFFB9E4FF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun WeatherCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(21.dp)
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.105f), Color.White.copy(alpha = 0.055f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.105f), shape)
            .padding(start = 15.dp, end = 15.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Text(
            title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(11.dp))
        content()
    }
}

@Composable
private fun TemperatureChart

@Composable
private fun TemperatureChart(hours: List<HourForecast>) {
    WeatherCard("🌡️ دمای ۲۴ ساعت آینده") {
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
                    Row(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = .10f))
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(7.dp).clip(CircleShape).background(accent)
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(label, color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                            Text(
                                fa(value.roundToInt()) + "°",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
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
private fun PrecipitationChart(hours: List<HourForecast>) {
    WeatherCard("🌧️ مقدار بارش در ۲۴ ساعت آینده") {
        if (hours.isEmpty()) {
            Text("اطلاعات مقدار بارش در دسترس نیست", color = Color.White)
        } else {
            val totalRain = hours.sumOf { it.precipitationMm.coerceAtLeast(0.0) }
            val peakHour = hours.maxByOrNull { it.precipitationMm }
            val peakAmount = peakHour?.precipitationMm?.coerceAtLeast(0.0) ?: 0.0
            val peakIndex = hours.indexOf(peakHour)
            val maxAmount = peakAmount.coerceAtLeast(0.1)

            Text(
                if (totalRain >= 0.1) "مقدار بارش پیش‌بینی‌شده برای هر ساعت"
                else "در ۲۴ ساعت آینده بارش قابل‌توجهی پیش‌بینی نمی‌شود",
                color = Color.White.copy(alpha = .88f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = .11f))
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Text("مجموع ۲۴ ساعت", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatMillimeters(totalRain), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(" mm", color = Color.White.copy(alpha = .82f), fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
                    }
                    Text("بارش تجمعی", color = Color.White.copy(alpha = .64f), fontSize = 10.sp)
                }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                        .background(Color(0x263FC5F4))
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Text("بیشترین در یک ساعت", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatMillimeters(peakAmount), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(" mm", color = Color.White.copy(alpha = .82f), fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
                    }
                    Text(
                        if (peakAmount >= 0.1 && peakHour != null) "ساعت " + formatTime(peakHour.time) else "بدون بارش",
                        color = Color.White.copy(alpha = .64f),
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("مقدار بارش در هر ساعت · میلی‌متر", color = Color.White.copy(alpha = .72f), fontSize = 11.sp)
            Spacer(Modifier.height(7.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hours.forEachIndexed { index, hour ->
                    val amount = hour.precipitationMm.coerceAtLeast(0.0)
                    val barFraction = if (amount <= 0.0) 0f
                        else (0.10 + 0.90 * (amount / maxAmount)).toFloat().coerceIn(0.10f, 1f)
                    Column(
                        Modifier.width(61.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (index == peakIndex && peakAmount >= 0.1) Color(0x3346C7F5) else Color.White.copy(alpha = .075f))
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            formatMillimeters(amount),
                            color = if (amount >= 0.1) Color(0xFFCCF1FF) else Color.White.copy(alpha = .65f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("mm", color = Color.White.copy(alpha = .55f), fontSize = 9.sp)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.width(31.dp).height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = .10f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (barFraction > 0f) {
                                Box(
                                    Modifier.fillMaxWidth().fillMaxHeight(barFraction)
                                        .clip(RoundedCornerShape(10.dp))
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
                            if (index == 0) "اکنون" else formatTime(hour.time),
                            color = Color.White.copy(alpha = .78f),
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyForecast(hours: List<HourForecast>) {
    WeatherCard("🕐 پیش‌بینی ساعتی") {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            hours.forEachIndexed { index, hour ->
                Column(
                    Modifier.width(62.dp).clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.085f))
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (index == 0) "اکنون" else formatTime(hour.time),
                        color = Color.White.copy(alpha = .84f),
                        fontSize = 10.sp
                    )
                    Text(weatherIcon(hour.weatherCode), fontSize = 23.sp, modifier = Modifier.padding(vertical = 5.dp))
                    Text(
                        fa(hour.temperature.roundToInt()) + "°",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        formatMillimeters(hour.precipitationMm) + " mm",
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
private fun WeeklyForecast(days: List<DayForecast>, currentTemp: Double) {
    WeatherCard("پیش‌بینی روزهای آینده") {
        if (days.isEmpty()) {
            Text("پیش‌بینی روزانه در دسترس نیست", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
        } else {
            val visibleDays = days.take(7)
            val contentWidth = (visibleDays.size * 66).coerceAtLeast(66).dp
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.width(contentWidth)) {
                    visibleDays.forEachIndexed { index, day ->
                        Column(
                            Modifier.width(66.dp).padding(horizontal = 2.dp, vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (index == 0) "امروز" else day.label().take(3),
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                            Text(
                                weatherIcon(day.weatherCode),
                                fontSize = 22.sp,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                            Text(
                                fa(day.maxTemperature.roundToInt()) + "°",
                                color = Color(0xFFFFD18B),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                fa(day.minTemperature.roundToInt()) + "°",
                                color = Color(0xFFB9E4FF),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Canvas(Modifier.width(contentWidth).height(72.dp)) {
                    val minTemp = visibleDays.minOf { it.minTemperature }
                    val maxTemp = visibleDays.maxOf { it.maxTemperature }
                    val span = (maxTemp - minTemp).coerceAtLeast(1.0)
                    val topPoints = visibleDays.mapIndexed { index, day ->
                        val x = size.width * (index + 0.5f) / visibleDays.size
                        val y = size.height * 0.12f + (1.0 - (day.maxTemperature - minTemp) / span).toFloat() * size.height * 0.50f
                        Offset(x, y)
                    }
                    val bottomPoints = visibleDays.mapIndexed { index, day ->
                        val x = size.width * (index + 0.5f) / visibleDays.size
                        val y = size.height * 0.30f + (1.0 - (day.minTemperature - minTemp) / span).toFloat() * size.height * 0.48f
                        Offset(x, y)
                    }
                    drawLine(
                        Color.White.copy(alpha = 0.12f),
                        Offset(0f, size.height * 0.92f),
                        Offset(size.width, size.height * 0.92f),
                        1.dp.toPx()
                    )
                    fun drawTemperatureLine(points: List<Offset>, color: Color) {
                        if (points.size < 2) return
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path,
                            color,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        points.forEach {
                            drawCircle(color.copy(alpha = 0.22f), 5.dp.toPx(), it)
                            drawCircle(color, 2.4.dp.toPx(), it)
                        }
                    }
                    drawTemperatureLine(topPoints, Color(0xFFFFD18B))
                    drawTemperatureLine(bottomPoints, Color(0xFFB9E4FF))
                }
            }
        }
    }
}

@Composable
private fun SunPathCard(data: WeatherSnapshot) {
    val today = data.daily.firstOrNull()
    WeatherCard("طلوع و غروب خورشید") {
        if (today == null) {
            Text("اطلاعات طلوع و غروب در دسترس نیست", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
        } else {
            val sunrise = minutesFromTime(today.sunrise)
            val sunset = minutesFromTime(today.sunset)
            val current = minutesFromTime(data.currentTime)
            val progress = if (sunrise != null && sunset != null && current != null && sunset > sunrise) {
                ((current - sunrise).toFloat() / (sunset - sunrise).toFloat()).coerceIn(0f, 1f)
            } else 0.5f
            Canvas(Modifier.fillMaxWidth().height(92.dp)) {
                val left = 18.dp.toPx()
                val right = size.width - 18.dp.toPx()
                val baseline = size.height * 0.82f
                val arcHeight = size.height * 0.62f
                fun pointAt(t: Float): Offset {
                    val x = left + (right - left) * t
                    val y = baseline - kotlin.math.sin(Math.PI * t).toFloat() * arcHeight
                    return Offset(x, y)
                }
                var previous = pointAt(0f)
                val markerStep = (progress * 60f).roundToInt()
                for (step in 1..60) {
                    val next = pointAt(step / 60f)
                    val color = if (step <= markerStep) Color(0xFFFFD18B) else Color.White.copy(alpha = 0.20f)
                    drawLine(color, previous, next, 2.dp.toPx(), cap = StrokeCap.Round)
                    previous = next
                }
                val marker = pointAt(progress)
                drawCircle(Color(0xFFFFD18B).copy(alpha = 0.25f), 11.dp.toPx(), marker)
                drawCircle(Color.White, 4.dp.toPx(), marker)
                drawCircle(Color(0xFFFFD18B), 2.dp.toPx(), marker)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text("طلوع خورشید", color = Color.White.copy(alpha = 0.66f), fontSize = 10.sp)
                    Text(formatTime(today.sunrise), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("☀️", fontSize = 23.sp)
                Column(horizontalAlignment = Alignment.End) {
                    Text("غروب خورشید", color = Color.White.copy(alpha = 0.66f), fontSize = 10.sp)
                    Text(formatTime(today.sunset), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WeatherStats(data: WeatherSnapshot) {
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
                WeatherMetric("🌡️", "حس واقعی", fa(data.feelsLike.roundToInt()) + "°", feelNote, Modifier.weight(1f))
                WeatherMetric("💧", "رطوبت", fa(data.humidity) + "٪", humidityNote, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetric("💨", "سرعت باد", fa(data.windSpeed.roundToInt()) + " km/h", windNote, Modifier.weight(1f))
                WeatherMetric("☀️", "شاخص UV", fa(uv.roundToInt()), uvLabel, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetric("🌬️", "کیفیت هوا", aqi?.let { fa(it) } ?: "—", aqiLabel, Modifier.weight(1f))
                WeatherMetric("📊", "فشار هوا", fa(data.pressure.roundToInt()) + " hPa", pressureNote, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WeatherMetric(icon: String, label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Column(
        modifier.height(104.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.065f))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 18.sp)
            Text(label, color = Color.White.copy(alpha = 0.70f), fontSize = 10.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
        Text(note, color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
private fun WeatherStats(data: WeatherSnapshot) {
    val today = data.daily.firstOrNull()
    val uv = today?.uvIndex ?: 0.0
    val uvLabel = when {
        uv < 3 -> "کم"
        uv < 6 -> "متوسط"
        uv < 8 -> "زیاد"
        uv < 11 -> "خیلی زیاد"
        else -> "شدید"
    }
    val feelDiff = data.feelsLike - data.temperature
    val feelNote = when {
        feelDiff > 1 -> "گرم‌تر از دمای واقعی"
        feelDiff < -1 -> "سردتر از دمای واقعی"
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
        aqi == null -> "نامشخص"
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
    val sunrise = today?.sunrise?.let { formatTime(it) } ?: "—"
    val sunset = today?.sunset?.let { formatTime(it) } ?: "—"
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("☀️ شاخص UV", fa(uv.roundToInt()), uvLabel, "بیشینه امروز", Modifier.weight(1f), uv / 11.0)
            StatCard("🌇 غروب", sunset, "طلوع: " + sunrise, "زمان محلی شهر", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("💨 باد", fa(data.windSpeed.roundToInt()), "کیلومتر بر ساعت", windNote, Modifier.weight(1f))
            StatCard("🌡️ حس واقعی", fa(data.feelsLike.roundToInt()) + "°", feelNote, "دمای احساس‌شده", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("💧 رطوبت", fa(data.humidity) + "٪", humidityNote, "رطوبت نسبی", Modifier.weight(1f))
            StatCard("☔ احتمال بارش", fa(today?.rainProbability ?: 0) + "٪", "بیشینه امروز", "پیش‌بینی روزانه", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("🌬️ کیفیت هوا", aqi?.let { fa(it) } ?: "—", aqiLabel, "شاخص اروپایی (EAQI)", Modifier.weight(1f))
            StatCard("📊 فشار هوا", fa(data.pressure.roundToInt()), "هکتوپاسکال", pressureNote, Modifier.weight(1f))
        }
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
private fun FooterInfo(status: String, online: Boolean, fetchedAt: Long, remainingMs: Long) {
    val minutes = remainingMs / 60_000L
    val seconds = (remainingMs % 60_000L) / 1_000L
    val updateTime = SimpleDateFormat("HH:mm", Locale("fa", "IR")).format(Date(fetchedAt))
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("منبع داده: Open-Meteo", color = Color.White.copy(alpha = .65f), fontSize = 11.sp)
        Text("ساخته شده توسط mobin", color = Color.White.copy(alpha = .65f), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
        Text("نسخه برنامه: " + BuildConfig.VERSION_NAME, color = Color.White.copy(alpha = .65f), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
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
    val match = Regex("(\\d{2}:\\d{2})").find(value)
    return match?.value?.let { faTime(it) } ?: "—"
}

private fun faTime(value: String): String = value.map { char ->
    when (char) {
        '0' -> '۰'; '1' -> '۱'; '2' -> '۲'; '3' -> '۳'; '4' -> '۴'
        '5' -> '۵'; '6' -> '۶'; '7' -> '۷'; '8' -> '۸'; '9' -> '۹'
        else -> char
    }
}.joinToString("")

private fun fa(value: Int): String = faTime(value.toString())

private fun formatMillimeters(value: Double): String {
    val safeValue = if (value.isFinite()) value.coerceAtLeast(0.0) else 0.0
    val formatted = String.format(Locale.US, "%.1f", safeValue).removeSuffix(".0")
    return faTime(formatted.replace('.', '٫'))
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
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@SuppressLint("MissingPermission")
private fun requestLastOrCurrentLocation(
    context: Context,
    onLocation: (Double, Double) -> Unit,
    onFailure: () -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.getProviders(true).filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
    val recent = providers.mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }.maxByOrNull { it.time }
    if (recent != null && System.currentTimeMillis() - recent.time < 5 * 60 * 1000L) {
        onLocation(recent.latitude, recent.longitude)
        return
    }
    var completed = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (completed) return
            completed = true
            runCatching { manager.removeUpdates(this) }
            onLocation(location.latitude, location.longitude)
        }
        @Deprecated("Deprecated by Android")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }
    val provider = providers.firstOrNull() ?: run { onFailure(); return }
    try {
        manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
        Handler(Looper.getMainLooper()).postDelayed({
            if (!completed) {
                completed = true
                runCatching { manager.removeUpdates(listener) }
                onFailure()
            }
        }, 18_000L)
    } catch (_: Exception) {
        onFailure()
    }
}

internal fun sendRainNotifications(context: Context, weather: WeatherSnapshot) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(
            android.app.NotificationChannel("qandil_rain", "هشدار بارش قندیل", android.app.NotificationManager.IMPORTANCE_HIGH)
        )
    }
    val preferences = context.getSharedPreferences("qandil_native", Context.MODE_PRIVATE)
    val next = weather.nextSixHourRain
    val dailyProbability = weather.daily.firstOrNull()?.rainProbability ?: 0
    val peakTime = next.second.orEmpty()
    val cityKey = weather.city.cacheKey
    if (next.first >= RAIN_ALERT_THRESHOLD && peakTime.isNotBlank()) {
        val key = "rain_alert_" + cityKey + "_" + peakTime
        if (!preferences.getBoolean(key, false)) {
            postRainNotification(context, 3501, "بارش در " + weather.city.name,
                "تا ساعت " + formatTime(peakTime) + " احتمال بارش " + fa(next.first) + "٪ پیش‌بینی شده است. ☔")
            preferences.edit().putBoolean(key, true).apply()
        }
    }
    val dayKey = "rain_day_" + cityKey + "_" + weather.daily.firstOrNull()?.date.orEmpty()
    if (dailyProbability >= TODAY_RAIN_THRESHOLD && !preferences.getBoolean(dayKey, false)) {
        postRainNotification(context, 3502, "امروز در " + weather.city.name + " بارانی است",
            "احتمال بارش امروز تا " + fa(dailyProbability) + "٪ پیش‌بینی شده است. چتر را فراموش نکنید!")
        preferences.edit().putBoolean(dayKey, true).apply()
    }
}

private fun postRainNotification(context: Context, id: Int, title: String, message: String) {
    val notification = NotificationCompat.Builder(context, "qandil_rain")
        .setSmallIcon(R.drawable.ic_stat_weather)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()
    runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
}
