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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.MixBus
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val DefaultStripWidth = 82.dp
private val StripGap = 10.dp
private val FaderHeight = 216.dp
private val CableRoom = 48.dp
private const val MeterTopDb = 6f

private val MeterGreen = Color(0xFF8FD98B)
private val MeterYellow = Color(0xFFF2D46B)
private val MeterRed = Color(0xFFF26B6B)

internal fun faderPosition(db: Float): Float =
    if (db >= 0f) 0.75f + (db / MixerStore.MaxGainDb).coerceAtMost(1f) * 0.25f
    else 0.75f * (1f - sqrt((-db / -MixerStore.MinGainDb).coerceIn(0f, 1f)))

internal fun faderDb(position: Float): Float {
    val p = position.coerceIn(0f, 1f)
    if (p >= 0.75f) return (p - 0.75f) / 0.25f * MixerStore.MaxGainDb
    val r = 1f - p / 0.75f
    return MixerStore.MinGainDb * r * r
}

@Composable
internal fun MixerStrips(
    state: MixerState,
    meters: MixerMeterState,
    store: MixerStore,
    onOpen: (Int) -> Unit,
    selectedBusId: Int? = null,
    stripWidth: Dp = DefaultStripWidth,
) {
    val all = state.buses + state.master
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(StripGap), modifier = Modifier.padding(horizontal = 4.dp)) {
                for (bus in all) {
                    key(bus.id) {
                        BusStrip(
                            bus = bus,
                            meters = meters,
                            store = store,
                            selected = selectedBusId == bus.id,
                            stripWidth = stripWidth,
                            onOpen = { onOpen(bus.id) },
                        )
                    }
                }
                if (state.buses.size < MixerNative.MaxBuses) AddBusTile(stripWidth, onAdd = store::addBus)
            }
            Cables(all, stripWidth, Modifier.padding(horizontal = 4.dp).height(CableRoom))
        }
    }
}

@Composable
private fun BusStrip(
    bus: MixBus,
    meters: MixerMeterState,
    store: MixerStore,
    selected: Boolean,
    stripWidth: Dp,
    onOpen: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val accent = busColor(bus)
    val label = busLabel(bus)
    val meterIndex = if (bus.isMaster) MixerNative.Master else bus.id
    val shape = RoundedCornerShape(22.dp)
    val fxCount = bus.slots.size
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(stripWidth)
            .clip(shape)
            .background(if (selected) LabColors.RowSelected else LabColors.Row)
            .then(if (selected) Modifier.border(1.5.dp, accent.copy(alpha = 0.85f), shape) else Modifier)
            .padding(vertical = 10.dp),
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .border(2.dp, accent, CircleShape)
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (bus.isMaster) "M" else "${bus.id + 1}",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = LabColors.Primary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = LabColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp).clickable(onClick = onOpen),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (fxCount > 0) accent.copy(alpha = 0.2f) else LabColors.Chip)
                .clickable(onClick = onOpen)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (fxCount > 0) "FX $fxCount" else "FX",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = if (fxCount > 0) accent else LabColors.Secondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Fader(bus.gainDb, accent, "$label fader") { store.setGain(bus.id, it) }
            Spacer(Modifier.width(6.dp))
            StereoMeter(meters, meterIndex, Modifier.width(14.dp).height(FaderHeight))
        }
        Spacer(Modifier.height(8.dp))
        Text(dbText(bus.gainDb), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = LabColors.Primary)
        Spacer(Modifier.height(8.dp))
        PanDial(bus.pan, accent, "$label pan") { store.setPan(bus.id, it) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RoundToggle("M", "Mute", bus.mute, MeterRed) { store.setMute(bus.id, !bus.mute) }
            if (!bus.isMaster) RoundToggle("S", "Solo", bus.solo, MeterYellow) { store.setSolo(bus.id, !bus.solo) }
        }
        Spacer(Modifier.height(8.dp))
        if (bus.isMaster) MasterLoudness(meters) else SongPill(bus.songIn, accent) { store.setSongIn(bus.id, !bus.songIn) }
    }
}

@Composable
private fun Fader(db: Float, accent: Color, description: String, onChange: (Float) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val latest by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(db)
    val grab = remember { mutableFloatStateOf(0f) }
    Canvas(
        Modifier
            .width(26.dp)
            .height(FaderHeight)
            .semantics {
                contentDescription = description
                stateDescription = dbText(db)
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragStart = { grab.floatValue = faderPosition(current) }) { change, dy ->
                    change.consume()
                    val before = faderPosition(current)
                    grab.floatValue = (grab.floatValue - dy / size.height).coerceIn(0f, 1f)
                    var next = faderDb(grab.floatValue)
                    if (abs(next) < 0.6f) next = 0f
                    if ((before < 0.75f) != (faderPosition(next) < 0.75f) || (next == 0f && current != 0f)) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    latest(next)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    latest(0f)
                })
            },
    ) {
        val w = size.width
        val h = size.height
        val track = 6.dp.toPx()
        val x = w / 2
        val thumbH = 16.dp.toPx()
        fun y(p: Float) = thumbH / 2 + (1f - p) * (h - thumbH)
        for (mark in listOf(12f, 6f, 0f, -6f, -12f, -24f, -48f)) {
            val my = y(faderPosition(mark))
            drawLine(LabColors.Faint.copy(alpha = if (mark == 0f) 0.9f else 0.45f), Offset(0f, my), Offset(w * 0.22f, my), strokeWidth = 1.dp.toPx())
            drawLine(LabColors.Faint.copy(alpha = if (mark == 0f) 0.9f else 0.45f), Offset(w * 0.78f, my), Offset(w, my), strokeWidth = 1.dp.toPx())
        }
        val r = CornerRadius(track / 2, track / 2)
        drawRoundRect(LabColors.Stage, Offset(x - track / 2, 0f), Size(track, h), r)
        val ty = y(faderPosition(db))
        drawRoundRect(accent.copy(alpha = 0.85f), Offset(x - track / 2, ty), Size(track, h - ty), r)
        drawRoundRect(Color(0xFF3A3A40), Offset(0f, ty - thumbH / 2), Size(w, thumbH), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
        drawLine(accent, Offset(w * 0.2f, ty), Offset(w * 0.8f, ty), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
internal fun StereoMeter(meters: MixerMeterState, index: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        meters.tick.longValue
        val gap = 2.dp.toPx()
        val bar = (size.width - gap) / 2
        val segment = 3.dp.toPx()
        val pitch = segment + 1.dp.toPx()
        fun y(db: Float) = size.height * (1f - ((db - MixerMeterState.Floor) / (MeterTopDb - MixerMeterState.Floor)).coerceIn(0f, 1f))
        for (side in 0..1) {
            val x = side * (bar + gap)
            val level = if (side == 0) meters.levelL[index] else meters.levelR[index]
            val hold = if (side == 0) meters.holdL[index] else meters.holdR[index]
            var top = size.height - segment
            val litFrom = y(level)
            while (top > 0f) {
                val db = MixerMeterState.Floor + (1f - top / size.height) * (MeterTopDb - MixerMeterState.Floor)
                val color = when {
                    db > 0f -> MeterRed
                    db > -6f -> MeterYellow
                    else -> MeterGreen
                }
                drawRect(if (top >= litFrom) color else LabColors.Stage, Offset(x, top), Size(bar, segment))
                top -= pitch
            }
            if (hold > MixerMeterState.Floor + 1f) {
                val hy = y(hold)
                drawRect(if (hold > 0f) MeterRed else LabColors.Primary, Offset(x, hy), Size(bar, 1.5.dp.toPx()))
            }
        }
    }
}

@Composable
private fun PanDial(pan: Float, accent: Color, description: String, onChange: (Float) -> Unit) {
    val latest by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(pan)
    Canvas(
        Modifier
            .size(34.dp)
            .semantics {
                contentDescription = description
                stateDescription = panText(pan)
            }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val delta = (drag.x - drag.y) / (size.width * 4f)
                    var next = (current + delta).coerceIn(-1f, 1f)
                    if (abs(next) < 0.03f) next = 0f
                    latest(next)
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { latest(0f) }) },
    ) {
        val stroke = 3.dp.toPx()
        val inset = stroke
        drawArc(LabColors.StageLine, 135f, 270f, false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        val sweep = 135f * pan
        if (abs(sweep) > 0.5f) drawArc(accent, 270f, sweep, false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        val angle = Math.toRadians((270f + 135f * pan).toDouble())
        val r = size.minDimension / 2 - inset * 2.5f
        drawCircle(Color.White, 2.5.dp.toPx(), Offset(center.x + cos(angle).toFloat() * r, center.y + sin(angle).toFloat() * r))
    }
}

@Composable
private fun RoundToggle(text: String, description: String, on: Boolean, color: Color, onClick: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (on) color else LabColors.Chip)
            .semantics {
                contentDescription = description
                stateDescription = if (on) "on" else "off"
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) Color.Black else LabColors.Secondary)
    }
}

@Composable
private fun SongPill(on: Boolean, accent: Color, onClick: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Box(
        Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (on) accent.copy(alpha = 0.22f) else LabColors.Chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("IN", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = if (on) accent else LabColors.Faint)
    }
}

@Composable
private fun MasterLoudness(meters: MixerMeterState) {
    val fontFamily = LocalAppFontFamily.current
    val shortTerm by remember { derivedStateOf { (meters.tick.longValue / 8).let { meters.loudness[1] } } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(lufsText(shortTerm), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LabColors.Primary)
        Text("LUFS", fontFamily = fontFamily, fontSize = 10.sp, color = LabColors.Secondary)
    }
}

@Composable
private fun AddBusTile(stripWidth: Dp, onAdd: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(stripWidth)
            .height(FaderHeight + 210.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, LabColors.StageLine, RoundedCornerShape(22.dp))
            .clickable(onClick = onAdd),
    ) {
        Icon(Icons.Rounded.Add, null, tint = LabColors.Primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(6.dp))
        Text("Bus", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = LabColors.Primary)
    }
}

@Composable
private fun Cables(all: List<MixBus>, stripWidth: Dp, modifier: Modifier) {
    val count = all.size
    Canvas(modifier.width(stripWidth * (count + 1) + StripGap * count)) {
        val pitch = (stripWidth + StripGap).toPx()
        fun x(index: Int) = index * pitch + stripWidth.toPx() / 2
        val indexOf = all.withIndex().associate { (i, b) -> b.id to i }
        for ((i, bus) in all.withIndex()) {
            if (bus.isMaster) continue
            for ((to, level) in bus.sends) {
                if (level <= 0f) continue
                val j = indexOf[to] ?: continue
                val from = Offset(x(i), 0f)
                val dest = Offset(x(j), 0f)
                val sag = (size.height * 0.35f + abs(j - i) * 6.dp.toPx()).coerceAtMost(size.height - 4.dp.toPx())
                val path = Path().apply {
                    moveTo(from.x, from.y)
                    cubicTo(from.x, sag, dest.x, sag, dest.x, dest.y)
                }
                drawPath(path, busColor(bus).copy(alpha = 0.35f + 0.6f * level), style = Stroke((1.5f + 2.5f * level) * density, cap = StrokeCap.Round))
            }
        }
    }
}

internal fun dbText(db: Float): String = when {
    db <= MixerStore.MinGainDb + 0.05f -> "−∞"
    db > 0f -> String.format(Locale.ROOT, "+%.1f", db)
    else -> String.format(Locale.ROOT, "%.1f", db).replace('-', '−')
}

internal fun lufsText(lufs: Float): String =
    if (lufs < -150f) "–" else String.format(Locale.ROOT, "%.1f", lufs).replace('-', '−')

private fun panText(pan: Float): String = when {
    abs(pan) < 0.01f -> "C"
    pan < 0f -> "L${(-pan * 100).roundToInt()}"
    else -> "R${(pan * 100).roundToInt()}"
}
