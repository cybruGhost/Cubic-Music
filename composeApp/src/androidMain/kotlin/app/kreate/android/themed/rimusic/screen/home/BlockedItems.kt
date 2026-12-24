package app.kreate.android.themed.rimusic.screen.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.kreate.android.R

/** Reversible Home-discovery and queue exclusions, placed after Corrupt songs. */
@Composable
fun BlockedItems() {
    val artists by BlockedArtists.entries.collectAsState()
    val songs by BlockedArtists.songs.collectAsState()
    val palette = colorPalette()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (artists.isEmpty() && songs.isEmpty()) {
            item {
                Text(stringResource(R.string.no_blocked_items), color = palette.textSecondary)
            }
        }
        if (artists.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.blocked_artists),
                    color = palette.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            items(artists.sortedBy { it.name.lowercase() }, key = { "artist:${it.id}:${it.name}" }) { artist ->
                BlockedRow(
                    title = artist.name.ifBlank { artist.id },
                    subtitle = null,
                    onUnblock = { BlockedArtists.unblockArtist(artist.id, artist.name) },
                )
            }
        }
        if (songs.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.blocked_songs),
                    color = palette.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
                )
            }
            items(songs.sortedBy { it.title.lowercase() }, key = { "song:${it.id}" }) { song ->
                BlockedRow(
                    title = song.title.ifBlank { song.id },
                    subtitle = song.artistsText,
                    onUnblock = { BlockedArtists.unblockSong(song.id) },
                )
            }
        }
    }
}

@Composable
private fun BlockedRow(title: String, subtitle: String?, onUnblock: () -> Unit) {
    val palette = colorPalette()
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, maxLines = 2)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = palette.textSecondary, fontSize = 13.sp, maxLines = 1)
            }
        }
        TextButton(onClick = onUnblock) {
            Text(stringResource(R.string.unblock_item), color = palette.accent)
        }
    }
}
