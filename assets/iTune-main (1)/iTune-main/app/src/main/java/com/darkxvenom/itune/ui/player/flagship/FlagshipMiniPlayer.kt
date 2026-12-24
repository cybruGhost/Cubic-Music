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

package com.darkxvenom.itune.ui.player.flagship

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.ui.artist.components.ExplicitBadge
import com.darkxvenom.itune.ui.artist.components.backdrop.Backdrop
import com.darkxvenom.itune.ui.artist.components.liquidGlass
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.launch

internal val FlagshipMiniHeight = 64.dp
internal val FlagshipMiniHorizontalMargin = 12.dp
internal val FlagshipMiniCornerRadius = 20.dp
internal val FlagshipMiniArtSize = 48.dp
internal val FlagshipMiniArtInset = 8.dp
internal val FlagshipMiniArtRadius = 10.dp

private const val PillMaxTiltDeg = 6f
private const val PillPressedScale = 0.97f

/**
 * Flagship Player's frosted dark chrome floating mini pill docked cleanly above navigation chrome.
 * Matches exact 64.dp height, 20.dp corners, 48.dp art inset 8.dp, fine procedural grain,
 * press-tilt feedback, and small animated Play/Skip glyphs without a bottom progress hairline.
 */
@Composable
fun FlagshipMiniPlayerBar(
    track: MusicTrack,
    isPlaying: Boolean,
    isLoading: Boolean,
    showEmptyPlaceholder: Boolean,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onClick: () -> Unit,
    liquidGlassBackdrop: Backdrop? = null,
    useLiquidLens: Boolean = false,
    blurStrengthPx: Float = 25f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val playbackState = MusicPlayerState.playbackState
    val nextCycle = remember { FlagshipSkipCycleState() }

    val pillShape = RoundedCornerShape(FlagshipMiniCornerRadius)
    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()
    var pillWidthPx by remember { mutableFloatStateOf(1f) }
    var tapNormX by remember { mutableFloatStateOf(0f) }

    val pillScale by animateFloatAsState(
        targetValue = if (pillPressed && !showEmptyPlaceholder) PillPressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "flagshipMiniScale",
    )
    val tiltDeg by animateFloatAsState(
        targetValue = if (pillPressed && !showEmptyPlaceholder) tapNormX * PillMaxTiltDeg else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "flagshipMiniTilt",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FlagshipMiniHorizontalMargin)
            .height(FlagshipMiniHeight)
            .onSizeChanged { pillWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(showEmptyPlaceholder) {
                if (showEmptyPlaceholder) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val down = event.changes.firstOrNull { it.pressed }
                        if (down != null) {
                            tapNormX = ((down.position.x / pillWidthPx) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
                rotationY = tiltDeg
                cameraDistance = 14f * density
            }
            .then(
                if (showEmptyPlaceholder) {
                    Modifier
                } else {
                    Modifier
                        .shadow(
                            elevation = 20.dp,
                            shape = pillShape,
                            ambientColor = Color.Black.copy(alpha = 0.65f),
                            spotColor = Color.Black.copy(alpha = 0.65f),
                        )
                        .then(
                            if (liquidGlassBackdrop != null) {
                                Modifier.liquidGlass(pillShape, backdropOverride = liquidGlassBackdrop)
                            } else {
                                Modifier.flagshipFrostedChromeGlass(
                                    shape = pillShape,
                                    tintColor = Color(0xFF131313),
                                    tintAlpha = 0.94f,
                                    outlineAlpha = 0.06f,
                                    outlineWidthPx = 2f,
                                    grainAlpha = 0.45f,
                                )
                            },
                        )
                        .clip(pillShape)
                        .clickable(
                            interactionSource = pillInteraction,
                            indication = null,
                            onClick = onClick,
                        )
                },
            ),
    ) {
        if (!showEmptyPlaceholder) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = FlagshipMiniArtInset, end = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(FlagshipMiniArtSize)
                        .clip(RoundedCornerShape(FlagshipMiniArtRadius))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(160, 160))
                                .crossfade(true)
                                .build(),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .flagshipTrailingFade(0.14f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.title.ifBlank { "No Title" },
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (track.isExplicit) {
                            Spacer(Modifier.width(5.dp))
                            ExplicitBadge(color = Color.White.copy(alpha = 0.72f))
                        }
                    }
                    if (track.artists.isNotBlank()) {
                        Text(
                            text = track.artists,
                            color = Color.White.copy(alpha = 0.66f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                MiniTransportGlyphButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        onPlayPauseClick()
                    },
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        }
                        playbackState == Player.STATE_ENDED && !isPlaying -> {
                            Image(
                                painter = painterResource(R.drawable.flagship_replay),
                                contentDescription = "Replay",
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        else -> {
                            FlagshipPlayGlyph(
                                playing = isPlaying,
                                color = Color.White,
                                height = 18.dp,
                                small = true,
                            )
                        }
                    }
                }

                MiniTransportGlyphButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch { nextCycle.trigger() }
                        onNextClick()
                    },
                ) {
                    FlagshipSkipGlyph(
                        cycle = nextCycle,
                        backwards = false,
                        color = Color.White,
                        width = 24.dp,
                        small = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTransportGlyphButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.82f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f),
        label = "flagshipMiniBtnScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(if (pressed) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        content()
    }
}
