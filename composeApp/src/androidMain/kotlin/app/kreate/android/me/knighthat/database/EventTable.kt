package app.kreate.android.me.knighthat.database

import android.database.SQLException
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RewriteQueriesToDropUnusedColumns
import androidx.room.Transaction
import app.it.fast4x.rimusic.models.Album
import app.it.fast4x.rimusic.models.Artist
import app.it.fast4x.rimusic.models.Event
import app.it.fast4x.rimusic.models.PlaylistPreview
import app.it.fast4x.rimusic.models.Song
import kotlinx.coroutines.flow.Flow
import app.kreate.android.me.knighthat.database.ext.AlbumListeningStat
import app.kreate.android.me.knighthat.database.ext.ArtistListeningStat
import app.kreate.android.me.knighthat.database.ext.EventWithSong
import app.kreate.android.me.knighthat.database.ext.SongListeningStat
import app.kreate.android.me.knighthat.database.ext.RewindArtistSong
import app.kreate.android.me.knighthat.database.ext.RewindAlbumSong
import app.kreate.android.me.knighthat.database.ext.RewindPlaylistSong

@Dao
@RewriteQueriesToDropUnusedColumns
interface EventTable {

    @Query("SELECT COUNT(*) FROM Event")
    fun countAll(): Flow<Long>

    @Query("SELECT MAX(timestamp) FROM Event")
    suspend fun latestTimestamp(): Long?

    @Transaction
    @Query("SELECT DISTINCT * FROM Event LIMIT :limit")
    fun allWithSong( limit: Int = Int.MAX_VALUE ): Flow<List<EventWithSong>>

    /** Fetch only plays whose recorded timestamp falls inside one Rewind year. */
    @Transaction
    @Query("SELECT * FROM Event WHERE timestamp >= :from AND timestamp < :toExclusive ORDER BY timestamp ASC, id ASC")
    fun allWithSongBetween(from: Long, toExclusive: Long): Flow<List<EventWithSong>>

    @Query("""
        SELECT SAM.songId AS songId, A.* FROM SongArtistMap SAM
        JOIN Artist A ON A.id = SAM.artistId
        WHERE SAM.songId IN (
            SELECT DISTINCT songId FROM Event WHERE timestamp >= :from AND timestamp < :toExclusive
        )
    """)
    fun rewindArtistSongsBetween(from: Long, toExclusive: Long): Flow<List<RewindArtistSong>>

    @Query("""
        SELECT SAM.songId AS songId, A.* FROM SongAlbumMap SAM
        JOIN Album A ON A.id = SAM.albumId
        WHERE SAM.songId IN (
            SELECT DISTINCT songId FROM Event WHERE timestamp >= :from AND timestamp < :toExclusive
        )
    """)
    fun rewindAlbumSongsBetween(from: Long, toExclusive: Long): Flow<List<RewindAlbumSong>>

    @Query("""
        SELECT SPM.songId AS songId, P.* FROM SongPlaylistMap SPM
        JOIN Playlist P ON P.id = SPM.playlistId
        WHERE SPM.songId IN (
            SELECT DISTINCT songId FROM Event WHERE timestamp >= :from AND timestamp < :toExclusive
        )
    """)
    fun rewindPlaylistSongsBetween(from: Long, toExclusive: Long): Flow<List<RewindPlaylistSong>>

    /**
     * Return a list of songs that were listened to by user.
     *
     * Songs must be listened at least once within [from] and [to]
     * be included in the results.
     *
     * Results are sorted from most listened to least listened to.
     *
     * By default, only [from] is required, [to] is set to current time.
     * Meaning fetch all from [from] to present.
     *
     * @param from beginning of period to query in epoch millis format
     * @param to the end of period to query in epoch millis format
     * @param limit trim result to have maximum size of this value
     *
     * @return [Song]s that were listened to at least once in period in descending order
     */
    @Query("""
        SELECT DISTINCT S.*
        FROM Song S
        JOIN Event E ON E.songId = S.id
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY E.songId 
        ORDER BY SUM(E.playtime) DESC
        LIMIT :limit
    """)
    fun findSongsMostPlayedBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<Song>>

    @Query("""
        SELECT S.*, SUM(MAX(E.playtime, 0)) AS playTimeMs, COUNT(*) AS playCount, MAX(E.timestamp) AS lastPlayedAt
        FROM Song S
        JOIN Event E ON E.songId = S.id
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY S.id
        ORDER BY playTimeMs DESC, playCount DESC, lastPlayedAt DESC, S.id ASC
        LIMIT :limit
    """)
    fun findSongListeningStatsBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<SongListeningStat>>
    @Query("""
        SELECT S.*, SUM(E.playtime) AS playTimeMs, COUNT(E.id) AS playCount, MAX(E.timestamp) AS lastPlayedAt
        FROM Song S
        JOIN Event E ON E.songId = S.id
        GROUP BY S.id
        ORDER BY lastPlayedAt DESC
    """)
    fun findCompleteSongHistory(): Flow<List<SongListeningStat>>

    /**
     * Return a list of artists that have their songs listened to by user.
     *
     * Songs must be listened at least once within [from] and [to]
     * be included in the results.
     *
     * Results are sorted by total [Song.totalPlayTimeMs] in descending order.
     *
     * By default, only [from] is required, [to] is set to current time.
     * Meaning fetch all from [from] to present.
     *
     * @param from beginning of period to query in epoch millis format
     * @param to the end of period to query in epoch millis format
     * @param limit trim result to have maximum size of this value
     *
     * @return [Artist]s that have their songs listened to at least once in period in descending order
     */
    @Query("""
        SELECT DISTINCT A.*
        FROM Artist A
        JOIN SongArtistMap SAM ON SAM.artistId = A.id
        JOIN Event E ON E.songId = SAM.songId
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY A.id
        ORDER BY SUM(E.playtime) DESC
        LIMIT :limit
    """)
    fun findArtistsMostPlayedBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<Artist>>

    @Query("""
        SELECT A.*, SUM(MAX(E.playtime, 0)) AS playTimeMs, COUNT(DISTINCT E.songId) AS songCount
        FROM Artist A
        JOIN SongArtistMap SAM ON SAM.artistId = A.id
        JOIN Event E ON E.songId = SAM.songId
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY A.id
        ORDER BY playTimeMs DESC, songCount DESC, A.id ASC
        LIMIT :limit
    """)
    fun findArtistListeningStatsBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<ArtistListeningStat>>

    /**
     * Return a list of albums that have their songs listened to by user.
     *
     * Songs must be listened at least once within [from] and [to]
     * be included in the results.
     *
     * Results are sorted by total [Song.totalPlayTimeMs] in descending order.
     *
     * By default, only [from] is required, [to] is set to current time.
     * Meaning fetch all from [from] to present.
     *
     * @param from beginning of period to query in epoch millis format
     * @param to the end of period to query in epoch millis format
     * @param limit trim result to have maximum size of this value
     *
     * @return [Album]s that have their songs listened to at least once in period in descending order
     */
    @Query("""
        SELECT DISTINCT A.*
        FROM Album A
        JOIN SongAlbumMap SAM ON SAM.albumId = A.id
        JOIN Event E ON E.songId = SAM.songId
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY A.id
        ORDER BY SUM(E.playtime) DESC
        LIMIT :limit
    """)
    fun findAlbumsMostPlayedBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<Album>>

    @Query("""
        SELECT A.*, SUM(MAX(E.playtime, 0)) AS playTimeMs, COUNT(DISTINCT E.songId) AS songCount
        FROM Album A
        JOIN SongAlbumMap SAM ON SAM.albumId = A.id
        JOIN Event E ON E.songId = SAM.songId
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY A.id
        ORDER BY playTimeMs DESC, songCount DESC, A.id ASC
        LIMIT :limit
    """)
    fun findAlbumListeningStatsBetween(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<AlbumListeningStat>>

    /**
     * Return a list of playlists that have their songs were listened to by user.
     *
     * Songs must be listened at least once within [from] and [to]
     * be included in the results.
     *
     * Results are converted into [PlaylistPreview] and
     * sorted by total [Song.totalPlayTimeMs] in descending order.
     *
     * By default, only [from] is required, [to] is set to current time.
     * Meaning fetch all from [from] to present.
     *
     * @param from beginning of period to query in epoch millis format
     * @param to the end of period to query in epoch millis format
     * @param limit trim result to have maximum size of this value
     *
     * @return [PlaylistPreview] that their songs were listened to at least once in period in descending order
     */
    @Query("""
        SELECT DISTINCT P.*, COUNT(DISTINCT SPM.songId) AS songCount
        FROM Playlist P
        JOIN SongPlaylistMap SPM ON SPM.playlistId = P.id
        JOIN Event E ON E.songId = SPM.songId
        WHERE E."timestamp" BETWEEN :from AND :to
        GROUP BY P.id
        ORDER BY SUM(E.playtime) DESC
        LIMIT :limit
    """)
    fun findPlaylistMostPlayedBetweenAsPreview(
        from: Long,
        to: Long = System.currentTimeMillis(),
        limit: Int = Int.MAX_VALUE
    ): Flow<List<PlaylistPreview>>

    /**
     * Return a list of songs sorted by last played timestamp (most recently played first).
     *
     * @param limit maximum number of results
     * @return [Song]s sorted by last played date (descending)
     */
    @Query("""
        SELECT S.*
        FROM Song S
        JOIN Event E ON E.songId = S.id
        GROUP BY S.id
        ORDER BY MAX(E.timestamp) DESC
        LIMIT :limit
    """)
    fun findSongsLastPlayed(
        limit: Int = Int.MAX_VALUE
    ): Flow<List<Song>>

    /**
     * Attempt to write [event] into database.
     *
     * ### Standalone use
     *
     * When error occurs and [SQLException] is thrown,
     * it'll simply be ignored.
     *
     * ### Transaction use
     *
     * When error occurs and [SQLException] is thrown,
     * it'll simply be ignored and the transaction continues.
     *
     * @param event data intended to insert in to database
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertIgnore( event: Event )

    @Query("DELETE FROM Event")
    fun deleteAll(): Int

    /**
     * return the sum of playtime for a given song over a given period.
     * @param songId song id
     * @param from start of the period (epoch millis)
     * @param to end of the period (epoch millis)
     * @return sum of playtime in ms
     */
    @Query("SELECT IFNULL(SUM(E.playtime), 0) FROM Event E WHERE E.songId = :songId AND E.timestamp BETWEEN :from AND :to")
    fun getSongPlayTimeBetween(songId: String, from: Long, to: Long = System.currentTimeMillis()): Flow<Long>
}
