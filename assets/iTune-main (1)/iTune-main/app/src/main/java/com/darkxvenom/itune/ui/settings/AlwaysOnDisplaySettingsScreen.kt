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

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.aod.AlwaysOnDisplayManager
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabStage
import com.darkxvenom.itune.ui.settings.audiolab.LabSubSettingsScaffold
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.settings.audiolab.rememberLabTime
import com.darkxvenom.itune.ui.settings.audiolab.rememberOnScreen
import com.darkxvenom.itune.ui.settings.audiolab.trackOnScreen
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.sin

private val AodAppleRed = Color(0xFFFA2D48)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlwaysOnDisplaySettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasMiniPlayer: Boolean = false,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = rememberHaptics()
    val fontFamily = LocalAppFontFamily.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()

    BackHandler {
        haptics.play(Haptic.Tap)
        onBack()
    }

    LabSubSettingsScaffold(
        title = stringResource(R.string.ui_always_on_display),
        backLabel = stringResource(R.string.ui_settings),
        hasMiniPlayer = hasMiniPlayer,
        onBack = {
            haptics.play(Haptic.Tap)
            onBack()
        },
        modifier = modifier,
    ) {
        // Live Animated OLED StandBy Preview Card
        val onScreen = rememberOnScreen()
        val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
        val time = rememberLabTime(held) { settingsState.aodEnabled }
        val pulse = 0.72f + 0.28f * sin(time.value * 2.2f)

        LabCard(padding = 16.dp) {
            LabStage(height = 138.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .trackOnScreen(onScreen)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (settingsState.aodEnabled) AodAppleRed else Color.White).copy(alpha = 0.14f * pulse),
                                    Color.Black,
                                ),
                            ),
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    if (!settingsState.aodImmersive) {
                        Row(
                            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(Modifier.size(width = 24.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.26f)))
                            Box(Modifier.size(width = 18.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.26f)))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "12:08",
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 38.sp,
                                letterSpacing = (-0.04).em,
                                color = if (settingsState.aodEnabled) Color(0xFFFF6961) else Color.White.copy(alpha = 0.4f),
                            )
                            Text(
                                text = if (settingsState.aodEnabled) "STANDBY READY · OLED" else "AOD DISABLED",
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                color = Color.White.copy(alpha = 0.55f),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF7B6C82), Color(0xFF3E3A47)))),
                            ) {
                                Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Midnight", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = Color.White)
                                Text("OLED Mode", fontFamily = fontFamily, fontSize = 9.5.sp, color = LabColors.Secondary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LabToggleRow(
                title = stringResource(R.string.ui_always_on_display),
                subtitle = if (settingsState.aodEnabled) "Active on song playback & idle" else "Off · Manual preview available below",
                checked = settingsState.aodEnabled,
                leadingDot = true,
                onCheckedChange = { checked ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_AOD_ENABLED, checked)
                },
            )
        }

        LabSectionLabel("AUTO-ACTIVATION TIMEOUT")
        LabCard(padding = 16.dp) {
            val timeoutOptions = listOf(
                5 to "5s",
                10 to "10s",
                20 to "20s",
                30 to "30s",
                50 to "50s",
                60 to "60s",
                0 to "Manual Only",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                timeoutOptions.forEach { (seconds, label) ->
                    val selected = settingsState.aodTimeoutSeconds == seconds
                    val bg by animateColorAsState(
                        targetValue = if (selected) Color.White else LabColors.Row,
                        animationSpec = tween(180),
                        label = "aodTimeoutBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                        animationSpec = tween(180),
                        label = "aodTimeoutFg",
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                SettingsStore.setInt(context, SettingsStore.KEY_AOD_TIMEOUT, seconds)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = label,
                            fontFamily = fontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = fg,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ui_when_music_is_playing_always_on_display_turns_on_if_no),
                fontFamily = fontFamily,
                color = LabColors.Secondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }

        LabSectionLabel("DISPLAY & FULL-SCREEN")
        LabCard(padding = 14.dp) {
            LabToggleRow(
                title = stringResource(R.string.ui_immersive_mode_full_screen),
                subtitle = stringResource(R.string.ui_hides_android_status_bar_and_navigation_bar_for_seamle),
                checked = settingsState.aodImmersive,
                onCheckedChange = { checked ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_AOD_IMMERSIVE, checked)
                },
            )
            LabToggleRow(
                title = stringResource(R.string.ui_keep_screen_on),
                subtitle = stringResource(R.string.ui_prevents_device_display_from_turning_off_while_always),
                checked = settingsState.aodKeepScreenOn,
                onCheckedChange = { checked ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_AOD_KEEP_SCREEN_ON, checked)
                },
            )
        }

        Spacer(Modifier.height(4.dp))
        val previewInteraction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .pressBounce(previewInteraction, 0.98f)
                .clip(RoundedCornerShape(24.dp))
                .background(LabColors.Card)
                .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                .clickable(previewInteraction, null) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    AlwaysOnDisplayManager.activate()
                }
                .padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AodAppleRed.copy(alpha = 0.16f)),
            ) {
                Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = AodAppleRed, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ui_preview_always_on_display),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.ui_tap_to_immediately_activate_always_on_display_now),
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(AodAppleRed)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.ui_activate),
                    fontFamily = fontFamily,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
