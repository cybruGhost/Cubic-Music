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

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.audio.mixer.MixerNative
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabPage
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabTitle
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CodeStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp, color = Color(0xFFE6E6EA))

@Composable
internal fun LiveprogEditorScreen(
    state: MixerState,
    uid: Long,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val store = MixerStore
    val slot = state.slot(uid)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable(uid) { mutableStateOf(slot?.script.orEmpty()) }
    var name by rememberSaveable(uid) { mutableStateOf(slot?.scriptName.orEmpty()) }
    var verdict by remember { mutableStateOf<String?>(null) }
    val parsed = remember(text) { store.script(text) }
    val dirty = slot != null && (text != slot.script || name != slot.scriptName.orEmpty())
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                    true
                }.getOrDefault(false)
            }
            if (ok) Toast.makeText(context, "Script exported", Toast.LENGTH_SHORT).show()
        }
    }

    AudioLabPage(
        title = LabTitle("EEL2", "Liveprog", firstSize = 40.sp, secondSize = 54.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = parsed.description.orEmpty().ifBlank { "REAL-TIME DSP SCRIPT EDITOR" },
        onBack = onBack,
    ) {
        if (slot == null) {
            Text("Script slot no longer exists.", fontFamily = fontFamily, fontSize = 14.sp, color = LabColors.Secondary)
            return@AudioLabPage
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minEditorHeight = if (maxWidth >= 600.dp) 420.dp else 280.dp
            LabCard(padding = 14.dp) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = LabColors.Primary),
                    cursorBrush = SolidColor(LabColors.Primary),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    decorationBox = { field ->
                        if (name.isEmpty()) Text("Script name", fontFamily = fontFamily, fontSize = 18.sp, color = LabColors.Faint)
                        field()
                    },
                )
                val knobCount = parsed.knobs.size
                Text(
                    if (knobCount == 0) "No knobs declared" else if (knobCount == 1) "1 knob found" else "$knobCount knobs found",
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Spacer(Modifier.height(12.dp))
                CodeEditor(text, minEditorHeight) {
                    text = it
                    verdict = null
                }
                Spacer(Modifier.height(10.dp))
                verdict?.let { result ->
                    Text(
                        text = if (result.isEmpty()) "Script compiles cleanly." else "Compile error: ${result.removePrefix("compile:")}",
                        fontFamily = fontFamily,
                        fontSize = 13.sp,
                        color = if (result.isEmpty()) Color(0xFF8FD98B) else Color(0xFFF28B8B),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LabTextAction("Check") {
                        scope.launch {
                            verdict = withContext(Dispatchers.Default) {
                                if (MixerNative.loaded) MixerNative.checkScript(text) else ""
                            }
                        }
                    }
                    LabTextAction("Export") { saveFile.launch("${name.ifBlank { "liveprog" }}.eel") }
                    Spacer(Modifier.weight(1f))
                    LabTextAction("Apply", Icons.Rounded.Check, enabled = dirty) {
                        store.setScript(uid, text, name.ifBlank { null })
                    }
                }
                if (dirty) {
                    Text("Unapplied edits in buffer.", fontFamily = fontFamily, fontSize = 12.sp, color = LabColors.Secondary, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun CodeEditor(text: String, minHeight: Dp, onChange: (String) -> Unit) {
    val lines = remember(text) { text.count { it == '\n' } + 1 }
    val numbers = remember(lines) { (1..lines).joinToString("\n") }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(LabColors.Stage)
            .padding(vertical = 12.dp),
    ) {
        Text(numbers, style = CodeStyle.copy(color = LabColors.Faint, textAlign = TextAlign.End), modifier = Modifier.width(36.dp).padding(end = 8.dp))
        BasicTextField(
            value = text,
            onValueChange = onChange,
            textStyle = CodeStyle,
            cursorBrush = SolidColor(Color.White),
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(end = 12.dp),
        )
    }
}
