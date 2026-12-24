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

package com.darkxvenom.itune.ui.library


import androidx.compose.ui.res.stringResource
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import coil.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.darkxvenom.itune.data.library.PlaylistStorageHelper
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.NewReleaseAlbum
import com.darkxvenom.itune.backend.ReleaseType
import com.darkxvenom.itune.data.auth.GoogleAuthStore
import com.darkxvenom.itune.data.auth.YouTubeLibrarySyncManager
import com.darkxvenom.itune.data.library.ContentLocaleCatalog
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.NewReleasesRepository
import com.darkxvenom.itune.data.library.SavedCollectionEntry
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.wrap.WrapRepository
import com.darkxvenom.itune.data.model.CARD_ART_PX
import com.darkxvenom.itune.data.model.LibraryMenuItem
import com.darkxvenom.itune.data.model.LibraryPinItem
import com.darkxvenom.itune.data.model.LibraryRecentAlbum
import com.darkxvenom.itune.data.model.artworkAt
import com.darkxvenom.itune.data.repository.ImageCacheManager
import com.darkxvenom.itune.data.repository.MusicRepository
import com.darkxvenom.itune.ui.artist.components.CoverPlaceholder
import com.darkxvenom.itune.ui.artist.components.ExplicitBadge
import com.darkxvenom.itune.ui.artist.components.ShimmerBox
import com.darkxvenom.itune.ui.artist.icons.SfIcons
import com.darkxvenom.itune.ui.components.AppleMemojiAvatar
import com.darkxvenom.itune.ui.components.TopSpringLoadingBar
import com.darkxvenom.itune.ui.components.rememberSpringOverscrollState
import com.darkxvenom.itune.ui.components.springOverscroll
import com.darkxvenom.itune.ui.theme.AppleOledBlack
import com.darkxvenom.itune.ui.theme.AppleTextPrimary
import com.darkxvenom.itune.ui.theme.AppleTextSecondary
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onPinClick: (LibraryPinItem) -> Unit = {},
    onFavoriteArtistClick: (SavedCollectionEntry) -> Unit = {},
    onMenuItemClick: (LibraryMenuItem) -> Unit = {},
    onRecentAlbumClick: (LibraryRecentAlbum) -> Unit = {},
    onRecentlyAddedClick: () -> Unit = {},
    onNewReleaseClick: (NewReleaseAlbum) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onProfileLongClick: (() -> Unit)? = null,
    onRecognizeClick: () -> Unit = {},
    onSpotifyImportClick: () -> Unit = {},
    onTimeTravelClick: () -> Unit = {},
) {
    val context = LocalContext.current
    var showImportChoiceDialog by remember { mutableStateOf(false) }
    var showSpotifyImportDialog by remember { mutableStateOf(false) }
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val result = PlaylistStorageHelper.importFromFileUri(context, uri)
            result.onSuccess { pl ->
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_playlist_imported, pl.name, pl.songs.size),
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_playlist_import_failed, err.message ?: "Invalid file"),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
    val listState = rememberLazyListState()
    val overscrollState = rememberSpringOverscrollState()
    var isRefreshing by remember { mutableStateOf(false) }
    val likedArtists by LibraryStore.likedArtists.collectAsStateWithLifecycle()
    val topArtists = remember(likedArtists) { likedArtists.take(6) }
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val localeSignature = remember(settingsState.contentLanguage, settingsState.contentCountry) {
        SettingsStore.localeSignature()
    }
    val newReleases by NewReleasesRepository.releases.collectAsStateWithLifecycle()
    val releasesLoading by NewReleasesRepository.isLoading.collectAsStateWithLifecycle()
    val recentlyAddedReleases = remember(newReleases, settingsState.hideExplicitContent) {
        val visible = ContentLocaleCatalog.filterVisible(newReleases, settingsState.hideExplicitContent) {
            it.isExplicit
        }
        val albumsOnly = visible.filter { it.releaseType == ReleaseType.ALBUM }
        (albumsOnly + visible).distinctBy { it.browseId }.take(6)
    }

    LaunchedEffect(localeSignature) {
        NewReleasesRepository.ensureLoaded()
    }

    // ONLY trigger loading when pulling down from the very top of the list (item 0)
    // Never trigger at the bottom/end of the screen
    LaunchedEffect(overscrollState.offset.value) {
        if (listState.firstVisibleItemIndex == 0 && overscrollState.offset.value > 25f && !isRefreshing) {
            isRefreshing = true
            NewReleasesRepository.refresh()
            if (GoogleAuthStore.isSignedIn) {
                YouTubeLibrarySyncManager.launchFullSync(context)
            }
        }
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(3500) // Keep loading beam active for ~3.5 seconds
            isRefreshing = false
        }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 4
        }
    }

    val topShadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "LibraryTopShadeAlpha"
    )

    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .springOverscroll(overscrollState),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 156.dp + navBottomDp)
        ) {
            // Header: Large Title "Library" + Profile Avatar (NO 3-dot button)
            item(key = "library_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 8.dp, bottom = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ui_library),
                            color = AppleTextPrimary,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )

                        // Profile Icon Only (No 3-dot button)
                        AppleMemojiAvatar(
                            size = 38.dp,
                            onClick = onProfileClick,
                            onLongClick = onProfileLongClick,
                        )
                    }
                }
            }

            item(key = "library_action_cards") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LibraryTransferBanner(
                        onClick = { showImportChoiceDialog = true },
                    )
                    LibraryTimeTravelDarkCard(
                        onClick = onTimeTravelClick,
                    )
                }
            }

            // Favorite Artists (max 6): 3 Columns x up to 2 Rows in the same rounded-square tile UI
            if (topArtists.isNotEmpty()) {
                item(key = "library_pins_grid") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        topArtists.chunked(3).forEach { rowArtists ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowArtists.forEach { artist ->
                                    LibraryFavoriteArtistCard(
                                        artist = artist,
                                        onClick = { onFavoriteArtistClick(artist) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowArtists.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                item(key = "spacer_menu") {
                    Spacer(modifier = Modifier.height(26.dp))
                }
            }

            // Navigation Menu List: Playlists, Artists, Albums, Songs
            // With pure WHITE icons in dark mode as requested
            item(key = "library_nav_list") {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val menuItems = MusicRepository.libraryMenuItems
                    val likedSongs by LibraryStore.likedSongs.collectAsStateWithLifecycle()
                    val archivedWraps by WrapRepository.archivedWraps.collectAsStateWithLifecycle()
                    menuItems.forEachIndexed { index, item ->
                        LibraryMenuRow(
                            item = item,
                            onClick = {
                                onMenuItemClick(item)
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 44.dp),
                            color = Color(0x1FFFFFFF),
                            thickness = 0.5.dp
                        )
                    }
                    LibraryLikedSongsMenuRow(
                        count = likedSongs.size,
                        onClick = {
                            onMenuItemClick(
                                LibraryMenuItem(
                                    id = "lm5",
                                    title = "Liked Songs",
                                    iconRes = R.drawable.ic_lib_songs,
                                ),
                            )
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp),
                        color = Color(0x1FFFFFFF),
                        thickness = 0.5.dp
                    )
                    LibraryCachedSongsMenuRow(
                        count = com.darkxvenom.itune.backend.MusicCacheManager.cachedTracks.size,
                        sizeText = com.darkxvenom.itune.backend.MusicCacheManager.formatStorageSize(com.darkxvenom.itune.backend.MusicCacheManager.totalStorageBytes.longValue),
                        onClick = {
                            onMenuItemClick(
                                LibraryMenuItem(
                                    id = "lm_cached",
                                    title = "Downloaded & Cached",
                                    iconRes = R.drawable.ic_settings_downloads,
                                ),
                            )
                        },
                    )
                    if (archivedWraps.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 44.dp),
                            color = Color(0x1FFFFFFF),
                            thickness = 0.5.dp
                        )
                        LibraryWrappersMenuRow(
                            count = archivedWraps.size,
                            onClick = {
                                onMenuItemClick(
                                    LibraryMenuItem(
                                        id = "lm_wrappers",
                                        title = "Wrappers",
                                        iconRes = R.drawable.ic_itune_waves,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item(key = "spacer_recent") {
                Spacer(modifier = Modifier.height(30.dp))
            }

            // "Recently Added" Section Header with trailing arrow -> opens full-screen Apple New Releases
            item(key = "recently_added_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onRecentlyAddedClick() }
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ui_recently_added),
                        color = AppleTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = stringResource(R.string.ui_see_all_new_releases),
                        tint = Color(0x99FFFFFF),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Recently Added 2-Column Grid powered by AirBeats New Releases Albums
            item(key = "recently_added_grid") {
                if (releasesLoading && recentlyAddedReleases.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        repeat(2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                repeat(2) {
                                    LibraryRecentAlbumSkeleton(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else if (recentlyAddedReleases.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        recentlyAddedReleases.chunked(2).forEach { rowAlbums ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                rowAlbums.forEach { release ->
                                    LibraryNewReleaseCard(
                                        release = release,
                                        onClick = { onNewReleaseClick(release) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowAlbums.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    val fallbackAlbums = MusicRepository.libraryRecentAlbums
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        fallbackAlbums.chunked(2).forEach { rowAlbums ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                rowAlbums.forEach { album ->
                                    LibraryRecentAlbumCard(
                                        album = album,
                                        onClick = { onRecentAlbumClick(album) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowAlbums.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Status Bar Area Black Blur Shade Scrim: Only appears when scrolling down
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(110.dp)
                .graphicsLayer { alpha = topShadeAlpha }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AppleOledBlack,
                            AppleOledBlack.copy(alpha = 0.94f),
                            AppleOledBlack.copy(alpha = 0.65f),
                            AppleOledBlack.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Sleek Left-to-Right Animated Loading Line: ONLY visible when at the top (never at the bottom)
        TopSpringLoadingBar(
            isVisible = isRefreshing && listState.firstVisibleItemIndex == 0,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (showImportChoiceDialog) {
            PlaylistImportChoiceDialog(
                onImportFromStorage = {
                    showImportChoiceDialog = false
                    importFileLauncher.launch(arrayOf("text/plain", "text/*", "*/*"))
                },
                onImportFromSpotify = {
                    showImportChoiceDialog = false
                    showSpotifyImportDialog = true
                    onSpotifyImportClick()
                },
                onDismiss = { showImportChoiceDialog = false },
            )
        }

        if (showSpotifyImportDialog) {
            PlaylistImportDialog(
                onDismiss = { showSpotifyImportDialog = false }
            )
        }
    }
}

@Composable
private fun LibraryRedRecognitionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "recogCardScale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFE22836), Color(0xFFBB1E2A)),
                ),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = Color(0xFFE22836),
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ui_irecognition),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.ui_identify_music_playing_around_you),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = stringResource(R.string.ui_identify),
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Composable
private fun LibraryTimeTravelDarkCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timeTravelDarkScale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF121214))
            .border(0.7.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF232328))
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.replay),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.ui_time_travel_88c82a47),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.ui_your_music_replay_statistics),
                color = Color(0xFF8E8E93),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(0.5.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(R.string.ui_replay),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
        }
    }
}

private enum class TransferProviderBadge {
    SPOTIFY,
    APPLE_MUSIC,
    TIDAL,
    YOUTUBE_MUSIC,
}

private val TransferSquircleShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val rx = w / 2f
    val ry = h / 2f
    val invN = 2.0 / 5.0
    val steps = 48
    for (i in 0..steps) {
        val theta = (2.0 * Math.PI * i) / steps
        val cosT = cos(theta)
        val sinT = sin(theta)
        val x = (cx + rx * sign(cosT) * abs(cosT).pow(invN)).toFloat()
        val y = (cy + ry * sign(sinT) * abs(sinT).pow(invN)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
private fun LibraryTransferBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "transferBannerScale",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF121214))
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 22.dp),
    ) {
        TransferProviderMarquee(modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(20.dp))

        Column(modifier = Modifier.padding(horizontal = 22.dp)) {
            Text(
                text = "Transfer & Import Music",
                color = Color.White,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Import playlists from Spotify or backup files",
                color = Color(0xFF8E8E93),
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransferProviderMarquee(
    modifier: Modifier = Modifier,
) {
    val providers = remember { TransferProviderBadge.entries }
    val tile = 56.dp
    val gap = 14.dp
    val setWidth = (tile + gap) * providers.size
    val setPx = with(LocalDensity.current) { setWidth.toPx() }
    val transition = rememberInfiniteTransition(label = "transferMarquee")
    val travel by transition.animateFloat(
        initialValue = 0f,
        targetValue = setPx,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 2600 * providers.size,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "transferTravel",
    )

    BoxWithConstraints(
        modifier = modifier
            .height(tile)
            .clipToBounds(),
    ) {
        val sets = (ceil(maxWidth / setWidth).toInt() + 1).coerceAtLeast(2)
        Row(
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -travel },
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(sets) {
                providers.forEach { badge ->
                    TransferProviderSquircle(badge = badge, size = tile)
                }
            }
        }
    }
}

@Composable
private fun TransferProviderSquircle(
    badge: TransferProviderBadge,
    size: androidx.compose.ui.unit.Dp,
) {
    val backgroundBrush = when (badge) {
        TransferProviderBadge.SPOTIFY ->
            SolidColor(Color(0xFF191414))
        TransferProviderBadge.APPLE_MUSIC ->
            Brush.verticalGradient(listOf(Color(0xFFFA5C70), Color(0xFFFA2D48)))
        TransferProviderBadge.TIDAL ->
            SolidColor(Color.Black)
        TransferProviderBadge.YOUTUBE_MUSIC ->
            SolidColor(Color(0xFFFF0000))
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(TransferSquircleShape)
            .background(backgroundBrush)
            .then(
                if (badge == TransferProviderBadge.TIDAL || badge == TransferProviderBadge.SPOTIFY) {
                    Modifier.border(0.6.dp, Color.White.copy(alpha = 0.14f), TransferSquircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (badge) {
            TransferProviderBadge.SPOTIFY -> {
                Image(
                    painter = painterResource(R.drawable.ic_spotify),
                    contentDescription = "Spotify",
                    modifier = Modifier.size(size * 0.66f),
                )
            }
            TransferProviderBadge.APPLE_MUSIC -> {
                Image(
                    painter = painterResource(R.drawable.ic_provider_apple_music),
                    contentDescription = "Apple Music",
                    modifier = Modifier.size(size * 0.60f),
                )
            }
            TransferProviderBadge.TIDAL -> {
                Image(
                    painter = painterResource(R.drawable.ic_provider_tidal),
                    contentDescription = "Tidal",
                    modifier = Modifier.size(size * 0.56f),
                )
            }
            TransferProviderBadge.YOUTUBE_MUSIC -> {
                Image(
                    painter = painterResource(R.drawable.ic_provider_youtube_music),
                    contentDescription = "YouTube Music",
                    modifier = Modifier.size(size * 0.74f),
                )
            }
        }
    }
}

@Composable
private fun LibraryFavoriteArtistCard(
    artist: SavedCollectionEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF1C1C1E))
        ) {
            if (artist.thumbnailUrl.isNullOrBlank()) {
                CoverPlaceholder(
                    icon = Icons.Rounded.Person,
                    base = Color(0xFF1C1C1E),
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = artist.thumbnailUrl.artworkAt(CARD_ART_PX),
                    contentDescription = artist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = artist.title,
            color = AppleTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.1).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LibraryMenuRow(
    item: LibraryMenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon color WHITE in dark mode as requested
        Icon(
            painter = painterResource(id = item.iconRes),
            contentDescription = item.title,
            tint = Color.White,
            modifier = Modifier.size(23.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = item.title,
            color = AppleTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = stringResource(R.string.open),
            tint = Color(0x66FFFFFF),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun LibraryLikedSongsMenuRow(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = SfIcons.StarFill,
            contentDescription = stringResource(R.string.ui_liked_songs),
            tint = LibraryCrimsonAccent,
            modifier = Modifier.size(22.dp)
        )

        Spacer(modifier = Modifier.width(17.dp))

        Text(
            text = stringResource(R.string.ui_liked_songs),
            color = AppleTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.weight(1f)
        )

        if (count > 0) {
            Text(
                text = count.toString(),
                color = Color(0x99FFFFFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = stringResource(R.string.open),
            tint = Color(0x66FFFFFF),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun LibraryWrappersMenuRow(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_itune_waves),
            contentDescription = "Wrappers",
            tint = Color(0xFFFA2D48),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(17.dp))
        Text(
            text = "Wrappers",
            color = AppleTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                color = Color(0x99FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = stringResource(R.string.open),
            tint = Color(0x66FFFFFF),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun LibraryCachedSongsMenuRow(
    count: Int,
    sizeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_settings_downloads),
            contentDescription = stringResource(R.string.ui_downloaded_cached),
            tint = Color(0xFF007AFF),
            modifier = Modifier.size(22.dp)
        )

        Spacer(modifier = Modifier.width(17.dp))

        Text(
            text = stringResource(R.string.ui_downloaded_cached),
            color = AppleTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.weight(1f)
        )

        if (count > 0) {
            Text(
                text = stringResource(R.string.ui_text_c75f125c6f, count, sizeText),
                color = Color(0x99FFFFFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = stringResource(R.string.open),
            tint = Color(0x66FFFFFF),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun LibraryNewReleaseCard(
    release: NewReleaseAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1C1C1E))
                .border(0.5.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(10.dp))
        ) {
            AsyncImage(
                model = release.thumbnailUrl?.artworkAt(CARD_ART_PX),
                contentDescription = release.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = release.title,
                color = AppleTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (release.isExplicit) {
                Spacer(modifier = Modifier.width(5.dp))
                ExplicitBadge(color = AppleTextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = release.subtitleLine,
            color = AppleTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.1).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryRecentAlbumSkeleton(
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(14.dp),
            shape = RoundedCornerShape(5.dp)
        )
        Spacer(modifier = Modifier.height(5.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(11.dp),
            shape = RoundedCornerShape(5.dp)
        )
    }
}

@Composable
private fun LibraryRecentAlbumCard(
    album: LibraryRecentAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cachedUrl by remember(album.imageUrl) {
        mutableStateOf(ImageCacheManager.cachedImageUrl(album.imageUrl, context))
    }

    LaunchedEffect(album.imageUrl) {
        ImageCacheManager.cacheImage(album.imageUrl, context)
        cachedUrl = ImageCacheManager.cachedImageUrl(album.imageUrl, context)
    }

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        AsyncImage(
            model = cachedUrl,
            contentDescription = album.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1C1C1E))
        )

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = album.title,
            color = AppleTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = album.artist,
            color = AppleTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.1).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
