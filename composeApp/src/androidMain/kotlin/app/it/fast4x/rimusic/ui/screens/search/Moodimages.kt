package app.it.fast4x.rimusic.ui.screens.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kreate.android.R
import android.util.Log
import kotlin.math.cos
import kotlin.math.sin

object MoodImages {

    private const val TAG = "MoodImages"

    @DrawableRes
    fun getImageResource(moodTitle: String): Int {
        return getImageResourceOrNull(moodTitle) ?: R.drawable.musical_notes
    }

    /** A null result means the card should draw its own genre art, not reuse a generic note. */
    @DrawableRes
    fun getImageResourceOrNull(moodTitle: String): Int? {
        Log.d(TAG, "Getting image for mood: $moodTitle")

        val resourceId = when {
            moodTitle.contains("Rock", ignoreCase = true) -> R.drawable.mood_rock
            moodTitle.contains("Pop", ignoreCase = true) -> R.drawable.mood_pop
            moodTitle.contains("Jazz", ignoreCase = true) -> R.drawable.mood_jazz
            moodTitle.contains("Hip Hop", ignoreCase = true) ||
                    moodTitle.contains("Rap", ignoreCase = true) -> R.drawable.mood_hiphop
            moodTitle.contains("Electronic", ignoreCase = true) ||
                    moodTitle.contains("EDM", ignoreCase = true) -> R.drawable.mood_electric

            moodTitle.contains("Metal", ignoreCase = true) -> getDrawableIfExists("mood_metal")
            moodTitle.contains("Country", ignoreCase = true) -> getDrawableIfExists("mood_country")
            moodTitle.contains("Blues", ignoreCase = true) -> getDrawableIfExists("mood_blues")
            moodTitle.contains("Chill", ignoreCase = true) ||
                    moodTitle.contains("Relax", ignoreCase = true) -> getDrawableIfExists("mood_chill")
            moodTitle.contains("Workout", ignoreCase = true) ||
                    moodTitle.contains("Gym", ignoreCase = true) -> getDrawableIfExists("mood_workout")
            moodTitle.contains("Party", ignoreCase = true) -> getDrawableIfExists("mood_party")
            moodTitle.contains("Classical", ignoreCase = true) -> getDrawableIfExists("mood_classical")
            moodTitle.contains("Reggae", ignoreCase = true) -> getDrawableIfExists("mood_reggae")
            moodTitle.contains("Latin", ignoreCase = true) -> getDrawableIfExists("mood_latin")
            moodTitle.contains("Indie", ignoreCase = true) -> getDrawableIfExists("mood_indie")
            moodTitle.contains("Folk", ignoreCase = true) -> getDrawableIfExists("mood_folk")
            moodTitle.contains("R&B", ignoreCase = true) ||
                    moodTitle.contains("Soul", ignoreCase = true) -> getDrawableIfExists("mood_rnb")
            moodTitle.contains("K-Pop", ignoreCase = true) -> getDrawableIfExists("mood_kpop")
            moodTitle.contains("Afrobeats", ignoreCase = true) ||
                    moodTitle.contains("Afro", ignoreCase = true) -> getDrawableIfExists("mood_afrobeats")

            // Default fallback
            else -> null
        }

        Log.d(TAG, "Returning resource ID: $resourceId for mood: $moodTitle")
        return resourceId
    }

    private fun getDrawableIfExists(name: String): Int? {
        return try {
            val field = R.drawable::class.java.getField(name)
            val id = field.getInt(null)
            Log.d(TAG, "Found drawable: $name with ID: $id")
            id
        } catch (e: NoSuchFieldException) {
            Log.d(TAG, "Drawable not found: $name, using generated card art")
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting drawable: $name", e)
            null
        }
    }
}

/**
 * Complete local artwork for every Discover card. Known genres keep their supplied covers;
 * everything else gets deterministic, lightweight artwork instead of the repeated music-note
 * placeholder that made African, Arabic and regional sections look unfinished.
 */
@Composable
internal fun MoodCardArtwork(
    title: String,
    @DrawableRes imageResource: Int?,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    if (imageResource != null) {
        Image(
            painter = painterResource(imageResource),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
        return
    }

    val palette = remember(title) {
        val colors = listOf(
            Color(0xFFFF5A62), Color(0xFF7C5CFC), Color(0xFF00BFA6),
            Color(0xFFFFB000), Color(0xFF168CFF), Color(0xFFE849A2),
        )
        val index = (title.hashCode() and Int.MAX_VALUE) % colors.size
        colors[index] to colors[(index + 2) % colors.size]
    }
    val visual = remember(title) {
        when {
            title.contains("afro", true) || title.contains("afric", true) -> MoodVisual.Sun
            title.contains("arab", true) || title.contains("middle east", true) -> MoodVisual.Crescent
            title.contains("christian", true) || title.contains("gospel", true) ||
                title.contains("worship", true) || title.contains("spiritual", true) -> MoodVisual.Faith
            title.contains("jazz", true) || title.contains("blues", true) ||
                title.contains("r&b", true) || title.contains("soul", true) -> MoodVisual.Microphone
            title.contains("classical", true) || title.contains("piano", true) -> MoodVisual.Keys
            title.contains("country", true) || title.contains("folk", true) ||
                title.contains("rock", true) || title.contains("metal", true) ||
                title.contains("indie", true) || title.contains("alternative", true) -> MoodVisual.Strings
            title.contains("chill", true) || title.contains("sleep", true) ||
                title.contains("relax", true) -> MoodVisual.MoonWave
            title.contains("party", true) || title.contains("dance", true) ||
                title.contains("workout", true) || title.contains("elect", true) ||
                title.contains("pop", true) || title.contains("k-pop", true) -> MoodVisual.Equalizer
            title.contains("latin", true) || title.contains("reggae", true) -> MoodVisual.Percussion
            title.contains("india", true) || title.contains("bollywood", true) ||
                title.contains("hindi", true) || title.contains("punjabi", true) ||
                title.contains("desi", true) -> MoodVisual.Lotus
            title.contains("focus", true) || title.contains("study", true) ||
                title.contains("commute", true) || title.contains("podcast", true) -> MoodVisual.Headphones
            else -> MoodVisual.Vinyl
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(palette.first, palette.second, Color.Black.copy(alpha = 0.82f))
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = palette.second.copy(alpha = 0.95f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.79f, size.height * 0.23f),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.18f),
                radius = size.minDimension * 0.30f,
                center = Offset(size.width * 0.18f, size.height * 0.88f),
            )
            val ink = foreground.copy(alpha = 0.92f)
            val center = Offset(size.width * 0.52f, size.height * 0.52f)
            when (visual) {
                MoodVisual.Sun -> {
                    val inner = size.minDimension * 0.20f
                    repeat(16) { index ->
                        val angle = Math.toRadians((index * 22.5).toDouble())
                        drawLine(
                            color = ink.copy(alpha = 0.72f),
                            start = Offset(
                                center.x + cos(angle).toFloat() * inner * 1.35f,
                                center.y + sin(angle).toFloat() * inner * 1.35f,
                            ),
                            end = Offset(
                                center.x + cos(angle).toFloat() * inner * 2.15f,
                                center.y + sin(angle).toFloat() * inner * 2.15f,
                            ),
                            strokeWidth = size.minDimension * 0.035f,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawCircle(ink, inner, center)
                    drawCircle(palette.first, inner * 0.45f, center)
                }

                MoodVisual.Crescent -> {
                    drawCircle(ink, size.minDimension * 0.30f, center)
                    drawCircle(
                        palette.second,
                        size.minDimension * 0.27f,
                        Offset(center.x + size.width * 0.13f, center.y - size.height * 0.08f),
                    )
                    repeat(4) { index ->
                        drawCircle(
                            ink,
                            size.minDimension * (0.025f + index * 0.005f),
                            Offset(size.width * (0.68f + index * 0.07f), size.height * (0.24f + index % 2 * 0.10f)),
                        )
                    }
                }

                MoodVisual.Faith -> {
                    repeat(12) { index ->
                        val angle = Math.toRadians((index * 30.0) - 90.0)
                        drawLine(
                            color = ink.copy(alpha = 0.42f),
                            start = Offset(
                                center.x + cos(angle).toFloat() * size.minDimension * 0.16f,
                                center.y + sin(angle).toFloat() * size.minDimension * 0.16f,
                            ),
                            end = Offset(
                                center.x + cos(angle).toFloat() * size.minDimension * 0.42f,
                                center.y + sin(angle).toFloat() * size.minDimension * 0.42f,
                            ),
                            strokeWidth = size.minDimension * 0.025f,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.13f),
                        radius = size.minDimension * 0.27f,
                        center = center,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(center.x, size.height * 0.22f),
                        end = Offset(center.x, size.height * 0.80f),
                        strokeWidth = size.minDimension * 0.085f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = Offset(size.width * 0.31f, size.height * 0.43f),
                        end = Offset(size.width * 0.73f, size.height * 0.43f),
                        strokeWidth = size.minDimension * 0.085f,
                        cap = StrokeCap.Round,
                    )
                }

                MoodVisual.Microphone -> rotate(-18f, center) {
                    drawCircle(
                        color = ink,
                        radius = size.minDimension * 0.19f,
                        center = Offset(center.x, size.height * 0.31f),
                    )
                    repeat(3) { index ->
                        drawLine(
                            color = palette.first.copy(alpha = 0.65f),
                            start = Offset(size.width * (0.40f + index * 0.06f), size.height * 0.23f),
                            end = Offset(size.width * (0.40f + index * 0.06f), size.height * 0.39f),
                            strokeWidth = size.minDimension * 0.018f,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawLine(
                        color = ink,
                        start = Offset(center.x, size.height * 0.42f),
                        end = Offset(center.x, size.height * 0.82f),
                        strokeWidth = size.minDimension * 0.10f,
                        cap = StrokeCap.Round,
                    )
                }

                MoodVisual.Keys -> {
                    val keyWidth = size.width * 0.12f
                    repeat(6) { index ->
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(size.width * 0.12f + index * keyWidth, size.height * 0.22f),
                            size = Size(keyWidth * 0.88f, size.height * 0.58f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.018f),
                        )
                    }
                    listOf(1, 2, 4).forEach { index ->
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.78f),
                            topLeft = Offset(size.width * 0.07f + index * keyWidth, size.height * 0.22f),
                            size = Size(keyWidth * 0.58f, size.height * 0.34f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.014f),
                        )
                    }
                }

                MoodVisual.Strings -> rotate(-24f, center) {
                    drawCircle(ink, size.minDimension * 0.25f, Offset(center.x - size.width * 0.12f, center.y + size.height * 0.10f))
                    drawCircle(palette.first, size.minDimension * 0.08f, Offset(center.x - size.width * 0.12f, center.y + size.height * 0.10f))
                    drawLine(
                        ink,
                        Offset(center.x, center.y - size.height * 0.02f),
                        Offset(size.width * 0.94f, size.height * 0.04f),
                        size.minDimension * 0.12f,
                        StrokeCap.Round,
                    )
                    repeat(3) { index ->
                        drawLine(
                            Color.Black.copy(alpha = 0.45f),
                            Offset(center.x - size.width * 0.30f, center.y + size.height * (0.06f + index * 0.035f)),
                            Offset(size.width * 0.93f, size.height * (0.02f + index * 0.02f)),
                            size.minDimension * 0.012f,
                        )
                    }
                }

                MoodVisual.MoonWave -> {
                    drawCircle(ink, size.minDimension * 0.25f, Offset(center.x - size.width * 0.10f, center.y - size.height * 0.10f))
                    drawCircle(palette.second, size.minDimension * 0.23f, Offset(center.x, center.y - size.height * 0.16f))
                    repeat(3) { index ->
                        drawArc(
                            color = ink.copy(alpha = 0.50f + index * 0.14f),
                            startAngle = 20f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(size.width * (0.08f + index * 0.05f), size.height * (0.55f + index * 0.08f)),
                            size = Size(size.width * (0.82f - index * 0.10f), size.height * 0.24f),
                            style = Stroke(size.minDimension * 0.035f, cap = StrokeCap.Round),
                        )
                    }
                }

                MoodVisual.Equalizer -> {
                    val heights = listOf(0.34f, 0.62f, 0.48f, 0.76f, 0.55f, 0.30f)
                    heights.forEachIndexed { index, height ->
                        val x = size.width * (0.18f + index * 0.13f)
                        drawLine(
                            color = ink,
                            start = Offset(x, center.y - size.height * height / 2f),
                            end = Offset(x, center.y + size.height * height / 2f),
                            strokeWidth = size.width * 0.065f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                MoodVisual.Percussion -> {
                    listOf(Offset(size.width * 0.36f, size.height * 0.58f), Offset(size.width * 0.68f, size.height * 0.45f)).forEachIndexed { index, drum ->
                        drawCircle(ink, size.minDimension * (if (index == 0) 0.22f else 0.18f), drum)
                        drawCircle(palette.first, size.minDimension * (if (index == 0) 0.15f else 0.12f), drum)
                    }
                    drawLine(ink, Offset(size.width * 0.18f, size.height * 0.12f), Offset(size.width * 0.58f, size.height * 0.48f), size.minDimension * 0.035f, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * 0.82f, size.height * 0.08f), Offset(size.width * 0.64f, size.height * 0.36f), size.minDimension * 0.035f, StrokeCap.Round)
                }

                MoodVisual.Lotus -> {
                    repeat(5) { index ->
                        rotate((index - 2) * 24f, center) {
                            drawOval(
                                color = ink.copy(alpha = 0.82f),
                                topLeft = Offset(center.x - size.width * 0.10f, center.y - size.height * 0.34f),
                                size = Size(size.width * 0.20f, size.height * 0.47f),
                            )
                        }
                    }
                    drawArc(
                        color = ink,
                        startAngle = 12f,
                        sweepAngle = 156f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.18f, size.height * 0.49f),
                        size = Size(size.width * 0.64f, size.height * 0.34f),
                        style = Stroke(size.minDimension * 0.045f, cap = StrokeCap.Round),
                    )
                }

                MoodVisual.Headphones -> {
                    drawArc(
                        color = ink,
                        startAngle = 190f,
                        sweepAngle = 160f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.19f, size.height * 0.18f),
                        size = Size(size.width * 0.62f, size.height * 0.62f),
                        style = Stroke(size.minDimension * 0.075f, cap = StrokeCap.Round),
                    )
                    listOf(size.width * 0.23f, size.width * 0.68f).forEach { x ->
                        drawRoundRect(
                            color = ink,
                            topLeft = Offset(x, size.height * 0.49f),
                            size = Size(size.width * 0.13f, size.height * 0.28f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.05f),
                        )
                    }
                }

                MoodVisual.Vinyl -> {
                    drawCircle(Color.Black.copy(alpha = 0.86f), size.minDimension * 0.36f, center)
                    repeat(3) { index ->
                        drawCircle(
                            Color.White.copy(alpha = 0.13f),
                            size.minDimension * (0.19f + index * 0.055f),
                            center,
                            style = Stroke(size.minDimension * 0.012f),
                        )
                    }
                    drawCircle(palette.first, size.minDimension * 0.12f, center)
                    drawCircle(ink, size.minDimension * 0.025f, center)
                }
            }
        }
    }
}

private enum class MoodVisual {
    Sun,
    Crescent,
    Faith,
    Microphone,
    Keys,
    Strings,
    MoonWave,
    Equalizer,
    Percussion,
    Lotus,
    Headphones,
    Vinyl,
}
