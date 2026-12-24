package app.it.fast4x.rimusic.ui.components.navigation.nav

import android.annotation.SuppressLint
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.NavRoutes
import app.it.fast4x.rimusic.enums.NavigationBarPosition
import app.it.fast4x.rimusic.enums.NavigationBarType
import app.it.fast4x.rimusic.enums.UiType
import app.it.fast4x.rimusic.showSearchIconInNav
import app.it.fast4x.rimusic.showStatsIconInNav
import app.it.fast4x.rimusic.ui.components.cubicGlass
import app.it.fast4x.rimusic.ui.components.themed.Button
import app.it.fast4x.rimusic.ui.components.themed.TextIconButton
import app.it.fast4x.rimusic.ui.styling.Dimensions
import dev.lelonio.square.ui.glass.backdrop.Backdrop

// Shown when "Navigation bar position" is set to "top" or "bottom"
class HorizontalNavigationBar(
    val tabIndex: Int,
    val onTabChanged: (Int) -> Unit,
    navController: NavController,
    modifier: Modifier = Modifier,
    private val backdrop: Backdrop? = null,
    private val bottomInsetHandledByParent: Boolean = false,
): AbstractNavigationBar( navController, modifier ) {

    private fun navButtonProperties(): Modifier {
        val padding: Dp = 4.dp
        val size: Dp = 24.dp
        val border: Shape = CircleShape

        return Modifier.padding( all = padding )
                       .size( size )
                       .clip( shape = border )
    }

    @Composable
    private fun addButton(button: Button, modifier: Modifier = Modifier ) =
        // buttonList() duplicates button instead of updating them.
        // Do NOT use it
        buttonList.add {
            Box( modifier ) { button.Draw() }
        }

    @SuppressLint("ComposableNaming")
    @Composable
    private fun addButton(index: Int, button: Button, modifier: Modifier = Modifier ) =
        // buttonList() duplicates button instead of updating them
        // Do NOT use it
        buttonList.add( index ) {
            Box( modifier ) { button.Draw() }
        }

    @Composable
    private fun bottomPadding(): Dp {
        if (bottomInsetHandledByParent) return 0.dp
        return if ( NavigationBarPosition.Bottom.isCurrent() )
            with( LocalDensity.current ) {
                WindowInsets.systemBars.getBottom( this ).toDp()
            }
        else
            5.dp
    }

    private fun topPadding(): Dp = 0.dp

    @Composable
    override fun add(buttons: @Composable (@Composable (Int, String, Int) -> Unit) -> Unit) {
        val transition = updateTransition(targetState = tabIndex, label = null)
        val isGlass = backdrop != null
        val selectedColor = when {
            isGlass -> Color(0xFFFFF8E8)
            UiType.Apple.isCurrent() -> colorPalette().accent
            else -> colorPalette().text
        }
        val unselectedColor = if (isGlass) Color.White.copy(alpha = 0.78f) else colorPalette().textDisabled

        buttons { index, text, iconId ->

            val color by transition.animateColor(label = "") {
                if (it == index) selectedColor else unselectedColor
            }

            val button: Button =
                if ( NavigationBarType.IconOnly.isCurrent() )
                    Button( iconId, color, 12.dp, 20.dp )
                else
                    TextIconButton( text, iconId, color, 0.dp, Dimensions.navigationRailIconOffset * 3 )

            val contentModifier = Modifier
                .then(if (isGlass) Modifier.fillMaxSize() else Modifier)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = { onTabChanged(index) })

            addButton( button, contentModifier )
        }
    }

    @Composable
    override fun BackButton(): NavigationButton {
        val button = super.BackButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun SettingsButton(): NavigationButton {
        val button = super.SettingsButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun StatsButton(): NavigationButton {
        val button = super.StatsButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun SearchButton(): NavigationButton {
        val button = super.SearchButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun Draw() {
        if( buttonList.size < 2 ) return

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
            modifier = modifier.padding( top = topPadding(), bottom = bottomPadding() )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceAround,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (backdrop != null) 82.dp else Dimensions.navigationBarHeight - 10.dp)
            ) {

                val scrollState = rememberScrollState()
                val isApple = UiType.Apple.isCurrent()
                val roundedCornerShape =
                    if (isApple && NavigationBarPosition.Bottom.isCurrent())
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    else if ( NavigationBarPosition.Bottom.isCurrent() )
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    else
                        RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)

                // Settings button only visible when
                // UI is not RiMusic and current location isn't home screen
                if( UiType.ViMusic.isCurrent() && NavRoutes.home.isNotHere( navController ) )
                    BackButton().Draw()

                if (backdrop == null) {
                    // Keep the original navigation appearance and layout when glass is off.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(roundedCornerShape)
                            .background(if (isApple) colorPalette().background0 else colorPalette().background1)
                            .border(
                                width = if (isApple) 1.dp else 0.dp,
                                color = if (isApple) colorPalette().textDisabled.copy(alpha = 0.16f)
                                    else colorPalette().background1,
                                shape = roundedCornerShape,
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth().fillMaxSize().horizontalScroll(scrollState),
                            content = { buttonList().forEach { it() } }
                        )
                    }
                } else {
                    // Square-inspired floating capsule: refracted page underneath,
                    // bright hairline rim, and a dark inset for the selected Cubic tab.
                    val capsule = RoundedCornerShape(50)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(74.dp)
                            .cubicGlass(capsule, backdrop)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                            modifier = Modifier.fillMaxSize().horizontalScroll(scrollState),
                        ) {
                            val selectionTransition = updateTransition(targetState = tabIndex, label = "glass-nav-selection")
                            buttonList().forEachIndexed { index, tab ->
                                val selectedSurface by selectionTransition.animateColor(label = "glass-nav-tab-$index") {
                                    if (it == index) Color.Black.copy(alpha = 0.38f) else Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .width(if (NavigationBarType.IconOnly.isCurrent()) 62.dp else 84.dp)
                                        .fillMaxSize()
                                        .padding(horizontal = 2.dp, vertical = 1.dp)
                                        .clip(capsule)
                                        .background(selectedSurface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    tab()
                                }
                            }
                        }
                    }
                }

                // Search button only visible when
                // UI is not RiMusic and must be explicitly turned on
                if( UiType.ViMusic.isCurrent() && showSearchIconInNav() )
                    SearchButton()

                // Settings button only visible when
                // UI is not RiMusic
                if( UiType.ViMusic.isCurrent() )
                    SettingsButton().Draw()

                // Statistics button only visible when
                // UI is not RiMusic and must be explicitly turned on
                if( UiType.ViMusic.isCurrent() && showStatsIconInNav() )
                    StatsButton()
            }
        }
    }
}
