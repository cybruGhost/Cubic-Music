package app.it.fast4x.rimusic.extensions.youtubelogin

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Reads only playlist shelves, retaining the account headers on every continuation. */
internal object YtmPlaylistReader {
    suspend fun playlists(browse: suspend (String?, String?) -> JSONObject): List<YtmPlaylist> {
        val result = linkedMapOf<String, YtmPlaylist>()
        pages("FEmusic_liked_playlists", browse) { page ->
            renderers(page, "musicTwoRowItemRenderer").forEach { item ->
                val rawId = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                val id = rawId.removePrefix("VL")
                val title = text(item.optJSONObject("title"))
                if ((rawId.startsWith("VL") || id.startsWith("PL") || id.startsWith("RD")) && id !in setOf("LM", "SE") && title.isNotBlank()) {
                    val subtitle = text(item.optJSONObject("subtitle"))
                    val image = thumbnail(item)
                    result[id] = YtmPlaylist(playlistId = id, browseId = id, rawPlaylistId = "VL$id",
                        title = title, name = title, thumbnail = image, thumbnailUrl = image, subtitle = subtitle)
                }
            }
        }
        if (result.isEmpty()) throw IOException("YouTube returned no playlist library rows")
        return result.values.toList()
    }

    suspend fun songs(id: String, browse: suspend (String?, String?) -> JSONObject): List<YtmSong> {
        val songs = mutableListOf<YtmSong>()
        pages("VL${id.removePrefix("VL")}", browse) { page ->
            val shelves = renderers(page, "musicPlaylistShelfRenderer") +
                renderers(page, "musicPlaylistShelfContinuation") +
                renderers(page, "musicShelfContinuation") +
                renderers(page, "appendContinuationItemsAction")
            if (shelves.isEmpty()) throw IOException("YouTube returned no playlist song shelf")
            val rows = shelves.flatMap { renderers(it, "musicResponsiveListItemRenderer") }
            val songsBeforePage = songs.size
            rows.forEach { item ->
                val data = item.optJSONObject("playlistItemData")
                val videoId = sequenceOf(
                    data?.optString("videoId"),
                    item.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")?.optString("videoId"),
                    item.optJSONObject("overlay")?.optJSONObject("musicItemThumbnailOverlayRenderer")
                        ?.optJSONObject("content")?.optJSONObject("musicPlayButtonRenderer")
                        ?.optJSONObject("playNavigationEndpoint")?.optJSONObject("watchEndpoint")?.optString("videoId"),
                    item.optJSONArray("flexColumns")?.optJSONObject(0)
                        ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
                        ?.optJSONArray("runs")?.optJSONObject(0)?.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("watchEndpoint")?.optString("videoId"),
                ).filterNotNull().firstOrNull { Regex("[A-Za-z0-9_-]{11}").matches(it) }.orEmpty()
                if (!Regex("[A-Za-z0-9_-]{11}").matches(videoId)) return@forEach
                val columns = item.optJSONArray("flexColumns") ?: return@forEach
                fun column(index: Int) = columns.optJSONObject(index)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
                val title = text(column(0))
                if (title.isBlank()) return@forEach
                val artistRefs = mutableListOf<YtmArtistRef>()
                var albumId = ""
                var album = ""
                for (index in 1 until columns.length()) {
                    val runs = column(index)?.optJSONArray("runs") ?: continue
                    for (r in 0 until runs.length()) {
                        val run = runs.optJSONObject(r) ?: continue
                        val endpointId = run.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                        when {
                            endpointId.startsWith("UC") -> artistRefs += YtmArtistRef(endpointId, run.optString("text"))
                            endpointId.startsWith("MPR") -> { albumId = endpointId; album = run.optString("text") }
                        }
                    }
                }
                val authors = artistRefs.distinctBy { it.id }
                val fixed = item.optJSONArray("fixedColumns")?.optJSONObject(0)?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.optJSONObject("text")
                val duration = text(fixed)
                val image = thumbnail(item)
                songs += YtmSong(id = videoId, videoId = videoId, title = title,
                    artist = authors.joinToString(", ") { it.name }.ifBlank { text(column(1)) },
                    artistsText = authors.joinToString(", ") { it.name }.ifBlank { text(column(1)) },
                    artistId = authors.firstOrNull()?.id.orEmpty(), artistIds = authors.map { it.id }, artists = authors,
                    album = album, albumId = albumId, thumbnail = image, thumbnailUrl = image,
                    duration = duration, durationText = duration, setVideoId = data?.optString("playlistSetVideoId").orEmpty(),
                    position = songs.size)
            }
            if (rows.isNotEmpty() && songs.size == songsBeforePage) {
                throw IOException("Playlist rows could not be decoded; existing songs were preserved")
            }
        }
        return songs
    }

    private suspend fun pages(id: String, browse: suspend (String?, String?) -> JSONObject, consume: (JSONObject) -> Unit) {
        var continuation: String? = null
        val seen = hashSetOf<String>()
        repeat(100) {
            currentCoroutineContext().ensureActive()
            val page = browse(if (continuation == null) id else null, continuation)
            val contents = page.opt("contents") ?: page.opt("continuationContents")
                ?: page.opt("onResponseReceivedActions") ?: page.opt("onResponseReceivedEndpoints")
                ?: throw IOException("YouTube returned no playlist contents")
            // Limit parsing to content shelves; menu and header suggestions are not songs.
            val root = JSONObject().put("contents", contents)
            consume(root)
            val next = renderers(root, "nextContinuationData").firstOrNull()?.optString("continuation")
                ?.takeIf { it.isNotBlank() }
                ?: renderers(root, "continuationCommand").firstOrNull()?.optString("token")?.takeIf { it.isNotBlank() }
            if (next == null) return
            if (!seen.add(next)) throw IOException("YouTube repeated a playlist continuation")
            continuation = next
        }
        throw IOException("Playlist continuation limit reached; existing songs were preserved")
    }

    private fun text(value: JSONObject?): String = value?.optJSONArray("runs")?.let { runs ->
        (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
    } ?: value?.optString("simpleText").orEmpty()

    private fun thumbnail(value: JSONObject): String = renderers(value, "musicThumbnailRenderer")
        .firstOrNull()?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { images ->
            (0 until images.length()).mapNotNull { images.optJSONObject(it) }.maxByOrNull { it.optInt("width") }?.optString("url")
        }.orEmpty()

    private fun renderers(value: Any?, key: String, depth: Int = 0): List<JSONObject> {
        if (depth > 30) return emptyList()
        return when (value) {
            is JSONObject -> value.optJSONObject(key)?.let(::listOf)
                ?: value.keys().asSequence().flatMap { renderers(value.opt(it), key, depth + 1) }.toList()
            is JSONArray -> (0 until value.length()).flatMap { renderers(value.opt(it), key, depth + 1) }
            else -> emptyList()
        }
    }
}
