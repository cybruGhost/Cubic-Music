/*
 * Cassette artwork adapted from Blazify (GPL-3.0): retro tape shell, label art and
 * spinning reels whose tape transfers with playback progress.
 */
package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.utils.formatAsDuration
import app.kreate.android.R
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin


internal val CassetteShellTop = Color(0xFF5A4B3D)
internal val CassetteShellMid = Color(0xFF3B3128)
internal val CassetteShellBottom = Color(0xFF262019)
internal val CassetteCream = Color(0xFFF2E7D0)
internal val CassetteCreamDark = Color(0xFFE4D6BC)
internal val CassetteLabelBorder = Color(0xFFC9B999)
internal val CassetteWindow = Color(0xFF241D15)
internal val CassetteSpool = Color(0xFF14100B)
internal val CassetteHub = Color(0xFFEFE6D2)
internal val CassetteInk = Color(0xFF3A2F24)


@Composable
internal fun CassetteTape(
    isPlaying: Boolean,
    progress: Float,
    accent: Color,
    artworkPainter: Painter?,
    crossfadeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            rotation.animateTo(
                targetValue = rotation.value + 360f,
                animationSpec = tween(durationMillis = 3000, easing = LinearEasing),
            )
        }
    }
    val tape by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = LinearEasing),
        label = "cassette_tape_transfer",
    )

    BoxWithConstraints(modifier = modifier.aspectRatio(1.55f)) {
        val boxWidth = maxWidth
        val boxHeight = maxHeight

        Canvas(Modifier.fillMaxSize()) {
            drawCassetteBase()
        }

        artworkPainter?.let { painter ->
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = boxWidth * 0.075f, y = boxHeight * 0.075f)
                    .size(width = boxWidth * 0.83f, height = boxHeight * 0.545f)
                    .clip(RoundedCornerShape(boxWidth * 0.02f))
                    .alpha(0.22f),
            )
        }

        Canvas(Modifier.fillMaxSize()) {
            drawCassetteDetails(tape, rotation.value, accent)
        }

        artworkPainter?.let { painter ->
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = boxWidth * 0.10f, y = boxHeight * 0.10f)
                    .size(width = boxWidth * 0.055f, height = boxHeight * 0.085f)
                    .clip(RoundedCornerShape(boxWidth * 0.008f))
                    .border(
                        1.dp,
                        CassetteInk.copy(alpha = 0.6f),
                        RoundedCornerShape(boxWidth * 0.008f),
                    ),
            )
        }

        Text(
            text = "A",
            color = CassetteInk,
            fontWeight = FontWeight.Black,
            fontSize = (boxWidth.value * 0.045f).sp,
            modifier = Modifier.offset(x = boxWidth * 0.182f, y = boxHeight * 0.095f),
        )
        Text(
            text = "60",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = (boxWidth.value * 0.052f).sp,
            modifier = Modifier.offset(x = boxWidth * 0.82f, y = boxHeight * 0.465f),
        )

        if (crossfadeEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.crossfade_active_badge),
                    color = accent,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    letterSpacing = 0.sp,
                )
            }
        }
    }
}

private fun DrawScope.drawCassetteBase() {
    val width = size.width
    val height = size.height

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.08f),
        topLeft = Offset(width * 0.05f, height * 0.10f),
        size = Size(width * 0.97f, height * 0.93f),
        cornerRadius = CornerRadius(width * 0.06f, width * 0.06f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f),
        topLeft = Offset(width * 0.035f, height * 0.075f),
        size = Size(width * 0.965f, height * 0.925f),
        cornerRadius = CornerRadius(width * 0.055f, width * 0.055f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(width * 0.022f, height * 0.048f),
        size = Size(width * 0.96f, height * 0.93f),
        cornerRadius = CornerRadius(width * 0.05f, width * 0.05f),
    )

    val shellTopLeft = Offset(width * 0.005f, 0f)
    val shellSize = Size(width * 0.97f, height * 0.955f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(CassetteShellTop, CassetteShellMid, CassetteShellBottom)
        ),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = CornerRadius(width * 0.045f, width * 0.045f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(shellTopLeft.x + width * 0.012f, shellTopLeft.y + height * 0.02f),
        size = Size(shellSize.width - width * 0.024f, shellSize.height - height * 0.04f),
        cornerRadius = CornerRadius(width * 0.035f, width * 0.035f),
        style = Stroke(width = width * 0.003f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.10f),
        topLeft = shellTopLeft,
        size = shellSize,
        cornerRadius = CornerRadius(width * 0.045f, width * 0.045f),
        style = Stroke(width = width * 0.0025f),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.18f),
        start = Offset(width * 0.06f, height * 0.018f),
        end = Offset(width * 0.92f, height * 0.018f),
        strokeWidth = height * 0.012f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.Black.copy(alpha = 0.30f),
        start = Offset(width * 0.06f, height * 0.935f),
        end = Offset(width * 0.92f, height * 0.935f),
        strokeWidth = height * 0.014f,
        cap = StrokeCap.Round,
    )

    for ((x, y) in listOf(0.045f to 0.07f, 0.935f to 0.07f, 0.045f to 0.87f, 0.935f to 0.87f)) {
        val center = Offset(width * x, height * y)
        drawCircle(Color(0xFF1C1712), radius = width * 0.016f, center = center)
        drawCircle(
            Color.White.copy(alpha = 0.20f),
            radius = width * 0.016f,
            center = center,
            style = Stroke(width = width * 0.003f),
        )
        drawLine(
            Color(0xFF54463A),
            center - Offset(width * 0.008f, 0f),
            center + Offset(width * 0.008f, 0f),
            strokeWidth = width * 0.004f,
        )
    }

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(CassetteCream, CassetteCreamDark)),
        topLeft = Offset(width * 0.075f, height * 0.075f),
        size = Size(width * 0.83f, height * 0.545f),
        cornerRadius = CornerRadius(width * 0.02f, width * 0.02f),
    )
}

private fun DrawScope.drawCassetteDetails(
    progress: Float,
    rotationDegrees: Float,
    accent: Color,
) {
    val width = size.width
    val height = size.height

    drawRoundRect(
        color = CassetteLabelBorder,
        topLeft = Offset(width * 0.075f, height * 0.075f),
        size = Size(width * 0.83f, height * 0.545f),
        cornerRadius = CornerRadius(width * 0.02f, width * 0.02f),
        style = Stroke(width = width * 0.004f),
    )
    drawRoundRect(
        color = CassetteInk,
        topLeft = Offset(width * 0.17f, height * 0.10f),
        size = Size(width * 0.055f, height * 0.085f),
        cornerRadius = CornerRadius(width * 0.008f, width * 0.008f),
        style = Stroke(width = width * 0.0045f),
    )

    drawRect(
        color = accent,
        topLeft = Offset(width * 0.075f, height * 0.455f),
        size = Size(width * 0.83f, height * 0.105f),
    )
    for (index in 1..3) {
        val y = height * (0.455f + 0.105f * index / 4f)
        drawLine(
            Color.Black.copy(alpha = 0.10f),
            Offset(width * 0.075f, y),
            Offset(width * 0.905f, y),
            strokeWidth = height * 0.006f,
        )
    }
    drawRect(
        color = accent.copy(alpha = 0.55f),
        topLeft = Offset(width * 0.075f, height * 0.575f),
        size = Size(width * 0.83f, height * 0.022f),
    )

    val windowTopLeft = Offset(width * 0.285f, height * 0.155f)
    val windowSize = Size(width * 0.43f, height * 0.27f)
    val windowRadius = width * 0.02f
    drawRoundRect(
        color = CassetteWindow,
        topLeft = windowTopLeft,
        size = windowSize,
        cornerRadius = CornerRadius(windowRadius, windowRadius),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = windowTopLeft,
        size = windowSize,
        cornerRadius = CornerRadius(windowRadius, windowRadius),
        style = Stroke(width = width * 0.008f),
    )

    val windowPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = windowTopLeft.x,
                top = windowTopLeft.y,
                right = windowTopLeft.x + windowSize.width,
                bottom = windowTopLeft.y + windowSize.height,
                cornerRadius = CornerRadius(windowRadius, windowRadius),
            )
        )
    }
    val reelY = height * 0.29f
    val leftCenter = Offset(width * 0.385f, reelY)
    val rightCenter = Offset(width * 0.615f, reelY)
    val minimumSpool = width * 0.055f
    val maximumSpool = width * 0.115f
    val leftSpool = minimumSpool + (maximumSpool - minimumSpool) * (1f - progress)
    val rightSpool = minimumSpool + (maximumSpool - minimumSpool) * progress

    clipPath(windowPath) {
        drawLine(
            CassetteSpool,
            Offset(leftCenter.x, windowTopLeft.y + windowSize.height - height * 0.02f),
            Offset(rightCenter.x, windowTopLeft.y + windowSize.height - height * 0.02f),
            strokeWidth = height * 0.028f,
        )
        drawLine(
            Color.White.copy(alpha = 0.10f),
            Offset(leftCenter.x, windowTopLeft.y + windowSize.height - height * 0.026f),
            Offset(rightCenter.x, windowTopLeft.y + windowSize.height - height * 0.026f),
            strokeWidth = height * 0.006f,
        )

        for ((center, spool) in listOf(leftCenter to leftSpool, rightCenter to rightSpool)) {
            drawCircle(CassetteSpool, radius = spool, center = center)
            drawCircle(
                Color.White.copy(alpha = 0.05f),
                radius = spool * 0.85f,
                center = center,
                style = Stroke(width = 1.2f),
            )
            drawCircle(
                Color.White.copy(alpha = 0.05f),
                radius = spool * 0.65f,
                center = center,
                style = Stroke(width = 1.2f),
            )

            rotate(degrees = rotationDegrees, pivot = center) {
                drawCircle(
                    CassetteHub,
                    radius = width * 0.042f,
                    center = center,
                    style = Stroke(width = width * 0.013f),
                )
                for (index in 0 until 6) {
                    val angle = Math.toRadians(index * 60.0)
                    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    drawLine(
                        CassetteHub,
                        center + Offset(direction.x * width * 0.016f, direction.y * width * 0.016f),
                        center + Offset(direction.x * width * 0.040f, direction.y * width * 0.040f),
                        strokeWidth = width * 0.011f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            drawCircle(CassetteWindow, radius = width * 0.012f, center = center)
        }

        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.09f), Color.Transparent, Color.Transparent),
                start = windowTopLeft,
                end = Offset(
                    windowTopLeft.x + windowSize.width * 0.8f,
                    windowTopLeft.y + windowSize.height,
                ),
            ),
            topLeft = windowTopLeft,
            size = windowSize,
            cornerRadius = CornerRadius(windowRadius, windowRadius),
        )
    }

    val trapezoid = Path().apply {
        moveTo(width * 0.30f, height * 0.945f)
        lineTo(width * 0.35f, height * 0.755f)
        lineTo(width * 0.65f, height * 0.755f)
        lineTo(width * 0.70f, height * 0.945f)
    }
    drawPath(
        trapezoid,
        Color(0xFF6B5B49).copy(alpha = 0.65f),
        style = Stroke(width = width * 0.006f),
    )
    for (x in listOf(0.415f, 0.585f)) {
        val center = Offset(width * x, height * 0.85f)
        drawCircle(Color(0xFF17120D), radius = width * 0.016f, center = center)
        drawCircle(
            Color.White.copy(alpha = 0.18f),
            radius = width * 0.016f,
            center = center,
            style = Stroke(width = width * 0.003f),
        )
    }
    for (x in listOf(0.375f, 0.625f)) {
        drawCircle(
            Color(0xFF17120D),
            radius = width * 0.009f,
            center = Offset(width * x, height * 0.79f),
        )
    }

    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Transparent),
            start = Offset.Zero,
            end = Offset(width * 0.9f, height),
        ),
        topLeft = Offset(width * 0.005f, 0f),
        size = Size(width * 0.97f, height * 0.955f),
        cornerRadius = CornerRadius(width * 0.045f, width * 0.045f),
    )
}
