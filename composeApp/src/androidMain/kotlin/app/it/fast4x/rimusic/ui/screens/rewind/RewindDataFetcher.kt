package app.it.fast4x.rimusic.ui.screens.rewind

import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.models.*
import app.it.fast4x.rimusic.service.modern.LOCAL_KEY_PREFIX
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import app.it.fast4x.rimusic.utils.durationTextToMillis
import app.kreate.android.me.knighthat.database.ext.EventWithSong
import app.kreate.android.me.knighthat.database.ext.RewindArtistSong
import app.kreate.android.me.knighthat.database.ext.RewindAlbumSong
import app.kreate.android.me.knighthat.database.ext.RewindPlaylistSong
import it.fast4x.innertube.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.*

// Data classes for rewind stats
data class TopSong(
    val song: Song,
    val minutes: Long,
    val playCount: Int
)

data class TopArtist(
    val artist: Artist,
    val minutes: Long,
    val songCount: Int
)

data class TopAlbum(
    val album: Album,
    val minutes: Long,
    val songCount: Int
)

data class TopPlaylist(
    val playlist: PlaylistPreview,
    val minutes: Long,
    val songCount: Int
)

data class MonthlyStat(
    val month: String,
    val minutes: Long,
    val plays: Int
)

data class DailyStat(
    val dayOfWeek: String,
    val minutes: Long,
    val plays: Int
)

data class HourlyStat(
    val hour: String,
    val minutes: Long,
    val plays: Int
)

data class ListeningStats(
    val totalPlays: Int,
    val totalMinutes: Long,
    val mostActiveDay: DailyStat?,
    val mostActiveHour: HourlyStat?,
    val mostActiveMonth: MonthlyStat?,
    val averageDailyMinutes: Double,
    val firstPlayDate: String?,
    val lastPlayDate: String?
)

data class RewindData(
    // Top items with minutes
    val topSongs: List<TopSong>,
    val favoriteSong: TopSong?,
    val topArtists: List<TopArtist>,
    val topArtistSong: Song?,
    val topArtistSongs: List<Song>,
    val topAlbums: List<TopAlbum>,
    val topAlbumSongs: Map<String, List<Song>>,
    val topPlaylists: List<TopPlaylist>,
    
    // Listening stats
    val stats: ListeningStats,
    
    // Monthly breakdown
    val monthlyStats: List<MonthlyStat>,
    
    // Daily breakdown
    val dailyStats: List<DailyStat>,
    
    // Hourly breakdown
    val hourlyStats: List<HourlyStat>,
    
    // Counts
    val totalUniqueSongs: Int,
    val totalUniqueArtists: Int,
    val totalUniqueAlbums: Int,
    val totalUniquePlaylists: Int,
    
    // Year info
    val year: Int,
    val daysWithMusic: Int,
    val daysInPeriod: Int,
    val mostPlayedSongCount: Int
)

// Data fetcher class
object RewindDataFetcher {

    suspend fun latestAvailableYear(): Int {
        val latestTimestamp = Database.eventTable.latestTimestamp()
            ?: return LocalDate.now().year
        return Instant.ofEpochMilli(latestTimestamp)
            .atZone(ZoneId.systemDefault())
            .year
    }
    
    // Get rewind data for a specific year
    suspend fun getRewindData(
        year: Int,
        blockedArtists: Set<BlockedArtists.Entry> = BlockedArtists.entries.value,
        blockedSongs: Set<BlockedArtists.SongEntry> = BlockedArtists.songs.value,
    ): RewindData {
        return try {
            val zone = ZoneId.systemDefault()
            val (yearStart, yearEndExclusive) = getYearBoundaries(year, zone)
            if (yearEndExclusive <= yearStart) return createEmptyData(year)
            val yearEnd = yearEndExclusive - 1L
            val recordedEvents = Database.eventTable
                .allWithSongBetween(yearStart, yearEndExclusive)
                .first()

            if (recordedEvents.isEmpty()) {
                return createEmptyData(year)
            }

            val hasBlocks = blockedArtists.isNotEmpty() || blockedSongs.isNotEmpty()
            val artistMappings = if (hasBlocks) Database.eventTable
                .rewindArtistSongsBetween(yearStart, yearEndExclusive).first() else emptyList()
            val mappedBlockedSongIds = artistMappings.asSequence()
                .filter { BlockedArtists.isBlocked(it.artist.id, it.artist.name.orEmpty(), blockedArtists) }
                .mapTo(HashSet<String>()) { it.songId }
            val yearlyEvents = if (hasBlocks) recordedEvents.filterNot { play ->
                play.song.id in mappedBlockedSongIds ||
                    BlockedArtists.blocksSong(play.song, blockedArtists, blockedSongs)
            } else recordedEvents

            if (yearlyEvents.isEmpty()) return createEmptyData(year)
            
            // Extract just the events
            val events = yearlyEvents.map { it.event }
            
            val rankedSongs = rankSongs(yearlyEvents)
            val topSongs = rankedSongs.take(10).map(RankedSong::topSong)
            val favoriteSong = rankedSongs.firstOrNull {
                it.topSong.song.id != topSongs.firstOrNull()?.song?.id &&
                    (it.topSong.song.likedAt ?: 0L) in 1L..yearEnd
            }?.topSong
            val albumMappings = if (hasBlocks) Database.eventTable
                .rewindAlbumSongsBetween(yearStart, yearEndExclusive).first() else emptyList()
            val playlistMappings = if (hasBlocks) Database.eventTable
                .rewindPlaylistSongsBetween(yearStart, yearEndExclusive).first() else emptyList()
            val topArtists = if (hasBlocks) getTopArtists(artistMappings, yearlyEvents)
                else getTopArtists(yearStart, yearEnd)
            val topAlbums = if (hasBlocks) getTopAlbums(albumMappings, yearlyEvents)
                else getTopAlbums(yearStart, yearEnd)
            val topArtistSongs = getTopArtistSongs(topArtists.firstOrNull()?.artist, yearlyEvents)
            val topArtistSong = topArtistSongs.firstOrNull()
            val topAlbumSongs = getTopAlbumSongs(topAlbums, yearlyEvents)
            val allPlaylists = if (hasBlocks) getPlaylists(playlistMappings, yearlyEvents)
                else emptyList()
            val topPlaylists = if (hasBlocks) allPlaylists.take(10)
                else getTopPlaylists(yearStart, yearEnd)
            
            // Get counts using actual database queries
            val totalUniqueSongs = rankedSongs.size
            
            val eligibleSongIds = yearlyEvents.mapTo(HashSet<String>()) { it.song.id }
            val totalUniqueArtists = if (hasBlocks) artistMappings.countDistinctEligibleArtists(
                eligibleSongIds, blockedArtists
            ) else Database.eventTable
                .findArtistsMostPlayedBetween(yearStart, yearEnd, Int.MAX_VALUE).first().size
            val totalUniqueAlbums = if (hasBlocks) albumMappings.asSequence()
                .filter { it.songId in eligibleSongIds }.map { it.album.id }.distinct().count()
                else Database.eventTable
                    .findAlbumsMostPlayedBetween(yearStart, yearEnd, Int.MAX_VALUE).first().size
            val totalUniquePlaylists = if (hasBlocks) allPlaylists.size
                else Database.eventTable
                    .findPlaylistMostPlayedBetweenAsPreview(yearStart, yearEnd, Int.MAX_VALUE)
                    .first().size
            
            val monthlyStats = getMonthlyStats(events, zone)
            val dailyStats = getDailyStats(events, zone)
            val hourlyStats = getHourlyStats(events, zone)
            
            val totalPlaytimeMs = events.sumOf { event -> event.playTime.coerceAtLeast(0L) }
            
            val daysInPeriod = countDaysInPeriod(year, yearEndExclusive, zone)

            // Calculate listening stats
            val stats = calculateListeningStats(
                events, 
                totalPlaytimeMs,
                monthlyStats, 
                dailyStats, 
                hourlyStats,
                daysInPeriod,
                zone
            )
            
            // Count days with music
            val daysWithMusic = events
                .map { event ->
                    Instant.ofEpochMilli(event.timestamp)
                        .atZone(zone)
                        .toLocalDate()
                }
                .distinct()
                .size
            
            RewindData(
                topSongs = topSongs,
                favoriteSong = favoriteSong,
                topArtists = topArtists,
                topArtistSong = topArtistSong,
                topArtistSongs = topArtistSongs,
                topAlbums = topAlbums,
                topAlbumSongs = topAlbumSongs,
                topPlaylists = topPlaylists,
                stats = stats,
                monthlyStats = monthlyStats,
                dailyStats = dailyStats,
                hourlyStats = hourlyStats,
                totalUniqueSongs = totalUniqueSongs,
                totalUniqueArtists = totalUniqueArtists,
                totalUniqueAlbums = totalUniqueAlbums,
                totalUniquePlaylists = totalUniquePlaylists,
                year = year,
                daysWithMusic = daysWithMusic,
                daysInPeriod = daysInPeriod,
                mostPlayedSongCount = rankedSongs.maxOfOrNull { it.topSong.playCount } ?: 0
            )
            
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            e.printStackTrace()
            createEmptyData(year)
        }
    }
    
    private data class RankedSong(val topSong: TopSong, val engagementScore: Double)

    // Rank by full-play equivalents from recorded listening sessions. Partial sessions
    // contribute their fraction, and repeated loops in one session contribute more than
    // one. Thus a six-minute song does not beat a three-minute song solely on length.
    private fun rankSongs(yearlyEvents: List<EventWithSong>): List<RankedSong> = yearlyEvents
        .groupBy { it.song.id }
        .map { (_, songEvents) ->
            val first = songEvents.first()
            val playTimeMs = songEvents.sumOf { it.event.playTime.coerceAtLeast(0L) }
            val durationMs = durationTextToMillis(first.song.durationText.orEmpty())
            RankedSong(
                topSong = TopSong(
                    song = first.song,
                    minutes = playTimeMs / 60_000L,
                    playCount = songEvents.size
                ),
                engagementScore = RewindSongRanker.score(
                    durationMs = durationMs,
                    playedTimesMs = songEvents.map { it.event.playTime }
                )
            )
        }
        .sortedWith(compareByDescending<RankedSong> { it.engagementScore }
            .thenByDescending { it.topSong.playCount }
            .thenBy { it.topSong.song.id })

    private fun playTimeBySong(events: List<EventWithSong>): Map<String, Long> =
        events.groupBy { it.song.id }.mapValues { (_, plays) ->
            plays.sumOf { it.event.playTime.coerceAtLeast(0L) }
        }

    private fun List<RewindArtistSong>.countDistinctEligibleArtists(
        eligibleSongIds: Set<String>,
        blockedArtists: Set<BlockedArtists.Entry>,
    ): Int = asSequence()
        .filter { it.songId in eligibleSongIds }
        .filterNot { BlockedArtists.isBlocked(it.artist.id, it.artist.name.orEmpty(), blockedArtists) }
        .map { it.artist.id }
        .distinct()
        .count()

    private suspend fun getTopArtists(
        mappings: List<RewindArtistSong>,
        events: List<EventWithSong>,
    ): List<TopArtist> {
        val playTime = playTimeBySong(events)
        val ranked = mappings.asSequence()
            .filter { it.songId in playTime }
            .groupBy { it.artist.id }
            .map { (_, songs) ->
                val artist = songs.first().artist
                val songIds = songs.map { it.songId }.distinct()
                TopArtist(
                    artist = artist,
                    minutes = songIds.sumOf { playTime[it] ?: 0L } / 60_000L,
                    songCount = songIds.size,
                ) to songIds.sumOf { playTime[it] ?: 0L }
            }
            .sortedWith(compareByDescending<Pair<TopArtist, Long>> { it.second }
                .thenByDescending { it.first.songCount }
                .thenBy { it.first.artist.id })
            .take(10)
        return coroutineScope {
            ranked.map { (topArtist, _) ->
                async { topArtist.copy(artist = resolveArtistThumbnail(topArtist.artist)) }
            }.awaitAll()
        }
    }

    private fun getTopAlbums(
        mappings: List<RewindAlbumSong>,
        events: List<EventWithSong>,
    ): List<TopAlbum> {
        val playTime = playTimeBySong(events)
        return mappings.asSequence()
            .filter { it.songId in playTime }
            .groupBy { it.album.id }
            .map { (_, songs) ->
                val songIds = songs.map { it.songId }.distinct()
                TopAlbum(
                    album = songs.first().album,
                    minutes = songIds.sumOf { playTime[it] ?: 0L } / 60_000L,
                    songCount = songIds.size,
                ) to songIds.sumOf { playTime[it] ?: 0L }
            }
            .sortedWith(compareByDescending<Pair<TopAlbum, Long>> { it.second }
                .thenByDescending { it.first.songCount }
                .thenBy { it.first.album.id })
            .take(10)
            .map { it.first }
    }

    private fun getPlaylists(
        mappings: List<RewindPlaylistSong>,
        events: List<EventWithSong>,
    ): List<TopPlaylist> {
        val playTime = playTimeBySong(events)
        return mappings.asSequence()
            .filter { it.songId in playTime }
            .groupBy { it.playlist.id }
            .map { (_, songs) ->
                val songIds = songs.map { it.songId }.distinct()
                val totalMs = songIds.sumOf { playTime[it] ?: 0L }
                TopPlaylist(
                    playlist = PlaylistPreview(songs.first().playlist, songIds.size),
                    minutes = totalMs / 60_000L,
                    songCount = songIds.size,
                ) to totalMs
            }
            .sortedWith(compareByDescending<Pair<TopPlaylist, Long>> { it.second }
                .thenByDescending { it.first.songCount }
                .thenBy { it.first.playlist.playlist.id })
            .map { it.first }
    }

    private suspend fun resolveArtistThumbnail(artist: Artist): Artist {
        if (!artist.thumbnailUrl.isNullOrBlank() || !artist.id.startsWith("UC")) return artist
        val resolvedThumbnail = runCatching {
            YtMusic.getArtistPage(artist.id).getOrNull()?.artist?.thumbnail?.url
        }.getOrNull()
        return artist.copy(thumbnailUrl = resolvedThumbnail ?: artist.thumbnailUrl)
    }

    private suspend fun getTopArtistSongs(
        artist: Artist?,
        yearlyEvents: List<EventWithSong>
    ): List<Song> {
        if (artist == null) return emptyList()
        // Use the same artist-song mapping that produced the #1 artist ranking.
        // Select once while constructing this Rewind, not once per slide.
        val allMappedSongs: List<Song> = try {
            Database.songArtistMapTable.allSongsBy(artist.id).first()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        val mappedSongs = allMappedSongs.filter { song ->
            song.id.isYouTubeVideoId() ||
                song.id.startsWith(LOCAL_KEY_PREFIX) ||
                song.id.startsWith("content://", ignoreCase = true) ||
                song.id.startsWith("file://", ignoreCase = true)
        }
        val heardThisYear = yearlyEvents.mapTo(HashSet<String>()) { it.song.id }
        val yearlyPlays = yearlyEvents.groupingBy { it.song.id }.eachCount()
        val yearlyPlayTimeMs = yearlyEvents.groupBy { it.song.id }
            .mapValues { (_, plays) -> plays.sumOf { it.event.playTime.coerceAtLeast(0L) } }
        return mappedSongs.filter { it.id in heardThisYear }
            .distinctBy(Song::id)
            .sortedWith(compareByDescending<Song> { yearlyPlayTimeMs[it.id] ?: 0L }
                .thenByDescending { yearlyPlays[it.id] ?: 0 }
                .thenBy { it.id })
            .take(12)
    }

    private suspend fun getTopAlbumSongs(
        albums: List<TopAlbum>,
        yearlyEvents: List<EventWithSong>
    ): Map<String, List<Song>> = coroutineScope {
        val heardThisYear = yearlyEvents.mapTo(HashSet<String>()) { it.song.id }
        albums.take(5).map { topAlbum ->
            async {
                val mapped = try {
                    Database.songAlbumMapTable.allSongsOf(topAlbum.album.id).first()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                val playable = mapped.filter { song ->
                    song.id.isYouTubeVideoId() ||
                        song.id.startsWith(LOCAL_KEY_PREFIX) ||
                        song.id.startsWith("content://", ignoreCase = true) ||
                        song.id.startsWith("file://", ignoreCase = true)
                }
                topAlbum.album.id to playable
                    .filter { it.id in heardThisYear }
                    .distinctBy(Song::id)
                    .take(12)
            }
        }.awaitAll().toMap()
    }

    private suspend fun getTopArtists(
        yearStart: Long,
        yearEnd: Long
    ): List<TopArtist> {
        val stats = Database.eventTable
            .findArtistListeningStatsBetween(yearStart, yearEnd, 10)
            .first()

        return coroutineScope {
            stats.map { stat ->
                async {
                    val artist = resolveArtistThumbnail(stat.artist)
                    TopArtist(
                        artist = artist,
                        minutes = stat.playTimeMs.coerceAtLeast(0L) / 60_000L,
                        songCount = stat.songCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    )
                }
            }.awaitAll()
        }
    }
    
    private suspend fun getTopAlbums(
        yearStart: Long,
        yearEnd: Long
    ): List<TopAlbum> = Database.eventTable
        .findAlbumListeningStatsBetween(yearStart, yearEnd, 10)
        .first()
        .map { stat ->
            TopAlbum(
                album = stat.album,
                minutes = stat.playTimeMs.coerceAtLeast(0L) / 60_000L,
                songCount = stat.songCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            )
        }
    
    private suspend fun getTopPlaylists(yearStart: Long, yearEnd: Long): List<TopPlaylist> {
        // Get top playlists by playtime from database
        val playlists = Database.eventTable
            .findPlaylistMostPlayedBetweenAsPreview(yearStart, yearEnd, 10)
            .first()
        
        // For playlists, we can only get the preview with song count
        // We cannot calculate minutes without additional queries
        return playlists.map { playlist ->
            TopPlaylist(
                playlist = playlist,
                minutes = 0, // Cannot calculate without additional database queries
                songCount = playlist.songCount
            )
        }
    }
    
    private fun getMonthlyStats(events: List<Event>, zone: ZoneId): List<MonthlyStat> {
        val grouped = events.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).monthValue }
        return (1..12).map { month ->
            val monthEvents = grouped[month].orEmpty()
            MonthlyStat(
                month = java.time.Month.of(month).getDisplayName(
                    java.time.format.TextStyle.SHORT,
                    Locale.getDefault()
                ),
                minutes = monthEvents.sumOf { it.playTime.coerceAtLeast(0L) } / 60_000L,
                plays = monthEvents.size
            )
        }
    }

    private fun getDailyStats(events: List<Event>, zone: ZoneId): List<DailyStat> {
        val grouped = events.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).dayOfWeek }
        return java.time.DayOfWeek.values().map { day ->
            val dayEvents = grouped[day].orEmpty()
            DailyStat(
                dayOfWeek = day.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()),
                minutes = dayEvents.sumOf { it.playTime.coerceAtLeast(0L) } / 60_000L,
                plays = dayEvents.size
            )
        }
    }

    private fun getHourlyStats(events: List<Event>, zone: ZoneId): List<HourlyStat> {
        val grouped = events.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).hour }
        return (0..23).map { hour ->
            val hourEvents = grouped[hour].orEmpty()
            HourlyStat(
                hour = String.format(Locale.ROOT, "%02d:00", hour),
                minutes = hourEvents.sumOf { it.playTime.coerceAtLeast(0L) } / 60_000L,
                plays = hourEvents.size
            )
        }
    }

    private fun calculateListeningStats(
        events: List<Event>,
        totalPlaytimeMs: Long,
        monthlyStats: List<MonthlyStat>,
        dailyStats: List<DailyStat>,
        hourlyStats: List<HourlyStat>,
        daysInPeriod: Int,
        zone: ZoneId
    ): ListeningStats {
        val totalPlays = events.size
        val totalMinutes = totalPlaytimeMs / 60000
        
        // Compare raw milliseconds so minute rounding cannot change the peak.
        fun <K> peakKey(keyOf: (Event) -> K): K? = events.groupBy(keyOf)
            .maxWithOrNull(compareBy<Map.Entry<K, List<Event>>> {
                it.value.sumOf { event -> event.playTime.coerceAtLeast(0L) }
            }.thenBy { it.value.size })?.key

        val mostActiveMonth = peakKey { Instant.ofEpochMilli(it.timestamp).atZone(zone).monthValue }
            ?.let { monthlyStats.getOrNull(it - 1) }
        val mostActiveDay = peakKey { Instant.ofEpochMilli(it.timestamp).atZone(zone).dayOfWeek }
            ?.let { dailyStats.getOrNull(it.value - 1) }
        val mostActiveHour = peakKey { Instant.ofEpochMilli(it.timestamp).atZone(zone).hour }
            ?.let { hourlyStats.getOrNull(it) }

        val averageDailyMinutes = if (daysInPeriod > 0)
            totalPlaytimeMs.toDouble() / 60_000.0 / daysInPeriod else 0.0
        
        // Get first and last play dates
        val firstPlayDate = events.minByOrNull { it.timestamp }?.timestamp
        val lastPlayDate = events.maxByOrNull { it.timestamp }?.timestamp
        
        return ListeningStats(
            totalPlays = totalPlays,
            totalMinutes = totalMinutes,
            mostActiveDay = mostActiveDay,
            mostActiveHour = mostActiveHour,
            mostActiveMonth = mostActiveMonth,
            averageDailyMinutes = averageDailyMinutes,
            firstPlayDate = firstPlayDate?.let { formatDate(it, zone) },
            lastPlayDate = lastPlayDate?.let { formatDate(it, zone) }
        )
    }
    
    private fun getYearBoundaries(year: Int, zone: ZoneId): Pair<Long, Long> {
        val firstDay = LocalDate.of(year, 1, 1)
        val yearStart = firstDay.atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        
        val nextYearStart = firstDay.plusYears(1).atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        
        // A completed year includes all of December 31; an ongoing year ends now.
        return Pair(yearStart, minOf(nextYearStart, System.currentTimeMillis() + 1L))
    }

    private fun countDaysInPeriod(year: Int, endExclusive: Long, zone: ZoneId): Int {
        val firstDay = LocalDate.of(year, 1, 1)
        val firstInstant = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
        if (endExclusive <= firstInstant) return 0
        val lastDay = Instant.ofEpochMilli(endExclusive - 1L).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(firstDay, lastDay.plusDays(1)).toInt()
    }
    
    private fun formatDate(timestamp: Long, zone: ZoneId): String {
        return Instant.ofEpochMilli(timestamp)
            .atZone(zone)
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.getDefault()))
    }
    
    private fun createEmptyData(year: Int): RewindData {
        val zone = ZoneId.systemDefault()
        val (_, yearEndExclusive) = getYearBoundaries(year, zone)
        return RewindData(
            topSongs = emptyList(),
            favoriteSong = null,
            topArtists = emptyList(),
            topArtistSong = null,
            topArtistSongs = emptyList(),
            topAlbums = emptyList(),
            topAlbumSongs = emptyMap(),
            topPlaylists = emptyList(),
            stats = ListeningStats(
                totalPlays = 0,
                totalMinutes = 0,
                mostActiveDay = null,
                mostActiveHour = null,
                mostActiveMonth = null,
                averageDailyMinutes = 0.0,
                firstPlayDate = null,
                lastPlayDate = null
            ),
            monthlyStats = emptyList(),
            dailyStats = emptyList(),
            hourlyStats = emptyList(),
            totalUniqueSongs = 0,
            totalUniqueArtists = 0,
            totalUniqueAlbums = 0,
            totalUniquePlaylists = 0,
            year = year,
            daysWithMusic = 0,
            daysInPeriod = countDaysInPeriod(year, yearEndExclusive, zone),
            mostPlayedSongCount = 0
        )
    }
}
