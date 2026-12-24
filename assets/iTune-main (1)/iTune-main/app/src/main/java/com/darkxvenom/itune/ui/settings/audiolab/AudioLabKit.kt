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

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.LabAudioTap
import com.darkxvenom.itune.audio.LabSpectrumAnalyzer
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal object LabColors {
    val Card = Color(0xFF1C1C1E)
    val Stage = Color(0xFF0E0E10)
    val StageLine = Color(0xFF2E2E32)
    val Row = Color(0xFF26262A)
    val RowSelected = Color(0xFF34343A)
    val Chip = Color(0xFF232327)
    val Primary = Color.White
    val Secondary = Color(0xFF9A9AA0)
    val Faint = Color(0xFF5C5C63)
    val Ink = Color(0xFF8A8A92)

    val Nodes = listOf(
        Color(0xFFF28BA8),
        Color(0xFFF2A46B),
        Color(0xFFF2D46B),
        Color(0xFF8FD98B),
        Color(0xFF6BD9C4),
        Color(0xFF6BBAF2),
        Color(0xFF8C9EF2),
        Color(0xFFB98CF2),
        Color(0xFFE08CF2),
        Color(0xFFF26B6B),
    )

    fun node(index: Int): Color = Nodes[((index % Nodes.size) + Nodes.size) % Nodes.size]
}

@Composable
internal fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "labPressBounce",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
internal fun LabCard(
    modifier: Modifier = Modifier,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(padding),
        content = content,
    )
}

@Composable
internal fun LabStage(
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(LabColors.Stage)
            .border(1.dp, LabColors.StageLine, shape),
    ) {
        content()
    }
}

@Composable
internal fun LabToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingDot: Boolean = false,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingDot) {
            val dotColor by animateColorAsState(
                targetValue = if (checked) Color(0xFF8BE07A) else Color(0xFF5C5C63),
                animationSpec = tween(220),
                label = "labLeadDot",
            )
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = if (enabled) LabColors.Primary else LabColors.Faint,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = if (enabled) LabColors.Secondary else LabColors.Faint,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        AppleGlassSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
internal fun LabSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
) {
    val fontFamily = LocalAppFontFamily.current
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    fun dispatchFraction(f: Float) {
        val raw = valueRange.start + f.coerceIn(0f, 1f) * span
        val snapped = if (steps > 0) {
            val stepCount = steps + 1
            valueRange.start + ((raw - valueRange.start) / span * stepCount).roundToInt() * (span / stepCount)
        } else {
            raw
        }
        currentOnValueChange(snapped.coerceIn(valueRange.start, valueRange.endInclusive))
    }

    Column(modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (enabled) LabColors.Primary else LabColors.Faint,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (enabled) LabColors.Primary else LabColors.Faint,
            )
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .then(
                    if (enabled) {
                        Modifier
                            .pointerInput(valueRange, steps) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    dispatchFraction(offset.x / w)
                                }
                            }
                            .pointerInput(valueRange, steps) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    dispatchFraction(change.position.x / w)
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (enabled) 0.16f else 0.08f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Color.White else Color.White.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
internal fun LabPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LabColors.Row)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
internal fun LabCollapsible(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(220, 60)),
        exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140)),
    ) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
internal fun LabSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            letterSpacing = 1.3.sp,
            color = LabColors.Secondary,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
internal fun LabTextAction(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    onClick: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !busy, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val turn = if (busy) {
                rememberInfiniteTransition(label = "labBusy")
                    .animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "labTurn")
            } else {
                null
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Color.White else LabColors.Faint,
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = turn?.value ?: 0f },
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            color = if (enabled) Color.White else LabColors.Faint,
        )
    }
}

internal data class LabChip(val key: String, val label: String, val dot: Color? = null)

@Composable
internal fun LabChips(
    chips: List<LabChip>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: ((String) -> Unit)? = null,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        chips.forEach { chip ->
            key(chip.key) { LabChipPill(chip, chip.key == selectedKey, onSelect, onLongPress) }
        }
        trailing()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabChipPill(
    chip: LabChip,
    selected: Boolean,
    onSelect: (String) -> Unit,
    onLongPress: ((String) -> Unit)?,
) {
    val fontFamily = LocalAppFontFamily.current
    val bg by animateColorAsState(if (selected) Color.White else LabColors.Chip, tween(180), label = "labChipBg")
    val fg by animateColorAsState(if (selected) Color.Black else Color.White, tween(180), label = "labChipFg")
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(bg)
            .then(
                if (onLongPress != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(chip.key) },
                        onLongClick = { onLongPress(chip.key) },
                    )
                } else {
                    Modifier.clickable(interaction, null) { onSelect(chip.key) }
                },
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chip.dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(chip.dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = chip.label,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
internal fun LabSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
) {
    val fontFamily = LocalAppFontFamily.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(LabColors.Card)
            .border(1.dp, LabColors.StageLine, RoundedCornerShape(height / 2))
            .padding(4.dp),
    ) {
        val segment = maxWidth / options.size.coerceAtLeast(1)
        val offset by animateDpAsState(
            targetValue = segment * selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
            label = "labSegOffset",
        )
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height / 2))
                .background(Color.White),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, label ->
                val color by animateColorAsState(
                    targetValue = if (index == selectedIndex) Color.Black else Color.White,
                    animationSpec = tween(160),
                    label = "labSegText",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(height / 2))
                        .clickable(remember { MutableInteractionSource() }, null) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun animatedDim(off: Boolean): Float =
    animateFloatAsState(if (off) 0.45f else 1f, tween(220), label = "labDim").value

@Composable
internal fun rememberOnScreen(): MutableState<Boolean> = remember { mutableStateOf(true) }

@Composable
internal fun Modifier.trackOnScreen(state: MutableState<Boolean>): Modifier {
    val view = LocalView.current
    return onGloballyPositioned { coords ->
        val bounds = coords.boundsInWindow()
        val visible = bounds.height > 0f && bounds.bottom > 0f && bounds.top < view.height
        if (visible != state.value) state.value = visible
    }
}

@Composable
internal fun ListenToAudio() {
    DisposableEffect(Unit) {
        LabAudioTap.listen()
        onDispose { LabAudioTap.stopListening() }
    }
}

@Composable
internal fun rememberLabTime(held: State<Boolean>, moving: () -> Boolean = { true }): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    val currentMoving by rememberUpdatedState(moving)
    LaunchedEffect(held) {
        var last = 0L
        while (true) {
            if (held.value) {
                snapshotFlow { held.value }.first { !it }
                last = 0L
            }
            if (!currentMoving()) {
                delay(220)
                last = 0L
                continue
            }
            withFrameNanos { now ->
                if (last != 0L) time.floatValue += ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
            }
        }
    }
    return time
}

internal class LevelFollower {
    private val scratch = FloatArray(1024)
    var level = 0f
        private set
    var punch = 0f
        private set
    private var slow = 0f

    fun update(dt: Float) {
        val now = if (LabAudioTap.isLive) {
            LabAudioTap.level(scratch)
        } else {
            val viz = AudioEngineManager.visualizerManager.stats.value
            (viz.bass * 0.55f + viz.mid * 0.30f + viz.treble * 0.15f).coerceIn(0f, 1f)
        }
        level += (now - level) * (if (now > level) 0.5f else 0.12f)
        slow += (now - slow) * 0.03f
        val p = ((now - slow * 1.25f) * 6f).coerceIn(0f, 1f)
        punch = if (p > punch) p else (punch - dt * 3f).coerceAtLeast(0f)
    }
}

internal class PictureClock {
    val level = LevelFollower()
    private var lastTime = -1f
    var dt = 0f
        private set

    fun tick(t: Float) {
        if (t == lastTime) {
            dt = 0f
            return
        }
        dt = if (lastTime < 0f) 0f else (t - lastTime).coerceIn(0f, 0.05f)
        level.update(dt)
        lastTime = t
    }
}

@Composable
internal fun PictureCanvas(draw: DrawScope.(t: Float, clock: PictureClock) -> Unit) {
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held)
    val clock = remember { PictureClock() }
    Canvas(Modifier.fillMaxSize().trackOnScreen(onScreen)) {
        val t = time.value
        clock.tick(t)
        draw(t, clock)
    }
}

internal class LabSpectrum(val count: Int) {
    private val analyzer = LabSpectrumAnalyzer(
        DoubleArray(count) { i -> 45.0 * (14_000.0 / 45.0).pow(i / (count - 1.0)) },
    )
    val values = FloatArray(count)
    private var lastUpdateMs = 0L

    fun update() {
        val now = SystemClock.uptimeMillis()
        if (now - lastUpdateMs < 8) return
        val dt = if (lastUpdateMs == 0L) 0f else ((now - lastUpdateMs) / 1000f).coerceAtMost(0.05f)
        lastUpdateMs = now
        val live = analyzer.update()
        val idleTime = now / 1000f
        val up = 1f - exp(-dt * 30f)
        val down = 1f - exp(-dt * 7f)
        for (i in 0 until count) {
            val target = if (live) {
                val tilt = 14f * i / (count - 1f)
                ((analyzer.levels[i] + tilt + 66f) / 54f).coerceIn(0f, 1f)
            } else {
                0.17f + 0.1f * sin(idleTime * 1.3f + i * 0.62f) + 0.05f * sin(idleTime * 2.1f - i * 1.13f)
            }
            values[i] += (target - values[i]) * (if (target > values[i]) up else down)
        }
    }
}

@Composable
internal fun rememberLabSpectrum(count: Int): LabSpectrum = remember(count) { LabSpectrum(count) }

@Composable
internal fun LabBars(
    spectrum: LabSpectrum,
    hidden: State<Boolean>,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF4C4C52),
    resolution: Float = 1f,
    depth: Float = 0f,
    fill: Float = 0.5f,
    detail: Boolean = false,
) {
    val onScreen = rememberOnScreen()
    val paused = remember(onScreen, hidden) { derivedStateOf { !onScreen.value || hidden.value } }
    val time = rememberLabTime(paused)
    val shown = remember { FloatArray(spectrum.count) }
    val lastSample = remember { floatArrayOf(-1f) }

    Canvas(modifier.trackOnScreen(onScreen)) {
        val t = time.value
        spectrum.update()
        val r = resolution.coerceIn(0f, 1f)
        val bars = (7 + (spectrum.count - 7) * r).roundToInt().coerceIn(1, spectrum.count)
        val hold = (1f - r) * 0.16f
        if (lastSample[0] < 0f || t - lastSample[0] >= hold || t < lastSample[0]) {
            lastSample[0] = t
            for (b in 0 until bars) {
                val from = b * spectrum.count / bars
                val to = ((b + 1) * spectrum.count / bars).coerceAtLeast(from + 1)
                var sum = 0f
                for (i in from until to) sum += spectrum.values[i]
                shown[b] = sum / (to - from)
            }
        }
        val levels = if (r >= 0.95f) 0 else (3 + 45 * r * r).roundToInt()

        if (depth > 0.01f) {
            for (layer in 2 downTo 1) {
                val shift = layer * 8.dp.toPx() * depth
                drawBars(shown, bars, levels, r, fill, detail, color.copy(alpha = color.alpha * 0.35f * depth / layer), shift, -shift)
            }
        }
        drawBars(shown, bars, levels, r, fill, detail, color, 0f, 0f)
    }
}

private fun DrawScope.drawBars(
    values: FloatArray,
    bars: Int,
    levels: Int,
    resolution: Float,
    fill: Float,
    detail: Boolean,
    color: Color,
    dx: Float,
    dy: Float,
) {
    val slot = size.width / bars
    val barWidth = (slot * fill).coerceAtLeast(1.dp.toPx())
    val maxHeight = size.height
    for (b in 0 until bars) {
        val q = if (levels == 0) values[b] else (values[b] * levels).roundToInt() / levels.toFloat()
        val x = b * slot + (slot - barWidth) / 2 + dx
        if (resolution < 0.45f) {
            val cell = barWidth
            val pitch = cell * 1.25f
            val count = ceil(q * maxHeight / pitch).toInt().coerceAtLeast(1)
            for (k in 0 until count) {
                drawRect(color, Offset(x, size.height - (k + 1) * pitch + dy), Size(cell, cell))
            }
        } else {
            val height = (q * maxHeight).coerceAtLeast(barWidth)
            drawRoundRect(
                color,
                Offset(x, size.height - height + dy),
                Size(barWidth, height),
                CornerRadius(barWidth / 2),
            )
            if (detail && resolution > 0.85f && b < bars - 1) {
                val between = (values[b] + values[b + 1]) / 2 * maxHeight * 0.7f
                val lineX = x + barWidth + (slot - barWidth) / 2
                drawLine(
                    color.copy(alpha = color.alpha * 0.55f * (resolution - 0.85f) / 0.15f),
                    Offset(lineX, size.height + dy),
                    Offset(lineX, size.height - between + dy),
                    1.dp.toPx(),
                )
            }
        }
    }
}

@Composable
internal fun LabSelect(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    mutedIndex: Int = 0,
    maxListHeight: Dp = 240.dp,
) {
    val fontFamily = LocalAppFontFamily.current
    var open by rememberSaveable { mutableStateOf(false) }
    val chevron by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "labSelectChevron",
    )
    val edge by animateColorAsState(
        targetValue = if (open) Color(0xFF3C3C42) else Color(0xFF2A2A2F),
        animationSpec = tween(180),
        label = "labSelectEdge",
    )
    val listScroll = rememberScrollState()
    val rowHeight = with(LocalDensity.current) { 44.dp.roundToPx() }
    val bringIntoView = remember { BringIntoViewRequester() }
    val shape = RoundedCornerShape(16.dp)

    BackHandler(enabled = open) { open = false }
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        listScroll.scrollTo(((selectedIndex - 2) * rowHeight).coerceAtLeast(0))
        delay(240)
        bringIntoView.bringIntoView()
    }

    Column(
        modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .clip(shape)
            .background(Color(0xFF141416))
            .border(1.dp, edge, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { open = !open }
                .padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = options.getOrNull(selectedIndex).orEmpty(),
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = if (selectedIndex == mutedIndex) LabColors.Secondary else LabColors.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = if (open) Color.White else LabColors.Secondary,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = chevron },
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) + fadeIn(tween(160, 40)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
        ) {
            Column {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(Color(0xFF2A2A2F)))
                Column(
                    Modifier
                        .heightIn(max = maxListHeight)
                        .verticalScroll(listScroll)
                        .padding(6.dp),
                ) {
                    options.forEachIndexed { index, label ->
                        val picked = index == selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (picked) LabColors.Row else Color.Transparent)
                                .selectable(selected = picked, role = Role.RadioButton) {
                                    onSelect(index)
                                    open = false
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                fontFamily = fontFamily,
                                fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.5.sp,
                                color = if (picked) LabColors.Primary else LabColors.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (picked) {
                                Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PresetNameDialog(
    title: String,
    subtitle: String,
    initialName: String,
    placeholder: String,
    takenNames: List<String>,
    onConfirm: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    var field by remember { mutableStateOf(TextFieldValue(initialName, TextRange(initialName.length))) }
    val typed = field.text.trim()
    val taken = typed.isNotEmpty() && !typed.equals(initialName.trim(), ignoreCase = true) &&
        takenNames.any { it.trim().equals(typed, ignoreCase = true) }
    val canSave = typed.isNotEmpty() && !taken
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        if (!canSave) return
        keyboard?.hide()
        onConfirm(typed)
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1C1C1E))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = Color.White)
                    Text(subtitle, fontFamily = fontFamily, fontSize = 12.5.sp, color = LabColors.Secondary)
                }
                if (onDelete != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2C2C2E))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete preset", tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("NAME", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.1.sp, color = LabColors.Secondary)
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF101012))
                    .border(0.8.dp, if (taken) Color(0xFFFF8A80) else Color(0xFF2E2E32), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (field.text.isEmpty()) {
                    Text(placeholder, fontFamily = fontFamily, fontSize = 14.5.sp, color = LabColors.Faint)
                }
                BasicTextField(
                    value = field,
                    onValueChange = { if (it.text.length <= 32) field = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = fontFamily, fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
            if (taken) {
                Spacer(Modifier.height(6.dp))
                Text("A preset with this name already exists", fontFamily = fontFamily, fontSize = 12.sp, color = Color(0xFFFF8A80))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C2E))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(if (canSave) Color.White else Color(0xFF3A3A3E))
                        .clickable(enabled = canSave, onClick = { submit() }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Save", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (canSave) Color.Black else LabColors.Faint)
                }
            }
        }
    }
}
