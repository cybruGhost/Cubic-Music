package app.it.fast4x.rimusic.utils

import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.bodies.SearchBody
import it.fast4x.innertube.requests.searchPage
import it.fast4x.innertube.utils.from
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException

data class InnertubeSearchResult(
    val id: String,
    val type: String,
    val title: String,
    val author: String,
    val thumbnailUrl: String?,
    val durationText: String?,
    val viewCountText: String?,
    val description: String? = null,
    val authorVerified: Boolean = false,
)

object InnertubeSearchClient {
    suspend fun search(query: String, type: String? = null): Result<List<InnertubeSearchResult>> =
        runCatching {
            val normalizedQuery = query.trim()
            require(normalizedQuery.isNotBlank()) { "Search query is blank" }

            val results = when (type?.trim()?.lowercase()) {
                "song", "music", "track" -> searchSongs(normalizedQuery)
                "video" -> searchVideos(normalizedQuery)
                "artist", "channel" -> searchArtists(normalizedQuery)
                "playlist" -> searchPlaylists(normalizedQuery)
                else -> coroutineScope {
                    listOf(
                        async { searchSongs(normalizedQuery) },
                        async { searchVideos(normalizedQuery) },
                        async { searchArtists(normalizedQuery) },
                        async { searchPlaylists(normalizedQuery) },
                    ).awaitAll().flatten()
                }
            }

            results
                .filter { it.id.isNotBlank() && it.title.isNotBlank() }
                .distinctBy { "${it.type}:${it.id}" }
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }

    private suspend fun searchSongs(query: String): List<InnertubeSearchResult> =
        Innertube.searchPage<Innertube.SongItem>(
            body = SearchBody(query = query, params = Innertube.SearchFilter.Song.value),
            fromMusicShelfRendererContent = Innertube.SongItem::from,
        )?.getOrThrow()?.items.orEmpty().map { item ->
            InnertubeSearchResult(
                id = item.key,
                type = "song",
                title = item.title.orEmpty(),
                author = item.authors.orEmpty().joinToString(", ") { it.name.orEmpty() },
                thumbnailUrl = item.thumbnail?.url,
                durationText = item.durationText,
                viewCountText = null,
                description = item.album?.name,
            )
        }

    private suspend fun searchVideos(query: String): List<InnertubeSearchResult> =
        Innertube.searchPage<Innertube.VideoItem>(
            body = SearchBody(query = query, params = Innertube.SearchFilter.Video.value),
            fromMusicShelfRendererContent = Innertube.VideoItem::from,
        )?.getOrThrow()?.items.orEmpty().map { item ->
            InnertubeSearchResult(
                id = item.key,
                type = "video",
                title = item.title.orEmpty(),
                author = item.authors.orEmpty().joinToString(", ") { it.name.orEmpty() },
                thumbnailUrl = item.thumbnail?.url,
                durationText = item.durationText,
                viewCountText = item.viewsText,
            )
        }

    private suspend fun searchArtists(query: String): List<InnertubeSearchResult> =
        Innertube.searchPage<Innertube.ArtistItem>(
            body = SearchBody(query = query, params = Innertube.SearchFilter.Artist.value),
            fromMusicShelfRendererContent = Innertube.ArtistItem::from,
        )?.getOrThrow()?.items.orEmpty().map { item ->
            InnertubeSearchResult(
                id = item.key,
                type = "artist",
                title = item.title.orEmpty(),
                author = "",
                thumbnailUrl = item.thumbnail?.url,
                durationText = null,
                viewCountText = item.subscribersCountText,
                description = item.description,
            )
        }

    private suspend fun searchPlaylists(query: String): List<InnertubeSearchResult> = coroutineScope {
        listOf(
            async { searchPlaylistType(query, Innertube.SearchFilter.CommunityPlaylist) },
            async { searchPlaylistType(query, Innertube.SearchFilter.FeaturedPlaylist) },
        ).awaitAll().flatten().distinctBy { it.id }
    }

    private suspend fun searchPlaylistType(
        query: String,
        filter: Innertube.SearchFilter,
    ): List<InnertubeSearchResult> =
        Innertube.searchPage<Innertube.PlaylistItem>(
            body = SearchBody(query = query, params = filter.value),
            fromMusicShelfRendererContent = Innertube.PlaylistItem::from,
        )?.getOrThrow()?.items.orEmpty().map { item ->
            InnertubeSearchResult(
                id = item.key,
                type = "playlist",
                title = item.title.orEmpty(),
                author = item.channel?.name.orEmpty(),
                thumbnailUrl = item.thumbnail?.url,
                durationText = null,
                viewCountText = item.songCount?.let { "$it songs" },
                description = item.description,
            )
        }
}
