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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AutoEqCorrection
import com.darkxvenom.itune.audio.AutoEqEntry
import com.darkxvenom.itune.audio.AutoEqFitter
import com.darkxvenom.itune.audio.AutoEqMeasurement
import com.darkxvenom.itune.audio.AutoEqModel
import com.darkxvenom.itune.audio.AutoEqRepository
import com.darkxvenom.itune.audio.AutoEqTuning
import com.darkxvenom.itune.audio.CustomEqPreset
import com.darkxvenom.itune.audio.FilterType
import com.darkxvenom.itune.audio.LabAudioTap
import com.darkxvenom.itune.audio.LabSpectrumAnalyzer
import com.darkxvenom.itune.audio.ParametricEQ
import com.darkxvenom.itune.audio.ParametricEQBand
import com.darkxvenom.itune.audio.ResponseCurve
import com.darkxvenom.itune.audio.StudioEqPresets
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private const val GraphRangeDb = 12.0
private const val MinLog = 1.30103
private const val MaxLog = 4.30103
private val GraphFrequencies: DoubleArray = ResponseCurve.logSpaced(200)
private val SpectrumBands: DoubleArray = ResponseCurve.logSpaced(48, 24.0, 18_000.0)
private val GridFrequencies = listOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 20_000.0)
private val GridLabels = listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k")

private class EqPlot(val left: Float, val top: Float, val right: Float, val bottom: Float, val rangeDb: Double = GraphRangeDb) {
    fun x(f: Double): Float = left + ((log10(f.coerceIn(20.0, 20_000.0)) - MinLog) / (MaxLog - MinLog)).toFloat() * (right - left)
    fun frequencyAt(x: Float): Double = 10.0.pow(MinLog + ((x - left) / (right - left)).coerceIn(0f, 1f) * (MaxLog - MinLog))
    fun y(db: Double): Float = top + ((rangeDb - db) / (2 * rangeDb)).toFloat() * (bottom - top)
    fun gainAt(y: Float): Double = rangeDb - ((y - top) / (bottom - top)).coerceIn(0f, 1f) * 2 * rangeDb
}

private fun freqLabel(hz: Double): String = if (hz >= 1000) {
    val k = hz / 1000.0
    if (abs(k - k.roundToInt()) < 0.05) "${k.roundToInt()}k" else String.format("%.1fk", k)
} else {
    "${hz.roundToInt()}"
}

private fun gainLabel(db: Double): String = (if (db > 0.05) "+" else "") + String.format("%.1f dB", db)

private fun filterLabel(type: FilterType): String = when (type) {
    FilterType.PK -> "Peak"
    FilterType.LSC -> "Low Shelf"
    FilterType.HSC -> "High Shelf"
    FilterType.LPQ -> "Low Pass"
    FilterType.HPQ -> "High Pass"
}

private fun ParametricEQBand.nodeGain(): Double = when (filterType) {
    FilterType.LPQ, FilterType.HPQ -> 0.0
    else -> gain
}

private fun snapGain(db: Double): Double {
    val g = (db * 10).roundToInt() / 10.0
    return if (abs(g) < 0.35) 0.0 else g.coerceIn(-GraphRangeDb, GraphRangeDb)
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun EqualizerLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    ListenToAudio()

    // Tabs: 0 = Dotted (iTune signature Dot Curve + Faders), 1 = Graph (Parametric), 2 = Bands (Sweepable Sliders), 3 = AutoEQ
    val tabs = listOf("Dotted", "Graph", "Bands", "AutoEQ")
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedNode by rememberSaveable { mutableIntStateOf(0) }

    var showCreatePreset by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<CustomEqPreset?>(null) }

    val statusText = remember(engineState) {
        if (!engineState.eqEnabled) "Disabled (Flat)"
        else {
            val auto = engineState.autoEqCorrection?.takeIf { engineState.autoEqCorrectionEnabled }?.model
            if (auto != null) "${engineState.eqPreset} · $auto" else "Active · ${engineState.eqPreset}"
        }
    }

    val takenNames = remember(engineState.customEqPresets) {
        engineState.customEqPresets.map { it.name } + "Custom" + StudioEqPresets.BuiltIn.map { it.name }
    }

    LabSubSettingsScaffold(
        title = "Equalizer",
        backLabel = backLabel,
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
    ) {
        LabCard(padding = 10.dp) {
            LabToggleRow(
                title = "Equalizer",
                subtitle = statusText,
                checked = engineState.eqEnabled,
                onCheckedChange = AudioEngineManager::setEqualizerEnabled,
                leadingDot = true,
            )
        }
        Spacer(Modifier.height(14.dp))
        LabSegmented(options = tabs, selectedIndex = tab, onSelect = { tab = it })
        Spacer(Modifier.height(18.dp))

        val dim = animatedDim(!engineState.eqEnabled)
        Column(Modifier.fillMaxWidth().graphicsLayer { alpha = dim }) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(220, 60)) + slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { it / 8 * dir }) togetherWith fadeOut(tween(120))
                },
                label = "eqLabTab",
            ) { page ->
                Column(Modifier.fillMaxWidth()) {
                    when (page) {
                        0, 1, 2 -> {
                            PresetsBar(
                                state = engineState,
                                onPick = AudioEngineManager::applyStudioEqPreset,
                                onReset = AudioEngineManager::resetEqualizer,
                                onSave = { showCreatePreset = true },
                                onEdit = { id -> editingPreset = engineState.customEqPresets.firstOrNull { it.id == id } },
                            )
                            Spacer(Modifier.height(16.dp))
                            when (page) {
                                0 -> DottedEqSection(state = engineState)
                                1 -> EqGraphSection(
                                    nodes = engineState.eqNodes,
                                    selected = selectedNode,
                                    onSelect = { selectedNode = it },
                                    onMove = { i, f, g -> AudioEngineManager.updateEqNode(i) { it.copy(frequency = f, gain = g) } },
                                    onAdd = { f, g ->
                                        val added = AudioEngineManager.addEqNode(f, g)
                                        if (added >= 0) selectedNode = added
                                    },
                                    onUpdate = AudioEngineManager::updateEqNode,
                                    onRemove = { i ->
                                        AudioEngineManager.removeEqNode(i)
                                        selectedNode = (i - 1).coerceAtLeast(0)
                                    },
                                    canAdd = engineState.eqNodes.size < ParametricEQ.MAX_BANDS,
                                )
                                else -> EqBandsSection(
                                    nodes = engineState.eqNodes,
                                    onGain = { i, g -> AudioEngineManager.updateEqNode(i) { it.copy(gain = g) } },
                                )
                            }
                        }
                        else -> AutoEqLabTab(state = engineState)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            OutputPreampSection(state = engineState)
        }
    }

    if (showCreatePreset) {
        PresetNameDialog(
            title = "Save EQ Preset",
            subtitle = "Saves current curve & preamp",
            initialName = "",
            placeholder = "e.g. Airy Vocals",
            takenNames = takenNames,
            onConfirm = { name ->
                AudioEngineManager.saveCustomEqPreset(name)
                showCreatePreset = false
            },
            onDismiss = { showCreatePreset = false },
        )
    }

    editingPreset?.let { preset ->
        PresetNameDialog(
            title = "Edit EQ Preset",
            subtitle = "Rename or delete preset",
            initialName = preset.name,
            placeholder = "Preset name",
            takenNames = takenNames,
            onConfirm = { name ->
                AudioEngineManager.renameCustomEqPreset(preset.id, name)
                editingPreset = null
            },
            onDelete = {
                AudioEngineManager.deleteCustomEqPreset(preset.id)
                editingPreset = null
            },
            onDismiss = { editingPreset = null },
        )
    }
}

@Composable
private fun PresetsBar(
    state: AudioEngineUiState,
    onPick: (String) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val ownPicked = state.eqPresetId?.takeIf { id -> state.customEqPresets.any { it.id == id } }
    LabSectionLabel("Presets") {
        LabTextAction("Reset", Icons.Rounded.Refresh, onClick = onReset)
        if (ownPicked != null) LabTextAction("Edit", Icons.Rounded.Edit) { onEdit(ownPicked) }
        LabTextAction("Save", Icons.Rounded.Add, onClick = onSave)
    }
    val chips = buildList {
        if (state.eqPresetId == null) add(LabChip("custom", "Custom"))
        state.customEqPresets.forEach { add(LabChip(it.id, it.name, dot = Color.White)) }
        StudioEqPresets.BuiltIn.forEach { add(LabChip(it.id, it.name)) }
    }
    LabChips(
        chips = chips,
        selectedKey = state.eqPresetId ?: "custom",
        onSelect = { if (it != "custom") onPick(it) },
        onLongPress = { id -> if (state.customEqPresets.any { it.id == id }) onEdit(id) },
    )
}

// ── Tab 0: iTune Dotted EQ Preserved & Enhanced with Live Spectrum & Dot Grid ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DottedEqSection(state: AudioEngineUiState) {
    val fontFamily = LocalAppFontFamily.current
    val bandsMb = state.eqBandsMb
    val freqsHz = state.eqFrequenciesHz
    val minMb = state.eqMinMb
    val maxMb = state.eqMaxMb
    val span = (maxMb - minMb).coerceAtLeast(1).toFloat()
    var activeBandIdx by remember { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current

    val analyzer = remember { LabSpectrumAnalyzer(SpectrumBands) }
    val onScreen = rememberOnScreen()
    val paused = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(paused) { LabAudioTap.isLive || analyzer.levels.any { it > -89f } }
    val lastSpectrumTime = remember { floatArrayOf(-1f) }

    LabSectionLabel("Interactive Dot Curve")
    LabCard(padding = 14.dp) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("5-Band Dotted Spline", fontFamily = fontFamily, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            val statusText = if (activeBandIdx in bandsMb.indices) {
                "%+.1f dB".format(bandsMb[activeBandIdx] / 100f)
            } else {
                "Drag any dot"
            }
            Text(
                text = statusText,
                fontFamily = fontFamily,
                color = if (state.eqEnabled) Color(0xFF8BE07A) else LabColors.Secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(LabColors.Stage)
                .border(1.dp, LabColors.StageLine, RoundedCornerShape(18.dp))
                .trackOnScreen(onScreen)
                .pointerInput(bandsMb.size, minMb, maxMb) {
                    val count = bandsMb.size.coerceAtLeast(2)
                    val padH = 20.dp.toPx()
                    val padV = 18.dp.toPx()
                    fun handlePoint(pos: Offset) {
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                        val relX = ((pos.x - padH) / usableW).coerceIn(0f, 1f)
                        val idx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        activeBandIdx = idx
                        val relY = 1f - ((pos.y - padV) / usableH).coerceIn(0f, 1f)
                        val nextMb = (minMb + relY * span).roundToInt().coerceIn(minMb, maxMb)
                        val snappedMb = if (abs(nextMb) < 40) 0 else nextMb
                        if (snappedMb == 0 && bandsMb.getOrElse(idx) { 0 } != 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        AudioEngineManager.setEqualizerBandLevel(idx, snappedMb)
                    }
                    detectTapGestures { offset -> handlePoint(offset) }
                }
                .pointerInput(bandsMb.size, minMb, maxMb) {
                    val count = bandsMb.size.coerceAtLeast(2)
                    val padH = 20.dp.toPx()
                    val padV = 18.dp.toPx()
                    fun handleDrag(pos: Offset) {
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                        val relX = ((pos.x - padH) / usableW).coerceIn(0f, 1f)
                        val idx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        activeBandIdx = idx
                        val relY = 1f - ((pos.y - padV) / usableH).coerceIn(0f, 1f)
                        val nextMb = (minMb + relY * span).roundToInt().coerceIn(minMb, maxMb)
                        val snappedMb = if (abs(nextMb) < 40) 0 else nextMb
                        AudioEngineManager.setEqualizerBandLevel(idx, snappedMb)
                    }
                    detectDragGestures(
                        onDragStart = { offset ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            handleDrag(offset)
                        },
                        onDragEnd = { activeBandIdx = -1 },
                        onDragCancel = { activeBandIdx = -1 },
                        onDrag = { change, _ ->
                            change.consume()
                            handleDrag(change.position)
                        },
                    )
                },
        ) {
            val padH = 20.dp.toPx()
            val padV = 18.dp.toPx()
            val w = (size.width - padH * 2f).coerceAtLeast(1f)
            val h = (size.height - padV * 2f).coerceAtLeast(1f)

            // Signature dotted background matrix + 0 dB center line
            val dotCols = 17
            val dotRows = 7
            for (r in 0 until dotRows) {
                val dy = padV + h * (r.toFloat() / (dotRows - 1))
                for (c in 0 until dotCols) {
                    val dx = padH + w * (c.toFloat() / (dotCols - 1))
                    drawCircle(
                        color = Color.White.copy(alpha = if (r == dotRows / 2) 0.14f else 0.06f),
                        radius = 1.2.dp.toPx(),
                        center = Offset(dx, dy),
                    )
                }
            }
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(padH, padV + h * 0.5f),
                end = Offset(size.width - padH, padV + h * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )

            // Live FFT spectrum glow behind the dotted curve
            val t = time.value
            if (t != lastSpectrumTime[0]) {
                lastSpectrumTime[0] = t
                analyzer.update()
            }
            drawSpectrum(EqPlot(padH, padV, size.width - padH, padV + h), analyzer.levels)

            val count = bandsMb.size.coerceAtLeast(1)
            val pts = bandsMb.mapIndexed { idx, mb ->
                val x = if (count > 1) padH + w * (idx.toFloat() / (count - 1)) else size.width / 2f
                val fracY = ((mb - minMb) / span).coerceIn(0f, 1f)
                val y = padV + h * (1f - fracY)
                Offset(x, y)
            }

            if (pts.size >= 2) {
                val curvePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(pts.last().x, padV + h)
                    lineTo(pts.first().x, padV + h)
                    close()
                }
                val lineColor = if (state.eqEnabled) Color.White else Color.White.copy(alpha = 0.45f)
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                        startY = padV,
                        endY = padV + h,
                    ),
                )
                drawPath(
                    path = curvePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            pts.forEachIndexed { idx, pt ->
                val isDraggingThis = activeBandIdx == idx
                val dotColor = if (state.eqEnabled) LabColors.node(idx) else LabColors.Faint
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(pt.x, padV),
                    end = Offset(pt.x, padV + h),
                    strokeWidth = 0.8.dp.toPx(),
                )
                if (isDraggingThis) {
                    drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 15.dp.toPx(), center = pt)
                }
                drawCircle(color = Color.Black, radius = if (isDraggingThis) 9.dp.toPx() else 7.5.dp.toPx(), center = pt)
                drawCircle(color = if (isDraggingThis) Color(0xFF8BE07A) else dotColor, radius = if (isDraggingThis) 6.5.dp.toPx() else 5.dp.toPx(), center = pt)
                if (isDraggingThis) {
                    drawCircle(color = Color.White, radius = 9.dp.toPx(), center = pt, style = Stroke(1.4.dp.toPx()))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            freqsHz.forEach { hz ->
                val txt = if (hz >= 1000) "${hz / 1000}k" else "$hz"
                Text(txt, fontFamily = fontFamily, color = LabColors.Secondary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    LabPanel {
        Text(
            "FREQUENCY BAND FADERS",
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            color = LabColors.Secondary,
        )
        bandsMb.forEachIndexed { index, levelMb ->
            val hz = freqsHz.getOrNull(index) ?: 0
            val label = if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"
            val frac = ((levelMb - minMb) / span).coerceIn(0f, 1f)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(LabColors.node(index)))
                Spacer(Modifier.width(8.dp))
                Text(label, fontFamily = fontFamily, color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(52.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .pointerInput(index, minMb, maxMb) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val nextMb = (minMb + (offset.x / w).coerceIn(0f, 1f) * span).roundToInt()
                                AudioEngineManager.setEqualizerBandLevel(index, nextMb)
                            }
                        }
                        .pointerInput(index, minMb, maxMb) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val nextMb = (minMb + (change.position.x / w).coerceIn(0f, 1f) * span).roundToInt()
                                AudioEngineManager.setEqualizerBandLevel(index, nextMb)
                            }
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)))
                    Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(CircleShape).background(LabColors.node(index)))
                }
                Text(
                    text = "%+.1f".format(levelMb / 100f),
                    fontFamily = fontFamily,
                    color = if (levelMb == 0) LabColors.Secondary else Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(42.dp).padding(start = 8.dp),
                )
            }
        }
    }
}

// ── Tab 1: Parametric Graph Editor (Double-tap to add, Filter Type, Frequency, Gain, Q) ──

@Composable
private fun EqGraphSection(
    nodes: List<ParametricEQBand>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (index: Int, frequency: Double, gain: Double) -> Unit,
    onAdd: (frequency: Double, gain: Double) -> Unit,
    onUpdate: (index: Int, transform: (ParametricEQBand) -> ParametricEQBand) -> Unit,
    onRemove: (Int) -> Unit,
    canAdd: Boolean,
) {
    val fontFamily = LocalAppFontFamily.current
    val index = selected.coerceIn(0, (nodes.size - 1).coerceAtLeast(0))
    LabSectionLabel("Graph Editor")
    LabCard(padding = 12.dp) {
        val node = nodes.getOrNull(index)
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "FREQUENCY RESPONSE",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 1.2.sp,
                color = LabColors.Secondary,
                modifier = Modifier.weight(1f),
            )
            if (node != null) {
                Text(
                    "${freqLabel(node.frequency)} · ${gainLabel(node.nodeGain())}",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = LabColors.node(index),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        EqParametricGraph(nodes = nodes, selected = index, onSelect = onSelect, onMove = onMove, onAdd = onAdd)
        Spacer(Modifier.height(10.dp))
        Text(
            "Drag any dot to shape frequency & gain · Double-tap graph to add a band",
            fontFamily = fontFamily,
            fontSize = 12.sp,
            color = LabColors.Faint,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
    Spacer(Modifier.height(12.dp))

    val order = nodes.indices.sortedBy { nodes[it].frequency }
    LabChips(
        chips = order.map { LabChip(it.toString(), freqLabel(nodes[it].frequency), LabColors.node(it)) },
        selectedKey = index.toString(),
        onSelect = { onSelect(it.toInt()) },
        trailing = {
            if (canAdd) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LabColors.Chip)
                        .clickable { onAdd(freeFrequency(nodes), 0.0) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add band", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        },
    )
    Spacer(Modifier.height(12.dp))

    val node = nodes.getOrNull(index) ?: return
    NodeDetailCard(
        node = node,
        color = LabColors.node(index),
        canRemove = nodes.size > 1,
        onUpdate = { onUpdate(index, it) },
        onRemove = { onRemove(index) },
    )
}

private fun freeFrequency(nodes: List<ParametricEQBand>): Double {
    val logs = (nodes.map { log10(it.frequency.coerceIn(20.0, 20_000.0)) } + MinLog + MaxLog).sorted()
    var best = 3.0
    var widest = -1.0
    for (i in 0 until logs.size - 1) {
        val gap = logs[i + 1] - logs[i]
        if (gap > widest) {
            widest = gap
            best = (logs[i] + logs[i + 1]) / 2
        }
    }
    return 10.0.pow(best).roundToInt().toDouble()
}

@Composable
private fun EqParametricGraph(
    nodes: List<ParametricEQBand>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (index: Int, frequency: Double, gain: Double) -> Unit,
    onAdd: (frequency: Double, gain: Double) -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val curve = remember { ResponseCurve(GraphFrequencies) }
    val perNode = remember(nodes) {
        nodes.map { n -> DoubleArray(GraphFrequencies.size).also { if (n.enabled) curve.accumulate(n, it) } }
    }
    val total = remember(perNode) {
        DoubleArray(GraphFrequencies.size).also { sum -> perNode.forEach { r -> for (i in sum.indices) sum[i] += r[i] } }
    }
    val analyzer = remember { LabSpectrumAnalyzer(SpectrumBands) }
    val onScreen = rememberOnScreen()
    val paused = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(paused) { LabAudioTap.isLive || analyzer.levels.any { it > -89f } }
    val lastSpectrumTime = remember { floatArrayOf(-1f) }

    val currentNodes by rememberUpdatedState(nodes)
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnAdd by rememberUpdatedState(onAdd)
    var dragging by remember { mutableIntStateOf(-1) }
    val selectedPulse by animateFloatAsState(if (dragging >= 0) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "eqGraphDrag")
    val labelStyle = TextStyle(fontFamily = fontFamily, fontSize = 10.sp, color = LabColors.Faint)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LabColors.Stage)
            .border(1.dp, LabColors.StageLine, RoundedCornerShape(18.dp))
            .trackOnScreen(onScreen)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { pos ->
                        val plot = EqPlot(30.dp.toPx(), 10.dp.toPx(), size.width - 10.dp.toPx(), size.height - 24.dp.toPx())
                        val hit = nearestNode(currentNodes, plot, pos, 44.dp.toPx())
                        if (hit >= 0) currentOnSelect(hit)
                    },
                    onDoubleTap = { pos ->
                        val plot = EqPlot(30.dp.toPx(), 10.dp.toPx(), size.width - 10.dp.toPx(), size.height - 24.dp.toPx())
                        if (nearestNode(currentNodes, plot, pos, 30.dp.toPx()) < 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnAdd(plot.frequencyAt(pos.x).roundToInt().toDouble(), snapGain(plot.gainAt(pos.y)))
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val plot = EqPlot(30.dp.toPx(), 10.dp.toPx(), size.width - 10.dp.toPx(), size.height - 24.dp.toPx())
                    val hit = nearestNode(currentNodes, plot, down.position, 30.dp.toPx())
                    if (hit < 0) return@awaitEachGesture
                    down.consume()
                    currentOnSelect(hit)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dragging = hit
                    val grabbed = currentNodes[hit]
                    val dx = down.position.x - plot.x(grabbed.frequency)
                    val dy = down.position.y - plot.y(grabbed.nodeGain())
                    var wasZero = abs(grabbed.nodeGain()) < 0.05
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            val f = plot.frequencyAt(change.position.x - dx).roundToInt().toDouble()
                            val g = snapGain(plot.gainAt(change.position.y - dy))
                            val isZero = g == 0.0
                            if (isZero && !wasZero) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            wasZero = isZero
                            currentOnMove(hit, f, g)
                        }
                    } finally {
                        dragging = -1
                    }
                }
            },
    ) {
        val plot = EqPlot(30.dp.toPx(), 10.dp.toPx(), size.width - 10.dp.toPx(), size.height - 24.dp.toPx())
        drawGrid(plot, measurer, labelStyle)

        val t = time.value
        if (t != lastSpectrumTime[0]) {
            lastSpectrumTime[0] = t
            analyzer.update()
        }
        drawSpectrum(plot, analyzer.levels)

        clipRect(plot.left, plot.top, plot.right, plot.bottom) {
            val zero = plot.y(0.0)
            perNode.forEachIndexed { i, response ->
                if (!nodes[i].enabled) return@forEachIndexed
                val color = LabColors.node(i)
                val emphasis = if (i == selected) 1f else 0.55f
                val path = curvePath(plot, response)
                val fill = Path().apply {
                    addPath(path)
                    lineTo(plot.right, zero)
                    lineTo(plot.left, zero)
                    close()
                }
                drawPath(fill, color.copy(alpha = 0.16f * emphasis))
                drawPath(path, color.copy(alpha = 0.75f * emphasis), style = Stroke(width = 1.2.dp.toPx()))
            }
            drawPath(
                curvePath(plot, total),
                Color.White,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        nodes.forEachIndexed { i, n ->
            val center = Offset(plot.x(n.frequency), plot.y(n.nodeGain().coerceIn(-GraphRangeDb, GraphRangeDb)))
            val color = if (n.enabled) LabColors.node(i) else LabColors.Faint
            val isSelected = i == selected
            val r = (if (isSelected) 8.5.dp else 6.5.dp).toPx() + if (isSelected) 3.dp.toPx() * selectedPulse else 0f
            if (isSelected) {
                drawCircle(color.copy(alpha = 0.18f + 0.1f * selectedPulse), r * 2.1f, center)
            }
            drawCircle(Color.Black, r + 2.dp.toPx(), center)
            drawCircle(color, r, center)
            if (isSelected) drawCircle(Color.White, r + 2.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
        }
    }
}

private fun nearestNode(nodes: List<ParametricEQBand>, plot: EqPlot, pos: Offset, radius: Float): Int {
    var best = -1
    var bestD = radius
    nodes.forEachIndexed { i, n ->
        val d = hypot(pos.x - plot.x(n.frequency), pos.y - plot.y(n.nodeGain().coerceIn(-GraphRangeDb, GraphRangeDb)))
        if (d < bestD) {
            bestD = d
            best = i
        }
    }
    return best
}

private fun curvePath(plot: EqPlot, response: DoubleArray, frequencies: DoubleArray = GraphFrequencies): Path {
    val path = Path()
    for (i in frequencies.indices) {
        val x = plot.x(frequencies[i])
        val y = plot.y(response[i])
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    return path
}

private fun DrawScope.drawGrid(
    plot: EqPlot,
    measurer: TextMeasurer,
    style: TextStyle,
    yLabels: List<Pair<Double, String>> = listOf(12.0 to "+12", 6.0 to "+6", 0.0 to "0", -6.0 to "-6", -12.0 to "-12"),
) {
    val line = Color.White.copy(alpha = 0.06f)
    yLabels.forEach { (db, label) ->
        val y = plot.y(db)
        drawLine(if (db == 0.0) Color.White.copy(alpha = 0.16f) else line, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        val layout = measurer.measure(label, style)
        drawText(layout, topLeft = Offset(plot.left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f))
    }
    GridFrequencies.forEachIndexed { i, f ->
        val x = plot.x(f)
        drawLine(line, Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
        val layout = measurer.measure(GridLabels[i], style)
        val lx = (x - layout.size.width / 2f).coerceIn(plot.left - 4.dp.toPx(), plot.right - layout.size.width.toFloat())
        drawText(layout, topLeft = Offset(lx, plot.bottom + 6.dp.toPx()))
    }
}

private fun DrawScope.drawSpectrum(plot: EqPlot, levels: FloatArray) {
    val height = (plot.bottom - plot.top) * 0.55f
    val path = Path()
    var any = false
    for (i in levels.indices) {
        val v = ((levels[i] + 78f) / 66f).coerceIn(0f, 1f)
        if (v > 0.01f) any = true
        val x = plot.x(SpectrumBands[i])
        val y = plot.bottom - v * height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (!any) return
    val stroke = Path().apply { addPath(path) }
    path.lineTo(plot.right, plot.bottom)
    path.lineTo(plot.left, plot.bottom)
    path.close()
    drawPath(
        path,
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.01f)),
            startY = plot.bottom - height,
            endY = plot.bottom,
        ),
    )
    drawPath(stroke, Color.White.copy(alpha = 0.12f), style = Stroke(1.dp.toPx()))
}

@Composable
private fun NodeDetailCard(
    node: ParametricEQBand,
    color: Color,
    canRemove: Boolean,
    onUpdate: ((ParametricEQBand) -> ParametricEQBand) -> Unit,
    onRemove: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${freqLabel(node.frequency)} Band",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = Color.White,
                )
                Text(
                    "${filterLabel(node.filterType)} · Q ${String.format("%.1f", node.q)}" +
                        if (node.filterType == FilterType.LPQ || node.filterType == FilterType.HPQ) "" else " · ${gainLabel(node.gain)}",
                    fontFamily = fontFamily,
                    fontSize = 12.5.sp,
                    color = LabColors.Secondary,
                )
            }
            com.darkxvenom.itune.ui.settings.AppleGlassSwitch(
                checked = node.enabled,
                onCheckedChange = { on -> onUpdate { it.copy(enabled = on) } },
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FilterType.LSC, FilterType.PK, FilterType.HSC).forEach { type ->
                val picked = node.filterType == type
                val bg by animateColorAsState(if (picked) Color(0xFFD1D1D6) else Color.Black, tween(160), label = "fltBg")
                val fg by animateColorAsState(if (picked) Color.Black else Color.White, tween(160), label = "fltFg")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(1.dp, if (picked) Color.Transparent else LabColors.StageLine, RoundedCornerShape(14.dp))
                        .clickable {
                            onUpdate {
                                it.copy(filterType = type, q = if (type == FilterType.PK) it.q else 0.7)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(filterLabel(type), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = fg)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        LabSlider(
            label = "Gain",
            valueText = gainLabel(node.gain),
            value = node.gain.toFloat(),
            onValueChange = { v -> onUpdate { it.copy(gain = snapGain(v.toDouble())) } },
            valueRange = -GraphRangeDb.toFloat()..GraphRangeDb.toFloat(),
        )
        LabSlider(
            label = "Frequency",
            valueText = if (node.frequency >= 1000) String.format("%.2f kHz", node.frequency / 1000) else "${node.frequency.roundToInt()} Hz",
            value = log10(node.frequency.coerceIn(20.0, 20_000.0)).toFloat(),
            onValueChange = { v -> onUpdate { it.copy(frequency = 10.0.pow(v.toDouble()).roundToInt().toDouble()) } },
            valueRange = MinLog.toFloat()..MaxLog.toFloat(),
        )
        LabSlider(
            label = "Q Factor",
            valueText = String.format("%.2f", node.q),
            value = log10(node.q.coerceIn(0.1, 10.0)).toFloat(),
            onValueChange = { v -> onUpdate { it.copy(q = (10.0.pow(v.toDouble()) * 100).roundToInt() / 100.0) } },
            valueRange = -1f..1f,
        )
        if (canRemove) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LabColors.Row)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Text("Remove Band", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color(0xFFFF8A80))
            }
        }
    }
}

// ── Tab 2: Sweepable Vertical Band Sliders (One finger sweep sculpts the curve) ──

@Composable
private fun EqBandsSection(
    nodes: List<ParametricEQBand>,
    onGain: (index: Int, gain: Double) -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val columns = remember(nodes) {
        nodes.indices.filter { nodes[it].filterType != FilterType.LPQ && nodes[it].filterType != FilterType.HPQ }
            .sortedBy { nodes[it].frequency }
    }
    val currentNodes by rememberUpdatedState(nodes)
    val currentColumns by rememberUpdatedState(columns)
    val currentOnGain by rememberUpdatedState(onGain)
    var active by remember { mutableIntStateOf(-1) }

    val valueStyle = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = LabColors.Secondary)
    val freqStyle = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = LabColors.Faint)

    LabSectionLabel("Sweep Band Sliders")
    LabCard(padding = 12.dp) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(LabColors.Stage)
                .border(1.dp, LabColors.StageLine, RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val top = 30.dp.toPx()
                        val bottom = size.height - 30.dp.toPx()
                        val cols = currentColumns
                        if (cols.isEmpty()) return@awaitEachGesture
                        val colWidth = size.width / cols.size.toFloat()
                        fun columnAt(x: Float) = (x / colWidth).toInt().coerceIn(0, cols.size - 1)
                        fun gainAt(y: Float): Double {
                            val g = GraphRangeDb - ((y - top) / (bottom - top)).coerceIn(0f, 1f) * 2 * GraphRangeDb
                            val r = (g * 2).roundToInt() / 2.0
                            return if (abs(r) < 0.5) 0.0 else r
                        }
                        var lastCol = columnAt(down.position.x)
                        var lastGain = gainAt(down.position.y)
                        active = lastCol
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnGain(cols[lastCol], lastGain)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                val col = columnAt(change.position.x)
                                val gain = gainAt(change.position.y)
                                if (col != lastCol) {
                                    val dir = if (col > lastCol) 1 else -1
                                    var c = lastCol + dir
                                    while (c != col) {
                                        val t = (c - lastCol).toDouble() / (col - lastCol)
                                        currentOnGain(cols[c], ((lastGain + (gain - lastGain) * t) * 2).roundToInt() / 2.0)
                                        c += dir
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (currentNodes[cols[col]].gain != gain) currentOnGain(cols[col], gain)
                                lastCol = col
                                lastGain = gain
                                active = col
                            }
                        } finally {
                            active = -1
                        }
                    }
                },
        ) {
            if (columns.isEmpty()) return@Canvas
            val top = 30.dp.toPx()
            val bottom = size.height - 30.dp.toPx()
            val colWidth = size.width / columns.size
            fun y(db: Double) = top + ((GraphRangeDb - db) / (2 * GraphRangeDb)).toFloat() * (bottom - top)
            val zero = y(0.0)

            drawLine(
                Color.White.copy(alpha = 0.14f),
                Offset(10.dp.toPx(), zero),
                Offset(size.width - 10.dp.toPx(), zero),
                1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
            )

            val points = columns.mapIndexed { c, i -> Offset(colWidth * (c + 0.5f), y(nodes[i].gain)) }
            if (points.size > 1) {
                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (k in 0 until points.size - 1) {
                        val p0 = points[(k - 1).coerceAtLeast(0)]
                        val p1 = points[k]
                        val p2 = points[k + 1]
                        val p3 = points[(k + 2).coerceAtMost(points.size - 1)]
                        cubicTo(
                            p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                            p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                            p2.x, p2.y,
                        )
                    }
                }
                drawPath(path, Color.White.copy(alpha = 0.28f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }

            val trackWidth = 4.dp.toPx()
            columns.forEachIndexed { c, i ->
                val node = nodes[i]
                val cx = colWidth * (c + 0.5f)
                val isActive = c == active
                val color = if (node.enabled) LabColors.node(i) else LabColors.Faint
                drawRoundRect(
                    Color.White.copy(alpha = 0.08f),
                    Offset(cx - trackWidth / 2, top),
                    Size(trackWidth, bottom - top),
                    CornerRadius(trackWidth / 2),
                )
                val gy = y(node.gain)
                drawRoundRect(
                    color.copy(alpha = if (node.enabled) 0.9f else 0.4f),
                    Offset(cx - trackWidth / 2, minOf(gy, zero)),
                    Size(trackWidth, abs(gy - zero)),
                    CornerRadius(trackWidth / 2),
                )
                val thumbW = (if (isActive) 28.dp else 24.dp).toPx()
                val thumbH = (if (isActive) 14.dp else 12.dp).toPx()
                drawRoundRect(Color.White, Offset(cx - thumbW / 2, gy - thumbH / 2), Size(thumbW, thumbH), CornerRadius(thumbH / 2))

                val valStr = (if (node.gain > 0) "+" else "") +
                    if (node.gain == node.gain.roundToInt().toDouble()) node.gain.roundToInt().toString()
                    else String.format("%.1f", node.gain)
                val value = measurer.measure(valStr, if (isActive) valueStyle.copy(color = Color.White) else valueStyle)
                drawText(value, topLeft = Offset(cx - value.size.width / 2f, top - value.size.height - 8.dp.toPx()))
                val freq = measurer.measure(freqLabel(node.frequency), freqStyle)
                drawText(freq, topLeft = Offset(cx - freq.size.width / 2f, bottom + 9.dp.toPx()))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Slide across columns in one sweep to sculpt the response curve",
            fontFamily = fontFamily,
            fontSize = 12.sp,
            color = LabColors.Faint,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

// ── Tab 3: AutoEQ Headphone Correction ──

private val OriginalColor = Color(0xFF6B9BF2)
private val CorrectedColor = Color(0xFFF28BA8)
private val TargetColor = Color(0xFF9A9AA0)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AutoEqLabTab(state: AudioEngineUiState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontFamily = LocalAppFontFamily.current

    var models by remember { mutableStateOf<List<AutoEqModel>>(emptyList()) }
    var loadingIndex by remember { mutableStateOf(true) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var measurement by remember { mutableStateOf<AutoEqMeasurement?>(null) }

    val correction = state.autoEqCorrection

    LaunchedEffect(Unit) {
        loadingIndex = true
        errorMessage = null
        runCatching { AutoEqRepository.models(context) }
            .onSuccess { models = it }
            .onFailure { errorMessage = it.message ?: "Failed to load AutoEQ database" }
        loadingIndex = false
    }

    LaunchedEffect(correction?.path) {
        val corr = correction ?: return@LaunchedEffect
        if (measurement?.entry?.path == corr.path) return@LaunchedEffect
        val entry = AutoEqEntry(corr.model, corr.source, corr.rig, corr.path, corr.form)
        runCatching { AutoEqRepository.measurement(context, entry) }
            .onSuccess { measurement = it }
    }

    fun pickEntry(entry: AutoEqEntry) {
        scope.launch {
            busyMessage = entry.path
            errorMessage = null
            runCatching {
                val m = AutoEqRepository.measurement(context, entry)
                measurement = m
                val tuning = AutoEqTuning()
                val fit = withContext(Dispatchers.Default) { AutoEqFitter.correction(m, tuning) }
                AudioEngineManager.setAutoEqCorrection(
                    AutoEqCorrection(
                        model = entry.name,
                        source = entry.source,
                        rig = entry.rig,
                        path = entry.path,
                        form = entry.form,
                        tuning = tuning,
                        filters = fit.bands,
                        preamp = fit.preamp,
                    ),
                )
            }.onFailure {
                errorMessage = it.message ?: "Could not fetch headphone profile"
            }
            busyMessage = null
        }
    }

    fun updateTuning(transform: (AutoEqTuning) -> AutoEqTuning) {
        val cur = correction ?: return
        val m = measurement ?: return
        if (m.entry.path != cur.path) return
        val nextTuning = transform(cur.tuning)
        scope.launch {
            busyMessage = "fit"
            val fit = withContext(Dispatchers.Default) { AutoEqFitter.correction(m, nextTuning) }
            AudioEngineManager.setAutoEqCorrection(
                cur.copy(tuning = nextTuning, filters = fit.bands, preamp = fit.preamp),
            )
            busyMessage = null
        }
    }

    LabSectionLabel("Headphone Correction")
    LabCard(padding = 12.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "RESPONSE",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 1.2.sp,
                color = LabColors.Secondary,
                modifier = Modifier.weight(1f),
            )
            LegendDot(OriginalColor, "Raw")
            Spacer(Modifier.width(10.dp))
            LegendDot(TargetColor, "Target")
            Spacer(Modifier.width(10.dp))
            LegendDot(CorrectedColor, "Fitted")
        }
        Spacer(Modifier.height(8.dp))
        AutoEqResponseGraph(
            measurement = measurement.takeIf { correction != null && it?.entry?.path == correction.path },
            correction = correction,
        )
    }

    if (correction != null) {
        Spacer(Modifier.height(12.dp))
        val canTune = measurement?.entry?.path == correction.path
        val tuning = correction.tuning
        LabCard(padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2C2C2E)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(correction.model, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 16.5.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull("by ${correction.source}", correction.rig, "${correction.filters.size} filters").joinToString(" · "),
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        color = LabColors.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busyMessage == "fit") {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            LabToggleRow(
                title = "Apply Correction",
                checked = state.autoEqCorrectionEnabled,
                onCheckedChange = AudioEngineManager::setAutoEqCorrectionEnabled,
            )
            Spacer(Modifier.height(10.dp))
            Column(Modifier.graphicsLayer { alpha = if (canTune) 1f else 0.45f }) {
                LabSectionLabel("Filter Bands")
                LabChips(
                    chips = AutoEqTuning.BandChoices.map { LabChip(it.toString(), "$it bands") },
                    selectedKey = tuning.bands.toString(),
                    onSelect = { key -> if (canTune) updateTuning { it.copy(bands = key.toInt()) } },
                )
                Spacer(Modifier.height(10.dp))
                LabSectionLabel("Correct Up To")
                LabChips(
                    chips = AutoEqTuning.MaxHzChoices.map { LabChip(it.toString(), "${it / 1000} kHz") },
                    selectedKey = tuning.maxHz.toString(),
                    onSelect = { key -> if (canTune) updateTuning { it.copy(maxHz = key.toInt()) } },
                )
                Spacer(Modifier.height(10.dp))
                LabSlider(
                    label = "Bass Shelf",
                    valueText = (if (tuning.bassDb > 0) "+" else "") + String.format("%.0f dB", tuning.bassDb),
                    value = tuning.bassDb.toFloat(),
                    onValueChange = { v -> if (canTune) updateTuning { it.copy(bassDb = Math.round(v).toDouble()) } },
                    valueRange = -6f..6f,
                    enabled = canTune,
                )
                LabSlider(
                    label = "Treble Tilt",
                    valueText = (if (tuning.tiltDbPerOctave > 0) "+" else "") + String.format("%.1f dB/oct", tuning.tiltDbPerOctave),
                    value = tuning.tiltDbPerOctave.toFloat(),
                    onValueChange = { v -> if (canTune) updateTuning { it.copy(tiltDbPerOctave = Math.round(v * 10) / 10.0) } },
                    valueRange = -1f..1f,
                    enabled = canTune,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row {
                if (!tuning.isDefault) {
                    LabTextAction("Use AutoEQ Fit", Icons.Rounded.Refresh, enabled = canTune) { updateTuning { AutoEqTuning() } }
                }
                Spacer(Modifier.weight(1f))
                LabTextAction("Remove", Icons.Rounded.Close) { AudioEngineManager.setAutoEqCorrection(null) }
            }
        }
    }

    AnimatedVisibility(errorMessage != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Text(errorMessage.orEmpty(), fontFamily = fontFamily, fontSize = 13.sp, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 10.dp, start = 6.dp))
    }

    Spacer(Modifier.height(14.dp))
    LabSectionLabel("Headphone Database") {
        LabTextAction("Refresh", Icons.Rounded.Refresh, busy = loadingIndex) {
            scope.launch {
                loadingIndex = true
                errorMessage = null
                runCatching { AutoEqRepository.models(context, refresh = true) }
                    .onSuccess { models = it }
                    .onFailure { errorMessage = it.message ?: "Refresh failed" }
                loadingIndex = false
            }
        }
    }
    LabCard(padding = 12.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LabColors.Stage)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = LabColors.Secondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search Sony, Sennheiser, AirPods, Moondrop...", fontFamily = fontFamily, fontSize = 13.5.sp, color = LabColors.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = LabColors.Secondary, modifier = Modifier.size(18.dp).clickable { query = "" })
            }
        }
        Spacer(Modifier.height(10.dp))
        val results = remember(models, query) { AutoEqRepository.search(models, query).take(40) }
        if (loadingIndex) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        } else if (results.isEmpty()) {
            Text("No headphones matched.", fontFamily = fontFamily, fontSize = 13.sp, color = LabColors.Secondary, modifier = Modifier.padding(10.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                results.forEach { model ->
                    val entry = model.entries.first()
                    val selected = correction?.path == entry.path
                    val isBusy = busyMessage == entry.path
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) LabColors.RowSelected else LabColors.Row)
                            .clickable { pickEntry(entry) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(model.name, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.sourceLabel, fontFamily = fontFamily, fontSize = 11.5.sp, color = LabColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isBusy) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontFamily = LocalAppFontFamily.current, fontSize = 11.sp, color = LabColors.Secondary)
    }
}

@Composable
private fun AutoEqResponseGraph(measurement: AutoEqMeasurement?, correction: AutoEqCorrection?) {
    val fontFamily = LocalAppFontFamily.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val style = TextStyle(fontFamily = fontFamily, fontSize = 10.sp, color = LabColors.Faint)
    val appear by animateFloatAsState(if (measurement != null) 1f else 0f, tween(600), label = "autoEqAppear")

    val curves = remember(measurement, correction) {
        if (measurement == null || correction == null) return@remember null
        val f = measurement.frequencies
        val response = ResponseCurve(f).response(correction.filters)
        val target = AutoEqFitter.tunedTarget(measurement, correction.tuning)
        val corrected = DoubleArray(f.size) { measurement.raw[it] + response[it] }
        fun mid(a: DoubleArray) = f.indices.filter { f[it] in 300.0..3000.0 }.map { a[it] }.average()
        val offRaw = mid(target) - mid(measurement.raw)
        val offCorrected = mid(target) - mid(corrected)
        val raw = DoubleArray(f.size) { measurement.raw[it] + offRaw }
        val cor = DoubleArray(f.size) { corrected[it] + offCorrected }
        val all = raw + target + cor
        val lo = floor((all.minOrNull() ?: -10.0) / 5) * 5 - 5
        val hi = ceil((all.maxOrNull() ?: 10.0) / 5) * 5 + 5
        Triple(Triple(raw, target, cor), lo, hi)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LabColors.Stage)
            .border(1.dp, LabColors.StageLine, RoundedCornerShape(18.dp)),
    ) {
        val data = curves
        val lo = data?.second ?: -15.0
        val hi = data?.third ?: 15.0
        val range = (hi - lo) / 2
        val centre = (hi + lo) / 2
        val plot = EqPlot(left = 30.dp.toPx(), top = 10.dp.toPx(), right = size.width - 10.dp.toPx(), bottom = size.height - 24.dp.toPx(), rangeDb = range)
        val step = if (range > 20) 10.0 else 5.0
        val labels = generateSequence(ceil(lo / step) * step) { it + step }.takeWhile { it <= hi }
            .map { (it - centre) to it.toInt().toString() }.toList()
        drawGrid(plot, measurer, style, labels)
        if (data == null) return@Canvas
        val (raw, target, cor) = data.first
        val f = measurement!!.frequencies
        fun shifted(a: DoubleArray) = DoubleArray(a.size) { a[it] - centre }
        clipRect(plot.left, plot.top, plot.left + (plot.right - plot.left) * appear, plot.bottom) {
            drawPath(curvePath(plot, shifted(target), f), TargetColor, style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            drawPath(curvePath(plot, shifted(raw), f), OriginalColor, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            drawPath(curvePath(plot, shifted(cor), f), CorrectedColor, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
    if (measurement == null) {
        Text(
            text = if (correction == null) "Pick your headphones below to load response curve" else "Loading ${correction.model}...",
            fontFamily = fontFamily,
            fontSize = 12.sp,
            color = LabColors.Faint,
            modifier = Modifier.padding(top = 10.dp, start = 6.dp),
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun OutputPreampSection(state: AudioEngineUiState) {
    val headroom = remember(state) { AudioEngineManager.autoHeadroomDb(state) }
    LabSectionLabel("Output & Headroom")
    LabCard(padding = 16.dp) {
        LabSlider(
            label = "Preamp",
            valueText = (if (state.eqPreampDb > 0) "+" else "") + String.format("%.1f dB", state.eqPreampDb),
            value = state.eqPreampDb.toFloat(),
            onValueChange = { AudioEngineManager.setEqPreampDb((it * 2).roundToInt() / 2.0) },
            valueRange = -12f..6f,
        )
        Spacer(Modifier.height(6.dp))
        LabToggleRow(
            title = "Auto-Preamp Protection",
            subtitle = if (state.eqAutoPreamp) {
                if (headroom < -0.05) "Trimming %.1f dB to prevent clipping".format(-headroom)
                else "No headroom trim needed"
            } else {
                "Disabled · Lookahead limiter still active"
            },
            checked = state.eqAutoPreamp,
            onCheckedChange = AudioEngineManager::setEqAutoPreamp,
        )
    }
}
