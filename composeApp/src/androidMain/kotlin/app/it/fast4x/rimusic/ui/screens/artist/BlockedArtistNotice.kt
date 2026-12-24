package app.it.fast4x.rimusic.ui.screens.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.kreate.android.R

@Composable
fun BlockedArtistNotice(artistId: String, artistName: String) {
    val blockedArtists by BlockedArtists.entries.collectAsState()
    if (!BlockedArtists.isBlocked(artistId, artistName, blockedArtists)) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF5B1717))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.blocked_entity),
            contentDescription = stringResource(R.string.blocked_artist_label),
            tint = Color(0xFFFF5A52),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = stringResource(R.string.blocked_artist_page_notice, artistName),
            color = Color.White,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
