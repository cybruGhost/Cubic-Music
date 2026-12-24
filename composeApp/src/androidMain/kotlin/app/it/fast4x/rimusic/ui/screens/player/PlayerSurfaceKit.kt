package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.palette.graphics.Palette
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.utils.getBitmapFromUrl
import app.kreate.android.me.knighthat.coil.thumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Text and artwork a player surface shows for the current item. */
@Immutable
internal data class SurfaceTrack(
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
)

internal fun MediaItem.toSurfaceTrack(): SurfaceTrack {
    fun CharSequence?.clean() = this?.toString()
        ?.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }
        ?.let(::cleanPrefix)
        .orEmpty()
    return SurfaceTrack(
        title = mediaMetadata.title.clean(),
        artist = mediaMetadata.artist.clean(),
        album = mediaMetadata.albumTitle.clean(),
        artworkUrl = mediaMetadata.artworkUri?.toString()
            ?.takeUnless { it.isBlank() || it == "null" }
            .orEmpty(),
    )
}

/** Colours taken from the artwork, used by the surfaces for their own backdrops. */
@Immutable
internal data class ArtworkTones(
    /** Saturated mid tone: buttons, played progress. */
    val glow: Color,
    /** Very dark tone of the same hue: backdrop. */
    val deep: Color,
    /** Muted tone: secondary panels. */
    val muted: Color,
)

internal fun fallbackTones(accent: Color) = ArtworkTones(
    glow = accent,
    deep = lerp(accent, Color.Black, 0.82f),
    muted = lerp(accent, Color(0xFF1B1B1F), 0.6f),
)

/** Reads the artwork once per track and derives [ArtworkTones]; falls back to [accent]. */
@Composable
internal fun rememberArtworkTones(artworkUrl: String, accent: Color): ArtworkTones {
    val context = LocalContext.current
    var tones by remember(accent) { mutableStateOf(fallbackTones(accent)) }
    LaunchedEffect(artworkUrl, accent) {
        if (artworkUrl.isBlank()) {
            tones = fallbackTones(accent)
            return@LaunchedEffect
        }
        val extracted = runCatching {
            withContext(Dispatchers.IO) {
                val url = artworkUrl.thumbnail(256) ?: artworkUrl
                val palette = Palette.from(getBitmapFromUrl(context, url)).generate()
                val fallback = accent.toArgbSafe()
                val vibrant = Color(palette.getVibrantColor(palette.getDominantColor(fallback)))
                val darkSeed = Color(palette.getDarkMutedColor(palette.getDarkVibrantColor(fallback)))
                val muted = Color(palette.getMutedColor(palette.getDominantColor(fallback)))
                ArtworkTones(
                    glow = vibrant.liftForDarkBackdrop(),
                    deep = lerp(darkSeed, Color.Black, 0.55f),
                    muted = lerp(muted, Color(0xFF141416), 0.45f),
                )
            }
        }.getOrNull()
        tones = extracted ?: fallbackTones(accent)
    }
    return tones
}

private fun Color.toArgbSafe(): Int {
    val a = (alpha * 255).toInt() shl 24
    val r = (red * 255).toInt() shl 16
    val g = (green * 255).toInt() shl 8
    val b = (blue * 255).toInt()
    return a or r or g or b
}

/** Keeps a colour bright enough to read as an accent on a near-black backdrop. */
private fun Color.liftForDarkBackdrop(): Color {
    val luminance = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    return if (luminance < 0.32f) lerp(this, Color.White, (0.32f - luminance) * 1.6f) else this
}

internal fun validDuration(durationMs: Long): Long =
    durationMs.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L

internal fun progressOf(positionMs: Long, durationMs: Long): Float {
    val duration = validDuration(durationMs)
    return if (duration > 0L) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
}

/**
 * Scrub state for a seek control: while the finger is down the control shows [fraction]
 * instead of the live position, and only one seek is sent, when the finger lifts.
 */
internal class ScrubState {
    var fraction by mutableFloatStateOf(0f)
    var active by mutableStateOf(false)

    fun displayed(liveFraction: Float) = if (active) fraction else liveFraction
}

@Composable
internal fun rememberScrubState() = remember { ScrubState() }

/** Tap-to-seek and drag-to-scrub along the x axis of the element. */
internal fun Modifier.scrubToSeek(
    scrub: ScrubState,
    durationMs: Long,
    onSeek: (Long) -> Unit,
): Modifier {
    val duration = validDuration(durationMs)
    return this
        .pointerInput(duration) {
            detectTapGestures { offset ->
                if (duration > 0L) {
                    val f = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeek((f * duration).toLong())
                }
            }
        }
        .pointerInput(duration) {
            detectHorizontalDragGestures(
                onDragStart = { offset ->
                    if (duration > 0L) {
                        scrub.fraction = (offset.x / size.width).coerceIn(0f, 1f)
                        scrub.active = true
                    }
                },
                onDragEnd = {
                    if (scrub.active && duration > 0L) onSeek((scrub.fraction * duration).toLong())
                    scrub.active = false
                },
                onDragCancel = { scrub.active = false },
                onHorizontalDrag = { change, _ ->
                    if (scrub.active) {
                        change.consume()
                        scrub.fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                },
            )
        }
}
