package app.it.fast4x.rimusic.utils

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

internal const val LYRICS_DURATION_TOLERANCE_SECONDS = 3L
private const val LYRICS_TIMELINE_GRACE_MS = 5_000L

private val featuredArtistClause = Regex(
    """(?i)[\(\[\{]\s*(?:feat(?:uring)?|ft)\.?\s+([^\)\]\}]+)[\)\]\}]"""
)
private val lrcTimestamp = Regex("""\[(\d{1,3}):(\d{2})(?:[\.:](\d{1,3}))?]""")
private val lrcOffset = Regex("""(?im)^\[offset:([+-]?\d+)]\s*$""")

private fun normalizedWords(value: String): List<String> =
    Normalizer.normalize(value, Normalizer.Form.NFKD)
        .replace(Regex("""\p{M}+"""), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
        .trim()
        .split(Regex("""\s+"""))
        .filter(String::isNotBlank)

private fun titleIdentity(value: String): String =
    normalizedWords(value.replace(featuredArtistClause, " ")).joinToString(" ")

private fun artistIdentity(artist: String, title: String): Set<String> {
    val featuredArtists = featuredArtistClause.findAll(title)
        .map { it.groupValues[1] }
        .joinToString(" ")

    return normalizedWords("$artist $featuredArtists")
        .filterNot { it == "feat" || it == "featuring" || it == "ft" }
        .toSet()
}

private fun albumIdentity(value: String): String = normalizedWords(value).joinToString(" ")

internal fun lyricsMetadataMatches(
    expectedTitle: String,
    expectedArtist: String,
    expectedAlbum: String?,
    expectedDurationSeconds: Long,
    candidateTitle: String?,
    candidateArtist: String?,
    candidateAlbum: String?,
    candidateDurationSeconds: Long?,
    expectedVideoId: String? = null,
    candidateVideoId: String? = null,
): Boolean {
    if (expectedTitle.isBlank() || expectedArtist.isBlank() || expectedDurationSeconds <= 0L) return false
    if (candidateTitle.isNullOrBlank() || candidateArtist.isNullOrBlank()) return false

    val expectedTitleIdentity = titleIdentity(expectedTitle)
    val candidateTitleIdentity = titleIdentity(candidateTitle)
    if (expectedTitleIdentity.isBlank() || expectedTitleIdentity != candidateTitleIdentity) return false

    val expectedArtists = artistIdentity(expectedArtist, expectedTitle)
    val candidateArtists = artistIdentity(candidateArtist, candidateTitle)
    if (expectedArtists.isEmpty() || expectedArtists != candidateArtists) return false

    expectedAlbum?.takeIf(String::isNotBlank)?.let { album ->
        if (candidateAlbum.isNullOrBlank() || albumIdentity(album) != albumIdentity(candidateAlbum)) {
            return false
        }
    }

    val candidateDuration = candidateDurationSeconds ?: return false
    if (
        candidateDuration <= 0L ||
        abs(candidateDuration - expectedDurationSeconds) > LYRICS_DURATION_TOLERANCE_SECONDS
    ) {
        return false
    }

    expectedVideoId?.takeIf(String::isNotBlank)?.let { videoId ->
        if (candidateVideoId.isNullOrBlank() || candidateVideoId != videoId) return false
    }

    return true
}

internal fun timedLyricsFitDuration(
    timedLyrics: String,
    expectedDurationSeconds: Long,
): Boolean {
    if (timedLyrics.isBlank() || expectedDurationSeconds <= 0L) return false

    val timestamps = lrcTimestamp.findAll(timedLyrics).mapNotNull { match ->
        val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
        if (seconds !in 0L..59L) return@mapNotNull null
        val fraction = match.groupValues[3]
            .padEnd(3, '0')
            .take(3)
            .toLongOrNull()
            ?: 0L
        (minutes * 60_000L) + (seconds * 1_000L) + fraction
    }.toList()

    if (timestamps.isEmpty()) return false

    val offsetMs = lrcOffset.find(timedLyrics)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    val earliest = timestamps.min() + offsetMs
    val latest = timestamps.max() + offsetMs
    val durationMs = expectedDurationSeconds * 1_000L

    return earliest >= -LYRICS_TIMELINE_GRACE_MS && latest <= durationMs + LYRICS_TIMELINE_GRACE_MS
}
