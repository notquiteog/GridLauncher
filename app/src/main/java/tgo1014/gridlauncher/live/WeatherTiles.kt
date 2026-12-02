package tgo1014.gridlauncher.live

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** A place the user chose by name. Nothing here comes from the device's location. */
@Serializable
data class WeatherPlace(val name: String, val region: String = "", val latitude: Double, val longitude: Double) {
    val label: String get() = listOf(name, region).filter { it.isNotBlank() }.joinToString(", ")
}

@Serializable
data class WeatherDay(val date: String, val code: Int, val high: Int, val low: Int)

@Serializable
data class Weather(
    val place: WeatherPlace, val temperature: Int, val code: Int, val unit: String,
    val days: List<WeatherDay> = emptyList(), val fetched: Long = 0,
) {
    val condition: String get() = WeatherTiles.describe(code)
    val today: WeatherDay? get() = days.firstOrNull()
}

/**
 * The weather tile. The forecast comes from Open-Meteo, a free service that needs no key and no
 * account, for a place the user typed in. The launcher asks for no location permission: the only
 * thing that leaves the device is the coordinates of the town that was picked, and only while a
 * weather tile is actually on Start.
 */
object WeatherTiles {
    private const val PREFS = "weather"
    private const val FRESH_MILLIS = 30 * 60_000L
    private const val RETRY_MILLIS = 5 * 60_000L
    private const val MAX_BYTES = 256 * 1024
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow<Weather?>(null)
    val weather = state.asStateFlow()
    private val loaded = AtomicBoolean(false)
    private val fetching = AtomicBoolean(false)
    @Volatile private var lastAttempt = 0L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun restore(context: Context) {
        if (!loaded.compareAndSet(false, true)) return
        state.value = prefs(context).getString("last", null)?.let { runCatching { json.decodeFromString<Weather>(it) }.getOrNull() }
    }

    fun place(context: Context): WeatherPlace? {
        restore(context)
        return prefs(context).getString("place", null)?.let { runCatching { json.decodeFromString<WeatherPlace>(it) }.getOrNull() }
    }

    suspend fun choose(context: Context, place: WeatherPlace) {
        prefs(context).edit().putString("place", json.encodeToString(WeatherPlace.serializer(), place)).remove("last").apply()
        state.value = null
        lastAttempt = 0
        refresh(context, force = true)
    }

    /** What the tile shows: the temperature large, and the sky and the day's range under it. */
    fun detail(context: Context): Pair<String, String> {
        val place = place(context) ?: return "Weather" to "Tap to choose a place"
        val now = state.value?.takeIf { it.place == place } ?: return place.name to "Updating…"
        val range = now.today?.let { " · ${it.high}° / ${it.low}°" }.orEmpty()
        return "${now.temperature}°" to "${now.condition}$range"
    }

    /** Fetches when the forecast is stale. Safe to call often: it is rate limited here, not by the caller. */
    suspend fun refresh(context: Context, force: Boolean = false) {
        val place = place(context) ?: return
        val current = state.value?.takeIf { it.place == place }
        val clock = System.currentTimeMillis()
        if (!force && current != null && clock - current.fetched < FRESH_MILLIS) return
        if (!force && clock - lastAttempt < RETRY_MILLIS) return
        if (!fetching.compareAndSet(false, true)) return
        try {
            lastAttempt = clock
            val unit = unit()
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    parse(get("https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}" +
                        "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                        "&temperature_unit=$unit&timezone=auto&forecast_days=4"), place, unit, clock)
                }.getOrNull()
            } ?: return
            state.value = fetched
            prefs(context).edit().putString("last", json.encodeToString(Weather.serializer(), fetched)).apply()
        } finally { fetching.set(false) }
    }

    /** Towns matching [query], for the place picker. Empty for a failed request as for no match. */
    suspend fun search(query: String): List<WeatherPlace> = withContext(Dispatchers.IO) {
        val name = query.trim().take(80)
        if (name.length < 2) return@withContext emptyList()
        runCatching {
            parsePlaces(get("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(name, "UTF-8")}&count=6&format=json"))
        }.getOrDefault(emptyList())
    }

    private fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            check(connection.responseCode == 200) { "Weather service answered ${connection.responseCode}" }
            // Bounded, so a misbehaving server cannot hand the launcher an endless body.
            val bytes = connection.inputStream.use { it.readNBytes(MAX_BYTES + 1) }
            check(bytes.size <= MAX_BYTES) { "Weather response too large" }
            return bytes.toString(Charsets.UTF_8)
        } finally { connection.disconnect() }
    }

    internal fun parse(body: String, place: WeatherPlace, unit: String, fetched: Long): Weather {
        val root = json.parseToJsonElement(body).jsonObject
        val current = root.getValue("current").jsonObject
        val daily = root["daily"]?.jsonObject
        val dates = daily?.get("time")?.jsonArray.orEmpty()
        val days = dates.indices.mapNotNull { index ->
            runCatching {
                WeatherDay(dates[index].jsonPrimitive.content, daily!!.number("weather_code", index).roundToInt(),
                    daily.number("temperature_2m_max", index).roundToInt(), daily.number("temperature_2m_min", index).roundToInt())
            }.getOrNull()
        }
        return Weather(place, current.getValue("temperature_2m").jsonPrimitive.double.roundToInt(),
            current.getValue("weather_code").jsonPrimitive.int, unit, days.take(4), fetched)
    }

    private fun JsonObject.number(key: String, index: Int) = getValue(key).jsonArray[index].jsonPrimitive.double

    internal fun parsePlaces(body: String): List<WeatherPlace> =
        json.parseToJsonElement(body).jsonObject["results"]?.jsonArray.orEmpty().mapNotNull { entry ->
            runCatching {
                val result = entry.jsonObject
                WeatherPlace(
                    name = result.getValue("name").jsonPrimitive.content.take(80),
                    region = listOfNotNull(result["admin1"]?.jsonPrimitive?.content, result["country"]?.jsonPrimitive?.content)
                        .filter { it.isNotBlank() }.joinToString(", ").take(80),
                    latitude = result.getValue("latitude").jsonPrimitive.double.also { require(it in -90.0..90.0) },
                    longitude = result.getValue("longitude").jsonPrimitive.double.also { require(it in -180.0..180.0) },
                )
            }.getOrNull()
        }

    /** Fahrenheit where the locale's country uses it, Celsius everywhere else. */
    internal fun unit(country: String = java.util.Locale.getDefault().country): String =
        if (country.uppercase() in setOf("US", "BS", "BZ", "KY", "PW", "LR", "FM", "MH")) "fahrenheit" else "celsius"

    /** WMO weather interpretation codes, as Open-Meteo reports them. */
    fun describe(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Snow grains"
        80, 81 -> "Showers"
        82 -> "Heavy showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm, hail"
        else -> "Weather"
    }

    /** A short weekday for a forecast row, from the ISO date the service returned. */
    fun weekday(date: String): String = runCatching {
        java.time.LocalDate.parse(date).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
    }.getOrDefault("")
}
