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

package com.darkxvenom.itune.ui.settings.audiolab

import android.content.Context
import android.media.AudioManager
import android.media.MediaCodecList
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AudioOutputUiState
import com.darkxvenom.itune.audio.AudioVisualizerStats
import com.darkxvenom.itune.audio.FxPreset
import com.darkxvenom.itune.audio.LowPassFilterController
import com.darkxvenom.itune.audio.NormalizationProfile
import com.darkxvenom.itune.audio.ReverbPresets
import com.darkxvenom.itune.audio.SpatialMode
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.ui.player.AudioEngineSubpageContent
import com.darkxvenom.itune.ui.player.EnginePopupPage
import com.darkxvenom.itune.ui.settings.audiolab.mixer.MixerCard
import com.darkxvenom.itune.ui.settings.audiolab.stage.StageCard
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"

// ── Full Audio FX Studio Page (All Effects + Fanned Header Stack + FX Presets) ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun AudioFxLabScreen(
    engineState: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenInner: (AudioLabRoute) -> Unit,
    onBack: () -> Unit,
    mixerState: MixerState = MixerState(),
) {
    ListenToAudio()
    val effects = remember(engineState, mixerState.enabled) { activeEffectsList(engineState, mixerState.enabled) }

    AudioLabPage(
        title = LabTitle("Audio", "FX", firstSize = 40.sp, secondSize = 78.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        onBack = onBack,
        art = { hidden -> FxCardStack(effects, hidden) },
    ) {
        FxPresetsSection(
            presets = engineState.fxPresets,
            pickedId = engineState.activeFxPresetId,
        )
        Spacer(Modifier.height(22.dp))
        StageCard(engineState.stage) { onOpenInner(AudioLabRoute.STAGE) }
        Spacer(Modifier.height(14.dp))
        MixerCard(mixerState) { onOpenInner(AudioLabRoute.MIXER) }
        Spacer(Modifier.height(14.dp))
        ReverbCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.REVERB) })
        Spacer(Modifier.height(14.dp))
        EightDAudioCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.EIGHT_D) })
        Spacer(Modifier.height(14.dp))
        LoudnessAndNormCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.NORMALIZATION) })
        Spacer(Modifier.height(14.dp))
        SpatialCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.SPATIAL) })
        Spacer(Modifier.height(14.dp))
        MonoCard(engineState)
        Spacer(Modifier.height(14.dp))
        AtmosCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.DOLBY_ATMOS) })
        Spacer(Modifier.height(14.dp))
        SpeedAndPitchCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.SPEED_PITCH) })
        Spacer(Modifier.height(14.dp))
        DjStudioSummaryCard(engineState, vizStats) { onOpenInner(AudioLabRoute.DJ_CONSOLE) }
        Spacer(Modifier.height(14.dp))
        LowPassCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.LOW_PASS) })
        Spacer(Modifier.height(14.dp))
        VolumeCurveCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.VOLUME_CURVE) })
    }
}

// ── Dedicated Inner Screens for 8D, Dolby Atmos, Spatial, Normalization, Low-Pass, Reverb, Speed, Volume & DJ Console ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun LowPassLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val badge = when {
        engineState.lowPassFilterActive -> "SWEEP LIVE"
        engineState.lowPassAlwaysOn -> "WARM ON"
        engineState.lowPassFilterEnabled -> "HOOK ARMED"
        else -> null
    }
    AudioLabPage(
        title = LabTitle("Low-Pass", "Filter", firstSize = 40.sp, secondSize = 48.sp, firstDim = true, secondBadge = badge),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = "${engineState.lowPassCutoffHz.roundToInt()} HZ · ${pct(engineState.lowPassDepth)} DEPTH",
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        LowPassCard(engineState, forceExpand = true)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun ReverbLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val presetName = ReverbPresets.All.firstOrNull { it.id == engineState.reverb.presetId }?.name ?: "Custom"
    AudioLabPage(
        title = LabTitle("Room", "Reverb", firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.reverb.enabled) "${presetName.uppercase()} · ROOM ${pct(engineState.reverb.roomSize)}" else "FREEVERB STEREO SPACE",
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        ReverbCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SpeedPitchLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("Speed &", "Pitch", firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = "${String.format("%.2fx", engineState.playbackSpeed)} · ${if (engineState.preservePitch) "${engineState.pitchSemitones.roundToInt()} ST" else "VINYL LINKED"}",
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        SpeedAndPitchCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VolumeCurveLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("Volume", "Curve", firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.volumeCurve.enabled) {
            "X^${String.format("%.1f", engineState.volumeCurve.exponent)} · LIMIT ${pct(engineState.volumeCurve.limit)}"
        } else {
            "LINEAR GAIN TAPER"
        },
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        VolumeCurveCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DolbyAtmosLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("Dolby", "Atmos", firstSize = 40.sp, secondSize = 56.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.dolbyAtmosEnabled) {
            if (engineState.dolbyWidthWide) "WIDE CONCERT · 2.75X" else "STUDIO BALANCED · 2.25X"
        } else {
            "SPATIALIZER DISABLED"
        },
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        AtmosCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun EightDAudioLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("8D", "Audio", firstSize = 62.sp, secondSize = 46.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.eightDAudioEnabled) {
            "${engineState.eightDAudioLevel}D 360° BINAURAL ORBIT"
        } else {
            "ORBITAL ITD & HRTF HEAD-SHADOW"
        },
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        EightDAudioCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SpatialAudioLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("Spatial", "Audio", firstSize = 46.sp, secondSize = 48.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.spatialAudioEnabled) {
            "${if (engineState.spatialMode == SpatialMode.CROSSFEED) "CROSSFEED" else "SPEAKERS"} · ${pct(engineState.spatialAmount)}"
        } else {
            "MID/SIDE SOUNDSTAGE & CROSSFEED"
        },
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        SpatialCard(engineState)
        Spacer(Modifier.height(14.dp))
        MonoCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun NormalizationLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("Audio", "Loudness", firstSize = 40.sp, secondSize = 48.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.normalizationEnabled) {
            "${engineState.normalizationProfile.label.uppercase()} · ${engineState.normalizationProfile.targetLufs.toInt()} LUFS"
        } else {
            "DYNAMICS & SOUND CHECK"
        },
        headerActions = {
            LabTextAction("All FX", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        LoudnessAndNormCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DjConsoleLabScreen(
    engineState: AudioEngineUiState,
    outputState: AudioOutputUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle("DJ", "Studio", firstSize = 56.sp, secondSize = 46.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.djEnabled) "LIVE PCM DSP + ${engineState.djBoostPercent}% AMPLIFIER" else "ECHO, FILTER, FLANGER & DECK",
        onBack = onBack,
    ) {
        AudioEngineSubpageContent(
            page = EnginePopupPage.DJ_CONSOLE,
            track = MusicPlayerState.currentTrack,
            state = engineState,
            outputState = outputState,
            vizStats = vizStats,
            onOpenSystemDolby = { false },
        )
    }
}

// ── Shared Effect Card Shell ──

@Composable
internal fun EffectCard(
    picture: @Composable () -> Unit,
    header: @Composable () -> Unit,
    expanded: Boolean,
    options: @Composable ColumnScope.() -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    LabCard(padding = 14.dp) {
        LabStage(height = 132.dp) { picture() }
        Spacer(Modifier.height(10.dp))
        header()
        LabCollapsible(expanded) {
            Spacer(Modifier.height(10.dp))
            options()
        }
        footer?.invoke(this)
    }
}

@Composable
private fun EffectOpenStudioFooter(label: String, onClick: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = LabColors.Secondary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = LabColors.Secondary,
            modifier = Modifier.size(15.dp),
        )
    }
}

// ── FX Presets Section ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun FxPresetsSection(
    presets: List<FxPreset>,
    pickedId: String?,
) {
    val fontFamily = LocalAppFontFamily.current
    var showCreate by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<FxPreset?>(null) }

    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Presets",
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.02).em,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        pickedId?.let { id ->
            presets.firstOrNull { it.id == id }?.let { preset ->
                LabTextAction("Edit", Icons.Rounded.Edit) { editingPreset = preset }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    LabChips(
        chips = presets.map { LabChip(it.id, it.name) },
        selectedKey = pickedId,
        onSelect = { id ->
            if (id == pickedId) AudioEngineManager.releaseFxPreset()
            else AudioEngineManager.applyFxPreset(id)
        },
        onLongPress = { id -> editingPreset = presets.firstOrNull { it.id == id } },
        leading = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LabColors.Chip)
                    .clickable(remember { MutableInteractionSource() }, null) { showCreate = true },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Save FX preset", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        },
    )

    if (showCreate) {
        PresetNameDialog(
            title = "New FX Preset",
            subtitle = "Captures active Audio FX settings",
            initialName = "",
            placeholder = "e.g. Late Night Hall",
            takenNames = presets.map { it.name },
            onConfirm = { name ->
                AudioEngineManager.saveFxPreset(name)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    editingPreset?.let { preset ->
        PresetNameDialog(
            title = "Edit FX Preset",
            subtitle = "Rename or delete preset",
            initialName = preset.name,
            placeholder = "Preset name",
            takenNames = presets.map { it.name },
            onConfirm = { name ->
                AudioEngineManager.renameFxPreset(preset.id, name)
                editingPreset = null
            },
            onDelete = {
                AudioEngineManager.deleteFxPreset(preset.id)
                editingPreset = null
            },
            onDismiss = { editingPreset = null },
        )
    }
}

// ── 1. Reverb Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ReverbCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val reverb = state.reverb
    EffectCard(
        picture = { ReverbPicture(reverb) },
        header = {
            LabToggleRow(
                title = "Reverb",
                subtitle = if (reverb.enabled) {
                    val presetName = ReverbPresets.All.firstOrNull { it.id == reverb.presetId }?.name ?: "Custom"
                    "$presetName · Room ${pct(reverb.roomSize)} · Mix ${pct(reverb.mix)}"
                } else null,
                checked = reverb.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateReverb { it.copy(enabled = on) } },
            )
        },
        expanded = reverb.enabled,
        options = {
            LabChips(
                chips = ReverbPresets.All.map { LabChip(it.id, it.name) } +
                    (if (reverb.presetId == null) listOf(LabChip("custom", "Custom")) else emptyList()),
                selectedKey = reverb.presetId ?: "custom",
                onSelect = { id ->
                    ReverbPresets.All.firstOrNull { it.id == id }?.let { p ->
                        AudioEngineManager.updateReverb { it.withPreset(p) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider("Mix", pct(reverb.mix), reverb.mix, { v -> AudioEngineManager.updateReverb { it.copy(mix = v, presetId = null) } }, 0f..1f)
                LabSlider("Room Size", pct(reverb.roomSize), reverb.roomSize, { v -> AudioEngineManager.updateReverb { it.copy(roomSize = v, presetId = null) } }, 0f..1f)
                LabSlider("Damping", pct(reverb.damping), reverb.damping, { v -> AudioEngineManager.updateReverb { it.copy(damping = v, presetId = null) } }, 0f..1f)
                LabSlider("Wet", pct(reverb.wet), reverb.wet, { v -> AudioEngineManager.updateReverb { it.copy(wet = v, presetId = null) } }, 0f..1f)
                Text(
                    text = "FINE TUNE",
                    fontFamily = LocalAppFontFamily.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.3.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                LabSlider("Dry", pct(reverb.dry), reverb.dry, { v -> AudioEngineManager.updateReverb { it.copy(dry = v, presetId = null) } }, 0f..1f)
                LabSlider("Stereo Width", pct(reverb.width), reverb.width, { v -> AudioEngineManager.updateReverb { it.copy(width = v, presetId = null) } }, 0f..1f)
                LabSlider("Pre-Delay", "${reverb.preDelayMs.roundToInt()} ms", reverb.preDelayMs, { v -> AudioEngineManager.updateReverb { it.copy(preDelayMs = v.roundToInt().toFloat(), presetId = null) } }, 0f..120f)
                LabSlider(
                    "Low Cut",
                    "${reverb.lowCutHz.roundToInt()} Hz",
                    log10(reverb.lowCutHz.coerceAtLeast(20f)),
                    { v -> AudioEngineManager.updateReverb { it.copy(lowCutHz = 10f.pow(v).roundToInt().toFloat(), presetId = null) } },
                    log10(20f)..log10(1000f),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter("Open Reverb Studio", it) } },
    )
}

// ── 2. 8D Audio Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EightDAudioCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val fontFamily = LocalAppFontFamily.current
    val enabled = state.eightDAudioEnabled
    val speedHz = state.eightDSpeedHz
    val depth = state.eightDDepth
    val reverb = state.eightDReverbLevel
    val space = when {
        reverb < 0.4f -> "Small Room"
        reverb < 0.75f -> "Medium Hall"
        else -> "Large Arena"
    }

    val isChill = enabled && kotlin.math.abs(speedHz - 0.08f) < 0.01f && kotlin.math.abs(depth - 0.45f) < 0.03f
    val isBalanced = enabled && kotlin.math.abs(speedHz - 0.15f) < 0.01f && kotlin.math.abs(depth - 0.85f) < 0.03f
    val isExtreme = enabled && kotlin.math.abs(speedHz - 0.50f) < 0.01f && kotlin.math.abs(depth - 1.0f) < 0.03f

    LabCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("8D Audio", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = LabColors.Primary)
                Spacer(Modifier.height(2.dp))
                Text(
                    "360° binaural orbital panning, ITD & HRTF head-shadow",
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                )
            }
            IconButton(
                onClick = { AudioEngineManager.updateEightD(enabled = false, speedHz = 0.15f, depth = 0.85f, reverbLevel = 0.4f) },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset 8D Audio", tint = LabColors.Secondary, modifier = Modifier.size(20.dp))
            }
            com.darkxvenom.itune.ui.settings.AppleGlassSwitch(
                checked = enabled,
                onCheckedChange = { AudioEngineManager.setEightDAudioEnabled(it) },
            )
        }

        Spacer(Modifier.height(12.dp))
        LabStage(height = 148.dp) {
            OrbitIndicator(enabled = enabled, rotationSpeedHz = speedHz, depth = depth)
        }
        Spacer(Modifier.height(12.dp))
        LabChips(
            chips = listOf(
                LabChip("chill", "Chill"),
                LabChip("balanced", "Balanced"),
                LabChip("extreme", "Extreme"),
            ),
            selectedKey = when {
                isChill -> "chill"
                isBalanced -> "balanced"
                isExtreme -> "extreme"
                else -> null
            },
            onSelect = { key ->
                when (key) {
                    "chill" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.08f, depth = 0.45f, reverbLevel = 0.2f)
                    "balanced" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.15f, depth = 0.85f, reverbLevel = 0.4f)
                    "extreme" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.50f, depth = 1.0f, reverbLevel = 0.85f)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        LabPanel {
            LabSlider(
                label = "Rotation Speed",
                valueText = "${String.format("%.2f", speedHz)} Hz · ${(1f / speedHz).roundToInt()}s/orbit",
                value = speedHz,
                onValueChange = { AudioEngineManager.updateEightD(speedHz = it) },
                valueRange = 0.05f..0.50f,
                enabled = enabled,
            )
            LabSlider(
                label = "Spatial Depth",
                valueText = pct(depth),
                value = depth,
                onValueChange = { AudioEngineManager.updateEightD(depth = it) },
                valueRange = 0f..1f,
                enabled = enabled,
            )
            LabSlider(
                label = "Room Reverb",
                valueText = "${pct(reverb)} · $space",
                value = reverb,
                onValueChange = { AudioEngineManager.updateEightD(reverbLevel = it) },
                valueRange = 0f..1f,
                enabled = enabled,
            )
            onOpenStudio?.let { EffectOpenStudioFooter("Open 8D Audio Studio", it) }
        }
    }
}

// ── 3. Loudness & Normalization Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun LoudnessAndNormCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val loudness = state.loudness
    EffectCard(
        picture = { LoudnessPicture(loudness) },
        header = {
            LabToggleRow(
                title = "Loudness Dynamics",
                subtitle = if (loudness.enabled) "+${String.format("%.1f", loudness.boostDb)} dB · Comp ${pct(loudness.compression)}" else null,
                checked = loudness.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateLoudness { it.copy(enabled = on) } },
            )
        },
        expanded = loudness.enabled,
        options = {
            LabChips(
                chips = listOf(
                    LabChip("gentle", "Gentle"),
                    LabChip("punchy", "Punchy"),
                    LabChip("night", "Night"),
                    LabChip("max", "Max"),
                ),
                selectedKey = when {
                    loudness.boostDb == 2f && loudness.compression == 0.15f -> "gentle"
                    loudness.boostDb == 4f && loudness.compression == 0.3f -> "punchy"
                    loudness.boostDb == 3f && loudness.compression == 0.85f -> "night"
                    loudness.boostDb == 9f && loudness.compression == 0.5f -> "max"
                    else -> null
                },
                onSelect = { key ->
                    val (boost, comp) = when (key) {
                        "gentle" -> 2f to 0.15f
                        "night" -> 3f to 0.85f
                        "max" -> 9f to 0.5f
                        else -> 4f to 0.3f
                    }
                    AudioEngineManager.updateLoudness { it.copy(boostDb = boost, compression = comp) }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider("Boost", "+${String.format("%.1f", loudness.boostDb)} dB", loudness.boostDb, { v -> AudioEngineManager.updateLoudness { it.copy(boostDb = (v * 2).roundToInt() / 2f) } }, 0f..12f)
                LabSlider("Compression", pct(loudness.compression), loudness.compression, { v -> AudioEngineManager.updateLoudness { it.copy(compression = (v * 100).roundToInt() / 100f) } }, 0f..1f)
                Text(
                    "Lifts quiet passages cleanly while the peak limiter protects under -0.5 dBFS.",
                    fontFamily = LocalAppFontFamily.current,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = {
            Spacer(Modifier.height(6.dp))
            LabToggleRow(
                title = "Audio Normalization (Sound Check)",
                subtitle = if (state.normalizationEnabled) {
                    "${state.normalizationProfile.label} (${state.normalizationProfile.targetLufs.toInt()} LUFS) · %+.1f dB".format(state.activeAppliedGainMb / 100f)
                } else null,
                checked = state.normalizationEnabled,
                onCheckedChange = AudioEngineManager::setNormalizationEnabled,
            )
            LabCollapsible(state.normalizationEnabled) {
                Spacer(Modifier.height(4.dp))
                LabPanel {
                    Text(
                        "TARGET LUFS LOUDNESS",
                        fontFamily = LocalAppFontFamily.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.3.sp,
                        color = LabColors.Secondary,
                    )
                    LabChips(
                        chips = NormalizationProfile.entries.map { LabChip(it.name, "${it.label} ${it.targetLufs.toInt()}") },
                        selectedKey = state.normalizationProfile.name,
                        onSelect = { key ->
                            NormalizationProfile.entries.firstOrNull { it.name == key }?.let {
                                AudioEngineManager.setNormalizationProfile(it)
                            }
                        },
                    )
                    LabSlider(
                        label = "Pre-Gain Offset",
                        valueText = "%+.1f dB".format(state.normalizationOffsetMb / 100f),
                        value = state.normalizationOffsetMb.toFloat(),
                        onValueChange = { AudioEngineManager.setNormalizationOffsetMb(it.roundToInt()) },
                        valueRange = -1200f..1200f,
                    )
                }
            }
            onOpenStudio?.let { EffectOpenStudioFooter("Open Loudness Studio", it) }
        },
    )
}

// ── 4. Spatial Audio & Mono Card ──

private data class CrossfeedLevelSpec(val key: String, val label: String, val cutoff: Float, val feed: Float)

private val CrossfeedLevels = listOf(
    CrossfeedLevelSpec("light", "Light", 700f, 4.5f),
    CrossfeedLevelSpec("natural", "Natural", 700f, 6.0f),
    CrossfeedLevelSpec("strong", "Strong", 650f, 9.5f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpatialCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    EffectCard(
        picture = {
            SpatialPicture(
                enabled = state.spatialAudioEnabled,
                mode = state.spatialMode,
                feedDb = state.spatialFeedDb,
                speakerAngle = state.spatialSpeakerAngle,
                amount = state.spatialAmount,
            )
        },
        header = {
            LabToggleRow(
                title = "Spatial Audio",
                subtitle = if (state.spatialAudioEnabled) {
                    "${if (state.spatialMode == SpatialMode.CROSSFEED) "Crossfeed" else "Speakers"} · ${pct(state.spatialAmount)}"
                } else null,
                checked = state.spatialAudioEnabled,
                onCheckedChange = AudioEngineManager::setSpatialAudioEnabled,
            )
        },
        expanded = state.spatialAudioEnabled,
        options = {
            LabSegmented(
                options = listOf("Crossfeed", "Speakers"),
                selectedIndex = if (state.spatialMode == SpatialMode.CROSSFEED) 0 else 1,
                onSelect = { i -> AudioEngineManager.updateSpatial(mode = if (i == 0) SpatialMode.CROSSFEED else SpatialMode.SPEAKERS) },
                height = 42.dp,
            )
            Spacer(Modifier.height(10.dp))
            if (state.spatialMode == SpatialMode.CROSSFEED) {
                LabChips(
                    chips = CrossfeedLevels.map { LabChip(it.key, it.label) },
                    selectedKey = CrossfeedLevels.firstOrNull { it.cutoff == state.spatialCutoffHz && it.feed == state.spatialFeedDb }?.key,
                    onSelect = { key ->
                        CrossfeedLevels.firstOrNull { it.key == key }?.let { l ->
                            AudioEngineManager.updateSpatial(cutoffHz = l.cutoff, feedDb = l.feed)
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                LabPanel {
                    LabSlider("Head Shadow", "${state.spatialCutoffHz.roundToInt()} Hz", state.spatialCutoffHz, { v -> AudioEngineManager.updateSpatial(cutoffHz = (v / 10).roundToInt() * 10f) }, 300f..1500f)
                    LabSlider("Crossfeed", "−${String.format("%.1f", state.spatialFeedDb)} dB", 16f - state.spatialFeedDb, { v -> AudioEngineManager.updateSpatial(feedDb = ((16f - v) * 2).roundToInt() / 2f) }, 1f..15f)
                    LabSlider("Amount", pct(state.spatialAmount), state.spatialAmount, { v -> AudioEngineManager.updateSpatial(amount = v) }, 0f..1f)
                }
            } else {
                LabPanel {
                    LabSlider("Speaker Angle", "±${state.spatialSpeakerAngle.roundToInt()}°", state.spatialSpeakerAngle, { v -> AudioEngineManager.updateSpatial(speakerAngle = v.roundToInt().toFloat()) }, 10f..90f)
                    LabSlider("Amount", pct(state.spatialAmount), state.spatialAmount, { v -> AudioEngineManager.updateSpatial(amount = v) }, 0f..1f)
                    Text(
                        "Places a virtual stereo speaker pair in front of you for natural out-of-head imaging.",
                        fontFamily = LocalAppFontFamily.current,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = LabColors.Secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter("Open Spatial Studio", it) } },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun MonoCard(state: AudioEngineUiState) {
    LabCard(padding = 10.dp) {
        LabToggleRow(
            title = "Mono Audio",
            subtitle = if (state.monoEnabled) "Left and right channels summed evenly" else null,
            checked = state.monoEnabled,
            onCheckedChange = AudioEngineManager::setMonoEnabled,
            leadingDot = true,
        )
    }
}

// ── 5. Dolby Atmos Card ──

private class AtmosSupportInfo(val decoder: String, val spatializer: String)

private fun inspectAtmosSupport(context: Context): AtmosSupportInfo {
    val hasDecoder = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            !info.isEncoder && info.supportedTypes.any { it.contains("eac3", ignoreCase = true) }
        }
    }.getOrDefault(false)
    val spatializer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
        spatializerStatusLabel(context)
    } else {
        "Needs Android 12L+"
    }
    return AtmosSupportInfo(
        decoder = if (hasDecoder) "Supported" else "Virtual DSP",
        spatializer = spatializer,
    )
}

@RequiresApi(Build.VERSION_CODES.S_V2)
private fun spatializerStatusLabel(context: Context): String = runCatching {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val s = manager.spatializer
    when {
        !s.isAvailable -> "Not Available"
        s.isEnabled -> "On"
        else -> "Off"
    }
}.getOrDefault("Unknown")

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AtmosCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val context = LocalContext.current
    var support by remember { mutableStateOf<AtmosSupportInfo?>(null) }
    LaunchedEffect(Unit) {
        support = withContext(Dispatchers.Default) { inspectAtmosSupport(context) }
    }

    EffectCard(
        picture = { AtmosPicture(enabled = state.dolbyAtmosEnabled, wideStage = state.dolbyWidthWide) },
        header = {
            LabToggleRow(
                title = "Dolby Atmos",
                subtitle = if (state.dolbyAtmosEnabled) {
                    if (state.dolbyWidthWide) "Wide Concert (2.75x) active" else "Studio Balanced (2.25x) active"
                } else null,
                checked = state.dolbyAtmosEnabled,
                onCheckedChange = AudioEngineManager::setDolbyAtmosEnabled,
            )
        },
        expanded = state.dolbyAtmosEnabled,
        options = {
            LabChips(
                chips = listOf(
                    LabChip("balanced", "Balanced 2.25x"),
                    LabChip("wide", "Wide Stage 2.75x"),
                ),
                selectedKey = if (state.dolbyWidthWide) "wide" else "balanced",
                onSelect = { key -> AudioEngineManager.setDolbyWidthWide(key == "wide") },
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(LabColors.Row)
                    .clickable {
                        if (!AudioEngineManager.openSystemDolbyOrAudioEffects(context)) {
                            Toast.makeText(context, "System sound panel unavailable", Toast.LENGTH_SHORT).show()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Open System Dolby / Audio Panel", fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
            }
        },
        footer = {
            Text(
                "Virtualizes multi-channel height & bed soundstage over headphones and updates the player Atmos badge.",
                fontFamily = LocalAppFontFamily.current,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = LabColors.Secondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            support?.let { info ->
                Spacer(Modifier.height(6.dp))
                Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SupportPill("DECODER", info.decoder)
                    SupportPill("SPATIALIZER", info.spatializer)
                }
            }
            onOpenStudio?.let { EffectOpenStudioFooter("Open Dolby Atmos Studio", it) }
        },
    )
}

@Composable
private fun SupportPill(label: String, value: String) {
    val fontFamily = LocalAppFontFamily.current
    Column {
        Text(label, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp, color = LabColors.Faint)
        Text(value, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = LabColors.Secondary)
    }
}

// ── 6. Speed & Pitch Card ──

private data class SpeedPresetSpec(
    val key: String,
    val label: String,
    val speed: Float,
    val preservePitch: Boolean,
    val withReverb: Boolean = false,
)

private val SpeedPresets = listOf(
    SpeedPresetSpec("normal", "Normal", 1f, true),
    SpeedPresetSpec("slowed", "Slowed", 0.85f, false),
    SpeedPresetSpec("slowed_reverb", "Slowed + Reverb", 0.85f, false, withReverb = true),
    SpeedPresetSpec("nightcore", "Nightcore", 1.25f, false),
    SpeedPresetSpec("0.75", "0.75×", 0.75f, true),
    SpeedPresetSpec("1.25", "1.25×", 1.25f, true),
    SpeedPresetSpec("1.5", "1.5×", 1.5f, true),
    SpeedPresetSpec("2", "2×", 2f, true),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpeedAndPitchCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val fontFamily = LocalAppFontFamily.current
    val effectivePitch = if (state.preservePitch) 2f.pow(state.pitchSemitones / 12f) else state.playbackSpeed
    val isNormal = state.playbackSpeed == 1f && state.preservePitch && state.pitchSemitones == 0f

    EffectCard(
        picture = { SpeedPicture(speed = state.playbackSpeed, pitch = effectivePitch) },
        header = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Speed & Pitch", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White)
                    Text(
                        if (state.preservePitch) "Pitch stays independent" else "Pitch follows tape speed",
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        color = LabColors.Secondary,
                    )
                }
                StepCircleButton("−") {
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = ((state.playbackSpeed - 0.05f) * 100).roundToInt() / 100f)
                }
                Text(
                    text = String.format("%.2f×", state.playbackSpeed),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                StepCircleButton("+") {
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = ((state.playbackSpeed + 0.05f) * 100).roundToInt() / 100f)
                }
            }
        },
        expanded = true,
        options = {
            LabChips(
                chips = SpeedPresets.map { LabChip(it.key, it.label) },
                selectedKey = if (state.playbackSpeed == 0.85f && !state.preservePitch) {
                    if (state.reverb.enabled) "slowed_reverb" else "slowed"
                } else {
                    SpeedPresets.firstOrNull { p ->
                        !p.withReverb && p.speed == state.playbackSpeed && p.preservePitch == state.preservePitch &&
                            (!p.preservePitch || state.pitchSemitones == 0f)
                    }?.key
                },
                onSelect = { key ->
                    val p = SpeedPresets.first { it.key == key }
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = p.speed, preservePitch = p.preservePitch, pitchSemitones = 0f)
                    if (p.withReverb) {
                        ReverbPresets.All.firstOrNull { it.id == "hall" }?.let { hall ->
                            AudioEngineManager.updateReverb { it.withPreset(hall).copy(enabled = true) }
                        }
                    } else if (key == "slowed" && state.reverb.enabled) {
                        AudioEngineManager.updateReverb { it.copy(enabled = false) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(
                    label = "Speed",
                    valueText = String.format("%.2f×", state.playbackSpeed),
                    value = log10(state.playbackSpeed.coerceAtLeast(0.5f)),
                    onValueChange = { v -> AudioEngineManager.updatePlaybackSpeedPitch(speed = (10f.pow(v) * 100).roundToInt() / 100f) },
                    valueRange = log10(0.5f)..log10(2.0f),
                )
                LabToggleRow(
                    title = "Preserve Pitch",
                    checked = state.preservePitch,
                    onCheckedChange = { on -> AudioEngineManager.updatePlaybackSpeedPitch(preservePitch = on) },
                )
                LabCollapsible(state.preservePitch) {
                    LabSlider(
                        label = "Pitch Shift",
                        valueText = "${if (state.pitchSemitones > 0) "+" else ""}${state.pitchSemitones.roundToInt()} st",
                        value = state.pitchSemitones,
                        onValueChange = { v -> AudioEngineManager.updatePlaybackSpeedPitch(pitchSemitones = v.roundToInt().toFloat()) },
                        valueRange = -12f..12f,
                    )
                }
            }
            if (!isNormal) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    LabTextAction("Reset", Icons.Rounded.Refresh) {
                        AudioEngineManager.updatePlaybackSpeedPitch(speed = 1f, preservePitch = true, pitchSemitones = 0f)
                    }
                }
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter("Open Speed & Pitch Studio", it) } },
    )
}

@Composable
private fun StepCircleButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).background(LabColors.Row).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
    }
}

// ── 7. DJ Studio Summary Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjStudioSummaryCard(
    state: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
    onOpenDj: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    LabCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniMeterPill("BASS", vizStats.bassDb, vizStats.bass, Modifier.weight(1f))
            MiniMeterPill("MID", vizStats.midDb, vizStats.mid, Modifier.weight(1f))
            MiniMeterPill("TREBLE", vizStats.trebleDb, vizStats.treble, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        LabToggleRow(
            title = "DJ Studio Console",
            subtitle = if (state.djEnabled) "${state.djBoostPercent}% Boost · Echo, Filter, Flanger & Deck" else "200% Amplifier, Echo, Club Filter & Deck",
            checked = state.djEnabled,
            onCheckedChange = AudioEngineManager::setDjEnabled,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            LabTextAction("Open DJ Console", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenDj)
        }
    }
}

@Composable
private fun MiniMeterPill(label: String, db: Int, level: Float, modifier: Modifier = Modifier) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Stage)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = fontFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = LabColors.Secondary)
            Text("${db}dB", fontFamily = fontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(level.coerceIn(0.05f, 1f)).height(4.dp).clip(CircleShape).background(Color(0xFF8BE07A)))
        }
    }
}

// ── 8. Low-Pass Hook & Continuous Filtering Card ──

private data class LowPassPresetSpec(val key: String, val label: String, val cutoffHz: Float, val depth: Float)

private val LowPassPresets = listOf(
    LowPassPresetSpec("sub", "Submarine 420Hz", 420f, 1.0f),
    LowPassPresetSpec("hook", "Club Hook 900Hz", 900f, 1.0f),
    LowPassPresetSpec("lofi", "Lo-Fi 1.6kHz", 1600f, 0.82f),
    LowPassPresetSpec("vinyl", "Warm Vinyl 2.8kHz", 2800f, 0.65f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun LowPassCard(
    state: AudioEngineUiState,
    forceExpand: Boolean = false,
    onOpenStudio: (() -> Unit)? = null,
) {
    val fontFamily = LocalAppFontFamily.current
    val lpActive = state.lowPassFilterEnabled || state.lowPassAlwaysOn || state.lowPassFilterActive
    val subtitle = when {
        state.lowPassFilterActive -> "Sweep live (${LowPassFilterController.targetLyricLineText.ifBlank { "11s hook" }})"
        state.lowPassAlwaysOn -> "Continuous warm filter · ${state.lowPassCutoffHz.roundToInt()} Hz"
        state.lowPassFilterEnabled -> "Hook sweep armed · ${state.lowPassCutoffHz.roundToInt()} Hz"
        else -> "Chorus hook sweep & warm low-pass roll-off"
    }
    EffectCard(
        picture = {
            LowPassPicture(
                hookEnabled = state.lowPassFilterEnabled,
                hookActive = state.lowPassFilterActive,
                alwaysOn = state.lowPassAlwaysOn,
                cutoffHz = state.lowPassCutoffHz,
                depth = state.lowPassDepth,
            )
        },
        header = {
            LabToggleRow(
                title = "Low-Pass Filtering",
                subtitle = subtitle,
                checked = lpActive,
                onCheckedChange = { on ->
                    if (on) {
                        if (!state.lowPassFilterEnabled && !state.lowPassAlwaysOn) {
                            AudioEngineManager.setLowPassFilterEnabled(true)
                        }
                    } else {
                        AudioEngineManager.setLowPassFilterEnabled(false)
                        AudioEngineManager.updateLowPassSettings(alwaysOn = false)
                    }
                },
            )
        },
        expanded = forceExpand || lpActive,
        options = {
            LabChips(
                chips = LowPassPresets.map { LabChip(it.key, it.label) },
                selectedKey = LowPassPresets.firstOrNull {
                    kotlin.math.abs(it.cutoffHz - state.lowPassCutoffHz) < 10f &&
                        kotlin.math.abs(it.depth - state.lowPassDepth) < 0.03f
                }?.key,
                onSelect = { key ->
                    LowPassPresets.firstOrNull { it.key == key }?.let { p ->
                        AudioEngineManager.updateLowPassSettings(cutoffHz = p.cutoffHz, depth = p.depth)
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabToggleRow(
                    title = "Auto Chorus Hook Sweep",
                    subtitle = if (state.lowPassFilterActive && LowPassFilterController.targetLyricLineText.isNotBlank()) {
                        "Active on \"${LowPassFilterController.targetLyricLineText}\""
                    } else {
                        "Triggers 11s warm sweep on the repeated synced lyric hook"
                    },
                    checked = state.lowPassFilterEnabled,
                    onCheckedChange = AudioEngineManager::setLowPassFilterEnabled,
                )
                LabToggleRow(
                    title = "Continuous Warm Filter",
                    subtitle = "Apply low-pass roll-off across all playback immediately",
                    checked = state.lowPassAlwaysOn,
                    onCheckedChange = { AudioEngineManager.updateLowPassSettings(alwaysOn = it) },
                )
                Spacer(Modifier.height(4.dp))
                LabSlider(
                    label = "Cutoff Frequency",
                    valueText = "${state.lowPassCutoffHz.roundToInt()} Hz",
                    value = log10(state.lowPassCutoffHz.coerceIn(250f, 4000f)),
                    onValueChange = { v ->
                        AudioEngineManager.updateLowPassSettings(cutoffHz = (10f.pow(v) / 10f).roundToInt() * 10f)
                    },
                    valueRange = log10(250f)..log10(4000f),
                )
                LabSlider(
                    label = "Filter Depth",
                    valueText = pct(state.lowPassDepth),
                    value = state.lowPassDepth,
                    onValueChange = { v -> AudioEngineManager.updateLowPassSettings(depth = (v * 100).roundToInt() / 100f) },
                    valueRange = 0f..1f,
                )
                Text(
                    "Rolls off high frequencies smoothly above the cutoff, either automatically at each chorus hook or continuously.",
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter("Open Low-Pass Studio", it) } },
    )
}

// ── 9. Volume Curve Card ──

private data class CurveShapeSpec(val key: String, val label: String, val exponent: Float)

private val CurveShapes = listOf(
    CurveShapeSpec("gentle", "Gentle", 1.6f),
    CurveShapeSpec("exponential", "Exponential", 2.2f),
    CurveShapeSpec("steep", "Steep", 3.2f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VolumeCurveCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val vol = state.volumeCurve
    EffectCard(
        picture = { VolumeCurvePicture(vol, MusicPlayerState.volume) },
        header = {
            LabToggleRow(
                title = "Volume Curve",
                subtitle = if (vol.enabled) "x^${String.format("%.1f", vol.exponent)} · Limit ${pct(vol.limit)}" else null,
                checked = vol.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateVolumeCurve { it.copy(enabled = on) } },
            )
        },
        expanded = vol.enabled,
        options = {
            LabChips(
                chips = CurveShapes.map { LabChip(it.key, it.label) },
                selectedKey = CurveShapes.firstOrNull { it.exponent == vol.exponent }?.key,
                onSelect = { key ->
                    CurveShapes.firstOrNull { it.key == key }?.let { s ->
                        AudioEngineManager.updateVolumeCurve { it.copy(exponent = s.exponent) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(
                    label = "Curve",
                    valueText = String.format("x^%.1f", vol.exponent),
                    value = vol.exponent,
                    onValueChange = { v -> AudioEngineManager.updateVolumeCurve { it.copy(exponent = (v * 10).roundToInt() / 10f) } },
                    valueRange = 1f..4f,
                )
                LabSlider(
                    label = "Max Volume Limit",
                    valueText = pct(vol.limit),
                    value = vol.limit,
                    onValueChange = { v -> AudioEngineManager.updateVolumeCurve { it.copy(limit = (v * 100).roundToInt() / 100f) } },
                    valueRange = 0.2f..1f,
                )
                Text(
                    "Shapes low-end volume steps smoothly so quiet listening is easier to dial in.",
                    fontFamily = LocalAppFontFamily.current,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter("Open Volume Curve Studio", it) } },
    )
}
