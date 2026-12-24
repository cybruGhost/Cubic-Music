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

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.BusFocus
import com.darkxvenom.itune.audio.mixer.MixBus
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabPage
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabChip
import com.darkxvenom.itune.ui.settings.audiolab.LabChips
import com.darkxvenom.itune.ui.settings.audiolab.LabCollapsible
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabPanel
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabSelect
import com.darkxvenom.itune.ui.settings.audiolab.LabSlider
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabTitle
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.settings.audiolab.PresetNameDialog
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun BusScreen(
    state: State<MixerState>,
    busId: Int,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onEditScript: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val store = MixerStore
    val bus by remember(busId) { derivedStateOf { state.value.bus(busId) } }
    val current = bus ?: return
    val label = busLabel(current)

    AudioLabPage(
        title = LabTitle(if (current.isMaster) "Master" else "Bus", label, firstSize = 40.sp, secondSize = 54.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (current.isMaster) "MASTER SUMMING CHAIN" else "${current.slots.size} EFFECTS · ${current.focus.label.uppercase()}",
        onBack = onBack,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 720.dp && !current.isMaster) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.width(300.dp)) {
                        BusSettingsCard(store, state, current, collapsible = false)
                    }
                    Column(Modifier.weight(1f)) {
                        ChannelEffectsChain(
                            busId = busId,
                            bus = current,
                            state = state,
                            store = store,
                            onEditScript = onEditScript,
                            showChannelHeader = false,
                        )
                    }
                }
            } else {
                ChannelDetailPane(
                    busId = busId,
                    bus = current,
                    state = state,
                    store = store,
                    onEditScript = onEditScript,
                    showChannelHeader = false,
                )
            }
        }
    }
}

@Composable
internal fun ChannelDetailPane(
    busId: Int,
    bus: MixBus,
    state: State<MixerState>,
    store: MixerStore,
    onEditScript: (Long) -> Unit,
    showChannelHeader: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        ChannelEffectsChain(
            busId = busId,
            bus = bus,
            state = state,
            store = store,
            onEditScript = onEditScript,
            showChannelHeader = showChannelHeader,
        )
        if (!bus.isMaster) {
            BusSettingsCard(store, state, bus, collapsible = true)
        }
    }
}

@Composable
private fun ChannelEffectsChain(
    busId: Int,
    bus: MixBus,
    state: State<MixerState>,
    store: MixerStore,
    onEditScript: (Long) -> Unit,
    showChannelHeader: Boolean,
) {
    val fontFamily = LocalAppFontFamily.current
    val accent = busColor(bus)
    val label = busLabel(bus)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }

    val openScript = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val script = withContext(Dispatchers.IO) {
                runCatching {
                    val body = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching null
                    val fileName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }?.removeSuffix(".eel") ?: "Liveprog"
                    body to fileName
                }.getOrNull()
            }
            if (script == null) {
                Toast.makeText(context, "Could not read script file", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val kind = store.script(script.first).kind(script.second)
            store.addSlot(busId, kind, script = script.first, scriptName = script.second)
        }
    }
    val slotIds by remember(busId) { derivedStateOf { state.value.bus(busId)?.slots?.map { it.uid }.orEmpty() } }
    LaunchedEffect(store) { store.ensureLoaded() }

    if (showChannelHeader) {
        LabCard(padding = 12.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(10.dp))
                Text(
                    label,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = LabColors.Primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                LabTextAction(
                    "Add effect",
                    Icons.Rounded.Add,
                    enabled = slotIds.size < MixerStore.MaxSlots,
                    onClick = { showAddDialog = true },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    } else {
        LabSectionLabel("Effects", Modifier.padding(horizontal = 6.dp)) {
            LabTextAction(
                "Add effect",
                Icons.Rounded.Add,
                enabled = slotIds.size < MixerStore.MaxSlots,
                onClick = { showAddDialog = true },
            )
        }
    }

    if (slotIds.isEmpty()) {
        val emptyShape = RoundedCornerShape(22.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(emptyShape)
                .background(LabColors.Card)
                .border(1.dp, LabColors.StageLine, emptyShape)
                .clickable { showAddDialog = true }
                .padding(vertical = 22.dp, horizontal = 16.dp),
        ) {
            Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Add effect",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = LabColors.Primary,
            )
        }
        Spacer(Modifier.height(14.dp))
    } else {
        slotIds.forEachIndexed { index, uid ->
            key(uid) {
                SlotCard(
                    uid = uid,
                    state = state,
                    store = store,
                    position = index,
                    count = slotIds.size,
                    accent = accent,
                    onEditScript = { onEditScript(uid) },
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showAddDialog) {
        AddEffectDialog(
            kinds = store.addable(),
            actions = AddEffectActions(
                onPick = { kind -> store.addSlot(busId, kind) },
                onNewScript = {
                    val name = "New Liveprog"
                    store.addSlot(busId, store.script(NewScriptTemplate).kind(name), script = NewScriptTemplate, scriptName = name)?.let(onEditScript)
                },
                onOpenScript = { openScript.launch(arrayOf("*/*")) },
            ),
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun BusSettingsCard(
    store: MixerStore,
    state: State<MixerState>,
    bus: MixBus,
    collapsible: Boolean,
) {
    val fontFamily = LocalAppFontFamily.current
    var expanded by rememberSaveable(bus.id, collapsible) { mutableStateOf(!collapsible) }
    var renaming by rememberSaveable(bus.id) { mutableStateOf(false) }
    val focusOptions = BusFocus.entries
    val others by remember(bus.id) { derivedStateOf { state.value.buses.filter { it.id != bus.id } } }

    LabCard(padding = 14.dp) {
        if (collapsible) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.Tune, null, tint = busColor(bus), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Bus settings",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = LabColors.Primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    bus.focus.label,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    null,
                    tint = LabColors.Secondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            LabSectionLabel("Bus settings", Modifier.padding(horizontal = 6.dp))
        }

        LabCollapsible(visible = expanded) {
            if (collapsible) Spacer(Modifier.height(8.dp))
            LabToggleRow(
                title = "Feed song input",
                subtitle = null,
                checked = bus.songIn,
                onCheckedChange = { store.setSongIn(bus.id, it) },
            )
            Spacer(Modifier.height(8.dp))
            LabSectionLabel("Channel focus", Modifier.padding(horizontal = 6.dp))
            LabSelect(
                options = focusOptions.map { it.label },
                selectedIndex = focusOptions.indexOf(bus.focus).coerceAtLeast(0),
                onSelect = { store.setFocus(bus.id, focusOptions[it]) },
            )
            Spacer(Modifier.height(12.dp))
            LabSectionLabel("Send routing", Modifier.padding(horizontal = 6.dp))
            LabPanel {
                SendSlider(store, bus, MixerNative.Master, "Master")
                for (other in others) {
                    if (!state.value.canSend(bus.id, other.id) && (bus.sends[other.id] ?: 0f) <= 0f) continue
                    SendSlider(store, bus, other.id, busLabel(other))
                }
            }
            Spacer(Modifier.height(12.dp))
            LabSectionLabel("Bus colour", Modifier.padding(horizontal = 6.dp))
            LabChips(
                chips = (0 until MixerStore.BusColors).map { LabChip(it.toString(), "", dot = LabColors.node(it)) },
                selectedKey = bus.color.toString(),
                onSelect = { store.setBusColor(bus.id, it.toInt()) },
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                LabTextAction("Rename bus", Icons.Rounded.Edit) { renaming = true }
                Spacer(Modifier.weight(1f))
                LabTextAction("Remove bus", Icons.Rounded.Delete, enabled = state.value.buses.size > 1) { store.removeBus(bus.id) }
            }
        }
    }

    if (renaming) {
        PresetNameDialog(
            title = "Rename Bus",
            subtitle = "Choose a custom channel label.",
            initialName = bus.name.ifBlank { "Bus ${bus.id + 1}" },
            placeholder = "Bus ${bus.id + 1}",
            takenNames = emptyList(),
            onConfirm = { store.renameBus(bus.id, it); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}

@Composable
private fun SendSlider(store: MixerStore, bus: MixBus, to: Int, label: String) {
    val level = bus.sends[to] ?: 0f
    LabSlider(
        label = "Send to $label",
        valueText = "${(level * 100).roundToInt()}%",
        value = level,
        onValueChange = { store.setSend(bus.id, to, it) },
        valueRange = 0f..1f,
    )
}

internal fun busLabel(bus: MixBus): String = when {
    bus.isMaster -> "Master"
    bus.name.isNotBlank() -> bus.name
    else -> "Bus ${bus.id + 1}"
}

internal fun busColor(bus: MixBus) = if (bus.isMaster) MasterColor else LabColors.node(bus.color)

internal val MasterColor = Color(0xFFF2F2F7)
