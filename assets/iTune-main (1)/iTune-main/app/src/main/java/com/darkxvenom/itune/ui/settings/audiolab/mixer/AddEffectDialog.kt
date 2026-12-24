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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.darkxvenom.itune.audio.mixer.FxKind
import com.darkxvenom.itune.audio.mixer.KindOrigin
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

internal class AddEffectActions(
    val onPick: (FxKind) -> Unit,
    val onNewScript: () -> Unit,
    val onOpenScript: () -> Unit,
)

@Composable
internal fun AddEffectDialog(
    kinds: List<FxKind>,
    actions: AddEffectActions,
    onDismiss: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val builtIn = kinds.filter { it.origin == KindOrigin.BuiltIn }.groupBy { it.category }
    val fromModules = kinds.filter { it.origin is KindOrigin.Module }.groupBy { (it.origin as KindOrigin.Module).moduleName }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1C1C1E))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(18.dp),
        ) {
            Text(
                text = "Add effect",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                builtIn.entries.forEachIndexed { group, (category, list) ->
                    LabSectionLabel(category.ifBlank { "Effects" }, Modifier.padding(start = 4.dp, top = 6.dp))
                    for (kind in list) {
                        EffectPickerRow(kind.name, LabColors.node(group)) {
                            actions.onPick(kind)
                            onDismiss()
                        }
                    }
                }
                LabSectionLabel("Scripts", Modifier.padding(start = 4.dp, top = 6.dp))
                EffectPickerRow("New Liveprog script", LabColors.node(7)) {
                    actions.onNewScript()
                    onDismiss()
                }
                EffectPickerRow("Open .eel script file", LabColors.node(7)) {
                    actions.onOpenScript()
                    onDismiss()
                }
                for ((module, list) in fromModules) {
                    LabSectionLabel(module, Modifier.padding(start = 4.dp, top = 6.dp))
                    for (kind in list) {
                        EffectPickerRow(kind.name, LabColors.node(8)) {
                            actions.onPick(kind)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectPickerRow(
    title: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.5.sp,
            color = LabColors.Primary,
        )
    }
}

internal const val NewScriptTemplate = """desc: My effect

// knobs are declared above the first section: name:default<min,max,step>Label
gain:0<-24,12,0.5>Gain (dB)

@init
g = 1;

@slider
// runs whenever a knob moves, without restarting the script
g = exp(gain * 0.1151292546);

@sample
spl0 = spl0 * g;
spl1 = spl1 * g;
"""
