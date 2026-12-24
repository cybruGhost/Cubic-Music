package app.it.fast4x.rimusic.ui.components

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.utils.glassNavigationBarKey
import app.it.fast4x.rimusic.utils.preferences
import dev.lelonio.square.ui.glass.backdrop.Backdrop
import dev.lelonio.square.ui.glass.backdrop.BackdropEffectScope
import dev.lelonio.square.ui.glass.backdrop.drawBackdrop
import dev.lelonio.square.ui.glass.backdrop.effects.blur
import dev.lelonio.square.ui.glass.backdrop.effects.lens
import dev.lelonio.square.ui.glass.backdrop.effects.vibrancy
import dev.lelonio.square.ui.glass.backdrop.highlight.Highlight
import dev.lelonio.square.ui.glass.backdrop.shadow.Shadow

// Square scales pixel-based effect values with the layer resolution. Keep the
// same relationship here so the lens bends the page instead of smearing it.
private const val NAV_GLASS_BACKDROP_SCALE = 0.65f

// These do not depend on composition. Stable callbacks keep a nav-bar recomposition
// from rebuilding the backdrop's blur/lens pipeline and re-recording the page.
private val glassEffects: BackdropEffectScope.() -> Unit = {
    vibrancy()
    blur(12.dp.toPx() * NAV_GLASS_BACKDROP_SCALE)
    lens(
        19.2.dp.toPx() * NAV_GLASS_BACKDROP_SCALE,
        28.8.dp.toPx() * NAV_GLASS_BACKDROP_SCALE,
    )
}
private val glassHighlight: () -> Highlight? = { Highlight.Default.copy(alpha = 0.46f) }
private val glassShadow: () -> Shadow? = { Shadow.Default }

/** Observe the Appearance switch even while the surrounding scaffold stays composed. */
@Composable
fun rememberGlassNavigationBarEnabled(): State<Boolean> {
    val context = LocalContext.current
    val preferences = remember(context) { context.preferences }
    val enabled = remember(preferences) {
        mutableStateOf(preferences.getBoolean(glassNavigationBarKey, false))
    }
    DisposableEffect(preferences) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == glassNavigationBarKey) {
                enabled.value = changed.getBoolean(glassNavigationBarKey, false)
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

/** Refracted Square backdrop when a page layer is available; tint-only fallback elsewhere. */
@Composable
fun Modifier.cubicGlass(shape: Shape, backdrop: Backdrop? = null): Modifier {
    val palette = colorPalette()
    if (backdrop != null) {
        val shapeBlock = remember(shape) { { shape } }
        val surfaceTint = palette.background1.copy(alpha = 0.22f)
        val surface: DrawScope.() -> Unit = remember(surfaceTint) {
            {
                drawRect(surfaceTint)
                drawRect(Color.White.copy(alpha = 0.12f))
            }
        }
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = shapeBlock,
            effects = glassEffects,
            highlight = glassHighlight,
            shadow = glassShadow,
            onDrawSurface = surface,
            backdropScale = NAV_GLASS_BACKDROP_SCALE,
        )
    }
    return this.background(
            Brush.verticalGradient(
                0f to palette.background1.copy(alpha = 0.88f),
                0.52f to palette.background0.copy(alpha = 0.79f),
                1f to palette.background1.copy(alpha = 0.91f),
            ),
            shape,
        )
        .border(
            1.dp,
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.24f),
                0.5f to palette.text.copy(alpha = 0.08f),
                1f to Color.White.copy(alpha = 0.04f),
            ),
            shape,
        )
}
