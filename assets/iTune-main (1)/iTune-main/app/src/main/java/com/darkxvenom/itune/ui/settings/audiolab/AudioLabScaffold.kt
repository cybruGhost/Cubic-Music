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

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.artist.components.LocalAppBackdrop
import com.darkxvenom.itune.ui.artist.components.TopFadeBlur
import com.darkxvenom.itune.ui.artist.components.stableStatusBarInsets
import com.darkxvenom.itune.ui.player.flagship.FlagshipBlurCache
import com.darkxvenom.itune.ui.theme.AppleOledBlack
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val PageBackdrop = Color(0xFF141416)
private val SheetColor = Color.Black
private val SheetCorner = 40.dp
private val SheetShape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)
private val ContentMaxWidth = 680.dp
private val SideMargin = 20.dp
private val BackSize = 40.dp
internal val LabArtOverhang = 64.dp

private const val LabBackdropMaxStep = 60
private val LabBackdropShapes = Array(LabBackdropMaxStep + 1) { step ->
    RoundedCornerShape((step * 0.5f).dp)
}

internal class LabTitle(
    val first: String,
    val second: String,
    val firstSize: TextUnit = 42.sp,
    val secondSize: TextUnit = 46.sp,
    val firstDim: Boolean = false,
    val secondDim: Boolean = false,
    val secondBadge: String? = null,
)

/**
 * Audio Lab page shell: dotted grid backdrop with bold two-line title and live animated artwork
 * tucked behind a 40dp rounded black sheet. As the sheet scrolls over the header, the backdrop
 * scales down, rounds its corners, dims, and blurs smoothly.
 */
@Composable
internal fun AudioLabPage(
    title: LabTitle,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String? = null,
    subtitle: String? = null,
    headerActions: @Composable RowScope.() -> Unit = {},
    art: (@Composable BoxScope.(hidden: State<Boolean>) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val statusTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    val navBottom = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = navBottom + if (hasMiniPlayer) 104.dp else 32.dp
    val collapsedTitle = if (title.second.isNotEmpty()) "${title.first} ${title.second}".trim() else title.first

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val wide = maxWidth > ContentMaxWidth + SideMargin * 2
        val inset = if (wide) (maxWidth - ContentMaxWidth) / 2 + SideMargin else SideMargin
        val titleScale = (maxWidth / 400.dp).coerceIn(0.95f, 1.55f)
        val viewport = maxHeight

        SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
            val headerHeight = subcompose("measure") {
                LabHeader(title, subtitle, inset, statusTop, titleScale)
            }.maxOfOrNull { it.measure(loose).height } ?: 0
            val headerDp = headerHeight.toDp()

            val backdrop = subcompose("backdrop") {
                LabBackdrop(scroll, headerHeight) {
                    if (art != null) {
                        val hidden = remember(headerHeight) { derivedStateOf { scroll.value >= headerHeight * 0.6f } }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .fillMaxWidth(if (wide) 0.42f else 0.52f)
                                .height(headerDp + LabArtOverhang)
                                .padding(top = statusTop + 20.dp),
                        ) { art(hidden) }
                    }
                    LabHeader(title, subtitle, inset, statusTop, titleScale)
                }
            }.map { it.measure(constraints) }

            val body = subcompose("body") {
                Box(Modifier.fillMaxSize().graphicsLayer()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        Spacer(Modifier.height(headerDp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = viewport - headerDp + SheetCorner)
                                .background(SheetColor, SheetShape),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = ContentMaxWidth)
                                    .fillMaxWidth()
                                    .padding(horizontal = SideMargin)
                                    .padding(top = 28.dp, bottom = bottomClearance),
                                content = content,
                            )
                        }
                    }

                    LabTopScrim(scroll = scroll, headerHeight = headerHeight, statusTop = statusTop)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = inset, end = inset, top = statusTop + 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LabBackButton(onBack = onBack)
                        if (backLabel != null) {
                            Text(
                                text = backLabel,
                                fontFamily = LocalAppFontFamily.current,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .graphicsLayer {
                                        val p = (scroll.value / headerHeight.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
                                    }
                                    .clickable(onClick = onBack),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                                .graphicsLayer {
                                    val reach = (headerHeight - (statusTop + 60.dp).toPx()).coerceAtLeast(1f)
                                    alpha = ((scroll.value - reach * 0.72f) / 40.dp.toPx()).coerceIn(0f, 1f)
                                },
                        ) {
                            Text(
                                text = collapsedTitle,
                                fontFamily = LocalAppFontFamily.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        headerActions()
                    }
                }
            }.map { it.measure(constraints) }

            layout(constraints.maxWidth, constraints.maxHeight) {
                backdrop.forEach { it.place(0, 0) }
                body.forEach { it.place(0, 0) }
            }
        }
    }
}

@Composable
private fun LabBackdrop(scroll: ScrollState, headerHeight: Int, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val covered = (scroll.value / headerHeight.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                val scale = 1f - 0.07f * covered
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
                alpha = 1f - 0.4f * covered
                shape = LabBackdropShapes[(covered * LabBackdropMaxStep + 0.5f).toInt()]
                clip = covered > 0f
                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    FlagshipBlurCache.get(18.dp.toPx() * covered, TileMode.Decal)
                } else {
                    null
                }
            }
            .background(PageBackdrop)
            .dotGrid(),
        content = content,
    )
}

@Composable
internal fun LabSheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontFamily = LocalAppFontFamily.current,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        letterSpacing = (-0.02).em,
        color = Color(0xFF8E8E93),
        modifier = modifier.padding(start = 4.dp, top = 6.dp, bottom = 12.dp),
    )
}

@Composable
internal fun LabGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Color(0xFF1A1A1C))
            .padding(12.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun LabHeader(
    title: LabTitle,
    subtitle: String?,
    inset: Dp,
    statusTop: Dp,
    scale: Float,
) {
    val fontFamily = LocalAppFontFamily.current
    val fontScale = LocalDensity.current.fontScale
    val keep = fontScale.coerceAtMost(1.15f) / fontScale * scale
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = inset, end = inset, top = statusTop + 14.dp + BackSize + 18.dp, bottom = SheetCorner + 26.dp),
    ) {
        Text(
            text = title.first,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = title.firstSize * keep,
            lineHeight = title.firstSize * keep * 0.95f,
            letterSpacing = (-0.035).em,
            color = if (title.firstDim) Color(0xFF8A8A8E) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            softWrap = false,
        )
        if (title.second.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title.second,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = title.secondSize * keep,
                    lineHeight = title.secondSize * keep * 0.92f,
                    letterSpacing = (-0.04).em,
                    color = if (title.secondDim) Color(0xFF8A8A8E) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    modifier = Modifier.offset(y = (-2).dp),
                )
                title.secondBadge?.let { badge ->
                    Spacer(Modifier.width(12.dp))
                    LabBadge(badge)
                }
            }
        }
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 0.06.em,
                color = Color(0xFF8A8A8E),
                maxLines = 2,
                modifier = Modifier.widthIn(max = 240.dp),
            )
        }
    }
}

@Composable
private fun LabBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF2C2C2E))
            .border(1.5.dp, Color(0xFFFFF59D), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.08.em,
            color = Color(0xFFFFD866),
            maxLines = 1,
        )
    }
}

@Composable
private fun LabTopScrim(scroll: ScrollState, headerHeight: Int, statusTop: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(statusTop + 68.dp)
            .graphicsLayer {
                val reach = headerHeight - (statusTop + 68.dp).toPx()
                alpha = ((scroll.value - reach) / 48.dp.toPx()).coerceIn(0f, 1f)
            }
            .background(Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0.88f), Color.Transparent))),
    )
}

@Composable
internal fun LabBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(BackSize)
            .clip(CircleShape)
            .background(Color(0xFF2C2C2E).copy(alpha = 0.92f))
            .clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_back_ios),
            contentDescription = "Back",
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

internal fun Modifier.dotGrid(): Modifier = drawWithCache {
    val step = 12.dp.toPx().roundToInt().coerceAtLeast(2)
    val tile = ImageBitmap(step, step)
    val paint = Paint().apply {
        color = Color.White.copy(alpha = 0.06f)
        isAntiAlias = true
    }
    androidx.compose.ui.graphics.Canvas(tile).drawCircle(Offset(step / 2f, step / 2f), 0.9.dp.toPx(), paint)
    val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind { drawRect(brush) }
}

private val HeaderTopPadding = 12.dp
private val BackButtonSize = 40.dp
private val BackButtonCenterY = HeaderTopPadding + BackButtonSize / 2
private val ExpandedTitleTop = HeaderTopPadding + BackButtonSize + 14.dp
private val CollapsedTitleX = BackButtonSize + 14.dp
internal val LabExpandedHeaderHeight = 114.dp
private val ExpandedHeaderHeight = LabExpandedHeaderHeight
private const val CollapsedTitleScale = 0.62f
private const val TitleMorphMaxBlurPx = 22f
private val CollapseEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Latch-and-settle scroll collapse progress (0f expanded -> 1f collapsed) so the title morph
 * finishes smoothly even if the user lifts their finger mid-scroll.
 */
@Composable
internal fun rememberScrollCollapseProgress(scrollState: ScrollState): State<Float> {
    val anim = remember { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 54.dp.toPx() }
    LaunchedEffect(scrollState, thresholdPx) {
        snapshotFlow { scrollState.value > thresholdPx }
            .distinctUntilChanged()
            .collect { collapsed ->
                anim.animateTo(
                    targetValue = if (collapsed) 1f else 0f,
                    animationSpec = tween(durationMillis = 520, easing = CollapseEasing),
                )
            }
    }
    return anim.asState()
}

@Composable
internal fun rememberLazyListCollapseProgress(
    listState: LazyListState,
    forceCollapsed: Boolean = false,
): State<Float> {
    val anim = remember { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 54.dp.toPx() }
    LaunchedEffect(listState, thresholdPx, forceCollapsed) {
        snapshotFlow {
            forceCollapsed || listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > thresholdPx
        }
            .distinctUntilChanged()
            .collect { collapsed ->
                anim.animateTo(
                    targetValue = if (collapsed) 1f else 0f,
                    animationSpec = tween(durationMillis = 520, easing = CollapseEasing),
                )
            }
    }
    return anim.asState()
}

@Composable
internal fun LabActionPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .size(BackButtonSize)
            .clip(CircleShape)
            .background(Color(0xFF2C2C2E).copy(alpha = 0.92f))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Scroll-animated top header overlay matching [LabSubSettingsScaffold] for LazyColumn-backed
 * screens such as Settings: circular back pill, fading back label, morphing title with
 * mid-transition blur, progressive [TopFadeBlur], and matching top-right action pills.
 */
@Composable
internal fun LabCollapsingTopBar(
    title: String,
    collapse: State<Float>,
    hazeState: HazeState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String? = null,
    horizontalPadding: Dp = 18.dp,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val collapseProgress by collapse
    var titleHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    val totalHeaderHeight = statusBarTop + LabExpandedHeaderHeight
    val fontFamily = LocalAppFontFamily.current

    Box(modifier = modifier.fillMaxWidth()) {
        val headerBlurVisible by remember { derivedStateOf { collapse.value > 0.01f } }
        if (headerBlurVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTop + HeaderTopPadding + BackButtonSize + 24.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = collapseProgress },
            ) {
                TopFadeBlur(
                    hazeState = hazeState,
                    pageColor = AppleOledBlack,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.92f),
                                0.55f to Color.Black.copy(alpha = 0.45f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeaderHeight)
                .align(Alignment.TopCenter)
                .padding(top = statusBarTop, start = horizontalPadding, end = horizontalPadding),
        ) {
            val collapsedMaxTitleWidth = (maxWidth - CollapsedTitleX - 96.dp).coerceAtLeast(140.dp) / CollapsedTitleScale
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HeaderTopPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabBackButton(onBack = onBack, modifier = Modifier.size(BackButtonSize))
                Spacer(Modifier.weight(1f))
                actions()
            }

            if (backLabel != null) {
                Text(
                    text = backLabel,
                    fontFamily = fontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(top = HeaderTopPadding, start = BackButtonSize + 10.dp)
                        .height(BackButtonSize)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .graphicsLayer { alpha = (1f - collapseProgress * 2.5f).coerceIn(0f, 1f) }
                        .clickable(onClick = onBack),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .onSizeChanged { titleHeightPx = it.height }
                    .graphicsLayer {
                        val p = collapseProgress
                        transformOrigin = TransformOrigin(0f, 0f)
                        val scale = lerp(1f, CollapsedTitleScale, p)
                        scaleX = scale
                        scaleY = scale

                        val collapsedTop = BackButtonCenterY.toPx() - (titleHeightPx * CollapsedTitleScale) / 2f
                        translationX = lerp(0f, CollapsedTitleX.toPx(), p)
                        translationY = lerp(ExpandedTitleTop.toPx(), collapsedTop, p)

                        val blurPx = sin(p.coerceIn(0f, 1f) * PI.toFloat()) * TitleMorphMaxBlurPx
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            FlagshipBlurCache.get(blurPx, TileMode.Decal)
                        } else {
                            null
                        }
                    },
            ) {
                Text(
                    text = title,
                    fontFamily = fontFamily,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = if (collapseProgress > 0.2f) collapsedMaxTitleWidth else Dp.Unspecified),
                )
            }
        }
    }
}

/**
 * Scroll-animated top bar scaffold for Equalizer and Transition screens:
 * - Large title below circular back pill (`< backLabel`) at rest
 * - Smoothly scales down (`0.62x`), translates beside back button, and passes through
 *   a cached RenderEffect blur while progressive TopFadeBlur + gradient scrim appear on scroll.
 */
@Composable
internal fun LabSubSettingsScaffold(
    title: String,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val hazeState = remember { HazeState() }
    val collapse = rememberScrollCollapseProgress(scrollState)
    val collapseProgress by collapse

    var titleHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    val navBottom = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalHeaderHeight = statusBarTop + ExpandedHeaderHeight
    val bottomClearance = navBottom + if (hasMiniPlayer) 104.dp else 32.dp
    val fontFamily = LocalAppFontFamily.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleOledBlack),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .verticalScroll(scrollState)
                .padding(horizontal = SideMargin),
        ) {
            Spacer(modifier = Modifier.height(totalHeaderHeight))
            content()
            Spacer(modifier = Modifier.height(bottomClearance))
        }

        val headerBlurVisible by remember { derivedStateOf { collapse.value > 0.01f } }
        if (headerBlurVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTop + HeaderTopPadding + BackButtonSize + 24.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = collapseProgress },
            ) {
                TopFadeBlur(
                    hazeState = hazeState,
                    pageColor = AppleOledBlack,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.92f),
                                0.55f to Color.Black.copy(alpha = 0.45f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeaderHeight)
                .align(Alignment.TopCenter)
                .padding(top = statusBarTop, start = SideMargin, end = SideMargin),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = HeaderTopPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabBackButton(onBack = onBack, modifier = Modifier.size(BackButtonSize))
                Spacer(Modifier.weight(1f))
                actions()
            }

            if (backLabel != null) {
                Text(
                    text = backLabel,
                    fontFamily = fontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(top = HeaderTopPadding, start = BackButtonSize + 10.dp)
                        .height(BackButtonSize)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .graphicsLayer { alpha = (1f - collapseProgress * 2.5f).coerceIn(0f, 1f) }
                        .clickable(onClick = onBack),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .onSizeChanged { titleHeightPx = it.height }
                    .graphicsLayer {
                        val p = collapseProgress
                        transformOrigin = TransformOrigin(0f, 0f)
                        val scale = lerp(1f, CollapsedTitleScale, p)
                        scaleX = scale
                        scaleY = scale

                        val collapsedTop = BackButtonCenterY.toPx() - (titleHeightPx * CollapsedTitleScale) / 2f
                        translationX = lerp(0f, CollapsedTitleX.toPx(), p)
                        translationY = lerp(ExpandedTitleTop.toPx(), collapsedTop, p)

                        val blurPx = sin(p.coerceIn(0f, 1f) * PI.toFloat()) * TitleMorphMaxBlurPx
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            FlagshipBlurCache.get(blurPx, TileMode.Decal)
                        } else {
                            null
                        }
                    },
            ) {
                Text(
                    text = title,
                    fontFamily = fontFamily,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
