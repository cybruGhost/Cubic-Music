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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.backend.TransitionEngine
import com.darkxvenom.itune.backend.TransportTransitions
import com.darkxvenom.itune.crossmix.CrossmixStyle
import com.darkxvenom.itune.crossmix.TransportEffect
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class TransitionModeChoice {
    OFF,
    AUTO_CROSSFADE,
    MANUAL_CROSSFADE,
    AUTOMIX,
}

private val GridModes = listOf(
    TransitionModeChoice.AUTO_CROSSFADE,
    TransitionModeChoice.MANUAL_CROSSFADE,
    TransitionModeChoice.AUTOMIX,
)
private val CardGap = 10.dp
private val SmallCardHeight = 136.dp
private val BigStageHeight = 156.dp
private val MinStageHeight = 44.dp
private val CardPadding = 14.dp
private val CardShape = RoundedCornerShape(26.dp)
private val CardSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 360f)

private class CardMotion(
    val x: State<Float>,
    val width: State<Float>,
    val row: State<Float>,
    val opened: State<Float>,
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun TransitionLabScreen(
    settingsState: SettingsUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    ListenToAudio()
    val liveStatus by TransitionEngine.status.collectAsState()
    val isMixing by TransitionEngine.mixing.collectAsState()
    var testMessage by remember { mutableStateOf<String?>(null) }

    val selectedMode = when {
        settingsState.autoMix -> TransitionModeChoice.AUTOMIX
        settingsState.transitionAutoCrossfade -> TransitionModeChoice.AUTO_CROSSFADE
        SettingsStore.parseCrossfadeDurationMs(settingsState.crossfadeDuration) > 0 -> TransitionModeChoice.MANUAL_CROSSFADE
        else -> TransitionModeChoice.OFF
    }

    val manualSeconds = (SettingsStore.parseCrossfadeDurationMs(settingsState.crossfadeDuration) / 1000f)
        .takeIf { it >= 1f }?.coerceIn(1f, 20f) ?: 5f

    fun selectMode(mode: TransitionModeChoice) {
        when (mode) {
            TransitionModeChoice.OFF -> {
                SettingsStore.setBoolean(context, SettingsStore.KEY_AUTOMIX, false)
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_AUTO_CROSSFADE, false)
                SettingsStore.setCrossfadeDuration(context, "Off")
            }
            TransitionModeChoice.AUTO_CROSSFADE -> {
                SettingsStore.setBoolean(context, SettingsStore.KEY_AUTOMIX, false)
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_AUTO_CROSSFADE, true)
                SettingsStore.setCrossfadeDuration(context, "5 sec")
            }
            TransitionModeChoice.MANUAL_CROSSFADE -> {
                SettingsStore.setBoolean(context, SettingsStore.KEY_AUTOMIX, false)
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_AUTO_CROSSFADE, false)
                SettingsStore.setCrossfadeDuration(context, "${manualSeconds.roundToInt()} sec")
            }
            TransitionModeChoice.AUTOMIX -> {
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_AUTO_CROSSFADE, false)
                SettingsStore.setBoolean(context, SettingsStore.KEY_AUTOMIX, true)
            }
        }
        if (mode != TransitionModeChoice.OFF && settingsState.afterglowDuration != "Off" && false) {
            SettingsStore.setAfterglowDuration(context, "Off")
        }
        testMessage = null
        TransitionEngine.onSettingsChanged()
    }

    LabSubSettingsScaffold(
        title = "Transitions",
        backLabel = backLabel,
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
    ) {
        TransitionHeading("Crossfade & Song Blending")
        LabCard(padding = 10.dp) {
            LabToggleRow(
                title = "No Transition (Gapless)",
                subtitle = if (selectedMode == TransitionModeChoice.OFF) "Tracks play cleanly back to back" else null,
                checked = selectedMode == TransitionModeChoice.OFF,
                onCheckedChange = { off -> selectMode(if (off) TransitionModeChoice.OFF else TransitionModeChoice.AUTOMIX) },
                leadingDot = true,
            )
        }
        Spacer(Modifier.height(10.dp))

        TransitionModeGrid(selected = selectedMode) { mode, opened ->
            val isSelected = mode == selectedMode
            when (mode) {
                TransitionModeChoice.AUTO_CROSSFADE -> TransitionModeCard(
                    title = "Auto Crossfade",
                    selected = isSelected,
                    opened = opened,
                    onSelect = { selectMode(mode) },
                    picture = { TransitionPicture(TransitionStyle.Auto, overlap = 0.3f, active = isSelected) },
                ) {
                    Text(
                        "Dual-deck beat & C++ Low-Pass matched crossfade computed natively for each track pair.",
                        fontFamily = LocalAppFontFamily.current,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = LabColors.Secondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    )
                    TestTransitionAction(
                        statusText = testMessage ?: liveStatus,
                        isMixing = isMixing,
                        onTest = {
                            val ok = TransitionEngine.testTransition()
                            testMessage = if (ok) "Jumping to mix point…" else TransitionEngine.status.value
                        },
                    )
                }
                TransitionModeChoice.MANUAL_CROSSFADE -> TransitionModeCard(
                    title = "Manual Crossfade",
                    selected = isSelected,
                    opened = opened,
                    onSelect = { selectMode(mode) },
                    picture = {
                        TransitionPicture(
                            TransitionStyle.Manual,
                            overlap = 0.08f + 0.42f * (manualSeconds - 1f) / 19f,
                            active = isSelected,
                        )
                    },
                ) {
                    Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp)) {
                        LabSlider(
                            label = "Crossfade Length",
                            valueText = "${manualSeconds.roundToInt()} sec",
                            value = manualSeconds,
                            onValueChange = { s ->
                                val sec = s.roundToInt().coerceIn(1, 20)
                                SettingsStore.setCrossfadeDuration(context, "$sec sec")
                                TransitionEngine.onSettingsChanged()
                            },
                            valueRange = 1f..20f,
                            steps = 18,
                        )
                        Row(Modifier.fillMaxWidth()) {
                            Text("1 sec", fontFamily = LocalAppFontFamily.current, fontSize = 11.sp, color = LabColors.Secondary, modifier = Modifier.weight(1f))
                            Text("20 sec", fontFamily = LocalAppFontFamily.current, fontSize = 11.sp, color = LabColors.Secondary)
                        }
                        Spacer(Modifier.height(10.dp))
                        TestTransitionAction(
                            statusText = testMessage ?: liveStatus,
                            isMixing = isMixing,
                            onTest = {
                                val ok = TransitionEngine.testTransition()
                                testMessage = if (ok) "Jumping to mix point…" else TransitionEngine.status.value
                            },
                        )
                    }
                }
                else -> TransitionModeCard(
                    title = "AutoMix",
                    selected = isSelected,
                    opened = opened,
                    onSelect = { selectMode(TransitionModeChoice.AUTOMIX) },
                    picture = { TransitionPicture(TransitionStyle.CrossMix, overlap = 0.42f, active = isSelected) },
                ) {
                    AutoMixControls(
                        settingsState = settingsState,
                        statusText = testMessage ?: liveStatus,
                        isMixing = isMixing,
                        onTest = {
                            val ok = TransitionEngine.testTransition()
                            testMessage = if (ok) "Jumping to mix point…" else TransitionEngine.status.value
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        TransportTransitionsCard(settingsState)

        Spacer(Modifier.height(16.dp))
        TransitionHeading("Outro Low-Pass Effect")
        LabCard(padding = 14.dp) {
            Text(
                "Afterglow Outro",
                fontFamily = LocalAppFontFamily.current,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Color.White,
            )
            Text(
                "Applies a warm muffled Low-Pass curve during the final seconds of every song.",
                fontFamily = LocalAppFontFamily.current,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = LabColors.Secondary,
            )
            Spacer(Modifier.height(10.dp))
            val choices = listOf("Off", "5 sec", "10 sec", "15 sec")
            LabSegmented(
                options = choices,
                selectedIndex = choices.indexOf(settingsState.afterglowDuration).coerceAtLeast(0),
                onSelect = { idx ->
                    val chosen = choices[idx]
                    SettingsStore.setAfterglowDuration(context, chosen)
                    TransitionEngine.onSettingsChanged()
                },
                height = 42.dp,
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AutoMixControls(
    settingsState: SettingsUiState,
    statusText: String,
    isMixing: Boolean,
    onTest: () -> Unit,
) {
    val context = LocalContext.current
    val fontFamily = LocalAppFontFamily.current
    val lengths = listOf("Short", "Medium", "Long")
    val tempos = listOf("Off", "Close", "Full")
    val pickedStyle = CrossmixStyle.entries.firstOrNull {
        it.label.equals(settingsState.transitionMixStyle, ignoreCase = true) ||
            it.name.equals(settingsState.transitionMixStyle, ignoreCase = true)
    }
    val styleChips = remember {
        listOf(LabChip("Auto", "Auto")) + CrossmixStyle.entries.map { LabChip(it.label, it.label) }
    }

    Spacer(Modifier.height(14.dp))
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text("Mix Style", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = LabColors.Primary)
        Text("Auto picks from 27 beat, stem, filter, spin & drop styles per pair", fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 15.sp, color = LabColors.Secondary)
    }
    Spacer(Modifier.height(10.dp))
    LabChips(
        chips = styleChips,
        selectedKey = pickedStyle?.label ?: "Auto",
        onSelect = { key ->
            SettingsStore.setString(context, SettingsStore.KEY_TRANSITION_MIX_STYLE, key)
            TransitionEngine.onSettingsChanged()
        },
    )

    Spacer(Modifier.height(14.dp))
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text("Blend Length", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = LabColors.Primary)
        Text("Controls phrase overlap length between outgoing and incoming tracks", fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 15.sp, color = LabColors.Secondary)
    }
    Spacer(Modifier.height(8.dp))
    LabSegmented(
        options = lengths,
        selectedIndex = lengths.indexOfFirst { it.equals(settingsState.transitionMixLength, ignoreCase = true) }.let { if (it >= 0) it else 1 },
        onSelect = { idx ->
            SettingsStore.setString(context, SettingsStore.KEY_TRANSITION_MIX_LENGTH, lengths[idx])
            TransitionEngine.onSettingsChanged()
        },
        height = 40.dp,
    )

    Spacer(Modifier.height(14.dp))
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text("Tempo Match", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = LabColors.Primary)
        Text("Lock BPM subtly without artifacts (Close ±4%, Full ±8%)", fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 15.sp, color = LabColors.Secondary)
    }
    Spacer(Modifier.height(8.dp))
    LabSegmented(
        options = tempos,
        selectedIndex = tempos.indexOfFirst { it.equals(settingsState.transitionTempoMatch, ignoreCase = true) }.let { if (it >= 0) it else 2 },
        onSelect = { idx ->
            SettingsStore.setString(context, SettingsStore.KEY_TRANSITION_TEMPO_MATCH, tempos[idx])
            TransitionEngine.onSettingsChanged()
        },
        height = 40.dp,
    )

    Spacer(Modifier.height(10.dp))
    LabPanel {
        LabToggleRow(
            title = "Allow Stunt Drops",
            subtitle = "Permit backspins, tape stops, stutters & club cuts on compatible songs",
            checked = settingsState.transitionStunts,
            onCheckedChange = {
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_STUNTS, it)
                TransitionEngine.onSettingsChanged()
            },
        )
        LabToggleRow(
            title = "Always Mix Every Song",
            subtitle = "Overlap even when tempos or energy levels differ significantly",
            checked = settingsState.transitionAlwaysMix,
            onCheckedChange = {
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_ALWAYS_MIX, it)
                TransitionEngine.onSettingsChanged()
            },
        )
        LabToggleRow(
            title = "Keep Gapless Albums Intact",
            subtitle = "Skip mixing consecutive tracks from the same album",
            checked = settingsState.transitionGaplessAlbums,
            onCheckedChange = {
                SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSITION_GAPLESS_ALBUMS, it)
                TransitionEngine.onSettingsChanged()
            },
        )
    }

    Spacer(Modifier.height(10.dp))
    TestTransitionAction(
        statusText = statusText,
        isMixing = isMixing,
        onTest = onTest,
    )
}

@Composable
private fun TestTransitionAction(
    statusText: String,
    isMixing: Boolean,
    onTest: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        if (statusText.isNotBlank()) {
            Text(
                text = if (isMixing) "Live: $statusText" else statusText,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                color = if (isMixing) Color(0xFF8BE07A) else LabColors.Secondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(LabColors.Row)
                .clickable(onClick = onTest)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Test transition on this song",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = Color.White,
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun TransportTransitionsCard(settingsState: SettingsUiState) {
    val context = LocalContext.current
    val fontFamily = LocalAppFontFamily.current
    val fadeSec = (settingsState.transportFadeMs.toFloat() / 1000f).coerceIn(0.3f, 4f)
    val pickedEffect = TransportEffect.fromLabel(settingsState.transportEffect)
    val dim = animatedDim(!settingsState.transportFadeEnabled)

    TransitionHeading("Play, Pause, Skip & Song End")
    LabCard(padding = 14.dp) {
        LabToggleRow(
            title = "Smooth Transport & Song-End FX",
            subtitle = "Anti-click C++ DSP fade & layered effect on pause, resume, skip & track end",
            checked = settingsState.transportFadeEnabled,
            onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_TRANSPORT_FADE_ENABLED, it) },
        )
        LabCollapsible(visible = settingsState.transportFadeEnabled) {
            Column(Modifier.fillMaxWidth().graphicsLayer { alpha = dim }) {
                Spacer(Modifier.height(8.dp))
                LabPanel {
                    LabSlider(
                        label = "Fade Length",
                        valueText = String.format(Locale.ROOT, "%.1fs", fadeSec),
                        value = fadeSec,
                        onValueChange = { v ->
                            val snapped = ((v * 2f).roundToInt() * 500).coerceIn(300, 4_000)
                            SettingsStore.setInt(context, SettingsStore.KEY_TRANSPORT_FADE_MS, snapped)
                        },
                        valueRange = 0.3f..4f,
                        steps = 7,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Layered Effect",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
                LabChips(
                    chips = TransportEffect.entries.map { LabChip(it.label, it.label) },
                    selectedKey = pickedEffect.label,
                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_TRANSPORT_EFFECT, it) },
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LabColors.Row)
                        .clickable { TransportTransitions.testOnCurrentSong() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Test on this song",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun TransitionHeading(text: String) {
    Text(
        text = text,
        fontFamily = LocalAppFontFamily.current,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp,
        letterSpacing = (-0.2).sp,
        color = Color.White.copy(alpha = 0.82f),
        modifier = Modifier.padding(start = 4.dp, end = 16.dp, bottom = 10.dp),
    )
}

@Composable
private fun TransitionModeGrid(
    selected: TransitionModeChoice,
    modifier: Modifier = Modifier,
    card: @Composable (mode: TransitionModeChoice, opened: State<Float>) -> Unit,
) {
    val wide = if (selected in GridModes) selected else TransitionModeChoice.AUTOMIX
    val side = GridModes.filter { it != wide }
    val motions = GridModes.map { mode ->
        val isWide = mode == wide
        CardMotion(
            x = animateFloatAsState(if (isWide) 0f else side.indexOf(mode) * 0.5f, CardSpring, label = "trCardX"),
            width = animateFloatAsState(if (isWide) 1f else 0.5f, CardSpring, label = "trCardW"),
            row = animateFloatAsState(if (isWide) 1f else 0f, CardSpring, label = "trCardRow"),
            opened = animateFloatAsState(if (mode == selected) 1f else 0f, CardSpring, label = "trCardOpen"),
        )
    }

    Layout(
        content = { GridModes.forEachIndexed { i, mode -> card(mode, motions[i].opened) } },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val total = constraints.maxWidth
        val gap = CardGap.roundToPx()
        val rowStep = (SmallCardHeight + CardGap).toPx()
        val placeables = measurables.mapIndexed { i, measurable ->
            val width = (motions[i].width.value * (total + gap) - gap).roundToInt().coerceIn(1, total)
            measurable.measure(Constraints.fixedWidth(width))
        }
        val tops = motions.map { (it.row.value * rowStep).roundToInt() }
        val height = placeables.indices.maxOf { tops[it] + placeables[it].height }
        layout(total, height) {
            placeables.forEachIndexed { i, placeable ->
                placeable.place((motions[i].x.value * (total + gap)).roundToInt(), tops[i], zIndex = if (GridModes[i] == wide) 1f else 0f)
            }
        }
    }
}

@Composable
private fun TransitionModeCard(
    title: String,
    selected: Boolean,
    opened: State<Float>,
    onSelect: () -> Unit,
    picture: @Composable () -> Unit,
    options: @Composable ColumnScope.() -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    Layout(
        contents = listOf(
            { TransitionCardHeader(title, opened) },
            { LabStage { picture() } },
            { Column { LabCollapsible(selected) { options() } } },
        ),
        modifier = Modifier
            .pressBounce(interaction, pressedScale = 0.96f)
            .clip(CardShape)
            .background(LabColors.Card)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                enabled = !selected,
                role = Role.RadioButton,
                onClick = onSelect,
            ),
    ) { (header, stage, extras), constraints ->
        val pad = CardPadding.roundToPx()
        val space = 10.dp.roundToPx()
        val inner = (constraints.maxWidth - pad * 2).coerceAtLeast(0)
        val headerPlaceable = header.first().measure(Constraints(maxWidth = inner))
        val smallStage = (SmallCardHeight.roundToPx() - pad * 2 - headerPlaceable.height - space).coerceAtLeast(MinStageHeight.roundToPx())
        val open = opened.value
        val stageHeight = (smallStage + (BigStageHeight.roundToPx() - smallStage) * open).roundToInt().coerceAtLeast(1)
        val stagePlaceable = stage.first().measure(Constraints.fixed(inner, stageHeight))
        val extrasPlaceable = extras.firstOrNull()?.measure(Constraints(maxWidth = inner))
        val stageTop = pad + headerPlaceable.height + space
        val height = stageTop + stageHeight + (extrasPlaceable?.height ?: 0) + pad
        layout(constraints.maxWidth, height) {
            headerPlaceable.place(pad, pad)
            stagePlaceable.place(pad, stageTop)
            extrasPlaceable?.place(pad, stageTop + stageHeight)
        }
    }
}

@Composable
private fun TransitionCardHeader(title: String, opened: State<Float>) {
    val fontFamily = LocalAppFontFamily.current
    Box(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Text(
            text = title,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = LabColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Text(
            text = "SELECTED",
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = Color(0xFF8BE07A),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .graphicsLayer { alpha = opened.value.coerceIn(0f, 1f) },
        )
    }
}

// ── Live Animated Bow-Tie Transition Picture ──

private enum class TransitionStyle { Auto, Manual, CrossMix }

@Composable
private fun TransitionPicture(style: TransitionStyle, overlap: Float, active: Boolean) {
    val span by animateFloatAsState(overlap, spring(dampingRatio = 0.85f, stiffness = 200f), label = "trOverlap")
    val on by animateFloatAsState(if (active) 1f else 0f, tween(500), label = "trActive")
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held) { active }
    val level = remember { LevelFollower() }
    val tools = remember { TransitionPictureTools() }

    Canvas(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
        level.update(0.016f)
        tools.fitTo(density)
        val left = (size.width * 0.06f).coerceIn(10.dp.toPx(), 22.dp.toPx())
        val right = size.width - left
        val wide = (right - left).coerceAtLeast(1f)
        val shape = TransitionShape(
            left = left,
            right = right,
            cy = size.height / 2f,
            half = size.height * 0.3f,
            fadeStart = left + wide * (1f - span) / 2f,
            fade = (wide * span).coerceAtLeast(1f),
            manual = style == TransitionStyle.Manual,
        )
        val sweep = left + ((time.value * 0.16f) % 1f * 1.3f - 0.15f) * wide
        val breath = 0.94f + 0.1f * level.level * on

        drawWaveBars(shape, sweep, glow = on, breath = breath)
        if (style == TransitionStyle.CrossMix) drawKnot(tools, shape, time.value, on, level.punch)
        drawCrossLines(tools, shape, alpha = 0.5f + 0.3f * on)
    }
}

private class TransitionShape(
    val left: Float,
    val right: Float,
    val cy: Float,
    val half: Float,
    val fadeStart: Float,
    val fade: Float,
    val manual: Boolean,
) {
    val mid = left + (right - left) / 2f

    fun opening(x: Float): Float {
        val p = ((x - fadeStart) / fade).coerceIn(0f, 1f)
        val eased = if (manual) 0.35f * p + 0.65f * smoothStep(p) else smootherStep(p)
        return 1f - 2f * eased
    }
}

private class TransitionPictureTools {
    val upper = Path()
    val lower = Path()
    val strands = List(3) { Path() }
    var line = Stroke(1f)
        private set
    var haze = Stroke(1f)
        private set
    var strand = Stroke(1f)
        private set
    var strandHaze = Stroke(1f)
        private set
    private var fittedDensity = 0f
    private var glow: Brush? = null
    private var glowCenter = Offset.Zero
    private var glowRadius = 0f

    fun fitTo(density: Float) {
        if (density == fittedDensity) return
        fittedDensity = density
        line = Stroke(1.6f * density, cap = StrokeCap.Round)
        haze = Stroke(5f * density, cap = StrokeCap.Round)
        strand = Stroke(1.1f * density, cap = StrokeCap.Round)
        strandHaze = Stroke(6f * density, cap = StrokeCap.Round)
    }

    fun glowAt(center: Offset, radius: Float): Brush {
        val cached = glow
        if (cached != null && center == glowCenter && radius == glowRadius) return cached
        glowCenter = center
        glowRadius = radius
        return Brush.radialGradient(
            0f to Color.White,
            0.45f to Color.White.copy(alpha = 0.35f),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ).also { glow = it }
    }
}

private fun DrawScope.drawWaveBars(shape: TransitionShape, sweep: Float, glow: Float, breath: Float) {
    val step = 4.5.dp.toPx()
    val barWidth = 1.8.dp.toPx()
    val wide = shape.right - shape.left
    val count = ((wide - step) / step).toInt().coerceAtLeast(1)
    val start = shape.left + (wide - count * step) / 2f
    val sweepWidth = wide * 0.08f
    val tiny = 0.8.dp.toPx()
    for (i in 0..count) {
        val x = start + i * step
        val u = (x - shape.left) / wide
        val open = abs(shape.opening(x))
        val loud = barLevel(i, if (x < shape.mid) 0f else 2.9f)
        val near = if (glow > 0.01f) exp(-square((x - sweep) / sweepWidth)) * glow else 0f
        val edge = smoothStep((u / 0.08f).coerceIn(0f, 1f)) * smoothStep(((1f - u) / 0.08f).coerceIn(0f, 1f))
        val reach = max(shape.half * open * loud * (breath + 0.14f * near), tiny)
        val alpha = ((0.22f + 0.5f * open) * edge + 0.35f * near).coerceAtMost(1f)
        drawLine(Color.White.copy(alpha = alpha), Offset(x, shape.cy - reach), Offset(x, shape.cy + reach), barWidth, StrokeCap.Round)
    }
}

private fun DrawScope.drawCrossLines(tools: TransitionPictureTools, shape: TransitionShape, alpha: Float) {
    drawCrossLine(tools, tools.upper, shape, sign = 1f, alpha = alpha)
    drawCrossLine(tools, tools.lower, shape, sign = -1f, alpha = alpha)
}

private fun DrawScope.drawCrossLine(tools: TransitionPictureTools, path: Path, shape: TransitionShape, sign: Float, alpha: Float) {
    val step = 1.5.dp.toPx()
    path.reset()
    var x = shape.left
    path.moveTo(x, shape.cy - sign * shape.half * shape.opening(x))
    while (x < shape.right) {
        x = min(x + step, shape.right)
        path.lineTo(x, shape.cy - sign * shape.half * shape.opening(x))
    }
    drawPath(path, Color.White.copy(alpha = alpha * 0.1f), style = tools.haze)
    drawPath(path, Color.White.copy(alpha = alpha), style = tools.line)
}

private fun DrawScope.drawKnot(tools: TransitionPictureTools, shape: TransitionShape, time: Float, on: Float, punch: Float) {
    val center = Offset(shape.mid, shape.cy)
    val radius = max(shape.fade * 0.5f, size.height * 0.45f)
    val light = 0.07f + 0.08f * on + 0.16f * punch * on
    drawCircle(tools.glowAt(center, radius), radius, center, alpha = light)

    val reach = shape.fade * 0.55f + 8.dp.toPx()
    val step = 1.5.dp.toPx()
    tools.strands.forEachIndexed { k, path ->
        path.reset()
        val phase = k * 2.0944f + time * 1.4f
        var x = shape.mid - reach
        path.moveTo(x, shape.cy)
        while (x < shape.mid + reach) {
            x = min(x + step, shape.mid + reach)
            val d = (x - shape.mid) / reach
            val bell = square(1f - d * d)
            path.lineTo(x, shape.cy + shape.half * 0.5f * bell * sin(d * 7.5f + phase))
        }
        drawPath(path, Color.White.copy(alpha = 0.05f + 0.04f * on), style = tools.strandHaze)
        drawPath(path, Color.White.copy(alpha = 0.14f + 0.16f * on), style = tools.strand)
    }
}

private fun barLevel(index: Int, seed: Float): Float {
    val swell = 0.5f + 0.5f * sin(index * 0.31f + seed)
    val ripple = 0.5f + 0.5f * sin(index * 0.83f + seed * 1.7f)
    return 0.38f + 0.36f * swell + 0.16f * ripple + 0.1f * grain(index + (seed * 100f).toInt())
}

private fun grain(index: Int): Float {
    var h = index * 374761393 + 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

private fun square(x: Float) = x * x
private fun smoothStep(x: Float) = x * x * (3f - 2f * x)
private fun smootherStep(x: Float) = x * x * x * (x * (x * 6f - 15f) + 10f)
