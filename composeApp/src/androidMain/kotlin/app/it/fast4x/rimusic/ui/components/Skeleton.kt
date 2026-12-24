package app.it.fast4x.rimusic.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarDefaults.windowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.kreate.android.BuildConfig
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.CheckUpdateState
import app.it.fast4x.rimusic.enums.NavigationBarPosition
import app.it.fast4x.rimusic.enums.PlayerPosition
import app.it.fast4x.rimusic.enums.UiType
import app.it.fast4x.rimusic.ui.components.navigation.header.AppHeader
import app.it.fast4x.rimusic.ui.components.navigation.header.AppleAppHeader
import app.it.fast4x.rimusic.ui.components.navigation.nav.AbstractNavigationBar
import app.it.fast4x.rimusic.ui.components.navigation.nav.HorizontalNavigationBar
import app.it.fast4x.rimusic.ui.components.navigation.nav.VerticalNavigationBar
import app.it.fast4x.rimusic.utils.checkUpdateStateKey
import app.it.fast4x.rimusic.utils.checkBetaUpdatesKey
import app.it.fast4x.rimusic.utils.playerPositionKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.seenChangelogsVersionKey
import app.it.fast4x.rimusic.utils.transition
import app.kreate.android.me.knighthat.updater.ChangelogsDialog
import app.kreate.android.me.knighthat.updater.CheckForUpdateDialog
import app.kreate.android.me.knighthat.updater.NewUpdateAvailableDialog
import app.kreate.android.me.knighthat.updater.Updater
import dev.lelonio.square.ui.glass.backdrop.backdrops.layerBackdrop
import dev.lelonio.square.ui.glass.backdrop.backdrops.rememberLayerBackdrop

// THIS IS THE SCAFFOLD
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Skeleton(
    navController: NavController,
    tabIndex: Int = 0,
    onTabChanged: (Int) -> Unit = {},
    miniPlayer: @Composable (() -> Unit)? = null,
    swipeTabCount: Int = 0,
    navBarContent: @Composable (@Composable (Int, String, Int) -> Unit) -> Unit,
    content: @Composable AnimatedVisibilityScope.(Int) -> Unit
) {
    val glassNavigationBar by rememberGlassNavigationBarEnabled()
    val overlayGlassNavigationBar = glassNavigationBar &&
        (NavigationBarPosition.Bottom.isCurrent() || NavigationBarPosition.Top.isCurrent())
    val overlayGlassNavigationBarAtTop = overlayGlassNavigationBar && NavigationBarPosition.Top.isCurrent()
    val overlayGlassNavigationBarAtBottom = overlayGlassNavigationBar && NavigationBarPosition.Bottom.isCurrent()
    val glassNavigationBarHeight = if (overlayGlassNavigationBar) 82.dp else 0.dp
    val navBackdrop = if (overlayGlassNavigationBar) rememberLayerBackdrop() else null
    val playerPosition by rememberPreference(playerPositionKey, PlayerPosition.Bottom)
    val navigationBar: AbstractNavigationBar =
        when( NavigationBarPosition.current() ) {
            NavigationBarPosition.Left, NavigationBarPosition.Right ->
                VerticalNavigationBar( tabIndex, onTabChanged, navController )
            NavigationBarPosition.Top, NavigationBarPosition.Bottom ->
                HorizontalNavigationBar(
                    tabIndex,
                    onTabChanged,
                    navController,
                    backdrop = navBackdrop,
                    bottomInsetHandledByParent = overlayGlassNavigationBarAtBottom,
                )
        }
    navigationBar.add( navBarContent )

    val appHeader: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            when (UiType.current()) {
                UiType.RiMusic -> AppHeader(navController).Draw()
                UiType.Apple -> AppleAppHeader(navController)
                UiType.ViMusic -> Unit
            }

            if ( NavigationBarPosition.Top.isCurrent() && !overlayGlassNavigationBarAtTop )
                navigationBar.Draw()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val modifier: Modifier =
        if( UiType.ViMusic.isCurrent() && navigationBar is HorizontalNavigationBar)
            Modifier
        else
            Modifier.nestedScroll( scrollBehavior.nestedScrollConnection )

    Scaffold(
        modifier = modifier,
        containerColor = colorPalette().background0,
        topBar = appHeader,
        bottomBar = {
            if ( NavigationBarPosition.Bottom.isCurrent() && !overlayGlassNavigationBarAtBottom )
                navigationBar.Draw()
        }
    ) {
        val paddingSides = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
        val innerPadding =
            if( NavigationBarPosition.Top.isCurrent() )
                windowInsets.only( paddingSides ).asPaddingValues()
            else if (overlayGlassNavigationBar)
                windowInsets.only(WindowInsetsSides.Horizontal).asPaddingValues()
            else
                PaddingValues( Dp.Hairline )

        Box(Modifier.padding(it).padding(innerPadding).fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(navBackdrop?.let {
                        Modifier.layerBackdrop(it, minCaptureIntervalMillis = 250L)
                    } ?: Modifier)
            ) {
            Row(
                Modifier
                    .background(colorPalette().background0)
                    .fillMaxSize()
            ) {
                if( NavigationBarPosition.Left.isCurrent() )
                    navigationBar.Draw()

                val topPadding = if ( UiType.ViMusic.isCurrent() ) 30.dp else 0.dp
                var horizontalDragTotal = 0f
                val swipeModifier = if (swipeTabCount > 1) {
                    Modifier.pointerInput(tabIndex, swipeTabCount) {
                        detectHorizontalDragGestures(
                            onDragStart = { horizontalDragTotal = 0f },
                            onHorizontalDrag = { _, dragAmount -> horizontalDragTotal += dragAmount },
                            onDragEnd = {
                                when {
                                    horizontalDragTotal < -90f && tabIndex < swipeTabCount - 1 -> onTabChanged(tabIndex + 1)
                                    horizontalDragTotal > 90f && tabIndex > 0 -> onTabChanged(tabIndex - 1)
                                }
                            }
                        )
                    }
                } else Modifier

                AnimatedContent(
                    targetState = tabIndex,
                    transitionSpec = transition(),
                    content = content,
                    label = "",
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(top = if (overlayGlassNavigationBarAtTop) glassNavigationBarHeight else 0.dp)
                        .padding(bottom = if (overlayGlassNavigationBarAtBottom) glassNavigationBarHeight else 0.dp)
                        .padding( top = topPadding )
                        .then(swipeModifier)
                )

                if( NavigationBarPosition.Right.isCurrent() )
                    navigationBar.Draw()
            }

            val playerAlignment =
                if (playerPosition == PlayerPosition.Top)
                    Alignment.TopCenter
                else
                    Alignment.BottomCenter

            Box(
                Modifier
                    .padding(
                        top = if (playerPosition == PlayerPosition.Top) {
                            5.dp + (if (overlayGlassNavigationBarAtTop) glassNavigationBarHeight else 0.dp)
                        } else 0.dp
                    )
                    .padding(bottom = if (playerPosition == PlayerPosition.Bottom && overlayGlassNavigationBarAtBottom) glassNavigationBarHeight else 0.dp)
                    .align( playerAlignment ),
                content = { miniPlayer?.invoke() }
            )
            }

            if (overlayGlassNavigationBar) {
                Box(Modifier.align(if (overlayGlassNavigationBarAtTop) Alignment.TopCenter else Alignment.BottomCenter)) {
                    navigationBar.Draw()
                }
            }
        }
    }

    NewUpdateAvailableDialog.Render()
    CheckForUpdateDialog.Render()

    // Function to extract the version suffix
    fun extractVersionSuffix(versionStr: String): String {
        val parts = versionStr.removePrefix("v").split("-")
        return if (parts.size > 1) parts[1] else ""
    }

    val check4UpdateState by rememberPreference( checkUpdateStateKey, CheckUpdateState.Enabled )
    val checkBetaUpdates by rememberPreference( checkBetaUpdatesKey, extractVersionSuffix(BuildConfig.VERSION_NAME) == "b" )
    
    // Reset update state when beta preferences change
    LaunchedEffect( checkBetaUpdates ) {
        if (NewUpdateAvailableDialog.isActive) {
            // If beta preferences changed and there's an active update dialog, recheck
            NewUpdateAvailableDialog.isCancelled = false
            Updater.checkForUpdate(checkBetaUpdates = checkBetaUpdates)
        }
    }
    
    LaunchedEffect( check4UpdateState ) {
        when( check4UpdateState ) {
            CheckUpdateState.Enabled  -> Updater.checkForUpdate(checkBetaUpdates = checkBetaUpdates)
            CheckUpdateState.Ask      -> CheckForUpdateDialog.isActive = true
            CheckUpdateState.Disabled -> { /* Does nothing */ }
        }
    }

    val seenChangelogs = rememberPreference( seenChangelogsVersionKey, "" )
    if( seenChangelogs.value != BuildConfig.VERSION_NAME ) {
        val changelogs = remember {
            ChangelogsDialog( seenChangelogs )
        }
        changelogs.Render()
    }
}
