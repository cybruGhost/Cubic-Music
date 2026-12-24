package app.it.fast4x.rimusic.utils

import app.cubic.android.core.network.NetworkClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import org.w3c.dom.Element
import timber.log.Timber
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

data class BetterLyricsResult(
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val matchScore: Double,
)

object BetterLyricsProvider {
    private const val BASE_URL = "https://lyrics-api.boidu.dev/"
    private const val MINIMUM_EXACT_MATCH_SCORE = 0.99

    suspend fun lyrics(
        title: String,
        artist: String,
        album: String? = null,
        durationSeconds: Int = -1
    ): BetterLyricsResult? = withContext(Dispatchers.IO) {
        if (title.isBlank() || artist.isBlank() || durationSeconds <= 0) return@withContext null

        runCatching {
            val url = (BASE_URL + "getLyrics").toHttpUrl().newBuilder()
                .addQueryParameter("s", title.trim())
                .addQueryParameter("a", artist.trim())
                .addQueryParameter("d", durationSeconds.toString())
                .apply {
                    album?.trim()?.takeIf(String::isNotBlank)?.let {
                        addQueryParameter("al", it)
                    }
                }
                .build()

            NetworkClientFactory.getClientWithTimeout(10, 20)
                .newCall(Request.Builder().url(url).get().build())
                .execute()
                .use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string().orEmpty().trim()
                    if (!body.startsWith("{")) return@use null

                    val payload = JSONObject(body)
                    val reportedScore = payload.optDouble("score", Double.NaN)
                    if (payload.has("score") && !isExactMetadataScore(reportedScore)) return@use null
                    val score = reportedScore.takeIf(Double::isFinite) ?: 1.0

                    payload.optLong("trackDurationMs")
                        .takeIf { it > 0L }
                        ?.let { matchedDurationMs ->
                            if (abs(matchedDurationMs - durationSeconds * 1_000L) > LYRICS_DURATION_TOLERANCE_SECONDS * 1_000L) {
                                return@use null
                            }
                        }

                    val responseTitle = payload.optString("trackName")
                        .ifBlank { payload.optString("title") }
                        .takeIf(String::isNotBlank)
                    val responseArtist = payload.optString("artistName")
                        .ifBlank { payload.optString("artist") }
                        .takeIf(String::isNotBlank)
                    val responseAlbum = payload.optString("albumName")
                        .ifBlank { payload.optString("album") }
                        .takeIf(String::isNotBlank)
                    if (responseTitle != null || responseArtist != null || responseAlbum != null) {
                        if (!lyricsMetadataMatches(
                                expectedTitle = title,
                                expectedArtist = artist,
                                expectedAlbum = album,
                                expectedDurationSeconds = durationSeconds.toLong(),
                                candidateTitle = responseTitle,
                                candidateArtist = responseArtist,
                                candidateAlbum = responseAlbum,
                                candidateDurationSeconds = payload.optLong("trackDurationMs")
                                    .takeIf { it > 0L }
                                    ?.div(1_000L)
                                    ?: durationSeconds.toLong(),
                            )
                        ) return@use null
                    }

                    val ttml = payload.optString("ttml")
                        .ifBlank { payload.optString("lyrics") }
                    val parsed = parseTtml(
                        ttml = ttml,
                        expectedTitle = title,
                        expectedArtist = artist,
                        expectedAlbum = album,
                        expectedDurationSeconds = durationSeconds,
                    ) ?: return@use null
                    val safeSynced = parsed.syncedLyrics
                        ?.takeIf { timedLyricsFitDuration(it, durationSeconds.toLong()) }
                    if (parsed.syncedLyrics != null && safeSynced == null && parsed.plainLyrics.isNullOrBlank()) {
                        return@use null
                    }

                    BetterLyricsResult(
                        syncedLyrics = safeSynced,
                        plainLyrics = parsed.plainLyrics,
                        matchScore = score,
                    )
                }
        }.onFailure {
            Timber.w(it, "BetterLyrics exact metadata request failed")
        }.getOrNull()
    }

    private fun isExactMetadataScore(score: Double): Boolean {
        if (!score.isFinite() || score <= 0.0) return false
        val normalized = if (score > 1.0) score / 100.0 else score
        return normalized >= MINIMUM_EXACT_MATCH_SCORE
    }

    private fun parseTtml(
        ttml: String,
        expectedTitle: String,
        expectedArtist: String,
        expectedAlbum: String?,
        expectedDurationSeconds: Int,
    ): BetterLyricsResult? {
        if (ttml.isBlank()) return null
        if (!ttml.trimStart().startsWith("<")) {
            return BetterLyricsResult(
                syncedLyrics = null,
                plainLyrics = ttml.trim(),
                matchScore = 1.0,
            )
        }

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val document = factory.newDocumentBuilder().parse(ttml.byteInputStream())
        val elements = document.getElementsByTagName("*")
        val ttmlDurationSeconds = (0 until elements.length)
            .asSequence()
            .mapNotNull { index ->
                val element = elements.item(index) as? Element ?: return@mapNotNull null
                val name = element.localName ?: element.tagName.substringAfter(':')
                if (name.equals("body", ignoreCase = true)) {
                    parseTimeSeconds(element.getAttribute("dur"))
                } else null
            }
            .firstOrNull()
        val ttmlArtist = (0 until elements.length)
            .asSequence()
            .mapNotNull { index ->
                val element = elements.item(index) as? Element ?: return@mapNotNull null
                val name = element.localName ?: element.tagName.substringAfter(':')
                element.textContent.trim().takeIf {
                    name.equals("name", ignoreCase = true) && it.isNotBlank()
                }
            }
            .firstOrNull()

        if (ttmlDurationSeconds != null &&
            abs(ttmlDurationSeconds - expectedDurationSeconds) > LYRICS_DURATION_TOLERANCE_SECONDS
        ) return null

        if (ttmlArtist != null && !lyricsMetadataMatches(
                expectedTitle = expectedTitle,
                expectedArtist = expectedArtist,
                expectedAlbum = expectedAlbum,
                expectedDurationSeconds = expectedDurationSeconds.toLong(),
                candidateTitle = expectedTitle,
                candidateArtist = ttmlArtist,
                candidateAlbum = expectedAlbum,
                candidateDurationSeconds = ttmlDurationSeconds?.toLong() ?: expectedDurationSeconds.toLong(),
            )
        ) return null

        val lines = buildList {
            for (index in 0 until elements.length) {
                val element = elements.item(index) as? Element ?: continue
                val name = element.localName ?: element.tagName.substringAfter(':')
                if (!name.equals("p", ignoreCase = true)) continue
                val text = element.textContent
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (text.isBlank()) continue
                add(parseTimeSeconds(element.getAttribute("begin")) to text)
            }
        }
        if (lines.isEmpty()) return null

        val plain = lines.joinToString("\n") { it.second }.trim().takeIf(String::isNotBlank)
        val synced = lines
            .filter { it.first != null }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n") { (seconds, text) ->
                "${formatLrcTimestamp(seconds ?: 0.0)}$text"
            }
            ?.takeIf(String::isNotBlank)

        return BetterLyricsResult(
            syncedLyrics = synced,
            plainLyrics = plain,
            matchScore = 1.0,
        )
    }

    private fun parseTimeSeconds(raw: String): Double? {
        val value = raw.trim()
        if (value.isBlank()) return null
        return when {
            value.endsWith("ms") -> value.removeSuffix("ms").toDoubleOrNull()?.div(1000.0)
            value.endsWith("s") -> value.removeSuffix("s").toDoubleOrNull()
            ":" in value -> {
                val parts = value.split(":")
                when (parts.size) {
                    3 -> parts[0].toDoubleOrNull()?.times(3600)
                        ?.plus(parts[1].toDoubleOrNull()?.times(60) ?: return null)
                        ?.plus(parts[2].toDoubleOrNull() ?: return null)
                    2 -> parts[0].toDoubleOrNull()?.times(60)
                        ?.plus(parts[1].toDoubleOrNull() ?: return null)
                    else -> null
                }
            }
            else -> value.toDoubleOrNull()
        }
    }

    private fun formatLrcTimestamp(seconds: Double): String {
        val totalCentiseconds = (seconds.coerceAtLeast(0.0) * 100).toLong()
        val minutes = totalCentiseconds / 6000
        val remainingSeconds = (totalCentiseconds % 6000) / 100
        val centiseconds = totalCentiseconds % 100
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, remainingSeconds, centiseconds)
    }
}
