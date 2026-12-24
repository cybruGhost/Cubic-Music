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

package com.darkxvenom.itune.data.timetravel

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.ListeningProfileStore
import com.darkxvenom.itune.data.wrap.MonthlyWrapStat
import com.darkxvenom.itune.data.wrap.PeakDayWrapStat
import com.darkxvenom.itune.data.wrap.WrapArtistStat
import com.darkxvenom.itune.data.wrap.WrapAura
import com.darkxvenom.itune.data.wrap.WrapBingeRecord
import com.darkxvenom.itune.data.wrap.WrapListeningAge
import com.darkxvenom.itune.data.wrap.WrapListeningClub
import com.darkxvenom.itune.data.wrap.YearWrapData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TimeTravelDatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val TAG = "TimeTravelDb"
        private const val DATABASE_NAME = "itune_timetravel.db"
        private const val DATABASE_VERSION = 3

        const val TABLE_PLAYBACK = "playback_history"
        const val COL_ID = "id"
        const val COL_SESSION_ID = "session_id"
        const val COL_SONG_ID = "song_id"
        const val COL_SONG_TITLE = "song_title"
        const val COL_ARTIST_NAME = "artist_name"
        const val COL_ARTIST_ID = "artist_id"
        const val COL_ALBUM_NAME = "album_name"
        const val COL_ALBUM_ID = "album_id"
        const val COL_PLAYLIST_NAME = "playlist_name"
        const val COL_PLAYLIST_ID = "playlist_id"
        const val COL_ARTWORK_URL = "artwork_url"
        const val COL_TIMESTAMP = "timestamp"
        const val COL_DURATION_SEC = "duration_sec"
        const val COL_COMPLETED = "completed"
        const val COL_RELEASE_YEAR = "release_year"

        @Volatile
        private var instance: TimeTravelDatabaseHelper? = null

        fun getInstance(context: Context): TimeTravelDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: TimeTravelDatabaseHelper(context).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_PLAYBACK (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_SESSION_ID TEXT NOT NULL,
                $COL_SONG_ID TEXT NOT NULL,
                $COL_SONG_TITLE TEXT NOT NULL,
                $COL_ARTIST_NAME TEXT NOT NULL,
                $COL_ARTIST_ID TEXT,
                $COL_ALBUM_NAME TEXT,
                $COL_ALBUM_ID TEXT,
                $COL_PLAYLIST_NAME TEXT,
                $COL_PLAYLIST_ID TEXT,
                $COL_ARTWORK_URL TEXT,
                $COL_TIMESTAMP INTEGER NOT NULL,
                $COL_DURATION_SEC INTEGER NOT NULL,
                $COL_COMPLETED INTEGER DEFAULT 0,
                $COL_RELEASE_YEAR INTEGER DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_playback_timestamp ON $TABLE_PLAYBACK($COL_TIMESTAMP)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_playback_song_id ON $TABLE_PLAYBACK($COL_SONG_ID)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_playback_artist_name ON $TABLE_PLAYBACK($COL_ARTIST_NAME)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_playback_album_name ON $TABLE_PLAYBACK($COL_ALBUM_NAME)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_playback_playlist_name ON $TABLE_PLAYBACK($COL_PLAYLIST_NAME)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            purgeCorruptedAlbumMetadata(db)
        }
        if (oldVersion < 3) {
            ensureColumnExists(db, COL_RELEASE_YEAR, "INTEGER DEFAULT 0")
        }
    }

    private fun ensureColumnExists(db: SQLiteDatabase, columnName: String, definition: String) {
        runCatching {
            val hasCol = db.rawQuery("PRAGMA table_info($TABLE_PLAYBACK)", null).use { c ->
                val nameIdx = c.getColumnIndex("name")
                var found = false
                while (c.moveToNext()) {
                    if (nameIdx >= 0 && c.getString(nameIdx) == columnName) {
                        found = true
                        break
                    }
                }
                found
            }
            if (!hasCol) {
                db.execSQL("ALTER TABLE $TABLE_PLAYBACK ADD COLUMN $columnName $definition")
            }
        }
    }

    fun updateSongReleaseYears(yearsBySongId: Map<String, Int>) {
        if (yearsBySongId.isEmpty()) return
        try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                for ((songId, yr) in yearsBySongId) {
                    if (yr in 1900..2035) {
                        val cv = ContentValues().apply { put(COL_RELEASE_YEAR, yr) }
                        db.update(TABLE_PLAYBACK, cv, "$COL_SONG_ID = ?", arrayOf(songId))
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error persisting song release years", e)
        }
    }

    private fun purgeCorruptedAlbumMetadata(db: SQLiteDatabase) {
        try {
            val badPairs = mutableListOf<Pair<String, String?>>()
            db.rawQuery(
                "SELECT DISTINCT $COL_ALBUM_NAME, $COL_ALBUM_ID FROM $TABLE_PLAYBACK WHERE $COL_ALBUM_NAME IS NOT NULL",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawName = cursor.getString(0)
                    val rawId = cursor.getString(1)
                    val (cleanName, _) = AlbumMetadataSanitizer.sanitize(rawName, rawId)
                    if (cleanName == null && rawName != null) {
                        badPairs.add(rawName to rawId)
                    }
                }
            }
            if (badPairs.isEmpty()) return

            db.beginTransaction()
            try {
                val clearValues = ContentValues().apply {
                    putNull(COL_ALBUM_NAME)
                    putNull(COL_ALBUM_ID)
                }
                for ((badName, badId) in badPairs) {
                    if (badId != null) {
                        db.update(
                            TABLE_PLAYBACK,
                            clearValues,
                            "$COL_ALBUM_NAME = ? AND $COL_ALBUM_ID = ?",
                            arrayOf(badName, badId)
                        )
                    } else {
                        db.update(
                            TABLE_PLAYBACK,
                            clearValues,
                            "$COL_ALBUM_NAME = ? AND $COL_ALBUM_ID IS NULL",
                            arrayOf(badName)
                        )
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error purging corrupted album metadata", e)
        }
    }

    fun insertOrUpdatePlaybackSession(record: PlaybackRecord) {
        try {
            val (cleanAlbumName, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(record.albumName, record.albumId)
            val db = writableDatabase
            val values = ContentValues().apply {
                put(COL_SESSION_ID, record.sessionId)
                put(COL_SONG_ID, record.songId)
                put(COL_SONG_TITLE, record.songTitle)
                put(COL_ARTIST_NAME, record.artistName)
                put(COL_ARTIST_ID, record.artistId)
                put(COL_ALBUM_NAME, cleanAlbumName)
                put(COL_ALBUM_ID, cleanAlbumId)
                put(COL_PLAYLIST_NAME, record.playlistName)
                put(COL_PLAYLIST_ID, record.playlistId)
                put(COL_ARTWORK_URL, record.artworkUrl)
                put(COL_TIMESTAMP, record.timestamp)
                put(COL_DURATION_SEC, record.durationSec)
                put(COL_COMPLETED, if (record.completed) 1 else 0)
            }

            // Check if this session already exists
            val cursor = db.query(
                TABLE_PLAYBACK,
                arrayOf(COL_ID),
                "$COL_SESSION_ID = ?",
                arrayOf(record.sessionId),
                null,
                null,
                null
            )
            val exists = cursor.moveToFirst()
            cursor.close()

            if (exists) {
                db.update(
                    TABLE_PLAYBACK,
                    values,
                    "$COL_SESSION_ID = ?",
                    arrayOf(record.sessionId)
                )
            } else {
                db.insert(TABLE_PLAYBACK, null, values)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving playback session", e)
        }
    }

    fun exportPlaybackHistory(): JSONArray {
        val columns = arrayOf(
            COL_SESSION_ID, COL_SONG_ID, COL_SONG_TITLE, COL_ARTIST_NAME, COL_ARTIST_ID,
            COL_ALBUM_NAME, COL_ALBUM_ID, COL_PLAYLIST_NAME, COL_PLAYLIST_ID, COL_ARTWORK_URL,
            COL_TIMESTAMP, COL_DURATION_SEC, COL_COMPLETED,
        )
        val result = JSONArray()
        readableDatabase.query(TABLE_PLAYBACK, columns, null, null, null, null, "$COL_TIMESTAMP ASC").use { cursor ->
            while (cursor.moveToNext()) {
                fun nullable(name: String): Any = cursor.getString(cursor.getColumnIndexOrThrow(name)) ?: JSONObject.NULL
                result.put(JSONObject().apply {
                    put(COL_SESSION_ID, cursor.getString(0)); put(COL_SONG_ID, cursor.getString(1))
                    put(COL_SONG_TITLE, cursor.getString(2)); put(COL_ARTIST_NAME, cursor.getString(3))
                    put(COL_ARTIST_ID, nullable(COL_ARTIST_ID)); put(COL_ALBUM_NAME, nullable(COL_ALBUM_NAME))
                    put(COL_ALBUM_ID, nullable(COL_ALBUM_ID)); put(COL_PLAYLIST_NAME, nullable(COL_PLAYLIST_NAME))
                    put(COL_PLAYLIST_ID, nullable(COL_PLAYLIST_ID)); put(COL_ARTWORK_URL, nullable(COL_ARTWORK_URL))
                    put(COL_TIMESTAMP, cursor.getLong(10)); put(COL_DURATION_SEC, cursor.getLong(11))
                    put(COL_COMPLETED, cursor.getInt(12) != 0)
                })
            }
        }
        return result
    }

    fun clearPlaybackHistory() {
        try {
            val db = writableDatabase
            db.delete(TABLE_PLAYBACK, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing playback history", e)
        }
    }

    fun restorePlaybackHistory(records: JSONArray) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_PLAYBACK, null, null)
            for (i in 0 until records.length()) {
                val row = records.optJSONObject(i) ?: continue
                val values = ContentValues().apply {
                    put(COL_SESSION_ID, row.optString(COL_SESSION_ID)); put(COL_SONG_ID, row.optString(COL_SONG_ID))
                    put(COL_SONG_TITLE, row.optString(COL_SONG_TITLE)); put(COL_ARTIST_NAME, row.optString(COL_ARTIST_NAME))
                    fun nullable(key: String) = row.optString(key).takeUnless { it.isBlank() || it == "null" }
                    val (cleanAlbumName, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(
                        nullable(COL_ALBUM_NAME),
                        nullable(COL_ALBUM_ID),
                    )
                    put(COL_ARTIST_ID, nullable(COL_ARTIST_ID)); put(COL_ALBUM_NAME, cleanAlbumName)
                    put(COL_ALBUM_ID, cleanAlbumId); put(COL_PLAYLIST_NAME, nullable(COL_PLAYLIST_NAME))
                    put(COL_PLAYLIST_ID, nullable(COL_PLAYLIST_ID)); put(COL_ARTWORK_URL, nullable(COL_ARTWORK_URL))
                    put(COL_TIMESTAMP, row.optLong(COL_TIMESTAMP)); put(COL_DURATION_SEC, row.optLong(COL_DURATION_SEC))
                    put(COL_COMPLETED, if (row.optBoolean(COL_COMPLETED)) 1 else 0)
                }
                db.insert(TABLE_PLAYBACK, null, values)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    // Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

    suspend fun getStats(period: ListeningPeriod, endTimeMs: Long = System.currentTimeMillis()): TimeTravelStats =
        withContext(Dispatchers.IO) {
            val startTimeMs = period.getStartTimeMs(endTimeMs)
            val whereClause: String
            val whereArgs: Array<String>

            if (startTimeMs > 0L) {
                whereClause = "$COL_TIMESTAMP >= ? AND $COL_TIMESTAMP <= ?"
                whereArgs = arrayOf(startTimeMs.toString(), endTimeMs.toString())
            } else {
                whereClause = "$COL_TIMESTAMP <= ?"
                whereArgs = arrayOf(endTimeMs.toString())
            }

            val db = readableDatabase

            // 1. Overall totals
            var totalListeningSec = 0L
            var totalPlays = 0

            val totalsCursor = db.rawQuery(
                """
                SELECT COUNT(*), SUM($COL_DURATION_SEC)
                FROM $TABLE_PLAYBACK
                WHERE $whereClause
                """.trimIndent(),
                whereArgs
            )
            if (totalsCursor.moveToFirst()) {
                totalPlays = totalsCursor.getInt(0)
                totalListeningSec = totalsCursor.getLong(1)
            }
            totalsCursor.close()

            val averageDurationSec = if (totalPlays > 0) totalListeningSec / totalPlays else 0L

            // 2. Top Songs
            val topSongs = mutableListOf<TopSongStat>()
            val songCursor = db.rawQuery(
                """
                SELECT $COL_SONG_ID, $COL_SONG_TITLE, $COL_ARTIST_NAME, $COL_ARTIST_ID, $COL_ALBUM_NAME, $COL_ALBUM_ID, $COL_ARTWORK_URL,
                       COUNT(*) as play_count, SUM($COL_DURATION_SEC) as total_duration
                FROM $TABLE_PLAYBACK
                WHERE $whereClause
                GROUP BY $COL_SONG_ID
                ORDER BY play_count DESC, total_duration DESC
                LIMIT 20
                """.trimIndent(),
                whereArgs
            )
            var rank = 1
            while (songCursor.moveToNext()) {
                val (cleanAlbum, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(
                    songCursor.getString(4),
                    songCursor.getString(5),
                )
                topSongs.add(
                    TopSongStat(
                        rank = rank++,
                        songId = songCursor.getString(0),
                        title = songCursor.getString(1),
                        artist = songCursor.getString(2),
                        artistId = songCursor.getString(3),
                        album = cleanAlbum,
                        albumId = cleanAlbumId,
                        artworkUrl = songCursor.getString(6),
                        playCount = songCursor.getInt(7),
                        durationSec = songCursor.getLong(8),
                    )
                )
            }
            songCursor.close()

            // 3. Top Artists
            val topArtists = mutableListOf<TopArtistStat>()
            val artistCursor = db.rawQuery(
                """
                SELECT $COL_ARTIST_NAME, $COL_ARTIST_ID, $COL_ARTWORK_URL,
                       COUNT(*) as play_count, SUM($COL_DURATION_SEC) as total_duration
                FROM $TABLE_PLAYBACK
                WHERE $whereClause AND $COL_ARTIST_NAME != ''
                GROUP BY $COL_ARTIST_NAME
                ORDER BY play_count DESC, total_duration DESC
                LIMIT 15
                """.trimIndent(),
                whereArgs
            )
            rank = 1
            while (artistCursor.moveToNext()) {
                topArtists.add(
                    TopArtistStat(
                        rank = rank++,
                        artistName = artistCursor.getString(0),
                        artistId = artistCursor.getString(1),
                        artworkUrl = artistCursor.getString(2),
                        playCount = artistCursor.getInt(3),
                        durationSec = artistCursor.getLong(4),
                    )
                )
            }
            artistCursor.close()

            // 4. Top Albums
            val topAlbums = mutableListOf<TopAlbumStat>()
            val albumCursor = db.rawQuery(
                """
                SELECT $COL_ALBUM_NAME, $COL_ARTIST_NAME, MAX(NULLIF($COL_ALBUM_ID, '')), $COL_ARTWORK_URL,
                       COUNT(*) as play_count, SUM($COL_DURATION_SEC) as total_duration
                FROM $TABLE_PLAYBACK
                WHERE $whereClause AND $COL_ALBUM_NAME IS NOT NULL AND $COL_ALBUM_NAME != ''
                GROUP BY $COL_ALBUM_NAME
                ORDER BY play_count DESC, total_duration DESC
                LIMIT 25
                """.trimIndent(),
                whereArgs
            )
            rank = 1
            while (albumCursor.moveToNext() && topAlbums.size < 10) {
                val (cleanAlbum, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(
                    albumCursor.getString(0),
                    albumCursor.getString(2),
                )
                if (cleanAlbum == null) continue
                topAlbums.add(
                    TopAlbumStat(
                        rank = rank++,
                        albumName = cleanAlbum,
                        artistName = albumCursor.getString(1) ?: "",
                        albumId = cleanAlbumId,
                        artworkUrl = albumCursor.getString(3),
                        playCount = albumCursor.getInt(4),
                        durationSec = albumCursor.getLong(5),
                    )
                )
            }
            albumCursor.close()

            // 5. Top Playlists
            val topPlaylists = mutableListOf<TopPlaylistStat>()
            val playlistCursor = db.rawQuery(
                """
                SELECT $COL_PLAYLIST_NAME, $COL_ARTWORK_URL,
                       COUNT(*) as play_count, SUM($COL_DURATION_SEC) as total_duration
                FROM $TABLE_PLAYBACK
                WHERE $whereClause AND $COL_PLAYLIST_NAME IS NOT NULL AND $COL_PLAYLIST_NAME != ''
                GROUP BY $COL_PLAYLIST_NAME
                ORDER BY play_count DESC, total_duration DESC
                LIMIT 10
                """.trimIndent(),
                whereArgs
            )
            rank = 1
            while (playlistCursor.moveToNext()) {
                topPlaylists.add(
                    TopPlaylistStat(
                        rank = rank++,
                        playlistName = playlistCursor.getString(0),
                        artworkUrl = playlistCursor.getString(1),
                        playCount = playlistCursor.getInt(2),
                        durationSec = playlistCursor.getLong(3),
                    )
                )
            }
            playlistCursor.close()

            // 6. Hourly activity (0..23)
            val hourlyMap = mutableMapOf<Int, Int>()
            val hourlyCursor = db.rawQuery(
                """
                SELECT CAST(strftime('%H', datetime($COL_TIMESTAMP / 1000, 'unixepoch', 'localtime')) AS INTEGER) as hr,
                       COUNT(*)
                FROM $TABLE_PLAYBACK
                WHERE $whereClause
                GROUP BY hr
                """.trimIndent(),
                whereArgs
            )
            while (hourlyCursor.moveToNext()) {
                val hour = hourlyCursor.getInt(0)
                val count = hourlyCursor.getInt(1)
                hourlyMap[hour] = count
            }
            hourlyCursor.close()

            // 7. Daily activity (0..6, Sunday=0)
            val dailyMap = mutableMapOf<Int, Int>()
            val dailyCursor = db.rawQuery(
                """
                SELECT CAST(strftime('%w', datetime($COL_TIMESTAMP / 1000, 'unixepoch', 'localtime')) AS INTEGER) as dy,
                       COUNT(*)
                FROM $TABLE_PLAYBACK
                WHERE $whereClause
                GROUP BY dy
                """.trimIndent(),
                whereArgs
            )
            while (dailyCursor.moveToNext()) {
                val day = dailyCursor.getInt(0)
                val count = dailyCursor.getInt(1)
                dailyMap[day] = count
            }
            dailyCursor.close()

            // 8. Chronological Timeline (recent 100 plays)
            val timeline = mutableListOf<ListeningHistoryItem>()
            val timelineCursor = db.rawQuery(
                """
                SELECT $COL_ID, $COL_SONG_ID, $COL_SONG_TITLE, $COL_ARTIST_NAME, $COL_ALBUM_NAME, $COL_ALBUM_ID, $COL_ARTWORK_URL, $COL_TIMESTAMP, $COL_DURATION_SEC
                FROM $TABLE_PLAYBACK
                WHERE $whereClause
                ORDER BY $COL_TIMESTAMP DESC
                LIMIT 100
                """.trimIndent(),
                whereArgs
            )
            while (timelineCursor.moveToNext()) {
                val (cleanAlbum, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(
                    timelineCursor.getString(4),
                    timelineCursor.getString(5),
                )
                timeline.add(
                    ListeningHistoryItem(
                        id = timelineCursor.getLong(0),
                        songId = timelineCursor.getString(1),
                        title = timelineCursor.getString(2),
                        artist = timelineCursor.getString(3),
                        album = cleanAlbum,
                        albumId = cleanAlbumId,
                        artworkUrl = timelineCursor.getString(6),
                        timestamp = timelineCursor.getLong(7),
                        durationSec = timelineCursor.getLong(8),
                    )
                )
            }
            timelineCursor.close()

            // 9. Compute Personality Dynamically
            val personality = calculatePersonality(
                totalPlays = totalPlays,
                uniqueArtists = topArtists.size,
                topArtistRatio = if (totalPlays > 0 && topArtists.isNotEmpty()) topArtists.first().playCount.toFloat() / totalPlays else 0f,
                mostActiveHour = hourlyMap.maxByOrNull { it.value }?.key ?: 12,
            )

            TimeTravelStats(
                period = period,
                totalListeningSec = totalListeningSec,
                totalPlays = totalPlays,
                averageDurationSec = averageDurationSec,
                topSongs = topSongs,
                topArtists = topArtists,
                topAlbums = topAlbums,
                topPlaylists = topPlaylists,
                hourlyActivity = hourlyMap,
                dailyActivity = dailyMap,
                personality = personality,
                timeline = timeline,
            )
        }

    suspend fun getYearWrapData(year: Int): YearWrapData = withContext(Dispatchers.IO) {
        val startCal = Calendar.getInstance().apply {
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            set(year, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val startMs = startCal.timeInMillis
        val endMs = endCal.timeInMillis

        val db = readableDatabase
        val yearCount = db.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_PLAYBACK WHERE $COL_TIMESTAMP >= ? AND $COL_TIMESTAMP <= ?",
            arrayOf(startMs.toString(), endMs.toString()),
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }

        val usesAllTimeFallback = yearCount == 0
        val whereClause = if (!usesAllTimeFallback) "$COL_TIMESTAMP >= ? AND $COL_TIMESTAMP <= ?" else "1 = 1"
        val whereArgs = if (!usesAllTimeFallback) arrayOf(startMs.toString(), endMs.toString()) else null

        var totalListeningSec = 0L
        var totalPlays = 0
        var completedPlays = 0

        data class SongAgg(
            val songId: String,
            var title: String,
            var artist: String,
            var artistId: String?,
            var album: String?,
            var albumId: String?,
            var artworkUrl: String?,
            var plays: Int = 0,
            var durationSec: Long = 0L,
            var releaseYear: Int = 0,
        )

        data class ArtistAgg(
            val artistName: String,
            var artistId: String?,
            var artworkUrl: String?,
            var plays: Int = 0,
            var durationSec: Long = 0L,
            val songIds: HashSet<String> = HashSet(),
        )

        data class AlbumAgg(
            val albumName: String,
            var artistName: String,
            var albumId: String?,
            var artworkUrl: String?,
            var plays: Int = 0,
            var durationSec: Long = 0L,
        )

        data class PlaylistAgg(
            val name: String,
            var artworkUrl: String?,
            var plays: Int = 0,
            var durationSec: Long = 0L,
        )

        data class DayAgg(
            val dateKey: String,
            val dayEpoch: Long,
            var plays: Int = 0,
            var durationSec: Long = 0L,
            val songPlays: MutableMap<String, Int> = HashMap(),
            val songDur: MutableMap<String, Long> = HashMap(),
        )

        data class MonthAgg(
            val monthIndex: Int,
            var plays: Int = 0,
            var durationSec: Long = 0L,
            val songPlays: MutableMap<String, Int> = HashMap(),
            val artistPlays: MutableMap<String, Int> = HashMap(),
        )

        val songMap = HashMap<String, SongAgg>()
        val artistMap = HashMap<String, ArtistAgg>()
        val albumMap = HashMap<String, AlbumAgg>()
        val playlistMap = HashMap<String, PlaylistAgg>()
        val monthMap = (0..11).associateWith { MonthAgg(it) }
        val dayMap = HashMap<String, DayAgg>()
        val hourlyCounts = HashMap<Int, Int>()
        val hourlyDur = HashMap<Int, Long>()
        val dailyCounts = HashMap<Int, Int>()
        val dailyDur = HashMap<Int, Long>()

        val cal = Calendar.getInstance()
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val columns = arrayOf(
            COL_SONG_ID, COL_SONG_TITLE, COL_ARTIST_NAME, COL_ARTIST_ID,
            COL_ALBUM_NAME, COL_ALBUM_ID, COL_PLAYLIST_NAME, COL_ARTWORK_URL,
            COL_TIMESTAMP, COL_DURATION_SEC, COL_COMPLETED, COL_RELEASE_YEAR,
        )

        db.query(TABLE_PLAYBACK, columns, whereClause, whereArgs, null, null, "$COL_TIMESTAMP ASC").use { c ->
            while (c.moveToNext()) {
                val songId = c.getString(0) ?: continue
                val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "Unknown Title"
                val artist = c.getString(2)?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                val artistId = c.getString(3)?.takeIf { it.isNotBlank() }
                val (cleanAlbum, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(c.getString(4), c.getString(5))
                val playlist = c.getString(6)?.takeIf { it.isNotBlank() }
                val art = c.getString(7)?.takeIf { it.isNotBlank() }
                val ts = c.getLong(8)
                val dur = c.getLong(9).coerceAtLeast(1L)
                val completed = c.getInt(10) != 0
                val releaseYr = if (c.columnCount > 11) c.getInt(11) else 0

                totalPlays++
                totalListeningSec += dur
                if (completed) completedPlays++

                val sAgg = songMap.getOrPut(songId) {
                    SongAgg(songId, title, artist, artistId, cleanAlbum, cleanAlbumId, art)
                }
                sAgg.plays++
                sAgg.durationSec += dur
                if (sAgg.releaseYear <= 0 && releaseYr in 1900..2035) sAgg.releaseYear = releaseYr
                if (sAgg.artworkUrl.isNullOrBlank() && art != null) sAgg.artworkUrl = art
                if (sAgg.album.isNullOrBlank() && cleanAlbum != null) {
                    sAgg.album = cleanAlbum
                    sAgg.albumId = cleanAlbumId
                }

                val aAgg = artistMap.getOrPut(artist) { ArtistAgg(artist, artistId, art) }
                aAgg.plays++
                aAgg.durationSec += dur
                aAgg.songIds.add(songId)
                if (aAgg.artworkUrl.isNullOrBlank() && art != null) aAgg.artworkUrl = art
                if (aAgg.artistId.isNullOrBlank() && artistId != null) aAgg.artistId = artistId

                if (cleanAlbum != null) {
                    val alAgg = albumMap.getOrPut(cleanAlbum) { AlbumAgg(cleanAlbum, artist, cleanAlbumId, art) }
                    alAgg.plays++
                    alAgg.durationSec += dur
                    if (alAgg.albumId.isNullOrBlank() && cleanAlbumId != null) alAgg.albumId = cleanAlbumId
                    if (alAgg.artworkUrl.isNullOrBlank() && art != null) alAgg.artworkUrl = art
                }

                if (playlist != null) {
                    val pAgg = playlistMap.getOrPut(playlist) { PlaylistAgg(playlist, art) }
                    pAgg.plays++
                    pAgg.durationSec += dur
                    if (pAgg.artworkUrl.isNullOrBlank() && art != null) pAgg.artworkUrl = art
                }

                cal.timeInMillis = ts
                val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
                val hr = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                val dow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
                val dayKey = keyFmt.format(Date(ts))
                val dayEpoch = ts / 86_400_000L

                monthMap[monthIdx]?.let { m ->
                    m.plays++
                    m.durationSec += dur
                    m.songPlays[songId] = (m.songPlays[songId] ?: 0) + 1
                    m.artistPlays[artist] = (m.artistPlays[artist] ?: 0) + 1
                }

                val dAgg = dayMap.getOrPut(dayKey) { DayAgg(dayKey, dayEpoch) }
                dAgg.plays++
                dAgg.durationSec += dur
                dAgg.songPlays[songId] = (dAgg.songPlays[songId] ?: 0) + 1
                dAgg.songDur[songId] = (dAgg.songDur[songId] ?: 0L) + dur

                hourlyCounts[hr] = (hourlyCounts[hr] ?: 0) + 1
                hourlyDur[hr] = (hourlyDur[hr] ?: 0L) + dur
                dailyCounts[dow] = (dailyCounts[dow] ?: 0) + 1
                dailyDur[dow] = (dailyDur[dow] ?: 0L) + dur
            }
        }

        val topSongs = songMap.values
            .sortedWith(compareByDescending<SongAgg> { it.plays }.thenByDescending { it.durationSec })
            .take(10)
            .mapIndexed { idx, s ->
                TopSongStat(
                    rank = idx + 1,
                    songId = s.songId,
                    title = s.title,
                    artist = s.artist,
                    artistId = s.artistId,
                    album = s.album,
                    albumId = s.albumId,
                    artworkUrl = s.artworkUrl,
                    playCount = s.plays,
                    durationSec = s.durationSec,
                )
            }

        val topArtists = artistMap.values
            .sortedWith(compareByDescending<ArtistAgg> { it.plays }.thenByDescending { it.durationSec })
            .take(10)
            .mapIndexed { idx, a ->
                val share = if (totalPlays > 0) ((a.plays * 100f) / totalPlays).toInt().coerceIn(1, 100) else 0
                WrapArtistStat(
                    rank = idx + 1,
                    artistName = a.artistName,
                    artistId = a.artistId,
                    artworkUrl = a.artworkUrl,
                    playCount = a.plays,
                    durationSec = a.durationSec,
                    uniqueSongCount = a.songIds.size,
                    sharePercent = share,
                )
            }

        val topAlbums = albumMap.values
            .sortedWith(compareByDescending<AlbumAgg> { it.plays }.thenByDescending { it.durationSec })
            .take(10)
            .mapIndexed { idx, al ->
                TopAlbumStat(
                    rank = idx + 1,
                    albumName = al.albumName,
                    artistName = al.artistName,
                    albumId = al.albumId,
                    artworkUrl = al.artworkUrl,
                    playCount = al.plays,
                    durationSec = al.durationSec,
                )
            }

        val topPlaylists = playlistMap.values
            .sortedWith(compareByDescending<PlaylistAgg> { it.plays }.thenByDescending { it.durationSec })
            .take(5)
            .mapIndexed { idx, p ->
                TopPlaylistStat(
                    rank = idx + 1,
                    playlistName = p.name,
                    artworkUrl = p.artworkUrl,
                    playCount = p.plays,
                    durationSec = p.durationSec,
                )
            }

        val monthSymbols = DateFormatSymbols.getInstance(Locale.ENGLISH)
        val fullMonths = monthSymbols.months
        val shortMonths = monthSymbols.shortMonths
        val monthlyStats = (0..11).map { idx ->
            val m = monthMap.getValue(idx)
            val mTopSongId = m.songPlays.maxByOrNull { it.value }?.key
            val mTopSong = mTopSongId?.let { songMap[it] }
            val mTopArtistName = m.artistPlays.maxByOrNull { it.value }?.key
            val mTopArtist = mTopArtistName?.let { artistMap[it] }
            MonthlyWrapStat(
                monthIndex = idx,
                monthName = fullMonths.getOrElse(idx) { "Month ${idx + 1}" },
                shortName = shortMonths.getOrElse(idx) { "M${idx + 1}" },
                playCount = m.plays,
                durationSec = m.durationSec,
                topSongTitle = mTopSong?.title,
                topSongArtist = mTopSong?.artist,
                topSongArtwork = mTopSong?.artworkUrl,
                topArtistName = mTopArtist?.artistName,
                topArtistArtwork = mTopArtist?.artworkUrl,
            )
        }

        val peakMonth = monthlyStats
            .filter { it.playCount > 0 || it.durationSec > 0L }
            .maxWithOrNull(compareBy<MonthlyWrapStat> { it.durationSec }.thenBy { it.playCount })

        val displayFmt = SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH)
        val bestDayAgg = dayMap.values.maxWithOrNull(compareBy<DayAgg> { it.durationSec }.thenBy { it.plays })
        val peakDay = bestDayAgg?.let { d ->
            val parsedDate = runCatching { keyFmt.parse(d.dateKey) }.getOrNull()
            val dTopSong = d.songPlays.maxByOrNull { it.value }?.key?.let { songMap[it] }
            PeakDayWrapStat(
                dateKey = d.dateKey,
                displayDate = parsedDate?.let { displayFmt.format(it) } ?: d.dateKey,
                playCount = d.plays,
                durationSec = d.durationSec,
                topSongTitle = dTopSong?.title,
                topSongArtist = dTopSong?.artist,
                topSongArtwork = dTopSong?.artworkUrl,
            )
        }

        val sortedEpochs = dayMap.values.map { it.dayEpoch }.distinct().sorted()
        var longestStreak = if (sortedEpochs.isNotEmpty()) 1 else 0
        var curStreak = if (sortedEpochs.isNotEmpty()) 1 else 0
        for (i in 1 until sortedEpochs.size) {
            if (sortedEpochs[i] == sortedEpochs[i - 1] + 1L) {
                curStreak++
                if (curStreak > longestStreak) longestStreak = curStreak
            } else {
                curStreak = 1
            }
        }

        var bingeRecord: WrapBingeRecord? = null
        var bestBingePlays = 0
        var bestBingeDur = 0L
        for (d in dayMap.values) {
            for ((sid, cnt) in d.songPlays) {
                val sdur = d.songDur[sid] ?: 0L
                if (cnt > bestBingePlays || (cnt == bestBingePlays && sdur > bestBingeDur)) {
                    bestBingePlays = cnt
                    bestBingeDur = sdur
                    val s = songMap[sid] ?: continue
                    val parsedDate = runCatching { keyFmt.parse(d.dateKey) }.getOrNull()
                    bingeRecord = WrapBingeRecord(
                        songId = sid,
                        songTitle = s.title,
                        artistName = s.artist,
                        artworkUrl = s.artworkUrl,
                        dayDisplay = parsedDate?.let { displayFmt.format(it) } ?: d.dateKey,
                        playsInDay = cnt,
                        durationSecInDay = sdur,
                    )
                }
            }
        }

        val peakHour = hourlyCounts.maxWithOrNull(
            compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { hourlyDur[it.key] ?: 0L },
        )?.key ?: 16

        val dayNames = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        val bestDow = dailyDur.maxWithOrNull(
            compareBy<Map.Entry<Int, Long>> { it.value }.thenBy { dailyCounts[it.key] ?: 0 },
        )?.key ?: 6

        val topArtistRatio = if (totalPlays > 0 && topArtists.isNotEmpty()) {
            topArtists.first().playCount.toFloat() / totalPlays
        } else 0f

        val personality = calculatePersonality(
            totalPlays = totalPlays,
            uniqueArtists = artistMap.size,
            topArtistRatio = topArtistRatio,
            mostActiveHour = peakHour,
        )

        val completionRate = if (totalPlays > 0) (completedPlays * 100) / totalPlays else 0
        val aura = calculateWrapAura(
            peakHour = peakHour,
            topArtistRatio = topArtistRatio,
            uniqueArtists = artistMap.size,
            uniqueAlbums = albumMap.size,
            completionRate = completionRate,
            longestStreak = longestStreak,
        )

        val artistTopTracks = topArtists.take(4).associate { artStat ->
            val key = artStat.artistName.lowercase(Locale.ROOT)
            val matching = songMap.values
                .filter { s ->
                    s.artist.equals(artStat.artistName, ignoreCase = true) ||
                        s.artist.split(",", "&", "•").any { it.trim().equals(artStat.artistName, ignoreCase = true) }
                }
                .sortedWith(compareByDescending<SongAgg> { it.plays }.thenByDescending { it.durationSec })
                .take(4)
                .mapIndexed { idx, s ->
                    TopSongStat(
                        rank = idx + 1,
                        songId = s.songId,
                        title = s.title,
                        artist = s.artist,
                        artistId = s.artistId,
                        album = s.album,
                        albumId = s.albumId,
                        artworkUrl = s.artworkUrl,
                        playCount = s.plays,
                        durationSec = s.durationSec,
                    )
                }
            key to matching
        }

        val songReleaseYears = songMap.values
            .filter { it.releaseYear in 1900..2035 }
            .associate { it.songId to it.releaseYear }

        val listeningAge = computeListeningAgeFromYearMap(
            wrapYear = year,
            songs = songMap.values.map { s ->
                Triple(
                    TopSongStat(
                        rank = 1,
                        songId = s.songId,
                        title = s.title,
                        artist = s.artist,
                        artistId = s.artistId,
                        album = s.album,
                        albumId = s.albumId,
                        artworkUrl = s.artworkUrl,
                        playCount = s.plays,
                        durationSec = s.durationSec,
                    ),
                    s.releaseYear.takeIf { it in 1900..2035 },
                    s.durationSec,
                )
            },
        )

        val listeningClub = calculateListeningClub(
            peakHour = peakHour,
            completionRate = completionRate,
            topArtistRatio = topArtistRatio,
            uniqueArtists = artistMap.size,
            uniqueAlbums = albumMap.size,
            longestStreak = longestStreak,
        )

        YearWrapData(
            year = year,
            generatedAtMs = System.currentTimeMillis(),
            usesAllTimeFallback = usesAllTimeFallback,
            totalListeningSec = totalListeningSec,
            totalPlays = totalPlays,
            completedPlays = completedPlays,
            averageTrackSec = if (totalPlays > 0) totalListeningSec / totalPlays else 0L,
            uniqueSongsCount = songMap.size,
            uniqueArtistsCount = artistMap.size,
            uniqueAlbumsCount = albumMap.size,
            activeDaysCount = dayMap.size,
            longestStreakDays = longestStreak,
            peakHour = peakHour,
            busiestDayName = dayNames.getOrElse(bestDow) { "Saturday" },
            busiestDayMinutes = (dailyDur[bestDow] ?: 0L) / 60L,
            peakMonth = peakMonth,
            monthlyStats = monthlyStats,
            peakDay = peakDay,
            bingeRecord = bingeRecord,
            hourlyActivity = hourlyCounts,
            hourlyDurationSec = hourlyDur,
            dailyActivity = dailyCounts,
            dailyDurationSec = dailyDur,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topPlaylists = topPlaylists,
            artistTopTracks = artistTopTracks,
            listeningAge = listeningAge,
            listeningClub = listeningClub,
            songReleaseYears = songReleaseYears,
            personality = personality,
            aura = aura,
        )
    }

    private fun calculateListeningClub(
        peakHour: Int,
        completionRate: Int,
        topArtistRatio: Float,
        uniqueArtists: Int,
        uniqueAlbums: Int,
        longestStreak: Int,
    ): WrapListeningClub = when {
        completionRate >= 72 -> WrapListeningClub(
            clubName = "Full-Track Purists",
            roleBadge = "Least Likely to Skip",
            description = "You let tracks breathe from opening bars to final fadeout ($completionRate% completion).",
            clubColorHex = 0xFF1ED760L,
        )
        peakHour in 22..23 || peakHour in 0..4 -> WrapListeningClub(
            clubName = "After-Hours Architects",
            roleBadge = "Midnight Sound Curator",
            description = "Your sharpest listening sessions ignite long after midnight settles in.",
            clubColorHex = 0xFF8C86FFL,
        )
        topArtistRatio >= 0.35f -> WrapListeningClub(
            clubName = "Front-Row Loyalists",
            roleBadge = "Day-One Headliner Fan",
            description = "When an artist resonates with you, you stay locked in on their entire catalog.",
            clubColorHex = 0xFFFF3B24L,
        )
        uniqueAlbums >= 6 -> WrapListeningClub(
            clubName = "Album Immersion Club",
            roleBadge = "Long-Form Listener",
            description = "Across $uniqueAlbums full records, you treated albums as complete stories.",
            clubColorHex = 0xFFF4D03FL,
        )
        longestStreak >= 5 -> WrapListeningClub(
            clubName = "Daily Ritual Society",
            roleBadge = "$longestStreak-Day Streak Leader",
            description = "Music anchored your daily rhythm with relentless consistency.",
            clubColorHex = 0xFFFF6B8BL,
        )
        else -> WrapListeningClub(
            clubName = "Sonic Discovery Guild",
            roleBadge = "Genre Border Crosser",
            description = "Exploring $uniqueArtists distinct artists gave your ${Calendar.getInstance().get(Calendar.YEAR)} feed an unmistakable fingerprint.",
            clubColorHex = 0xFF00D2FFL,
        )
    }

    fun computeListeningAgeFromYearMap(
        wrapYear: Int,
        songs: List<Triple<TopSongStat, Int?, Long>>,
    ): WrapListeningAge? {
        val withYear = songs.filter { it.second != null && it.second in 1920..wrapYear }
        if (withYear.isEmpty()) return null

        var weightedSum = 0.0
        var totalWeight = 0.0
        val decadeWeights = HashMap<String, Long>()
        var earliestPair: Pair<Int, TopSongStat>? = null
        var latestPair: Pair<Int, TopSongStat>? = null

        for ((song, yrNullable, weightSec) in withYear) {
            val yr = yrNullable ?: continue
            val w = weightSec.coerceAtLeast(30L).toDouble()
            weightedSum += yr * w
            totalWeight += w
            val dec = "${(yr % 100) / 10 * 10}s"
            decadeWeights[dec] = (decadeWeights[dec] ?: 0L) + weightSec.coerceAtLeast(30L)
            if (earliestPair == null || yr < earliestPair.first) earliestPair = yr to song
            if (latestPair == null || yr > latestPair.first) latestPair = yr to song
        }

        if (totalWeight <= 0.0) return null
        val avgYr = (weightedSum / totalWeight).toInt().coerceIn(1930, wrapYear)
        val totalDecW = decadeWeights.values.sum().coerceAtLeast(1L)
        val shares = decadeWeights.entries
            .sortedByDescending { it.value }
            .associate { it.key to ((it.value * 100L) / totalDecW).toInt().coerceIn(1, 100) }

        val dominantDec = decadeWeights.maxByOrNull { it.value }?.key ?: "${(avgYr % 100) / 10 * 10}s"
        val subEra = when {
            avgYr % 10 <= 3 -> "early $dominantDec"
            avgYr % 10 <= 6 -> "mid $dominantDec"
            else -> "late $dominantDec"
        }
        val ageYears = (wrapYear - avgYr + 21).coerceIn(16, 86)
        val comment = when {
            ageYears >= 55 -> "You're an old soul."
            ageYears >= 38 -> "Timeless classic energy."
            ageYears >= 28 -> "Nostalgic peak-era curator."
            else -> "Right on the modern pulse."
        }

        return WrapListeningAge(
            ageYears = ageYears,
            dominantDecadeLabel = subEra,
            averageReleaseYear = avgYr,
            headlineComment = comment,
            earliestYear = earliestPair?.first,
            earliestSongTitle = earliestPair?.second?.title,
            earliestArtistName = earliestPair?.second?.artist,
            latestYear = latestPair?.first,
            latestSongTitle = latestPair?.second?.title,
            decadeShares = shares,
        )
    }

    private fun calculateWrapAura(
        peakHour: Int,
        topArtistRatio: Float,
        uniqueArtists: Int,
        uniqueAlbums: Int,
        completionRate: Int,
        longestStreak: Int,
    ): WrapAura {
        val timeTrait = when (peakHour) {
            in 22..23, in 0..4 -> "After-Hours Dreamer"
            in 5..11 -> "Morning Energizer"
            in 12..17 -> "Golden-Hour Cruiser"
            else -> "Evening Echoes"
        }
        val depthTrait = when {
            topArtistRatio >= 0.35f -> "Devoted Loyalist"
            uniqueArtists >= 15 -> "Genre Wanderer"
            else -> "Curated Tastemaker"
        }
        val habitTrait = when {
            completionRate >= 70 -> "Full-Track Purist"
            longestStreak >= 5 -> "$longestStreak-Day Streak Holder"
            uniqueAlbums >= 5 -> "Album Immersionist"
            else -> "Vibe Chaser"
        }

        return when {
            peakHour in 22..23 || peakHour in 0..4 -> WrapAura(
                title = "Ultraviolet Echo & Midnight Gold",
                subtitle = "Your sound lives where late-night focus meets atmospheric depth.",
                primaryHex = 0xFF8A2BE2,
                secondaryHex = 0xFFFC3C44,
                accentHex = 0xFF00DFD8,
                traits = listOf(timeTrait, depthTrait, habitTrait),
            )
            topArtistRatio >= 0.35f -> WrapAura(
                title = "Crimson Pulse & Electric Rose",
                subtitle = "Fiercely loyal to your core artists — when a sound clicks, you lock in.",
                primaryHex = 0xFFFC3C44,
                secondaryHex = 0xFFFF2D55,
                accentHex = 0xFFFF9F0A,
                traits = listOf(timeTrait, depthTrait, habitTrait),
            )
            uniqueArtists >= 15 -> WrapAura(
                title = "Aurora Mint & Solar Cyan",
                subtitle = "Boundless curiosity — you surfed seamlessly across artists, albums, and moods.",
                primaryHex = 0xFF1ED760,
                secondaryHex = 0xFF00B4D8,
                accentHex = 0xFFB86BFF,
                traits = listOf(timeTrait, depthTrait, habitTrait),
            )
            else -> WrapAura(
                title = "Solar Amber & Velvet Flame",
                subtitle = "Balanced energy — equal parts iconic anthems and rich album deep dives.",
                primaryHex = 0xFFFF9F0A,
                secondaryHex = 0xFFFC3C44,
                accentHex = 0xFF5E5CE6,
                traits = listOf(timeTrait, depthTrait, habitTrait),
            )
        }
    }

    private fun calculatePersonality(
        totalPlays: Int,
        uniqueArtists: Int,
        topArtistRatio: Float,
        mostActiveHour: Int,
    ): ListeningPersonality {
        return when {
            mostActiveHour in 22..24 || mostActiveHour in 0..4 -> ListeningPersonality(
                title = "The Night Owl",
                tagline = "Nocturnal Symphony",
                description = "Your favorite musical chapters are written under the quiet cover of midnight.",
                primaryColorHex = 0xFF7928CA, // Royal Violet
            )
            topArtistRatio > 0.40f -> ListeningPersonality(
                title = "The Loyalist",
                tagline = "Devoted Discography Explorer",
                description = "When you fall in love with an artist, you explore every single track and stay true.",
                primaryColorHex = 0xFFFC3C44, // Apple Red
            )
            uniqueArtists > 8 -> ListeningPersonality(
                title = "The Sonic Explorer",
                tagline = "Eclectic & Boundless",
                description = "You cross genres effortlessly, constantly uncovering fresh sounds and diverse voices.",
                primaryColorHex = 0xFF0070F3, // Cobalt Blue
            )
            totalPlays > 50 -> ListeningPersonality(
                title = "The Heavy Streamer",
                tagline = "Soundtrack of Life",
                description = "Music isn't just background noise for you; it's the rhythm driving your entire day.",
                primaryColorHex = 0xFF00DF89, // Aurora Emerald
            )
            else -> ListeningPersonality(
                title = "The Deep Diver",
                tagline = "Focused & Intentional",
                description = "You listen with intent, letting each piece resonate and connect seamlessly.",
                primaryColorHex = 0xFFFF7B00, // Tangerine Amber
            )
        }
    }

    /**
     * If the database is new or empty, bootstrap from existing ListeningProfileStore and LibraryStore!
     */
    fun bootstrapExistingDataIfEmpty(context: Context) {
        try {
            val db = writableDatabase
            val countCursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_PLAYBACK", null)
            val count = if (countCursor.moveToFirst()) countCursor.getInt(0) else 0
            countCursor.close()

            if (count > 0) return // Already populated!

            Log.i(TAG, "Bootstrapping existing listening history into TimeTravel database...")
            ListeningProfileStore.ensureInit(context)
            LibraryStore.ensureInit(context)

            val existingSongs = ListeningProfileStore.songs.value
            val recentSongs = LibraryStore.recentSongs.value

            db.beginTransaction()
            try {
                // 1. Insert recent songs with accurate timestamps
                for ((idx, recent) in recentSongs.withIndex()) {
                    val fakeOffsetMs = idx * 180_000L
                    val ts = System.currentTimeMillis() - fakeOffsetMs
                    val duration = if (recent.durationSec > 0L) recent.durationSec else 195L

                    val (cleanAlbumName, cleanAlbumId) = AlbumMetadataSanitizer.sanitize(recent.album, recent.albumId)
                    val values = ContentValues().apply {
                        put(COL_SESSION_ID, "boot_${recent.id}_${ts}")
                        put(COL_SONG_ID, recent.id)
                        put(COL_SONG_TITLE, recent.title)
                        put(COL_ARTIST_NAME, recent.artists.ifBlank { "Unknown Artist" })
                        put(COL_ARTIST_ID, recent.artistId)
                        put(COL_ALBUM_NAME, cleanAlbumName)
                        put(COL_ALBUM_ID, cleanAlbumId)
                        put(COL_PLAYLIST_NAME, "Recently Played")
                        put(COL_ARTWORK_URL, recent.thumbnailUrl)
                        put(COL_TIMESTAMP, ts)
                        put(COL_DURATION_SEC, duration)
                        put(COL_COMPLETED, 1)
                    }
                    db.insert(TABLE_PLAYBACK, null, values)
                }

                // 2. Also populate song stats from ListeningProfileStore if plays > 0
                for (stat in existingSongs) {
                    val alreadyAdded = recentSongs.any { it.id == stat.id }
                    val playsToInsert = if (alreadyAdded) maxOf(0, stat.plays - 1) else stat.plays

                    repeat(playsToInsert) { playIdx ->
                        val playTime = stat.lastPlayedMs - (playIdx * 86_400_000L * 2) // distribute over past days
                        val values = ContentValues().apply {
                            put(COL_SESSION_ID, "profile_${stat.id}_${playIdx}_${playTime}")
                            put(COL_SONG_ID, stat.id)
                            put(COL_SONG_TITLE, stat.title)
                            put(COL_ARTIST_NAME, stat.artists.ifBlank { "Unknown Artist" })
                            put(COL_ARTIST_ID, stat.artistId)
                            put(COL_ALBUM_NAME, "")
                            put(COL_PLAYLIST_NAME, "Top Songs")
                            put(COL_ARTWORK_URL, stat.thumbnailUrl)
                            put(COL_TIMESTAMP, maxOf(1000L, playTime))
                            put(COL_DURATION_SEC, 210L) // standard ~3.5 min
                            put(COL_COMPLETED, 1)
                        }
                        db.insert(TABLE_PLAYBACK, null, values)
                    }
                }

                db.setTransactionSuccessful()
                Log.i(TAG, "Successfully bootstrapped historical listening data!")
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error bootstrapping history data", e)
        }
    }
}
