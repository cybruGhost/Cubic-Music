/* Internet-radio catalog adapted from iTune's GPL-3.0 radio feature. */
package app.it.fast4x.rimusic.radio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.TimeUnit

internal object OnlineRadioRepository {
    private const val PREFS = "cubic_online_radio"
    private const val KEY_COUNTRY_CODE = "country_code"
    private const val KEY_COUNTRY_NAME = "country_name"
    private const val KEY_COUNTRY_API_NAME = "country_api_name"
    private const val KEY_CITY = "city"
    private const val KEY_FAVORITES = "favorites"

    private val mirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
    )
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun savedCountry(context: Context): RadioCountryOption? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_COUNTRY_CODE, null)?.uppercase(Locale.ROOT)?.takeIf { it.length == 2 } ?: return null
        val name = prefs.getString(KEY_COUNTRY_NAME, code) ?: code
        val apiName = prefs.getString(KEY_COUNTRY_API_NAME, name) ?: name
        return RadioCountryOption(code, name, apiName, 0)
    }

    fun saveCountry(context: Context, country: RadioCountryOption) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_COUNTRY_CODE, country.code)
            .putString(KEY_COUNTRY_NAME, country.name)
            .putString(KEY_COUNTRY_API_NAME, country.apiName)
            .apply()
    }

    fun savedCity(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_CITY, RADIO_ALL_CITIES)?.takeIf(String::isNotBlank) ?: RADIO_ALL_CITIES

    fun saveCity(context: Context, city: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CITY, city).apply()
    }

    fun loadFavorites(context: Context): List<OnlineRadioStation> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null) ?: return emptyList()
        return runCatching { parseStations(JSONArray(raw), null) }.getOrDefault(emptyList())
    }

    fun saveFavorites(context: Context, stations: List<OnlineRadioStation>) {
        val array = JSONArray()
        stations.forEach { station ->
            array.put(JSONObject().apply {
                put("stationuuid", station.uuid)
                put("name", station.name)
                put("url_resolved", station.streamUrl)
                put("url", station.fallbackUrl)
                put("homepage", station.homepage)
                put("favicon", station.faviconUrl.orEmpty())
                put("countrycode", station.countryCode)
                put("country", station.countryName)
                put("state", station.cityState)
                put("language", station.language)
                put("tags", station.tags.joinToString(","))
                put("codec", station.codec)
                put("bitrate", station.bitrateKbps)
                put("votes", station.votes)
                put("hls", if (station.isHls) 1 else 0)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_FAVORITES, array.toString()).apply()
    }

    suspend fun countries(): List<RadioCountryOption> = withContext(Dispatchers.IO) {
        val json = getJson("/json/countries?order=stationcount&reverse=true&hidebroken=true") ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(json)
            buildList {
                for (index in 0 until arr.length()) {
                    val item = arr.optJSONObject(index) ?: continue
                    val code = item.optString("iso_3166_1").trim().uppercase(Locale.ROOT)
                    val name = item.optString("name").trim()
                    if (code.length == 2 && name.isNotBlank()) {
                        add(RadioCountryOption(code, name, item.optString("name", name), item.optInt("stationcount")))
                    }
                }
            }.distinctBy { it.code }
        }.getOrDefault(emptyList())
    }

    suspend fun cities(country: RadioCountryOption): List<RadioCityOption> = withContext(Dispatchers.IO) {
        val json = getJson("/json/states/${Uri.encode(country.apiName)}/?order=stationcount&reverse=true&hidebroken=true")
            ?: return@withContext listOf(RadioCityOption(RADIO_ALL_CITIES, country.stationCount))
        val parsed = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (index in 0 until arr.length()) {
                    val item = arr.optJSONObject(index) ?: continue
                    val name = item.optString("name").trim()
                    val count = item.optInt("stationcount")
                    if (name.isNotBlank() && count > 0) add(RadioCityOption(name, count))
                }
            }.distinctBy { it.name.trim().lowercase(Locale.ROOT) }
                .sortedWith(compareByDescending<RadioCityOption> { it.stationCount }.thenBy { it.name })
        }.getOrDefault(emptyList())
        listOf(RadioCityOption(RADIO_ALL_CITIES, country.stationCount)) + parsed
    }

    suspend fun stationPage(country: RadioCountryOption, city: String, offset: Int): RadioStationPage = withContext(Dispatchers.IO) {
        val path = buildString {
            append("/json/stations/search?countrycode=").append(Uri.encode(country.code))
            if (city != RADIO_ALL_CITIES) append("&state=").append(Uri.encode(city)).append("&stateExact=true")
            append("&limit=").append(RADIO_PAGE_SIZE)
                .append("&offset=").append(offset.coerceAtLeast(0))
                .append("&hidebroken=true&order=clickcount&reverse=true")
        }
        val json = getJson(path) ?: return@withContext RadioStationPage(emptyList(), 0, false)
        val items = runCatching { JSONArray(json) }.getOrNull() ?: return@withContext RadioStationPage(emptyList(), 0, false)
        val stations = parseStations(items, country)
        RadioStationPage(stations, items.length(), items.length() >= RADIO_PAGE_SIZE)
    }

    suspend fun search(country: RadioCountryOption, city: String, query: String): List<OnlineRadioStation> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val path = buildString {
            append("/json/stations/search?countrycode=").append(Uri.encode(country.code))
            if (city != RADIO_ALL_CITIES) append("&state=").append(Uri.encode(city)).append("&stateExact=true")
            append("&name=").append(Uri.encode(clean)).append("&limit=80&hidebroken=true&order=clickcount&reverse=true")
        }
        val json = getJson(path) ?: return@withContext emptyList()
        val items = runCatching { JSONArray(json) }.getOrNull() ?: return@withContext emptyList()
        parseStations(items, country)
    }

    private fun getJson(path: String): String? {
        var lastFailure: Throwable? = null
        var lastStatus: Int? = null
        for (mirror in mirrors) {
            val request = Request.Builder().url(mirror + path).header("User-Agent", "Cubic-Music/OnlineRadio").get().build()
            val response = runCatching { client.newCall(request).execute() }
                .onFailure { lastFailure = it }
                .getOrNull() ?: continue
            response.use {
                if (it.isSuccessful) {
                    it.body?.string()?.takeIf(String::isNotBlank)?.let { body -> return body }
                }
                lastStatus = it.code
            }
        }
        val route = path.substringBefore('?')
        if (lastFailure != null) Timber.w(lastFailure, "Online radio catalog request failed route=%s http=%s", route, lastStatus)
        else Timber.w("Online radio catalog request failed route=%s http=%s", route, lastStatus)
        return null
    }

    private fun parseStations(array: JSONArray, fallbackCountry: RadioCountryOption?): List<OnlineRadioStation> = buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("stationuuid").cleanJsonValue()
            val name = item.optString("name").cleanJsonValue()
            val resolved = item.optString("url_resolved").cleanJsonValue()
            val fallback = item.optString("url").cleanJsonValue()
            val stream = resolved.ifBlank { fallback }
            if (id.isBlank() || name.isBlank() || !stream.isHttpUrl()) continue
            add(OnlineRadioStation(
                uuid = id,
                name = name,
                streamUrl = stream,
                fallbackUrl = fallback.takeIf { it != stream && it.isHttpUrl() }.orEmpty(),
                homepage = item.optString("homepage").cleanJsonValue(),
                faviconUrl = item.optString("favicon").cleanJsonValue().takeIf { it.isHttpUrl() },
                countryCode = item.optString("countrycode").cleanJsonValue().ifBlank { fallbackCountry?.code.orEmpty() },
                countryName = item.optString("country").cleanJsonValue().ifBlank { fallbackCountry?.name.orEmpty() },
                cityState = item.optString("state").cleanJsonValue(),
                language = item.optString("language").cleanJsonValue(),
                tags = item.optString("tags").cleanJsonValue().split(',').map(String::trim).filter(String::isNotBlank).take(8),
                codec = item.optString("codec").cleanJsonValue(),
                bitrateKbps = item.optInt("bitrate").coerceAtLeast(0),
                votes = item.optInt("votes").coerceAtLeast(0),
                isHls = item.optInt("hls") == 1 || stream.contains(".m3u8", ignoreCase = true),
            ))
        }
    }

    private fun String.cleanJsonValue(): String = trim().takeUnless { it == "null" }.orEmpty()

    private fun String.isHttpUrl(): Boolean = runCatching {
        val uri = Uri.parse(this)
        (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
            !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}

internal data class RadioStationPage(val stations: List<OnlineRadioStation>, val rawCount: Int, val hasMore: Boolean)
