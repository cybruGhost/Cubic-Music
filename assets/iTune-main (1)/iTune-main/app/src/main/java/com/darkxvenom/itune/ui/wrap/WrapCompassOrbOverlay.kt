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

package com.darkxvenom.itune.ui.wrap

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class WrapSensorReading(
    val azimuthRad: Float,
    val compassX: Float,
    val compassY: Float,
    val tiltX: Float,
    val tiltY: Float,
)

/**
 * Shared hardware sensor reader that prioritizes Gravity/Accelerometer + Magnetometer (Compass)
 * directly, with Geomagnetic/RotationVector fallback, so phones with compass + gravity always
 * update smoothly even without a hardware gyroscope.
 */
@Composable
internal fun rememberWrapSensorReading(): WrapSensorReading {
    val context = LocalContext.current
    var azimuthRad by remember { mutableFloatStateOf(0f) }
    var compassX by remember { mutableFloatStateOf(0f) }
    var compassY by remember { mutableFloatStateOf(-1f) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sm == null) {
            onDispose { }
        } else {
            val gravitySensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            val accelSensor = if (gravitySensor == null) sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
            val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            val geoRotSensor = if (magSensor == null) sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR) else null
            val rotSensor = if (magSensor == null && geoRotSensor == null) sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) else null

            val gravValues = FloatArray(3)
            val magValues = FloatArray(3)
            val rotMatrix = FloatArray(9)
            val inclination = FloatArray(9)
            val orientation = FloatArray(3)
            var hasGravity = false
            var hasMag = false

            fun pushValues(az: Float, tX: Float, tY: Float) {
                val smooth = 0.22f
                val cx = sin(az.toDouble()).toFloat()
                val cy = -cos(az.toDouble()).toFloat()
                compassX += (cx - compassX) * smooth
                compassY += (cy - compassY) * smooth
                azimuthRad = atan2(compassX.toDouble(), (-compassY).toDouble()).toFloat()
                tiltX += (tX - tiltX) * smooth
                tiltY += (tY - tiltY) * smooth
            }

            fun recomputeFromGravAndMag() {
                if (!hasGravity) return
                // Direct gravity tilt works immediately even if magnetometer hasn't emitted yet
                val gx = (gravValues[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                val gy = (gravValues[1] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                // Tilting left edge down -> positive gx -> move/tilt left (-gx); upright viewing baseline ~0.58g on Y
                val directTiltX = (-gx * 1.15f).coerceIn(-1f, 1f)
                val directTiltY = ((gy - 0.56f) * 1.25f).coerceIn(-1f, 1f)

                if (hasMag && SensorManager.getRotationMatrix(rotMatrix, inclination, gravValues, magValues)) {
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val az = orientation[0]
                    val pitch = orientation[1]
                    val roll = orientation[2]
                    val relRoll = (roll / 0.85f).coerceIn(-1f, 1f)
                    val relPitch = ((pitch + 0.62f) / 0.85f).coerceIn(-1f, 1f)
                    pushValues(
                        az = az,
                        tX = (relRoll * 0.65f + directTiltX * 0.35f).coerceIn(-1f, 1f),
                        tY = (-relPitch * 0.65f + directTiltY * 0.35f).coerceIn(-1f, 1f),
                    )
                } else {
                    pushValues(azimuthRad, directTiltX, directTiltY)
                }
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_GRAVITY -> {
                            System.arraycopy(event.values, 0, gravValues, 0, 3)
                            hasGravity = true
                            recomputeFromGravAndMag()
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            if (!hasGravity) {
                                System.arraycopy(event.values, 0, gravValues, 0, 3)
                                hasGravity = true
                            } else {
                                val lp = 0.25f
                                gravValues[0] += (event.values[0] - gravValues[0]) * lp
                                gravValues[1] += (event.values[1] - gravValues[1]) * lp
                                gravValues[2] += (event.values[2] - gravValues[2]) * lp
                            }
                            recomputeFromGravAndMag()
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            if (!hasMag) {
                                System.arraycopy(event.values, 0, magValues, 0, 3)
                                hasMag = true
                            } else {
                                val lp = 0.30f
                                magValues[0] += (event.values[0] - magValues[0]) * lp
                                magValues[1] += (event.values[1] - magValues[1]) * lp
                                magValues[2] += (event.values[2] - magValues[2]) * lp
                            }
                            recomputeFromGravAndMag()
                        }
                        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR,
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                            SensorManager.getOrientation(rotMatrix, orientation)
                            val relRoll = (orientation[2] / 0.85f).coerceIn(-1f, 1f)
                            val relPitch = ((orientation[1] + 0.62f) / 0.85f).coerceIn(-1f, 1f)
                            pushValues(orientation[0], relRoll, -relPitch)
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (gravitySensor != null) sm.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
            if (accelSensor != null) sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
            if (magSensor != null) sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
            if (geoRotSensor != null) sm.registerListener(listener, geoRotSensor, SensorManager.SENSOR_DELAY_GAME)
            if (rotSensor != null) sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_GAME)

            onDispose { sm.unregisterListener(listener) }
        }
    }

    return WrapSensorReading(
        azimuthRad = azimuthRad,
        compassX = compassX,
        compassY = compassY,
        tiltX = tiltX,
        tiltY = tiltY,
    )
}

/**
 * Interactive 3D Wrap Orb that drops from the top on app launch, travels across the display
 * steered by the device's compass & gravity sensors, and expands into Slide 1 of Wrap when tapped.
 */
@Composable
fun WrapCompassOrbOverlay(
    year: Int,
    hasMiniPlayer: Boolean,
    onTapOrb: (centerOffset: Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val sensor = rememberWrapSensorReading()

    val orbSizeDp = 88.dp
    val orbSizePx = with(density) { orbSizeDp.toPx() }
    val topMarginPx = with(density) { 86.dp.toPx() }
    val bottomMarginPx = with(density) { if (hasMiniPlayer) 200.dp.toPx() else 136.dp.toPx() }
    val sideMarginPx = with(density) { 18.dp.toPx() }

    val inf = rememberInfiniteTransition(label = "wrapOrbPulse")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbPulseVal",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(orbSizePx + sideMarginPx * 2f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(orbSizePx + topMarginPx + bottomMarginPx)

        val minX = sideMarginPx
        val maxX = (widthPx - orbSizePx - sideMarginPx).coerceAtLeast(minX + 1f)
        val minY = topMarginPx
        val maxY = (heightPx - orbSizePx - bottomMarginPx).coerceAtLeast(minY + 1f)

        var posX by remember { mutableFloatStateOf((widthPx - orbSizePx) * 0.5f) }
        var posY by remember { mutableFloatStateOf(-orbSizePx * 1.4f) }

        val currentSensor by androidx.compose.runtime.rememberUpdatedState(sensor)

        LaunchedEffect(widthPx, heightPx) {
            var vx = 0f
            var vy = 0f
            var dropping = true
            var bounceCount = 0
            val dropFloorY = (heightPx * 0.24f).coerceIn(minY + 20f, maxY)
            var lastNanos = 0L

            while (true) {
                withFrameNanos { nanos ->
                    val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                    lastNanos = nanos

                    if (dropping) {
                        vy += 2900f * dt
                        posY += vy * dt
                        if (posY >= dropFloorY) {
                            posY = dropFloorY
                            if (bounceCount < 2 && vy > 180f) {
                                vy = -vy * 0.44f
                                bounceCount++
                            } else {
                                vy = 0f
                                dropping = false
                            }
                        }
                    } else {
                        val s = currentSensor
                        // Travel smoothly across display according to phone compass + gravity tilt
                        val ax = s.compassX * 520f + s.tiltX * 1150f
                        val ay = s.compassY * 520f + s.tiltY * 1150f
                        vx += ax * dt
                        vy += ay * dt

                        val damp = 0.94f.pow(dt * 60f)
                        vx *= damp
                        vy *= damp

                        val maxSpeed = 820f
                        vx = vx.coerceIn(-maxSpeed, maxSpeed)
                        vy = vy.coerceIn(-maxSpeed, maxSpeed)

                        posX += vx * dt
                        posY += vy * dt

                        if (posX < minX) {
                            posX = minX
                            vx = kotlin.math.abs(vx) * 0.55f
                        } else if (posX > maxX) {
                            posX = maxX
                            vx = -kotlin.math.abs(vx) * 0.55f
                        }

                        if (posY < minY) {
                            posY = minY
                            vy = kotlin.math.abs(vy) * 0.55f
                        } else if (posY > maxY) {
                            posY = maxY
                            vy = -kotlin.math.abs(vy) * 0.55f
                        }
                    }
                }
            }
        }

        val azimuthDeg = sensor.azimuthRad * (180f / PI.toFloat())
        val lightOffsetX = (sensor.compassX * 0.16f + sensor.tiltX * 0.14f).coerceIn(-0.22f, 0.22f)
        val lightOffsetY = (sensor.compassY * 0.14f + sensor.tiltY * 0.14f).coerceIn(-0.22f, 0.22f)

        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(orbSizeDp),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle breathing halo ring behind orb
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * (0.50f + 0.16f * pulse)
                drawCircle(
                    color = Color(0xFFFF2B38).copy(alpha = (1f - pulse) * 0.34f),
                    radius = r,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            // 3D Glossy Compass Sphere
            Box(
                modifier = Modifier
                    .size(orbSizeDp - 8.dp)
                    .graphicsLayer {
                        rotationY = (sensor.tiltX * 18f + sensor.compassX * 9f).coerceIn(-18f, 18f)
                        rotationX = (-sensor.tiltY * 18f - sensor.compassY * 9f).coerceIn(-18f, 18f)
                        cameraDistance = 12f * density.density
                    }
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = Color(0xFFFF2B38).copy(alpha = 0.5f),
                        spotColor = Color(0xFFFF7A00).copy(alpha = 0.6f),
                    )
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onTapOrb(Offset(posX + orbSizePx * 0.5f, posY + orbSizePx * 0.5f))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val lightCenter = Offset(
                        x = size.width * (0.34f + lightOffsetX),
                        y = size.height * (0.28f + lightOffsetY),
                    )

                    // 3D Spherical shading core
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF5E3A),
                                Color(0xFFD91438),
                                Color(0xFF470826),
                                Color(0xFF140511),
                            ),
                            center = lightCenter,
                            radius = radius * 1.45f,
                        ),
                        radius = radius,
                    )

                    // Rotating compass bezel & North pointer tick
                    rotate(degrees = -azimuthDeg) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.28f),
                            radius = radius - 3.dp.toPx(),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        // North compass needle dot at top of rotating bezel
                        drawCircle(
                            color = Color(0xFFE7FF46),
                            radius = 3.5.dp.toPx(),
                            center = Offset(size.width / 2f, 5.5.dp.toPx()),
                        )
                        // Cardinal ticks
                        for (i in 0 until 4) {
                            rotate(degrees = i * 90f) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.50f),
                                    start = Offset(size.width / 2f, 2.dp.toPx()),
                                    end = Offset(size.width / 2f, 6.5.dp.toPx()),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }

                    // Glossy 3D specular crescent highlight
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.58f),
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * (0.32f + lightOffsetX * 0.5f), size.height * (0.25f + lightOffsetY * 0.5f)),
                            radius = radius * 0.58f,
                        ),
                        radius = radius * 0.58f,
                        center = Offset(size.width * (0.32f + lightOffsetX * 0.5f), size.height * (0.25f + lightOffsetY * 0.5f)),
                    )

                    // Metallic outer rim
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.58f),
                                Color(0xFFFF7A00).copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.15f),
                            ),
                        ),
                        radius = radius - 0.8.dp.toPx(),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_itune_waves),
                        contentDescription = "Open $year Wrap",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "$year",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = SFProDisplay,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }
    }
}
