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

package com.darkxvenom.itune.ui.settings.audiolab.mixer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.audiolab.EffectCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

@Composable
internal fun MixerCard(
    state: MixerState,
    onOpen: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val meters = rememberMixerMeters(active = state.enabled)
    val effects = (state.buses + state.master).sumOf { it.slots.size }

    EffectCard(
        picture = {
            Box(Modifier.fillMaxSize().clickable(onClick = onOpen)) {
                val buses = state.buses + state.master
                Canvas(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    meters.tick.longValue
                    val count = buses.size
                    val slot = size.width / count
                    val bar = (slot * 0.42f).coerceAtMost(26.dp.toPx())
                    val r = CornerRadius(bar / 2, bar / 2)
                    for ((i, bus) in buses.withIndex()) {
                        val index = if (bus.isMaster) MixerNative.Master else bus.id
                        val level = maxOf(meters.levelL[index], meters.levelR[index])
                        val fill = ((level - MixerMeterState.Floor) / -MixerMeterState.Floor).coerceIn(0f, 1f)
                        val x = slot * i + (slot - bar) / 2
                        drawRoundRect(LabColors.StageLine, Offset(x, 0f), Size(bar, size.height), r)
                        val h = size.height * maxOf(fill, 0.04f)
                        drawRoundRect(
                            busColor(bus).copy(alpha = if (state.enabled) 0.9f else 0.35f),
                            Offset(x, size.height - h),
                            Size(bar, h),
                            r,
                        )
                    }
                }
            }
        },
        header = {
            LabToggleRow(
                title = "Sound Mixer",
                subtitle = if (state.enabled) "${state.buses.size} buses · EEL2 & C++ FX rack" else null,
                checked = state.enabled,
                onCheckedChange = MixerStore::setEnabled,
            )
        },
        expanded = false,
        options = {},
        footer = {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (effects == 1) "1 effect loaded" else "$effects effects loaded",
                    fontFamily = fontFamily,
                    fontSize = 13.sp,
                    color = LabColors.Secondary,
                )
                Spacer(Modifier.weight(1f))
                LabTextAction("Open mixer", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpen)
            }
        },
    )
}
