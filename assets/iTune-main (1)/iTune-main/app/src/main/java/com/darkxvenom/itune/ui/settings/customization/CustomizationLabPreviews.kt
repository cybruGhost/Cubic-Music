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

package com.darkxvenom.itune.ui.settings.customization

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.data.library.SongSwipeAction
import com.darkxvenom.itune.ui.player.flagship.FlagshipBlurCache
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.settings.audiolab.rememberLabTime
import com.darkxvenom.itune.ui.settings.audiolab.rememberOnScreen
import com.darkxvenom.itune.ui.settings.audiolab.trackOnScreen
import com.darkxvenom.itune.ui.theme.AppFont
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PreviewArtWarm = Brush.verticalGradient(listOf(Color(0xFF7B6C82), Color(0xFF3E3A47)))
private val PreviewArtStatic = Brush.verticalGradient(listOf(Color(0xFF2E3B55), Color(0xFF1F2430)))
private val GlassAccentArt = Brush.linearGradient(listOf(Color(0xFFF28BA8), Color(0xFF8C9EF2), Color(0xFFF2A46B)))
private val GlassAccentTile = Brush.linearGradient(listOf(Color(0xFF6BD9C4), Color(0xFFB98CF2)))

@Composable
internal fun PreviewBar(width: Dp, height: Dp, color: Color = VisualInk) {
    Box(Modifier.size(width, height).background(color, RoundedCornerShape(50)))
}

@Composable
internal fun PlayerStyleLivePreview(styleKey: String, settings: SettingsUiState) {
    val accent = if (settings.playerDynamicColoring) Color(0xFFF28BA8) else VisualInk
    val artBrush = if (settings.playerType == "Static") PreviewArtStatic else PreviewArtWarm
    val corner = (settings.coverCornerRadius * 0.35f).coerceIn(2f, 14f).dp
    val showBadge = !settings.hideQualityTag
    val showVol = !settings.hideVolumeBar

    when (styleKey) {
        SettingsStore.PLAYER_STYLE_TURNTABLE -> Column(Modifier.fillMaxSize().background(Color(0xFF212124))) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(98.dp)) {
                val onScreen = rememberOnScreen()
                val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
                val time = rememberLabTime(held) { settings.animationsEnabled }
                Canvas(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
                    val c = Offset(size.width * 0.48f, size.height * 0.52f)
                    val r = 36.dp.toPx()
                    rotate(time.value * 36f * settings.animationSpeed, c) {
                        drawCircle(Color(0xFF121214), r, c)
                        drawCircle(Color.White.copy(alpha = 0.16f), r * 0.72f, c, style = Stroke(1.dp.toPx()))
                        drawCircle(accent.copy(alpha = 0.85f), r * 0.32f, c)
                        drawCircle(Color.White.copy(alpha = 0.5f), 2.5.dp.toPx(), Offset(c.x + r * 0.58f, c.y))
                    }
                    // Tonearm
                    val piv = Offset(size.width * 0.86f, 18.dp.toPx())
                    drawLine(VisualInk, piv, Offset(c.x + r * 0.45f, c.y + r * 0.3f), 2.dp.toPx(), StrokeCap.Round)
                }
            }
            MiniNowPlayingFooter(accent = accent, showBadge = showBadge, showVol = showVol)
        }
        SettingsStore.PLAYER_STYLE_IPOD -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().background(Color(0xFF343438)).padding(12.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(Color.White.copy(alpha = 0.86f), RoundedCornerShape(6.dp))
                    .padding(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(artBrush, RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PreviewBar(36.dp, 4.dp, Color(0xFF1C1C1E))
                        PreviewBar(24.dp, 3.dp, Color(0xFF6A6A70))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(68.dp).background(VisualBone, CircleShape)) {
                Box(Modifier.size(23.dp).background(Color(0xFF343438), CircleShape))
            }
        }
        SettingsStore.PLAYER_STYLE_STANDBY -> Row(
            modifier = Modifier.fillMaxSize().background(Color.Black).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)).background(artBrush)) {
                Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                    PreviewBar(34.dp, 5.dp)
                    Spacer(Modifier.height(3.dp))
                    PreviewBar(22.dp, 3.5.dp, VisualBone)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                modifier = Modifier.weight(0.9f).fillMaxSize(),
            ) {
                PreviewBar(18.dp, 3.dp, VisualBoneDim)
                PreviewBar(32.dp, 18.dp, VisualBone)
                PreviewBar(32.dp, 18.dp, accent.copy(alpha = 0.45f))
            }
        }
        SettingsStore.PLAYER_STYLE_STANDBY_CLOCK -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
            modifier = Modifier.fillMaxSize().background(Color.Black),
        ) {
            PreviewBar(44.dp, 4.5.dp, VisualBoneDim)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PreviewBar(38.dp, 26.dp, accent.copy(alpha = 0.45f))
                PreviewBar(4.dp, 4.dp, VisualInk)
                PreviewBar(38.dp, 26.dp, accent.copy(alpha = 0.45f))
            }
        }
        SettingsStore.PLAYER_STYLE_POSTER -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().background(Color(0xFF1F1E24)).padding(top = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .border(3.dp, accent.copy(alpha = 0.8f), CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(artBrush),
            ) {}
            Spacer(Modifier.height(10.dp))
            MiniNowPlayingFooter(accent = accent, showBadge = showBadge, showVol = showVol)
        }
        SettingsStore.PLAYER_STYLE_TIMELINE -> Column(
            modifier = Modifier.fillMaxSize().background(Color(0xFF1D1D20)).padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(corner)).background(artBrush))
                Spacer(Modifier.width(7.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PreviewBar(46.dp, 4.5.dp)
                    PreviewBar(30.dp, 3.5.dp, VisualBone)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PreviewBar(18.dp, 4.dp, accent)
                    PreviewBar(18.dp, 4.dp, VisualBone)
                }
                PreviewBar(VisualPreviewWidth - 20.dp, 4.dp, accent.copy(alpha = 0.7f))
            }
            MiniTransportDots(accent)
        }
        SettingsStore.PLAYER_STYLE_LYRICS_STAGE -> Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxSize().background(Color(0xFF1B1C22)).padding(start = 12.dp, top = 18.dp),
        ) {
            PreviewBar(66.dp, 6.5.dp, VisualBoneDim)
            PreviewBar(96.dp, 9.dp, accent)
            PreviewBar(82.dp, 9.dp, accent)
            PreviewBar(62.dp, 6.5.dp, VisualBoneDim)
            PreviewBar(88.dp, 6.5.dp, VisualBoneDim)
        }
        SettingsStore.PLAYER_STYLE_SECONDARY -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().background(Color(0xFF202026)).padding(top = 10.dp),
        ) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(corner)).background(artBrush))
            Spacer(Modifier.height(8.dp))
            MiniNowPlayingFooter(accent = accent, showBadge = showBadge, showVol = showVol)
        }
        SettingsStore.PLAYER_STYLE_FLAGSHIP -> {
            val isEdge = settings.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
            val useCards = settings.flagshipBarStyle != SettingsStore.FLAGSHIP_BAR_VOLUME
            val backdropBrush = when (settings.flagshipBackdrop) {
                SettingsStore.FLAGSHIP_BACKDROP_BLACK -> Brush.verticalGradient(listOf(Color(0xFF0A0A0D), Color(0xFF0A0A0D)))
                SettingsStore.FLAGSHIP_BACKDROP_GRADIENT -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF141418)))
                else -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.72f), Color(0xFF1A1724), Color(0xFF0F1016)))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().background(backdropBrush),
            ) {
                Box(
                    modifier = if (isEdge) {
                        Modifier.fillMaxWidth().height(84.dp).background(artBrush)
                    } else {
                        Modifier.padding(top = 12.dp, start = 20.dp, end = 20.dp).fillMaxWidth().height(68.dp)
                            .clip(RoundedCornerShape(10.dp)).background(artBrush)
                    },
                )
                Spacer(Modifier.height(6.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            PreviewBar(48.dp, 4.5.dp)
                            PreviewBar(30.dp, 3.dp, VisualBone)
                        }
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                    }
                    PreviewBar(VisualPreviewWidth - 20.dp, 2.5.dp, accent.copy(alpha = 0.75f))
                    // Transport layout reflection
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    ) {
                        when (settings.flagshipTransportLayout) {
                            SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT -> {
                                Box(Modifier.size(5.dp).clip(CircleShape).background(VisualBone))
                                PreviewBar(7.dp, 5.dp, VisualBone)
                                Box(Modifier.size(9.dp).clip(CircleShape).background(Color.White))
                                PreviewBar(7.dp, 5.dp, VisualBone)
                                Box(Modifier.size(5.dp).clip(CircleShape).background(VisualBone))
                            }
                            SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC -> {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(VisualBone))
                                Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                                Box(Modifier.size(8.dp).clip(CircleShape).background(VisualBone))
                            }
                            else -> MiniTransportDots(accent)
                        }
                    }
                    if (useCards) {
                        // Stacked Lyrics & Queue card deck preview
                        Box(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier.align(Alignment.TopCenter).fillMaxWidth(0.90f).height(if (settings.flagshipBarExpanded) 18.dp else 13.dp)
                                    .clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.08f)),
                            )
                            Box(
                                Modifier.padding(top = 3.dp).fillMaxWidth().height(if (settings.flagshipBarExpanded) 20.dp else 14.dp)
                                    .clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.16f)),
                            )
                        }
                    } else {
                        if (showVol) PreviewBar(VisualPreviewWidth - 20.dp, 2.5.dp, Color.White.copy(alpha = 0.45f))
                        Row(
                            horizontalArrangement = if (settings.flagshipShowOutputPill) Arrangement.SpaceBetween else Arrangement.Center,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (settings.flagshipShowOutputPill) {
                                Box(Modifier.size(22.dp, 7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)))
                            }
                            Box(Modifier.size(26.dp, 7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)))
                        }
                    }
                }
            }
        }
        else -> Column(Modifier.fillMaxSize().background(VisualFrameFill)) {
            Box(
                modifier = if (settings.fullScreenCoverArt) {
                    Modifier.fillMaxWidth().height(90.dp).background(artBrush)
                } else {
                    Modifier.padding(top = 12.dp, start = 18.dp, end = 18.dp).fillMaxWidth().height(72.dp)
                        .clip(RoundedCornerShape(corner)).background(artBrush)
                },
            )
            Spacer(Modifier.height(8.dp))
            MiniNowPlayingFooter(accent = accent, showBadge = showBadge, showVol = showVol)
        }
    }
}

@Composable
private fun MiniNowPlayingFooter(accent: Color, showBadge: Boolean, showVol: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        PreviewBar(44.dp, 4.5.dp)
        Spacer(Modifier.height(4.dp))
        PreviewBar(30.dp, 3.5.dp, VisualBone)
        Spacer(Modifier.height(6.dp))
        PreviewBar(VisualPreviewWidth - 24.dp, 2.5.dp, accent.copy(alpha = 0.7f))
        if (showBadge) {
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 24.dp, height = 5.dp)
                    .background(VisualBone, CircleShape),
            )
        }
        Spacer(Modifier.height(6.dp))
        MiniTransportDots(accent)
        if (showVol) {
            Spacer(Modifier.height(6.dp))
            PreviewBar(VisualPreviewWidth - 24.dp, 2.dp, VisualBoneDim)
        }
    }
}

@Composable
private fun MiniTransportDots(accent: Color) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.size(8.dp).background(VisualBone, CircleShape))
        Box(Modifier.size(13.dp).background(accent, CircleShape))
        Box(Modifier.size(8.dp).background(VisualBone, CircleShape))
    }
}

@Composable
internal fun HomeTopCardLivePreview(topCardType: String, coverRadiusDp: Int) {
    val radius = RoundedCornerShape((coverRadiusDp * 0.25f).coerceIn(2f, 12f).dp)
    when (topCardType) {
        SettingsStore.TOP_CARD_TYPE_DYNAMIC -> Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(108.dp).background(PreviewArtWarm)) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to VisualFrameFill.copy(alpha = 0.55f),
                                0.36f to Color.Transparent,
                                0.66f to Color.Transparent,
                                1f to VisualFrameFill,
                            ),
                        ),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp),
                ) {
                    PreviewBar(42.dp, 4.5.dp)
                    PreviewBar(30.dp, 4.5.dp)
                    Spacer(Modifier.height(2.dp))
                    Box(Modifier.size(width = 24.dp, height = 8.dp).background(VisualInk, CircleShape))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 12.dp)) {
                repeat(3) { Box(Modifier.size(32.dp).clip(radius).background(VisualBone)) }
            }
        }
        SettingsStore.TOP_CARD_TYPE_APPLE -> Column(Modifier.fillMaxSize().padding(10.dp)) {
            Box(Modifier.fillMaxWidth().height(104.dp).clip(radius).background(PreviewArtWarm)) {
                Column(Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    PreviewBar(46.dp, 5.dp)
                    Spacer(Modifier.height(3.dp))
                    PreviewBar(28.dp, 3.5.dp, VisualBone)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(26.dp)
                        .background(Color.Black.copy(alpha = 0.36f)),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { Box(Modifier.size(30.dp).clip(radius).background(VisualBone)) }
            }
        }
        SettingsStore.TOP_CARD_TYPE_PORTRAIT -> Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(78.dp).height(104.dp).clip(radius).background(PreviewArtWarm)) {
                Column(Modifier.align(Alignment.BottomStart).padding(7.dp)) {
                    PreviewBar(40.dp, 4.5.dp)
                    Spacer(Modifier.height(3.dp))
                    PreviewBar(24.dp, 3.dp, VisualBone)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { Box(Modifier.size(30.dp).clip(radius).background(VisualBone)) }
            }
        }
        else -> Column(Modifier.fillMaxSize().padding(10.dp)) {
            Box(Modifier.fillMaxWidth().height(64.dp).clip(radius).background(PreviewArtWarm)) {
                Column(Modifier.align(Alignment.BottomStart).padding(7.dp)) {
                    PreviewBar(48.dp, 4.5.dp)
                    Spacer(Modifier.height(3.dp))
                    PreviewBar(28.dp, 3.dp, VisualBone)
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { Box(Modifier.size(30.dp).clip(radius).background(VisualBone)) }
            }
        }
    }
}

@Composable
internal fun LiquidGlassLivePreview(settings: SettingsUiState) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val t = rememberLabTime(held) { settings.animationsEnabled }
    val blurOn = settings.liquidGlassChrome && !settings.disableBlurEffects
    val navOn = settings.liquidGlassNav && !settings.disableBlurEffects
    val blurPx = if (blurOn) settings.blurStrengthPx.coerceIn(10f, 50f) else 0f
    val blurAlpha by animateFloatAsState(if (blurOn) 1f else 0f, tween(220), label = "glassAlpha")
    val navAlpha by animateFloatAsState(if (navOn) 1f else 0f, tween(220), label = "navGlassAlpha")

    Box(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
        // Underlying artwork cards drifting smoothly behind the glass
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val shift = sin(t.value * 0.9f) * 8.dp.toPx()
                    translationY = shift
                    renderEffect = if (blurPx > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val r = (blurPx * if (settings.blurHighQuality) 0.55f else 0.35f)
                        FlagshipBlurCache.get(r * 0.2f, TileMode.Clamp)
                    } else {
                        null
                    }
                },
        ) {
            drawRect(VisualFrameFill)
            val side = 8.dp.toPx()
            drawRoundRect(
                brush = GlassAccentArt,
                topLeft = Offset(side, 8.dp.toPx()),
                size = Size(size.width - side * 2f, 56.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx()),
            )
            var y = 72.dp.toPx()
            repeat(3) { row ->
                drawRoundRect(
                    brush = if (row == 1) GlassAccentTile else Brush.linearGradient(listOf(VisualBone, VisualBone)),
                    topLeft = Offset(side, y),
                    size = Size(13.dp.toPx(), 13.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = VisualInk.copy(alpha = 0.65f),
                    topLeft = Offset(side + 17.dp.toPx(), y + 2.dp.toPx()),
                    size = Size(34.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                y += 19.dp.toPx()
            }
        }

        // Frosted Top Bar reflecting Progressive Blur & Blur Strength
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(
                    Brush.verticalGradient(
                        if (settings.progressiveBlurEnabled) {
                            listOf(
                                Color(0xFF141418).copy(alpha = 0.85f * blurAlpha + 0.15f),
                                Color(0xFF141418).copy(alpha = 0.45f * blurAlpha),
                                Color.Transparent,
                            )
                        } else {
                            listOf(
                                Color(0xFF141418).copy(alpha = 0.68f * blurAlpha + 0.25f),
                                Color(0xFF141418).copy(alpha = 0.68f * blurAlpha + 0.25f),
                            )
                        },
                    ),
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Box(Modifier.size(11.dp).background(VisualInk.copy(alpha = 0.78f), CircleShape))
                Spacer(Modifier.weight(1f))
                PreviewBar(16.dp, 3.5.dp, VisualInk.copy(alpha = 0.78f))
            }
        }

        // Bottom Liquid Glass Nav Pill preview
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .size(width = 74.dp, height = 18.dp)
                .graphicsLayer { alpha = 0.45f + 0.55f * navAlpha }
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.16f * blurAlpha + 0.08f))
                .border(0.6.dp, Color.White.copy(alpha = 0.24f * navAlpha + 0.06f), RoundedCornerShape(50)),
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) { Box(Modifier.size(5.dp).background(VisualInk.copy(alpha = 0.75f), CircleShape)) }
            }
        }
    }
}

@Composable
internal fun ElementBlurLivePreview(enabled: Boolean) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val focus = remember { Animatable(0f) }
    LaunchedEffect(held, enabled) {
        while (true) {
            snapshotFlow { held.value }.first { !it }
            focus.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
            delay(850)
            focus.animateTo(0f, tween(680, easing = FastOutSlowInEasing))
            delay(450)
        }
    }
    Box(Modifier.fillMaxSize().trackOnScreen(onScreen), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .offset(y = (-12).dp)
                .size(58.dp)
                .graphicsLayer {
                    val f = focus.value
                    val zoom = 0.64f + 0.36f * f
                    scaleX = zoom
                    scaleY = zoom
                    alpha = 0.38f + 0.62f * f
                    renderEffect = if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        FlagshipBlurCache.get((1f - f) * 10.dp.toPx(), TileMode.Clamp)
                    } else {
                        null
                    }
                }
                .drawBehind { drawCircle(Color.White, radius = 12.dp.toPx()) },
        )
    }
}

@Composable
internal fun AnimationSpeedLivePreview(enabled: Boolean, speed: Float) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val travel = remember { Animatable(0f) }
    LaunchedEffect(held, enabled, speed) {
        var target = 1f
        while (true) {
            snapshotFlow { held.value }.first { !it }
            if (enabled) {
                val dur = (760f / speed.coerceIn(0.5f, 2f)).roundToInt().coerceIn(220, 1600)
                travel.animateTo(target, tween(dur, easing = FastOutSlowInEasing))
            } else {
                travel.snapTo(target)
            }
            delay(550)
            target = 1f - target
        }
    }
    Box(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-12).dp)
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(2.dp)
                .background(VisualBoneDim, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val span = (VisualPreviewWidth - 52.dp).toPx()
                    IntOffset((14.dp.toPx() + travel.value * span).roundToInt(), (-12).dp.roundToPx())
                }
                .size(22.dp)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
internal fun LyricsStyleLivePreview(styleKey: String, timeSynced: Boolean, appFontKey: String) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held) { timeSynced }
    val spec = remember(styleKey) { SettingsStore.lyricsMotionSpec(styleKey) }
    val loopSec = 4.8f
    val phase = if (timeSynced) (time.value % loopSec) else 0.55f
    val lineWindow = loopSec / 3f
    val activeIdx = if (timeSynced) (phase / lineWindow).toInt().coerceIn(0, 2) else 0
    val lineProgress = if (timeSynced) ((phase % lineWindow) / lineWindow).coerceIn(0f, 1f) else 0.65f
    val lines = remember { listOf("if i am a stone", "would you still love me?", "always and forever") }
    val fontFamily = when (AppFont.fromKey(appFontKey)) {
        AppFont.SERIF -> FontFamily.Serif
        AppFont.MONOSPACE -> FontFamily.Monospace
        else -> LocalAppFontFamily.current
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().trackOnScreen(onScreen).padding(horizontal = 10.dp),
    ) {
        lines.forEachIndexed { i, line ->
            val active = i == activeIdx
            val scale by animateFloatAsState(
                targetValue = when {
                    !active -> 1f
                    spec.usesWaveShader -> 1.05f + 0.03f * sin(time.value * 4.5f)
                    spec.risesWords -> 1.08f
                    else -> 1.03f
                },
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
                label = "lyricPrevScale",
            )
            val yLift by animateFloatAsState(
                targetValue = when {
                    !active -> 0f
                    spec.risesWords -> -3f
                    spec.usesWaveShader -> sin(lineProgress * Math.PI.toFloat() * 2f) * 2.5f
                    else -> 0f
                },
                animationSpec = tween(220),
                label = "lyricPrevLift",
            )
            val color by animateColorAsState(
                targetValue = when {
                    active && spec.risesWords && spec.shaded -> Color(0xFFFFD866)
                    active && spec.usesWaveShader -> Color(0xFF9BE7FF)
                    active && spec.risesWords -> Color.White
                    active && spec.isKaraokeSweep -> Color(0xFFEAEAEA)
                    active -> Color.White
                    else -> Color.White.copy(alpha = 0.34f)
                },
                animationSpec = tween(260),
                label = "lyricPrevColor",
            )
            Text(
                text = line,
                fontFamily = fontFamily,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                color = color,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = yLift * density
                },
            )
        }
    }
}

@Composable
internal fun CanvasMotionLivePreview(animatedArtwork: Boolean, autoHideControls: Boolean, showLyrics: Boolean) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held) { animatedArtwork }
    val pulse = if (animatedArtwork) 0.5f + 0.5f * sin(time.value * 2f) else 0.35f

    Box(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF3E3059), Color(0xFF1F273B))))
            drawCircle(
                color = Color(0xFFF28BA8).copy(alpha = 0.22f + 0.16f * pulse),
                radius = size.minDimension * (0.34f + 0.08f * pulse),
                center = Offset(size.width * 0.55f, size.height * 0.38f),
            )
        }
        if (showLyrics) {
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                PreviewBar(44.dp, 4.5.dp, Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.height(4.dp))
                PreviewBar(76.dp, 7.dp, Color.White)
                if (!autoHideControls) {
                    Spacer(Modifier.height(8.dp))
                    PreviewBar(88.dp, 2.5.dp, VisualBone)
                }
            }
        }
    }
}

@Composable
internal fun StatusBarLivePreview(hideStatusBar: Boolean) {
    val visible by animateFloatAsState(if (hideStatusBar) 0f else 1f, tween(260), label = "sbVis")
    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .padding(horizontal = 10.dp)
                .graphicsLayer {
                    alpha = visible
                    translationY = -(1f - visible) * 8.dp.toPx()
                },
        ) {
            PreviewBar(18.dp, 5.dp)
            Spacer(Modifier.weight(1f))
            repeat(3) {
                Box(Modifier.padding(start = 2.5.dp).size(4.dp).background(VisualInk, CircleShape))
            }
        }
        Box(
            Modifier
                .padding(horizontal = 10.dp)
                .fillMaxWidth()
                .height(70.dp)
                .background(VisualArtFill, RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.height(9.dp))
        Column(Modifier.padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PreviewBar(42.dp, 4.5.dp)
            PreviewBar(30.dp, 4.dp, VisualBone)
        }
    }
}

@Composable
internal fun SystemNavLivePreview(hideSystemNav: Boolean) {
    val navAlpha by animateFloatAsState(if (hideSystemNav) 0f else 1f, tween(260), label = "sysNavVis")
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .padding(start = 10.dp, end = 10.dp, top = 8.dp)
                .fillMaxWidth()
                .weight(1f)
                .background(VisualArtFill, RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .padding(horizontal = 18.dp)
                .graphicsLayer {
                    alpha = navAlpha
                    translationY = (1f - navAlpha) * 8.dp.toPx()
                },
        ) {
            Box(Modifier.size(7.dp).background(VisualInk.copy(alpha = 0.72f), RoundedCornerShape(1.5.dp)))
            Box(Modifier.size(7.5.dp).background(VisualInk.copy(alpha = 0.72f), CircleShape))
            Box(Modifier.size(7.dp).background(VisualInk.copy(alpha = 0.72f), RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
internal fun SwitchStyleLivePreview(styleKey: String) {
    val onScreen = rememberOnScreen()
    var topChecked by remember(styleKey) { mutableStateOf(true) }
    LaunchedEffect(onScreen.value, styleKey) {
        if (!onScreen.value) return@LaunchedEffect
        while (true) {
            delay(1350L)
            topChecked = !topChecked
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .trackOnScreen(onScreen)
            .padding(horizontal = 10.dp, vertical = 14.dp),
    ) {
        listOf(true to 34.dp, false to 26.dp).forEach { (primary, barW) ->
            val rowChecked = if (primary) topChecked else !topChecked
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PreviewBar(barW, 4.5.dp)
                    PreviewBar(barW * 0.65f, 3.dp, VisualBone)
                }
                AppleGlassSwitch(
                    checked = rowChecked,
                    onCheckedChange = {},
                    enabled = true,
                    compact = true,
                    styleOverride = styleKey,
                )
            }
        }
    }
}

@Composable
internal fun AnimatedFontSpecimen(appFontKey: String) {
    val onScreen = rememberOnScreen()
    val families = remember { listOf(FontFamily.SansSerif, FontFamily.Serif, FontFamily.Monospace) }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(onScreen.value) {
        while (true) {
            delay(1800)
            step = (step + 1) % families.size
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(58.dp)
            .trackOnScreen(onScreen)
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.08f)),
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
            },
            label = "fontSpecimen",
        ) { idx ->
            Text(
                text = "Aa",
                fontFamily = if (idx == 0) LocalAppFontFamily.current else families[idx],
                fontWeight = FontWeight.Bold,
                fontStyle = if (idx == 1) FontStyle.Italic else FontStyle.Normal,
                fontSize = 24.sp,
                color = Color.White,
            )
        }
    }
}

// ── Live Animated Swipe Action Preview Card ─────────────────────────────────────────────────

private const val SwipeLoopSec = 4f
private const val SwipeRestSec = 0.5f
private const val SwipePullSec = 0.9f
private const val SwipeHoldUntil = 3f
private const val SwipeReturnSec = 0.7f

@Composable
internal fun LiveSwipeActionPreview(action: SongSwipeAction, toRight: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held)
    val origin = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(action) { origin.floatValue = time.value - (SwipeRestSec - 0.28f) }

    var widthPx by remember { mutableIntStateOf(0) }
    val measurer = rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    val labelW = remember(action.pillLabel) { measurer.measure(action.pillLabel, labelStyle).size.width.toFloat() }
    val pillNeed = with(density) { (26.dp + 18.dp + 6.dp).toPx() } + labelW
    val line = maxOf(
        (widthPx * 0.30f).coerceIn(with(density) { 100.dp.toPx() }, with(density) { 150.dp.toPx() }),
        pillNeed + with(density) { 8.dp.toPx() },
    )

    val sec = (time.value - origin.floatValue).mod(SwipeLoopSec)
    val pull = when {
        action == SongSwipeAction.OFF -> 0f
        sec < SwipeRestSec -> 0f
        sec < SwipeRestSec + SwipePullSec -> FastOutSlowInEasing.transform((sec - SwipeRestSec) / SwipePullSec)
        sec < SwipeHoldUntil -> 1f
        sec < SwipeHoldUntil + SwipeReturnSec -> 1f - FastOutSlowInEasing.transform((sec - SwipeHoldUntil) / SwipeReturnSec)
        else -> 0f
    }
    val out = pull * line
    val armed = action != SongSwipeAction.OFF && pull >= 0.99f
    val washSince = sec - SwipeHoldUntil
    val washSpread = if (washSince < 0f || action == SongSwipeAction.OFF) 0f else FastOutSlowInEasing.transform((washSince / 0.4f).coerceIn(0f, 1f))
    val washAlpha = if (washSince < 0f || action == SongSwipeAction.OFF) 0f else (1f - ((washSince - 0.16f) / 0.42f).coerceIn(0f, 1f)) * 0.25f

    val accent = Color(action.colorHex)
    val pillBg by animateColorAsState(if (armed) accent else Color.White.copy(alpha = 0.15f), tween(150), label = "demoPillBg")
    val pillFg by animateColorAsState(if (armed) Color.Black else Color.White, tween(150), label = "demoPillFg")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .onSizeChanged { widthPx = it.width }
            .trackOnScreen(onScreen),
    ) {
        if (action != SongSwipeAction.OFF && out > 2f) {
            val wPx = (out - with(density) { 8.dp.toPx() }).coerceIn(with(density) { 8.dp.toPx() }, maxOf(pillNeed, out))
            val wDp = with(density) { wPx.toDp() }
            Box(
                modifier = Modifier
                    .align(if (toRight) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 8.dp)
                    .size(width = wDp, height = 36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(pillBg),
                contentAlignment = Alignment.Center,
            ) {
                if (wPx >= with(density) { 24.dp.toPx() }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            imageVector = when (action) {
                                SongSwipeAction.PLAY_NEXT -> Icons.Rounded.PlaylistPlay
                                SongSwipeAction.ADD_TO_QUEUE -> Icons.Rounded.QueueMusic
                                SongSwipeAction.TOGGLE_LIKE -> Icons.Rounded.Favorite
                                SongSwipeAction.DOWNLOAD -> Icons.Rounded.Download
                                SongSwipeAction.DETAILS -> Icons.Rounded.Info
                                SongSwipeAction.OFF -> Icons.Rounded.PlaylistPlay
                            },
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(16.dp),
                        )
                        if (wPx >= pillNeed * 0.78f) {
                            Text(action.pillLabel, style = labelStyle, color = pillFg, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Sample Song Row sliding across
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = if (toRight) out else -out }
                .drawBehind {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.08f),
                        topLeft = Offset(8.dp.toPx(), 0f),
                        size = Size(size.width - 16.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                    if (washAlpha > 0.002f) {
                        val full = size.width - 16.dp.toPx()
                        val w = full * washSpread
                        drawRoundRect(
                            color = accent.copy(alpha = washAlpha),
                            topLeft = Offset(if (toRight) 8.dp.toPx() else 8.dp.toPx() + full - w, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    }
                }
                .padding(horizontal = 20.dp),
        ) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.16f)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth(0.54f).height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)))
                Box(Modifier.fillMaxWidth(0.32f).height(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.13f)))
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f)))
        }
    }
}
