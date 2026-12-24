package app.kreate.android.me.knighthat.database.ext

import androidx.room.Embedded
import app.it.fast4x.rimusic.models.Album
import app.it.fast4x.rimusic.models.Artist
import app.it.fast4x.rimusic.models.Playlist

/** Yearly song relationships used to rebuild Rewind after user exclusions. */
data class RewindArtistSong(
    val songId: String,
    @Embedded val artist: Artist,
)

data class RewindAlbumSong(
    val songId: String,
    @Embedded val album: Album,
)

data class RewindPlaylistSong(
    val songId: String,
    @Embedded val playlist: Playlist,
)
