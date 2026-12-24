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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AudioOutputUiState
import com.darkxvenom.itune.audio.AudioVisualizerStats
import com.darkxvenom.itune.audio.LabAudioTap
import com.darkxvenom.itune.audio.ParametricEQBand
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class AudioLabRoute {
    HUB,
    EQUALIZER,
    AUDIO_FX,
    STAGE,
    MIXER,
    MIXER_BUS,
    LIVEPROG,
    TRANSITION,
    QUALITY,
    BIT_PERFECT,
    DOLBY_ATMOS,
    EIGHT_D,
    SPATIAL,
    LOW_PASS,
    REVERB,
    SPEED_PITCH,
    VOLUME_CURVE,
    DJ_CONSOLE,
    NORMALIZATION,
    PIPELINE,
}

private val HubCard = Color(0xFF222225)
private val Sketch = Color(0xFF6A6A70)

@Composable
internal fun AudioLabHubScreen(
    engineState: AudioEngineUiState,
    outputState: AudioOutputUiState,
    settingsState: SettingsUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    onNavigate: (AudioLabRoute) -> Unit,
    onBack: () -> Unit,
    mixerState: MixerState = MixerState(),
) {
    ListenToAudio()

    val effects = remember(engineState, mixerState.enabled) { activeEffectsList(engineState, mixerState.enabled) }
    val eqStatus = remember(engineState) {
        when {
            !engineState.eqEnabled -> "OFF"
            engineState.autoEqCorrectionEnabled && engineState.autoEqCorrection != null ->
                "${engineState.eqPreset.uppercase()} · ${engineState.autoEqCorrection.model.uppercase()}"
            else -> engineState.eqPreset.uppercase()
        }
    }
    val fxStatus = remember(effects) {
        when {
            effects.isEmpty() -> "ALL OFF"
            effects.size <= 2 -> effects.joinToString(", ") { it.label.uppercase() }
            else -> "${effects.take(2).joinToString(", ") { it.label.uppercase() }} + ${effects.size - 2} MORE"
        }
    }
    val qualityStatus = remember(settingsState) {
        if (settingsState.losslessAudio) "LOSSLESS STUDIO" else settingsState.audioQuality.uppercase()
    }
    val transitionStatus = remember(settingsState) {
        when {
            settingsState.autoMix -> "SMART AUTOMIX"
            settingsState.transitionAutoCrossfade -> "AUTO CROSSFADE"
            settingsState.crossfadeDuration != "Off" -> "CROSSFADE ${settingsState.crossfadeDuration.uppercase()}"
            settingsState.afterglowDuration != "Off" -> "AFTERGLOW ${settingsState.afterglowDuration.uppercase()}"
            else -> "CROSSFADE & TRANSITIONS"
        }
    }
    val passStatus = remember(outputState, engineState) {
        when {
            outputState.bitPerfectActive -> "BIT-EXACT LOCKED"
            outputState.usbDevicePresent -> outputState.activeDevice?.name?.uppercase() ?: "USB DAC READY"
            engineState.bypassAllEffects -> "PURE BYPASS ACTIVE"
            else -> outputState.activeDevice?.name?.uppercase() ?: "STANDARD OUTPUT"
        }
    }
    val djStatus = remember(engineState) {
        if (!engineState.djEnabled) "OFF"
        else if (engineState.djBoostPercent > 100) "${engineState.djBoostPercent}% BOOST ACTIVE"
        else "LIVE DSP CONSOLE"
    }

    AudioLabPage(
        title = LabTitle("Audio", "Lab", firstSize = 44.sp, secondSize = 52.sp),
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
        subtitle = "${engineState.pillBadge.text} · ${outputState.activeDevice?.name ?: "Phone Speaker"}",
    ) {
        val equalizerCard: @Composable (Modifier) -> Unit = { m ->
            BigHubCard(
                title = "Equalizer",
                status = eqStatus,
                on = engineState.eqEnabled,
                onClick = { onNavigate(AudioLabRoute.EQUALIZER) },
                modifier = m,
            ) { EqualizerSketch(engineState.eqEnabled, engineState.eqNodes) }
        }
        val fxCard: @Composable (Modifier) -> Unit = { m ->
            BigHubCard(
                title = "Audio FX",
                status = fxStatus,
                on = effects.isNotEmpty(),
                onClick = { onNavigate(AudioLabRoute.AUDIO_FX) },
                modifier = m,
            ) { FxSketch(active = effects.isNotEmpty()) }
        }
        val qualityCard: @Composable (Modifier) -> Unit = { m ->
            SmallHubCard(
                title = "Audio Quality",
                status = qualityStatus,
                onClick = { onNavigate(AudioLabRoute.QUALITY) },
                modifier = m,
            ) { QualitySketch(settingsState) }
        }
        val transitionCard: @Composable (Modifier) -> Unit = { m ->
            SmallHubCard(
                title = "Transition",
                status = transitionStatus,
                onClick = { onNavigate(AudioLabRoute.TRANSITION) },
                modifier = m,
            ) {
                TransitionSketch(
                    active = settingsState.autoMix ||
                        settingsState.transitionAutoCrossfade ||
                        settingsState.crossfadeDuration != "Off" ||
                        settingsState.afterglowDuration != "Off",
                )
            }
        }
        val passCard: @Composable (Modifier) -> Unit = { m ->
            SmallHubCard(
                title = "Bit-Perfect Pass",
                status = passStatus,
                onClick = { onNavigate(AudioLabRoute.BIT_PERFECT) },
                modifier = m,
            ) { PassSketch(plugged = outputState.usbDevicePresent || outputState.bitPerfectActive) }
        }
        val djCard: @Composable (Modifier) -> Unit = { m ->
            SmallHubCard(
                title = "DJ Studio",
                status = djStatus,
                onClick = { onNavigate(AudioLabRoute.DJ_CONSOLE) },
                modifier = m,
            ) { DjSketch(active = engineState.djEnabled, bass = vizStats.bass) }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 560.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        equalizerCard(Modifier.weight(1f).fillMaxHeight())
                        fxCard(Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        qualityCard(Modifier.weight(1f).fillMaxHeight())
                        transitionCard(Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        passCard(Modifier.weight(1f).fillMaxHeight())
                        djCard(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    equalizerCard(Modifier)
                    fxCard(Modifier)
                    qualityCard(Modifier)
                    transitionCard(Modifier)
                    passCard(Modifier)
                    djCard(Modifier)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        LabSectionLabel("Sound Effect Studios")
        val lpOn = engineState.lowPassFilterEnabled || engineState.lowPassAlwaysOn || engineState.lowPassFilterActive
        val lpStatus = when {
            engineState.lowPassFilterActive -> "SWEEP LIVE"
            engineState.lowPassAlwaysOn -> "WARM · ${engineState.lowPassCutoffHz.roundToInt()}HZ"
            engineState.lowPassFilterEnabled -> "HOOK ARMED"
            else -> "OFF"
        }
        val reverbOn = engineState.reverb.enabled
        val speedOn = engineState.playbackSpeed != 1f || engineState.pitchSemitones != 0f || !engineState.preservePitch
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickJumpTile(
                    title = "3D Sims",
                    status = if (engineState.stage.enabled) "${engineState.stage.objects.size} OBJECTS" else "OFF",
                    on = engineState.stage.enabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.STAGE) }
                QuickJumpTile(
                    title = "Sound Mixer",
                    status = if (mixerState.enabled) "${mixerState.buses.size} BUSES · FX" else "OFF",
                    on = mixerState.enabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.MIXER) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickJumpTile(
                    title = "Spatial Audio",
                    status = if (engineState.spatialAudioEnabled) engineState.spatialMode.name else if (engineState.monoEnabled) "MONO" else "OFF",
                    on = engineState.spatialAudioEnabled || engineState.monoEnabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.SPATIAL) }
                QuickJumpTile(
                    title = "Low-Pass Filter",
                    status = lpStatus,
                    on = lpOn,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.LOW_PASS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickJumpTile(
                    title = "Dolby Atmos",
                    status = if (engineState.dolbyAtmosEnabled) if (engineState.dolbyWidthWide) "WIDE STAGE" else "BALANCED" else "OFF",
                    on = engineState.dolbyAtmosEnabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.DOLBY_ATMOS) }
                QuickJumpTile(
                    title = "8D Orbit",
                    status = if (engineState.eightDAudioEnabled) "${engineState.eightDAudioLevel}D ON" else "OFF",
                    on = engineState.eightDAudioEnabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.EIGHT_D) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickJumpTile(
                    title = "Room Reverb",
                    status = if (reverbOn) "MIX ${(engineState.reverb.mix * 100).roundToInt()}%" else "OFF",
                    on = reverbOn,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.REVERB) }
                QuickJumpTile(
                    title = "Loudness & Norm",
                    status = if (engineState.loudness.enabled || engineState.normalizationEnabled) "${engineState.normalizationProfile.targetLufs.toInt()} LUFS" else "OFF",
                    on = engineState.loudness.enabled || engineState.normalizationEnabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.NORMALIZATION) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickJumpTile(
                    title = "Speed & Pitch",
                    status = if (speedOn) String.format("%.2fx", engineState.playbackSpeed) else "1.00X",
                    on = speedOn,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.SPEED_PITCH) }
                QuickJumpTile(
                    title = "Volume Curve",
                    status = if (engineState.volumeCurve.enabled) String.format("X^%.1f", engineState.volumeCurve.exponent) else "LINEAR",
                    on = engineState.volumeCurve.enabled,
                    modifier = Modifier.weight(1f),
                ) { onNavigate(AudioLabRoute.VOLUME_CURVE) }
            }
            QuickJumpTile(
                title = "Signal Pipeline",
                status = if (engineState.bypassAllEffects || outputState.bitPerfectActive) "DIRECT PASSTHROUGH" else "INSPECT DSP CHAIN",
                on = true,
                modifier = Modifier.fillMaxWidth(),
            ) { onNavigate(AudioLabRoute.PIPELINE) }
        }
    }
}

@Composable
private fun QuickJumpTile(
    title: String,
    status: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    val dotColor by animateColorAsState(
        if (on) Color(0xFF8BE07A) else Color(0xFF5C5C63),
        tween(260),
        label = "quickTileDot",
    )
    Column(
        modifier = modifier
            .pressBounce(interaction, 0.96f)
            .clip(RoundedCornerShape(18.dp))
            .background(LabColors.Card)
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(7.dp))
            Text(status, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = LabColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BigHubCard(
    title: String,
    status: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sketch: @Composable BoxScope.() -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .pressBounce(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(26.dp))
            .background(HubCard)
            .clickable(interaction, null, onClick = onClick),
    ) {
        Box(Modifier.matchParentSize()) { sketch() }
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 18.dp)) {
            StatusLine(status, on, Modifier.fillMaxWidth(0.66f))
            Spacer(Modifier.height(30.dp))
            Text(
                text = title,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 29.sp,
                letterSpacing = (-0.03).em,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SmallHubCard(
    title: String,
    status: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sketch: @Composable BoxScope.() -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressBounce(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(20.dp))
            .background(HubCard)
            .clickable(interaction, null, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.matchParentSize()) { sketch() }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(0.62f)) {
            Text(title, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
            Text(
                text = status.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = Color(0xFF8A8A8E),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusLine(status: String, on: Boolean, modifier: Modifier = Modifier) {
    val dot by animateColorAsState(
        if (on) Color(0xFF8BE07A) else Color(0xFF5C5C63),
        tween(300),
        label = "hubStatusDot",
    )
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Text(
            text = status,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = Color(0xFF8A8A8E),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun sketchTime(moving: () -> Boolean = { true }): androidx.compose.runtime.State<Float> {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    return rememberLabTime(held, moving)
}

@Composable
private fun BoxScope.EqualizerSketch(enabled: Boolean, nodes: List<ParametricEQBand>) {
    fun band(from: Double, to: Double): Float {
        if (!enabled) return 0f
        val inBand = nodes.filter { it.enabled && it.frequency >= from && it.frequency < to }
        return if (inBand.isEmpty()) 0f else (inBand.sumOf { it.gain } / inBand.size).toFloat()
    }
    val low by animateFloatAsState(band(0.0, 250.0), spring(dampingRatio = 0.6f, stiffness = 140f), label = "skLow")
    val mid by animateFloatAsState(band(250.0, 4000.0), spring(dampingRatio = 0.6f, stiffness = 140f), label = "skMid")
    val high by animateFloatAsState(band(4000.0, 30_000.0), spring(dampingRatio = 0.6f, stiffness = 140f), label = "skHigh")
    val level = remember { LevelFollower() }
    val time = sketchTime { enabled && LabAudioTap.isLive }
    val last = remember { floatArrayOf(-1f) }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        if (t != last[0]) {
            level.update(0.016f)
            last[0] = t
        }
        val panel = size.height * 1.05f
        val origin = Offset(size.width - panel * 0.78f, size.height * 0.05f)
        rotate(-14f, Offset(origin.x + panel / 2, origin.y + panel / 2)) {
            drawRoundRect(Sketch, origin, Size(panel, panel), CornerRadius(panel * 0.2f), style = Stroke(3.5.dp.toPx()))
            listOf(low, mid, high).forEachIndexed { i, gain ->
                val x = origin.x + panel * (0.25f + i * 0.22f)
                val top = origin.y + panel * 0.16f
                val bottom = origin.y + panel * 0.84f
                drawLine(Sketch, Offset(x, top), Offset(x, bottom), 4.dp.toPx(), StrokeCap.Round)
                val bob = level.punch * 4.dp.toPx() * sin(t * 9f + i * 2f)
                val y = (top + bottom) / 2 - (gain / 12f) * (bottom - top) / 2 + bob
                drawCircle(HubCard, 11.dp.toPx(), Offset(x, y))
                drawCircle(if (enabled) Color(0xFF9A9AA0) else Sketch, 11.dp.toPx(), Offset(x, y), style = Stroke(4.dp.toPx()))
            }
        }
    }
}

@Composable
private fun BoxScope.FxSketch(active: Boolean) {
    val fontFamily = LocalAppFontFamily.current
    val measurer = rememberTextMeasurer()
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(500), label = "skFxGlow")
    val time = sketchTime { active }
    Canvas(Modifier.fillMaxSize()) {
        val style = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Light,
            fontStyle = FontStyle.Italic,
            fontSize = (size.height / density * 1.05f).sp,
            drawStyle = Stroke(width = 1.6.dp.toPx()),
        )
        val layout = measurer.measure("FX", style)
        val topLeft = Offset(size.width - layout.size.width * 0.86f, (size.height - layout.size.height) / 2f + size.height * 0.08f)
        drawText(layout, color = Sketch, topLeft = topLeft)
        if (glow > 0.01f) {
            val sweep = (time.value * 0.35f) % 1f
            val x = topLeft.x + layout.size.width * (sweep * 1.6f - 0.3f)
            drawText(
                layout,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.85f * glow), Color.Transparent),
                    startX = x - 60.dp.toPx(),
                    endX = x + 60.dp.toPx(),
                ),
                topLeft = topLeft,
            )
        }
    }
}

@Composable
private fun BoxScope.QualitySketch(settingsState: SettingsUiState) {
    val fine = when {
        settingsState.losslessAudio -> 1f
        settingsState.audioQuality.equals("Extreme", ignoreCase = true) -> 0.78f
        settingsState.audioQuality.equals("High", ignoreCase = true) -> 0.55f
        settingsState.audioQuality.equals("Medium", ignoreCase = true) -> 0.35f
        else -> 0.1f
    }
    val resolution by animateFloatAsState(fine, tween(600), label = "skQualRes")
    Canvas(Modifier.fillMaxHeight().width(120.dp).align(Alignment.CenterEnd).padding(end = 14.dp)) {
        val step = (5f - 3.6f * resolution).dp.toPx()
        val levels = (3 + 12 * resolution).roundToInt()
        var x = 0f
        while (x < size.width) {
            val p = x / size.width
            val a = (0.35f + 0.35f * sin(p * 23f) + 0.3f * sin(p * 57f + 1f)).coerceIn(0f, 1f) * (1f - p * 0.6f)
            val q = (a * levels).roundToInt() / levels.toFloat()
            val half = q * size.height * 0.32f
            drawLine(Sketch, Offset(x, size.height / 2 - half), Offset(x, size.height / 2 + half), (step * 0.55f).coerceAtLeast(1.dp.toPx()))
            x += step
        }
    }
}

@Composable
private fun BoxScope.PassSketch(plugged: Boolean) {
    val on by animateFloatAsState(if (plugged) 1f else 0.45f, tween(400), label = "skPlug")
    Canvas(Modifier.fillMaxHeight().width(72.dp).align(Alignment.CenterEnd).padding(end = 14.dp, top = 20.dp, bottom = 20.dp)) {
        val mid = size.height / 2f
        val color = Sketch.copy(alpha = on)
        val head = Size(size.width * 0.18f, size.height * 0.36f)
        drawRoundRect(color, Offset(0f, mid - head.height / 2f), head, CornerRadius(1.5.dp.toPx()), style = Stroke(1.6.dp.toPx()))
        val body = Size(size.width * 0.42f, size.height * 0.62f)
        drawRoundRect(color, Offset(head.width, mid - body.height / 2f), body, CornerRadius(4.dp.toPx()), style = Stroke(2.dp.toPx()))
        drawLine(color, Offset(head.width + body.width, mid), Offset(size.width, mid), 2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun BoxScope.TransitionSketch(active: Boolean) {
    val on by animateFloatAsState(if (active) 1f else 0.45f, tween(400), label = "skTrans")
    Canvas(Modifier.fillMaxHeight().width(56.dp).align(Alignment.CenterEnd).padding(end = 14.dp, top = 18.dp, bottom = 18.dp)) {
        val w = size.width
        val h = size.height
        val out = Path().apply { moveTo(0f, 0f); cubicTo(w * 0.5f, 0f, w * 0.5f, h, w, h) }
        val inn = Path().apply { moveTo(0f, h); cubicTo(w * 0.5f, h, w * 0.5f, 0f, w, 0f) }
        drawPath(out, Sketch.copy(alpha = on), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(inn, Sketch.copy(alpha = on), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun BoxScope.DjSketch(active: Boolean, bass: Float) {
    val on by animateFloatAsState(if (active) 1f else 0.45f, tween(400), label = "skDj")
    Canvas(Modifier.fillMaxHeight().width(56.dp).align(Alignment.CenterEnd).padding(end = 14.dp, top = 14.dp, bottom = 14.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = minOf(size.width, size.height) * 0.42f
        drawCircle(Sketch.copy(alpha = 0.4f * on), r, c, style = Stroke(2.dp.toPx()))
        drawArc(
            color = if (active) Color(0xFF8BE07A) else Sketch,
            startAngle = -90f,
            sweepAngle = if (active) (90f + bass * 250f).coerceIn(40f, 360f) else 140f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
