package com.darkxvenom.itune.ui.player.styles

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---- Layout & Timing Constants -----------------------------------------------------------

private const val MusicTileShare = 0.54f
private const val DotsLingerMs = 1_400L
private const val ChromeLingerMs = 4_000L
private const val RestAfterMs = 15_000L
private const val ShowMs = 260
private const val HideMs = 700
private const val SleepInMs = 2_400
private const val DriftEveryMs = 60_000L
private const val DriftMoveMs = 4_000
private val DriftRange = 8.dp
private const val InkDim = 0.50f
private const val CoverDim = 0.65f
private const val SoftAlpha = 0.55f
private val Luma = floatArrayOf(0.2126f, 0.7152f, 0.0722f)

private val StandbyOrange = Color(0xFFF4A68C)
private const val TileLyricScale = 0.75f
private const val LyricsRecenterDurationMs = 520

private val BigClockButtonSize = 40.dp
private val BigClockEdgeGap = 18.dp
private val SplitTileMenuButton = 34.dp
private val SplitTileEdgeGap = 16.dp
private val BarWidth = 14.dp
private val BarGap = 20.dp
private val BarRest = 14.dp
private val TileButtonBox = 44.dp
private val ThumbShape = RoundedCornerShape(8.dp)
private val CardShape = RoundedCornerShape(26.dp)
private val CardCoverShape = RoundedCornerShape(14.dp)
private val CardFill = Color(0xFF1C1C1E)

private val HandSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 140f)
private val DigitSlide = spring<IntOffset>(dampingRatio = 0.85f, stiffness = 260f)

@Immutable
private class StandbyInsets(val start: Dp, val top: Dp, val end: Dp, val bottom: Dp)

@Composable
private fun standbyInsets(landscape: Boolean): StandbyInsets {
    val direction = LocalLayoutDirection.current
    val sides = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()
    val status = if (landscape) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    return StandbyInsets(
        start = sides.calculateStartPadding(direction),
        top = status,
        end = sides.calculateEndPadding(direction),
        bottom = sides.calculateBottomPadding(),
    )
}

// ---- Clock Time & Night Ink --------------------------------------------------------------

@Immutable
private class StandbyTime(
    val hours: String,
    val minutes: String,
    val period: String?,
    val date: String,
    val shortDate: String,
    val hour: Int,
    val minute: Int,
)

private fun buildStandbyTime(context: Context, millis: Long): StandbyTime {
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val is24 = DateFormat.is24HourFormat(context)
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)
    val shownHour = if (is24) hour else (hour % 12).takeIf { it != 0 } ?: 12
    val datePattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd")
    return StandbyTime(
        hours = if (is24) shownHour.toString().padStart(2, '0') else shownHour.toString(),
        minutes = minute.toString().padStart(2, '0'),
        period = if (is24) null else DateFormat.format("a", calendar).toString(),
        date = DateFormat.format(datePattern, calendar).toString(),
        shortDate = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEd"), calendar).toString(),
        hour = hour,
        minute = minute,
    )
}

@Composable
private fun rememberStandbyTime(live: Boolean): StandbyTime {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (live) {
        DisposableEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    now = System.currentTimeMillis()
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            now = System.currentTimeMillis()
            onDispose { context.unregisterReceiver(receiver) }
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            now = System.currentTimeMillis()
        }
    }
    return remember(now) { buildStandbyTime(context, now) }
}

private fun coverInkTone(seed: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    if (hsl[1] < 0.12f) return StandbyOrange
    return Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], 0.85f, 0.62f)))
}

private fun tintMatrix(tint: Color, amount: Float, bright: Float): ColorMatrix {
    val keep = 1f - amount
    val channels = floatArrayOf(tint.red, tint.green, tint.blue)
    val values = FloatArray(20)
    for (row in 0..2) {
        for (column in 0..2) {
            val mixed = amount * channels[row] * Luma[column] + if (row == column) keep else 0f
            values[row * 5 + column] = mixed * bright
        }
    }
    values[18] = 1f
    return ColorMatrix(values)
}

@Stable
private class StandbyRest(live: Boolean) {
    var fingerDown by mutableStateOf(false)
    var wakes by mutableIntStateOf(0)
        private set
    var chromeShown by mutableStateOf(live)
        private set
    var resting by mutableStateOf(false)
        private set
    private var dotsShown by mutableStateOf(false)

    val chrome = Animatable(if (live) 1f else 0f)
    val dots = Animatable(0f)
    val sleep = Animatable(0f)
    val drift = Animatable(Offset.Zero, Offset.VectorConverter)

    fun wake() {
        wakes++
    }

    suspend fun settle() {
        chromeShown = true
        dotsShown = true
        resting = false
        if (fingerDown) return
        delay(DotsLingerMs)
        dotsShown = false
        delay(ChromeLingerMs - DotsLingerMs)
        chromeShown = false
        delay(RestAfterMs - ChromeLingerMs)
        resting = true
    }

    suspend fun followDots() {
        snapshotFlow { dotsShown }.collectLatest { shown ->
            dots.animateTo(if (shown) 1f else 0f, tween(if (shown) ShowMs else HideMs))
        }
    }
}

@Composable
private fun rememberStandbyRest(live: Boolean, saverEnabled: Boolean): StandbyRest {
    val rest = remember(live) { StandbyRest(live) }
    if (!live) return rest
    val driftPx = with(LocalDensity.current) { DriftRange.toPx() }
    LaunchedEffect(rest) {
        snapshotFlow { rest.fingerDown to rest.wakes }.collectLatest { rest.settle() }
    }
    LaunchedEffect(rest) {
        snapshotFlow { rest.chromeShown }.collectLatest { shown ->
            rest.chrome.animateTo(if (shown) 1f else 0f, tween(if (shown) ShowMs else HideMs))
        }
    }
    LaunchedEffect(rest) { rest.followDots() }
    LaunchedEffect(rest) {
        snapshotFlow { rest.resting }.collectLatest { resting ->
            rest.sleep.animateTo(if (resting) 1f else 0f, tween(if (resting) SleepInMs else ShowMs))
        }
    }
    LaunchedEffect(rest, saverEnabled, driftPx) {
        snapshotFlow { rest.resting && saverEnabled }.distinctUntilChanged().collectLatest { drifting ->
            if (!drifting) {
                rest.drift.animateTo(Offset.Zero, tween(ShowMs))
                return@collectLatest
            }
            while (true) {
                delay(DriftEveryMs)
                val target = Offset((Random.nextFloat() * 2f - 1f) * driftPx, (Random.nextFloat() * 2f - 1f) * driftPx)
                rest.drift.animateTo(target, tween(DriftMoveMs))
            }
        }
    }
    return rest
}

@Stable
private class StandbyInk(
    private val rest: StandbyRest,
    private val tint: State<Color?>,
    private val saver: State<Boolean>,
) {
    fun mainInk(): Color {
        val sleep = rest.sleep.value
        val t = tint.value
        val colour = if (t == null) Color.White else lerp(Color.White, t, sleep)
        val dim = if (saver.value) 1f - InkDim * sleep else 1f
        return colour.copy(alpha = dim.coerceIn(0f, 1f))
    }

    fun softInk(): Color = mainInk().let { it.copy(alpha = it.alpha * SoftAlpha) }

    val mainProducer = ColorProducer { mainInk() }
    val softProducer = ColorProducer { softInk() }

    fun tinting(): Boolean = rest.sleep.value > 0f && (tint.value != null || saver.value)

    private var greyAmount = -1f
    private var grey: ColorFilter? = null

    fun greyFilter(): ColorFilter? {
        val amount = if (tint.value == null) 0f else rest.sleep.value
        if (amount == 0f) return null
        if (amount == greyAmount) return grey
        greyAmount = amount
        return ColorFilter.colorMatrix(tintMatrix(Color.White, amount, 1f)).also { grey = it }
    }

    private var builtAmount = -1f
    private var builtBright = -1f
    private var builtTint: Color? = null
    private var built: ColorFilter? = null

    fun coverFilter(): ColorFilter? {
        val sleep = rest.sleep.value
        val t = tint.value
        val amount = if (t == null) 0f else sleep
        val bright = if (saver.value) (1f - CoverDim * sleep).coerceIn(0f, 1f) else 1f
        if (amount == 0f && bright == 1f) return null
        if (amount == builtAmount && bright == builtBright && t == builtTint) return built
        builtAmount = amount
        builtBright = bright
        builtTint = t
        return ColorFilter.colorMatrix(tintMatrix(t ?: Color.White, amount, bright)).also { built = it }
    }
}

@Composable
private fun rememberStandbyInk(rest: StandbyRest, tint: Color?, saverEnabled: Boolean): StandbyInk {
    val tintState = rememberUpdatedState(tint)
    val saverState = rememberUpdatedState(saverEnabled)
    return remember(rest) { StandbyInk(rest, tintState, saverState) }
}

private fun Modifier.nightTint(ink: StandbyInk): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (ink.tinting()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        if (ink.tinting()) drawRect(ink.mainInk(), blendMode = BlendMode.Modulate)
    }

private fun Modifier.standbyChrome(rest: StandbyRest): Modifier = graphicsLayer {
    alpha = rest.chrome.value
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

private fun Modifier.watchStandbyTouches(rest: StandbyRest): Modifier = pointerInput(rest) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        rest.fingerDown = true
        rest.wake()
        try {
            do {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
            } while (ev.changes.any { it.pressed })
        } finally {
            rest.fingerDown = false
        }
    }
}

// ---- Clock Faces ---------------------------------------------------------------------------

private val ClockFacesOrder = listOf(
    SettingsStore.STANDBY_CLOCK_BIG,
    SettingsStore.STANDBY_CLOCK_STACKED,
    SettingsStore.STANDBY_CLOCK_ANALOG,
    SettingsStore.STANDBY_CLOCK_COVER,
)

@Composable
private fun standbyClockStyle(size: Dp, weight: FontWeight, lineHeight: Float = 1f): TextStyle {
    val sp = with(LocalDensity.current) { size.toSp() }
    return TextStyle(
        fontFamily = SFProDisplay,
        fontWeight = weight,
        fontSize = sp,
        lineHeight = sp * lineHeight,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
}

@Composable
private fun standbyLabelStyle(size: Dp, weight: FontWeight = FontWeight.Medium): TextStyle = TextStyle(
    fontFamily = SFProDisplay,
    fontWeight = weight,
    fontSize = with(LocalDensity.current) { size.toSp() },
    letterSpacing = (-0.02).em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
private fun StandbyFlipDigits(text: String, style: TextStyle, color: ColorProducer) {
    Row {
        text.forEachIndexed { index, char ->
            key(text.length - index) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        (slideInVertically(DigitSlide) { it / 3 } + fadeIn(tween(420))) togetherWith
                            (slideOutVertically(DigitSlide) { -it / 3 } + fadeOut(tween(260))) using
                            SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.Center,
                    label = "standbyDigit",
                ) { shown ->
                    BasicText(shown.toString(), style = style, color = color)
                }
            }
        }
    }
}

@Composable
private fun StandbyClockFaceView(
    face: String,
    time: StandbyTime,
    ink: StandbyInk,
    coverBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    when (face) {
        SettingsStore.STANDBY_CLOCK_STACKED -> StackedClockFace(time, ink, modifier)
        SettingsStore.STANDBY_CLOCK_ANALOG -> AnalogClockFace(time, ink, modifier)
        SettingsStore.STANDBY_CLOCK_COVER -> CoverClockFace(time, ink, coverBitmap, modifier)
        else -> BigClockFace(time, ink, modifier)
    }
}

@Composable
private fun BigClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val digits = minOf(maxHeight * 0.50f, maxWidth / 2.9f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.date, style = standbyLabelStyle(digits * 0.13f), color = ink.softProducer)
            Spacer(Modifier.height(digits * 0.04f))
            Row(verticalAlignment = Alignment.Top) {
                StandbyFlipDigits("${time.hours}:${time.minutes}", standbyClockStyle(digits, FontWeight.SemiBold), ink.mainProducer)
                time.period?.let {
                    BasicText(it, style = standbyLabelStyle(digits * 0.14f), color = ink.softProducer)
                }
            }
        }
    }
}

@Composable
private fun StackedClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val landscape = maxWidth > maxHeight
        val line = if (landscape) maxHeight * 0.44f else minOf(maxWidth * 0.50f, maxHeight * 0.30f)
        val style = standbyClockStyle(line, FontWeight.Bold, lineHeight = 0.86f)
        val numbers: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StandbyFlipDigits(time.hours.padStart(2, '0'), style, ink.mainProducer)
                StandbyFlipDigits(time.minutes, style, ink.softProducer)
            }
        }
        val dateBlock: @Composable () -> Unit = {
            Column(horizontalAlignment = if (landscape) Alignment.Start else Alignment.CenterHorizontally) {
                BasicText(time.date, style = standbyLabelStyle(line * 0.15f), color = ink.softProducer)
                time.period?.let { BasicText(it, style = standbyLabelStyle(line * 0.15f), color = ink.softProducer) }
            }
        }
        if (landscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(line * 0.3f)) {
                numbers()
                dateBlock()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(line * 0.12f)) {
                numbers()
                dateBlock()
            }
        }
    }
}

@Composable
private fun AnalogClockFace(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val landscape = maxWidth > maxHeight
        val dial = if (landscape) maxHeight * 0.78f else minOf(maxWidth * 0.78f, maxHeight * 0.50f)
        val dateText: @Composable () -> Unit = {
            BasicText(time.date, style = standbyLabelStyle(dial * 0.07f), color = ink.softProducer)
        }
        if (landscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(dial * 0.16f)) {
                StandbyAnalogDial(time, ink, Modifier.size(dial))
                dateText()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(dial * 0.10f)) {
                StandbyAnalogDial(time, ink, Modifier.size(dial))
                dateText()
            }
        }
    }
}

@Composable
private fun StandbyAnalogDial(
    time: StandbyTime,
    ink: StandbyInk,
    modifier: Modifier,
    ring: Boolean = false,
) {
    val minuteAngleTarget = time.minute * 6f
    val hourAngleTarget = (time.hour % 12) * 30f + time.minute * 0.5f
    fun turnBetween(from: Float, to: Float) = ((to - from) % 360f + 540f) % 360f - 180f

    val minuteTurn = remember { Animatable(minuteAngleTarget) }
    val hourTurn = remember { Animatable(hourAngleTarget) }
    LaunchedEffect(time.hour, time.minute) {
        launch { minuteTurn.animateTo(minuteTurn.value + turnBetween(minuteTurn.value, minuteAngleTarget), HandSpring) }
        launch { hourTurn.animateTo(hourTurn.value + turnBetween(hourTurn.value, hourAngleTarget), HandSpring) }
    }

    Spacer(
        modifier.drawWithCache {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val ticks = FloatArray(60 * 4)
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90.0)
                val inner = when {
                    ring -> r * 0.86f
                    i % 5 == 0 -> r * 0.84f
                    else -> r * 0.92f
                }
                ticks[i * 4] = c.x + cos(a).toFloat() * inner
                ticks[i * 4 + 1] = c.y + sin(a).toFloat() * inner
                ticks[i * 4 + 2] = c.x + cos(a).toFloat() * r * 0.98f
                ticks[i * 4 + 3] = c.y + sin(a).toFloat() * r * 0.98f
            }
            val major = r * if (ring) 0.03f else 0.022f
            val minor = r * if (ring) 0.03f else 0.01f
            onDrawBehind {
                val colour = ink.mainInk()
                val faint = colour.copy(alpha = colour.alpha * if (ring) 0.55f else 0.35f)
                for (i in 0 until 60) {
                    val bold = !ring && i % 5 == 0
                    drawLine(
                        color = if (bold) colour else faint,
                        start = Offset(ticks[i * 4], ticks[i * 4 + 1]),
                        end = Offset(ticks[i * 4 + 2], ticks[i * 4 + 3]),
                        strokeWidth = if (bold) major else minor,
                        cap = StrokeCap.Round,
                    )
                }
                rotate(hourTurn.value, c) {
                    drawLine(colour, c, Offset(c.x, c.y - r * 0.48f), strokeWidth = r * if (ring) 0.075f else 0.055f, cap = StrokeCap.Round)
                }
                rotate(minuteTurn.value, c) {
                    drawLine(colour, c, Offset(c.x, c.y - r * 0.74f), strokeWidth = r * if (ring) 0.06f else 0.032f, cap = StrokeCap.Round)
                }
                if (!ring) {
                    drawCircle(colour, r * 0.045f, c)
                    drawCircle(Color.Black, r * 0.018f, c)
                }
            }
        },
    )
}

@Composable
private fun CoverClockFace(
    time: StandbyTime,
    ink: StandbyInk,
    coverBitmap: Bitmap?,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val digits = minOf(maxHeight * 0.58f, maxWidth / 2.75f)
        val style = standbyClockStyle(digits, FontWeight.Black)
        val text = "${time.hours}:${time.minutes}"
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.date, style = standbyLabelStyle(digits * 0.12f), color = ink.softProducer)
            Spacer(Modifier.height(digits * 0.04f))
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(digits)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val layout = measurer.measure(text, style)
                        val topLeft = Offset((size.width - layout.size.width) / 2f, (size.height - layout.size.height) / 2f)
                        val image = coverBitmap?.asImageBitmap()
                        onDrawBehind {
                            drawRect(ink.mainInk())
                            if (image != null) {
                                val srcRatio = image.width.toFloat() / image.height.coerceAtLeast(1)
                                val dstRatio = size.width / size.height.coerceAtLeast(1f)
                                val drawW: Int
                                val drawH: Int
                                if (srcRatio > dstRatio) {
                                    drawH = size.height.toInt().coerceAtLeast(1)
                                    drawW = (drawH * srcRatio).toInt().coerceAtLeast(1)
                                } else {
                                    drawW = size.width.toInt().coerceAtLeast(1)
                                    drawH = (drawW / srcRatio).toInt().coerceAtLeast(1)
                                }
                                drawImage(
                                    image = image,
                                    dstOffset = IntOffset(((size.width - drawW) / 2f).toInt(), ((size.height - drawH) / 2f).toInt()),
                                    dstSize = IntSize(drawW, drawH),
                                    colorFilter = ink.coverFilter(),
                                )
                            }
                            drawText(layout, color = Color.Black, topLeft = topLeft, blendMode = BlendMode.DstIn)
                        }
                    },
            )
        }
    }
}

@Composable
private fun rememberCoverBitmap(url: String?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val req = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .size(1024)
            .build()
        val result = ImageLoader(context).execute(req)
        bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
    }
    return bitmap
}

// ---- Big Clock Standby Style ---------------------------------------------------------------

@Composable
fun StandbyBigClockStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val paletteSeed = rememberArtworkPalette(artworkUrl, dark = true, fallbackAccent = Color.White).accent
    val time = rememberStandbyTime(live = !previewMode)
    val rest = rememberStandbyRest(live = !previewMode, saverEnabled = settingsState.standbyScreenSaver)
    val coverBitmap = rememberCoverBitmap(artworkUrl)

    if (!previewMode && settingsState.standbyKeepAwake) {
        val view = LocalView.current
        DisposableEffect(view) {
            val prev = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = prev }
        }
    }

    val tint = remember(settingsState.standbyNightTint, paletteSeed) {
        when (settingsState.standbyNightTint) {
            SettingsStore.STANDBY_TINT_ORANGE -> StandbyOrange
            SettingsStore.STANDBY_TINT_COVER -> coverInkTone(paletteSeed)
            else -> null
        }
    }
    val ink = rememberStandbyInk(rest, tint, settingsState.standbyScreenSaver)
    val tones = remember {
        StyleTones(Color.Black, Color.Black, Color.White, Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.22f))
    }

    val sections = rememberPagerState { 2 }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(rest) {
        snapshotFlow { rest.resting }.collect { if (it) menuOpen = false }
    }

    val initialFaceIdx = ClockFacesOrder.indexOf(settingsState.standbyClockFace).coerceAtLeast(0)
    val facePager = rememberPagerState(initialPage = initialFaceIdx) { ClockFacesOrder.size }

    LaunchedEffect(facePager.settledPage) {
        if (!previewMode) {
            val faceName = ClockFacesOrder.getOrNull(facePager.settledPage) ?: return@LaunchedEffect
            if (faceName != settingsState.standbyClockFace) {
                SettingsStore.setString(context, SettingsStore.KEY_STANDBY_CLOCK_FACE, faceName)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (previewMode) Modifier else Modifier.watchStandbyTouches(rest)),
    ) {
        val landscape = maxWidth > maxHeight
        val insets = standbyInsets(landscape)
        val driftMod = Modifier.graphicsLayer {
            translationX = rest.drift.value.x
            translationY = rest.drift.value.y
        }

        VerticalPager(
            state = sections,
            flingBehavior = PagerDefaults.flingBehavior(
                state = sections,
                snapPositionalThreshold = 0.2f,
                snapAnimationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
            ),
            beyondViewportPageCount = if (previewMode) 0 else 1,
            userScrollEnabled = !previewMode && !menuOpen,
            modifier = Modifier.fillMaxSize().then(driftMod),
        ) { page ->
            val pageMod = Modifier
                .fillMaxSize()
                .padding(start = insets.start, top = insets.top, end = insets.end, bottom = insets.bottom)
                .then(
                    if (previewMode) Modifier else Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { MusicPlayerState.togglePlayPause() })
                    },
                )
            if (page == 0) {
                Box(pageMod) {
                    if (previewMode) {
                        StandbyClockFaceView(settingsState.standbyClockFace, time, ink, coverBitmap, Modifier.fillMaxSize())
                    } else {
                        HorizontalPager(
                            state = facePager,
                            flingBehavior = PagerDefaults.flingBehavior(
                                state = facePager,
                                snapPositionalThreshold = 0.2f,
                                snapAnimationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
                            ),
                            modifier = Modifier.fillMaxSize(),
                        ) { fIdx ->
                            StandbyClockFaceView(ClockFacesOrder[fIdx], time, ink, coverBitmap, Modifier.fillMaxSize())
                        }
                        StandbyPageDots(
                            count = ClockFacesOrder.size,
                            selected = facePager.currentPage,
                            vertical = false,
                            alpha = rest.dots.value,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                        )
                    }
                }
            } else {
                StandbyNowPlayingPage(
                    ink = ink,
                    tones = tones,
                    time = time,
                    rest = rest,
                    artworkUrl = artworkUrl,
                    previewMode = previewMode,
                    modifier = pageMod,
                )
            }
        }

        if (!previewMode) {
            StandbyPageDots(
                count = 2,
                selected = sections.currentPage,
                vertical = true,
                alpha = rest.dots.value,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = insets.end + 12.dp),
            )
            StyleCircle(
                icon = Icons.Rounded.ExpandMore,
                tones = tones,
                size = BigClockButtonSize,
                onClick = { actions.onCollapse?.invoke() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = insets.start + BigClockEdgeGap, top = insets.top + BigClockEdgeGap)
                    .standbyChrome(rest),
            )
            StyleCircle(
                iconRes = R.drawable.more_horiz,
                tones = tones,
                size = BigClockButtonSize,
                onClick = { menuOpen = !menuOpen },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = insets.end + BigClockEdgeGap, top = insets.top + BigClockEdgeGap)
                    .standbyChrome(rest),
            )
            StyleMenu(
                open = menuOpen,
                onOpenChange = { menuOpen = it },
                tones = tones,
                actions = actions,
                atBottom = false,
                end = insets.end + BigClockEdgeGap,
                edge = insets.top + BigClockEdgeGap,
                buttonSize = BigClockButtonSize,
                showButton = false,
                extras = listOf(
                    StyleMenuExtra(
                        label = "Tint: ${settingsState.standbyNightTint}",
                        icon = Icons.Rounded.NightsStay,
                        active = settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF,
                        keepsOpen = true,
                    ) {
                        val next = when (settingsState.standbyNightTint) {
                            SettingsStore.STANDBY_TINT_OFF -> SettingsStore.STANDBY_TINT_ORANGE
                            SettingsStore.STANDBY_TINT_ORANGE -> SettingsStore.STANDBY_TINT_COVER
                            else -> SettingsStore.STANDBY_TINT_OFF
                        }
                        SettingsStore.setString(context, SettingsStore.KEY_STANDBY_NIGHT_TINT, next)
                    },
                    StyleMenuExtra(
                        label = "Burn-in guard",
                        icon = Icons.Rounded.Bedtime,
                        active = settingsState.standbyScreenSaver,
                        keepsOpen = true,
                    ) {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_SCREEN_SAVER, !settingsState.standbyScreenSaver)
                    },
                ),
            )
        }
    }
}

@Composable
private fun StandbyNowPlayingPage(
    ink: StandbyInk,
    tones: StyleTones,
    time: StandbyTime,
    rest: StandbyRest,
    artworkUrl: String?,
    previewMode: Boolean,
    modifier: Modifier,
) {
    val track = MusicPlayerState.currentTrack
    val position = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val duration = rememberDurationMs()

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .styleSongGestures(enabled = !previewMode, interactive = { !previewMode }),
    ) {
        val landscape = maxWidth > maxHeight
        val artBox: @Composable (Dp, Modifier) -> Unit = { size, artMod ->
            Box(
                modifier = artMod
                    .size(size)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = ink.coverFilter(),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val songDetails: @Composable (Dp, Modifier) -> Unit = { titleSize, colMod ->
            Column(colMod) {
                BasicText(
                    text = "${time.hours}:${time.minutes}",
                    style = standbyLabelStyle(titleSize * 0.62f, FontWeight.SemiBold),
                    color = ink.softProducer,
                )
                Spacer(Modifier.height(titleSize * 0.5f))
                BasicText(
                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                    style = standbyLabelStyle(titleSize, FontWeight.Bold),
                    color = ink.mainProducer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!track?.artists.isNullOrBlank()) {
                    Spacer(Modifier.height(titleSize * 0.2f))
                    BasicText(
                        text = track?.artists.orEmpty(),
                        style = standbyLabelStyle(titleSize * 0.66f),
                        color = ink.softProducer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(titleSize * 0.9f))
                StandbyProgressLine(
                    fraction = { (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) },
                    colour = ink::mainInk,
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
                if (!previewMode) {
                    Spacer(Modifier.height(titleSize * 0.9f))
                    Box(Modifier.standbyChrome(rest)) {
                        TransportCircles(tones = tones, size = 46.dp, spacing = 16.dp)
                    }
                }
            }
        }

        if (landscape) {
            val pad = maxHeight * 0.12f
            val cover = minOf(maxHeight * 0.70f, maxWidth * 0.38f)
            val titleSize = maxHeight * 0.075f
            Row(
                Modifier.fillMaxSize().padding(horizontal = pad * 1.3f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                artBox(cover, Modifier)
                Spacer(Modifier.width(pad))
                songDetails(titleSize, Modifier.weight(1f))
            }
        } else {
            val pad = maxWidth * 0.09f
            val cover = minOf(maxWidth - pad * 2, maxHeight * 0.42f)
            val titleSize = maxWidth * 0.068f
            Column(
                Modifier.fillMaxSize().padding(horizontal = pad),
                verticalArrangement = Arrangement.Center,
            ) {
                artBox(cover, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(pad))
                songDetails(titleSize, Modifier.fillMaxWidth())
            }
        }
    }
}

// ---- Split-Tile Standby Mode (Music + Animated Lyrics / Clocks) ----------------------------

@Composable
fun StandbyTilesStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val paletteSeed = rememberArtworkPalette(artworkUrl, dark = true, fallbackAccent = Color.White).accent
    val time = rememberStandbyTime(live = !previewMode)
    val rest = rememberStandbyRest(live = !previewMode, saverEnabled = settingsState.standbyScreenSaver)

    if (!previewMode && settingsState.standbyKeepAwake) {
        val view = LocalView.current
        DisposableEffect(view) {
            val prev = view.keepScreenOn
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = prev }
        }
    }

    val tint = remember(settingsState.standbyNightTint, paletteSeed) {
        when (settingsState.standbyNightTint) {
            SettingsStore.STANDBY_TINT_ORANGE -> StandbyOrange
            SettingsStore.STANDBY_TINT_COVER -> coverInkTone(paletteSeed)
            else -> null
        }
    }
    val ink = rememberStandbyInk(rest, tint, settingsState.standbyScreenSaver)
    val tones = remember {
        StyleTones(Color.Black, Color.Black, Color.White, Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.22f))
    }

    val musicPager = rememberPagerState { 2 }
    val infoPager = rememberPagerState(initialPage = if (previewMode) 1 else 0) { 5 }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(rest) {
        snapshotFlow { rest.resting }.collect { if (it) menuOpen = false }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (previewMode) Modifier else Modifier.watchStandbyTouches(rest)),
    ) {
        val wide = maxWidth > maxHeight
        val insets = standbyInsets(wide)
        val driftMod = Modifier.graphicsLayer {
            translationX = rest.drift.value.x
            translationY = rest.drift.value.y
        }

        val musicPad = if (wide) {
            StandbyInsets(insets.start, insets.top, 0.dp, insets.bottom)
        } else {
            StandbyInsets(insets.start, insets.top, insets.end, 0.dp)
        }
        val infoPad = if (wide) {
            StandbyInsets(0.dp, insets.top, insets.end, insets.bottom)
        } else {
            StandbyInsets(insets.start, 0.dp, insets.end, insets.bottom)
        }

        val musicTile: @Composable (Modifier) -> Unit = { mod ->
            StandbyMusicTile(
                pager = musicPager,
                ink = ink,
                artworkUrl = artworkUrl,
                wide = wide,
                padding = musicPad,
                live = !previewMode,
                dotsAlpha = rest.dots.value,
                modifier = mod,
            )
        }

        val infoTile: @Composable (Modifier) -> Unit = { mod ->
            StandbyInfoTile(
                pager = infoPager,
                time = time,
                ink = ink,
                padding = infoPad,
                live = !previewMode,
                dotsAlpha = rest.dots.value,
                modifier = mod,
            )
        }

        if (wide) {
            Row(Modifier.fillMaxSize().then(driftMod)) {
                musicTile(Modifier.weight(MusicTileShare).fillMaxHeight())
                infoTile(Modifier.weight(1f - MusicTileShare).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize().then(driftMod)) {
                musicTile(Modifier.weight(0.50f).fillMaxWidth())
                infoTile(Modifier.weight(0.50f).fillMaxWidth())
            }
        }

        if (!previewMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (wide) Modifier.fillMaxWidth(1f - MusicTileShare) else Modifier.fillMaxWidth())
                    .padding(top = insets.top, end = insets.end),
            ) {
                StandbyTopHandle(
                    rest = rest,
                    onClose = { actions.onCollapse?.invoke() },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                )
                StyleCircle(
                    iconRes = R.drawable.more_horiz,
                    tones = tones,
                    size = SplitTileMenuButton,
                    onClick = { menuOpen = !menuOpen },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = SplitTileEdgeGap, end = SplitTileEdgeGap)
                        .standbyChrome(rest),
                )
            }
            StyleMenu(
                open = menuOpen,
                onOpenChange = { menuOpen = it },
                tones = tones,
                actions = actions,
                atBottom = false,
                end = insets.end + SplitTileEdgeGap,
                edge = insets.top + SplitTileEdgeGap,
                buttonSize = SplitTileMenuButton,
                showButton = false,
                extras = listOf(
                    StyleMenuExtra(
                        label = "Tint: ${settingsState.standbyNightTint}",
                        icon = Icons.Rounded.NightsStay,
                        active = settingsState.standbyNightTint != SettingsStore.STANDBY_TINT_OFF,
                        keepsOpen = true,
                    ) {
                        val next = when (settingsState.standbyNightTint) {
                            SettingsStore.STANDBY_TINT_OFF -> SettingsStore.STANDBY_TINT_ORANGE
                            SettingsStore.STANDBY_TINT_ORANGE -> SettingsStore.STANDBY_TINT_COVER
                            else -> SettingsStore.STANDBY_TINT_OFF
                        }
                        SettingsStore.setString(context, SettingsStore.KEY_STANDBY_NIGHT_TINT, next)
                    },
                    StyleMenuExtra(
                        label = "Burn-in guard",
                        icon = Icons.Rounded.Bedtime,
                        active = settingsState.standbyScreenSaver,
                        keepsOpen = true,
                    ) {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_SCREEN_SAVER, !settingsState.standbyScreenSaver)
                    },
                ),
            )
        }
    }
}

@Composable
private fun StandbyTopHandle(
    rest: StandbyRest,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(72.dp, 36.dp)
            .standbyChrome(rest)
            .pointerInput(onClose) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .size(40.dp, 4.dp)
                .drawBehind {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.45f),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                },
        )
    }
}

@Composable
private fun StandbyMusicTile(
    pager: PagerState,
    ink: StandbyInk,
    artworkUrl: String?,
    wide: Boolean,
    padding: StandbyInsets,
    live: Boolean,
    dotsAlpha: Float,
    modifier: Modifier,
) {
    val track = MusicPlayerState.currentTrack
    val liked = track != null && MusicPlayerState.isFavorite(track.id)
    val position = rememberLivePosition(animated = live, active = live)
    val duration = rememberDurationMs()

    Box(modifier.styleSongGestures(enabled = live, interactive = { live })) {
        VerticalPager(
            state = pager,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pager,
                snapPositionalThreshold = 0.2f,
                snapAnimationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
            ),
            beyondViewportPageCount = if (live) 1 else 0,
            userScrollEnabled = live,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == 0) {
                Box(Modifier.fillMaxSize().nightTint(ink)) {
                    if (!artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = ink.greyFilter(),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0xFF141417)))
                    }
                    Spacer(
                        Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val under = Brush.verticalGradient(0.30f to Color.Transparent, 1f to Color.Black.copy(alpha = if (wide) 0.88f else 0.96f))
                                val beside = Brush.horizontalGradient(0.50f to Color.Transparent, 1f to Color.Black)
                                onDrawBehind {
                                    drawRect(under)
                                    if (wide) drawRect(beside)
                                }
                            },
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(
                                start = padding.start + 30.dp,
                                end = padding.end + 22.dp,
                                bottom = padding.bottom + 18.dp,
                            ),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(ThumbShape).background(Color.White.copy(alpha = 0.12f))) {
                                if (!artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = artworkUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ink.greyFilter(),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                BasicText(
                                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                                    style = standbyLabelStyle(20.dp, FontWeight.Bold),
                                    color = WhiteInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                BasicText(
                                    text = track?.artists.orEmpty(),
                                    style = standbyLabelStyle(13.dp),
                                    color = SoftWhiteInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StandbyTileButton(
                                enabled = live && track != null,
                                onClick = { track?.let { MusicPlayerState.toggleFavorite(it) } },
                            ) {
                                Icon(
                                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (liked && !ink.tinting()) Color(0xFFFF375F) else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        StandbySongTimes(position = position, duration = duration)
                        Spacer(Modifier.height(6.dp))
                        StandbyProgressLine(
                            fraction = { (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) },
                            colour = { Color.White },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        StandbyTileTransport(
                            live = live,
                            gap = 36.dp,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .nightTint(ink)
                        .padding(start = padding.start, top = padding.top, end = padding.end, bottom = padding.bottom),
                ) {
                    val coverSize = minOf(maxHeight - 160.dp, maxWidth - 170.dp).coerceAtLeast(72.dp)
                    val innerWidth = coverSize + 16.dp + TileButtonBox
                    Column(
                        Modifier
                            .clip(CardShape)
                            .background(CardFill)
                            .padding(18.dp)
                            .width(innerWidth),
                    ) {
                        BasicText("NOW PLAYING", style = standbyLabelStyle(11.dp, FontWeight.SemiBold), color = SoftWhiteInk)
                        BasicText(
                            text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                            style = standbyLabelStyle(18.dp, FontWeight.Bold),
                            color = WhiteInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(coverSize).clip(CardCoverShape).background(Color.White.copy(alpha = 0.12f))) {
                                if (!artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = artworkUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ink.greyFilter(),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            StandbyTileTransport(live = live, vertical = true, gap = 10.dp)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StandbyTimeLabel(ms = position.positionMs(), size = 11.dp, colour = SoftWhiteInk)
                            Spacer(Modifier.width(10.dp))
                            StandbyProgressLine(
                                fraction = { (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) },
                                colour = { Color.White },
                                modifier = Modifier.weight(1f).height(4.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            StandbyTimeLabel(ms = duration, size = 11.dp, colour = SoftWhiteInk)
                        }
                    }
                }
            }
        }
        if (live) {
            StandbyPageDots(
                count = 2,
                selected = pager.currentPage,
                vertical = true,
                alpha = dotsAlpha,
                modifier = if (wide) {
                    Modifier.align(Alignment.CenterStart).padding(start = padding.start + 10.dp)
                } else {
                    Modifier.align(Alignment.CenterEnd).padding(end = padding.end + 10.dp)
                },
            )
        }
    }
}

@Composable
private fun StandbySongTimes(position: LivePosition, duration: Long) {
    Row(Modifier.fillMaxWidth()) {
        StandbyTimeLabel(ms = position.positionMs(), size = 12.dp, colour = WhiteInk)
        Spacer(Modifier.weight(1f))
        StandbyTimeLabel(ms = duration, size = 12.dp, colour = WhiteInk)
    }
}

@Composable
private fun StandbyTimeLabel(ms: Long, size: Dp, colour: ColorProducer) {
    BasicText(
        text = makeStyleTimeString(ms),
        style = standbyLabelStyle(size, FontWeight.SemiBold),
        color = colour,
    )
}

@Composable
private fun StandbyProgressLine(
    fraction: () -> Float,
    colour: () -> Color,
    modifier: Modifier,
) {
    Box(
        modifier.drawBehind {
            val corner = CornerRadius(size.height / 2f)
            val ink = colour()
            drawRoundRect(ink.copy(alpha = ink.alpha * 0.22f), cornerRadius = corner)
            drawRoundRect(ink, size = Size(size.width * fraction().coerceIn(0f, 1f), size.height), cornerRadius = corner)
        },
    )
}

@Composable
private fun StandbyTileTransport(
    live: Boolean,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    gap: Dp = 30.dp,
    glyphSize: Dp = 22.dp,
) {
    val playing = MusicPlayerState.isPlaying
    val queue = MusicPlayerState.queue
    val canPrev = live && queue.isNotEmpty()
    val canNext = live && (queue.size > 1 || MusicPlayerState.queueIndex < queue.lastIndex)
    val buttons: @Composable () -> Unit = {
        StandbyTileButton(enabled = canPrev, onClick = { MusicPlayerState.skipPrevious() }) {
            StandbyTransportIcon(R.drawable.skip_previous, glyphSize)
        }
        StandbyTileButton(enabled = live, onClick = { MusicPlayerState.togglePlayPause() }) {
            StandbyTransportIcon(if (playing) R.drawable.pause else R.drawable.play, glyphSize)
        }
        StandbyTileButton(enabled = canNext, onClick = { MusicPlayerState.skipNext() }) {
            StandbyTransportIcon(R.drawable.skip_next, glyphSize)
        }
    }
    if (vertical) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) { buttons() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) { buttons() }
    }
}

@Composable
private fun StandbyTransportIcon(@DrawableRes iconRes: Int, size: Dp) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(size),
    )
}

@Composable
private fun StandbyTileButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val interactive = LocalStyleInteractive.current
    val currentOnClick by rememberUpdatedState(onClick)
    Box(
        modifier = modifier
            .size(TileButtonBox)
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
                alpha = if (enabled) 1f else 0.4f
            }
            .pointerInput(enabled, interactive) {
                if (!enabled) return@pointerInput
                whileStyleInteractive(interactive) {
                    detectTapGestures(
                        onPress = {
                            scope.launch { press.animateTo(0.84f, spring(dampingRatio = 0.6f, stiffness = 900f)) }
                            tryAwaitRelease()
                            scope.launch { press.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
                        },
                        onTap = { currentOnClick() },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun StandbyInfoTile(
    pager: PagerState,
    time: StandbyTime,
    ink: StandbyInk,
    padding: StandbyInsets,
    live: Boolean,
    dotsAlpha: Float,
    modifier: Modifier,
) {
    Box(modifier.background(Color.Black)) {
        VerticalPager(
            state = pager,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pager,
                snapPositionalThreshold = 0.2f,
                snapAnimationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
            ),
            beyondViewportPageCount = if (live) 1 else 0,
            userScrollEnabled = live,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val pageMod = Modifier.fillMaxSize()
            when {
                page == 0 && live -> StandbyLyricsTilePage(ink = ink, live = live, padding = padding, modifier = pageMod)
                page == 2 -> BoxWithConstraints(
                    pageMod.padding(start = padding.start, top = padding.top, end = padding.end, bottom = padding.bottom),
                    contentAlignment = Alignment.Center,
                ) {
                    StandbyAnalogDial(time, ink, Modifier.size(minOf(maxHeight * 0.76f, maxWidth * 0.72f)), ring = true)
                }
                page == 3 -> StandbyBarsTilePage(time = time, ink = ink, padding = padding, analog = false, live = live, modifier = pageMod)
                page == 4 -> StandbyBarsTilePage(time = time, ink = ink, padding = padding, analog = true, live = live, modifier = pageMod)
                else -> StandbyStackedTilePage(
                    time = time,
                    ink = ink,
                    modifier = pageMod.padding(start = padding.start, top = padding.top, end = padding.end, bottom = padding.bottom),
                )
            }
        }
        if (live) {
            StandbyPageDots(
                count = 5,
                selected = pager.currentPage,
                vertical = true,
                alpha = dotsAlpha,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = padding.end + 10.dp),
            )
        }
    }
}

@Composable
private fun StandbyLyricsTilePage(
    ink: StandbyInk,
    live: Boolean,
    padding: StandbyInsets,
    modifier: Modifier,
) {
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val motionSpec = remember(settingsState.lyricsAnimationStyle) {
        SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
    }
    val entries = rememberStyleLyricsEntries()
    val pos = rememberLyricsPosition(rememberLivePosition(animated = live, active = live))
    val activeIdx by remember(entries, pos) {
        derivedStateOf { findActiveStyleLyricIndex(entries, pos.positionMs()).coerceAtLeast(0) }
    }

    if (entries.isEmpty()) {
        Box(
            modifier.padding(start = 18.dp, top = padding.top + 28.dp, end = padding.end + 30.dp, bottom = padding.bottom + 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = MusicPlayerState.currentTrack?.title?.ifBlank { "No Lyrics" } ?: "No Lyrics",
                style = standbyLabelStyle(18.dp, FontWeight.SemiBold),
                color = ink.softProducer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }

    val density = LocalDensity.current
    val initialRow = remember(entries) { activeIdx.coerceIn(0, (entries.size - 1).coerceAtLeast(0)) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRow)
    val stagger = remember(entries) { AppleLyricsStagger(entries.size + 1) }
    LaunchedEffect(stagger, motionSpec.risesWords) {
        if (motionSpec.risesWords) stagger.run()
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val restingOffset = maxHeight * 0.30f
        val bottomPadding = maxHeight * 0.60f
        val restingPx = with(density) { restingOffset.roundToPx() }

        LaunchedEffect(entries, listState, restingPx, motionSpec.risesWords) {
            snapshotFlow { activeIdx }.collectLatest { target ->
                if (target !in entries.indices) return@collectLatest
                snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
                val layoutInfo = listState.layoutInfo
                val visible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
                if (visible == null) {
                    val first = listState.firstVisibleItemIndex
                    if (abs(target - first) > 8) {
                        val staging = (target + if (target > first) -4 else 4).coerceIn(0, entries.lastIndex)
                        listState.scrollToItem(staging, 0)
                    }
                    listState.animateScrollToItem(target, 0)
                    return@collectLatest
                }
                val current = visible.offset - layoutInfo.viewportStartOffset
                val distance = (current - restingPx).toFloat()
                if (abs(distance) <= 1f) return@collectLatest
                if (motionSpec.risesWords) {
                    stagger.anchorRow = target
                }
                listState.scroll {
                    var previous = 0f
                    animate(
                        initialValue = 0f,
                        targetValue = distance,
                        animationSpec = tween(LyricsRecenterDurationMs, easing = FastOutSlowInEasing),
                    ) { value, _ ->
                        val consumed = scrollBy(value - previous)
                        previous += consumed
                        if (consumed != 0f && motionSpec.risesWords) {
                            for (item in listState.layoutInfo.visibleItemsInfo) {
                                if (item.index > target) stagger.holdBack(item.index, consumed * 0.35f)
                            }
                        }
                    }
                }
            }
        }

        val scaledDensity = remember(density) { Density(density.density, density.fontScale * TileLyricScale) }
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalContentColor provides Color.White,
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = false,
                contentPadding = PaddingValues(top = restingOffset, bottom = bottomPadding),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, top = padding.top + 28.dp, end = padding.end + 30.dp)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val fade = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.12f to Color.Black,
                            0.78f to Color.Black,
                            1f to Color.Transparent,
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(brush = fade, blendMode = BlendMode.DstIn)
                            drawRect(color = ink.mainInk(), blendMode = BlendMode.Modulate)
                        }
                    },
            ) {
                itemsIndexed(entries) { idx, entry ->
                    val state = when {
                        idx == activeIdx -> AppleLyricsLineState.ACTIVE
                        idx < activeIdx -> AppleLyricsLineState.PAST
                        else -> AppleLyricsLineState.UPCOMING
                    }
                    val stage = when (abs(idx - activeIdx)) {
                        0 -> 0
                        1 -> 1
                        else -> 2
                    }
                    AppleLyricsGlowLine(
                        text = entry.text,
                        words = entry.words,
                        state = state,
                        blurStage = stage,
                        browsing = false,
                        isSelected = false,
                        positionProvider = { pos.positionMs() },
                        translatedLine = entry.translatedText,
                        replaceOriginal = settingsState.lyricsReplaceOriginal && !entry.translatedText.isNullOrBlank(),
                        fontSize = 32.sp,
                        lineHeight = 40.sp,
                        animationStyle = motionSpec.styleKey,
                        staggerLagProvider = { if (motionSpec.risesWords) stagger.lagOf(idx) else 0f },
                        onClick = { if (live) MusicPlayerState.seekTo(entry.time) },
                        onLongClick = {},
                        modifier = Modifier.padding(start = 4.dp, end = 22.dp, top = 8.dp, bottom = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StandbyStackedTilePage(time: StandbyTime, ink: StandbyInk, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val line = minOf(maxHeight * 0.30f, maxWidth * 0.36f)
        val style = standbyClockStyle(line, FontWeight.ExtraBold, lineHeight = 0.86f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(time.shortDate.lowercase(Locale.getDefault()), style = standbyLabelStyle(line * 0.17f, FontWeight.Bold), color = ink.mainProducer)
            Spacer(Modifier.height(line * 0.10f))
            StandbyFlipDigits(time.hours.padStart(2, '0'), style, ink.mainProducer)
            StandbyFlipDigits(time.minutes, style, ink.mainProducer)
        }
    }
}

@Composable
private fun StandbyBarsTilePage(
    time: StandbyTime,
    ink: StandbyInk,
    padding: StandbyInsets,
    analog: Boolean,
    live: Boolean,
    modifier: Modifier,
) {
    val playing = MusicPlayerState.isPlaying
    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(live, playing) {
        if (!live || !playing) return@LaunchedEffect
        val start = System.nanoTime()
        while (true) {
            withFrameNanos { now -> animTime = (now - start) / 1_000_000_000f }
        }
    }

    BoxWithConstraints(modifier) {
        val smallDigits = minOf(maxHeight * 0.17f, maxWidth * 0.15f)
        val cornerPad = Modifier.padding(top = padding.top + 30.dp, end = padding.end + 34.dp)
        if (analog) {
            StandbyAnalogDial(
                time = time,
                ink = ink,
                ring = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(cornerPad)
                    .size(smallDigits * 1.2f),
            )
        } else {
            Box(Modifier.align(Alignment.TopEnd).then(cornerPad)) {
                StandbyFlipDigits("${time.hours}:${time.minutes}", standbyClockStyle(smallDigits, FontWeight.ExtraBold), ink.mainProducer)
            }
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight * 0.40f)
                .padding(horizontal = 12.dp),
        ) {
            val width = BarWidth.toPx()
            val gap = BarGap.toPx()
            val count = ((size.width + gap) / (width + gap)).toInt().coerceIn(4, 24)
            val start = (size.width - (count * width + (count - 1) * gap)) / 2f
            val restH = BarRest.toPx()
            val col = ink.mainInk()
            for (i in 0 until count) {
                val lvl = if (live && playing) {
                    (0.22f + 0.72f * abs(sin(animTime * 3.4f + i * 0.72f)) * abs(cos(animTime * 2.1f + i * 0.35f))).coerceIn(0.08f, 1f)
                } else {
                    (0.35f + 0.30f * sin(i * 0.9f) * sin(i * 0.37f + 1f)).coerceIn(0.12f, 0.85f)
                }
                val h = restH + (size.height - restH) * lvl
                drawRoundRect(
                    color = col,
                    topLeft = Offset(start + i * (width + gap), size.height - h),
                    size = Size(width, h + width),
                    cornerRadius = CornerRadius(width / 2f),
                )
            }
        }
    }
}

@Composable
private fun StandbyPageDots(
    count: Int,
    selected: Int,
    vertical: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val dot = 6.dp
    val gap = 8.dp
    val length = dot * count + gap * (count - 1)
    Spacer(
        modifier
            .size(if (vertical) DpSize(dot, length) else DpSize(length, dot))
            .drawBehind {
                if (alpha <= 0.01f) return@drawBehind
                val dPx = dot.toPx()
                val step = (dot + gap).toPx()
                for (i in 0 until count) {
                    val on = i == selected
                    val cx = if (vertical) dPx / 2f else i * step + dPx / 2f
                    val cy = if (vertical) i * step + dPx / 2f else dPx / 2f
                    drawCircle(
                        color = Color.White.copy(alpha = (if (on) 0.85f else 0.28f) * alpha),
                        radius = dPx / 2f,
                        center = Offset(cx, cy),
                    )
                }
            },
    )
}

private val WhiteInk = ColorProducer { Color.White }
private val SoftWhiteInk = ColorProducer { Color.White.copy(alpha = 0.6f) }
