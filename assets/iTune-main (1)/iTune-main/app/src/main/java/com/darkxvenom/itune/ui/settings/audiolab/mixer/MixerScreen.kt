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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.MixPreset
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabPage
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabChip
import com.darkxvenom.itune.ui.settings.audiolab.LabChips
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabStage
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabTitle
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.settings.audiolab.ListenToAudio
import com.darkxvenom.itune.ui.settings.audiolab.PresetNameDialog
import com.darkxvenom.itune.ui.settings.audiolab.animatedDim
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

@Composable
internal fun MixerScreen(
    stateHolder: State<MixerState>,
    presets: List<MixPreset>,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenBus: (Int) -> Unit,
    onEditScript: (Long) -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val store = MixerStore
    LaunchedEffect(store) { store.ensureLoaded() }
    val state = stateHolder.value
    val meters = rememberMixerMeters(active = state.enabled)
    var saving by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBusId by rememberSaveable { mutableIntStateOf(state.buses.firstOrNull()?.id ?: MixerNative.Master) }
    val activeBus = state.bus(selectedBusId) ?: state.buses.firstOrNull() ?: state.master
    val dim = animatedDim(!state.enabled)

    AudioLabPage(
        title = LabTitle("Sound", "Mixer", firstSize = 40.sp, secondSize = 56.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (state.enabled) "${state.buses.size} BUSES · REAL-TIME CONSOLE" else "MULTI-BUS FX & LUFS CONSOLE",
        onBack = onBack,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tablet = maxWidth >= 740.dp
            val wideLoudness = maxWidth >= 520.dp

            if (tablet) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        LabCard(Modifier.weight(0.85f).fillMaxHeight(), padding = 10.dp) {
                            LabToggleRow(
                                title = "Sound Mixer",
                                subtitle = null,
                                checked = state.enabled,
                                onCheckedChange = store::setEnabled,
                                leadingDot = true,
                            )
                        }
                        LabCard(Modifier.weight(1.35f).fillMaxHeight(), padding = 12.dp) {
                            LabSectionLabel("Mixes", Modifier.padding(horizontal = 6.dp)) {
                                LabTextAction("Reset mix") { store.resetMix() }
                            }
                            LabChips(
                                chips = presets.map { LabChip(it.id, it.name) },
                                selectedKey = state.presetId,
                                onSelect = store::loadMix,
                                onLongPress = { editing = it },
                                trailing = { LabTextAction("Save mix", Icons.Rounded.Add) { saving = true } },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = dim },
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(Modifier.weight(1.05f)) {
                            LabCard(padding = 12.dp) {
                                LabSectionLabel("Channels", Modifier.padding(horizontal = 6.dp))
                                MixerStrips(
                                    state = state,
                                    meters = meters,
                                    store = store,
                                    selectedBusId = activeBus.id,
                                    stripWidth = 86.dp,
                                    onOpen = { id -> selectedBusId = id },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            LoudnessCard(meters, wide = true)
                        }
                        Column(Modifier.weight(0.95f)) {
                            ChannelDetailPane(
                                busId = activeBus.id,
                                bus = activeBus,
                                state = stateHolder,
                                store = store,
                                onEditScript = onEditScript,
                                showChannelHeader = true,
                            )
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    LabCard(padding = 10.dp) {
                        LabToggleRow(
                            title = "Sound Mixer",
                            subtitle = null,
                            checked = state.enabled,
                            onCheckedChange = store::setEnabled,
                            leadingDot = true,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = dim }) {
                        LabCard(padding = 14.dp) {
                            LabSectionLabel("Mixes", Modifier.padding(horizontal = 6.dp)) {
                                LabTextAction("Reset mix") { store.resetMix() }
                            }
                            LabChips(
                                chips = presets.map { LabChip(it.id, it.name) },
                                selectedKey = state.presetId,
                                onSelect = store::loadMix,
                                onLongPress = { editing = it },
                                trailing = { LabTextAction("Save mix", Icons.Rounded.Add) { saving = true } },
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        LabCard(padding = 12.dp) {
                            LabSectionLabel("Channels", Modifier.padding(horizontal = 6.dp))
                            MixerStrips(
                                state = state,
                                meters = meters,
                                store = store,
                                onOpen = onOpenBus,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        LoudnessCard(meters, wide = wideLoudness)
                    }
                }
            }
        }
    }

    if (saving) {
        PresetNameDialog(
            title = "Save Mix",
            subtitle = "Save the current buses, sends, and effect rack.",
            initialName = "",
            placeholder = "e.g. Late Night Warmth",
            takenNames = presets.map { it.name },
            onConfirm = { store.saveMix(it); saving = false },
            onDismiss = { saving = false },
        )
    }
    editing?.let { id -> presets.firstOrNull { it.id == id } }?.let { preset ->
        PresetNameDialog(
            title = "Edit Mix",
            subtitle = "Rename or remove this saved mix.",
            initialName = preset.name,
            placeholder = preset.name,
            takenNames = presets.filter { it.id != preset.id }.map { it.name },
            onConfirm = { store.renameMix(preset.id, it); editing = null },
            onDelete = { store.deleteMix(preset.id); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun LoudnessCard(meters: MixerMeterState, wide: Boolean) {
    val reading by remember { derivedStateOf { meters.tick.longValue / 8 } }
    LabCard(padding = 14.dp) {
        LabSectionLabel("Loudness", Modifier.padding(horizontal = 6.dp)) {
            LabTextAction("Reset") { meters.resetLoudness() }
        }
        val values = remember(reading) { meters.loudness.copyOf() }
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Reading("Momentary", lufsText(values[0]), "LUFS")
                Reading("Short-term", lufsText(values[1]), "LUFS")
                Reading("Integrated", lufsText(values[2]), "LUFS")
                Reading("Range", lufsText(values[3]), "LU")
                Reading("True peak", lufsText(values[4]), "dBTP")
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Reading("Momentary", lufsText(values[0]), "LUFS")
                Reading("Short-term", lufsText(values[1]), "LUFS")
                Reading("Integrated", lufsText(values[2]), "LUFS")
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Reading("Range", lufsText(values[3]), "LU")
                Reading("True peak", lufsText(values[4]), "dBTP")
            }
        }
        Spacer(Modifier.height(12.dp))
        LabStage(height = 92.dp) {
            Canvas(Modifier.fillMaxWidth().height(92.dp).padding(horizontal = 10.dp, vertical = 10.dp)) {
                meters.tick.longValue
                val h = size.height
                fun y(lufs: Float) = h * (1f - ((lufs + 36f) / 30f).coerceIn(0f, 1f))
                drawLine(LabColors.StageLine, Offset(0f, y(-14f)), Offset(size.width, y(-14f)), strokeWidth = 1.dp.toPx())
                val history = meters.history
                val path = Path()
                var started = false
                for (i in history.indices) {
                    val v = history[i]
                    if (v < -150f) continue
                    val x = i / (history.size - 1f) * size.width
                    if (!started) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
                    started = true
                }
                if (started) drawPath(path, MasterColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun Reading(name: String, value: String, unit: String) {
    val fontFamily = LocalAppFontFamily.current
    Column {
        Text(name, fontFamily = fontFamily, fontSize = 11.sp, color = LabColors.Secondary)
        Row {
            Text(value, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = LabColors.Primary)
            Spacer(Modifier.padding(start = 3.dp))
            Text(unit, fontFamily = fontFamily, fontSize = 10.sp, color = LabColors.Secondary, modifier = Modifier.padding(top = 6.dp))
        }
    }
}
