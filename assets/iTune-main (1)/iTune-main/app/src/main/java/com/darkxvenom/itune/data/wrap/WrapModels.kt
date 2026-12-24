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

package com.darkxvenom.itune.data.wrap

import androidx.compose.runtime.Immutable
import com.darkxvenom.itune.data.timetravel.ListeningPersonality
import com.darkxvenom.itune.data.timetravel.TopAlbumStat
import com.darkxvenom.itune.data.timetravel.TopPlaylistStat
import com.darkxvenom.itune.data.timetravel.TopSongStat
import java.util.Calendar

/**
 * Release schedule controller for iTune Wrap.
 * Appears once per year from December 15 through December 31 (inclusive),
 * then hides again starting January 1 while unlocked Wraps stay archived in Library -> Wrappers.
 */
object WrapReleaseSchedule {
    val ACTIVE_WRAP_YEAR: Int
        get() = Calendar.getInstance().get(Calendar.YEAR)

    val AUTO_LAUNCH_MONTH_DAY: Pair<Int, Int> = 12 to 15

    fun isWrapAvailable(year: Int = ACTIVE_WRAP_YEAR): Boolean {
        val cal = Calendar.getInstance()
        val curYear = cal.get(Calendar.YEAR)
        val month1Based = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year == curYear && month1Based == 12 && day in 15..31
    }

    fun isAutoLaunchDate(month1Based: Int, dayOfMonth: Int): Boolean {
        return month1Based == AUTO_LAUNCH_MONTH_DAY.first && dayOfMonth == AUTO_LAUNCH_MONTH_DAY.second
    }
}

@Immutable
data class MonthlyWrapStat(
    val monthIndex: Int, // 0 = Jan .. 11 = Dec
    val monthName: String,
    val shortName: String,
    val playCount: Int,
    val durationSec: Long,
    val topSongTitle: String? = null,
    val topSongArtist: String? = null,
    val topSongArtwork: String? = null,
    val topArtistName: String? = null,
    val topArtistArtwork: String? = null,
) {
    val minutes: Long get() = durationSec / 60L
}

@Immutable
data class PeakDayWrapStat(
    val dateKey: String, // YYYY-MM-DD
    val displayDate: String, // e.g. "October 18, 2026"
    val playCount: Int,
    val durationSec: Long,
    val topSongTitle: String? = null,
    val topSongArtist: String? = null,
    val topSongArtwork: String? = null,
) {
    val minutes: Long get() = durationSec / 60L
}

@Immutable
data class WrapArtistStat(
    val rank: Int,
    val artistName: String,
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val playCount: Int,
    val durationSec: Long,
    val uniqueSongCount: Int = 1,
    val sharePercent: Int = 0,
) {
    val minutes: Long get() = durationSec / 60L
}

@Immutable
data class WrapBingeRecord(
    val songId: String,
    val songTitle: String,
    val artistName: String,
    val artworkUrl: String? = null,
    val dayDisplay: String,
    val playsInDay: Int,
    val durationSecInDay: Long,
)

@Immutable
data class WrapListeningAge(
    val ageYears: Int,
    val dominantDecadeLabel: String,
    val averageReleaseYear: Int,
    val headlineComment: String,
    val earliestYear: Int? = null,
    val earliestSongTitle: String? = null,
    val earliestArtistName: String? = null,
    val latestYear: Int? = null,
    val latestSongTitle: String? = null,
    val decadeShares: Map<String, Int> = emptyMap(),
)

@Immutable
data class WrapListeningClub(
    val clubName: String,
    val roleBadge: String,
    val description: String,
    val clubColorHex: Long,
)

@Immutable
data class WrapTimedLyric(
    val timeMs: Long,
    val text: String,
)

@Immutable
data class WrapSongMediaAsset(
    val songId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUrl: String? = null,
    val canvasUrl: String? = null,
    val canvasFallbackUrl: String? = null,
    val canvasSource: String? = null,
    val lyricsLines: List<WrapTimedLyric> = emptyList(),
    val releaseYear: Int? = null,
)

@Immutable
data class WrapArtistMediaAsset(
    val artistName: String,
    val artistId: String? = null,
    val heroArtworkUrl: String? = null,
    val appleLogoUrl: String? = null,
    val logoAspect: Float = 2.4f,
    val motionVideoUrl: String? = null,
    val signatureUrl: String? = null,
    val signatureIsSvg: Boolean = false,
    val signatureAspect: Float = 2.4f,
)

@Immutable
data class WrapAura(
    val title: String,
    val subtitle: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val traits: List<String>,
)

enum class WrapThemePreset(
    val id: String,
    val label: String,
    val bgTopHex: Long,
    val bgMidHex: Long,
    val bgBotHex: Long,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val lightInk: Boolean = false,
) {
    CRIMSON_NOIR(
        id = "crimson_noir",
        label = "Crimson Noir",
        bgTopHex = 0xFF1F0710,
        bgMidHex = 0xFF0E0812,
        bgBotHex = 0xFF050507,
        accentHex = 0xFFFC3C44,
        secondaryAccentHex = 0xFFFF6B8B,
    ),
    ACID_EMERALD(
        id = "acid_emerald",
        label = "Aurora Mint",
        bgTopHex = 0xFF06291D,
        bgMidHex = 0xFF08141A,
        bgBotHex = 0xFF04060A,
        accentHex = 0xFF1ED760,
        secondaryAccentHex = 0xFF00DFD8,
    ),
    ELECTRIC_VIOLET(
        id = "electric_violet",
        label = "Ultraviolet",
        bgTopHex = 0xFF210B3B,
        bgMidHex = 0xFF130826,
        bgBotHex = 0xFF07040F,
        accentHex = 0xFFB86BFF,
        secondaryAccentHex = 0xFFFF4DA6,
    ),
    SOLAR_AMBER(
        id = "solar_amber",
        label = "Solar Gold",
        bgTopHex = 0xFF2E1403,
        bgMidHex = 0xFF170B08,
        bgBotHex = 0xFF080505,
        accentHex = 0xFFFF9F0A,
        secondaryAccentHex = 0xFFFF453A,
    ),
    OBSIDIAN_MONO(
        id = "obsidian_mono",
        label = "Chrome Ink",
        bgTopHex = 0xFF1A1B20,
        bgMidHex = 0xFF0E0E12,
        bgBotHex = 0xFF030305,
        accentHex = 0xFFFFFFFF,
        secondaryAccentHex = 0xFF8E9AAF,
    ),
}

enum class WrapSlideId(val chapterLabel: String) {
    INTRO_GATE("2026 WRAP"),
    SOUND_PULSE_INTRO("THE SOUNDTRACK"),
    TOTAL_MINUTES("MINUTES LISTENED"),
    PLAYS_AND_PACE("YOUR PACE"),
    LISTENING_AGE_TEASER("ERA PULSE"),
    LISTENING_AGE_REVEAL("LISTENING AGE"),
    PEAK_MONTH_TEASER("ONE MONTH STOOD OUT"),
    PEAK_MONTH_REVEAL("PEAK MONTH"),
    PEAK_DAY_MARATHON("LONGEST DAY"),
    CIRCADIAN_HOUR("PEAK HOUR"),
    WEEKLY_RHYTHM("LOUDEST DAY OF WEEK"),
    MONTH_BY_MONTH("YEAR IN CHAPTERS"),
    TOP_SONG_TEASER("MOST PLAYED SONG"),
    TOP_SONG_REVEAL("#1 SONG OF 2026"),
    TOP_5_SONGS("YOUR TOP 5 SONGS"),
    DEEP_CUTS_LADDER("SONGS #6 TO #10"),
    TOP_ARTIST_TEASER("MOST PLAYED ARTIST"),
    TOP_ARTIST_REVEAL("#1 ARTIST OF 2026"),
    TOP_5_ARTISTS("YOUR TOP 5 ARTISTS"),
    TOP_ALBUM_REVEAL("ALBUM OF THE YEAR"),
    TOP_5_ALBUMS("YOUR TOP 5 ALBUMS"),
    BREADTH_DISCOVERY("HOW DEEP YOU WENT"),
    LISTENING_CLUB("LISTENING CLUB"),
    LISTENING_AURA("YOUR SOUND AURA"),
    MEMBERSHIP_PASS("iTUNE WRAP PASS"),
    FINAL_POSTER("SHARE YOUR WRAP");

    fun subPageCount(data: YearWrapData): Int = when (this) {
        LISTENING_AGE_REVEAL -> if (data.listeningAge != null) 3 else 1
        TOP_SONG_REVEAL -> if (data.topSongs.isNotEmpty()) 4 else 1
        TOP_ARTIST_REVEAL -> if (data.topArtists.isNotEmpty()) 4 else 1
        LISTENING_CLUB -> 2
        else -> 1
    }

    companion object {
        val ordered: List<WrapSlideId> = entries.toList()
    }
}

@Immutable
data class YearWrapData(
    val year: Int = WrapReleaseSchedule.ACTIVE_WRAP_YEAR,
    val generatedAtMs: Long = System.currentTimeMillis(),
    val usesAllTimeFallback: Boolean = false,
    val totalListeningSec: Long = 0L,
    val totalPlays: Int = 0,
    val completedPlays: Int = 0,
    val averageTrackSec: Long = 0L,
    val uniqueSongsCount: Int = 0,
    val uniqueArtistsCount: Int = 0,
    val uniqueAlbumsCount: Int = 0,
    val activeDaysCount: Int = 0,
    val longestStreakDays: Int = 0,
    val peakHour: Int = 16,
    val busiestDayName: String = "Saturday",
    val busiestDayMinutes: Long = 0L,
    val peakMonth: MonthlyWrapStat? = null,
    val monthlyStats: List<MonthlyWrapStat> = emptyList(),
    val peakDay: PeakDayWrapStat? = null,
    val bingeRecord: WrapBingeRecord? = null,
    val hourlyActivity: Map<Int, Int> = emptyMap(), // hour 0..23 -> plays
    val hourlyDurationSec: Map<Int, Long> = emptyMap(), // hour 0..23 -> sec
    val dailyActivity: Map<Int, Int> = emptyMap(), // Sunday=0..Saturday=6 -> plays
    val dailyDurationSec: Map<Int, Long> = emptyMap(), // Sunday=0..Saturday=6 -> sec
    val topSongs: List<TopSongStat> = emptyList(),
    val topArtists: List<WrapArtistStat> = emptyList(),
    val topAlbums: List<TopAlbumStat> = emptyList(),
    val topPlaylists: List<TopPlaylistStat> = emptyList(),
    val artistTopTracks: Map<String, List<TopSongStat>> = emptyMap(),
    val listeningAge: WrapListeningAge? = null,
    val listeningClub: WrapListeningClub? = null,
    val songMediaAssets: Map<String, WrapSongMediaAsset> = emptyMap(),
    val artistMediaAssets: Map<String, WrapArtistMediaAsset> = emptyMap(),
    val songReleaseYears: Map<String, Int> = emptyMap(),
    val personality: ListeningPersonality = ListeningPersonality(
        title = "The Deep Diver",
        tagline = "Focused & Intentional",
        description = "You listen with intent, letting each track pull you deeper into the moment.",
        primaryColorHex = 0xFFFC3C44,
    ),
    val aura: WrapAura = WrapAura(
        title = "Crimson Pulse & Midnight Velvet",
        subtitle = "Late-night intensity balanced with deep album devotion.",
        primaryHex = 0xFFFC3C44,
        secondaryHex = 0xFF7928CA,
        accentHex = 0xFFFF9500,
        traits = listOf("High Replay Loyalty", "Atmospheric Focus", "Melody Chaser"),
    ),
) {
    val isEmpty: Boolean get() = totalPlays == 0 && totalListeningSec == 0L
    val totalMinutes: Long get() = totalListeningSec / 60L
    val totalHours: Long get() = totalListeningSec / 3600L
    val completionRatePercent: Int
        get() = if (totalPlays > 0) ((completedPlays * 100f) / totalPlays).toInt().coerceIn(0, 100) else 0

    val formattedTotalTime: String
        get() {
            val h = totalListeningSec / 3600L
            val m = (totalListeningSec % 3600L) / 60L
            return when {
                h > 0L -> "${h}h ${m}m"
                m > 0L -> "${m}m"
                totalListeningSec > 0L -> "${totalListeningSec}s"
                else -> "0m"
            }
        }
}
