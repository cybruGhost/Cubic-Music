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

package com.darkxvenom.itune.ui.wrap

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class WrapSceneKind {
    CORRIDOR_CRIMSON_FAN,
    SONAR_HARMONIC_RINGS,
    OPTICAL_QUARTER_ARCS,
    THREE_D_CYLINDER_PUCKS,
    EXTRUDED_STEP_RIBBON_TEAL,
    CALLIGRAPHY_INK_LOOP_CREAM,
    CHECKER_WHEEL_FESTIVAL,
    SCULPTED_PLEAT_SILK,
    CONCENTRIC_TOTEM_RINGS,
    TOPOGRAPHIC_CONTOUR_CHARCOAL,
    ZIGZAG_SONIC_SPLIT,
    DIAGONAL_SLICE_EMERALD,
    ARCH_SUNBURST_AMBER,
    SUNBURST_STAR_MEDALLION,
    STRIPED_COLUMNS_CHARCOAL,
    STACKED_STEPS_VIOLET,
    SCALLOP_WINDOW_COBALT,
    MATTE_SPOTLIGHT_STAGE,
    WARM_BRONZE_SPOTLIGHT,
    CHECKER_WARP_CREAM,
    MULTI_STRIP_COLLAGE_SLATE,
    MARIGOLD_ARCH_FRAMES,
    LISTENING_CLUB_CHECKER,
    MONO_INK_TYPOGRAPHIC_GRID,
    CHROMATIC_FESTIVAL_PASS,
    FINAL_CAROUSEL_STAGE,
}

internal data class WrapSceneTheme(
    val kind: WrapSceneKind,
    val baseBg: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val accent: Color,
    val altAccent: Color,
    val isLightBg: Boolean,
    val topBarLightInk: Boolean = isLightBg,
)

internal fun sceneThemeFor(slide: WrapSlideId): WrapSceneTheme {
    val cream = Color(0xFFF3F0EA)
    val charcoal = Color(0xFF1D1D1F)
    val inkDark = Color(0xFF131315)
    val inkLight = Color(0xFFFAF8F5)

    return when (slide) {
        WrapSlideId.INTRO_GATE -> WrapSceneTheme(
            WrapSceneKind.CORRIDOR_CRIMSON_FAN,
            Color(0xFF2B000D), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF2B38), Color(0xFFFF7A00), isLightBg = false,
        )
        WrapSlideId.SOUND_PULSE_INTRO -> WrapSceneTheme(
            WrapSceneKind.SONAR_HARMONIC_RINGS,
            Color(0xFF18191D), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF938CFF), Color(0xFFB4EC51), isLightBg = false,
        )
        WrapSlideId.TOTAL_MINUTES -> WrapSceneTheme(
            WrapSceneKind.OPTICAL_QUARTER_ARCS,
            charcoal, inkLight, inkLight.copy(alpha = 0.76f), Color(0xFF8C86FF), cream, isLightBg = false,
        )
        WrapSlideId.PLAYS_AND_PACE -> WrapSceneTheme(
            WrapSceneKind.THREE_D_CYLINDER_PUCKS,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        WrapSlideId.LISTENING_AGE_TEASER -> WrapSceneTheme(
            WrapSceneKind.EXTRUDED_STEP_RIBBON_TEAL,
            Color(0xFF06070A), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF1AD9FF), Color(0xFF4F5BFF), isLightBg = false,
        )
        WrapSlideId.LISTENING_AGE_REVEAL -> WrapSceneTheme(
            WrapSceneKind.CALLIGRAPHY_INK_LOOP_CREAM,
            Color(0xFFF5F3EC), inkDark, inkDark.copy(alpha = 0.72f), Color(0xFFFF3D24), Color(0xFF161618), isLightBg = true,
        )
        WrapSlideId.PEAK_MONTH_TEASER -> WrapSceneTheme(
            WrapSceneKind.CHECKER_WHEEL_FESTIVAL,
            Color(0xFFFF7E1D), inkDark, inkDark.copy(alpha = 0.76f), Color(0xFFE7FF46), Color(0xFF5D2AE8), isLightBg = true,
        )
        WrapSlideId.PEAK_MONTH_REVEAL -> WrapSceneTheme(
            WrapSceneKind.SCULPTED_PLEAT_SILK,
            Color(0xFF0E0E11), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF4060), Color(0xFFFFB800), isLightBg = false,
        )
        WrapSlideId.PEAK_DAY_MARATHON -> WrapSceneTheme(
            WrapSceneKind.CONCENTRIC_TOTEM_RINGS,
            charcoal, inkLight, inkLight.copy(alpha = 0.75f), Color(0xFFF4D03F), Color(0xFF1ED760), isLightBg = false,
        )
        WrapSlideId.CIRCADIAN_HOUR -> WrapSceneTheme(
            WrapSceneKind.CHECKER_WARP_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.72f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        WrapSlideId.WEEKLY_RHYTHM -> WrapSceneTheme(
            WrapSceneKind.ZIGZAG_SONIC_SPLIT,
            Color(0xFF1A1A1E), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF2FE6C8), Color(0xFF6320EE), isLightBg = false,
        )
        WrapSlideId.MONTH_BY_MONTH -> WrapSceneTheme(
            WrapSceneKind.DIAGONAL_SLICE_EMERALD,
            Color(0xFF0F2018), inkLight, inkLight.copy(alpha = 0.80f), Color(0xFF1ED760), Color(0xFF00C2FF), isLightBg = false,
        )
        WrapSlideId.TOP_SONG_TEASER -> WrapSceneTheme(
            WrapSceneKind.ARCH_SUNBURST_AMBER,
            Color(0xFFFF6847), inkLight, inkLight.copy(alpha = 0.80f), Color(0xFFFFA524), Color(0xFF19191C),
            isLightBg = false, topBarLightInk = true,
        )
        WrapSlideId.TOP_SONG_REVEAL -> WrapSceneTheme(
            WrapSceneKind.SUNBURST_STAR_MEDALLION,
            Color(0xFF18B852), inkDark, inkDark.copy(alpha = 0.75f), Color(0xFFFFE600), inkDark, isLightBg = true,
        )
        WrapSlideId.TOP_5_SONGS -> WrapSceneTheme(
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.75f), Color(0xFFA7EA33), cream, isLightBg = false,
        )
        WrapSlideId.DEEP_CUTS_LADDER -> WrapSceneTheme(
            WrapSceneKind.STACKED_STEPS_VIOLET,
            Color(0xFF39127A), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF1ED760), Color(0xFFFF9F0A), isLightBg = false,
        )
        WrapSlideId.TOP_ARTIST_TEASER -> WrapSceneTheme(
            WrapSceneKind.SCALLOP_WINDOW_COBALT,
            Color(0xFF0078F0), inkLight, inkLight.copy(alpha = 0.82f), Color(0xFF28EAD7), Color(0xFF121215), isLightBg = false,
        )
        WrapSlideId.TOP_ARTIST_REVEAL -> WrapSceneTheme(
            WrapSceneKind.MATTE_SPOTLIGHT_STAGE,
            Color(0xFF131D15), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF7BE875), Color(0xFF389C4A), isLightBg = false,
        )
        WrapSlideId.TOP_5_ARTISTS -> WrapSceneTheme(
            WrapSceneKind.WARM_BRONZE_SPOTLIGHT,
            Color(0xFF1F1212), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF725E), Color(0xFFE59866), isLightBg = false,
        )
        WrapSlideId.TOP_ALBUM_REVEAL -> WrapSceneTheme(
            WrapSceneKind.CHECKER_WARP_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        WrapSlideId.TOP_5_ALBUMS -> WrapSceneTheme(
            WrapSceneKind.MULTI_STRIP_COLLAGE_SLATE,
            Color(0xFFDCEEE5), inkDark, inkDark.copy(alpha = 0.72f), Color(0xFF1D4CE0), Color(0xFF18181A), isLightBg = true,
        )
        WrapSlideId.BREADTH_DISCOVERY -> WrapSceneTheme(
            WrapSceneKind.MARIGOLD_ARCH_FRAMES,
            Color(0xFFE0B100), inkDark, inkDark.copy(alpha = 0.75f), Color(0xFF161618), Color(0xFFFF3B24), isLightBg = true,
        )
        WrapSlideId.LISTENING_CLUB -> WrapSceneTheme(
            WrapSceneKind.LISTENING_CLUB_CHECKER,
            Color(0xFF1B1C1E), inkLight, inkLight.copy(alpha = 0.76f), Color(0xFFE7FF46), cream, isLightBg = false,
        )
        WrapSlideId.LISTENING_AURA -> WrapSceneTheme(
            WrapSceneKind.SCULPTED_PLEAT_SILK,
            Color(0xFF0E0E11), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFAA66FF), Color(0xFFFF4D8D), isLightBg = false,
        )
        WrapSlideId.MEMBERSHIP_PASS -> WrapSceneTheme(
            WrapSceneKind.CHROMATIC_FESTIVAL_PASS,
            Color(0xFF1B1042), inkLight, inkLight.copy(alpha = 0.82f), Color(0xFFFFD60A), Color(0xFFFF3E4D), isLightBg = false,
        )
        WrapSlideId.FINAL_POSTER -> WrapSceneTheme(
            WrapSceneKind.FINAL_CAROUSEL_STAGE,
            Color(0xFF121214), inkLight, inkLight.copy(alpha = 0.74f), Color(0xFF1ED760), Color(0xFFFC3C44), isLightBg = false,
        )
    }
}

/**
 * Draws a unique custom geometric / optical / architectural backdrop for every Wrap chapter.
 */
@Composable
internal fun WrapSceneBackdrop(
    theme: WrapSceneTheme,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "wrapSceneMotion")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(15_000, easing = LinearEasing), RepeatMode.Restart),
        label = "wrapScenePhase",
    )

    Box(modifier = modifier.fillMaxSize().background(theme.baseBg)) {
        when (theme.kind) {
            WrapSceneKind.CORRIDOR_CRIMSON_FAN -> CorridorCanvas(
                colors = listOf(Color(0xFF090003), Color(0xFF8C0028), Color(0xFFFF1736), Color(0xFFFF5E2B)),
                phase = phase,
            )
            WrapSceneKind.SONAR_HARMONIC_RINGS -> SonarHarmonicCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.OPTICAL_QUARTER_ARCS -> OpticalArcsCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.THREE_D_CYLINDER_PUCKS -> Pucks3DCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.EXTRUDED_STEP_RIBBON_TEAL -> ExtrudedStepRibbonCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.CALLIGRAPHY_INK_LOOP_CREAM -> CalligraphyInkLoopCanvas(theme.altAccent, phase)
            WrapSceneKind.CHECKER_WHEEL_FESTIVAL -> CheckerWheelFestivalCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.SCULPTED_PLEAT_SILK -> SculptedSilkRibbonCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.CONCENTRIC_TOTEM_RINGS -> ConcentricTowersCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.TOPOGRAPHIC_CONTOUR_CHARCOAL -> TopographicContourCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.ZIGZAG_SONIC_SPLIT -> ZigzagSonicSplitCanvas(theme.altAccent, theme.accent, phase)
            WrapSceneKind.DIAGONAL_SLICE_EMERALD -> DiagonalSliceEmeraldCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.ARCH_SUNBURST_AMBER -> ArchSunburstAmberCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.SUNBURST_STAR_MEDALLION -> EmeraldEditorialCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL -> StripedColumnsCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.STACKED_STEPS_VIOLET -> RainbowRibbonWaveCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.SCALLOP_WINDOW_COBALT -> ScallopWindowCobaltCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.MATTE_SPOTLIGHT_STAGE -> MatteSpotlightCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.WARM_BRONZE_SPOTLIGHT -> MatteSpotlightCanvas(theme.baseBg, theme.accent, theme.altAccent, phase, dottedArc = true)
            WrapSceneKind.CHECKER_WARP_CREAM -> CheckerWarpCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.MULTI_STRIP_COLLAGE_SLATE -> MultiStripCollageCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.MARIGOLD_ARCH_FRAMES -> MarigoldPosterCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.LISTENING_CLUB_CHECKER -> ListeningClubCheckerCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.MONO_INK_TYPOGRAPHIC_GRID -> MonoInkTypographicGridCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.CHROMATIC_FESTIVAL_PASS -> ChromaticFestivalPassCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.FINAL_CAROUSEL_STAGE -> PosterStageCanvas(phase)
        }
    }
}

/** Image 4: Symmetric vertical acoustic harmonic wave bands top and bottom on dark charcoal. */
@Composable
private fun SonarHarmonicCanvas(accent: Color, altAccent: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val rings = 6
        for (i in 0 until rings) {
            val t = i.toFloat() / rings
            val drift = sin(phase + i * 0.4f) * 8.dp.toPx()
            val topCy = h * (0.04f + i * 0.055f) + drift
            val botCy = h * (0.96f - i * 0.055f) - drift
            val rx = w * (0.58f - t * 0.24f)
            val ry = h * (0.048f - t * 0.008f)

            listOf(topCy, botCy).forEach { cy ->
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = 0.28f - t * 0.03f),
                            altAccent.copy(alpha = 0.42f - t * 0.05f),
                            accent.copy(alpha = 0.50f - t * 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, cy),
                        radius = rx * 1.05f,
                    ),
                    topLeft = Offset(w * 0.5f - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                )
            }
        }
    }
}

/** Image 7: Extruded 3D stacked stepped ribbons sweeping smoothly in diagonal elevation. */
@Composable
private fun ExtrudedStepRibbonCanvas(cyan: Color, cobalt: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val layers = 18
        val shiftY = sin(phase) * 10.dp.toPx()

        for (i in 0 until layers) {
            val t = i.toFloat() / (layers - 1)
            val col = lerpColor(cobalt, cyan, t)
            val dx = (layers - i) * 6.5.dp.toPx()
            val dy = (layers - i) * 7.5.dp.toPx() + shiftY * (1f - t * 0.5f)
            val upperPath = Path().apply {
                moveTo(w * 0.06f + dx, h * 0.05f + dy)
                cubicTo(
                    w * 0.48f + dx, h * 0.24f + dy,
                    w * 0.55f + dx, h * 0.08f + dy,
                    w * 1.04f + dx, h * 0.28f + dy,
                )
            }
            drawPath(
                path = upperPath,
                color = col.copy(alpha = 0.16f + 0.84f * t),
                style = Stroke(width = 48.dp.toPx(), cap = StrokeCap.Round),
            )

            val lowerPath = Path().apply {
                moveTo(-w * 0.06f - dx * 0.5f, h * 0.88f - dy * 0.5f)
                cubicTo(
                    w * 0.36f - dx * 0.5f, h * 0.72f - dy * 0.5f,
                    w * 0.68f - dx * 0.5f, h * 0.96f - dy * 0.5f,
                    w * 1.04f - dx * 0.5f, h * 0.78f - dy * 0.5f,
                )
            }
            drawPath(
                path = lowerPath,
                color = col.copy(alpha = 0.14f + 0.80f * t),
                style = Stroke(width = 42.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color(0xFF06070A).copy(alpha = 0.82f), Color.Transparent),
                startY = h * 0.28f,
                endY = h * 0.72f,
            ),
        )
    }
}

/** Image 5: Off-white archival paper with continuous ink-pen loop line at top + sharp black cut forms at bottom. */
@Composable
private fun CalligraphyInkLoopCanvas(darkInk: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sway = sin(phase) * 8.dp.toPx()

        val inkLoop = Path().apply {
            moveTo(-w * 0.05f, h * 0.17f)
            cubicTo(w * 0.20f, h * 0.06f + sway, w * 0.44f, h * 0.23f, w * 0.34f, h * 0.09f)
            cubicTo(w * 0.24f, -h * 0.02f, w * 0.46f, h * 0.03f, w * 0.56f, h * 0.12f)
            cubicTo(w * 0.72f, h * 0.23f - sway, w * 0.88f, h * 0.09f, w * 1.06f, h * 0.15f)
        }
        drawPath(
            path = inkLoop,
            color = darkInk.copy(alpha = 0.88f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Subtle sweeping angular cutout silhouette at bottom left (like Image 5 base)
        val cut = Path().apply {
            moveTo(0f, h * 0.90f)
            lineTo(w * 0.58f, h * 0.90f)
            lineTo(w * 0.42f, h)
            lineTo(0f, h)
            close()
        }
        drawPath(cut, color = darkInk)

        val outlineLoop = Path().apply {
            moveTo(-w * 0.04f, h * 0.95f)
            cubicTo(w * 0.12f, h * 0.85f, w * 0.38f, h * 0.94f, w * 0.52f, h * 0.99f)
        }
        drawPath(outlineLoop, color = darkInk.copy(alpha = 0.45f), style = Stroke(width = 1.6.dp.toPx()))
    }
}

/** Image 2: Asymmetric festival tangerine poster with crisp multi-ring checkerboard burst centered low. */
@Composable
private fun CheckerWheelFestivalCanvas(bg: Color, brightLime: Color, deepPurple: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.78f
        val rings = 7
        val sectors = 20

        clipRect(0f, h * 0.48f, w, h) {
            for (r in rings downTo 2) {
                val outerR = w * 0.09f * r
                val innerR = w * 0.09f * (r - 1)
                for (s in 0 until sectors) {
                    val a = s * (360f / sectors) + phase * 10f
                    val col = when {
                        (r + s) % 2 == 0 -> deepPurple
                        r >= rings - 1 -> brightLime
                        else -> Color(0xFFF3F0EA).copy(alpha = 0.88f)
                    }
                    drawArc(
                        color = col,
                        startAngle = a,
                        sweepAngle = 360f / sectors,
                        useCenter = false,
                        topLeft = Offset(cx - (outerR + innerR) / 2f, cy - (outerR + innerR) / 2f),
                        size = Size(outerR + innerR, outerR + innerR),
                        style = Stroke(width = outerR - innerR),
                    )
                }
            }
            drawCircle(color = bg, radius = w * 0.15f, center = Offset(cx, cy))
        }
    }
}

/** Image 3: Dark textured editorial canvas + coral-magenta undulating contour wave frame. */
@Composable
private fun TopographicContourCanvas(coral: Color, lime: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val left = w * 0.08f
        val top = h * 0.17f
        val rectW = w * 0.84f
        val rectH = h * 0.64f

        drawRect(
            brush = Brush.verticalGradient(listOf(coral, Color(0xFFFF1A6C))),
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
        )

        clipRect(left, top, left + rectW, top + rectH) {
            for (i in 0 until 12) {
                val yBase = top + (rectH / 11f) * i
                val path = Path().apply {
                    moveTo(left - 20f, yBase)
                    cubicTo(
                        left + rectW * 0.30f, yBase - 34.dp.toPx() + sin(phase + i * 0.5f) * 10.dp.toPx(),
                        left + rectW * 0.68f, yBase + 38.dp.toPx() - cos(phase + i * 0.4f) * 10.dp.toPx(),
                        left + rectW + 20f, yBase - 12.dp.toPx(),
                    )
                }
                drawPath(path, color = Color.White.copy(alpha = 0.28f), style = Stroke(width = 1.6.dp.toPx()))
            }
        }

        // Architectural X crosshairs (like Image 3 corner markers)
        val crossSize = 11.dp.toPx()
        for (idx in 0..2) {
            val cx = w * 0.14f + idx * 24.dp.toPx()
            val cy = h * 0.10f
            drawLine(Color.White.copy(alpha = 0.72f), Offset(cx - crossSize, cy - crossSize), Offset(cx + crossSize, cy + crossSize), strokeWidth = 2.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.72f), Offset(cx + crossSize, cy - crossSize), Offset(cx - crossSize, cy + crossSize), strokeWidth = 2.dp.toPx())
        }
        drawRect(color = lime.copy(alpha = 0.90f), topLeft = Offset(w * 0.76f, h * 0.87f), size = Size(w * 0.16f, 6.dp.toPx()))
    }
}

/** Image 1 Center: Indigo/Violet upper half with crisp sawtooth zigzag sonic wave border over deep slate. */
@Composable
private fun ZigzagSonicSplitCanvas(cyan: Color, purple: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val teeth = 14
        val step = w / teeth
        val splitY = h * 0.52f + sin(phase) * 6.dp.toPx()

        val upper = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, splitY)
            for (i in teeth downTo 0) {
                val x = i * step
                val y = if (i % 2 == 0) splitY - 14.dp.toPx() else splitY + 14.dp.toPx()
                lineTo(x, y)
            }
            close()
        }
        drawPath(upper, color = purple)

        // Subtle second zigzag accent line above split
        val zLine = Path().apply {
            for (i in 0..teeth) {
                val x = i * step
                val y = h * 0.20f + (if (i % 2 == 0) -10.dp.toPx() else 10.dp.toPx())
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(zLine, color = cyan.copy(alpha = 0.85f), style = Stroke(width = 3.5.dp.toPx(), join = StrokeJoin.Miter))
    }
}

/** Clean emerald architectural diagonal geometric wedge plane. */
@Composable
private fun DiagonalSliceEmeraldCanvas(bg: Color, emerald: Color, cyan: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val shift = sin(phase) * 14.dp.toPx()

        val slice1 = Path().apply {
            moveTo(w * 0.35f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.42f + shift)
            lineTo(w * 0.12f, h * 0.25f)
            close()
        }
        drawPath(slice1, color = emerald.copy(alpha = 0.22f))

        val slice2 = Path().apply {
            moveTo(0f, h * 0.70f - shift)
            lineTo(w * 0.88f, h * 0.58f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(slice2, color = cyan.copy(alpha = 0.16f))
    }
}

/** Image 1 Left: Warm amber-to-terracotta upper curved arch & bold geometric dark dome at bottom. */
@Composable
private fun ArchSunburstAmberCanvas(bg: Color, gold: Color, darkSlate: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val domeR = w * 0.72f
        drawCircle(
            color = gold,
            radius = domeR,
            center = Offset(w * 0.5f, h * 0.04f + sin(phase) * 8.dp.toPx()),
        )

        val lowerArch = Path().apply {
            moveTo(0f, h * 0.56f)
            cubicTo(w * 0.28f, h * 0.44f, w * 0.72f, h * 0.44f, w, h * 0.56f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(lowerArch, color = darkSlate)

        // Two architectural geometric ray markers
        drawLine(bg.copy(alpha = 0.9f), Offset(w * 0.16f, h * 0.26f), Offset(w * 0.16f, h * 0.34f), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(bg.copy(alpha = 0.9f), Offset(w * 0.12f, h * 0.30f), Offset(w * 0.20f, h * 0.30f), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
    }
}

/** Image 1 Right: Electric azure field with crisp asymmetrical parabolic dark spotlight curve. */
@Composable
private fun ScallopWindowCobaltCanvas(bg: Color, cyan: Color, darkSlate: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val curve = Path().apply {
            moveTo(w, h * 0.20f)
            cubicTo(w * 0.22f + sin(phase) * 10.dp.toPx(), h * 0.30f, w * 0.24f, h * 0.72f, w, h * 0.84f)
            close()
        }
        drawPath(curve, color = darkSlate)

        drawCircle(
            color = cyan,
            radius = w * 0.09f,
            center = Offset(w * 0.78f, h * 0.08f),
            style = Stroke(width = 7.dp.toPx()),
        )
        drawLine(Color(0xFFFF8833), Offset(w * 0.12f, h * 0.62f), Offset(w * 0.20f, h * 0.70f), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFFFF8833), Offset(w * 0.20f, h * 0.62f), Offset(w * 0.12f, h * 0.70f), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
    }
}

/** Image 6: Deep textured matte directional spotlight stage with subtle orbit dotted arc. */
@Composable
private fun MatteSpotlightCanvas(baseBg: Color, glowA: Color, glowB: Color, phase: Float, dottedArc: Boolean = false) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val shift = sin(phase) * w * 0.05f
        drawRect(
            brush = Brush.radialGradient(
                listOf(glowA.copy(alpha = 0.36f), glowB.copy(alpha = 0.14f), baseBg),
                center = Offset(w * 0.28f + shift, h * 0.22f),
                radius = w * 1.15f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                listOf(glowB.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(w * 0.78f - shift, h * 0.74f),
                radius = w * 0.90f,
            ),
        )
        if (dottedArc) {
            val arc = Path().apply {
                moveTo(w * 0.08f, h * 0.88f)
                cubicTo(w * 0.35f, h * 0.93f, w * 0.65f, h * 0.93f, w * 0.92f, h * 0.88f)
            }
            drawPath(
                path = arc,
                color = glowA.copy(alpha = 0.45f),
                style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), 0f)),
            )
        }
    }
}

/** Image 2 Grid: Mint/sage canvas with asymmetric crisp black & cobalt color bands + micro checker footer. */
@Composable
private fun MultiStripCollageCanvas(cobalt: Color, charcoal: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stripY = h * 0.11f + sin(phase) * 4.dp.toPx()
        drawRect(cobalt, topLeft = Offset(0f, stripY), size = Size(w * 0.54f, h * 0.045f))
        drawRect(charcoal, topLeft = Offset(w * 0.54f, stripY), size = Size(w * 0.46f, h * 0.045f))

        val cols = 10
        val cell = w / cols
        val gridTop = h * 0.89f
        for (r in 0 until 2) {
            for (c in 0 until cols) {
                if ((r + c) % 2 == 0) {
                    drawRect(charcoal.copy(alpha = 0.85f), Offset(c * cell, gridTop + r * cell * 0.6f), Size(cell + 1f, cell * 0.6f + 1f))
                }
            }
        }
    }
}

/** Image 8 inspired: Matte noir textured poster with crisp geometric monochrome checker edge strips (zero cartoons). */
@Composable
private fun ListeningClubCheckerCanvas(accentLime: Color, cream: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cell = w / 9f
        // Top-right 4x3 checker cluster
        for (r in 0 until 3) {
            for (c in 5 until 9) {
                if ((r + c) % 2 == 0) {
                    drawRect(cream.copy(alpha = 0.92f), Offset(c * cell, r * cell * 0.72f), Size(cell + 1f, cell * 0.72f + 1f))
                }
            }
        }
        // Bottom-left 4x3 checker cluster
        val botStart = h - cell * 2.16f
        for (r in 0 until 3) {
            for (c in 0 until 4) {
                if ((r + c) % 2 == 0) {
                    drawRect(cream.copy(alpha = 0.92f), Offset(c * cell, botStart + r * cell * 0.72f), Size(cell + 1f, cell * 0.72f + 1f))
                }
            }
        }
        // Clean sweeping crisp geometric accent curve
        val arc = Path().apply {
            moveTo(-w * 0.1f, h * 0.82f)
            cubicTo(w * 0.3f, h * (0.72f + 0.03f * sin(phase)), w * 0.65f, h * 0.94f, w * 1.1f, h * 0.78f)
        }
        drawPath(arc, color = accentLime.copy(alpha = 0.65f), style = Stroke(width = 2.dp.toPx()))
    }
}

/** Swiss editorial alabaster grid poster with fine violet hairline structure. */
@Composable
private fun MonoInkTypographicGridCanvas(violet: Color, darkInk: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stepX = w / 6f
        val stepY = h / 10f
        for (i in 1..5) {
            drawLine(darkInk.copy(alpha = 0.08f), Offset(i * stepX, 0f), Offset(i * stepX, h), strokeWidth = 1.dp.toPx())
        }
        for (j in 1..9) {
            drawLine(darkInk.copy(alpha = 0.08f), Offset(0f, j * stepY), Offset(w, j * stepY), strokeWidth = 1.dp.toPx())
        }
        drawRect(
            color = violet.copy(alpha = 0.15f),
            topLeft = Offset(stepX, h * (0.18f + 0.02f * sin(phase))),
            size = Size(stepX * 4f, stepY * 1.4f),
        )
    }
}

/** Vivid layered chromatic architectural bands & curved kinetic sweeps for the 2026 Listener Pass. */
@Composable
private fun ChromaticFestivalPassCanvas(gold: Color, coral: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val shift = sin(phase) * 14.dp.toPx()

        // Rich twilight indigo-to-plum base gradient
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1E1148), Color(0xFF3E1149), Color(0xFF161326)),
            ),
        )

        // Bold diagonal tangerine-coral geometric wing across upper-right
        val wingTop = Path().apply {
            moveTo(w * 0.42f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.34f + shift)
            lineTo(w * 0.14f, h * 0.22f)
            close()
        }
        drawPath(wingTop, brush = Brush.linearGradient(listOf(coral, Color(0xFFFF8C24))))

        // Emerald architectural stepped corner lower-left
        val emeraldSlab = Path().apply {
            moveTo(0f, h * 0.64f - shift)
            lineTo(w * 0.68f, h * 0.78f)
            lineTo(w * 0.84f, h)
            lineTo(0f, h)
            close()
        }
        drawPath(emeraldSlab, color = Color(0xFF12B76A))

        // Crisp flowing gold & azure sweeping vector ribbons
        val ribbon = Path().apply {
            moveTo(-w * 0.1f, h * 0.48f)
            cubicTo(w * 0.26f, h * (0.34f + 0.03f * sin(phase)), w * 0.72f, h * 0.60f, w * 1.1f, h * 0.38f)
        }
        drawPath(ribbon, color = Color(0xFF00D2FF).copy(alpha = 0.85f), style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round))
        drawPath(ribbon, color = gold, style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))

        // Subtle dark reading vignette in central zone so colorful Bento Pass tiles pop
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.24f), Color.Black.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.32f)),
            ),
        )
    }
}

/** 3D Perspective Nested Rectangular Fan Corridor. */
@Composable
private fun CorridorCanvas(colors: List<Color>, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(colors.first())
        val steps = 15
        val cx = w * (0.5f + 0.08f * sin(phase))
        val cy = h * (0.48f + 0.05f * cos(phase))

        for (i in steps downTo 1) {
            val t = i.toFloat() / steps.toFloat()
            val rw = w * (0.28f + 1.05f * t)
            val rh = h * (0.26f + 1.02f * t)
            val rot = (i * 4.2f) + 6f * sin(phase + i * 0.15f)
            val c = when {
                t > 0.72f -> colors[3]
                t > 0.45f -> colors[2]
                t > 0.22f -> colors[1]
                else -> colors[0]
            }
            val shade = c.copy(alpha = (0.38f + 0.62f * (1f - t * 0.4f)))
            rotate(degrees = rot, pivot = Offset(cx, cy)) {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(shade, shade.copy(alpha = 0.25f), colors[0].copy(alpha = 0.85f)),
                        start = Offset(cx - rw / 2f, cy - rh / 2f),
                        end = Offset(cx + rw / 2f, cy + rh / 2f),
                    ),
                    topLeft = Offset(cx - rw / 2f, cy - rh / 2f),
                    size = Size(rw, rh),
                )
            }
        }
    }
}

/** Bold Concentric Optical Quarter-Circle Stripes + Sweeping Vector Lines on Charcoal. */
@Composable
private fun OpticalArcsCanvas(accent: Color, alt: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        for (i in 0 until 3) {
            val dy = h * (0.04f + i * 0.045f + 0.015f * sin(phase + i))
            val path = Path().apply {
                moveTo(-w * 0.1f, dy + h * 0.08f)
                cubicTo(w * 0.28f, dy - h * 0.06f, w * 0.66f, dy + h * 0.12f, w * 1.1f, dy - h * 0.03f)
            }
            drawPath(path, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.6.dp.toPx()))
        }

        val boxW = w * 0.62f
        val boxH = h * 0.24f
        val boxLeft = 0f
        val boxTop = h - boxH
        clipRect(left = boxLeft, top = boxTop, right = boxLeft + boxW, bottom = h) {
            val pivot = Offset(boxLeft, h)
            val maxR = boxW * 1.25f
            val bands = 14
            val bandWidth = maxR / bands
            for (b in bands downTo 1) {
                val r = b * bandWidth + (sin(phase) * 4f)
                val col = when {
                    b % 5 == 0 -> accent
                    b % 2 == 0 -> alt
                    else -> Color(0xFF141416)
                }
                drawCircle(color = col, radius = r, center = pivot)
            }
        }
    }
}

/** Warm Paper Cream with 3D Extruded Polka-Dot Cylinder Pucks. */
@Composable
private fun Pucks3DCanvas(accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val radius = w * 0.068f
        val depth = radius * 0.42f

        val pucks = listOf(
            Triple(0.14f, 0.11f, true),
            Triple(0.36f, 0.07f, true),
            Triple(0.62f, 0.12f, false),
            Triple(0.86f, 0.08f, false),
            Triple(0.24f, 0.20f, false),
            Triple(0.76f, 0.21f, true),
            Triple(0.12f, 0.79f, false),
            Triple(0.38f, 0.85f, true),
            Triple(0.64f, 0.77f, false),
            Triple(0.88f, 0.84f, true),
            Triple(0.26f, 0.93f, true),
            Triple(0.74f, 0.92f, false),
        )

        pucks.forEachIndexed { idx, (fx, fy, isAccent) ->
            val bob = sin(phase + idx * 0.7f) * 6.dp.toPx()
            val cx = w * fx
            val cy = h * fy + bob
            if (isAccent) {
                drawCircle(color = dark, radius = radius, center = Offset(cx, cy + depth))
                drawRect(color = dark, topLeft = Offset(cx - radius, cy), size = Size(radius * 2f, depth))
                drawCircle(color = accent, radius = radius, center = Offset(cx, cy))
            } else {
                drawCircle(color = dark, radius = radius, center = Offset(cx, cy))
            }
        }
    }
}

/** Charcoal Canvas with Vertical Optical Striped Pillars. */
@Composable
private fun StripedColumnsCanvas(accent: Color, cream: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val colCount = 13
        val barW = w / (colCount * 1.45f)
        val stride = barW * 1.45f
        val sway = sin(phase) * 14.dp.toPx()

        for (i in 0 until colCount) {
            val colH = h * (0.14f + (i % 3) * 0.045f)
            val color = if (i in 3..5) accent else cream
            drawRect(color = color, topLeft = Offset(i * stride + sway * 0.2f, 0f), size = Size(barW, colH))
        }

        for (i in 0 until colCount) {
            val colH = h * (0.15f + ((i + 1) % 3) * 0.05f)
            val color = if (i >= colCount - 4) accent else cream
            drawRect(color = color, topLeft = Offset(w - (i + 1) * stride + barW * 0.3f, h - colH), size = Size(barW, colH))
        }
    }
}

/** 3D Sculpted Pleated Silk Fan Ribbon Sweeping Across Dark Canvas. */
@Composable
private fun SculptedSilkRibbonCanvas(accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pleats = 34
        val shift = sin(phase) * w * 0.06f

        for (i in 0 until pleats) {
            val t = i.toFloat() / (pleats - 1).toFloat()
            val topX = w * (0.28f + 0.36f * t) + shift * 0.4f
            val midX = w * (0.64f - 0.14f * sin(t * PI.toFloat())) + shift
            val botX = w * (-0.08f + 1.16f * t) - shift * 0.3f

            val path = Path().apply {
                moveTo(topX, 0f)
                cubicTo(midX, h * 0.34f, w * (0.15f + 0.72f * t), h * 0.68f, botX, h)
            }
            val blended = when {
                t < 0.33f -> lerpColor(Color(0xFF00C2FF), accent, t / 0.33f)
                t < 0.66f -> lerpColor(accent, secondary, (t - 0.33f) / 0.33f)
                else -> lerpColor(secondary, Color(0xFF1ED760), (t - 0.66f) / 0.34f)
            }
            drawPath(
                path = path,
                color = blended.copy(alpha = 0.42f + 0.32f * sin(t * PI.toFloat())),
                style = Stroke(width = (w / pleats) * 1.1f),
            )
        }

        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.55f)),
            ),
        )
    }
}

/** Vertical Concentric Ring Bubble Stems on Charcoal. */
@Composable
private fun ConcentricTowersCanvas(accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val towers = listOf(
            Triple(0.14f, 0.32f, secondary),
            Triple(0.32f, 0.50f, Color(0xFFFF4D6D)),
            Triple(0.50f, 0.72f, accent),
            Triple(0.68f, 0.55f, Color(0xFF8C86FF)),
            Triple(0.86f, 0.36f, Color(0xFFFF8A65)),
        )
        towers.forEachIndexed { idx, (fx, heightFrac, col) ->
            val cx = w * fx
            val maxY = h * heightFrac + sin(phase + idx) * 6.dp.toPx()
            val rings = 8
            for (rIdx in 1..rings) {
                val t = rIdx.toFloat() / rings
                val ry = h * 0.14f + (maxY - h * 0.14f) * t
                val rr = (10f + 22f * t).dp.toPx()
                drawCircle(
                    color = col.copy(alpha = 0.42f + 0.38f * t),
                    radius = rr,
                    center = Offset(cx, ry),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }
}

/** Warm Cream with 3D Curved Perspective Checkerboard Warp. */
@Composable
private fun CheckerWarpCanvas(accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f + sin(phase) * 8.dp.toPx()

        clipRect(0f, h * 0.08f, w, h * 0.92f) {
            val rings = 9
            val wedges = 18
            for (r in rings downTo 2) {
                val outer = (w * 0.085f) * r
                val inner = (w * 0.085f) * (r - 1)
                for (s in 0 until wedges) {
                    val alt = (r + s) % 2 == 0
                    if (alt) continue
                    val a1 = (s * (360f / wedges)) + phase * 12f
                    val col = if (r >= rings - 2) accent else dark.copy(alpha = 0.9f)
                    drawArc(
                        color = col,
                        startAngle = a1,
                        sweepAngle = 360f / wedges,
                        useCenter = false,
                        topLeft = Offset(cx - (outer + inner) / 2f, cy - (outer + inner) / 2f),
                        size = Size(outer + inner, outer + inner),
                        style = Stroke(width = outer - inner),
                    )
                }
            }
            drawCircle(color = Color(0xFFF3F0EA), radius = w * 0.16f, center = Offset(cx, cy))
        }
    }
}

/** 3D Tubular Multi-Color Flowing Ribbon Wave + Geometric Steps on Violet. */
@Composable
private fun RainbowRibbonWaveCanvas(bg: Color, accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(-w * 0.1f, h * 0.22f)
            cubicTo(
                w * 0.28f, h * (0.04f + 0.04f * sin(phase)),
                w * 0.65f, h * (0.34f - 0.04f * sin(phase)),
                w * 1.1f, h * 0.12f,
            )
        }
        val bands = listOf(Color(0xFF00DFD8), Color(0xFF1ED760), Color(0xFFFFD60A), Color(0xFFFF3B24), Color(0xFFFF4DA6))
        bands.forEachIndexed { idx, col ->
            drawPath(
                path = path,
                color = col,
                style = Stroke(width = (36 - idx * 6).dp.toPx(), cap = StrokeCap.Round),
            )
        }

        val stepCount = 6
        val sw = w * 0.09f
        val sh = h * 0.025f
        for (i in 0 until stepCount) {
            drawRect(
                color = if (i % 2 == 0) accent else secondary,
                topLeft = Offset(w - (i + 1) * sw * 0.7f, h - (i + 1) * sh),
                size = Size(sw * (i + 1) * 0.7f, sh + 1f),
            )
        }
    }
}

/** Bold Emerald Graphic Backdrop. */
@Composable
private fun EmeraldEditorialCanvas(bg: Color, accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(bg)
        val wedge = Path().apply {
            moveTo(0f, h * (0.72f + 0.02f * sin(phase)))
            lineTo(w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wedge, color = Color(0xFF16A649))
    }
}

/** Solar Marigold Graphic Arch Poster. */
@Composable
private fun MarigoldPosterCanvas(bg: Color, dark: Color, accent: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(bg)
        val bands = 5
        for (i in 0 until bands) {
            val inset = i * 26.dp.toPx()
            drawRoundRect(
                color = if (i % 2 == 0) dark.copy(alpha = 0.14f) else accent.copy(alpha = 0.22f),
                topLeft = Offset(inset, h * 0.14f + inset + sin(phase) * 4.dp.toPx()),
                size = Size((w - inset * 2f).coerceAtLeast(10f), (h * 0.72f - inset * 2f).coerceAtLeast(10f)),
                cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
                style = Stroke(width = 6.dp.toPx()),
            )
        }
    }
}

/** Clean Matte Charcoal Stage for Final Swipeable Poster Carousel. */
@Composable
private fun PosterStageCanvas(phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF141416))
        val wave = Path().apply {
            moveTo(-w * 0.1f, h * 0.28f)
            cubicTo(w * 0.22f, h * (0.08f + 0.02f * sin(phase)), w * 0.72f, h * 0.34f, w * 1.1f, h * 0.16f)
        }
        drawPath(wave, color = Color(0xFF1ED760), style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
        drawPath(wave, color = Color(0xFF00C2FF), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Spiked Starburst Graphic Frame for Artist/Song Medallions. */
@Composable
internal fun WrapStarburstBackdrop(
    outerColor: Color,
    innerColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rOuter = size.minDimension * 0.50f
        val rInner = size.minDimension * 0.34f
        val points = 12
        val star = Path()
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) rOuter else rInner
            val angle = (i * PI / points)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        drawPath(star, color = outerColor)

        val star2 = Path()
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) rOuter * 0.88f else rInner * 0.90f
            val angle = (i * PI / points) + (PI / points)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) star2.moveTo(px, py) else star2.lineTo(px, py)
        }
        star2.close()
        drawPath(star2, color = innerColor)
    }
}

/** Bold Extruded 3D Block Typography. */
@Composable
internal fun WrapExtrudedDisplayText(
    text: String,
    faceColor: Color,
    extrudeColor: Color,
    fontSize: TextUnit = 68.sp,
    textAlign: TextAlign = TextAlign.Center,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = extrudeColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
            modifier = Modifier.offset(x = 4.dp, y = 4.dp),
        )
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
            modifier = Modifier.offset(x = 2.dp, y = 2.dp),
        )
        Text(
            text = text,
            color = faceColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c,
    )
}
