package com.darkxvenom.itune.ui.player.styles

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

// ---- Theme & Geometry --------------------------------------------------------------------

@Immutable
private class IpodBodyColors(
    val top: Color,
    val bottom: Color,
    val chevron: Color,
    val bezel: Color,
)

@Immutable
private class IpodWheelColors(
    val face: Color,
    val edge: Color,
    val ink: Color,
    val center: Color,
    val centerPressed: Color,
    val pressGlow: Color,
)

@Immutable
private class IpodScreenColors(
    val background: Color,
    val ink: Color,
    val softInk: Color,
    val header: Brush,
    val headerLine: Color,
    val highlight: Brush,
    val track: Brush,
    val trackLine: Color,
    val artBlank: Color,
)

@Immutable
private class IpodLook(
    val body: IpodBodyColors,
    val wheel: IpodWheelColors,
    val screen: IpodScreenColors,
    val tall: Boolean,
)

private val SilverBody = IpodBodyColors(Color(0xFFE9E9E9), Color(0xFFD9D9D9), Color(0xFF555555), Color(0xFF8A8A8A))
private val BlackBody = IpodBodyColors(Color(0xFF7D7C7D), Color(0xFF1E1E1E), Color(0xFFE0E0E0), Color(0xFF0E0E0E))
private val DarkBody = IpodBodyColors(Color.Black, Color.Black, Color(0xFF5E5E5E), Color(0xFF1C1C1C))

private val WhiteWheel = IpodWheelColors(Color.White, Color(0xFFB9B9B9), Color(0xFFAFAFAF), Color(0xFFE6E6E6), Color(0xFFD4D4D4), Color(0x14000000))
private val BlackWheel = IpodWheelColors(Color(0xFF2A2A2A), Color(0xFF1A1A1A), Color.White, Color(0xFF7D7C7D), Color(0xFF656465), Color(0x1FFFFFFF))
private val RedWheel = IpodWheelColors(Color(0xFFDE2029), Color(0xFF1A1A1A), Color.White, Color(0xFF5D5C5D), Color(0xFF4A494A), Color(0x24FFFFFF))
private val DarkWheel = IpodWheelColors(Color(0xFF121212), Color(0xFF242424), Color(0xFF8A8A8A), Color(0xFF050505), Color(0xFF1C1C1C), Color(0x14FFFFFF))

private val BlueHighlight = Brush.verticalGradient(listOf(Color(0xFF53A8F9), Color(0xFF1672E0)))

private val LightScreen = IpodScreenColors(
    background = Color.White,
    ink = Color.Black,
    softInk = Color(0xFF6F6F6F),
    header = Brush.verticalGradient(listOf(Color(0xFFFDFDFD), Color(0xFFE2E4E6), Color(0xFFA9AEB3))),
    headerLine = Color(0xFF8C8C8C),
    highlight = BlueHighlight,
    track = Brush.verticalGradient(listOf(Color(0xFFFDFDFD), Color(0xFFE6E6E6), Color(0xFFD4D4D4), Color(0xFFF2F2F2))),
    trackLine = Color(0xFFC4C4C4),
    artBlank = Color(0xFFD9D9D9),
)

private val DarkScreen = IpodScreenColors(
    background = Color(0xFF0B0B0B),
    ink = Color(0xFFF2F2F2),
    softInk = Color(0xFF9C9C9C),
    header = Brush.verticalGradient(listOf(Color(0xFF3A3A3A), Color(0xFF242424), Color(0xFF151515))),
    headerLine = Color(0xFF2E2E2E),
    highlight = Brush.verticalGradient(listOf(Color(0xFF4B91E2), Color(0xFF1C5BC2))),
    track = Brush.verticalGradient(listOf(Color(0xFF3A3A3A), Color(0xFF262626), Color(0xFF1C1C1C), Color(0xFF2E2E2E))),
    trackLine = Color(0xFF444444),
    artBlank = Color(0xFF222222),
)

private fun ipodLookOf(theme: String, wheelColor: String, tall: Boolean): IpodLook {
    val body = when (theme) {
        SettingsStore.IPOD_THEME_BLACK, SettingsStore.IPOD_THEME_U2 -> BlackBody
        SettingsStore.IPOD_THEME_DARK -> DarkBody
        else -> SilverBody
    }
    val wheel = when (wheelColor) {
        SettingsStore.IPOD_WHEEL_WHITE -> WhiteWheel
        SettingsStore.IPOD_WHEEL_BLACK -> BlackWheel
        SettingsStore.IPOD_WHEEL_RED -> RedWheel
        else -> when (theme) {
            SettingsStore.IPOD_THEME_BLACK -> BlackWheel
            SettingsStore.IPOD_THEME_U2 -> RedWheel
            SettingsStore.IPOD_THEME_DARK -> DarkWheel
            else -> WhiteWheel
        }
    }
    val screen = if (theme == SettingsStore.IPOD_THEME_DARK) DarkScreen else LightScreen
    return IpodLook(body, wheel, screen, tall)
}

@Immutable
private class IpodGeometry(
    val body: Rect,
    val corner: Float,
    val unit: Float,
    val chevron: Offset?,
    val screen: Rect,
    val wheel: Rect,
) {
    val bezel: Float get() = screen.width * (6f / 486f)
    val screenCorner: Float get() = screen.width * 0.045f
}

private const val ScreenLeft = 43f / 572f
private const val ScreenWidth = 486f / 572f
private const val ScreenAspect = 367f / 486f
private const val WheelShare = 375f / 572f
private const val BodyAspect = 1248f / 572f

private fun ipodPhoneGeometry(w: Float, h: Float, top: Float, bottom: Float, tall: Boolean): IpodGeometry {
    val chevron = Offset(w / 2f, top + w * 0.064f)
    val floor = h - bottom
    if (tall) {
        val edge = w * 0.049f
        val diameter = w * 0.727f
        val wheelBottom = floor - w * 0.08f
        val cy = wheelBottom - diameter / 2f
        val screenTop = top + w * 0.04f
        val screenBottom = cy - diameter / 2f - w * 0.09f
        if (screenBottom - screenTop >= (w - edge * 2f) * 0.75f) {
            return IpodGeometry(
                body = Rect(0f, 0f, w, h),
                corner = 0f,
                unit = w,
                chevron = null,
                screen = Rect(edge, screenTop, w - edge, screenBottom),
                wheel = Rect(Offset(w / 2f, cy), diameter / 2f),
            )
        }
    }
    val screenTop = chevron.y + w * 0.091f
    val screen = Rect(w * ScreenLeft, screenTop, w * (ScreenLeft + ScreenWidth), screenTop + w * ScreenWidth * ScreenAspect)
    val diameter = minOf(w * WheelShare, (floor - screen.bottom) * 0.84f).coerceAtLeast(60f)
    val cy = (screen.bottom + (h - screen.bottom) * 0.548f).coerceAtMost(floor - diameter / 2f - w * 0.04f)
    return IpodGeometry(Rect(0f, 0f, w, h), 0f, w, chevron, screen, Rect(Offset(w / 2f, cy), diameter / 2f))
}

private fun ipodDeviceGeometry(w: Float, h: Float, top: Float, bottom: Float, tall: Boolean): IpodGeometry {
    val room = (h - top - bottom).coerceAtLeast(100f)
    val bodyW = minOf(w * 0.88f, room * 0.94f / BodyAspect).coerceAtLeast(80f)
    val bodyH = bodyW * BodyAspect
    val body = Rect(Offset((w - bodyW) / 2f, top + (room - bodyH) / 2f), Size(bodyW, bodyH))
    val screenTop = body.top + bodyW * 0.1976f
    val screenLeft = body.left + bodyW * ScreenLeft
    val wheel = Rect(Offset(body.center.x, body.top + bodyW * 1.5752f), bodyW * WheelShare / 2f)
    val screenBottom = if (tall) wheel.top - bodyW * 0.08f else screenTop + bodyW * ScreenWidth * ScreenAspect
    return IpodGeometry(
        body = body,
        corner = bodyW * 0.1224f,
        unit = bodyW,
        chevron = Offset(body.center.x, body.top + bodyW * 0.1066f),
        screen = Rect(screenLeft, screenTop, screenLeft + bodyW * ScreenWidth, screenBottom),
        wheel = wheel,
    )
}

private fun Modifier.placeIpodRect(rect: Rect, density: Density): Modifier = with(density) {
    offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
        .size(rect.width.toDp(), rect.height.toDp())
}

// ---- Navigation & Library Tree -------------------------------------------------------------

@Immutable
private sealed class IpodPage(val title: String) {
    data object Main : IpodPage("iTune")
    data object Music : IpodPage("Music")
    data object NowPlaying : IpodPage("Now Playing")
    data object CoverFlow : IpodPage("Cover Flow")
    data object Playlists : IpodPage("Playlists")
    data object Artists : IpodPage("Artists")
    data object Albums : IpodPage("Albums")
    data object Songs : IpodPage("Songs")
    data object LikedSongs : IpodPage("Liked Songs")
    data class TrackList(val name: String, val songs: List<MusicTrack>) : IpodPage(name)

    val isSidebar: Boolean get() = this == Main || this == Music
}

@Immutable
private sealed interface IpodPick {
    class Open(val page: IpodPage) : IpodPick
    class Play(val index: Int) : IpodPick
    data object Shuffle : IpodPick
}

@Immutable
private class IpodRow(
    val key: String,
    val title: String,
    val pick: IpodPick?,
    val subtitle: String? = null,
    val art: String? = null,
) {
    val opensPage: Boolean get() = pick is IpodPick.Open
}

@Immutable
private data class IpodAlbumItem(
    val title: String,
    val artist: String,
    val art: String?,
    val tracks: List<MusicTrack>,
)

@Stable
private class IpodEntry(val page: IpodPage, val id: Long) {
    var rows by mutableStateOf<List<IpodRow>>(emptyList())
    var tracks by mutableStateOf<List<MusicTrack>>(emptyList())
    var selected by mutableIntStateOf(0)
    var first by mutableIntStateOf(0)
    var visibleRows = 7

    fun move(steps: Int): Boolean {
        val count = rows.size
        if (count == 0) return false
        val target = (selected + steps).coerceIn(0, count - 1)
        if (target == selected) return false
        selected = target
        clamp()
        return true
    }

    fun clamp() {
        val last = (rows.size - 1).coerceAtLeast(0)
        if (selected > last) selected = last
        val maxFirst = (rows.size - visibleRows).coerceAtLeast(0)
        first = first.coerceIn((selected - visibleRows + 1).coerceAtLeast(0), minOf(selected, maxFirst))
    }
}

private val SlideEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private const val SlideMs = 260

@Stable
private class IpodNavigator(private val scope: CoroutineScope) {
    private var nextId = 0L
    val stack = mutableStateListOf(entry(IpodPage.Main), entry(IpodPage.NowPlaying))
    var leaving by mutableStateOf<IpodEntry?>(null)
        private set
    var forward by mutableStateOf(true)
        private set
    val slide = Animatable(1f)
    val top: IpodEntry get() = stack.last()

    fun push(page: IpodPage): IpodEntry {
        val e = entry(page)
        leaving = top
        stack.add(e)
        forward = true
        play()
        return e
    }

    fun back(): Boolean {
        if (stack.size <= 1) return false
        leaving = stack.removeAt(stack.lastIndex)
        forward = false
        play()
        return true
    }

    fun backToMain() {
        if (stack.size <= 1) return
        leaving = top
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        forward = false
        play()
    }

    fun showNowPlaying() {
        if (top.page != IpodPage.NowPlaying) push(IpodPage.NowPlaying)
    }

    private fun entry(page: IpodPage) = IpodEntry(page, nextId++)

    private fun play() {
        scope.launch {
            slide.snapTo(0f)
            withFrameNanos { }
            slide.animateTo(1f, tween(SlideMs, easing = SlideEasing))
            leaving = null
        }
    }
}

private enum class IpodBar { PROGRESS, VOLUME, SCRUB }

@Stable
private class IpodNowPlayingState {
    var bar by mutableStateOf(IpodBar.PROGRESS)
    var volume by mutableFloatStateOf(0.5f)
    var scrubMs by mutableLongStateOf(-1L)
    var touchedAt by mutableLongStateOf(0L)
}

@Stable
private class IpodCoverFlowState(private val scope: CoroutineScope) {
    var albums by mutableStateOf<List<IpodAlbumItem>>(emptyList())
    var index by mutableIntStateOf(0)
        private set
    val position = Animatable(0f)
    val flip = Animatable(0f)
    var flipped by mutableStateOf(false)
        private set
    val back = IpodEntry(IpodPage.CoverFlow, -1L)

    val current: IpodAlbumItem? get() = albums.getOrNull(index)

    fun move(steps: Int): Boolean {
        if (flipped) return back.move(steps)
        val target = (index + steps).coerceIn(0, (albums.size - 1).coerceAtLeast(0))
        if (target == index) return false
        index = target
        scope.launch { position.animateTo(target.toFloat(), spring(dampingRatio = 0.85f, stiffness = 420f)) }
        return true
    }

    fun turnOver(album: IpodAlbumItem) {
        back.tracks = album.tracks
        back.rows = album.tracks.mapIndexed { idx, track ->
            IpodRow("cf_$idx", track.title, IpodPick.Play(idx), track.artists)
        }
        back.selected = 0
        back.first = 0
        flipped = true
        scope.launch { flip.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 240f)) }
    }

    fun turnBack(): Boolean {
        if (!flipped) return false
        flipped = false
        scope.launch { flip.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 240f)) }
        return true
    }
}

// ---- Click Wheel ---------------------------------------------------------------------------

private const val CenterRatio = 0.467f
private const val DeadZone = 0.22f
private const val WheelNotchRad = (2 * PI / 24).toFloat()
private const val HoldMs = 450L
private const val MenuHoldMoreMs = 450L
private const val ScanRepeatMs = 180L
private const val StreakGapMs = 160L
private val GlowFade = tween<Float>(260)

private enum class RingZone { MENU, NEXT, PLAY, PREVIOUS }
private enum class RingStart { Tap, Spin, Cancel }

@Stable
private interface IpodWheelActions {
    fun rotate(steps: Int): Boolean
    val accelerates: Boolean
    fun menu()
    fun menuHeld()
    fun center()
    fun next()
    fun previous()
    fun playPause()
    fun scan(forward: Boolean)
}

private class WheelSpinner {
    private var lastAt = 0L
    private var lastDirection = 0
    private var streakStart = 0L

    fun steps(direction: Int, at: Long, accelerates: Boolean): Int {
        if (direction != lastDirection || at - lastAt > StreakGapMs) streakStart = at
        lastAt = at
        lastDirection = direction
        if (!accelerates) return direction
        val seconds = ((at - streakStart) / 1000L).toInt().coerceIn(0, 4)
        return direction * (1 shl seconds)
    }
}

private fun ringZone(from: Offset): RingZone {
    val degrees = ((Math.toDegrees(atan2(from.y.toDouble(), from.x.toDouble())) + 90.0 + 360.0) % 360.0)
    return when {
        degrees < 45.0 || degrees >= 315.0 -> RingZone.MENU
        degrees < 135.0 -> RingZone.NEXT
        degrees < 225.0 -> RingZone.PLAY
        else -> RingZone.PREVIOUS
    }
}

private fun wrapAngle(radians: Float): Float {
    var a = radians
    while (a > PI) a -= (2 * PI).toFloat()
    while (a < -PI) a += (2 * PI).toFloat()
    return a
}

private suspend fun AwaitPointerEventScope.awaitRingStart(id: PointerId, from: Offset, slop: Float): RingStart {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: return RingStart.Cancel
        event.changes.forEach { it.consume() }
        if (!change.pressed) return RingStart.Tap
        if ((change.position - from).getDistance() > slop) return RingStart.Spin
    }
}

private suspend fun AwaitPointerEventScope.awaitLift(id: PointerId): Boolean {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: return false
        event.changes.forEach { it.consume() }
        if (!change.pressed) return true
    }
}

private suspend fun AwaitPointerEventScope.scanWhileHeld(id: PointerId, onStep: () -> Unit) {
    while (true) {
        onStep()
        if (withTimeoutOrNull(ScanRepeatMs) { awaitLift(id) } != null) return
    }
}

private suspend fun AwaitPointerEventScope.spinWheel(
    id: PointerId,
    middle: Offset,
    outer: Float,
    start: Offset,
    onNotch: (direction: Int, at: Long) -> Unit,
) {
    var last: Float? = (start - middle).let { atan2(it.y, it.x) }
    var travelled = 0f
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: return
        event.changes.forEach { it.consume() }
        if (!change.pressed) return
        val p = change.position - middle
        if (p.getDistance() < outer * DeadZone) {
            last = null
            continue
        }
        val angle = atan2(p.y, p.x)
        val before = last
        last = angle
        if (before == null) continue
        travelled += wrapAngle(angle - before)
        while (travelled >= WheelNotchRad) {
            travelled -= WheelNotchRad
            onNotch(1, change.uptimeMillis)
        }
        while (travelled <= -WheelNotchRad) {
            travelled += WheelNotchRad
            onNotch(-1, change.uptimeMillis)
        }
    }
}

private fun tapWheelZone(zone: RingZone, haptics: HapticFeedback, actions: IpodWheelActions) {
    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    when (zone) {
        RingZone.MENU -> actions.menu()
        RingZone.NEXT -> actions.next()
        RingZone.PLAY -> actions.playPause()
        RingZone.PREVIOUS -> actions.previous()
    }
}

private fun skipPath(center: Offset, height: Float, forward: Boolean): Path {
    val unit = height / 16f
    val width = 33f * unit
    val left = center.x - width / 2f
    val top = center.y - height / 2f
    fun x(v: Float) = if (forward) left + v * unit else left + width - v * unit
    fun y(v: Float) = top + v * unit
    return Path().apply {
        moveTo(x(4f), y(1.07f)); lineTo(x(16f), y(8f)); lineTo(x(4f), y(14.93f)); close()
        moveTo(x(17f), y(1.07f)); lineTo(x(29f), y(8f)); lineTo(x(17f), y(14.93f)); close()
        moveTo(x(29f), y(0.5f)); lineTo(x(33f), y(0.5f)); lineTo(x(33f), y(15.5f)); lineTo(x(29f), y(15.5f)); close()
    }
}

private fun playPausePath(center: Offset, height: Float): Path {
    val unit = height / 18f
    val left = center.x - 39f * unit / 2f
    val top = center.y - height / 2f
    fun x(v: Float) = left + v * unit
    fun y(v: Float) = top + v * unit
    return Path().apply {
        moveTo(x(4.5f), y(1.2f)); lineTo(x(18f), y(9f)); lineTo(x(4.5f), y(16.8f)); close()
        moveTo(x(26f), y(1f)); lineTo(x(30f), y(1f)); lineTo(x(30f), y(17f)); lineTo(x(26f), y(17f)); close()
        moveTo(x(35f), y(1f)); lineTo(x(39f), y(1f)); lineTo(x(39f), y(17f)); lineTo(x(35f), y(17f)); close()
    }
}

private fun ringSector(zone: RingZone, middle: Offset, outer: Float, inner: Float): Path {
    val start = when (zone) {
        RingZone.MENU -> -135f
        RingZone.NEXT -> -45f
        RingZone.PLAY -> 45f
        RingZone.PREVIOUS -> 135f
    }
    return Path().apply {
        arcTo(Rect(middle, outer), start, 90f, forceMoveTo = true)
        arcTo(Rect(middle, inner), start + 90f, -90f, forceMoveTo = false)
        close()
    }
}

@Composable
private fun IpodClickWheel(
    actions: IpodWheelActions,
    colors: IpodWheelColors,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(actions)
    val interactive = LocalStyleInteractive.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val glow = remember { Animatable(0f) }
    var glowZone by remember { mutableStateOf<RingZone?>(null) }
    val measurer = rememberTextMeasurer()

    val light: (RingZone?) -> Unit = { zone ->
        glowZone = zone
        scope.launch { glow.snapTo(1f) }
    }
    val dim: () -> Unit = { scope.launch { glow.animateTo(0f, GlowFade) } }

    Box(
        modifier = modifier
            .graphicsLayer()
            .pointerInput(enabled, interactive) {
                if (!enabled) return@pointerInput
                val spinner = WheelSpinner()
                whileStyleInteractive(interactive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val middle = Offset(size.width / 2f, size.height / 2f)
                        val outer = minOf(size.width, size.height) / 2f
                        val from = down.position - middle
                        if (from.getDistance() > outer) return@awaitEachGesture
                        down.consume()

                        if (from.getDistance() < outer * CenterRatio) {
                            light(null)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val lifted = awaitLift(down.id)
                            dim()
                            if (lifted) {
                                current.center()
                            }
                            return@awaitEachGesture
                        }

                        val zone = ringZone(from)
                        light(zone)
                        val slop = viewConfiguration.touchSlop
                        val notch: (Int, Long) -> Unit = { direction, at ->
                            val steps = spinner.steps(direction, at, current.accelerates)
                            if (current.rotate(steps)) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        try {
                            val start = withTimeoutOrNull(HoldMs) { awaitRingStart(down.id, down.position, slop) }
                            when {
                                start == RingStart.Tap -> tapWheelZone(zone, haptics, current)
                                start == RingStart.Spin -> {
                                    dim()
                                    spinWheel(down.id, middle, outer, down.position, notch)
                                }
                                start == RingStart.Cancel -> Unit
                                zone == RingZone.NEXT || zone == RingZone.PREVIOUS -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scanWhileHeld(down.id) {
                                        current.scan(forward = zone == RingZone.NEXT)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                zone == RingZone.MENU -> when (withTimeoutOrNull(MenuHoldMoreMs) { awaitRingStart(down.id, down.position, slop) }) {
                                    RingStart.Tap -> tapWheelZone(zone, haptics, current)
                                    RingStart.Spin -> {
                                        dim()
                                        spinWheel(down.id, middle, outer, down.position, notch)
                                    }
                                    RingStart.Cancel -> Unit
                                    null -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        current.menuHeld()
                                        awaitLift(down.id)
                                    }
                                }
                                else -> when (awaitRingStart(down.id, down.position, slop)) {
                                    RingStart.Tap -> tapWheelZone(zone, haptics, current)
                                    RingStart.Spin -> {
                                        dim()
                                        spinWheel(down.id, middle, outer, down.position, notch)
                                    }
                                    RingStart.Cancel -> Unit
                                }
                            }
                        } finally {
                            dim()
                        }
                    }
                }
            }
            .drawWithCache {
                val radius = size.minDimension / 2f
                val middle = Offset(size.width / 2f, size.height / 2f)
                val label = measurer.measure(
                    "MENU",
                    TextStyle(
                        color = colors.ink,
                        fontSize = (radius * 0.088f).toSp(),
                        fontWeight = FontWeight.Black,
                        fontFamily = SFProDisplay,
                        letterSpacing = 0.04.em,
                    ),
                )
                val labelAt = Offset(middle.x - label.size.width / 2f, middle.y - radius * 0.82f - label.size.height / 2f)
                val iconHeight = radius * 0.085f
                val nextPath = skipPath(Offset(middle.x + radius * 0.80f, middle.y), iconHeight, forward = true)
                val prevPath = skipPath(Offset(middle.x - radius * 0.80f, middle.y), iconHeight, forward = false)
                val playPath = playPausePath(Offset(middle.x, middle.y + radius * 0.80f), iconHeight * 1.05f)
                val hairline = Stroke(width = 1.2f)
                val sectors = RingZone.entries.associateWith { ringSector(it, middle, radius, radius * CenterRatio) }
                onDrawBehind {
                    drawCircle(colors.face, radius, middle)
                    drawCircle(colors.edge, radius - 0.6f, middle, style = hairline)
                    val lit = glow.value
                    val zone = glowZone
                    if (lit > 0.001f && zone != null) {
                        drawPath(sectors.getValue(zone), colors.pressGlow.copy(alpha = colors.pressGlow.alpha * lit))
                    }
                    drawText(label, topLeft = labelAt)
                    drawPath(nextPath, colors.ink)
                    drawPath(prevPath, colors.ink)
                    drawPath(playPath, colors.ink)
                    val centerLit = if (zone == null) lit else 0f
                    drawCircle(lerp(colors.center, colors.centerPressed, centerLit), radius * CenterRatio, middle)
                    drawCircle(colors.edge, radius * CenterRatio - 0.6f, middle, style = hairline)
                }
            },
    )
}

// ---- Main iPod Style View ------------------------------------------------------------------

@Composable
fun IpodPlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val look = remember(settingsState.ipodTheme, settingsState.ipodWheelColor, settingsState.ipodTallScreen) {
        ipodLookOf(settingsState.ipodTheme, settingsState.ipodWheelColor, settingsState.ipodTallScreen)
    }

    val likedSongs by LibraryStore.likedSongs.collectAsStateWithLifecycle()
    val recentSongs by LibraryStore.recentSongs.collectAsStateWithLifecycle()
    val likedArtists by LibraryStore.likedArtists.collectAsStateWithLifecycle()
    val savedAlbums by LibraryStore.savedAlbums.collectAsStateWithLifecycle()
    val userPlaylists by LibraryStore.userPlaylists.collectAsStateWithLifecycle()

    val allSongs = remember(likedSongs, recentSongs, userPlaylists) {
        (likedSongs + recentSongs + userPlaylists.flatMap { it.songs })
            .distinctBy { it.id }
            .map { it.toMusicTrack() }
    }
    val allAlbums = remember(allSongs, savedAlbums) {
        val grouped = allSongs.filter { !it.album.isNullOrBlank() }.groupBy { it.album!! }
        val derived = grouped.entries.map { (name, tracks) ->
            IpodAlbumItem(
                title = name,
                artist = tracks.firstOrNull()?.artists.orEmpty(),
                art = tracks.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                tracks = tracks,
            )
        }
        if (derived.isNotEmpty()) {
            derived
        } else {
            savedAlbums.map { album ->
                IpodAlbumItem(album.title, album.subtitle, album.thumbnailUrl, emptyList())
            }
        }
    }

    val scope = rememberCoroutineScope()
    val nav = remember(scope) { IpodNavigator(scope) }
    val npState = remember { IpodNowPlayingState() }
    val cfState = remember(scope) { IpodCoverFlowState(scope) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(allAlbums) {
        cfState.albums = allAlbums
    }

    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    LaunchedEffect(npState.touchedAt) {
        if (npState.bar == IpodBar.PROGRESS) return@LaunchedEffect
        delay(2200L)
        npState.bar = IpodBar.PROGRESS
    }

    fun populateEntry(entry: IpodEntry) {
        when (entry.page) {
            IpodPage.Main -> {
                entry.rows = listOf(
                    IpodRow("coverflow", "Cover Flow", IpodPick.Open(IpodPage.CoverFlow)),
                    IpodRow("music", "Music", IpodPick.Open(IpodPage.Music)),
                    IpodRow("now", "Now Playing", IpodPick.Open(IpodPage.NowPlaying)),
                )
            }
            IpodPage.Music -> {
                entry.rows = listOf(
                    IpodRow("playlists", "Playlists", IpodPick.Open(IpodPage.Playlists)),
                    IpodRow("artists", "Artists", IpodPick.Open(IpodPage.Artists)),
                    IpodRow("albums", "Albums", IpodPick.Open(IpodPage.Albums)),
                    IpodRow("songs", "Songs", IpodPick.Open(IpodPage.Songs)),
                    IpodRow("liked", "Liked Songs", IpodPick.Open(IpodPage.LikedSongs)),
                    IpodRow("shuffle", "Shuffle Songs", IpodPick.Shuffle),
                    IpodRow("coverflow", "Cover Flow", IpodPick.Open(IpodPage.CoverFlow)),
                )
            }
            IpodPage.Playlists -> {
                entry.rows = if (userPlaylists.isEmpty()) {
                    listOf(IpodRow("empty", "No playlists yet", null))
                } else {
                    userPlaylists.map { pl ->
                        IpodRow(
                            key = "pl_${pl.id}",
                            title = pl.name,
                            pick = IpodPick.Open(IpodPage.TrackList(pl.name, pl.songs.map { it.toMusicTrack() })),
                            subtitle = "${pl.songs.size} songs",
                            art = pl.leadArtwork,
                        )
                    }
                }
            }
            IpodPage.Artists -> {
                val byArtist = allSongs.groupBy { it.artists.ifBlank { "Unknown Artist" } }
                entry.rows = if (byArtist.isEmpty() && likedArtists.isEmpty()) {
                    listOf(IpodRow("empty", "No artists yet", null))
                } else {
                    byArtist.entries.map { (name, tracks) ->
                        IpodRow(
                            key = "art_$name",
                            title = name,
                            pick = IpodPick.Open(IpodPage.TrackList(name, tracks)),
                            subtitle = "${tracks.size} songs",
                            art = tracks.firstOrNull()?.thumbnailUrl,
                        )
                    }
                }
            }
            IpodPage.Albums -> {
                entry.rows = if (allAlbums.isEmpty()) {
                    listOf(IpodRow("empty", "No albums yet", null))
                } else {
                    allAlbums.mapIndexed { idx, album ->
                        IpodRow(
                            key = "alb_$idx",
                            title = album.title,
                            pick = IpodPick.Open(IpodPage.TrackList(album.title, album.tracks)),
                            subtitle = album.artist,
                            art = album.art,
                        )
                    }
                }
            }
            IpodPage.Songs -> {
                entry.tracks = allSongs
                entry.rows = if (allSongs.isEmpty()) {
                    listOf(IpodRow("empty", "No songs in library", null))
                } else {
                    allSongs.mapIndexed { idx, track ->
                        IpodRow("s_${track.id}_$idx", track.title, IpodPick.Play(idx), track.artists)
                    }
                }
            }
            IpodPage.LikedSongs -> {
                val tracks = likedSongs.map { it.toMusicTrack() }
                entry.tracks = tracks
                entry.rows = if (tracks.isEmpty()) {
                    listOf(IpodRow("empty", "No liked songs", null))
                } else {
                    tracks.mapIndexed { idx, track ->
                        IpodRow("l_${track.id}_$idx", track.title, IpodPick.Play(idx), track.artists)
                    }
                }
            }
            is IpodPage.TrackList -> {
                entry.tracks = entry.page.songs
                entry.rows = if (entry.page.songs.isEmpty()) {
                    listOf(IpodRow("empty", "No tracks", null))
                } else {
                    entry.page.songs.mapIndexed { idx, track ->
                        IpodRow("tl_${track.id}_$idx", track.title, IpodPick.Play(idx), track.artists)
                    }
                }
            }
            IpodPage.CoverFlow, IpodPage.NowPlaying -> Unit
        }
        entry.clamp()
    }

    LaunchedEffect(nav.top.id, allSongs, allAlbums, userPlaylists, likedSongs) {
        nav.stack.forEach { populateEntry(it) }
    }

    fun activateRow(entry: IpodEntry) {
        val row = entry.rows.getOrNull(entry.selected) ?: return
        when (val pick = row.pick) {
            is IpodPick.Open -> {
                val next = nav.push(pick.page)
                populateEntry(next)
            }
            is IpodPick.Play -> {
                val list = entry.tracks
                val chosen = list.getOrNull(pick.index) ?: return
                MusicPlayerState.play(chosen, newQueue = list, expandPlayer = true)
                nav.showNowPlaying()
            }
            IpodPick.Shuffle -> {
                if (allSongs.isNotEmpty()) {
                    val shuffled = allSongs.shuffled()
                    MusicPlayerState.play(shuffled.first(), newQueue = shuffled, expandPlayer = true)
                    nav.showNowPlaying()
                }
            }
            null -> Unit
        }
    }

    val wheelActions = remember(nav, npState, cfState, allSongs) {
        object : IpodWheelActions {
            override val accelerates: Boolean
                get() = nav.top.page != IpodPage.NowPlaying

            override fun rotate(steps: Int): Boolean = when (nav.top.page) {
                IpodPage.NowPlaying -> {
                    val dur = MusicPlayerState.durationMs
                    if (npState.bar == IpodBar.SCRUB && dur > 0L) {
                        val cur = if (npState.scrubMs >= 0L) npState.scrubMs else MusicPlayerState.positionMs
                        val next = (cur + steps * 4_000L).coerceIn(0L, dur)
                        npState.scrubMs = next
                        MusicPlayerState.seekTo(next)
                        npState.touchedAt = System.currentTimeMillis()
                        true
                    } else {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val nextVol = (curVol + steps.coerceIn(-1, 1)).coerceIn(0, maxVol)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                        npState.volume = nextVol.toFloat() / maxVol
                        npState.bar = IpodBar.VOLUME
                        npState.touchedAt = System.currentTimeMillis()
                        nextVol != curVol
                    }
                }
                IpodPage.CoverFlow -> cfState.move(steps)
                else -> nav.top.move(steps)
            }

            override fun menu() {
                if (nav.top.page == IpodPage.CoverFlow && cfState.turnBack()) return
                nav.back()
            }

            override fun menuHeld() {
                if (nav.top.page == IpodPage.CoverFlow) cfState.turnBack()
                nav.backToMain()
            }

            override fun center() {
                when (nav.top.page) {
                    IpodPage.NowPlaying -> {
                        npState.bar = if (npState.bar == IpodBar.SCRUB) IpodBar.PROGRESS else IpodBar.SCRUB
                        npState.scrubMs = -1L
                        npState.touchedAt = System.currentTimeMillis()
                    }
                    IpodPage.CoverFlow -> {
                        if (cfState.flipped) {
                            val list = cfState.back.tracks
                            val chosen = list.getOrNull(cfState.back.selected) ?: return
                            MusicPlayerState.play(chosen, newQueue = list, expandPlayer = true)
                            nav.showNowPlaying()
                        } else {
                            cfState.current?.let { cfState.turnOver(it) }
                        }
                    }
                    else -> activateRow(nav.top)
                }
            }

            override fun next() = MusicPlayerState.skipNext()
            override fun previous() = MusicPlayerState.skipPrevious()
            override fun playPause() = MusicPlayerState.togglePlayPause()

            override fun scan(forward: Boolean) {
                val dur = MusicPlayerState.durationMs.takeIf { it > 0L } ?: return
                val cur = MusicPlayerState.positionMs
                MusicPlayerState.seekTo((cur + if (forward) 5_000L else -5_000L).coerceIn(0L, dur))
            }
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topPx = with(density) { statusTop.toPx() }
    val bottomPx = with(density) { navBottom.toPx() }
    val tones = remember(look) {
        StyleTones(
            played = look.body.top,
            remaining = look.body.bottom,
            ink = if (look.body.top == SilverBody.top) Color(0xFF1A1A1A) else Color(0xFFF2F2F2),
            inkSoft = Color.Gray,
            chip = Color.Black.copy(alpha = 0.25f),
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val wholeDevice = minOf(maxWidth, maxHeight) >= 600.dp || maxWidth > maxHeight * 0.62f
        val geometry = remember(w, h, topPx, bottomPx, wholeDevice, look.tall) {
            if (wholeDevice) ipodDeviceGeometry(w, h, topPx, bottomPx, look.tall)
            else ipodPhoneGeometry(w, h, topPx, bottomPx, look.tall)
        }

        // Body Chrome
        Canvas(modifier = Modifier.fillMaxSize()) {
            val body = geometry.body
            val corner = CornerRadius(geometry.corner)
            if (wholeDevice) drawRect(Color.Black)
            drawRoundRect(
                Brush.verticalGradient(listOf(look.body.top, look.body.bottom), startY = body.top, endY = body.bottom),
                body.topLeft,
                body.size,
                corner,
            )
            drawRoundRect(
                Brush.verticalGradient(
                    0f to Color(0x0D000000), 0.03f to Color.Transparent, 0.86f to Color.Transparent, 1f to Color(0x3A000000),
                    startY = body.top, endY = body.bottom,
                ),
                body.topLeft,
                body.size,
                corner,
            )
            drawRoundRect(
                Brush.horizontalGradient(
                    0f to Color(0x1C000000), 0.045f to Color.Transparent, 0.955f to Color.Transparent, 1f to Color(0x1C000000),
                    startX = body.left, endX = body.right,
                ),
                body.topLeft,
                body.size,
                corner,
            )
            // Bezel & Screen glass base
            val glassRect = Rect(
                geometry.screen.left + geometry.bezel,
                geometry.screen.top + geometry.bezel,
                geometry.screen.right - geometry.bezel,
                geometry.screen.bottom - geometry.bezel,
            )
            drawRoundRect(
                look.body.bezel,
                geometry.screen.topLeft,
                geometry.screen.size,
                CornerRadius(geometry.screenCorner),
            )
            drawRoundRect(
                look.screen.background,
                glassRect.topLeft,
                glassRect.size,
                CornerRadius((geometry.screenCorner - geometry.bezel).coerceAtLeast(2f)),
            )
        }

        // Top chevron trigger on shell above glass
        if (!previewMode && geometry.chevron != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (geometry.chevron.x - with(density) { 18.dp.toPx() }).roundToInt(),
                            (geometry.chevron.y - with(density) { 18.dp.toPx() }).roundToInt(),
                        )
                    }
                    .size(36.dp)
                    .clickable { menuOpen = !menuOpen },
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Menu",
                    tint = look.body.chevron,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // LCD Screen Viewport
        val glass = Rect(
            geometry.screen.left + geometry.bezel,
            geometry.screen.top + geometry.bezel,
            geometry.screen.right - geometry.bezel,
            geometry.screen.bottom - geometry.bezel,
        )
        val screenCornerDp = with(density) { (geometry.screenCorner - geometry.bezel).coerceAtLeast(2f).toDp() }
        val glassWidthDp = with(density) { glass.width.toDp() }
        val glassHeightDp = with(density) { glass.height.toDp() }
        val unitRatio = (glassWidthDp.value / 474f).coerceAtLeast(0.25f)
        val headerHeightDp = (46f * unitRatio).dp
        val contentHeightDp = (glassHeightDp - headerHeightDp).coerceAtLeast(40.dp)

        Box(
            modifier = Modifier
                .placeIpodRect(glass, density)
                .clip(RoundedCornerShape(screenCornerDp))
                .background(look.screen.background)
                .clipToBounds(),
        ) {
            Column(Modifier.fillMaxSize()) {
                IpodLcdHeader(
                    title = if (nav.top.page == IpodPage.CoverFlow) "Cover Flow" else nav.top.page.title,
                    playing = MusicPlayerState.isPlaying,
                    look = look,
                    height = headerHeightDp,
                    unitRatio = unitRatio,
                )
                Box(modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                    val slideVal = nav.slide.value
                    val widthPx = with(density) { glassWidthDp.toPx() }
                    val leavingEntry = nav.leaving
                    if (leavingEntry != null && slideVal < 1f) {
                        val offsetPx = if (nav.forward) -slideVal * widthPx else slideVal * widthPx
                        Box(Modifier.fillMaxSize().graphicsLayer { translationX = offsetPx }) {
                            IpodLcdPageContent(
                                entry = leavingEntry,
                                allAlbums = allAlbums,
                                look = look,
                                unitRatio = unitRatio,
                                contentHeightDp = contentHeightDp,
                                npState = npState,
                                cfState = cfState,
                                previewMode = true,
                                onActivateRow = {},
                                onCoverFlowTap = {},
                                onCoverFlowTrack = {},
                            )
                        }
                    }
                    val enterPx = if (leavingEntry != null && slideVal < 1f) {
                        if (nav.forward) (1f - slideVal) * widthPx else -(1f - slideVal) * widthPx
                    } else 0f
                    Box(Modifier.fillMaxSize().graphicsLayer { translationX = enterPx }) {
                        IpodLcdPageContent(
                            entry = nav.top,
                            allAlbums = allAlbums,
                            look = look,
                            unitRatio = unitRatio,
                            contentHeightDp = contentHeightDp,
                            npState = npState,
                            cfState = cfState,
                            previewMode = previewMode,
                            onActivateRow = { rowIdx ->
                                nav.top.selected = rowIdx
                                activateRow(nav.top)
                            },
                            onCoverFlowTap = { delta ->
                                if (!previewMode) {
                                    if (delta == 0) cfState.current?.let { cfState.turnOver(it) }
                                    else cfState.move(delta)
                                }
                            },
                            onCoverFlowTrack = { idx ->
                                val list = cfState.back.tracks
                                val chosen = list.getOrNull(idx) ?: return@IpodLcdPageContent
                                MusicPlayerState.play(chosen, newQueue = list, expandPlayer = true)
                                nav.showNowPlaying()
                            },
                        )
                    }
                }
            }
        }

        // Click Wheel
        IpodClickWheel(
            actions = wheelActions,
            colors = look.wheel,
            enabled = !previewMode && !menuOpen,
            modifier = Modifier.placeIpodRect(geometry.wheel, density),
        )

        if (!previewMode) {
            StyleMenu(
                open = menuOpen,
                onOpenChange = { menuOpen = it },
                tones = tones,
                actions = actions,
                atBottom = false,
                end = 20.dp,
                edge = statusTop + 12.dp,
                buttonSize = 34.dp,
                showButton = geometry.chevron == null,
                extras = listOf(
                    StyleMenuExtra(
                        label = "Tall Screen",
                        icon = Icons.Rounded.ChevronRight,
                        active = settingsState.ipodTallScreen,
                        keepsOpen = true,
                    ) {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_IPOD_TALL_SCREEN, !settingsState.ipodTallScreen)
                    },
                ),
            )
        }
    }
}

@Composable
private fun IpodLcdHeader(
    title: String,
    playing: Boolean,
    look: IpodLook,
    height: androidx.compose.ui.unit.Dp,
    unitRatio: Float,
) {
    Column(Modifier.fillMaxWidth().height(height)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(look.screen.header)
                .padding(horizontal = (12f * unitRatio).dp),
        ) {
            Text(
                text = title,
                color = look.screen.ink,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = (18f * unitRatio).coerceIn(9f, 22f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (playing) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = null,
                tint = Color(0xFF2889E6),
                modifier = Modifier.size((18f * unitRatio).dp),
            )
            Spacer(Modifier.width((6f * unitRatio).dp))
            // Classic green iPod battery pill
            Canvas(modifier = Modifier.size((24f * unitRatio).dp, (12f * unitRatio).dp)) {
                val bw = size.width - 2.5f
                drawRect(Color(0xFF4A4A4A), Offset.Zero, Size(bw, size.height), style = Stroke(width = 1.4f))
                drawRect(Color(0xFF6CD943), Offset(1.5f, 1.5f), Size((bw - 3f) * 0.82f, size.height - 3f))
                drawRect(Color(0xFF4A4A4A), Offset(bw, size.height * 0.28f), Size(2.5f, size.height * 0.44f))
            }
        }
        HorizontalDivider(thickness = 1.dp, color = look.screen.headerLine)
    }
}

@Composable
private fun IpodLcdPageContent(
    entry: IpodEntry,
    allAlbums: List<IpodAlbumItem>,
    look: IpodLook,
    unitRatio: Float,
    contentHeightDp: androidx.compose.ui.unit.Dp,
    npState: IpodNowPlayingState,
    cfState: IpodCoverFlowState,
    previewMode: Boolean,
    onActivateRow: (Int) -> Unit,
    onCoverFlowTap: (Int) -> Unit,
    onCoverFlowTrack: (Int) -> Unit,
) {
    when {
        entry.page == IpodPage.NowPlaying -> {
            IpodNowPlayingView(state = npState, look = look, unitRatio = unitRatio, contentHeightDp = contentHeightDp, marquee = !previewMode)
        }
        entry.page == IpodPage.CoverFlow -> {
            IpodCoverFlowView(state = cfState, look = look, unitRatio = unitRatio, onTapSide = onCoverFlowTap, onTapTrack = onCoverFlowTrack)
        }
        entry.page.isSidebar -> {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    IpodMenuListView(entry = entry, look = look, unitRatio = unitRatio, onRowTap = onActivateRow)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(look.screen.background, look.screen.artBlank.copy(alpha = 0.45f)))),
                ) {
                    val coverArt = MusicPlayerState.currentTrack?.thumbnailUrl?.highQualityThumbnail()
                        ?: MusicPlayerState.currentTrack?.thumbnailUrl
                        ?: allAlbums.firstOrNull()?.art
                    if (!coverArt.isNullOrBlank()) {
                        AsyncImage(
                            model = coverArt,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding((14f * unitRatio).dp)
                                .clip(RoundedCornerShape((8f * unitRatio).dp)),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = look.screen.softInk,
                            modifier = Modifier.size((48f * unitRatio).dp),
                        )
                    }
                }
            }
        }
        else -> {
            IpodMenuListView(entry = entry, look = look, unitRatio = unitRatio, onRowTap = onActivateRow)
        }
    }
}

@Composable
private fun IpodMenuListView(
    entry: IpodEntry,
    look: IpodLook,
    unitRatio: Float,
    onRowTap: (Int) -> Unit,
) {
    val rows = entry.rows
    val rowHeightDp = (38f * unitRatio).coerceAtLeast(22f).dp
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxVisible = (maxHeight.value / rowHeightDp.value).toInt().coerceAtLeast(4)
        LaunchedEffect(maxVisible) {
            entry.visibleRows = maxVisible
            entry.clamp()
        }
        val windowStart = entry.first.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
        val windowEnd = (windowStart + maxVisible).coerceAtMost(rows.size)
        Column(Modifier.fillMaxSize()) {
            for (idx in windowStart until windowEnd) {
                val row = rows[idx]
                val isSelected = idx == entry.selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeightDp)
                        .then(if (isSelected) Modifier.background(look.screen.highlight) else Modifier)
                        .clickable { onRowTap(idx) }
                        .padding(horizontal = (12f * unitRatio).dp),
                ) {
                    if (!row.art.isNullOrBlank()) {
                        AsyncImage(
                            model = row.art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size((rowHeightDp.value * 0.72f).dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                        Spacer(Modifier.width((8f * unitRatio).dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = row.title,
                            color = if (isSelected) Color.White else look.screen.ink,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = (15f * unitRatio).coerceIn(9f, 18f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!row.subtitle.isNullOrBlank() && isSelected) {
                            Text(
                                text = row.subtitle,
                                color = Color.White.copy(alpha = 0.8f),
                                fontFamily = SFProDisplay,
                                fontSize = (11f * unitRatio).coerceIn(7f, 13f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (row.opensPage) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else look.screen.softInk,
                            modifier = Modifier.size((18f * unitRatio).dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IpodNowPlayingView(
    state: IpodNowPlayingState,
    look: IpodLook,
    unitRatio: Float,
    contentHeightDp: androidx.compose.ui.unit.Dp,
    marquee: Boolean,
) {
    val track = MusicPlayerState.currentTrack
    val position = rememberLivePosition(animated = false, active = true)
    val duration = rememberDurationMs()
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl

    Box(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = (24f * unitRatio).dp,
                    end = (16f * unitRatio).dp,
                    top = (10f * unitRatio).dp,
                    bottom = (42f * unitRatio).dp,
                ),
        ) {
            // Classic perspective-tilted artwork
            val artSize = (contentHeightDp.value * 0.56f).coerceIn(58f, 190f).dp
            Box(
                modifier = Modifier
                    .size(artSize)
                    .graphicsLayer {
                        rotationY = 18f
                        cameraDistance = 12f * density
                    }
                    .clip(RoundedCornerShape((5f * unitRatio).dp))
                    .background(look.screen.artBlank),
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(Modifier.width((20f * unitRatio).dp))

            Column(
                verticalArrangement = Arrangement.spacedBy((2f * unitRatio).dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                    color = look.screen.ink,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = (18f * unitRatio).coerceIn(10f, 22f).sp,
                    maxLines = 1,
                    overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = if (marquee) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier,
                )
                Text(
                    text = track?.artists.orEmpty(),
                    color = look.screen.softInk,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (14.5f * unitRatio).coerceIn(8f, 17f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!track?.album.isNullOrBlank()) {
                    Text(
                        text = track?.album.orEmpty(),
                        color = look.screen.softInk,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Normal,
                        fontSize = (13.5f * unitRatio).coerceIn(8f, 16f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Bottom bar: Time/Scrub or Volume
        Crossfade(
            targetState = state.bar == IpodBar.VOLUME,
            animationSpec = tween(160),
            label = "ipodBarMode",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height((34f * unitRatio).coerceAtLeast(20f).dp)
                .padding(horizontal = (22f * unitRatio).dp, vertical = (4f * unitRatio).dp),
        ) { showVolume ->
            if (showVolume) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "VOL",
                        color = look.screen.softInk,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = (10.5f * unitRatio).coerceIn(7f, 13f).sp,
                    )
                    Spacer(Modifier.width((8f * unitRatio).dp))
                    Canvas(modifier = Modifier.weight(1f).height((12f * unitRatio).dp)) {
                        drawRoundRect(look.screen.track, cornerRadius = CornerRadius(4f))
                        drawRoundRect(
                            Brush.verticalGradient(listOf(Color(0xFF6AB9FF), Color(0xFF1F74DB))),
                            size = Size(size.width * state.volume.coerceIn(0f, 1f), size.height),
                            cornerRadius = CornerRadius(4f),
                        )
                    }
                }
            } else {
                val playedSec = rememberPlayedSeconds(position)
                val shownMs = if (state.scrubMs >= 0L) state.scrubMs else playedSec * 1_000L
                val timeSp = (11.5f * unitRatio).coerceIn(7f, 14f).sp
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = makeStyleTimeString(shownMs),
                        color = look.screen.ink,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = timeSp,
                    )
                    Spacer(Modifier.width((8f * unitRatio).dp))
                    Canvas(modifier = Modifier.weight(1f).height((14f * unitRatio).dp)) {
                        val ms = if (state.scrubMs >= 0L) state.scrubMs else position.positionMs()
                        val fraction = (ms.toFloat() / duration).coerceIn(0f, 1f)
                        val barH = size.height * 0.68f
                        val top = (size.height - barH) / 2f
                        drawRoundRect(look.screen.track, topLeft = Offset(0f, top), size = Size(size.width, barH), cornerRadius = CornerRadius(3f))
                        drawRoundRect(look.screen.trackLine, topLeft = Offset(0f, top), size = Size(size.width, barH), cornerRadius = CornerRadius(3f), style = Stroke(1f))
                        drawRoundRect(
                            Brush.verticalGradient(listOf(Color(0xFF6AB9FF), Color(0xFF1F74DB))),
                            topLeft = Offset(0f, top),
                            size = Size(size.width * fraction, barH),
                            cornerRadius = CornerRadius(3f),
                        )
                        if (state.bar == IpodBar.SCRUB) {
                            val cx = size.width * fraction
                            val cy = size.height / 2f
                            val d = size.height * 0.45f
                            val diamond = Path().apply {
                                moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close()
                            }
                            drawPath(diamond, Color(0xFF1E70D8))
                        }
                    }
                    Spacer(Modifier.width((8f * unitRatio).dp))
                    Text(
                        text = "-" + makeStyleTimeString((duration - shownMs).coerceAtLeast(0L)),
                        color = look.screen.ink,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = timeSp,
                    )
                }
            }
        }
    }
}

@Composable
private fun IpodCoverFlowView(
    state: IpodCoverFlowState,
    look: IpodLook,
    unitRatio: Float,
    onTapSide: (Int) -> Unit,
    onTapTrack: (Int) -> Unit,
) {
    val albums = state.albums
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(look.screen.background)
            .pointerInput(state.flipped) {
                detectTapGestures { at ->
                    if (state.flipped) return@detectTapGestures
                    val third = size.width / 3f
                    onTapSide(if (at.x < third) -1 else if (at.x > third * 2f) 1 else 0)
                }
            },
    ) {
        if (albums.isEmpty()) {
            Text(
                text = "No albums in library",
                color = look.screen.softInk,
                fontFamily = SFProDisplay,
                fontSize = (14f * unitRatio).sp,
                modifier = Modifier.align(Alignment.Center),
            )
            return@BoxWithConstraints
        }

        val cardSide = minOf(maxWidth * 0.46f, maxHeight * 0.58f)
        val pos = state.position.value
        val flip = state.flip.value
        val centerIdx = pos.roundToInt().coerceIn(albums.indices)

        // Draw neighbor covers around centerIdx in back-to-front order
        val range = ((centerIdx - 4)..(centerIdx + 4))
            .filter { it in albums.indices }
            .sortedByDescending { abs(it - pos) }

        for (idx in range) {
            val delta = idx - pos
            val album = albums[idx]
            val absD = abs(delta)
            val isFront = idx == state.index
            val yAngle = (delta * 52f).coerceIn(-68f, 68f)
            val xOffsetDp = delta * cardSide.value * 0.42f + (if (delta > 0f) cardSide.value * 0.28f else if (delta < 0f) -cardSide.value * 0.28f else 0f)
            val s = (1f - (absD * 0.14f).coerceAtMost(0.35f)) * (if (isFront && flip > 0.5f) 1.06f else 1f)

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-14f * unitRatio).dp)
                    .size(cardSide)
                    .graphicsLayer {
                        translationX = xOffsetDp * density
                        rotationY = yAngle + if (isFront) flip * 180f else 0f
                        scaleX = s
                        scaleY = s
                        cameraDistance = 12f * density
                        alpha = if (flip > 0.05f && !isFront) 1f - flip else 1f
                    }
                    .clip(RoundedCornerShape(4.dp))
                    .background(look.screen.artBlank),
            ) {
                if (isFront && flip > 0.5f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                            .background(look.screen.background),
                    ) {
                        IpodMenuListView(
                            entry = state.back,
                            look = look,
                            unitRatio = unitRatio,
                            onRowTap = onTapTrack,
                        )
                    }
                } else if (!album.art.isNullOrBlank()) {
                    AsyncImage(
                        model = album.art,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val current = albums.getOrNull(centerIdx)
        if (current != null && flip < 0.2f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = (6f * unitRatio).dp),
            ) {
                Text(
                    text = current.title,
                    color = look.screen.ink,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = (13.5f * unitRatio).coerceIn(8f, 16f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (current.artist.isNotBlank()) {
                    Text(
                        text = current.artist,
                        color = look.screen.softInk,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (11.5f * unitRatio).coerceIn(7f, 14f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
