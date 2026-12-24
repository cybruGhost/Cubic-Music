package app.it.fast4x.rimusic.ui.screens.player

import android.util.Xml
import java.io.StringReader
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser

/**
 * Word-timed TTML from the public lyric archive used by Square's Apple-style
 * lyrics. This is not an Apple Music API or an account integration. A miss leaves
 * Cubic's existing lyric providers untouched.
 */
internal object AppleStyleWordLyrics {
    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun find(title: String, artist: String, durationMs: Long): String? =
        withContext(Dispatchers.IO) {
            // Release variants can share a title and artist but have different timing.
            if (title.isBlank() || artist.isBlank() || durationMs <= 0L) return@withContext null
            val query = "https://lyrics-api.binimum.org/?track=${encode(title)}" +
                "&artist=${encode(artist)}&duration=${durationMs / 1_000L}"
            val results = get(query)?.let { runCatching { JSONObject(it).optJSONArray("results") }.getOrNull() }
                ?: return@withContext null
            val normalizedTitle = identity(title)
            val normalizedArtist = identity(artist)
            val candidates = (0 until results.length()).mapNotNull(results::optJSONObject)
                .filter { result ->
                    result.optString("timing_type").equals("word", true) &&
                        identity(result.optString("track_name")) == normalizedTitle &&
                        identity(result.optString("artist_name")) == normalizedArtist &&
                        abs(result.optLong("duration") * 1_000L - durationMs) <= 8_000L
                }
                .sortedBy { abs(it.optLong("duration") * 1_000L - durationMs) }
            for (candidate in candidates.take(3)) {
                val url = candidate.optString("lyricsUrl")
                // The search response is remote data. Never follow it to a local/private host.
                val host = runCatching { java.net.URI(url).host.orEmpty() }.getOrDefault("")
                if (!url.startsWith("https://") || (host != "lrc.red" && !host.endsWith(".lrc.red"))) continue
                val ttml = get(url) ?: continue
                parseTtmlAsEnhancedLrc(ttml)?.let { return@withContext it }
            }
            null
        }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder().url(url)
            .header("Accept", "application/json, application/ttml+xml, application/xml")
            .header("User-Agent", "CubicMusic/2.0")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()?.takeIf { it.length in 1..1_000_000 }
        }
    }.getOrNull()

    private data class TimedWord(val text: String, val startMs: Long, val endMs: Long)

    private fun parseTtmlAsEnhancedLrc(raw: String): String? = runCatching {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(StringReader(raw))
        }
        val output = mutableListOf<String>()
        var lineStart: Long? = null
        var lineText = StringBuilder()
        var words = mutableListOf<TimedWord>()
        var spanStart: Long? = null
        var spanEnd: Long? = null
        var spanText = StringBuilder()
        var insideLine = false
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "p" -> {
                        insideLine = true
                        lineStart = timeMs(parser.getAttributeValue(null, "begin"))
                        lineText = StringBuilder()
                        words = mutableListOf()
                    }
                    "span" -> if (insideLine) {
                        spanStart = timeMs(parser.getAttributeValue(null, "begin"))
                        spanEnd = timeMs(parser.getAttributeValue(null, "end"))
                        spanText = StringBuilder()
                    }
                    "br" -> if (insideLine) lineText.append(' ')
                }
                XmlPullParser.TEXT -> if (insideLine) {
                    val piece = parser.text.orEmpty()
                    lineText.append(piece)
                    if (spanStart != null) spanText.append(piece)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "span" -> {
                        val start = spanStart
                        val text = spanText.toString().trim()
                        if (start != null && text.isNotEmpty()) {
                            words += TimedWord(text, start, (spanEnd ?: start + 300L).coerceAtLeast(start + 1L))
                        }
                        spanStart = null
                        spanEnd = null
                    }
                    "p" -> {
                        val start = lineStart ?: words.firstOrNull()?.startMs
                        val text = lineText.toString().replace(Regex("\\s+"), " ").trim()
                        if (start != null && text.isNotEmpty() && words.isNotEmpty()) {
                            val stamp = "[%02d:%02d.%02d]".format(
                                Locale.US, start / 60_000L, (start / 1_000L) % 60L,
                                (start % 1_000L) / 10L,
                            )
                            output += stamp + text
                            output += words.joinToString("|", prefix = "<", postfix = ">") { word ->
                                val safeText = word.text.replace('|', ' ').trim()
                                "$safeText:${word.startMs / 1_000.0}:${word.endMs / 1_000.0}"
                            }
                        }
                        insideLine = false
                    }
                }
            }
        }
        output.takeIf { it.size >= 8 }?.joinToString("\n")
    }.getOrNull()

    private fun timeMs(raw: String?): Long? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val seconds = when {
            value.endsWith("ms") -> return value.dropLast(2).toDoubleOrNull()?.toLong()
            value.endsWith("s") -> value.dropLast(1).toDoubleOrNull()
            ':' in value -> {
                val parts = value.split(':')
                var total = 0.0
                for (part in parts) total = total * 60.0 + (part.toDoubleOrNull() ?: return null)
                total
            }
            else -> value.toDoubleOrNull()
        } ?: return null
        return (seconds * 1_000.0).toLong().takeIf { it >= 0L }
    }

    private fun identity(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
