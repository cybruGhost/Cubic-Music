/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.data.library

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class TrackPlaylistSource(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
)

@Immutable
data class DownloadedPlaylistRecord(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
    val songs: List<SavedSongMetadata> = emptyList(),
    val isWholePlaylistDownloaded: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class PlaybackPlaylistOrigin(
    val id: String,
    val name: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val trackIds: Set<String> = emptySet(),
    val trackTitles: Set<String> = emptySet(),
) {
    fun containsTrack(track: MusicTrack): Boolean =
        track.id in trackIds ||
            (track.title.isNotBlank() && track.title.lowercase() in trackTitles)
}

@Immutable
data class RecordedTrackAlbum(
    val albumId: String? = null,
    val albumName: String,
    val albumArtist: String = "",
)

@Immutable
data class DownloadedPlaylistItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val artworkUrls: List<String>,
    val songs: List<Song>,
    val totalBytes: Long,
    val totalPlaylistTracks: Int,
    val isWholePlaylistDownloaded: Boolean,
    val isAlbum: Boolean = false,
)

/**
 * Tracks:
 * 1) Playlists where the user explicitly downloaded individual songs or downloaded the whole playlist.
 * 2) Albums referenced by downloaded songs (via audio file tags + recorded album metadata).
 */
internal object DownloadedPlaylistStore {
    private const val PREFS_NAME = "itune_downloaded_playlists_v2"
    private const val KEY_PLAYLISTS = "downloaded_playlists_v2_json"
    private const val KEY_TRACK_FILES = "downloaded_track_files_v2_json"
    private const val KEY_TRACK_ALBUMS = "downloaded_track_albums_v2_json"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _playlists = MutableStateFlow<List<DownloadedPlaylistRecord>>(emptyList())
    val playlists: StateFlow<List<DownloadedPlaylistRecord>> = _playlists.asStateFlow()

    private val _albumsRevision = MutableStateFlow(0)
    val albumsRevision: StateFlow<Int> = _albumsRevision.asStateFlow()

    private val trackFileNames = ConcurrentHashMap<String, String>()
    private val trackAlbumsByFile = ConcurrentHashMap<String, RecordedTrackAlbum>()

    fun ensureInit(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = p
            _playlists.value = decodePlaylists(p.getString(KEY_PLAYLISTS, null))
            decodeTrackFiles(p.getString(KEY_TRACK_FILES, null)).forEach { (k, v) ->
                trackFileNames[k] = v
            }
            decodeTrackAlbums(p.getString(KEY_TRACK_ALBUMS, null)).forEach { (k, v) ->
                trackAlbumsByFile[k] = v
            }
        }
    }

    fun recordTrackFileName(
        context: Context,
        trackId: String,
        fileName: String,
        albumName: String? = null,
        albumId: String? = null,
        albumArtist: String? = null,
    ) {
        if (trackId.isBlank() || fileName.isBlank()) return
        ensureInit(context)
        synchronized(this) {
            trackFileNames[trackId] = fileName
            persistTrackFilesLocked()
            val cleanAlbum = albumName?.trim()?.takeIf { it.isNotBlank() }
            if (cleanAlbum != null) {
                trackAlbumsByFile[fileName.lowercase()] = RecordedTrackAlbum(
                    albumId = albumId?.trim()?.takeIf { it.isNotBlank() },
                    albumName = cleanAlbum,
                    albumArtist = albumArtist?.trim().orEmpty(),
                )
                persistTrackAlbumsLocked()
                _albumsRevision.value += 1
            }
        }
    }

    fun recordPlaylistTrackDownload(
        context: Context,
        playlistId: String,
        playlistName: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        track: MusicTrack,
    ) {
        if (playlistId.isBlank() || playlistName.isBlank()) return
        ensureInit(context)
        val norm = normalizeId(playlistId)
        val trackMeta = SavedSongMetadata.fromTrack(track)
        synchronized(this) {
            val current = _playlists.value
            val existing = current.firstOrNull { normalizeId(it.id) == norm }
            val mergedSongs = LinkedHashMap<String, SavedSongMetadata>().apply {
                existing?.songs?.forEach { put(it.id, it) }
                put(trackMeta.id, trackMeta)
            }.values.toList()
            val updated = DownloadedPlaylistRecord(
                id = existing?.id ?: playlistId,
                name = playlistName.ifBlank { existing?.name ?: "Playlist" },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl ?: track.thumbnailUrl,
                songs = mergedSongs,
                isWholePlaylistDownloaded = existing?.isWholePlaylistDownloaded == true,
                updatedAtMs = System.currentTimeMillis(),
            )
            val next = listOf(updated) + current.filterNot { normalizeId(it.id) == norm }
            _playlists.value = next
            persistPlaylistsLocked(next)
        }
    }

    fun recordWholePlaylistDownload(
        context: Context,
        id: String,
        name: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        songs: List<Song>,
    ) {
        if (id.isBlank() || name.isBlank() || songs.isEmpty()) return
        ensureInit(context)
        val norm = normalizeId(id)
        val metaSongs = songs.distinctBy { it.videoId }.map { SavedSongMetadata.fromSong(it) }
        synchronized(this) {
            val current = _playlists.value
            val existing = current.firstOrNull { normalizeId(it.id) == norm }
            val mergedSongs = LinkedHashMap<String, SavedSongMetadata>().apply {
                metaSongs.forEach { put(it.id, it) }
                existing?.songs?.forEach { if (it.id !in this) put(it.id, it) }
            }.values.toList()
            val updated = DownloadedPlaylistRecord(
                id = existing?.id ?: id,
                name = name.ifBlank { existing?.name ?: "Playlist" },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl,
                songs = mergedSongs,
                isWholePlaylistDownloaded = true,
                updatedAtMs = System.currentTimeMillis(),
            )
            val next = listOf(updated) + current.filterNot { normalizeId(it.id) == norm }
            _playlists.value = next
            persistPlaylistsLocked(next)
        }
    }

    fun buildDownloadedPlaylists(
        context: Context,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
    ): List<DownloadedPlaylistItem> {
        ensureInit(context)
        return buildItemsFromRecords(
            records = _playlists.value,
            entries = entries,
            recordedFileNames = trackFileNames,
        )
    }

    internal fun buildItemsFromRecords(
        records: List<DownloadedPlaylistRecord>,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
        recordedFileNames: Map<String, String> = emptyMap(),
    ): List<DownloadedPlaylistItem> {
        if (records.isEmpty() || entries.isEmpty()) return emptyList()
        val seenNormIds = HashSet<String>()
        val results = mutableListOf<Pair<Long, DownloadedPlaylistItem>>()

        records.sortedByDescending { it.updatedAtMs }.forEach { rec ->
            val norm = normalizeId(rec.id)
            if (norm.isBlank() || !seenNormIds.add(norm)) return@forEach

            val matchedSongs = mutableListOf<Song>()
            val seenMatched = HashSet<String>()
            rec.songs.forEach { meta ->
                val match = DownloadedAudioRepository.findMatchingEntry(
                    entries = entries,
                    title = meta.title,
                    artists = meta.artists,
                    recordedFileName = recordedFileNames[meta.id],
                ) ?: return@forEach
                val dedupeKey = match.song.localUri ?: meta.id
                if (!seenMatched.add(dedupeKey)) return@forEach
                val baseSong = meta.toSong()
                matchedSongs += baseSong.copy(
                    thumbnailUrl = match.song.thumbnailUrl ?: baseSong.thumbnailUrl,
                    localUri = match.song.localUri,
                    downloadFormat = match.song.downloadFormat,
                    localDateAddedSeconds = match.song.localDateAddedSeconds,
                    localFileSizeBytes = match.song.localFileSizeBytes,
                )
            }

            if (matchedSongs.isEmpty()) return@forEach

            val artUrls = buildList {
                matchedSongs.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.distinct().take(4).forEach(::add)
                if (isEmpty() && !rec.thumbnailUrl.isNullOrBlank()) {
                    add(rec.thumbnailUrl)
                }
            }
            val totalBytes = matchedSongs.sumOf { it.localFileSizeBytes ?: 0L }
            results += rec.updatedAtMs to DownloadedPlaylistItem(
                id = rec.id,
                name = rec.name,
                subtitle = rec.subtitle,
                artworkUrls = artUrls,
                songs = matchedSongs,
                totalBytes = totalBytes,
                totalPlaylistTracks = rec.songs.size,
                isWholePlaylistDownloaded = rec.isWholePlaylistDownloaded,
            )
        }

        return results
            .sortedByDescending { it.first }
            .map { it.second }
    }

    fun buildDownloadedAlbums(
        context: Context,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
    ): List<DownloadedPlaylistItem> {
        ensureInit(context)
        return buildAlbumsFromEntries(
            entries = entries,
            recordedAlbums = trackAlbumsByFile,
        )
    }

    internal fun buildAlbumsFromEntries(
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
        recordedAlbums: Map<String, RecordedTrackAlbum> = emptyMap(),
    ): List<DownloadedPlaylistItem> {
        if (entries.isEmpty()) return emptyList()

        data class TaggedEntry(
            val entry: DownloadedAudioRepository.DownloadedAudioEntry,
            val albumName: String,
            val albumId: String?,
            val albumArtist: String,
            val hasExplicitAlbumRecord: Boolean,
            val normAlbum: String,
            val normTitle: String,
        )

        val buckets = LinkedHashMap<String, MutableList<TaggedEntry>>()
        entries.forEach { entry ->
            val recorded = recordedAlbums[entry.fileName.lowercase()]
            val rawAlbum = recorded?.albumName?.takeIf { it.isNotBlank() }
                ?: entry.song.albumName?.trim()?.takeIf { it.isNotBlank() }
                ?: return@forEach
            val normAlbum = normalizeAlbumText(rawAlbum)
            if (normAlbum.isBlank()) return@forEach
            val normTitle = normalizeAlbumText(entry.song.title)
            val resolvedArtist = recorded?.albumArtist?.takeIf { it.isNotBlank() }
                ?: entry.albumArtist?.takeIf { it.isNotBlank() }
                ?: entry.song.artist
            val primaryArtist = resolvedArtist
                .substringBefore(",")
                .substringBefore("&")
                .trim()
            val albumId = recorded?.albumId?.takeIf { it.isNotBlank() } ?: entry.song.albumId?.takeIf { it.isNotBlank() }
            val key = if (albumId != null) {
                "alb_id:${normalizeId(albumId)}|$normAlbum"
            } else {
                "alb:$normAlbum"
            }

            // Merge same-named albums if one entry lacked albumId while another had it
            val targetKey = if (albumId != null && buckets.containsKey("alb:$normAlbum")) {
                "alb:$normAlbum"
            } else if (albumId == null) {
                buckets.keys.firstOrNull { it.endsWith("|$normAlbum") } ?: key
            } else {
                key
            }

            buckets.getOrPut(targetKey) { mutableListOf() }.add(
                TaggedEntry(
                    entry = entry,
                    albumName = rawAlbum,
                    albumId = albumId,
                    albumArtist = primaryArtist,
                    hasExplicitAlbumRecord = recorded != null,
                    normAlbum = normAlbum,
                    normTitle = normTitle,
                ),
            )
        }

        val albums = mutableListOf<Pair<Long, DownloadedPlaylistItem>>()
        buckets.forEach { (bucketKey, group) ->
            // Include only genuine albums:
            // - 2+ downloaded songs belong to the album, OR
            // - explicitly recorded with album metadata at download time, OR
            // - embedded album tag differs from the song's own title (filters MediaTagger's album=title fallback on singles)
            val isRealAlbum = group.size >= 2 ||
                group.any { it.hasExplicitAlbumRecord || (it.normTitle.isNotBlank() && it.normAlbum != it.normTitle) }
            if (!isRealAlbum) return@forEach

            val seenUris = HashSet<String>()
            val orderedSongs = group
                .filter { seenUris.add(it.entry.song.localUri ?: it.entry.fileName) }
                .sortedWith(
                    compareBy<TaggedEntry>(
                        { it.entry.song.trackNumber ?: Int.MAX_VALUE },
                        { -(it.entry.song.localDateAddedSeconds ?: 0L) },
                        { it.entry.song.title.lowercase() },
                    ),
                )
                .map { it.entry.song }

            if (orderedSongs.isEmpty()) return@forEach

            val displayAlbum = group
                .map { it.albumName }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?: group.first().albumName
            val distinctArtists = group.mapNotNull { it.albumArtist.takeIf(String::isNotBlank) }.distinct()
            val displaySubtitle = when {
                distinctArtists.isEmpty() -> "Album"
                distinctArtists.size == 1 -> distinctArtists.first()
                else -> "${distinctArtists.first()} & More"
            }
            val artUrls = orderedSongs
                .mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }
                .distinct()
                .take(4)
            val totalBytes = orderedSongs.sumOf { it.localFileSizeBytes ?: 0L }
            val latestAdded = orderedSongs.maxOfOrNull { it.localDateAddedSeconds ?: 0L } ?: 0L
            val resolvedId = group.firstNotNullOfOrNull { it.albumId } ?: bucketKey

            albums += latestAdded to DownloadedPlaylistItem(
                id = resolvedId,
                name = displayAlbum,
                subtitle = displaySubtitle,
                artworkUrls = artUrls,
                songs = orderedSongs,
                totalBytes = totalBytes,
                totalPlaylistTracks = orderedSongs.size,
                isWholePlaylistDownloaded = false,
                isAlbum = true,
            )
        }

        return albums
            .sortedWith(
                compareByDescending<Pair<Long, DownloadedPlaylistItem>> { it.first }
                    .thenByDescending { it.second.songs.size }
                    .thenBy { it.second.name.lowercase() },
            )
            .map { it.second }
    }

    internal fun normalizeAlbumText(raw: String): String =
        raw.replace(Regex("\\s*[\\(\\[](official\\s*(music\\s*)?(video|audio|lyric\\s*video|visualizer)|lyrics?|audio|deluxe|edition|hd|4k)[\\)\\]]", RegexOption.IGNORE_CASE), "")
            .lowercase()
            .replace(Regex("[^a-z0-9\\p{L}]"), "")

    internal fun normalizeId(id: String): String =
        id.trim()
            .removePrefix("yt_")
            .removePrefix("VL")

    private fun persistPlaylistsLocked(items: List<DownloadedPlaylistRecord>) {
        val arr = JSONArray()
        items.forEach { rec ->
            val songsArr = JSONArray()
            rec.songs.forEach { s ->
                songsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("artists", s.artists)
                        put("artistId", s.artistId ?: JSONObject.NULL)
                        put("album", s.album ?: JSONObject.NULL)
                        put("albumId", s.albumId ?: JSONObject.NULL)
                        put("thumbnailUrl", s.thumbnailUrl)
                        put("durationSec", s.durationSec)
                        put("isVideo", s.isVideo)
                        put("addedAtMs", s.addedAtMs)
                        put("isExplicit", s.isExplicit)
                    },
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("name", rec.name)
                    put("subtitle", rec.subtitle)
                    put("thumbnailUrl", rec.thumbnailUrl ?: JSONObject.NULL)
                    put("isWholePlaylistDownloaded", rec.isWholePlaylistDownloaded)
                    put("updatedAtMs", rec.updatedAtMs)
                    put("songs", songsArr)
                },
            )
        }
        prefs?.edit()?.putString(KEY_PLAYLISTS, arr.toString())?.apply()
    }

    private fun decodePlaylists(raw: String?): List<DownloadedPlaylistRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = o.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val songsArr = o.optJSONArray("songs")
                    val songs = buildList {
                        if (songsArr != null) {
                            for (j in 0 until songsArr.length()) {
                                val so = songsArr.optJSONObject(j) ?: continue
                                val sid = so.optString("id").takeIf { it.isNotBlank() } ?: continue
                                add(
                                    SavedSongMetadata(
                                        id = sid,
                                        title = so.optString("title"),
                                        artists = so.optString("artists"),
                                        artistId = so.optString("artistId").ifBlank { null },
                                        album = so.optString("album").ifBlank { null },
                                        albumId = so.optString("albumId").ifBlank { null },
                                        thumbnailUrl = so.optString("thumbnailUrl"),
                                        durationSec = so.optLong("durationSec", 0L),
                                        isVideo = so.optBoolean("isVideo", false),
                                        addedAtMs = so.optLong("addedAtMs", 0L),
                                        isExplicit = so.optBoolean("isExplicit", false),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        DownloadedPlaylistRecord(
                            id = id,
                            name = name,
                            subtitle = o.optString("subtitle"),
                            thumbnailUrl = o.optString("thumbnailUrl").ifBlank { null },
                            songs = songs,
                            isWholePlaylistDownloaded = o.optBoolean("isWholePlaylistDownloaded", false),
                            updatedAtMs = o.optLong("updatedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistTrackFilesLocked() {
        val obj = JSONObject()
        trackFileNames.forEach { (k, v) -> obj.put(k, v) }
        prefs?.edit()?.putString(KEY_TRACK_FILES, obj.toString())?.apply()
    }

    private fun decodeTrackFiles(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistTrackAlbumsLocked() {
        val obj = JSONObject()
        trackAlbumsByFile.forEach { (fileKey, info) ->
            obj.put(
                fileKey,
                JSONObject().apply {
                    put("albumId", info.albumId ?: JSONObject.NULL)
                    put("albumName", info.albumName)
                    put("albumArtist", info.albumArtist)
                },
            )
        }
        prefs?.edit()?.putString(KEY_TRACK_ALBUMS, obj.toString())?.apply()
    }

    private fun decodeTrackAlbums(raw: String?): Map<String, RecordedTrackAlbum> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val fileKey = keys.next()
                    val item = obj.optJSONObject(fileKey) ?: continue
                    val albumName = item.optString("albumName").takeIf { it.isNotBlank() } ?: continue
                    put(
                        fileKey,
                        RecordedTrackAlbum(
                            albumId = item.optString("albumId").ifBlank { null },
                            albumName = albumName,
                            albumArtist = item.optString("albumArtist"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }
}
