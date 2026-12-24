package app.it.fast4x.rimusic.utils

import androidx.core.content.edit
import androidx.media3.common.Player
import app.kreate.android.R
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.models.Song
import it.fast4x.innertube.Innertube
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

/** Reversible Home and queue exclusions; saved songs and listening history are untouched. */
object BlockedArtists {
    @Serializable
    data class Entry(
        val id: String,
        val name: String,
        val knownSongIds: Set<String> = emptySet(),
    )
    @Serializable
    data class SongEntry(val id: String, val title: String, val artistsText: String)

    private const val PREF_KEY = "home/blockedArtists/v1"
    private const val SONG_PREF_KEY = "home/blockedSongs/v1"
    private val separators = Regex("(?i)\\s*(?:,|;|&|•|·|\\b(?:feat|ft|featuring|with|and)\\.?\\s+)\\s*")
    private val mutableEntries = MutableStateFlow(readEntries())
    val entries: StateFlow<Set<Entry>> = mutableEntries
    private val mutableSongs = MutableStateFlow(readSongEntries())
    val songs: StateFlow<Set<SongEntry>> = mutableSongs

    private fun normalize(value: String): String = value.trim()
        .replace(Regex("\\s+"), " ")
        .lowercase(Locale.ROOT)

    private fun sameArtist(entry: Entry, id: String, name: String): Boolean {
        val artistId = id.trim()
        if (artistId.isNotEmpty() && entry.id.isNotEmpty()) return entry.id == artistId
        val normalizedName = normalize(name)
        return normalizedName.isNotEmpty() && normalize(entry.name) == normalizedName
    }

    private fun readEntries(): Set<Entry> = runCatching {
        appContext().preferences.getString(PREF_KEY, null)
            ?.let { Json.decodeFromString<List<Entry>>(it).toSet() }
            .orEmpty()
    }.getOrDefault(emptySet())

    private fun readSongEntries(): Set<SongEntry> = runCatching {
        appContext().preferences.getString(SONG_PREF_KEY, null)
            ?.let { Json.decodeFromString<List<SongEntry>>(it).toSet() }
            .orEmpty()
    }.getOrDefault(emptySet())

    fun isSongBlocked(id: String, snapshot: Set<SongEntry> = songs.value): Boolean =
        id.isNotBlank() && snapshot.any { it.id == id }

    @Synchronized
    fun toggleSong(song: Song): Boolean {
        if (song.id.isBlank()) return false
        val updated = mutableSongs.value.toMutableSet()
        val wasBlocked = isSongBlocked(song.id, updated)
        updated.removeAll { it.id == song.id }
        if (!wasBlocked) updated += SongEntry(song.id, song.title, song.artistsText.orEmpty())
        val next = updated.toSet()
        appContext().preferences.edit { putString(SONG_PREF_KEY, Json.encodeToString(next.toList())) }
        mutableSongs.value = next
        return !wasBlocked
    }

    @Synchronized
    fun unblockSong(id: String) {
        val updated = mutableSongs.value.filterNot { it.id == id }.toSet()
        appContext().preferences.edit { putString(SONG_PREF_KEY, Json.encodeToString(updated.toList())) }
        mutableSongs.value = updated
    }

    @Synchronized
    fun unblockArtist(id: String, name: String) {
        val updated = mutableEntries.value.filterNot { sameArtist(it, id, name) }.toSet()
        appContext().preferences.edit { putString(PREF_KEY, Json.encodeToString(updated.toList())) }
        mutableEntries.value = updated
    }

    fun isBlocked(id: String, name: String, snapshot: Set<Entry> = entries.value): Boolean {
        return snapshot.any { sameArtist(it, id, name) }
    }

    @Synchronized
    fun toggle(id: String, name: String, knownSongIds: Set<String> = emptySet()): Boolean {
        val artistId = id.trim()
        val artistName = name.trim()
        if (artistId.isEmpty() && artistName.isEmpty()) return false
        val updated = mutableEntries.value.toMutableSet()
        val wasBlocked = isBlocked(artistId, artistName, updated)
        if (wasBlocked) {
            updated.removeAll { sameArtist(it, artistId, artistName) }
        } else {
            updated += Entry(artistId, artistName, knownSongIds.filter(String::isNotBlank).toSet())
        }
        val next = updated.toSet()
        appContext().preferences.edit { putString(PREF_KEY, Json.encodeToString(next.toList())) }
        mutableEntries.value = next
        return !wasBlocked
    }

    @Synchronized
    fun addArtistSongIds(id: String, name: String, songIds: Set<String>) {
        if (songIds.isEmpty()) return
        val updated = mutableEntries.value.map { entry ->
            if (sameArtist(entry, id, name)) {
                entry.copy(knownSongIds = entry.knownSongIds + songIds)
            } else entry
        }.toSet()
        if (updated == mutableEntries.value) return
        appContext().preferences.edit { putString(PREF_KEY, Json.encodeToString(updated.toList())) }
        mutableEntries.value = updated
    }

    fun namesFromText(text: String): List<String> = text
        .split(separators)
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinctBy(::normalize)

    fun blocksArtistText(text: String, snapshot: Set<Entry> = entries.value): Boolean {
        if (text.isBlank() || snapshot.isEmpty()) return false
        return isBlocked("", text, snapshot) ||
            namesFromText(text).any { name -> isBlocked("", name, snapshot) }
    }

    fun blockedArtistForSong(song: Song, snapshot: Set<Entry> = entries.value): Entry? {
        if (snapshot.isEmpty()) return null
        val artistText = song.artistsText.orEmpty()
        return snapshot.firstOrNull { song.id.isNotBlank() && song.id in it.knownSongIds }
            ?: snapshot.firstOrNull { sameArtist(it, "", artistText) }
            ?: namesFromText(artistText).firstNotNullOfOrNull { name ->
                snapshot.firstOrNull { sameArtist(it, "", name) }
            }
    }

    fun blockedPlaybackMessage(song: Song): String {
        val blockedArtist = blockedArtistForSong(song)
        return when {
            blockedArtist != null -> appContext().getString(
                R.string.blocked_artist_cannot_play,
                blockedArtist.name.ifBlank { song.artistsText.orEmpty() }
            )
            isSongBlocked(song.id) -> appContext().getString(R.string.blocked_named_song_cannot_play, song.title)
            else -> appContext().getString(R.string.blocked_song_cannot_play)
        }
    }

    fun blocksSong(
        song: Song,
        artistSnapshot: Set<Entry> = entries.value,
        songSnapshot: Set<SongEntry> = songs.value,
    ): Boolean = isSongBlocked(song.id, songSnapshot) ||
        blockedArtistForSong(song, artistSnapshot) != null

    /** Apply a newly chosen block to the current queue, without touching saved playlists. */
    fun removeBlockedFromQueue(player: Player) {
        val count = player.mediaItemCount
        if (count == 0) return
        val artistSnapshot = entries.value
        val songSnapshot = songs.value
        val blocked = BooleanArray(count) { index ->
            blocksSong(player.getMediaItemAt(index).asSong, artistSnapshot, songSnapshot)
        }
        if (blocked.none { it }) return
        if (blocked.all { it }) player.pause()

        // Removing one row at a time rebuilds the Media3 timeline and fires player
        // callbacks repeatedly on the main thread. Remove adjacent rows as one range.
        var end = count
        while (end > 0) {
            if (!blocked[end - 1]) {
                end--
                continue
            }
            var start = end - 1
            while (start > 0 && blocked[start - 1]) start--
            player.removeMediaItems(start, end)
            end = start
        }
    }

    fun blocksHomeItem(
        type: String,
        title: String,
        artistsText: String,
        songId: String = "",
        artistId: String = "",
        artistIds: List<String> = emptyList(),
        artistSnapshot: Set<Entry> = entries.value,
        songSnapshot: Set<SongEntry> = songs.value,
    ): Boolean = when (type.lowercase(Locale.ROOT)) {
        "artist" -> isBlocked(artistId, title, artistSnapshot)
        "song", "video", "album" ->
            isSongBlocked(songId, songSnapshot) ||
                artistSnapshot.any { songId.isNotBlank() && songId in it.knownSongIds } ||
                artistIds.any { id -> isBlocked(id, "", artistSnapshot) } ||
                blocksArtistText(artistsText, artistSnapshot)
        else -> false
    }

    fun blocksInnertubeItem(
        item: Innertube.Item?,
        artistSnapshot: Set<Entry> = entries.value,
        songSnapshot: Set<SongEntry> = songs.value,
    ): Boolean = when (item) {
        is Innertube.SongItem -> {
            val songId = item.info?.endpoint?.videoId.orEmpty().ifBlank { item.key.orEmpty() }
            isSongBlocked(songId, songSnapshot) ||
                artistSnapshot.any { songId in it.knownSongIds } ||
                item.authors.orEmpty().any { author ->
                    isBlocked(author.endpoint?.browseId.orEmpty(), author.name.orEmpty(), artistSnapshot)
                }
        }
        is Innertube.VideoItem -> {
            val songId = item.info?.endpoint?.videoId.orEmpty().ifBlank { item.key.orEmpty() }
            isSongBlocked(songId, songSnapshot) ||
                artistSnapshot.any { songId in it.knownSongIds } ||
                item.authors.orEmpty().any { author ->
                    isBlocked(author.endpoint?.browseId.orEmpty(), author.name.orEmpty(), artistSnapshot)
                }
        }
        is Innertube.AlbumItem -> item.authors.orEmpty().any { author ->
            isBlocked(author.endpoint?.browseId.orEmpty(), author.name.orEmpty(), artistSnapshot)
        }
        is Innertube.ArtistItem -> isBlocked(
            item.info?.endpoint?.browseId.orEmpty().ifBlank { item.key.orEmpty() },
            item.info?.name.orEmpty(),
            artistSnapshot
        )
        else -> false
    }
}
