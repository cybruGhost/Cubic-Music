package app.it.fast4x.rimusic.service

import app.it.fast4x.rimusic.models.Song
import org.json.JSONObject

/** Metadata stored inside the local Media3 download record for database-independent recovery. */
object DownloadedMediaMetadata {
    private const val PREFIX = "CUBIC_DOWNLOAD_V1:"

    fun encode(song: Song): ByteArray = buildString {
        append(PREFIX)
        append(
            JSONObject()
                .put("title", song.title)
                .put("artist", song.artistsText)
                .put("duration", song.durationText)
                .put("artwork", song.thumbnailUrl)
                .toString()
        )
    }.encodeToByteArray()

    fun decode(songId: String, data: ByteArray?): Song {
        val raw = data?.decodeToString()?.trim().orEmpty()
        if (raw.startsWith(PREFIX)) {
            runCatching { JSONObject(raw.removePrefix(PREFIX)) }.getOrNull()?.let { json ->
                fun optional(name: String): String? = json.optString(name)
                    .trim()
                    .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

                return Song(
                    id = songId,
                    title = optional("title") ?: songId,
                    artistsText = optional("artist"),
                    durationText = optional("duration"),
                    thumbnailUrl = optional("artwork"),
                    totalPlayTimeMs = 1L,
                )
            }
        }

        val separator = " - "
        val hasArtist = separator in raw
        return Song(
            id = songId,
            title = if (hasArtist) raw.substringAfter(separator).ifBlank { songId }
                else raw.ifBlank { songId },
            artistsText = if (hasArtist) raw.substringBefore(separator).takeIf(String::isNotBlank)
                else null,
            durationText = null,
            thumbnailUrl = null,
            totalPlayTimeMs = 1L,
        )
    }

    fun displayLabel(songId: String, data: ByteArray?): String = decode(songId, data).let { song ->
        listOfNotNull(song.artistsText, song.title.takeIf(String::isNotBlank))
            .joinToString(" - ")
            .ifBlank { songId }
    }
}
