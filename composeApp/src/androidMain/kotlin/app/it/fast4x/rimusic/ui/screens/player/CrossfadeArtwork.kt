package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import app.it.fast4x.rimusic.service.modern.CrossfadeState
import app.kreate.android.me.knighthat.coil.ImageCacheFactory

/** Uses the same diagonal incoming-cover reveal as the mini-player. */
@Composable
internal fun CrossfadeArtwork(
    currentArtworkUrl: String,
    crossfadeState: CrossfadeState,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    animateTrackChanges: Boolean = true,
) {
    val outgoingArtworkUrl = crossfadeState.outgoingItem
        ?.mediaMetadata
        ?.artworkUri
        ?.toString()
        .orEmpty()
    val incomingArtworkUrl = crossfadeState.incomingItem
        ?.mediaMetadata
        ?.artworkUri
        ?.toString()
        .orEmpty()
    val revealIncoming = crossfadeState.isActive && incomingArtworkUrl.isNotBlank()
    val baseArtworkUrl = if (revealIncoming) {
        outgoingArtworkUrl.ifBlank { currentArtworkUrl }
    } else {
        currentArtworkUrl
    }

    if (revealIncoming) {
        Box(modifier = modifier) {
            ArtworkImage(
                artworkUrl = baseArtworkUrl,
                contentScale = contentScale,
            )
            ArtworkImage(
                artworkUrl = incomingArtworkUrl,
                contentScale = contentScale,
                modifier = Modifier.diagonalArtworkReveal(crossfadeState.progress),
            )
        }
    } else if (animateTrackChanges) {
        AnimatedContent(
            targetState = currentArtworkUrl,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = modifier,
            label = "CrossfadeArtwork",
        ) { artworkUrl ->
            ArtworkImage(
                artworkUrl = artworkUrl,
                contentScale = contentScale,
            )
        }
    } else {
        ArtworkImage(
            artworkUrl = currentArtworkUrl,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

@Composable
private fun ArtworkImage(
    artworkUrl: String,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = ImageCacheFactory.Painter(artworkUrl),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.fillMaxSize(),
    )
}

internal fun Modifier.diagonalArtworkReveal(progress: Float): Modifier = drawWithContent {
    val split = size.width * progress.coerceIn(0f, 1f)
    val revealPath = Path().apply {
        moveTo(0f, 0f)
        lineTo(split, 0f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    clipPath(revealPath) {
        this@drawWithContent.drawContent()
    }
}
