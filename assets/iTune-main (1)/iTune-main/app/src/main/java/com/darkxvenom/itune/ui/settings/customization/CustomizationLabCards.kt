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

package com.darkxvenom.itune.ui.settings.customization

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal val CustomisePageMargin = 20.dp
internal const val MaxCoverRadiusDp = 36
internal const val DefaultCoverRadiusDp = 8

internal val VisualCardShape = RoundedCornerShape(22.dp)
internal val VisualSliderCardShape = RoundedCornerShape(20.dp)
internal val VisualPillShape = RoundedCornerShape(14.dp)
internal val VisualPreviewWidth = 133.dp
internal val VisualBlurPreviewWidth = 104.dp
internal val VisualStyleCardHeight = 188.dp
internal val VisualCardTextInset = 22.dp

private val VisualHighlightColor = Color.White.copy(alpha = 0.9f)
private val SwatchWidth = 146.dp
private val SwatchHeight = 135.dp
private val SwatchColor = Color(0xFFD9D9D9)
private val ArcGap = 19.dp
private val ArcTail = 12.dp
internal val VisualFrameFill = Color(0xFF2B2B2D)
internal val VisualArtFill = Brush.verticalGradient(listOf(Color(0xFF636365), Color(0xFF3F3F41)))
internal val VisualInk = Color.White.copy(alpha = 0.92f)
internal val VisualBone = Color.White.copy(alpha = 0.22f)
internal val VisualBoneDim = Color.White.copy(alpha = 0.11f)

@Composable
internal fun CustomisationSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = LabColors.Secondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search styles, liquid glass, swipes, lyrics...",
                    fontFamily = fontFamily,
                    fontSize = 14.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                ),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
internal fun VisualCardTitle(
    title: String,
    canReset: Boolean = false,
    onReset: (() -> Unit)? = null,
    endPadding: Dp = VisualCardTextInset,
) {
    val fontFamily = LocalAppFontFamily.current
    val haptic = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = VisualCardTextInset, top = VisualCardTextInset, end = endPadding),
    ) {
        Text(
            text = title,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 17.sp,
            letterSpacing = (-0.03).em,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (onReset != null) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reset",
                tint = Color.White.copy(alpha = if (canReset) 0.85f else 0.25f),
                modifier = Modifier
                    .offset(x = 2.dp, y = (-1).dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canReset) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onReset()
                    }
                    .padding(6.dp),
            )
        }
    }
}

@Composable
internal fun CustomPreviewFrame(
    modifier: Modifier = Modifier,
    width: Dp = VisualPreviewWidth,
    top: Dp = 23.dp,
    floating: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val frameShape = if (floating) RoundedCornerShape(15.dp) else RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
    Box(
        modifier = modifier
            .padding(top = top, end = 18.dp, bottom = if (floating) 18.dp else 0.dp)
            .width(width)
            .fillMaxHeight()
            .clip(frameShape)
            .background(VisualFrameFill)
            .then(
                if (floating) {
                    Modifier
                } else {
                    Modifier.drawWithCache {
                        val fadeTop = size.height * 0.72f
                        val foot = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to LabColors.Card,
                            startY = fadeTop,
                            endY = size.height,
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(foot, topLeft = Offset(0f, fadeTop))
                        }
                    }
                },
            ),
        content = content,
    )
}

@Composable
internal fun CoverRoundingVisualCard(
    radiusDp: Int,
    onRadiusChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    val haptic = LocalHapticFeedback.current
    var lastTick by remember { mutableIntStateOf(radiusDp / 4) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(VisualStyleCardHeight)
                .clip(VisualCardShape)
                .background(LabColors.Card)
                .border(0.6.dp, Color.White.copy(alpha = 0.08f), VisualCardShape),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = radiusDp.coerceIn(0, MaxCoverRadiusDp).toFloat().dp.toPx()
                val left = size.width - SwatchWidth.toPx()
                val bottom = SwatchHeight.toPx()
                drawRoundRect(
                    color = SwatchColor,
                    topLeft = Offset(left, -r),
                    size = Size(size.width - left + r, bottom + r),
                    cornerRadius = CornerRadius(r, r),
                )
                val gap = ArcGap.toPx()
                val tail = ArcTail.toPx()
                val arcR = r + gap
                val x = left - gap
                val y = bottom + gap
                val path = Path().apply {
                    moveTo(x, y - arcR - tail)
                    lineTo(x, y - arcR)
                    arcTo(
                        rect = Rect(left = x, top = y - arcR * 2f, right = x + arcR * 2f, bottom = y),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = -90f,
                        forceMoveTo = false,
                    )
                    lineTo(x + arcR + tail, y)
                }
                drawPath(path = path, color = Color.White, style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round))
            }
            VisualCardTitle(
                title = "Cover Rounding",
                canReset = abs(radiusDp - DefaultCoverRadiusDp) >= 1,
                onReset = { onRadiusChange(DefaultCoverRadiusDp) },
            )
            BasicText(
                text = "${radiusDp}dp",
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    letterSpacing = (-0.045).em,
                    color = Color.White,
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = VisualCardTextInset, bottom = 24.dp),
            )
        }

        Spacer(Modifier.height(11.dp))

        CustomisationSliderCard(
            title = "Customize Corner Curve",
            startLabel = "Square",
            endLabel = "More Rounded",
            fraction = radiusDp / MaxCoverRadiusDp.toFloat(),
            onFractionChange = { f ->
                val next = (f * MaxCoverRadiusDp).roundToInt().coerceIn(0, MaxCoverRadiusDp)
                val tick = next / 4
                if (tick != lastTick) {
                    lastTick = tick
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onRadiusChange(next)
            },
        )
    }
}

@Composable
internal fun CustomisationSliderCard(
    title: String,
    startLabel: String,
    endLabel: String,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    enabled: Boolean = true,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(VisualSliderCardShape)
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), VisualSliderCardShape)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(start = VisualCardTextInset, end = VisualCardTextInset, top = 16.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                letterSpacing = (-0.02).em,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (valueText != null) {
                Text(
                    text = valueText,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        VisualBareSlider(fraction = fraction, onFractionChange = onFractionChange, enabled = enabled)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(startLabel, fontFamily = fontFamily, fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
            Text(endLabel, fontFamily = fontFamily, fontSize = 10.sp, color = Color.White.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun VisualBareSlider(fraction: Float, onFractionChange: (Float) -> Unit, enabled: Boolean) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val shown = fraction.coerceIn(0f, 1f)
    val currentShown by rememberUpdatedState(shown)
    val currentOnChange by rememberUpdatedState(onFractionChange)
    fun updateFromX(x: Float) {
        currentOnChange((x / widthPx).coerceIn(0f, 1f))
    }
    var dragX by remember { mutableFloatStateOf(0f) }
    val dragState = rememberDraggableState { delta ->
        dragX += delta
        updateFromX(dragX)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) { if (enabled) detectTapGestures { offset -> updateFromX(offset.x) } }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { dragX = currentShown * widthPx },
            ),
    ) {
        val y = size.height / 2f
        val stroke = 3.2.dp.toPx()
        val start = stroke / 2f
        val end = size.width - stroke / 2f
        drawLine(Color.White.copy(alpha = 0.2f), Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
        drawLine(Color.White, Offset(start, y), Offset(start + (end - start) * shown, y), stroke, StrokeCap.Round)
    }
}

@Composable
internal fun <T> StylePagerVisualSection(
    category: String,
    styles: List<T>,
    selected: T,
    nameOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    caption: String = "Swipe to preview · Tap a card to apply",
    preview: @Composable BoxScope.(T) -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val pagerState = rememberPagerState(initialPage = styles.indexOf(selected).coerceAtLeast(0)) { styles.size }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(start = CustomisePageMargin, end = CustomisePageMargin + 12.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val style = styles[page]
            VisualStyleCard(
                category = category,
                title = nameOf(style),
                highlighted = style == selected,
                onClick = {
                    if (style != selected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(style)
                    }
                    if (pagerState.currentPage != page) scope.launch { pagerState.animateScrollToPage(page) }
                },
            ) { preview(style) }
        }
        Text(
            text = caption,
            fontFamily = fontFamily,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.padding(start = CustomisePageMargin, top = 8.dp),
        )
    }
}

@Composable
internal fun VisualStyleCard(
    category: String,
    title: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable BoxScope.() -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val ring by animateColorAsState(
        targetValue = if (highlighted) VisualHighlightColor else Color.Transparent,
        animationSpec = tween(220),
        label = "visualStyleRing",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressBounce(interaction, pressedScale = 0.97f)
            .fillMaxWidth()
            .heightIn(min = VisualStyleCardHeight)
            .clip(VisualCardShape)
            .background(LabColors.Card)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(modifier = Modifier.matchParentSize()) {
            CustomPreviewFrame(modifier = Modifier.align(Alignment.BottomEnd), content = preview)
        }
        Text(
            text = category,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = (-0.03).em,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(start = VisualCardTextInset, top = VisualCardTextInset),
        )
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.04).em,
                color = Color.White,
            ),
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 30.sp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = VisualCardTextInset, top = 74.dp, bottom = 24.dp, end = VisualPreviewWidth + 24.dp),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(if (highlighted) 2.dp else 0.6.dp, if (highlighted) ring else Color.White.copy(alpha = 0.08f), VisualCardShape),
        )
    }
}

@Composable
internal fun EffectVisualCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    previewWidth: Dp = VisualPreviewWidth,
    floatingPreview: Boolean = false,
    canReset: Boolean = false,
    onReset: (() -> Unit)? = null,
    switchEnabled: Boolean = true,
    preview: @Composable BoxScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = VisualStyleCardHeight)
            .clip(VisualCardShape)
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), VisualCardShape),
    ) {
        Box(modifier = Modifier.matchParentSize()) {
            CustomPreviewFrame(
                modifier = Modifier.align(Alignment.BottomEnd),
                width = previewWidth,
                top = 60.dp,
                floating = floatingPreview,
                content = preview,
            )
        }
        VisualCardTitle(
            title = title,
            canReset = canReset,
            onReset = onReset,
            endPadding = 104.dp,
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp),
        ) {
            AppleGlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = switchEnabled,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = VisualCardTextInset,
                    top = 56.dp,
                    end = previewWidth + 26.dp,
                    bottom = if (value != null) 66.dp else 18.dp,
                ),
            content = content,
        )
        if (value != null) {
            BasicText(
                text = value,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.04).em,
                    color = Color.White,
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = VisualCardTextInset, bottom = 22.dp),
            )
        }
    }
}

@Composable
internal fun MiniPillSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(VisualPillShape)
            .background(LabColors.Row)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Text(
            text = title,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp),
        )
        AppleGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            compact = true,
        )
    }
}

@Composable
internal fun MiniSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
) {
    val fontFamily = LocalAppFontFamily.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(3.dp),
    ) {
        val seg = maxWidth / options.size.coerceAtLeast(1)
        val xOff by animateDpAsState(
            targetValue = seg * selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
            label = "miniSegOffset",
        )
        Box(
            Modifier
                .offset(x = xOff)
                .width(seg)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { idx, label ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = enabled) { onSelect(idx) },
                ) {
                    Text(
                        text = label,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (idx == selectedIndex) Color.Black else Color.White.copy(alpha = 0.82f),
                    )
                }
            }
        }
    }
}
