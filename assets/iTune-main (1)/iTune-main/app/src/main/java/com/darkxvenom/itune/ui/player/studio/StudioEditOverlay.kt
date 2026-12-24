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

package com.darkxvenom.itune.ui.player.studio

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class StudioCoverStyleOption(
    val prefValue: String,
    val label: String,
    val number: String,
) {
    EDGE_TO_EDGE(SettingsStore.FLAGSHIP_COVER_EDGE, "Edge to Edge", "001"),
    SQUARED(SettingsStore.FLAGSHIP_COVER_SQUARED, "Squared", "002");
}

private enum class StudioBackdropOption(
    val prefValue: String,
    val label: String,
) {
    AMBIENT(SettingsStore.FLAGSHIP_BACKDROP_AMBIENT, "Ambient"),
    GRADIENT(SettingsStore.FLAGSHIP_BACKDROP_GRADIENT, "Gradient"),
    PURE_BLACK(SettingsStore.FLAGSHIP_BACKDROP_BLACK, "Pure Black");
}

/**
 * Main Flagship Studio coordinator overlay matching the reference studio:
 * - Stage EDIT ("Edit Player" / "Hold to adjust position, tap to edit")
 * - Stage COVER (Cover style switcher + swipe-down Backgrounds switcher + Cover options sheet)
 * - Stage MIDDLE ("Edit Middle part" -> Menus / Seekbar / End timestamp)
 * - Stage BAR ("Card Style" -> Stack / Volume)
 */
@Composable
fun StudioEditOverlay(
    studio: PlayerStudioState,
    capture: StudioCapture,
    anchors: StudioAnchors,
    pieces: StudioPieces,
    tweaks: FlagshipLayoutTweaks,
    menuLayout: FlagshipMenuLayout,
    settingsState: SettingsUiState,
    artUrl: String?,
    previewLine: String,
    deviceName: String,
    @androidx.annotation.DrawableRes deviceIcon: Int,
    modifier: Modifier = Modifier,
) {
    if (studio.engaged) {
        BackHandler { studio.back() }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(studio.stage) {
        when (studio.stage) {
            StudioStage.MIDDLE, StudioStage.BAR -> capture.take()
            StudioStage.PLAYER -> capture.clear()
            else -> Unit
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Cover & Background Editor
        CoverEditor(
            studio = studio,
            capture = capture,
            artUrl = artUrl,
            currentCoverPref = settingsState.flagshipCoverStyle,
            currentBackdropPref = settingsState.flagshipBackdrop,
            onSelectCover = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_COVER_STYLE, it) },
            onSelectBackdrop = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BACKDROP, it) },
        )

        // 2. Top Bar for EDIT ("< Edit Player" / "Hold to adjust position, tap to edit") & BAR
        val showMainHeader by remember(studio) {
            derivedStateOf {
                studio.stage == StudioStage.EDIT || studio.stage == StudioStage.BAR
            }
        }
        val mainHeaderAlpha by remember(studio) {
            derivedStateOf {
                when (studio.stage) {
                    StudioStage.EDIT -> studio.edit.value.coerceIn(0f, 1f)
                    StudioStage.BAR -> 1f
                    else -> 0f
                }
            }
        }
        if (showMainHeader && mainHeaderAlpha > 0.01f) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = statusTop + 10.dp, start = 22.dp, end = 22.dp)
                    .graphicsLayer { alpha = mainHeaderAlpha },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            studio.back()
                        },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back_ios),
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp).offset(x = 2.dp),
                    )
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = "Edit Player",
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                    if (studio.stage == StudioStage.EDIT) {
                        Text(
                            text = "Hold to adjust position, tap to edit",
                            color = Color.White.copy(alpha = 0.60f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (studio.stage == StudioStage.EDIT) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                tweaks.resetAll()
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BACKDROP, SettingsStore.FLAGSHIP_BACKDROP_AMBIENT)
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_COVER_STYLE, SettingsStore.FLAGSHIP_COVER_EDGE)
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_TRANSPORT, SettingsStore.FLAGSHIP_TRANSPORT_THREE)
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BAR_STYLE, SettingsStore.FLAGSHIP_BAR_STACK)
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_SEEK_BAR_STYLE, SettingsStore.SEEK_BAR_DEFAULT)
                                SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, false)
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_SIDE_BUTTON, "FAVORITE")
                                SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_MENU_SLOTS, SettingsStore.DEFAULT_FLAGSHIP_MENU_SLOTS)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Reset",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        // 3. Zoomed Middle Part Editor
        MiddleEditor(
            studio = studio,
            capture = capture,
            anchors = anchors,
            pieces = pieces,
            menuLayout = menuLayout,
        )

        // 4. Horizontal Bar Editor ("Card Style / Stack" vs "Volume")
        BarEditor(
            studio = studio,
            capture = capture,
            currentBarPref = settingsState.flagshipBarStyle,
            previewLine = previewLine,
            deviceName = deviceName,
            deviceIcon = deviceIcon,
            onSelectBar = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BAR_STYLE, it) },
        )

        // 5. Bottom Sheets ("What to change with ...")
        StudioSheets(
            studio = studio,
            settingsState = settingsState,
            menuLayout = menuLayout,
        )
    }
}

@Composable
private fun CoverEditor(
    studio: PlayerStudioState,
    capture: StudioCapture,
    artUrl: String?,
    currentCoverPref: String,
    currentBackdropPref: String,
    onSelectCover: (String) -> Unit,
    onSelectBackdrop: (String) -> Unit,
) {
    val open by remember(studio) {
        derivedStateOf { studio.stage == StudioStage.COVER || studio.cover.value > 0.005f }
    }
    if (!open) return

    val active = studio.stage == StudioStage.COVER && studio.sheet == null
    val view = LocalView.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val coverStyles = StudioCoverStyleOption.entries
    val backdrops = StudioBackdropOption.entries

    val committedCover = remember(currentCoverPref) {
        if (currentCoverPref == SettingsStore.FLAGSHIP_COVER_SQUARED) 1 else 0
    }
    val committedBackdrop = remember(currentBackdropPref) {
        backdrops.indexOfFirst { it.prefValue == currentBackdropPref }.coerceAtLeast(0)
    }
    val showingBackdrops by remember(studio) { derivedStateOf { studio.backdrop.value > 0.5f } }
    val c by remember(studio) { derivedStateOf { studio.cover.value.coerceIn(0f, 1f) } }
    val b by remember(studio) { derivedStateOf { studio.backdrop.value.coerceIn(0f, 1f) } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val gapPx = with(density) { 18.dp.toPx() }
        val cardScale = 0.62f
        val stride = w * cardScale + gapPx

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f * c))
                .then(
                    if (!active) Modifier else Modifier.pointerInput(stride, showingBackdrops) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker().also { it.addPointerInputChange(down) }
                            val startCover = studio.coverPage.value
                            val startBg = studio.backdropPage.value
                            studio.coverPage.stop()
                            studio.backdropPage.stop()
                            var dx = 0f
                            var dy = 0f
                            var mode = 0 // 1 = horizontal, 2 = vertical
                            var released = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    released = true
                                    break
                                }
                                val d = ch.positionChange()
                                dx += d.x
                                dy += d.y
                                tracker.addPointerInputChange(ch)
                                if (mode == 0 && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                    mode = if (abs(dx) >= abs(dy)) 1 else 2
                                }
                                if (mode == 1) {
                                    ch.consume()
                                    if (!showingBackdrops) {
                                        val raw = startCover - dx / stride
                                        studio.coverPage.value = raw.coerceIn(-0.25f, coverStyles.lastIndex + 0.25f)
                                    } else {
                                        val raw = startBg - dx / stride
                                        studio.backdropPage.value = raw.coerceIn(-0.25f, backdrops.lastIndex + 0.25f)
                                    }
                                } else if (mode == 2) {
                                    ch.consume()
                                    val frac = ((if (showingBackdrops) 1f else 0f) - dy / (w * 0.45f)).coerceIn(0f, 1f)
                                    studio.backdrop.value = frac
                                }
                            }
                            val v = tracker.calculateVelocity()
                            when (mode) {
                                1 -> {
                                    val flick = (-v.x / stride).coerceIn(-3f, 3f)
                                    if (!showingBackdrops) {
                                        val target = (studio.coverPage.value + flick * 0.25f).roundToInt().coerceIn(0, coverStyles.lastIndex)
                                        studio.coverPage.animateTo(target.toFloat(), velocity = flick)
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onSelectCover(coverStyles[target].prefValue)
                                    } else {
                                        val target = (studio.backdropPage.value + flick * 0.25f).roundToInt().coerceIn(0, backdrops.lastIndex)
                                        studio.backdropPage.animateTo(target.toFloat(), velocity = flick)
                                        studio.backdropCommitted = target
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onSelectBackdrop(backdrops[target].prefValue)
                                    }
                                }
                                2 -> {
                                    val showBg = studio.backdrop.value > 0.5f || v.y < -1_200f
                                    studio.backdrop.animateTo(if (showBg) 1f else 0f)
                                }
                                else -> if (released) studio.back()
                            }
                        }
                    },
                ),
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = statusTop + 10.dp, start = 22.dp, end = 22.dp)
                    .graphicsLayer { alpha = c },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            studio.back()
                        },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back_ios),
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp).offset(x = 2.dp),
                    )
                }
                Text(
                    text = if (showingBackdrops) "Backgrounds" else "Cover Styles",
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }

            // Cover Style Cards (when b < 0.8f)
            if (b < 0.99f) {
                val coverAlpha = c * (1f - b)
                coverStyles.forEachIndexed { idx, opt ->
                    val selected = idx == committedCover
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.62f)
                            .height(340.dp)
                            .graphicsLayer {
                                translationX = (idx - studio.coverPage.value) * stride
                                val dist = abs(idx - studio.coverPage.value).coerceIn(0f, 1f)
                                val sc = lerp(1f, 0.92f, dist)
                                scaleX = sc
                                scaleY = sc
                                alpha = coverAlpha * lerp(1f, 0.6f, dist)
                            }
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF16161B))
                            .border(
                                width = if (selected) 2.dp else 1.2.dp,
                                color = Color.White.copy(alpha = if (selected) 0.9f else 0.35f),
                                shape = RoundedCornerShape(28.dp),
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                studio.coverPage.animateTo(idx.toFloat())
                                onSelectCover(opt.prefValue)
                            },
                    ) {
                        if (!artUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current).data(artUrl).crossfade(false).build(),
                                contentDescription = opt.label,
                                contentScale = ContentScale.Crop,
                                modifier = if (opt == StudioCoverStyleOption.EDGE_TO_EDGE) {
                                    Modifier.fillMaxWidth().height(230.dp)
                                } else {
                                    Modifier.align(Alignment.Center).size(180.dp).clip(RoundedCornerShape(16.dp))
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))),
                                )
                                .padding(18.dp),
                        ) {
                            Column {
                                Text("STYLE - ${opt.number}", color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                Text(opt.label, color = Color.White, fontFamily = SFProDisplay, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Bottom options pill + swipe up for Backgrounds hint
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 52.dp)
                        .graphicsLayer { alpha = coverAlpha },
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                studio.openSheet(StudioSheet.COVER_OPTIONS)
                            }
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                    ) {
                        Text("Cover options", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Text(
                        text = "Swipe up for Backgrounds",
                        color = Color.White.copy(alpha = 0.55f),
                        fontFamily = SFProDisplay,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { studio.backdrop.animateTo(1f) },
                    )
                }
            }

            // Backgrounds Switcher (when b > 0.02f)
            if (b > 0.02f) {
                val bgAlpha = c * b
                backdrops.forEachIndexed { idx, opt ->
                    val selected = idx == committedBackdrop
                    val fillColor = when (opt) {
                        StudioBackdropOption.AMBIENT -> Color(0xFF1E2942)
                        StudioBackdropOption.GRADIENT -> Color(0xFF28182C)
                        StudioBackdropOption.PURE_BLACK -> Color(0xFF000000)
                    }
                    Box(
                        contentAlignment = Alignment.BottomStart,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.62f)
                            .height(340.dp)
                            .graphicsLayer {
                                translationX = (idx - studio.backdropPage.value) * stride
                                val dist = abs(idx - studio.backdropPage.value).coerceIn(0f, 1f)
                                scaleX = lerp(1f, 0.92f, dist)
                                scaleY = lerp(1f, 0.92f, dist)
                                alpha = bgAlpha * lerp(1f, 0.6f, dist)
                            }
                            .clip(RoundedCornerShape(StudioBoxCorner))
                            .background(fillColor)
                            .border(
                                width = if (selected) 2.dp else 1.2.dp,
                                color = Color.White.copy(alpha = if (selected) 0.9f else 0.35f),
                                shape = RoundedCornerShape(StudioBoxCorner),
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                studio.backdropPage.animateTo(idx.toFloat())
                                studio.backdropCommitted = idx
                                onSelectBackdrop(opt.prefValue)
                            }
                            .padding(20.dp),
                    ) {
                        Column {
                            Text("BACKDROP", color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(opt.label, color = Color.White, fontFamily = SFProDisplay, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    text = "Swipe down for Cover Styles",
                    color = Color.White.copy(alpha = 0.55f * bgAlpha),
                    fontFamily = SFProDisplay,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 56.dp)
                        .clickable { studio.backdrop.animateTo(0f) },
                )
            }
        }
    }
}
