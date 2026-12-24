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

package com.darkxvenom.itune.ui.library

import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.data.library.DownloadedPlaylistRecord
import com.darkxvenom.itune.data.library.DownloadedPlaylistStore
import com.darkxvenom.itune.data.library.RecordedTrackAlbum
import com.darkxvenom.itune.data.library.SavedSongMetadata
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySortAndDownloadsTest {

    @Test
    fun sortLibrarySongs_defaultPreservesExactYoutubeOrder() {
        val songs = listOf(
            SavedSongMetadata(id = "v1", title = "Zebra", artists = "Beta", addedAtMs = 100L),
            SavedSongMetadata(id = "v2", title = "Alpha", artists = "Gamma", addedAtMs = 300L),
            SavedSongMetadata(id = "v3", title = "Middle", artists = "Alpha", addedAtMs = 200L),
        )

        val defaultSorted = sortLibrarySongs(songs, LibrarySongSort.DEFAULT)
        assertEquals(listOf("v1", "v2", "v3"), defaultSorted.map { it.id })

        val recentSorted = sortLibrarySongs(songs, LibrarySongSort.RECENT)
        assertEquals(listOf("v2", "v3", "v1"), recentSorted.map { it.id })

        val titleSorted = sortLibrarySongs(songs, LibrarySongSort.TITLE_ASC)
        assertEquals(listOf("v2", "v3", "v1"), titleSorted.map { it.id })

        val artistSorted = sortLibrarySongs(songs, LibrarySongSort.ARTIST_ASC)
        assertEquals(listOf("v3", "v1", "v2"), artistSorted.map { it.id })
    }

    @Test
    fun matchesDownloadedFileName_matchesStandardDownloaderFilenames() {
        assertTrue(
            AudioDownloader.matchesDownloadedFileName(
                title = "Sahiba",
                artists = "Aditya Rikhari",
                fileName = "Sahiba - Aditya Rikhari [256kbps].m4a",
            ),
        )
        assertFalse(
            AudioDownloader.matchesDownloadedFileName(
                title = "Sahiba",
                artists = "Aditya Rikhari",
                fileName = "Jhol - Maanu [256kbps].m4a",
            ),
        )
    }

    @Test
    fun findMatchingEntry_matchesRecordedAndNormalizedPlaylistSongs() {
        val songA = Song(
            videoId = "d1",
            title = "Jhol",
            artist = "Maanu",
            thumbnailUrl = null,
            localUri = "content://downloads/1",
        )
        val songB = Song(
            videoId = "d2",
            title = "Sahiba (Official Audio)",
            artist = "Aditya Rikhari, Ankita",
            thumbnailUrl = null,
            localUri = "content://downloads/2",
        )
        val entries = listOf(
            DownloadedAudioRepository.DownloadedAudioEntry(songA, "Jhol - Maanu [256kbps].m4a"),
            DownloadedAudioRepository.DownloadedAudioEntry(songB, "Sahiba (Official Audio) - Aditya Rikhari [256kbps].webm"),
        )

        val matchedNormalized = DownloadedAudioRepository.findMatchingEntry(
            entries = entries,
            title = "Sahiba",
            artists = "Aditya Rikhari",
        )
        assertEquals("d2", matchedNormalized?.song?.videoId)

        val matchedRecorded = DownloadedAudioRepository.findMatchingEntry(
            entries = entries,
            title = "Different Display Title",
            artists = "Unknown",
            recordedFileName = "Jhol - Maanu [256kbps].m4a",
        )
        assertEquals("d1", matchedRecorded?.song?.videoId)
    }

    @Test
    fun downloadedPlaylistStore_buildsOnlyExplicitPlaylistSongsAndNormalizesIds() {
        assertEquals("PL123", DownloadedPlaylistStore.normalizeId("VLPL123"))
        assertEquals("PL123", DownloadedPlaylistStore.normalizeId("yt_PL123"))

        val entry1 = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d1", title = "Track One", artist = "Artist A", thumbnailUrl = null, localUri = "content://dl/1", localFileSizeBytes = 1000L),
            "Track One - Artist A [256kbps].m4a",
        )
        val entry2 = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d2", title = "Track Two", artist = "Artist B", thumbnailUrl = null, localUri = "content://dl/2", localFileSizeBytes = 2000L),
            "Track Two - Artist B [256kbps].m4a",
        )
        val searchOnlyEntry = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d3", title = "Search Only Track", artist = "Artist C", thumbnailUrl = null, localUri = "content://dl/3", localFileSizeBytes = 3000L),
            "Search Only Track - Artist C [256kbps].m4a",
        )
        val entries = listOf(entry1, entry2, searchOnlyEntry)

        val records = listOf(
            DownloadedPlaylistRecord(
                id = "VLPL_ROAD",
                name = "Road Trip",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v1", title = "Track One", artists = "Artist A"),
                ),
                isWholePlaylistDownloaded = false,
                updatedAtMs = 100L,
            ),
            DownloadedPlaylistRecord(
                id = "yt_PL_WORKOUT",
                name = "Workout",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v2", title = "Track Two", artists = "Artist B"),
                ),
                isWholePlaylistDownloaded = true,
                updatedAtMs = 200L,
            ),
            DownloadedPlaylistRecord(
                id = "VLPL_EMPTY_ON_DISK",
                name = "Deleted Playlist",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v_missing", title = "Deleted Song", artists = "Ghost"),
                ),
                isWholePlaylistDownloaded = true,
                updatedAtMs = 300L,
            ),
        )

        val built = DownloadedPlaylistStore.buildItemsFromRecords(records, entries)
        assertEquals(listOf("yt_PL_WORKOUT", "VLPL_ROAD"), built.map { it.id })
        assertEquals(listOf("Track Two"), built[0].songs.map { it.title })
        assertEquals(listOf("Track One"), built[1].songs.map { it.title })
        // Search-downloaded track never appears inside unrelated playlists
        assertFalse(built.flatMap { it.songs }.any { it.title == "Search Only Track" })
    }

    @Test
    fun downloadedPlaylistStore_groupsRealAlbumsAndSkipsSingleTitleFallback() {
        val entries = listOf(
            // Album 1: 2 tracks sharing album tag (one is title track, ordered by trackNumber)
            DownloadedAudioRepository.DownloadedAudioEntry(
                Song(
                    videoId = "a1_t2",
                    title = "Blinding Lights",
                    artist = "The Weeknd",
                    thumbnailUrl = null,
                    albumName = "After Hours",
                    trackNumber = 9,
                    localUri = "content://dl/a1_t2",
                    localDateAddedSeconds = 400L,
                    localFileSizeBytes = 4_000_000L,
                ),
                fileName = "Blinding Lights - The Weeknd [256kbps].m4a",
            ),
            DownloadedAudioRepository.DownloadedAudioEntry(
                Song(
                    videoId = "a1_t1",
                    title = "After Hours",
                    artist = "The Weeknd",
                    thumbnailUrl = null,
                    albumName = "After Hours",
                    trackNumber = 13,
                    localUri = "content://dl/a1_t1",
                    localDateAddedSeconds = 300L,
                    localFileSizeBytes = 5_000_000L,
                ),
                fileName = "After Hours - The Weeknd [256kbps].m4a",
            ),
            // Album 2: even 1 song with album != title shows its real album
            DownloadedAudioRepository.DownloadedAudioEntry(
                Song(
                    videoId = "a2_t1",
                    title = "Starboy",
                    artist = "The Weeknd, Daft Punk",
                    thumbnailUrl = null,
                    albumName = "Starboy (Deluxe)",
                    localUri = "content://dl/a2_t1",
                    localDateAddedSeconds = 200L,
                    localFileSizeBytes = 3_500_000L,
                ),
                fileName = "Starboy - The Weeknd [256kbps].m4a",
            ),
            // Standalone single where MediaTagger fell back to album = title (must NOT show as album)
            DownloadedAudioRepository.DownloadedAudioEntry(
                Song(
                    videoId = "single1",
                    title = "Random Single",
                    artist = "Indie Artist",
                    thumbnailUrl = null,
                    albumName = "Random Single",
                    localUri = "content://dl/single1",
                    localDateAddedSeconds = 500L,
                    localFileSizeBytes = 2_000_000L,
                ),
                fileName = "Random Single - Indie Artist [256kbps].m4a",
            ),
        )

        val albums = DownloadedPlaylistStore.buildAlbumsFromEntries(
            entries = entries,
            recordedAlbums = mapOf(
                "starboy - the weeknd [256kbps].m4a" to RecordedTrackAlbum(
                    albumId = "MPREb_starboy",
                    albumName = "Starboy (Deluxe)",
                    albumArtist = "The Weeknd",
                ),
            ),
        )

        assertEquals(2, albums.size)
        assertEquals("After Hours", albums[0].name)
        assertEquals(listOf("Blinding Lights", "After Hours"), albums[0].songs.map { it.title })
        assertTrue(albums[0].isAlbum)

        assertEquals("Starboy (Deluxe)", albums[1].name)
        assertEquals("MPREb_starboy", albums[1].id)
        assertEquals(listOf("Starboy"), albums[1].songs.map { it.title })
        assertTrue(albums[1].isAlbum)

        assertFalse(albums.any { it.name == "Random Single" })
    }

    @Test
    fun filterDownloadableTracks_skipsAlreadyDownloadedAndInFlightTracks() {
        val tracks = listOf(
            MusicTrack(id = "t_downloaded", title = "Already On Disk", artists = "Artist A"),
            MusicTrack(id = "t_active", title = "Downloading Now", artists = "Artist B"),
            MusicTrack(id = "t_fresh", title = "Fresh Track", artists = "Artist C"),
            MusicTrack(id = "t_fresh", title = "Fresh Track", artists = "Artist C"),
        )

        val result = AudioDownloader.filterDownloadableTracks(
            tracks = tracks,
            isDownloadingCheck = { it == "t_active" },
            isDownloadedCheck = { it.id == "t_downloaded" },
        )

        assertEquals(listOf("t_fresh"), result.map { it.id })
    }
}
