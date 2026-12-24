package com.darkxvenom.itune.ui.player.styles

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

private val VinylTrackGaps = floatArrayOf(0.665f, 0.745f, 0.83f, 0.905f)
private val VinylBlack = Color(0xFF09090A)
private val LabelFallback = Color(0xFF27303B)

private const val RecordDiameter = 1.406f
private const val RecordCenterX = 0.162f
private const val RecordCenterYByWidth = 0.703f
private const val RecordLabelArt = 0.526f

private const val PivotX = 0.895f
private const val PivotY = 0.125f
private const val ArmLength = 0.876f
private const val ArmHeadBend = 27f
private const val ArmHeadLength = 0.145f
private const val ArmStylusAlong = 0.115f
private const val BaseCenterX = 0.885f
private const val BaseHalfWidth = 0.1f
private const val BaseTop = 0.02f
private const val BaseBottom = 0.4f
private const val ArcRadius = 1.03f
private const val PeekMs = 3_000L
private const val LabelGapDegrees = 3.5f
private const val SpinDegreesPerSecond = 26f

private val Aluminium = arrayOf(
    0.00f to Color(0xFF55585C), 0.10f to Color(0xFF6F7277), 0.30f to Color(0xFF8B8E93),
    0.52f to Color(0xFFA3A6AA), 0.66f to Color(0xFFBDC0C3), 0.76f to Color(0xFFD6D8DB),
    0.84f to Color(0xFFC3C5C8), 0.93f to Color(0xFF919498), 1.00f to Color(0xFF606368),
)
private val Anodised = arrayOf(
    0.00f to Color(0xFF09090A), 0.40f to Color(0xFF161618), 0.68f to Color(0xFF26272A),
    0.80f to Color(0xFF3A3B3F), 0.90f to Color(0xFF242528), 1.00f to Color(0xFF0F0F11),
)
private val FingerLift = arrayOf(
    0.00f to Color(0xFF3C3E42), 0.55f to Color(0xFF7A7D82), 0.75f to Color(0xFFA9ACB0), 1.00f to Color(0xFF55585C),
)

private class ArmFinish(val faceLit: Color, val faceShade: Color, val side: Color)
private val MatteFinish = ArmFinish(Color(0xFF2B2C2F), Color(0xFF18191B), Color(0xFF0C0C0E))
private val CapFinish = ArmFinish(Color(0xFF303135), Color(0xFF1B1C1E), Color(0xFF0D0D0F))
private val ShellFinish = ArmFinish(Color(0xFF34353A), Color(0xFF1F2023), Color(0xFF111113))

private fun vinylHash(i: Int): Float {
    val s = sin(i * 12.9898f + 78.233f) * 43758.547f
    return s - floor(s)
}

private fun sheenBrush(center: Offset, peak: Float, power: Double, floorVal: Float = 0f): Brush {
    val steps = 180
    val stops = Array(steps + 1) { i ->
        val f = i / steps.toFloat()
        val c = abs(cos(f * 2.0 * Math.PI)).pow(power).toFloat()
        f to Color.White.copy(alpha = floorVal + (peak - floorVal) * c)
    }
    return Brush.sweepGradient(*stops, center = center)
}

private fun grooveBands(center: Offset, radius: Float, from: Float, to: Float, bandPx: Float): Brush {
    val n = ((to - from) * radius / bandPx).toInt().coerceIn(12, 200)
    val stops = ArrayList<Pair<Float, Color>>(n + 3)
    stops += 0f to Color.Transparent
    for (i in 0..n) {
        val fine = vinylHash(i)
        val slow = 0.5f + 0.5f * sin(i * 0.23f + 1.7f * sin(i * 0.043f))
        val dark = (0.04f + 0.18f * fine * fine + 0.14f * slow).coerceAtMost(0.4f)
        stops += (from + (to - from) * i / n) to Color.Black.copy(alpha = dark)
    }
    stops += 1f to Color.Transparent
    return Brush.radialGradient(*stops.toTypedArray(), center = center, radius = radius)
}

private fun fineGrooves(center: Offset, periodPx: Float): Brush = Brush.radialGradient(
    0f to Color.Black.copy(alpha = 0f),
    0.5f to Color.Black.copy(alpha = 0.14f),
    1f to Color.Black.copy(alpha = 0f),
    center = center,
    radius = periodPx,
    tileMode = TileMode.Repeated,
)

private fun DrawScope.drawVinylSurface(center: Offset, radius: Float, labelFraction: Float) {
    val runOut = (labelFraction + 0.055f).coerceAtMost(0.93f)
    val rimIn = 0.972f
    drawCircle(VinylBlack, radius, center)

    val bandRadius = (runOut + rimIn) / 2f * radius
    val band = Stroke(width = (rimIn - runOut) * radius)
    drawCircle(sheenBrush(center, peak = 0.2f, power = 5.0, floorVal = 0.012f), bandRadius, center, style = band)
    drawCircle(grooveBands(center, radius, runOut, rimIn, bandPx = 2.4.dp.toPx()), bandRadius, center, style = band)
    drawCircle(fineGrooves(center, max(3f, 1.2.dp.toPx())), bandRadius, center, style = band)

    val gap = max(1.5f, radius * 0.0045f)
    for (g in VinylTrackGaps) {
        if (g < runOut + 0.02f || g > rimIn - 0.01f) continue
        drawCircle(Color.Black.copy(alpha = 0.42f), g * radius, center, style = Stroke(gap))
        drawCircle(sheenBrush(center, peak = 0.16f, power = 140.0), g * radius, center, style = Stroke(gap * 0.55f))
    }
    drawCircle(
        sheenBrush(center, peak = 0.06f, power = 90.0),
        (labelFraction + runOut) / 2f * radius,
        center,
        style = Stroke((runOut - labelFraction) * radius),
    )
    drawCircle(Color.Black.copy(alpha = 0.45f), runOut * radius, center, style = Stroke(max(1f, radius * 0.003f)))
    drawCircle(
        sheenBrush(center, peak = 0.07f, power = 5.0),
        (rimIn + 1f) / 2f * radius,
        center,
        style = Stroke((1f - rimIn) * radius),
    )
    drawCircle(
        sheenBrush(center, peak = 0.32f, power = 12.0, floorVal = 0.04f),
        radius * 0.991f,
        center,
        style = Stroke(max(1f, radius * 0.0035f)),
    )
    drawCircle(Color.Black.copy(alpha = 0.5f), radius - 0.75f, center, style = Stroke(1.5f))
}

private fun rad(degrees: Float): Float = Math.toRadians(degrees.toDouble()).toFloat()
private fun deg(radians: Float): Float = Math.toDegrees(radians.toDouble()).toFloat()

private val RecordRadius = RecordDiameter / 2f
private val StylusReach = hypot(ArmLength + ArmStylusAlong * cos(rad(ArmHeadBend)), ArmStylusAlong * sin(rad(ArmHeadBend)))
private val StylusDegrees = deg(atan2(ArmStylusAlong * sin(rad(ArmHeadBend)), ArmLength + ArmStylusAlong * cos(rad(ArmHeadBend))))

private fun tubeDegreesFor(fraction: Float): Float {
    val vx = RecordCenterX - PivotX
    val vy = RecordCenterYByWidth - PivotY
    val v = hypot(vx, vy)
    val r = fraction * RecordRadius
    val turn = acos(((StylusReach * StylusReach + v * v - r * r) / (2f * StylusReach * v)).coerceIn(-1f, 1f))
    return deg(atan2(vy, vx)) - deg(turn) - StylusDegrees
}

private val StartDegrees = tubeDegreesFor(0.94f)
private val EndDegrees = tubeDegreesFor(RecordLabelArt + 0.075f)

private fun angleFor(position: Long, duration: Long): Float {
    if (duration <= 0L) return StartDegrees
    val f = (position.toFloat() / duration).coerceIn(0f, 1f)
    return StartDegrees + (EndDegrees - StartDegrees) * f
}

private fun msFor(degrees: Float, duration: Long): Long {
    val f = ((degrees - StartDegrees) / (EndDegrees - StartDegrees)).coerceIn(0f, 1f)
    return (duration * f).toLong()
}

private fun unit(degrees: Float): Offset {
    val r = rad(degrees)
    return Offset(cos(r), sin(r))
}

private fun degreesOf(p: Offset, pivot: Offset): Float = deg(atan2(p.y - pivot.y, p.x - pivot.x))

private fun onArm(p: Offset, pivot: Offset, degrees: Float, w: Float, slop: Float): Boolean {
    val u = unit(degrees)
    val joint = pivot + u * (w * ArmLength)
    val head = joint + unit(degrees + ArmHeadBend) * (w * ArmHeadLength * 0.5f)
    if (hypot(p.x - head.x, p.y - head.y) < w * ArmHeadLength * 0.5f + slop * 0.5f) return true
    val rel = p - pivot
    val along = rel.x * u.x + rel.y * u.y
    if (along < w * 0.12f || along > w * ArmLength) return false
    return abs(rel.y * u.x - rel.x * u.y) < slop
}

private fun DrawScope.drawArmBase(u: Float) {
    val left = (BaseCenterX - BaseHalfWidth) * u
    val top = BaseTop * u
    val width = BaseHalfWidth * 2f * u
    val height = (BaseBottom - BaseTop) * u
    val round = BaseHalfWidth * u
    for (i in 1..5) {
        val grow = u * 0.007f * i
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.075f),
            topLeft = Offset(left - grow + u * 0.008f, top - grow + u * 0.018f),
            size = Size(width + grow * 2f, height + grow * 2f),
            cornerRadius = CornerRadius(round + grow),
        )
    }
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFF1A1B1E), Color(0xFF0F1012), Color(0xFF0A0B0C)),
            start = Offset(left, top),
            end = Offset(left + width, top + height),
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(round),
    )
    val hair = max(1f, u * 0.0016f)
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.025f), Color.Transparent),
            start = Offset(left, top),
            end = Offset(left + width, top + height * 0.6f),
        ),
        topLeft = Offset(left + hair / 2f, top + hair / 2f),
        size = Size(width - hair, height - hair),
        cornerRadius = CornerRadius(round),
        style = Stroke(hair),
    )
}

private fun DrawScope.cylinder(
    from: Float,
    to: Float,
    half: Float,
    stops: Array<Pair<Float, Color>>,
    silhouette: Boolean,
    round: Float = 0f,
) {
    drawRoundRect(
        brush = if (silhouette) SolidColor(Color.Black) else Brush.verticalGradient(*stops, startY = -half, endY = half),
        topLeft = Offset(from, -half),
        size = Size(to - from, half * 2f),
        cornerRadius = CornerRadius(round),
    )
}

private fun DrawScope.armBox(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    corner: Float,
    depth: Float,
    finish: ArmFinish,
    silhouette: Boolean,
    hair: Float,
) {
    val radius = CornerRadius(corner)
    if (silhouette) {
        drawRoundRect(Color.Black, Offset(left, top), Size(right - left, bottom - top), radius)
        return
    }
    drawRoundRect(finish.side, Offset(left, top), Size(right - left, bottom - top), radius)
    val faceTopLeft = Offset(left, top + depth)
    val faceSize = Size(right - left - depth, bottom - top - depth)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(finish.faceLit, finish.faceShade), start = Offset(left, bottom), end = Offset(right, top)),
        topLeft = faceTopLeft,
        size = faceSize,
        cornerRadius = radius,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.03f), Color.Transparent),
            start = Offset(left, bottom),
            end = Offset(right - depth, top + depth),
        ),
        topLeft = faceTopLeft + Offset(hair / 2f, hair / 2f),
        size = Size(faceSize.width - hair, faceSize.height - hair),
        cornerRadius = radius,
        style = Stroke(hair),
    )
}

private fun DrawScope.drawTonearm(pivot: Offset, degrees: Float, u: Float, silhouette: Boolean) {
    val hair = max(1f, u * 0.0014f)
    withTransform({
        translate(pivot.x, pivot.y)
        rotate(degrees, Offset.Zero)
    }) {
        val tubeHalf = 0.0145f * u
        val tubeFrom = 0.09f * u
        val tubeTo = (ArmLength - 0.05f) * u
        cylinder(tubeFrom, tubeTo, tubeHalf, Aluminium, silhouette)
        if (!silhouette) {
            val ao = 0.022f * u
            drawRect(
                brush = Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent, startX = 0.1f * u, endX = 0.1f * u + ao),
                topLeft = Offset(0.1f * u, -tubeHalf),
                size = Size(ao, tubeHalf * 2f),
            )
            drawRect(
                brush = Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f), startX = tubeTo - ao, endX = tubeTo),
                topLeft = Offset(tubeTo - ao, -tubeHalf),
                size = Size(ao, tubeHalf * 2f),
            )
        }

        cylinder((ArmLength - 0.055f) * u, (ArmLength + 0.004f) * u, 0.0175f * u, Anodised, silhouette, round = 0.003f * u)
        cylinder(0.034f * u, 0.1f * u, 0.0188f * u, Anodised, silhouette, round = 0.003f * u)
        if (!silhouette) {
            for (x in floatArrayOf((ArmLength - 0.055f) * u, 0.1f * u)) {
                drawLine(Color.White.copy(alpha = 0.16f), Offset(x, -0.016f * u), Offset(x, 0.017f * u), strokeWidth = hair)
            }
        }

        armBox(-0.052f * u, -0.058f * u, 0.042f * u, 0.088f * u, corner = 0.012f * u, depth = 0.011f * u, MatteFinish, silhouette, hair)
        if (!silhouette) {
            drawLine(Color.Black.copy(alpha = 0.55f), Offset(-0.006f * u, -0.046f * u), Offset(-0.006f * u, 0.086f * u), strokeWidth = hair * 1.4f)
            drawLine(Color.White.copy(alpha = 0.07f), Offset(-0.009f * u, -0.046f * u), Offset(-0.009f * u, 0.086f * u), strokeWidth = hair)
        }
        armBox(-0.1f * u, -0.026f * u, -0.04f * u, 0.058f * u, corner = 0.01f * u, depth = 0.008f * u, CapFinish, silhouette, hair)
        if (!silhouette) {
            for (k in 1..3) {
                val x = (-0.092f + k * 0.012f) * u
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(x, -0.016f * u), Offset(x, 0.054f * u), strokeWidth = hair)
            }
        }

        withTransform({
            translate(ArmLength * u, 0f)
            rotate(ArmHeadBend, Offset.Zero)
        }) {
            drawLine(
                brush = if (silhouette) SolidColor(Color.Black) else Brush.linearGradient(*FingerLift, start = Offset(0.106f * u, 0f), end = Offset(0.132f * u, 0f)),
                start = Offset(0.112f * u, -0.024f * u),
                end = Offset(0.127f * u, -0.067f * u),
                strokeWidth = 0.0105f * u,
                cap = StrokeCap.Round,
            )
            armBox(-0.014f * u, -0.032f * u, ArmHeadLength * u, 0.032f * u, corner = 0.009f * u, depth = 0.008f * u, ShellFinish, silhouette, hair)
            if (!silhouette) {
                drawLine(Color.Black.copy(alpha = 0.5f), Offset(0.014f * u, -0.022f * u), Offset(0.014f * u, 0.03f * u), strokeWidth = hair)
                drawLine(Color.Black.copy(alpha = 0.6f), Offset(0.126f * u, 0.008f * u), Offset(0.126f * u, 0.026f * u), strokeWidth = hair * 1.6f)
            }
        }
    }
}

private fun DrawScope.timeArcLabel(
    text: String,
    pivot: Offset,
    degrees: Float,
    radius: Float,
    alpha: Float,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val layout = measurer.measure(text, style.copy(color = style.color.copy(alpha = alpha)))
    val at = pivot + unit(degrees) * radius
    rotate(degrees - 90f, at) {
        drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
    }
}

private fun DrawScope.drawTimeArc(
    pivot: Offset,
    degrees: Float,
    w: Float,
    alpha: Float,
    grow: Float,
    positionMs: Long,
    durationMs: Long,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val radius = w * ArcRadius
    val stroke = 5.dp.toPx()
    val topLeft = pivot - Offset(radius, radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    val start = StartDegrees + StylusDegrees
    val reach = (EndDegrees - StartDegrees) * grow.coerceIn(0f, 1f)
    drawArc(
        color = Color.White.copy(alpha = 0.32f * alpha),
        startAngle = start,
        sweepAngle = reach.coerceAtLeast(0.01f),
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    drawArc(
        color = Color.White.copy(alpha = alpha),
        startAngle = start,
        sweepAngle = (degrees - StartDegrees).coerceIn(0.01f, reach.coerceAtLeast(0.01f)),
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    if (durationMs <= 0L) return
    val shown = if (positionMs >= 0L) positionMs else msFor(degrees, durationMs)
    timeArcLabel(makeStyleTimeString(shown), pivot, start - LabelGapDegrees, radius, alpha, measurer, labelStyle)
    val endAlpha = alpha * ((grow - 0.7f) / 0.3f).coerceIn(0f, 1f)
    if (endAlpha > 0.001f) {
        timeArcLabel(makeStyleTimeString(durationMs), pivot, EndDegrees + StylusDegrees + LabelGapDegrees, radius, endAlpha, measurer, labelStyle)
    }
}

private fun GraphicsLayerScope.turnAboutPivot(degrees: Float) {
    transformOrigin = TransformOrigin(PivotX, if (size.height > 0f) PivotY * size.width / size.height else 0f)
    rotationZ = degrees - StartDegrees
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31ArmShadowHelper {
    fun blur(radiusPx: Float): RenderEffect =
        PlatformRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
}

@Composable
private fun TurntableArm(
    active: Boolean,
    interactive: Boolean,
    position: LivePosition,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val angle = remember { Animatable(StartDegrees) }
    val held = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    val scrubMs = remember { mutableLongStateOf(-1L) }
    val peek = remember { Animatable(0f) }
    val peekGrow = remember { Animatable(0f) }
    val playing = MusicPlayerState.isPlaying
    val trackId = MusicPlayerState.currentTrack?.id

    LaunchedEffect(active, playing, trackId) {
        if (!active || !playing) return@LaunchedEffect
        if (peek.value < 0.05f) peekGrow.snapTo(0f)
        launch { peek.animateTo(1f, tween(240)) }
        peekGrow.animateTo(1f, tween(760, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        delay(PeekMs - 760L)
        peek.animateTo(0f, tween(420))
    }

    val livePos = position.positionMs()
    LaunchedEffect(active, livePos, durationMs, dragging) {
        if (!active || dragging) return@LaunchedEffect
        val target = angleFor(livePos, durationMs)
        if (abs(target - angle.value) > 1.5f) {
            angle.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 120f))
        } else if (!angle.isRunning) {
            angle.snapTo(target)
        }
    }

    val measurer = rememberTextMeasurer(cacheSize = 16)
    val labelStyle = remember {
        TextStyle(fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = Color.White)
    }
    val density = LocalDensity.current
    val shadowBlur = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Api31ArmShadowHelper.blur(with(density) { 5.dp.toPx() })
        } else {
            null
        }
    }
    val currentDuration by rememberUpdatedState(durationMs)

    Box(
        modifier = modifier.then(
            if (!interactive) Modifier else Modifier.pointerInput(Unit) {
                val grabPx = 26.dp.toPx()
                awaitEachGesture {
                    val w = size.width.toFloat()
                    val pivot = Offset(w * PivotX, w * PivotY)
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!onArm(down.position, pivot, angle.value, w, grabPx)) return@awaitEachGesture
                    val dur = currentDuration.takeIf { it > 1L } ?: return@awaitEachGesture
                    down.consume()
                    dragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch { angle.stop() }
                    scope.launch { held.animateTo(1f, tween(180)) }
                    val grabbed = angle.value - degreesOf(down.position, pivot)
                    var lastTick = -1L
                    scrubMs.longValue = msFor(angle.value, dur)

                    drag(down.id) { change ->
                        change.consume()
                        val next = (degreesOf(change.position, pivot) + grabbed).coerceIn(StartDegrees, EndDegrees)
                        scope.launch { angle.snapTo(next) }
                        val ms = msFor(next, dur)
                        scrubMs.longValue = ms
                        val tick = ms / 10_000L
                        if (tick != lastTick) {
                            if (lastTick >= 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastTick = tick
                        }
                    }

                    MusicPlayerState.seekTo(scrubMs.longValue.coerceIn(0L, dur))
                    dragging = false
                    scope.launch {
                        delay(450)
                        held.animateTo(0f, tween(320))
                        if (!dragging) scrubMs.longValue = -1L
                    }
                }
            },
        ),
    ) {
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    turnAboutPivot(angle.value)
                    val lift = held.value
                    val shift = size.width * (0.012f + 0.024f * lift)
                    translationX = shift * 0.55f
                    translationY = shift * 1.1f
                    alpha = (if (shadowBlur != null) 0.8f else 0.42f) - 0.2f * lift
                    renderEffect = shadowBlur
                }
                .drawBehind { drawTonearm(Offset(size.width * PivotX, size.width * PivotY), StartDegrees, size.width, silhouette = true) },
        )

        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    turnAboutPivot(angle.value)
                    val s = 1f + 0.012f * held.value
                    scaleX = s
                    scaleY = s
                }
                .drawBehind { drawTonearm(Offset(size.width * PivotX, size.width * PivotY), StartDegrees, size.width, silhouette = false) },
        )

        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val lift = maxOf(held.value, peek.value)
                    if (lift > 0.001f) {
                        drawTimeArc(
                            pivot = Offset(size.width * PivotX, size.width * PivotY),
                            degrees = angle.value,
                            w = size.width,
                            alpha = lift,
                            grow = if (held.value >= peek.value) 1f else peekGrow.value,
                            positionMs = scrubMs.longValue,
                            durationMs = currentDuration,
                            measurer = measurer,
                            labelStyle = labelStyle,
                        )
                    }
                },
        )
    }
}

@Composable
fun TurntablePlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val title = track?.title?.ifBlank { "No Track Playing" } ?: "Not Playing"
    val artist = track?.artists?.ifBlank { track.album.orEmpty() }.orEmpty()
    val playing = MusicPlayerState.isPlaying
    val liked = track != null && MusicPlayerState.isFavorite(track.id)

    val tones = rememberStyleTones(artworkUrl, dynamicColoring = true)
    val livePos = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val durationMs = rememberDurationMs()
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }

    val spinAngle = remember { mutableFloatStateOf(0f) }
    val lastNanos = remember { mutableLongStateOf(0L) }
    val shouldSpin = !previewMode && playing
    LaunchedEffect(shouldSpin) {
        if (!shouldSpin) {
            lastNanos.longValue = 0L
            return@LaunchedEffect
        }
        while (isActive) {
            withInfiniteAnimationFrameNanos { now ->
                val prev = lastNanos.longValue
                lastNanos.longValue = now
                if (prev != 0L) {
                    val dt = (now - prev) / 1_000_000_000f
                    spinAngle.floatValue = (spinAngle.floatValue + SpinDegreesPerSecond * dt).mod(360f)
                }
            }
        }
    }

    val saturation by animateFloatAsState(
        targetValue = if (playing || previewMode) 1f else 0.45f,
        animationSpec = tween(420),
        label = "discSaturation",
    )

    var dragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragX * 0.25f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
        label = "turntableSwipe",
    )

    StyleStage(
        tones = tones,
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0A0C))
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(tones.played.copy(alpha = 0.26f), Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.42f),
                                radius = size.maxDimension * 0.85f,
                            ),
                        )
                    },
            )
        },
        modifier = modifier.styleSongGestures(
            enabled = !previewMode,
            interactive = { !menuOpen && !previewMode },
            onDragOffset = { dragX = it },
        ),
    ) { landscape ->
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 500.dp || landscape
            val stageWidthDp = if (isWide) minOf(maxWidth.value * 0.56f, maxHeight.value * 0.68f) else minOf(maxWidth.value, maxHeight.value * 0.72f)
            val stageLeftDp = if (isWide) (maxWidth.value * 0.5f) - (0.162f * stageWidthDp) else (maxWidth.value - stageWidthDp) / 2f
            val stageTopDp = if (isWide) maxOf(statusTop.value + 16f, 24f) else maxOf(statusTop.value + 8f, 16f)

            Box(
                modifier = Modifier
                    .offset(x = stageLeftDp.dp)
                    .padding(top = stageTopDp.dp)
                    .width(stageWidthDp.dp)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = animatedDragX },
            ) {
                Spacer(Modifier.fillMaxSize().drawBehind { drawArmBase(size.width) })

                val discSide = stageWidthDp * RecordDiameter
                val discLeftPx = with(density) { (stageWidthDp * RecordCenterX - discSide / 2f).dp.toPx() }
                val discTopPx = with(density) { (stageWidthDp * RecordCenterYByWidth - discSide / 2f).dp.toPx() }
                val platterModifier = Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(discSide.dp)
                    .offset { IntOffset(discLeftPx.toInt(), discTopPx.toInt()) }

                Canvas(modifier = platterModifier) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.86f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Transparent,
                            center = center + Offset(0f, r * 0.035f),
                            radius = r * 1.09f,
                        ),
                        radius = r * 1.09f,
                        center = center + Offset(0f, r * 0.035f),
                    )
                }

                Canvas(
                    modifier = platterModifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                ) {
                    drawVinylSurface(Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f, RecordLabelArt)
                }

                val labelSide = (discSide * RecordLabelArt).dp
                val desatMatrix = remember(saturation) { ColorMatrix().apply { setToSaturation(saturation) } }
                Box(
                    modifier = platterModifier.graphicsLayer { rotationZ = spinAngle.floatValue },
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(labelSide)
                            .clip(CircleShape)
                            .background(LabelFallback),
                    ) {
                        if (artworkUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(artworkUrl)
                                    .allowHardware(true)
                                    .crossfade(300)
                                    .size(900, 900)
                                    .precision(Precision.INEXACT)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { colorFilter = ColorFilter.colorMatrix(desatMatrix) },
                            )
                        }
                    }
                }

                Canvas(modifier = platterModifier) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val labelR = r * RecordLabelArt
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.10f),
                            1f to Color.Transparent,
                            center = center + Offset(-labelR * 0.35f, -labelR * 0.45f),
                            radius = labelR * 1.1f,
                        ),
                        radius = labelR,
                        center = center,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.82f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.45f),
                            center = center,
                            radius = labelR,
                        ),
                        radius = labelR,
                        center = center,
                    )
                }

                TurntableArm(
                    active = !previewMode,
                    interactive = !previewMode && !menuOpen,
                    position = livePos,
                    durationMs = durationMs,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Bottom Controls: Right-aligned Pill Stack + Chevron + Title
            val controlsModifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 22.dp)

            val chevronButton: @Composable () -> Unit = {
                val turn by animateFloatAsState(if (menuOpen) 180f else 0f, spring(dampingRatio = 0.55f, stiffness = 380f), label = "ttChevron")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(43.dp)
                        .graphicsLayer { alpha = if (menuOpen) 0f else 1f }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(enabled = !previewMode) { menuOpen = !menuOpen },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = "Menu",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationZ = turn },
                    )
                }
            }

            val titleBlock: @Composable (Modifier) -> Unit = { wMod ->
                Column(modifier = wMod) {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                            letterSpacing = (-0.035).em,
                            color = Color.White,
                        ),
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    if (artist.isNotBlank()) {
                        Text(
                            text = artist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                lineHeight = 20.sp,
                                letterSpacing = (-0.02).em,
                                color = Color.White.copy(alpha = 0.55f),
                            ),
                        )
                    }
                }
            }

            if (isWide) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = controlsModifier,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        chevronButton()
                        Spacer(Modifier.width(14.dp))
                        titleBlock(Modifier.weight(1f))
                    }
                    Spacer(Modifier.width(14.dp))
                    TurntablePillButtons(
                        liked = liked,
                        playing = playing,
                        horizontal = true,
                        onToggleLike = { track?.let { MusicPlayerState.toggleFavorite(it) } },
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    modifier = controlsModifier,
                ) {
                    TurntablePillButtons(
                        liked = liked,
                        playing = playing,
                        horizontal = false,
                        modifier = Modifier.align(Alignment.End),
                        onToggleLike = { track?.let { MusicPlayerState.toggleFavorite(it) } },
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        chevronButton()
                        Spacer(Modifier.width(14.dp))
                        titleBlock(Modifier.weight(1f))
                    }
                }
            }

            if (!previewMode) {
                Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    StyleMenu(
                        open = menuOpen,
                        onOpenChange = { menuOpen = it },
                        tones = tones,
                        actions = actions,
                        atBottom = true,
                        atStart = true,
                        end = 28.dp,
                        edge = 22.dp,
                        buttonSize = 43.dp,
                        showButton = false,
                        pill = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun TurntablePillButtons(
    liked: Boolean,
    playing: Boolean,
    horizontal: Boolean,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        TurntablePill {
            PressScaleIconButton(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (liked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.88f),
                onClick = onToggleLike,
                iconSize = 20.dp,
            )
        }
        TurntablePill {
            PressScaleIconButton(
                icon = Icons.Rounded.SkipPrevious,
                tint = Color.White,
                onClick = { MusicPlayerState.skipPrevious() },
                iconSize = 24.dp,
            )
        }
        TurntablePill {
            PressScaleIconButton(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                tint = Color.White,
                onClick = { MusicPlayerState.togglePlayPause() },
                iconSize = 26.dp,
            )
        }
        TurntablePill {
            PressScaleIconButton(
                icon = Icons.Rounded.SkipNext,
                tint = Color.White,
                onClick = { MusicPlayerState.skipNext() },
                iconSize = 24.dp,
            )
        }
    }
    if (horizontal) {
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), modifier = modifier) { content() }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp), modifier = modifier) { content() }
    }
}

@Composable
private fun TurntablePill(content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 59.dp, height = 42.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        content()
    }
}
