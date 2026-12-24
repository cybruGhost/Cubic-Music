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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Editorial, completely borderless Home / Search Wrapped banner modeled directly after
 * clean poster-grade Wrapped home cards — vivid coral-vermilion card, expressive layered
 * geometric artwork band, zero outline borders, and crisp dark ink typography.
 */
@Composable
fun WrapDiscoveryCard(
    data: YearWrapData,
    displayName: String,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "wrapHomeMotion")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "wrapHomePhase",
    )

    val cardBg = Color(0xFFDF5845)
    val inkColor = Color(0xFF121214)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Expressive geometric artwork header band (zero borders)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 46.dp else 66.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Top-left geometric aurora block with radiating cyan-violet rays
                    drawRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF1ED760), Color(0xFF00C2FF), Color(0xFF7B61FF)),
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w * 0.42f, h),
                    )
                    for (i in 0 until 6) {
                        val angle = (i * 0.22f) + 0.08f * sin(phase)
                        val sx = w * 0.08f
                        val sy = h * 0.85f
                        drawLine(
                            color = Color(0xFF141418).copy(alpha = 0.78f),
                            start = Offset(sx, sy),
                            end = Offset(sx + w * 0.36f * kotlin.math.cos(angle), sy - h * 1.4f * kotlin.math.sin(angle)),
                            strokeWidth = 3.5.dp.toPx(),
                        )
                    }

                    // Diagonal cutout block into right side
                    val cutout = Path().apply {
                        moveTo(w * 0.36f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h)
                        lineTo(w * 0.26f, h)
                        close()
                    }
                    drawPath(cutout, color = cardBg)

                    // Top-right flowing 3-tone kinetic wave ribbon
                    val wavePath = Path().apply {
                        moveTo(w * 0.46f, h * 0.65f)
                        cubicTo(
                            w * 0.62f, h * (0.05f + 0.10f * sin(phase)),
                            w * 0.78f, h * (0.98f - 0.10f * sin(phase)),
                            w * 1.04f, h * 0.18f,
                        )
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF1ED760), Color(0xFF00DFD8), Color(0xFFFFD60A)),
                        ),
                        style = Stroke(width = if (compact) 7.dp.toPx() else 9.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Bare clean brand emblem in top-right (zero circle border)
                Image(
                    painter = painterResource(R.drawable.ic_itune_waves),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(inkColor),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 14.dp)
                        .size(if (compact) 18.dp else 22.dp),
                )
            }

            // Crisp Editorial Copy Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 18.dp,
                        end = 16.dp,
                        top = if (compact) 6.dp else 10.dp,
                        bottom = if (compact) 14.dp else 18.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your ${data.year} iTune Wrap",
                        color = inkColor,
                        fontSize = if (compact) 18.sp else 21.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = SFProDisplay,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    val peakText = data.peakMonth?.let { "Peak in ${it.monthName}" }
                    val subtitle = if (peakText != null) {
                        "Unwrap your listening highlights · ${data.totalMinutes} min · $peakText"
                    } else {
                        "Unwrap your listening highlights · ${data.totalMinutes} min"
                    }
                    Text(
                        text = subtitle,
                        color = inkColor.copy(alpha = 0.78f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open Wrap",
                    tint = inkColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
