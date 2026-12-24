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

package com.darkxvenom.itune.ui.settings.audiolab.stage

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.stage.StageBox
import com.darkxvenom.itune.audio.stage.StageListener
import com.darkxvenom.itune.audio.stage.StageNative
import com.darkxvenom.itune.audio.stage.StageObject
import com.darkxvenom.itune.audio.stage.StageSettings
import com.darkxvenom.itune.audio.stage.StageSource
import com.darkxvenom.itune.ui.settings.audiolab.EffectCard
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabChip
import com.darkxvenom.itune.ui.settings.audiolab.LabChips
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabPanel
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabSlider
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.settings.audiolab.PictureCanvas
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val YouKey = "you"

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun StageCard(
    stage: StageSettings,
    onOpen: () -> Unit,
) {
    EffectCard(
        picture = {
            Box(Modifier.fillMaxSize().clickable(onClick = onOpen)) {
                StagePicture(stage)
            }
        },
        header = {
            LabToggleRow(
                title = "3D Sims",
                subtitle = if (stage.enabled) "MIT KEMAR HRTF · ${stage.objects.size} sources" else null,
                checked = stage.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateStage { it.copy(enabled = on) } },
            )
        },
        expanded = false,
        options = {},
        footer = {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                LabTextAction("Open the room", Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpen)
            }
        },
    )
}

@Composable
private fun StagePicture(settings: StageSettings) {
    val on by animateFloatAsState(if (settings.enabled) 1f else 0f, tween(400), label = "stageCardOn")
    PictureCanvas { t, clock ->
        val yaw = DefaultCameraYaw + sin(t * 0.35f) * 22f * (0.4f + 0.6f * on)
        val view = StageView(size, settings.box, yaw, DefaultCameraPitch + 6f)
        val level = min(1f, clock.level.level * 2.2f) * on
        val soloing = settings.objects.any { it.solo && !it.muted }
        val box = settings.box
        val marks = settings.objects.map { o ->
            StageMark(
                key = o.id,
                source = o.source,
                x = o.x,
                y = o.y,
                z = o.z,
                label = null,
                level = level,
                quiet = o.muted || (soloing && !o.solo),
                spread = if (o.source == StageSource.Ambience) o.width * min(3f, box.width * 0.35f) / (box.width / 2f) else 0f,
            )
        }
        drawStage(view, marks, settings.listener, selected = null, on = on, compact = true)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun StageControlsCard(
    stage: State<StageSettings>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    val enabled by remember { derivedStateOf { stage.value.enabled } }
    LabCard(padding = 14.dp) {
        LabToggleRow(
            title = "3D Sims",
            checked = enabled,
            onCheckedChange = { on -> AudioEngineManager.updateStage { it.copy(enabled = on) } },
        )
        Spacer(Modifier.height(10.dp))
        SourceChips(stage, selected, onSelect)
        Spacer(Modifier.height(10.dp))
        if (selected == ListenerKey) {
            ListenerControls(stage)
        } else if (selected != null) {
            ObjectControls(stage, selected)
        }
    }
}

@Composable
private fun SourceChips(stage: State<StageSettings>, selected: Int?, onSelect: (Int?) -> Unit) {
    val objects by remember { derivedStateOf { stage.value.objects.map { it.id to it.source } } }
    val labels = remember(objects) { stageLabelsOf(objects) }
    val chips = objects.map { (id, source) -> LabChip(id.toString(), labels.getValue(id), stageSourceColor(source)) } +
        LabChip(YouKey, "You", Color.White)
    LabChips(
        chips = chips,
        selectedKey = when (selected) {
            null -> null
            ListenerKey -> YouKey
            else -> selected.toString()
        },
        onSelect = { key -> onSelect(if (key == YouKey) ListenerKey else key.toIntOrNull()) },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ObjectControls(stage: State<StageSettings>, id: Int) {
    val target by remember(id) { derivedStateOf { stage.value.objects.firstOrNull { it.id == id } } }
    val box by remember { derivedStateOf { stage.value.box } }
    val removable by remember(id) {
        derivedStateOf { target?.let { t -> stage.value.objects.count { it.source == t.source } > 1 } == true }
    }
    val o = target ?: return
    fun change(transform: (StageObject) -> StageObject) = AudioEngineManager.updateStageObject(id, transform)

    LabPanel {
        LabSlider("Left to right", sideText(o.x, box), o.x, { v -> change { it.copy(x = v) } }, -1f..1f)
        LabSlider("Height", heightText(o.y, box), o.y, { v -> change { it.copy(y = v) } }, 0f..1f)
        LabSlider("Back to front", depthText(o.z, box), o.z, { v -> change { it.copy(z = v) } }, -1f..1f)
        LabSlider(
            "Level",
            dbText(o.levelDb),
            o.levelDb,
            { v -> change { it.copy(levelDb = (v * 2).roundToInt() / 2f) } },
            -24f..6f,
        )
        if (o.source == StageSource.Ambience) {
            LabSlider("Width", "${(o.width * 100).roundToInt()}%", o.width, { v -> change { it.copy(width = v) } }, 0f..1f)
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StagePill("Mute", o.muted) { change { it.copy(muted = !it.muted) } }
        StagePill("Solo", o.solo) { change { it.copy(solo = !it.solo) } }
        Spacer(Modifier.weight(1f))
        if (removable) {
            LabTextAction("Remove", Icons.Rounded.Delete) { AudioEngineManager.removeStageObject(id) }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ListenerControls(stage: State<StageSettings>) {
    val listener by remember { derivedStateOf { stage.value.listener } }
    val box by remember { derivedStateOf { stage.value.box } }
    fun change(transform: (StageListener) -> StageListener) = AudioEngineManager.updateStageListener(transform)

    LabPanel {
        LabSlider("Left to right", sideText(listener.x, box), listener.x, { v -> change { it.copy(x = v) } }, -1f..1f)
        LabSlider("Height", heightText(listener.y, box), listener.y, { v -> change { it.copy(y = v) } }, 0f..1f)
        LabSlider("Back to front", depthText(listener.z, box), listener.z, { v -> change { it.copy(z = v) } }, -1f..1f)
        LabSlider(
            "Facing",
            facingText(listener.yaw),
            listener.yaw,
            { v -> change { it.copy(yaw = v.roundToInt().toFloat()) } },
            -180f..180f,
        )
    }
}

@Composable
internal fun StagePill(label: String, on: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(if (on) Color.White else LabColors.Chip, tween(180), label = "pillBg")
    val foreground by animateColorAsState(if (on) Color.Black else Color.White, tween(180), label = "pillFg")
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = foreground,
        )
    }
}

@Composable
internal fun StageAddDialog(
    stage: StageSettings,
    onPick: (StageSource) -> Unit,
    onDismiss: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Dialog(onDismissRequest = onDismiss) {
        LabCard(padding = 16.dp) {
            LabSectionLabel("Add to the room")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (source in StageSource.entries) {
                    val count = stage.objects.count { it.source == source }
                    val full = count >= StageNative.Copies
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LabColors.Row)
                            .clickable(enabled = !full) {
                                onPick(source)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(if (source == StageSource.Sub) RoundedCornerShape(4.dp) else CircleShape)
                                .background(stageSourceColor(source)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                stageSourceLabel(source),
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                                color = if (full) LabColors.Faint else LabColors.Primary,
                            )
                            Text(
                                if (full) "All ${StageNative.Copies} in the room" else "$count of ${StageNative.Copies} in the room",
                                fontFamily = fontFamily,
                                fontSize = 12.sp,
                                color = LabColors.Secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun meters(value: Float) = String.format("%.1f", value)

private fun sideText(x: Float, box: StageBox): String {
    val m = x * box.width / 2f
    return when {
        abs(m) < 0.05f -> "Middle"
        m < 0 -> "${meters(-m)} m left"
        else -> "${meters(m)} m right"
    }
}

private fun heightText(y: Float, box: StageBox): String = "${meters(y * box.height)} m up"

private fun depthText(z: Float, box: StageBox): String {
    val m = z * box.depth / 2f
    return when {
        abs(m) < 0.05f -> "Middle"
        m < 0 -> "${meters(-m)} m to back"
        else -> "${meters(m)} m to front"
    }
}

private fun facingText(yaw: Float): String {
    val deg = yaw.roundToInt()
    return when {
        deg == 0 -> "Straight ahead"
        deg < 0 -> "${-deg}° left"
        else -> "$deg° right"
    }
}

internal fun dbText(db: Float): String = when {
    db > 0 -> "+${String.format("%.1f", db)} dB"
    db < 0 -> "${String.format("%.1f", db)} dB"
    else -> "0.0 dB"
}
