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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.FxKind
import com.darkxvenom.itune.audio.mixer.KindOrigin
import com.darkxvenom.itune.audio.mixer.KnobScale
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabChip
import com.darkxvenom.itune.ui.settings.audiolab.LabChips
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabSegmented
import com.darkxvenom.itune.ui.settings.audiolab.LabSelect
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.animatedDim
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
internal fun SlotCard(
    uid: Long,
    state: State<MixerState>,
    store: MixerStore,
    position: Int,
    count: Int,
    accent: Color,
    onEditScript: () -> Unit,
) {
    val slot by remember(uid) { derivedStateOf { state.value.slot(uid) } }
    LaunchedEffect(store) { store.ensureLoaded() }
    val builtins by store.builtins.collectAsState()
    val current = slot ?: return
    val kind = remember(current.kind, current.script, builtins) { store.kindFor(current) }
    val problem = rememberSlotProblem(uid)

    LabCard(padding = 14.dp) {
        SlotHeader(
            position = position,
            name = kind?.name ?: "Missing effect",
            origin = (kind?.origin as? KindOrigin.Module)?.moduleName,
            on = !current.bypass,
            accent = accent,
            onToggle = { store.setBypass(uid, !it) },
            onUp = if (position > 0) ({ store.moveSlot(busIdOf(state.value, uid), position, position - 1) }) else null,
            onDown = if (position < count - 1) ({ store.moveSlot(busIdOf(state.value, uid), position, position + 1) }) else null,
            onRemove = { store.removeSlot(uid) },
        )
        if (kind == null) {
            SlotNote("This effect slot could not be loaded.")
            return@LabCard
        }
        problem.value?.let { code -> ProblemNote(code, onResume = { store.resume(uid); problem.value = null }) }
        val values = { kind.fit(slot?.values.orEmpty()) }
        val bodyAlpha = animatedDim(current.bypass)
        Column(Modifier.fillMaxWidth().graphicsLayer { alpha = bodyAlpha }) {
            if (kind.showsTail) {
                Spacer(Modifier.height(10.dp))
                DecayGraph(kind, current.script ?: kind.engineSource, values, onKnob = { i, v -> store.setValue(uid, i, v) }, accent)
            }
            if (kind.meters.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                SlotMeters(uid, kind, accent)
            }
            if (kind.presets.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                val picked by remember(kind) { derivedStateOf { kind.presets.indexOfFirst { p -> kind.fit(p.values) == values() } } }
                LabChips(
                    chips = kind.presets.mapIndexed { i, p -> LabChip(i.toString(), p.name) },
                    selectedKey = picked.takeIf { it >= 0 }?.toString(),
                    onSelect = { key -> kind.presets.getOrNull(key.toInt())?.let { store.setValues(uid, it.values) } },
                )
            }
            Spacer(Modifier.height(12.dp))
            SlotKnobs(kind, values, accent) { i, v -> store.setValue(uid, i, v) }
            if (current.isScript) {
                Spacer(Modifier.height(10.dp))
                ScriptFooter(uid, onEditScript)
            }
        }
    }
}

@Composable
private fun SlotHeader(
    position: Int,
    name: String,
    origin: String?,
    on: Boolean,
    accent: Color,
    onToggle: (Boolean) -> Unit,
    onUp: (() -> Unit)?,
    onDown: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) accent else LabColors.Row), contentAlignment = Alignment.Center) {
            Text("${position + 1}", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) Color.Black else LabColors.Secondary)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = LabColors.Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (origin != null) Text(origin, fontFamily = fontFamily, fontSize = 11.sp, color = LabColors.Secondary, maxLines = 1)
        }
        HeaderIcon(Icons.Rounded.ArrowUpward, "Move up", onUp)
        HeaderIcon(Icons.Rounded.ArrowDownward, "Move down", onDown)
        HeaderIcon(Icons.Rounded.Close, "Remove effect", onRemove)
        Spacer(Modifier.width(4.dp))
        AppleGlassSwitch(checked = on, onCheckedChange = onToggle)
    }
}

@Composable
private fun HeaderIcon(icon: ImageVector, description: String, onClick: (() -> Unit)?) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (onClick != null) LabColors.Secondary else LabColors.Faint.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotKnobs(kind: FxKind, values: () -> List<Float>, accent: Color, onChange: (Int, Float) -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    val dials = kind.knobs.withIndex().filter { (_, k) -> k.scale == KnobScale.Linear || k.scale == KnobScale.Log || k.scale == KnobScale.Int }
    val others = kind.knobs.withIndex().filter { (_, k) -> k.scale == KnobScale.Choice || k.scale == KnobScale.Toggle }
    for ((i, knob) in others) {
        val value = values().getOrElse(i) { knob.default }
        if (knob.scale == KnobScale.Toggle) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(knob.name, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = LabColors.Primary, modifier = Modifier.weight(1f))
                AppleGlassSwitch(checked = value > 0.5f, onCheckedChange = { onChange(i, if (it) 1f else 0f) })
            }
        } else {
            val labels = knob.choices
            Text(knob.name, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = LabColors.Secondary, modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 6.dp))
            if (labels.size in 2..3) {
                LabSegmented(labels, value.toInt().coerceIn(0, labels.lastIndex), { onChange(i, it.toFloat()) }, height = 40.dp)
            } else {
                LabSelect(labels, value.toInt().coerceIn(0, (labels.size - 1).coerceAtLeast(0)), { onChange(i, it.toFloat()) })
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (dials.isEmpty()) return
    Spacer(Modifier.height(4.dp))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        for ((i, knob) in dials) {
            FxKnobControl(knob = knob, label = knob.name, value = { values().getOrElse(i) { knob.default } }, onChange = { onChange(i, it) }, accent = accent)
        }
    }
}

@Composable
private fun SlotMeters(uid: Long, kind: FxKind, accent: Color) {
    val fontFamily = LocalAppFontFamily.current
    val readings = remember(uid) { FloatArray(1 + MixerNative.MaxMeters) }
    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(uid) {
        if (!MixerNative.loaded) return@LaunchedEffect
        MixerNative.metering(true)
        try {
            while (isActive) {
                MixerNative.slotReadings(uid, readings)
                tick.longValue++
                delay(33)
            }
        } finally {
            MixerNative.metering(false)
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        kind.meters.take(MixerNative.MaxMeters).forEachIndexed { i, meter ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(meter.name, fontFamily = fontFamily, fontSize = 12.sp, color = LabColors.Secondary, modifier = Modifier.width(84.dp))
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    tick.longValue
                    val v = readings[1 + i]
                    val span = meter.max - meter.min
                    val fraction = if (span == 0f) 0f else ((meter.max - v) / span).coerceIn(0f, 1f)
                    val r = CornerRadius(size.height / 2, size.height / 2)
                    drawRoundRect(LabColors.StageLine, cornerRadius = r)
                    drawRoundRect(accent, Offset(size.width * (1f - fraction), 0f), Size(size.width * fraction, size.height), cornerRadius = r)
                }
                Spacer(Modifier.width(8.dp))
                MeterValue(tick, readings, 1 + i, meter.unit)
            }
        }
    }
}

@Composable
private fun MeterValue(tick: MutableLongState, readings: FloatArray, index: Int, unit: String) {
    val fontFamily = LocalAppFontFamily.current
    val bucket by remember { derivedStateOf { tick.longValue / 6 } }
    val text = remember(bucket, unit) { String.format(Locale.ROOT, "%.1f %s", readings[index], unit).trim() }
    Text(
        text = text,
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        color = LabColors.Primary,
        modifier = Modifier.width(58.dp),
    )
}

@Composable
private fun ScriptFooter(uid: Long, onEdit: () -> Unit) {
    var showConsole by remember { mutableStateOf(false) }
    var console by remember { mutableStateOf("") }
    LaunchedEffect(uid, showConsole) {
        if (!showConsole || !MixerNative.loaded) return@LaunchedEffect
        while (isActive) {
            val fresh = MixerNative.console(uid)
            if (fresh.isNotEmpty()) console = (console + fresh).takeLast(4000)
            delay(400)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LabTextAction(if (showConsole) "Hide console" else "Console") { showConsole = !showConsole }
        Spacer(Modifier.weight(1f))
        LabTextAction("Edit script", Icons.Rounded.Edit, onClick = onEdit)
    }
    if (showConsole) {
        Text(
            text = console.ifEmpty { "No console output yet." },
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = LabColors.Secondary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LabColors.Stage)
                .padding(10.dp),
        )
    }
}

@Composable
private fun SlotNote(text: String) {
    Text(text, fontFamily = LocalAppFontFamily.current, fontSize = 13.sp, lineHeight = 17.sp, color = LabColors.Secondary, modifier = Modifier.padding(6.dp))
}

@Composable
private fun ProblemNote(code: String, onResume: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    val text = when {
        code.startsWith("compile:") -> "Compile error: ${code.removePrefix("compile:")}"
        code == "too_slow" -> "Effect paused because it exceeded real-time CPU budget."
        code == "bad_numbers" -> "Output produced invalid floating-point samples (NaN/Inf)."
        code == "missing_sample" -> "Required impulse or sample asset was not found."
        code == "missing_module" -> "Native module could not be resolved."
        code == "no_memory" -> "Insufficient native buffer memory."
        else -> "DSP engine error ($code)."
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x33F26B6B))
            .padding(12.dp),
    ) {
        Text(text, fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 17.sp, color = LabColors.Primary)
        if (code == "too_slow") {
            Spacer(Modifier.height(6.dp))
            LabTextAction("Resume effect", onClick = onResume)
        }
    }
}

@Composable
private fun rememberSlotProblem(uid: Long): MutableState<String?> {
    val problem = remember(uid) { mutableStateOf<String?>(null) }
    LaunchedEffect(uid) {
        if (!MixerNative.loaded) return@LaunchedEffect
        while (isActive) {
            problem.value = MixerNative.slotProblem(uid)
            delay(1000)
        }
    }
    return problem
}

private fun busIdOf(state: MixerState, uid: Long): Int =
    (state.buses + state.master).firstOrNull { b -> b.slots.any { it.uid == uid } }?.id ?: 0
