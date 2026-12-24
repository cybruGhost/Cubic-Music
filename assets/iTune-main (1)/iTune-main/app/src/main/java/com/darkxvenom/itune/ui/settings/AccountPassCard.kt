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

package com.darkxvenom.itune.ui.settings

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.auth.YouTubeAccountUiState
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.components.AppleMemojiAvatar
import com.darkxvenom.itune.ui.theme.AppleMusicRed
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// ───────────────────────────── Motion (compass / orientation) ─────────────────────────────

/**
 * Smoothed phone-orientation values for the account card. Everything here is a snapshot state that
 * is read ONLY inside graphicsLayer / draw lambdas (except [headingDeg], read by a tiny Text), so
 * sensor ticks invalidate the draw phase and never recompose the card or the scrolling screen.
 */
@Stable
internal class CardMotionState {
    /** Pitch delta against the held pose, -1..1. Drives rotationX. */
    var tiltX by mutableFloatStateOf(0f)

    /** Roll delta against the held pose, -1..1. Drives rotationY. */
    var tiltY by mutableFloatStateOf(0f)

    /** Heading delta against the held pose, -1..1. Nudges the specular sheen. */
    var heading by mutableFloatStateOf(0f)

    /** Absolute compass azimuth in radians (0 = north). */
    var azimuthRad by mutableFloatStateOf(0f)

    /** Whole-degree compass heading, 0..359, updated in 2 degree steps. */
    var headingDeg by mutableIntStateOf(0)
}

// Flip these if the tilt feels inverted on a given device.
private const val TILT_SIGN_X = -1f
private const val TILT_SIGN_Y = 1f
private const val TWO_PI_F = (2.0 * PI).toFloat()
private const val PI_F = PI.toFloat()

private fun wrapPi(angle: Float): Float {
    var x = angle
    while (x > PI_F) x -= TWO_PI_F
    while (x < -PI_F) x += TWO_PI_F
    return x
}

private class CardSensorListener(private val motion: CardMotionState) : SensorEventListener {
    private val rot = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    private var ready = false
    private var basePitch = 0f
    private var baseRoll = 0f
    private var baseAzimuth = 0f
    private var smoothX = 0f
    private var smoothY = 0f
    private var smoothHeading = 0f
    private var sinAz = 0f
    private var cosAz = 1f

    fun reset() {
        ready = false
        hasGravity = false
        hasGeomagnetic = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rot, event.values)
                consume()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lowPass(gravity, event.values, hasGravity, 0.2f)
                hasGravity = true
                if (hasGeomagnetic && SensorManager.getRotationMatrix(rot, null, gravity, geomagnetic)) consume()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                lowPass(geomagnetic, event.values, hasGeomagnetic, 0.25f)
                hasGeomagnetic = true
                if (hasGravity && SensorManager.getRotationMatrix(rot, null, gravity, geomagnetic)) consume()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun lowPass(target: FloatArray, values: FloatArray, seeded: Boolean, alpha: Float) {
        if (!seeded) {
            target[0] = values[0]; target[1] = values[1]; target[2] = values[2]
        } else {
            target[0] += (values[0] - target[0]) * alpha
            target[1] += (values[1] - target[1]) * alpha
            target[2] += (values[2] - target[2]) * alpha
        }
    }

    private fun consume() {
        // Gravity direction in device coordinates: no gimbal lock when the phone is held upright.
        val pitch = atan2(rot[7], rot[8])
        val roll = asin(rot[6].coerceIn(-1f, 1f))

        // Compass heading. Upright phones need the camera-axis remap, flat phones do not.
        val source = if (abs(rot[8]) < 0.7f &&
            SensorManager.remapCoordinateSystem(rot, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
        ) remapped else rot
        SensorManager.getOrientation(source, orientation)
        val azimuth = orientation[0]

        if (!ready) {
            ready = true
            basePitch = pitch
            baseRoll = roll
            baseAzimuth = azimuth
            sinAz = sin(azimuth)
            cosAz = cos(azimuth)
        }
        // Slowly follow the pose the phone is actually held in so the card settles flat.
        basePitch += (pitch - basePitch) * 0.004f
        baseRoll += (roll - baseRoll) * 0.004f
        baseAzimuth += wrapPi(azimuth - baseAzimuth) * 0.004f

        val dPitch = (pitch - basePitch).coerceIn(-0.6f, 0.6f) / 0.6f
        val dRoll = (roll - baseRoll).coerceIn(-0.6f, 0.6f) / 0.6f
        val dHeading = wrapPi(azimuth - baseAzimuth).coerceIn(-0.8f, 0.8f) / 0.8f

        smoothX += (dPitch - smoothX) * 0.14f
        smoothY += (dRoll - smoothY) * 0.14f
        smoothHeading += (dHeading - smoothHeading) * 0.10f
        sinAz += (sin(azimuth) - sinAz) * 0.12f
        cosAz += (cos(azimuth) - cosAz) * 0.12f

        if (abs(smoothX - motion.tiltX) > 0.002f) motion.tiltX = smoothX
        if (abs(smoothY - motion.tiltY) > 0.002f) motion.tiltY = smoothY
        if (abs(smoothHeading - motion.heading) > 0.002f) motion.heading = smoothHeading

        val az = atan2(sinAz, cosAz)
        if (abs(wrapPi(az - motion.azimuthRad)) > 0.004f) motion.azimuthRad = az
        val deg = (((Math.toDegrees(az.toDouble()) + 360.0) % 360.0) / 2.0).roundToInt() * 2 % 360
        if (deg != motion.headingDeg) motion.headingDeg = deg
    }
}

/** Registers the orientation sensors only while the screen is RESUMED. No sensor = graceful no-op. */
@Composable
internal fun rememberCardMotion(): CardMotionState {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val motion = remember { CardMotionState() }
    DisposableEffect(context, owner) {
        val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = if (rotation == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
        val magnet = if (rotation == null) sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) else null
        val usable = sm != null && (rotation != null || (accel != null && magnet != null))
        if (!usable || sm == null) {
            onDispose { }
        } else {
            val listener = CardSensorListener(motion)
            var registered = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> if (!registered) {
                        registered = true
                        listener.reset()
                        if (rotation != null) {
                            sm.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_GAME)
                        } else {
                            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
                            sm.registerListener(listener, magnet, SensorManager.SENSOR_DELAY_GAME)
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> if (registered) {
                        registered = false
                        sm.unregisterListener(listener)
                    }
                    else -> Unit
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose {
                owner.lifecycle.removeObserver(observer)
                if (registered) {
                    registered = false
                    sm.unregisterListener(listener)
                }
            }
        }
    }
    return motion
}

// ───────────────────────────── Card ─────────────────────────────

private val CardShape = RoundedCornerShape(28.dp)
private val FlipSpring = spring<Float>(dampingRatio = 0.74f, stiffness = 170f)
private val PressSpring = spring<Float>(dampingRatio = 0.7f, stiffness = 520f)

private fun isBackFace(angle: Float): Boolean {
    val n = ((angle % 360f) + 360f) % 360f
    return n > 90f && n < 270f
}

private fun cardinal(deg: Int): String = when (((deg % 360) + 360) % 360) {
    in 23..67 -> "NE"
    in 68..112 -> "E"
    in 113..157 -> "SE"
    in 158..202 -> "S"
    in 203..247 -> "SW"
    in 248..292 -> "W"
    in 293..337 -> "NW"
    else -> "N"
}

/**
 * Apple Wallet style account pass: layered graphite glass, specular sheen and rim light that follow
 * the phone's tilt/compass, parallax avatar, and a smooth tap / swipe flip to a details face.
 * Vertical drags are never consumed, so the surrounding screen keeps scrolling.
 */
@Composable
internal fun AppleAccountPassCard(
    displayName: String,
    avatarId: Int,
    ytAccount: YouTubeAccountUiState,
    likedCount: Int,
    playlistsCount: Int,
    cachedCount: Int,
    eqActive: Boolean,
    spotifyConnected: Boolean,
    onOpenAvatar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val motion = rememberCardMotion()
    val cameraDensity = LocalDensity.current.density

    val flip = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    var flipTarget by remember { mutableFloatStateOf(0f) }
    var showBack by remember { mutableStateOf(false) }

    LaunchedEffect(flip) {
        snapshotFlow { isBackFace(flip.value) }
            .distinctUntilChanged()
            .collect { showBack = it }
    }

    val flipNext: () -> Unit = remember {
        {
            val target = flipTarget + 180f
            flipTarget = target
            scope.launch { flip.animateTo(target, FlipSpring) }
        }
    }

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .aspectRatio(1.586f)
                .graphicsLayer {
                    cameraDistance = 14f * cameraDensity
                    rotationY = flip.value + motion.tiltY * 11f * TILT_SIGN_Y
                    rotationX = motion.tiltX * 9f * TILT_SIGN_X
                    val s = press.value
                    scaleX = s
                    scaleY = s
                    shadowElevation = 22.dp.toPx()
                    shape = CardShape
                    ambientShadowColor = Color.Black
                    spotShadowColor = Color.Black
                }
                .semantics {
                    contentDescription = "Account card for $displayName"
                    onClick(label = "Flip card") {
                        flipNext()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            scope.launch { press.animateTo(0.972f, PressSpring) }
                            tryAwaitRelease()
                            scope.launch { press.animateTo(1f, PressSpring) }
                        },
                        onTap = {
                            haptics.play(Haptic.Tap)
                            flipNext()
                        },
                    )
                }
                .pointerInput(Unit) {
                    var lastDx = 0f
                    val settle = {
                        val raw = flip.value / 180f
                        val snapped = when {
                            lastDx > 2f -> ceil(raw - 0.15f)
                            lastDx < -2f -> floor(raw + 0.15f)
                            else -> raw.roundToInt().toFloat()
                        } * 180f
                        flipTarget = snapped
                        lastDx = 0f
                        scope.launch { flip.animateTo(snapped, FlipSpring) }
                        Unit
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { scope.launch { flip.stop() } },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            lastDx = dragAmount
                            val width = size.width.coerceAtLeast(1)
                            scope.launch { flip.snapTo(flip.value + dragAmount / width * 200f) }
                        },
                        onDragEnd = { settle() },
                        onDragCancel = { settle() },
                    )
                }
                .clip(CardShape)
                .drawBehind { drawCardBase(motion) }
                .drawWithContent {
                    drawContent()
                    drawCardSpecular(motion, isBackFace(flip.value))
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (isBackFace(flip.value)) 0f else 1f },
            ) {
                CardFront(
                    motion = motion,
                    displayName = displayName,
                    avatarId = avatarId,
                    ytAccount = ytAccount,
                    likedCount = likedCount,
                    playlistsCount = playlistsCount,
                    cachedCount = cachedCount,
                    interactive = !showBack,
                    onOpenAvatar = onOpenAvatar,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Pre-rotated so the face reads correctly once the card has flipped.
                        rotationY = 180f
                        alpha = if (isBackFace(flip.value)) 1f else 0f
                    },
            ) {
                CardBack(
                    motion = motion,
                    ytAccount = ytAccount,
                    spotifyConnected = spotifyConnected,
                    eqActive = eqActive,
                    interactive = showBack,
                    onOpenAvatar = onOpenAvatar,
                )
            }
        }
    }
}

private fun DrawScope.drawCardBase(m: CardMotionState) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF2E2E33), Color(0xFF18181C), Color(0xFF0A0A0C)),
            start = Offset.Zero,
            end = Offset(w, h),
        ),
    )
    val ox = m.tiltY * w * 0.10f
    val oy = m.tiltX * h * 0.10f
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(AppleMusicRed.copy(alpha = 0.30f), Color.Transparent),
            center = Offset(w * 0.12f + ox, oy),
            radius = w * 0.78f,
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF0A84FF).copy(alpha = 0.20f), Color.Transparent),
            center = Offset(w * 0.96f - ox, h * 1.05f - oy),
            radius = w * 0.72f,
        ),
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.09f), Color.Transparent),
            startY = 0f,
            endY = h * 0.5f,
        ),
    )
}

private fun DrawScope.drawCardSpecular(m: CardMotionState, back: Boolean) {
    val w = size.width
    val h = size.height
    var fx = (0.5f + m.tiltY * 0.45f + m.heading * 0.12f).coerceIn(0f, 1f)
    val fy = (0.35f - m.tiltX * 0.35f).coerceIn(0f, 1f)
    if (back) fx = 1f - fx

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.17f), Color.Transparent),
            center = Offset(w * fx, h * fy),
            radius = w * 0.66f,
        ),
    )
    val bandW = w * 0.38f
    val startX = fx * (w + bandW) - bandW
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent),
            start = Offset(startX, 0f),
            end = Offset(startX + bandW, h),
        ),
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.40f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.18f),
            ),
            start = Offset(w * fx - w * 0.5f, 0f),
            end = Offset(w * fx + w * 0.5f, h),
        ),
        cornerRadius = CornerRadius(28.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx()),
    )
}

// ───────────────────────────── Faces ─────────────────────────────

@Composable
private fun CardFront(
    motion: CardMotionState,
    displayName: String,
    avatarId: Int,
    ytAccount: YouTubeAccountUiState,
    likedCount: Int,
    playlistsCount: Int,
    cachedCount: Int,
    interactive: Boolean,
    onOpenAvatar: () -> Unit,
) {
    val font = LocalAppFontFamily.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_itune_waves),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = "iTune",
                    fontFamily = font,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.02.em,
                )
            }
            val synced = ytAccount.isSignedIn
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (synced) Color(0xFF30D158).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (synced) Color(0xFF30D158) else Color.White.copy(alpha = 0.55f)),
                )
                Text(
                    text = if (synced) "Synced" else "On this device",
                    fontFamily = font,
                    color = if (synced) Color(0xFF30D158) else Color.White.copy(alpha = 0.72f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        translationX = motion.tiltY * 6.dp.toPx()
                        translationY = motion.tiltX * 5.dp.toPx()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF3A3A40), Color(0xFF1C1C20))),
                        )
                        .border(1.4.dp, Color.White.copy(alpha = 0.26f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AppleMemojiAvatar(
                        size = 64.dp,
                        avatarId = avatarId,
                        onClick = if (interactive) onOpenAvatar else null,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C32))
                        .border(1.dp, Color.Black, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = "Change avatar",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = -motion.tiltY * 2.dp.toPx() },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = displayName,
                    fontFamily = font,
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when {
                    ytAccount.isSignedIn && ytAccount.accountHandle.isNotBlank() -> ytAccount.accountHandle
                    ytAccount.isSignedIn && ytAccount.accountEmail.isNotBlank() -> ytAccount.accountEmail
                    else -> "Tap the avatar to pick a Memoji"
                }
                Text(
                    text = subtitle,
                    fontFamily = font,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            PassStat(value = likedCount.toString(), label = "LIKED", modifier = Modifier.weight(1f))
            PassDivider()
            PassStat(value = playlistsCount.toString(), label = "PLAYLISTS", modifier = Modifier.weight(1f))
            PassDivider()
            PassStat(value = cachedCount.toString(), label = "CACHED", modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.38f),
                modifier = Modifier
                    .padding(start = 6.dp, bottom = 2.dp)
                    .size(15.dp),
            )
        }
    }
}

@Composable
private fun PassStat(value: String, label: String, modifier: Modifier = Modifier) {
    val font = LocalAppFontFamily.current
    Column(modifier = modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = value,
            fontFamily = font,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            fontFamily = font,
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.09.em,
            maxLines = 1,
        )
    }
}

@Composable
private fun PassDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(width = 0.6.dp, height = 28.dp)
            .background(Color.White.copy(alpha = 0.14f)),
    )
}

@Composable
private fun CardBack(
    motion: CardMotionState,
    ytAccount: YouTubeAccountUiState,
    spotifyConnected: Boolean,
    eqActive: Boolean,
    interactive: Boolean,
    onOpenAvatar: () -> Unit,
) {
    val font = LocalAppFontFamily.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ACCOUNT",
                fontFamily = font,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.14.em,
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val r = size.minDimension / 2f
                    drawCircle(Color.White.copy(alpha = 0.28f), radius = r, style = Stroke(width = 1.dp.toPx()))
                    // Needle always points to magnetic north; reads the sensor in the draw phase only.
                    rotate(degrees = -Math.toDegrees(motion.azimuthRad.toDouble()).toFloat()) {
                        drawLine(AppleMusicRed, center, Offset(center.x, center.y - r * 0.8f), 1.8.dp.toPx(), StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = 0.6f), center, Offset(center.x, center.y + r * 0.8f), 1.8.dp.toPx(), StrokeCap.Round)
                    }
                }
                HeadingText(motion)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            PassInfoRow(
                label = "Library",
                value = if (ytAccount.isSignedIn) "YouTube Music · Synced" else "This device",
            )
            PassInfoRow(label = "Spotify", value = if (spotifyConnected) "Connected" else "Not linked")
            PassInfoRow(label = "Audio Lab", value = if (eqActive) "Equalizer on" else "Ready", showDivider = false)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(enabled = interactive, onClick = onOpenAvatar),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Edit Memoji",
                fontFamily = font,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun HeadingText(motion: CardMotionState) {
    val deg = motion.headingDeg
    Text(
        text = "${cardinal(deg)} $deg°",
        color = Color.White.copy(alpha = 0.78f),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

@Composable
private fun PassInfoRow(label: String, value: String, showDivider: Boolean = true) {
    val font = LocalAppFontFamily.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontFamily = font,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = value,
                fontFamily = font,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.10f)),
            )
        }
    }
}
