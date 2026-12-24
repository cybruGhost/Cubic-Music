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

package com.darkxvenom.itune.ui.home


import androidx.compose.ui.res.stringResource
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.layerBackdrop
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.rememberLayerBackdrop
import com.darkxvenom.itune.ui.artist.components.isGlassSupported

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.backend.MusicArtist
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicPlaylistRef
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.NewReleaseAlbum
import com.darkxvenom.itune.data.auth.GoogleAuthStore
import com.darkxvenom.itune.data.auth.WebSessionMode
import com.darkxvenom.itune.data.auth.YouTubeLibrarySyncManager
import com.darkxvenom.itune.ui.auth.GoogleLoginScreen
import com.darkxvenom.itune.ui.settings.ContinueWithGoogleRedCard
import com.darkxvenom.itune.data.library.ContentLocaleCatalog
import com.darkxvenom.itune.data.library.HomeFeedRepository
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.ListeningProfileStore
import com.darkxvenom.itune.data.library.PlaybackPlaylistOrigin
import com.darkxvenom.itune.data.model.HomeFeedItem
import com.darkxvenom.itune.data.spotify.SpotifyHomeRepository
import com.darkxvenom.itune.data.wrap.WrapReleaseSchedule
import com.darkxvenom.itune.data.wrap.WrapRepository
import com.darkxvenom.itune.ui.wrap.WrapCompassOrbOverlay
import com.darkxvenom.itune.ui.wrap.WrapDiscoveryCard
import com.darkxvenom.itune.ui.wrap.WrapExperienceDialog
import com.darkxvenom.itune.data.model.HomeFeedShelf
import com.darkxvenom.itune.data.model.HomeHeroCard
import com.darkxvenom.itune.data.model.HomeItemKind
import com.darkxvenom.itune.ui.components.ArtistCircleShelf
import com.darkxvenom.itune.ui.components.DynamicHeroCarousel
import com.darkxvenom.itune.ui.components.HeroRollSelectPopup
import com.darkxvenom.itune.ui.components.HomeShelfSkeleton
import com.darkxvenom.itune.ui.components.LiveFeaturedHeroCarousel
import com.darkxvenom.itune.ui.components.SmoothHomeAppear
import com.darkxvenom.itune.ui.components.SquareCardShelf
import com.darkxvenom.itune.ui.components.WideCardShelf
import com.darkxvenom.itune.ui.components.rememberDynamicHeroHeight
import com.darkxvenom.itune.data.library.NewReleasesRepository
import com.darkxvenom.itune.data.library.PersonalizedHomeRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.model.BrowseCategoryItem
import com.darkxvenom.itune.data.model.BrowseType
import com.darkxvenom.itune.data.model.PendingArtistNav
import com.darkxvenom.itune.data.model.Playlist
import com.darkxvenom.itune.data.model.Track
import com.darkxvenom.itune.data.repository.MusicRepository
import com.darkxvenom.itune.ui.artist.ArtistScreenOverlayContent
import com.darkxvenom.itune.ui.artist.ArtistScreenOverlayPopups
import com.darkxvenom.itune.ui.artist.rememberArtistHostController
import com.darkxvenom.itune.ui.browse.AppleMoodCategoryScreen
import com.darkxvenom.itune.ui.browse.BrowseScreen
import com.darkxvenom.itune.backend.MusicBackend
import com.darkxvenom.itune.ui.components.AvatarSelectionDialog
import com.darkxvenom.itune.ui.search.AppleSearchMorePopup
import com.darkxvenom.itune.ui.search.SearchMoreRequest
import com.darkxvenom.itune.ui.search.SearchMoreTarget
import com.darkxvenom.itune.ui.components.CuratedPlaylistsSection
import com.darkxvenom.itune.ui.components.FeaturedHeroCarousel
import com.darkxvenom.itune.ui.components.FloatingMiniPlayer
import com.darkxvenom.itune.ui.components.FloatingNavBar
import com.darkxvenom.itune.ui.components.LatestSongsSection
import com.darkxvenom.itune.ui.components.HomeArtistShelf
import com.darkxvenom.itune.ui.components.HomeCollectionShelf
import com.darkxvenom.itune.ui.components.HomeNewReleaseShelf
import com.darkxvenom.itune.ui.components.HomeTrackShelf
import com.darkxvenom.itune.ui.components.NavTab
import com.darkxvenom.itune.ui.components.RadioStationsSection
import com.darkxvenom.itune.ui.components.TopHeaderBar
import com.darkxvenom.itune.ui.components.AppBackdropRecede
import com.darkxvenom.itune.ui.components.TopSpringLoadingBar
import com.darkxvenom.itune.ui.components.rememberSpringOverscrollState
import com.darkxvenom.itune.ui.components.springOverscroll
import com.darkxvenom.itune.ui.library.LibraryScreen
import com.darkxvenom.itune.ui.library.LibraryScreenOverlayContent
import com.darkxvenom.itune.ui.library.LibraryScreenOverlayPopups
import com.darkxvenom.itune.ui.library.rememberLibraryHostController
import com.darkxvenom.itune.ui.player.ITuneMusicPlayer
import com.darkxvenom.itune.ui.player.flagship.FlagshipMiniPlayerBar
import com.darkxvenom.itune.ui.player.flagship.FlagshipMiniHeight
import com.darkxvenom.itune.ui.player.flagship.FlagshipMiniHorizontalMargin
import com.darkxvenom.itune.ui.recognition.IRecognitionScreen
import com.darkxvenom.itune.ui.player.SheetMorph
import com.darkxvenom.itune.ui.player.miniPlayerGestures
import com.darkxvenom.itune.ui.player.rememberSheetMorph
import com.darkxvenom.itune.ui.player.sheetMorphDrag
import com.darkxvenom.itune.radio.OnlineRadioController
import com.darkxvenom.itune.radio.buildHomeLiveRadioStations
import com.darkxvenom.itune.ui.ishare.IShareScreen
import com.darkxvenom.itune.ui.player.AppleRadioPlayerOverlay
import com.darkxvenom.itune.ui.player.FloatingRadioMiniPlayer
import com.darkxvenom.itune.ui.radio.OnlineRadioScreen
import com.darkxvenom.itune.ui.search.SearchScreen
import com.darkxvenom.itune.ui.settings.AppleSettingsScreen
import com.darkxvenom.itune.ui.settings.SourcesScreen
import com.darkxvenom.itune.ui.settings.DeveloperNewsScreen
import com.darkxvenom.itune.ui.settings.DynamicIslandScreen
import com.darkxvenom.itune.data.news.DeveloperNewsManager
import com.darkxvenom.itune.ui.components.DeveloperNewsPopupDialog
import com.darkxvenom.itune.data.updates.AppUpdateManager
import com.darkxvenom.itune.ui.components.AppUpdatePopupDialog
import com.darkxvenom.itune.ui.theme.AppleOledBlack
import com.darkxvenom.itune.data.account.MultiAccountManager
import com.darkxvenom.itune.data.account.UserAccount
import com.darkxvenom.itune.ui.account.AccountSwitchTransitionOverlay
import com.darkxvenom.itune.ui.account.HangingProfileIconsPopup
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.mutableFloatStateOf
import com.darkxvenom.itune.data.library.HomeDiscoveryRepository
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp =
    (start.value + (stop.value - start.value) * fraction.coerceIn(0f, 1f)).coerceAtLeast(0f).dp

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return start + (stop - start) * f
}

enum class AppScreen {
    HOME,
    SEARCH,
    LIBRARY,
    BROWSE,
    RADIO,
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    showTopBarBrand: Boolean = true,
    deferStartupPrompts: Boolean = false,
    onTopBarBrandBoundsChanged: ((iconBounds: Rect, titleBounds: Rect) -> Unit)? = null,
    onAddNewAccount: () -> Unit = {},
) {
    val context = LocalContext.current
    val uiLocaleTag = LocalConfiguration.current.locales.toLanguageTags()
    val availableUpdate by AppUpdateManager.availableUpdate.collectAsStateWithLifecycle()
    var dismissedUpdateTag by remember { mutableStateOf<String?>(null) }
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val localeSignature = remember(settingsState.contentLanguage, settingsState.contentCountry) {
        SettingsStore.localeSignature()
    }
    val featuredPlaylists by NewReleasesRepository.featuredPlaylists.collectAsStateWithLifecycle()
    val newReleaseAlbums by NewReleasesRepository.releases.collectAsStateWithLifecycle()
    val personalizedQuickPicks by PersonalizedHomeRepository.quickPickTracks.collectAsStateWithLifecycle()
    val personalizedPlaylists by PersonalizedHomeRepository.recommendedPlaylists.collectAsStateWithLifecycle()
    val ytAccountState by GoogleAuthStore.state.collectAsStateWithLifecycle()
    val remoteShelves by HomeFeedRepository.remoteShelves.collectAsStateWithLifecycle()
    val personalShelves by HomeFeedRepository.personalShelves.collectAsStateWithLifecycle()
    val feedLoading by HomeFeedRepository.isLoading.collectAsStateWithLifecycle()
    val feedFailed by HomeFeedRepository.failed.collectAsStateWithLifecycle()
    val newReleases by NewReleasesRepository.releases.collectAsStateWithLifecycle()
    val recentSongs by LibraryStore.recentSongs.collectAsStateWithLifecycle()
    val profileSongs by ListeningProfileStore.songs.collectAsStateWithLifecycle()

    LaunchedEffect(localeSignature, ytAccountState.isSignedIn, ytAccountState.activeSessionKey) {
        HomeDiscoveryRepository.ensureLoaded()
        NewReleasesRepository.ensureLoaded()
        HomeFeedRepository.ensureLoaded()
        if (ytAccountState.isSignedIn) {
            PersonalizedHomeRepository.refreshIfSignedIn()
        }
    }
    // Rebuild listening-based shelves (recently played / top artists / because you listened) as taste changes
    val tasteKey = remember(recentSongs, profileSongs) {
        "${recentSongs.firstOrNull()?.id}|${profileSongs.take(2).joinToString { it.id }}"
    }
    LaunchedEffect(tasteKey, uiLocaleTag) {
        HomeFeedRepository.refreshPersonal(context)
    }

    val spotifyLinked = settingsState.spotifySpdcToken.isNotBlank()
    val spotifyShelves by SpotifyHomeRepository.shelves.collectAsStateWithLifecycle()
    LaunchedEffect(spotifyLinked, uiLocaleTag) {
        if (spotifyLinked) SpotifyHomeRepository.refresh(context) else SpotifyHomeRepository.clear()
    }
    val hideExplicit = settingsState.hideExplicitContent
    val allHomePlaylistRefs = remember(personalizedPlaylists, featuredPlaylists, ytAccountState.isSignedIn) {
        if (ytAccountState.isSignedIn && personalizedPlaylists.isNotEmpty()) {
            (personalizedPlaylists + featuredPlaylists).distinctBy { it.id }
        } else {
            featuredPlaylists
        }
    }
    val visibleRemote = remember(remoteShelves, hideExplicit) { remoteShelves.withoutExplicit(hideExplicit) }
    val visiblePersonal = remember(personalShelves, hideExplicit) { personalShelves.withoutExplicit(hideExplicit) }
    val rollPool = remember(
        personalizedQuickPicks,
        recentSongs,
        profileSongs,
        visibleRemote,
        visiblePersonal,
        hideExplicit,
    ) {
        fun MusicTrack.toRollItem(): HomeFeedItem = HomeFeedItem(
            kind = if (isVideo) HomeItemKind.VIDEO else HomeItemKind.SONG,
            title = title,
            subtitle = artists,
            thumbnailUrl = thumbnailUrl,
            videoId = id,
            artistName = artists,
            artistId = artistId,
            albumName = album,
            albumId = albumId,
            isExplicit = isExplicit,
        )
        val shelfItems = (visiblePersonal + visibleRemote).flatMap { it.items }
        val playable = buildList {
            addAll(personalizedQuickPicks.map { it.toRollItem() })
            addAll(recentSongs.map { it.toMusicTrack().toRollItem() })
            addAll(profileSongs.map { stat ->
                HomeFeedItem(
                    kind = HomeItemKind.SONG,
                    title = stat.title,
                    subtitle = stat.artists,
                    thumbnailUrl = stat.thumbnailUrl,
                    videoId = stat.id,
                    artistName = stat.artists,
                    artistId = stat.artistId,
                )
            })
            addAll(shelfItems.filter { it.isPlayableTrack })
        }
            .filter { !it.thumbnailUrl.isNullOrBlank() && (!hideExplicit || !it.isExplicit) }
            .distinctBy { it.videoId ?: it.stableKey }

        if (playable.size >= 6) {
            playable
        } else {
            (playable + shelfItems.filter { !it.thumbnailUrl.isNullOrBlank() })
                .distinctBy { it.videoId ?: it.stableKey }
        }
    }
    val rollPreviewCovers = remember(rollPool) {
        rollPool.mapNotNull { it.thumbnailUrl }.distinct().take(6)
    }
    val heroCards = remember(visibleRemote, visiblePersonal, newReleases, ytAccountState.isSignedIn, uiLocaleTag) {
        val live = HomeFeedRepository.buildHeroCards(context, visibleRemote, visiblePersonal, newReleases, ytAccountState.isSignedIn)
        if (live.isNotEmpty()) live else {
            MusicRepository.featuredCards.map { fc ->
                HomeHeroCard(
                    id = fc.id,
                    category = fc.category,
                    title = fc.title,
                    subtitle = fc.subtitle,
                    caption = fc.caption,
                    imageUrl = fc.imageUrl,
                    heroType = fc.heroType,
                    accentColor = fc.accentColor,
                    gradientColors = fc.gradientColors,
                    item = HomeFeedItem(
                        kind = HomeItemKind.PLAYLIST,
                        title = fc.title,
                        subtitle = fc.subtitle,
                        thumbnailUrl = fc.imageUrl,
                        browseId = fc.id
                    )
                )
            }
        }
    }
    val homeShelves = remember(
        visibleRemote, visiblePersonal, newReleases, allHomePlaylistRefs, ytAccountState.isSignedIn, hideExplicit,
    ) {
        orderHomeShelves(
            remote = visibleRemote,
            personal = visiblePersonal,
            releases = newReleases.filter { !hideExplicit || !it.isExplicit },
            playlists = allHomePlaylistRefs.filter { !hideExplicit || !it.isExplicit },
            signedIn = ytAccountState.isSignedIn,
        )
    }
    val visibleSpotify = remember(spotifyShelves, hideExplicit) {
        spotifyShelves.withoutExplicit(hideExplicit)
    }
    val listState = rememberLazyListState()
    val overscrollState = rememberSpringOverscrollState()
    val coroutineScope = rememberCoroutineScope()

    // One handler for every tappable feed tile (hero cards, shelves, artists, albums, podcasts…)
    val onFeedItemClick: (HomeFeedItem, List<HomeFeedItem>) -> Unit = { item, queue ->
        fun openPage(type: BrowseType) {
            MusicPlayerState.pendingArtistNav = PendingArtistNav(
                browseId = item.browseId,
                name = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                initialType = type,
            )
        }
        when (item.kind) {
            HomeItemKind.SONG, HomeItemKind.VIDEO, HomeItemKind.EPISODE -> {
                val track = item.toMusicTrack()
                if (track != null) {
                    val q = queue.filter { it.isPlayableTrack }.mapNotNull { it.toMusicTrack() }
                    MusicPlayerState.play(track, q.ifEmpty { listOf(track) })
                }
            }
            HomeItemKind.ALBUM -> openPage(BrowseType.ALBUM)
            HomeItemKind.ARTIST -> openPage(BrowseType.ARTIST)
            HomeItemKind.PODCAST -> openPage(BrowseType.OTHER)
            HomeItemKind.PLAYLIST -> {
                if (!item.browseId.isNullOrBlank()) {
                    openPage(BrowseType.PLAYLIST)
                } else if (!item.watchPlaylistId.isNullOrBlank()) {
                    coroutineScope.launch {
                        val tracks = HomeFeedRepository.loadWatchPlaylist(item.watchPlaylistId, item.videoId)
                        if (tracks.isNotEmpty()) {
                            val watchId = "watch:${item.watchPlaylistId}"
                            MusicPlayerState.setPlaylistOrigin(
                                PlaybackPlaylistOrigin(
                                    id = watchId,
                                    name = item.title,
                                    subtitle = item.subtitle,
                                    thumbnailUrl = item.thumbnailUrl,
                                    trackIds = tracks.mapTo(HashSet()) { it.id },
                                    trackTitles = tracks.mapNotNull { it.title.takeIf(String::isNotBlank)?.lowercase() }.toSet(),
                                ),
                            )
                            MusicPlayerState.play(tracks.first(), tracks)
                        } else {
                            Toast.makeText(context, context.getString(R.string.toast_couldn_t_load, item.title), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    val onSpotifyItemClick: (HomeFeedItem, List<HomeFeedItem>) -> Unit = { item, queue ->
        if (SpotifyHomeRepository.isSpotifyItem(item)) {
            val bid = item.browseId.orEmpty()
            val nativeType = when {
                bid.startsWith("spotify:artist:") -> BrowseType.ARTIST
                bid.startsWith("spotify:album:") -> BrowseType.ALBUM
                bid.startsWith("spotify:playlist:") || bid.startsWith("spotify:show:") -> BrowseType.PLAYLIST
                else -> null
            }
            if (nativeType != null) {
                // Same artist / album / playlist screens as YouTube, filled with Spotify data
                MusicPlayerState.pendingArtistNav = PendingArtistNav(
                    browseId = bid, name = item.title, subtitle = item.subtitle,
                    thumbnailUrl = item.thumbnailUrl, initialType = nativeType,
                )
            } else {
                Toast.makeText(context, context.getString(R.string.toast_opening, item.title), Toast.LENGTH_SHORT).show()
                coroutineScope.launch {
                    when (val action = SpotifyHomeRepository.resolve(item)) {
                        is SpotifyHomeRepository.Action.Play -> {
                            SpotifyHomeRepository.markOrigin(action.tracks.map { it.id })
                            MusicPlayerState.play(action.tracks.first(), action.tracks)
                        }
                        else -> Toast.makeText(context, context.getString(R.string.toast_couldn_t_open, item.title), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            // Songs on Spotify shelves: log to Spotify history, not YouTube
            SpotifyHomeRepository.markOrigin(queue.mapNotNull { it.videoId })
            onFeedItemClick(item, queue)
        }
    }

    // Play button on the big Spotify cards: start the playlist right away (Preview / card tap opens it).
    val onSpotifyHeroPlay: (HomeFeedItem) -> Unit = { item ->
        Toast.makeText(context, context.getString(R.string.toast_playing, item.title), Toast.LENGTH_SHORT).show()
        coroutineScope.launch {
            when (val action = SpotifyHomeRepository.resolve(item)) {
                is SpotifyHomeRepository.Action.Play -> {
                    SpotifyHomeRepository.markOrigin(action.tracks.map { it.id })
                    MusicPlayerState.play(action.tracks.first(), action.tracks)
                }
                else -> Toast.makeText(context, context.getString(R.string.toast_couldn_t_play, item.title), Toast.LENGTH_SHORT).show()
            }
        }
    }

    var homeMoreRequest by remember { mutableStateOf<SearchMoreRequest?>(null) }

    val onFeedItemMenuClick: (HomeFeedItem, Offset) -> Unit = { item, offset ->
        val target: SearchMoreTarget? = if (SpotifyHomeRepository.isSpotifyItem(item)) null else when (item.kind) {
            HomeItemKind.SONG, HomeItemKind.VIDEO, HomeItemKind.EPISODE -> {
                item.toMusicTrack()?.let { SearchMoreTarget.Song(it) }
            }
            HomeItemKind.ARTIST -> {
                SearchMoreTarget.Artist(
                    MusicArtist(
                        id = item.browseId.orEmpty(),
                        name = item.title,
                        thumbnailUrl = item.thumbnailUrl,
                        subscribers = item.subtitle.ifBlank { "Artist" },
                    ),
                )
            }
            HomeItemKind.ALBUM -> {
                SearchMoreTarget.Collection(
                    MusicPlaylistRef(
                        id = item.browseId.orEmpty(),
                        title = item.title,
                        author = item.subtitle.ifBlank { "Album" },
                        thumbnailUrl = item.thumbnailUrl,
                        isAlbum = true,
                    ),
                )
            }
            HomeItemKind.PLAYLIST, HomeItemKind.PODCAST -> {
                val plId = item.browseId ?: item.watchPlaylistId.orEmpty()
                SearchMoreTarget.Collection(
                    MusicPlaylistRef(
                        id = plId,
                        title = item.title,
                        author = item.subtitle.ifBlank { "Playlist" },
                        thumbnailUrl = item.thumbnailUrl,
                        isAlbum = false,
                        watchPlaylistId = item.watchPlaylistId ?: plId.removePrefix("VL"),
                    ),
                )
            }
        }
        if (target != null) {
            homeMoreRequest = SearchMoreRequest(target, offset)
        }
    }

    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }
    var selectedTab by remember { mutableStateOf(NavTab.HOME) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val audioLabRequest by com.darkxvenom.itune.ui.settings.AudioLabLauncher.request.collectAsStateWithLifecycle()
    LaunchedEffect(audioLabRequest) {
        if (audioLabRequest != null) showSettings = true
    }
    var showSources by remember { mutableStateOf(false) }
    var showIShare by remember { mutableStateOf(false) }
    var showDynamicIsland by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var showHomeGoogleLogin by remember { mutableStateOf(false) }
    var showRollPopup by remember { mutableStateOf(false) }
    var autoRollOnPopupOpen by remember { mutableStateOf(false) }
    var showIRecognition by remember { mutableStateOf(false) }
    var showDeveloperNewsScreen by remember { mutableStateOf(false) }
    var showWrapExperience by remember { mutableStateOf(false) }
    var wrapRevealOrigin by remember { mutableStateOf<Offset?>(null) }
    val wrapData by WrapRepository.wrapData.collectAsStateWithLifecycle()
    val wrapOrbRevealed by WrapRepository.orbRevealed.collectAsStateWithLifecycle()

    val view = LocalView.current
    val accountsList by MultiAccountManager.accounts.collectAsStateWithLifecycle()
    var showHangingAccountSwitcher by remember { mutableStateOf(false) }
    var switchingTargetAccount by remember { mutableStateOf<UserAccount?>(null) }
    var switchingSourceBounds by remember { mutableStateOf<Rect?>(null) }
    val handleProfileLongClick: () -> Unit = remember(view) {
        {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showHangingAccountSwitcher = true
        }
    }

    LaunchedEffect(Unit) {
        DeveloperNewsManager.onOpenNewsRequested = {
            showDeveloperNewsScreen = true
        }
    }

    LaunchedEffect(Unit) {
        com.darkxvenom.itune.recognition.MusicRecognitionController.openRecognitionRequested.collect { requested ->
            if (requested) {
                showIRecognition = true
                com.darkxvenom.itune.recognition.MusicRecognitionController.consumeOpenRequest()
            }
        }
    }

    // Retain visited screens in memory so navigation is 100% instantaneous with zero GC or layout stutter
    var hasVisitedBrowse by remember { mutableStateOf(false) }
    var hasVisitedLibrary by remember { mutableStateOf(false) }
    var hasVisitedSearch by remember { mutableStateOf(false) }
    var hasVisitedRadio by remember { mutableStateOf(false) }
    val onlineRadioState by OnlineRadioController.state.collectAsStateWithLifecycle()
    val artistHostController = rememberArtistHostController()
    val libraryHostController = rememberLibraryHostController()
    var activeMoodCategory by remember { mutableStateOf<BrowseCategoryItem?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled silently on startup; Download popup re-checks before notifying */ }

    LaunchedEffect(Unit) {
        com.darkxvenom.itune.data.sources.PlaybackSources.ensureInit(context)
        OnlineRadioController.ensureInit(context)
        OnlineRadioController.ensureCatalogLoaded()
        WrapRepository.ensureInit(context)
    }

    LaunchedEffect(deferStartupPrompts, wrapData) {
        if (!deferStartupPrompts) {
            DeveloperNewsManager.checkOnAppOpen()
            com.darkxvenom.itune.data.festival.FestivalManager.refresh()
            if (wrapOrbRevealed && WrapRepository.shouldAutoOpenOnLaunch(context)) {
                WrapRepository.markAutoShown(context)
                wrapRevealOrigin = null
                showWrapExperience = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(currentScreen) {
        when (currentScreen) {
            AppScreen.BROWSE -> hasVisitedBrowse = true
            AppScreen.LIBRARY -> hasVisitedLibrary = true
            AppScreen.SEARCH -> hasVisitedSearch = true
            AppScreen.RADIO -> hasVisitedRadio = true
            AppScreen.HOME -> Unit
        }
    }

    LaunchedEffect(MusicPlayerState.pendingArtistSearch) {
        if (!MusicPlayerState.pendingArtistSearch.isNullOrBlank()) {
            currentScreen = AppScreen.SEARCH
        }
    }

    LaunchedEffect(MusicPlayerState.pendingArtistNav) {
        val nav = MusicPlayerState.pendingArtistNav ?: return@LaunchedEffect
        MusicPlayerState.pendingArtistNav = null
        artistHostController.openFromNav(nav)
    }

    // ONLY trigger loading when pulling down from the very top of the list (item 0)
    LaunchedEffect(overscrollState.offset.value) {
        if (listState.firstVisibleItemIndex == 0 && overscrollState.offset.value > 25f && !isRefreshing) {
            isRefreshing = true
            HomeDiscoveryRepository.refresh()
            NewReleasesRepository.refresh()
            HomeFeedRepository.refresh()
            if (ytAccountState.isSignedIn) {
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

    // Only show top status bar shade when user scrolls down from top
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 4
        }
    }

    val topShadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "TopShadeAlpha"
    )

    var rootBoxCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var miniPlayerSlotTopPx by remember { mutableFloatStateOf(0f) }
    var miniPlayerSlotLeftPx by remember { mutableFloatStateOf(0f) }
    var miniPlayerSlotWidthPx by remember { mutableFloatStateOf(0f) }
    var miniPlayerSlotHeightPx by remember { mutableFloatStateOf(0f) }
    var radioMiniPlayerSlotTopPx by remember { mutableFloatStateOf(0f) }

    val showRadioMiniPlayer = onlineRadioState.hasActiveSession && (
        onlineRadioState.isPlaying ||
            onlineRadioState.isBuffering ||
            (!MusicPlayerState.isPlaying && (currentScreen == AppScreen.RADIO || MusicPlayerState.currentTrack == null))
        )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { rootBoxCoords = it }
    ) {
        val hasMiniPlayer = showRadioMiniPlayer || MusicPlayerState.currentTrack != null
        val density = LocalDensity.current
        val screenWidthDp = maxWidth
        val screenHeightDp = maxHeight
        val screenWidthPx = with(density) { screenWidthDp.toPx() }
        val screenHeightPx = with(density) { screenHeightDp.toPx() }

        val sheetMorph = rememberSheetMorph(gentleSpring = true) { expanded ->
            MusicPlayerState.expanded = expanded
        }
        val radioSheetMorph = rememberSheetMorph(gentleSpring = true) { expanded ->
            OnlineRadioController.setPlayerExpanded(expanded)
        }

        SideEffect {
            sheetMorph.travel = screenHeightPx
            radioSheetMorph.travel = screenHeightPx
        }

        // Sync MusicPlayerState.expanded with sheetMorph
        LaunchedEffect(MusicPlayerState.expanded) {
            sheetMorph.animateTo(MusicPlayerState.expanded)
        }
        LaunchedEffect(onlineRadioState.playerExpanded) {
            radioSheetMorph.animateTo(onlineRadioState.playerExpanded)
        }
        LaunchedEffect(onlineRadioState.hasActiveSession) {
            if (!onlineRadioState.hasActiveSession) {
                radioSheetMorph.progress.snapTo(0f)
            }
        }
        // Liquid glass nav + mini player: active tab screens are recorded into navBackdrop for old glass refraction;
        // when turned off (or blur effects disabled), the old solid dark nav bar, mini player & bottom scrim render.
        val liquidNav = !settingsState.disableBlurEffects && settingsState.liquidGlassNav && isGlassSupported()
        val navBackdrop = rememberLayerBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(with(AppBackdropRecede) { Modifier.backdropRecedeLayer() })
                .then(if (liquidNav) Modifier.layerBackdrop(navBackdrop) else Modifier),
        ) {
        val isDynamicTop = settingsState.topCardType == SettingsStore.TOP_CARD_TYPE_DYNAMIC
        val dynamicHeroHeightPx = with(density) { rememberDynamicHeroHeight().toPx() }.coerceAtLeast(1f)
        val dynamicScrollProgress by remember(isDynamicTop, dynamicHeroHeightPx) {
            derivedStateOf {
                if (!isDynamicTop) 0f
                else if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset.toFloat() / dynamicHeroHeightPx).coerceIn(0f, 1f)
            }
        }
        val homeSurfaceBg = MaterialTheme.colorScheme.background

        // SCREEN 1: HOME SCREEN (Retained in GPU layer, 0ms switch time)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (currentScreen == AppScreen.HOME) 1f else 0f
                    translationY = if (currentScreen == AppScreen.HOME) 0f else 99999f
                }
        ) {
            // Main Scrollable Body with Unlocked Deep Spring Physics
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .springOverscroll(overscrollState)
            ) {
                if (!isDynamicTop) {
                    // Top Bar with ic_itune_waves and Apple Memoji Avatar
                    item(key = "top_header") {
                        TopHeaderBar(
                            displayName = settingsState.displayName,
                            showBrandLogoAndTitle = showTopBarBrand,
                            onBrandBoundsChanged = onTopBarBrandBoundsChanged,
                            onProfileClick = {
                                showSettings = true
                            },
                            onProfileLongClick = handleProfileLongClick,
                        )
                    }

                    // Red Continue with Google card shown at top below TopHeaderBar when signed out; hides smoothly once logged in
                    item(key = "home_google_connect_card") {
                        AnimatedVisibility(
                            visible = !ytAccountState.isSignedIn,
                            enter = fadeIn(tween(260)) + expandVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                            exit = fadeOut(tween(180)) + shrinkVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) {
                            ContinueWithGoogleRedCard(
                                title = stringResource(R.string.ui_continue_with_google),
                                subtitlePhrases = listOf(
                                    stringResource(R.string.home_google_sync_phrase_1),
                                    stringResource(R.string.home_google_sync_phrase_2),
                                    stringResource(R.string.home_google_sync_phrase_3),
                                ),
                                onClick = { showHomeGoogleLogin = true },
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                        }
                    }

                    // Your 2026 iTune Wrap Showcase Card (appears smoothly after the 3D Wrap orb is tapped)
                    item(key = "home_2026_wrap_banner") {
                        val activeWrap = wrapData?.takeIf { !it.isEmpty && WrapReleaseSchedule.isWrapAvailable() }
                        AnimatedVisibility(
                            visible = activeWrap != null && wrapOrbRevealed,
                            enter = fadeIn(tween(280)) + expandVertically(
                                spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                            ) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                            ),
                            exit = fadeOut(tween(180)) + shrinkVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) {
                            if (activeWrap != null) {
                                WrapDiscoveryCard(
                                    data = activeWrap,
                                    displayName = settingsState.displayName,
                                    onClick = {
                                        WrapRepository.refreshWrap(context)
                                        wrapRevealOrigin = null
                                        showWrapExperience = true
                                    },
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                // Top cards — full-bleed Dynamic blurred embed OR Apple / Portrait / Landscape shelf carousel
                item(key = "featured_hero") {
                    if (isDynamicTop) {
                        DynamicHeroCarousel(
                            cards = heroCards,
                            rollPool = rollPool,
                            isLoading = feedLoading || heroCards.isEmpty() && !feedFailed,
                            settings = settingsState,
                            backgroundColor = homeSurfaceBg,
                            heroScrollProgressProvider = { dynamicScrollProgress },
                            onCardClick = { card -> onFeedItemClick(card.item, card.queue) },
                            onCardMenuClick = { card, offset -> onFeedItemMenuClick(card.item, offset) },
                            onPlayRollItem = { item, queue -> onFeedItemClick(item, queue) },
                            onOpenRollPopup = {
                                autoRollOnPopupOpen = false
                                showRollPopup = true
                            },
                        )
                    } else {
                        val isPortrait = settingsState.topCardType == SettingsStore.TOP_CARD_TYPE_PORTRAIT
                        val isApple = settingsState.topCardType == SettingsStore.TOP_CARD_TYPE_APPLE
                        LiveFeaturedHeroCarousel(
                            cards = heroCards,
                            rollPreviewCovers = rollPreviewCovers,
                            isLoading = feedLoading || heroCards.isEmpty() && !feedFailed,
                            isPortrait = isPortrait,
                            isApple = isApple,
                            sectionTitle = stringResource(R.string.home_top_picks_for_you),
                            modifier = Modifier.padding(top = 4.dp),
                            onCardClick = { card -> onFeedItemClick(card.item, card.queue) },
                            onCardMenuClick = { card, offset -> onFeedItemMenuClick(card.item, offset) },
                            onOpenRollPopup = { autoRoll ->
                                autoRollOnPopupOpen = autoRoll
                                showRollPopup = true
                            },
                        )
                    }
                }

                // Preserve Google login & 2026 Wrap cards cleanly below the embedded Dynamic hero when Dynamic is active
                if (isDynamicTop) {
                    item(key = "home_google_connect_card") {
                        AnimatedVisibility(
                            visible = !ytAccountState.isSignedIn,
                            enter = fadeIn(tween(260)) + expandVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                            exit = fadeOut(tween(180)) + shrinkVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) {
                            ContinueWithGoogleRedCard(
                                title = stringResource(R.string.ui_continue_with_google),
                                subtitlePhrases = listOf(
                                    stringResource(R.string.home_google_sync_phrase_1),
                                    stringResource(R.string.home_google_sync_phrase_2),
                                    stringResource(R.string.home_google_sync_phrase_3),
                                ),
                                onClick = { showHomeGoogleLogin = true },
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                        }
                    }

                    item(key = "home_2026_wrap_banner") {
                        val activeWrap = wrapData?.takeIf { !it.isEmpty && WrapReleaseSchedule.isWrapAvailable() }
                        AnimatedVisibility(
                            visible = activeWrap != null && wrapOrbRevealed,
                            enter = fadeIn(tween(280)) + expandVertically(
                                spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                            ) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                            ),
                            exit = fadeOut(tween(180)) + shrinkVertically(
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) {
                            if (activeWrap != null) {
                                WrapDiscoveryCard(
                                    data = activeWrap,
                                    displayName = settingsState.displayName,
                                    onClick = {
                                        WrapRepository.refreshWrap(context)
                                        wrapRevealOrigin = null
                                        showWrapExperience = true
                                    },
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "spacer_hero") {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Dynamic Apple Music style shelves built from YouTube Music + your listening
                if (homeShelves.isEmpty()) {
                    if (feedLoading || !feedFailed) {
                        items(2, key = { "skeleton_$it" }) {
                            Column(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(260),
                                    placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = tween(180),
                                ),
                            ) {
                                HomeShelfSkeleton()
                                Spacer(modifier = Modifier.height(28.dp))
                            }
                        }
                    } else {
                        item(key = "feed_error") {
                            SmoothHomeAppear(key = "feed_error") {
                                Text(
                                    text = stringResource(R.string.ui_couldn_t_load_music_right_now_pull_down_to_try_again),
                                    color = com.darkxvenom.itune.ui.theme.AppleTextSecondary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            }
                        }
                    }
                }
                itemsIndexed(homeShelves, key = { _, it -> it.key }) { index, shelf ->
                    SmoothHomeAppear(
                        key = shelf.key,
                        index = index,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(280),
                            placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = tween(180),
                        ),
                    ) {
                        Column {
                            HomeFeedShelfRow(
                                shelf = shelf,
                                onItemClick = onFeedItemClick,
                                onItemMenuClick = onFeedItemMenuClick,
                            )
                            Spacer(modifier = Modifier.height(28.dp))
                        }
                    }
                }

                // Spotify shelves (only after Spotify login); YouTube shelves above stay untouched
                if (spotifyLinked) {
                    itemsIndexed(visibleSpotify, key = { _, it -> it.key }) { index, shelf ->
                        SmoothHomeAppear(
                            key = shelf.key,
                            index = index,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(280),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                fadeOutSpec = tween(180),
                            ),
                        ) {
                            Column {
                                if (shelf.key.startsWith("sp_hero_")) {
                                    SpotifyHeroShelf(shelf = shelf, onItemClick = onSpotifyItemClick, onItemPlay = onSpotifyHeroPlay)
                                } else {
                                    HomeFeedShelfRow(
                                        shelf = shelf,
                                        onItemClick = onSpotifyItemClick,
                                        onItemMenuClick = onFeedItemMenuClick,
                                    )
                                }
                                Spacer(modifier = Modifier.height(28.dp))
                            }
                        }
                    }
                }

                // Live Radio Stations (Top 10: Favorites prioritized first, then unliked online stations)
                item(key = "live_radio") {
                    val homeRadioStations = remember(
                        onlineRadioState.favoriteStations,
                        onlineRadioState.stations,
                    ) {
                        buildHomeLiveRadioStations(
                            favorites = onlineRadioState.favoriteStations,
                            catalog = onlineRadioState.stations,
                            limit = 10,
                        )
                    }
                    RadioStationsSection(
                        stations = homeRadioStations,
                        favoriteIds = onlineRadioState.favoriteIds,
                        currentStationUuid = onlineRadioState.currentStation?.uuid,
                        liveMetadataTitle = onlineRadioState.liveMetadataTitle,
                        isLoading = onlineRadioState.loadingCountries || onlineRadioState.loadingStations,
                        onHeaderClick = {
                            selectedTab = NavTab.RADIO
                            currentScreen = AppScreen.RADIO
                        },
                        onStationClick = { station ->
                            OnlineRadioController.playStation(
                                station = station,
                                queue = homeRadioStations,
                                expandPlayer = true,
                            )
                        },
                    )
                }

                // Generous bottom spacing so bottom content scrolls above floating nav, mini player & 3-button system bar
                item(key = "bottom_spacer") {
                    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    Spacer(modifier = Modifier.height((if (hasMiniPlayer) 154.dp else 96.dp) + navBottomDp))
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
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // In Dynamic style, float TopHeaderBar crisply over the blurred embedded top hero
            if (isDynamicTop) {
                TopHeaderBar(
                    displayName = settingsState.displayName,
                    showBrandLogoAndTitle = showTopBarBrand,
                    onBrandBoundsChanged = onTopBarBrandBoundsChanged,
                    onProfileClick = {
                        showSettings = true
                    },
                    onProfileLongClick = handleProfileLongClick,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            // Sleek Left-to-Right Animated Loading Line: ONLY visible when at the top
            TopSpringLoadingBar(
                isVisible = isRefreshing && listState.firstVisibleItemIndex == 0,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // SCREEN 2: BROWSE SCREEN (Retained)
        if (hasVisitedBrowse || currentScreen == AppScreen.BROWSE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (currentScreen == AppScreen.BROWSE) 1f else 0f
                        translationY = if (currentScreen == AppScreen.BROWSE) 0f else 99999f
                    }
            ) {
                BrowseScreen(
                    onCategoryClick = { item ->
                        activeMoodCategory = item
                    },
                    onProfileClick = {
                        showSettings = true
                    },
                    onProfileLongClick = handleProfileLongClick,
                    onOpenContentSettings = {
                        showSettings = true
                    },
                )
                activeMoodCategory?.let { category ->
                    BackHandler(
                        enabled = currentScreen == AppScreen.BROWSE &&
                            !artistHostController.isOpen &&
                            !MusicPlayerState.expanded,
                    ) {
                        activeMoodCategory = null
                    }
                    AppleMoodCategoryScreen(
                        category = category,
                        hasMiniPlayer = hasMiniPlayer,
                        onBack = { activeMoodCategory = null },
                    )
                }
            }
        }

        // SCREEN 3: LIBRARY SCREEN (Retained)
        if (hasVisitedLibrary || currentScreen == AppScreen.LIBRARY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (currentScreen == AppScreen.LIBRARY) 1f else 0f
                        translationY = if (currentScreen == AppScreen.LIBRARY) 0f else 99999f
                    }
            ) {
                LibraryScreen(
                    onPinClick = { pin ->
                        Toast.makeText(context, context.getString(R.string.toast_library_pin, pin.title), Toast.LENGTH_SHORT).show()
                    },
                    onFavoriteArtistClick = { artist ->
                        libraryHostController.openDetail(
                            browseId = artist.browseId,
                            title = artist.title,
                            subtitle = artist.subtitle,
                            thumbnailUrl = artist.thumbnailUrl,
                            type = BrowseType.ARTIST,
                        )
                    },
                    onMenuItemClick = { item ->
                        libraryHostController.openMenu(item.id)
                    },
                    onRecentlyAddedClick = {
                        libraryHostController.openDestination(
                            com.darkxvenom.itune.data.library.LibraryDestination.NEW_RELEASES,
                        )
                    },
                    onNewReleaseClick = { release ->
                        libraryHostController.openDetail(
                            browseId = release.browseId,
                            title = release.title,
                            subtitle = release.subtitleLine,
                            thumbnailUrl = release.thumbnailUrl,
                            type = BrowseType.ALBUM,
                        )
                    },
                    onProfileClick = {
                        showSettings = true
                    },
                    onProfileLongClick = handleProfileLongClick,
                    onRecognizeClick = {
                        showIRecognition = true
                    },
                    onTimeTravelClick = {
                        libraryHostController.openDestination(
                            com.darkxvenom.itune.data.library.LibraryDestination.TIME_TRAVEL,
                        )
                    }
                )
                if (libraryHostController.isOpen) {
                    BackHandler(
                        enabled = currentScreen == AppScreen.LIBRARY &&
                            !artistHostController.isOpen &&
                            !MusicPlayerState.expanded,
                    ) {
                        libraryHostController.pop()
                    }
                    LibraryScreenOverlayContent(
                        controller = libraryHostController,
                        hasMiniPlayer = hasMiniPlayer,
                        onExploreClick = {
                            libraryHostController.clearAll()
                            currentScreen = AppScreen.SEARCH
                        },
                    )
                }
            }
        }

        // SCREEN 4: SEARCH SCREEN (Retained)
        if (hasVisitedSearch || currentScreen == AppScreen.SEARCH) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (currentScreen == AppScreen.SEARCH) 1f else 0f
                        translationY = if (currentScreen == AppScreen.SEARCH) 0f else 99999f
                    }
            ) {
                SearchScreen(
                    onCategoryClick = {},
                    onProfileClick = {
                        showSettings = true
                    },
                    onProfileLongClick = handleProfileLongClick,
                    onOpenIRecognition = {
                        showIRecognition = true
                    },
                    onOpenWrap = {
                        WrapRepository.refreshWrap(context)
                        showWrapExperience = true
                    },
                )
            }
        }

        // SCREEN 5: ONLINE FM RADIO SCREEN (Retained)
        if (hasVisitedRadio || currentScreen == AppScreen.RADIO) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (currentScreen == AppScreen.RADIO) 1f else 0f
                        translationY = if (currentScreen == AppScreen.RADIO) 0f else 99999f
                    }
            ) {
                OnlineRadioScreen(
                    onProfileClick = {
                        showSettings = true
                    }
                )
            }
        }

        // iTube Artist / Album / Playlist Detail Screen Overlay (preserves Home/Search/Player beneath)
        if (artistHostController.isOpen) {
            ArtistScreenOverlayContent(
                controller = artistHostController,
                hasMiniPlayer = hasMiniPlayer,
            )
        }

        // Apple iOS-styled Dark Liquid Glass Settings Screen Overlay
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 },
        ) {
            BackHandler(
                enabled = showSettings && !showIShare && !showDynamicIsland && !showAvatarDialog && !MusicPlayerState.expanded,
            ) {
                showSettings = false
            }
            AppleSettingsScreen(
                hasMiniPlayer = hasMiniPlayer,
                onBack = { showSettings = false },
                onAccountClick = { showAvatarDialog = true },
                onOpenIShare = { showIShare = true },
                onOpenDynamicIsland = { showDynamicIsland = true },
                onAddNewAccount = {
                    showSettings = false
                    onAddNewAccount()
                },
                onSwitchAccount = { target, bounds ->
                    showSettings = false
                    switchingSourceBounds = bounds
                    switchingTargetAccount = target
                },
                onOpenSources = {
                    showSettings = false
                    showSources = true
                },
            )
        }

        AnimatedVisibility(
            visible = showSources,
            enter = fadeIn(tween(190)) + slideInHorizontally(tween(240)) { it / 9 },
            exit = fadeOut(tween(170)) + slideOutHorizontally(tween(210)) { it / 9 },
        ) {
            BackHandler(enabled = showSources && !MusicPlayerState.expanded) { showSources = false }
            SourcesScreen(
                hasMiniPlayer = hasMiniPlayer,
                onBack = { showSources = false },
            )
        }

        // Apple iPhone SharePlay-styled Listen Together ("iShare") Screen Overlay
        AnimatedVisibility(
            visible = showIShare,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 },
        ) {
            BackHandler(enabled = showIShare && !showAvatarDialog && !MusicPlayerState.expanded) {
                showIShare = false
            }
            IShareScreen(
                hasMiniPlayer = hasMiniPlayer,
                onBack = { showIShare = false },
            )
        }

        // Dynamic Island Calibration & Water-Bubble Settings Overlay
        AnimatedVisibility(
            visible = showDynamicIsland,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 },
        ) {
            BackHandler(enabled = showDynamicIsland && !showAvatarDialog && !MusicPlayerState.expanded) {
                showDynamicIsland = false
            }
            DynamicIslandScreen(
                hasMiniPlayer = hasMiniPlayer,
                onBack = { showDynamicIsland = false },
            )
        }

        // Developer News Screen Overlay
        AnimatedVisibility(
            visible = showDeveloperNewsScreen,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 },
        ) {
            BackHandler(enabled = showDeveloperNewsScreen && !MusicPlayerState.expanded) {
                showDeveloperNewsScreen = false
            }
            DeveloperNewsScreen(
                hasMiniPlayer = hasMiniPlayer,
                onBack = { showDeveloperNewsScreen = false },
            )
        }

        }

        val showFloatingNavBar =
            !artistHostController.isOpen &&
            !showSettings &&
            !showSources &&
            !showIShare &&
            !showDynamicIsland &&
            !showDeveloperNewsScreen &&
            !showHomeGoogleLogin &&
            !showIRecognition &&
            !(currentScreen == AppScreen.LIBRARY && libraryHostController.isOpen) &&
            !(currentScreen == AppScreen.BROWSE && activeMoodCategory != null)
        val navReveal by animateFloatAsState(
            targetValue = if (showFloatingNavBar) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "floatingNavReveal",
        )

        // Apple Dark Mode Gradient Scrim for Floating Bottom Controls (skipped when liquid glass nav is active)
        if (!liquidNav && showFloatingNavBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(if (hasMiniPlayer) 180.dp else 120.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.70f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
            )
        }

        // Floating Bottom Controls: Separate FM Radio Mini-Player OR Music Mini-Player + Navigation Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .graphicsLayer {
                    val p = maxOf(sheetMorph.progress.value, radioSheetMorph.progress.value)
                    translationY = p * 160.dp.toPx()
                    alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
                }
        ) {
            val realTrack = MusicPlayerState.currentTrack
            if (showRadioMiniPlayer) {
                val view = LocalView.current
                val radioDismissY = remember { Animatable(0f) }
                val radioSwipeX = remember { Animatable(0f) }
                val radioDensity = LocalDensity.current
                val radioDismissThresholdPx = with(radioDensity) { 45.dp.toPx() }
                val radioDismissTargetPx = with(radioDensity) { 160.dp.toPx() }
                val radioSwipeThresholdPx = with(radioDensity) { 64.dp.toPx() }
                val radioMaxSwipePx = with(radioDensity) { 145.dp.toPx() }
                val radioSwipeFraction = (abs(radioSwipeX.value) / radioMaxSwipePx).coerceIn(0f, 1f)

                LaunchedEffect(onlineRadioState.currentStation?.uuid) {
                    radioDismissY.snapTo(0f)
                    radioSwipeX.snapTo(0f)
                }

                FloatingRadioMiniPlayer(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                val root = rootBoxCoords
                                if (root != null && root.isAttached) {
                                    val pos = root.localPositionOf(coords, Offset.Zero)
                                    if (pos.y > 0f) {
                                        radioMiniPlayerSlotTopPx = pos.y
                                    }
                                }
                            }
                        }
                        .graphicsLayer {
                            translationY = radioDismissY.value
                            translationX = radioSwipeX.value
                            alpha = (1f - (radioDismissY.value / radioDismissTargetPx)).coerceIn(0f, 1f) *
                                (1f - radioSwipeFraction * 0.55f)
                            scaleX = 1f - radioSwipeFraction * 0.03f
                            scaleY = 1f - radioSwipeFraction * 0.03f
                        }
                        .miniPlayerGestures(
                            morph = radioSheetMorph,
                            dismissOffset = radioDismissY,
                            swipeOffsetX = radioSwipeX,
                            scope = coroutineScope,
                            dismissThresholdPx = radioDismissThresholdPx,
                            dismissTargetPx = radioDismissTargetPx,
                            swipeThresholdPx = radioSwipeThresholdPx,
                            maxSwipeDistancePx = radioMaxSwipePx,
                            canSkipNext = {
                                (onlineRadioState.stationQueue.ifEmpty { onlineRadioState.stations }).size > 1
                            },
                            canSkipPrevious = {
                                (onlineRadioState.stationQueue.ifEmpty { onlineRadioState.stations }).size > 1
                            },
                            onDismiss = {
                                OnlineRadioController.closeSession()
                            },
                            onSwipeNext = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                OnlineRadioController.skipNextStation()
                            },
                            onSwipePrevious = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                OnlineRadioController.skipPreviousStation()
                            },
                        ),
                    state = onlineRadioState,
                    showEmptyPlaceholder = radioSheetMorph.progress.value > 0.001f,
                    onExpand = {
                        MusicPlayerState.expanded = false
                        OnlineRadioController.setPlayerExpanded(true)
                    },
                    onPlayPause = { OnlineRadioController.togglePlayPause() },
                    onNextStation = { OnlineRadioController.skipNextStation() },
                )
                Spacer(modifier = Modifier.height(lerp(8.dp, 2.dp, navReveal)))
            } else if (realTrack != null) {
                val view = LocalView.current
                val miniPlayerDismissY = remember { Animatable(0f) }
                val miniPlayerSwipeX = remember { Animatable(0f) }
                val density = LocalDensity.current
                val dismissThresholdPx = with(density) { 45.dp.toPx() }
                val dismissTargetPx = with(density) { 160.dp.toPx() }
                val swipeThresholdPx = with(density) { 64.dp.toPx() }
                val maxSwipeDistancePx = with(density) { 145.dp.toPx() }
                val swipeFraction = (abs(miniPlayerSwipeX.value) / maxSwipeDistancePx).coerceIn(0f, 1f)

                LaunchedEffect(realTrack.id) {
                    miniPlayerDismissY.snapTo(0f)
                    miniPlayerSwipeX.snapTo(0f)
                }

                val miniMod = Modifier
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            val root = rootBoxCoords
                            if (root != null && root.isAttached) {
                                val pos = root.localPositionOf(coords, Offset.Zero)
                                if (pos.y > 0f) {
                                    miniPlayerSlotTopPx = pos.y
                                    miniPlayerSlotLeftPx = pos.x
                                    miniPlayerSlotWidthPx = coords.size.width.toFloat()
                                    miniPlayerSlotHeightPx = coords.size.height.toFloat()
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        translationY = miniPlayerDismissY.value
                        translationX = miniPlayerSwipeX.value
                        alpha = (1f - (miniPlayerDismissY.value / dismissTargetPx)).coerceIn(0f, 1f) *
                            (1f - swipeFraction * 0.55f)
                        scaleX = 1f - swipeFraction * 0.03f
                        scaleY = 1f - swipeFraction * 0.03f
                    }
                    .miniPlayerGestures(
                        morph = sheetMorph,
                        dismissOffset = miniPlayerDismissY,
                        swipeOffsetX = miniPlayerSwipeX,
                        scope = coroutineScope,
                        dismissThresholdPx = dismissThresholdPx,
                        dismissTargetPx = dismissTargetPx,
                        swipeThresholdPx = swipeThresholdPx,
                        maxSwipeDistancePx = maxSwipeDistancePx,
                        canSkipNext = { MusicPlayerState.hasNextTrack() },
                        canSkipPrevious = { MusicPlayerState.hasPreviousTrack() },
                        swipeUpFollows = { settingsState.playerSwipeUpFollows },
                        onInstantExpand = { MusicPlayerState.expanded = true },
                        onDismiss = {
                            MusicPlayerState.close()
                        },
                        onSwipeNext = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            MusicPlayerState.skipNext()
                        },
                        onSwipePrevious = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            MusicPlayerState.skipPrevious(forcePrevious = true)
                        }
                    )

                val sheetStarted by remember(sheetMorph) {
                    derivedStateOf { sheetMorph.progress.value > 0.001f }
                }
                if (settingsState.playerStyle == SettingsStore.PLAYER_STYLE_FLAGSHIP) {
                    FlagshipMiniPlayerBar(
                        track = realTrack,
                        isPlaying = MusicPlayerState.isPlaying,
                        isLoading = MusicPlayerState.isLoading,
                        showEmptyPlaceholder = sheetStarted,
                        onPlayPauseClick = {
                            MusicPlayerState.togglePlayPause()
                        },
                        onNextClick = {
                            MusicPlayerState.skipNext()
                        },
                        onClick = {
                            MusicPlayerState.expanded = true
                        },
                        liquidGlassBackdrop = if (liquidNav) navBackdrop else null,
                        modifier = miniMod,
                    )
                } else {
                    FloatingMiniPlayer(
                        liquidGlassBackdrop = if (liquidNav) navBackdrop else null,
                        modifier = miniMod,
                        currentTrack = currentTrack,
                        realTrack = realTrack,
                        isPlaying = MusicPlayerState.isPlaying,
                        isLoading = MusicPlayerState.isLoading,
                        showEmptyPlaceholder = sheetStarted,
                        onPlayPauseClick = {
                            MusicPlayerState.togglePlayPause()
                        },
                        onNextClick = {
                            MusicPlayerState.skipNext()
                        },
                        onClick = {
                            MusicPlayerState.expanded = true
                        }
                    )
                }

                Spacer(modifier = Modifier.height(lerp(8.dp, 2.dp, navReveal)))
            }

            if (navReveal > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val animatedHeight = (placeable.height * navReveal).roundToInt().coerceAtLeast(0)
                            layout(placeable.width, animatedHeight) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .graphicsLayer {
                            alpha = navReveal.coerceIn(0f, 1f)
                            translationY = (1f - navReveal) * size.height * 0.65f
                        }
                ) {
                    FloatingNavBar(
                        liquidGlassBackdrop = if (liquidNav) navBackdrop else null,
                        includeNavigationBarPadding = false,
                        selectedTab = when (currentScreen) {
                            AppScreen.HOME -> selectedTab
                            AppScreen.BROWSE -> NavTab.NEW
                            AppScreen.RADIO -> NavTab.RADIO
                            AppScreen.LIBRARY -> NavTab.LIBRARY
                            AppScreen.SEARCH -> null
                        },
                        isSearchActive = currentScreen == AppScreen.SEARCH && showFloatingNavBar,
                        onTabSelected = { tab ->
                            val wasLibraryRootTap =
                                tab == NavTab.LIBRARY &&
                                    currentScreen == AppScreen.LIBRARY &&
                                    showFloatingNavBar
                            showDynamicIsland = false
                            showIShare = false
                            showSettings = false
                            showSources = false
                            artistHostController.clearAll()
                            if (wasLibraryRootTap) {
                                libraryHostController.clearAll()
                            }
                            selectedTab = tab
                            currentScreen = when (tab) {
                                NavTab.NEW -> AppScreen.BROWSE
                                NavTab.RADIO -> AppScreen.RADIO
                                NavTab.LIBRARY -> AppScreen.LIBRARY
                                else -> AppScreen.HOME
                            }
                        },
                        onSearchClick = {
                            val wasArtistOpen = artistHostController.isOpen
                            val wasSettingsOpen = showSettings || showSources || showIShare || showDynamicIsland
                            showDynamicIsland = false
                            showIShare = false
                            showSettings = false
                            showSources = false
                            artistHostController.clearAll()
                            currentScreen = if (currentScreen == AppScreen.SEARCH && !wasArtistOpen && !wasSettingsOpen) {
                                when (selectedTab) {
                                    NavTab.NEW -> AppScreen.BROWSE
                                    NavTab.RADIO -> AppScreen.RADIO
                                    NavTab.LIBRARY -> AppScreen.LIBRARY
                                    else -> AppScreen.HOME
                                }
                            } else {
                                AppScreen.SEARCH
                            }
                        }
                    )
                }
            }
        }

        val backdropDimAlpha = AppBackdropRecede.presence
        if (backdropDimAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f * backdropDimAlpha)),
            )
        }

        // iTube Frosted Popups (HeldContextMenu & IosMenuPopover) over bottom bars
        ArtistScreenOverlayPopups(controller = artistHostController)
        if (!artistHostController.isOpen) {
            LibraryScreenOverlayPopups(controller = libraryHostController)
        }

        // Apple iOS-styled Avatar Selection Modal Dialog
        if (showAvatarDialog) {
            AvatarSelectionDialog(
                onDismiss = { showAvatarDialog = false }
            )
        }

        // Apple frosted liquid-glass 3-dot more popup for home screen items
        AppleSearchMorePopup(
            request = homeMoreRequest,
            onOpenDetail = { detail ->
                MusicPlayerState.pendingArtistNav = PendingArtistNav(
                    browseId = detail.browseId,
                    name = detail.title,
                    subtitle = detail.subtitle,
                    thumbnailUrl = detail.thumbnailUrl,
                    initialType = detail.initialType,
                )
            },
            onPlayCollection = { browseId, title, _, thumb ->
                coroutineScope.launch {
                    val loaded = MusicBackend.loadCollectionTracks(
                        browseId = browseId,
                        fallbackArtist = title,
                        fallbackThumbnailUrl = thumb,
                    )
                    if (loaded.isNotEmpty()) {
                        MusicPlayerState.play(loaded.first(), loaded)
                    } else {
                        Toast.makeText(context, context.getString(R.string.toast_no_tracks_found), Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onQueueCollection = { browseId, title, _, thumb ->
                coroutineScope.launch {
                    val loaded = MusicBackend.loadCollectionTracks(
                        browseId = browseId,
                        fallbackArtist = title,
                        fallbackThumbnailUrl = thumb,
                    )
                    if (loaded.isNotEmpty()) {
                        MusicPlayerState.addToQueue(loaded)
                        Toast.makeText(context, context.getString(R.string.added_title_to_queue, title), Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { homeMoreRequest = null },
        )

        // ── Full Player Sheet with Continuous Morphing Bounds & 1:1 Tip-of-Finger Physics ──
        val realTrack = MusicPlayerState.currentTrack
        if (realTrack != null) {
            val backHandlerEnabled by remember(sheetMorph) {
                derivedStateOf { MusicPlayerState.expanded || sheetMorph.progress.value > 0.05f }
            }
            BackHandler(enabled = backHandlerEnabled) {
                if (MusicPlayerState.queueOpen) {
                    MusicPlayerState.queueOpen = false
                } else if (MusicPlayerState.lyricsOpen) {
                    MusicPlayerState.lyricsOpen = false
                } else {
                    MusicPlayerState.expanded = false
                }
            }

            val isFlagshipPlayer = settingsState.playerStyle == SettingsStore.PLAYER_STYLE_FLAGSHIP
            val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val fallbackBottomDp = if (showFloatingNavBar) 66.dp + 2.dp else 8.dp
            val fallbackBarH = if (isFlagshipPlayer) FlagshipMiniHeight else 54.dp
            val fallbackMiniTopPx = screenHeightPx - with(density) { (navBottomDp + fallbackBottomDp + fallbackBarH).toPx() }
            val targetMiniTopPx = if (miniPlayerSlotTopPx > 0f) miniPlayerSlotTopPx else fallbackMiniTopPx

            if (isFlagshipPlayer) {
                // Keep Flagship composed & warm once a song loads so opening from MiniPlayer has zero frame hitch
                var flagshipWarmed by remember { mutableStateOf(false) }
                LaunchedEffect(realTrack.id) {
                    if (!flagshipWarmed) {
                        delay(120L)
                        flagshipWarmed = true
                    }
                }
                val sheetComposed by remember(sheetMorph) {
                    derivedStateOf { flagshipWarmed || sheetMorph.progress.value > 0.0005f }
                }
                if (sheetComposed) {
                    val fallbackLeftPx = with(density) { FlagshipMiniHorizontalMargin.toPx() }
                    val fallbackWidthPx = (screenWidthPx - fallbackLeftPx * 2f).coerceAtLeast(1f)
                    val fallbackHeightPx = with(density) { FlagshipMiniHeight.toPx() }
                    val miniLeft = if (miniPlayerSlotWidthPx > 0f) miniPlayerSlotLeftPx + fallbackLeftPx else fallbackLeftPx
                    val miniWidth = if (miniPlayerSlotWidthPx > 0f) (miniPlayerSlotWidthPx - fallbackLeftPx * 2f).coerceAtLeast(1f) else fallbackWidthPx
                    val miniHeight = if (miniPlayerSlotHeightPx > 0f) miniPlayerSlotHeightPx else fallbackHeightPx
                    val miniRect = androidx.compose.ui.geometry.Rect(
                        left = miniLeft,
                        top = targetMiniTopPx,
                        right = miniLeft + miniWidth,
                        bottom = targetMiniTopPx + miniHeight,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val visible = sheetMorph.progress.value > 0.0005f
                                if (visible) {
                                    layout(placeable.width, placeable.height) {
                                        placeable.place(0, 0)
                                    }
                                } else {
                                    layout(0, 0) { }
                                }
                            }
                            .graphicsLayer {
                                alpha = if (sheetMorph.progress.value > 0.0005f) 1f else 0f
                            }
                            .sheetMorphDrag(
                                morph = sheetMorph,
                                enabled = { sheetMorph.progress.value > 0.0005f },
                                canStartAt = { offset, bounds ->
                                    settingsState.playerSwipeDownAnywhere ||
                                        bounds.height <= 0 ||
                                        offset.y <= bounds.height * 0.54f
                                },
                            ),
                    ) {
                        ITuneMusicPlayer(
                            sheetProgress = 1f,
                            sheetProgressProvider = { sheetMorph.progress.value },
                            miniPlayerRectPx = miniRect,
                            onCollapse = {
                                MusicPlayerState.expanded = false
                            },
                            onOpenIShare = {
                                showSettings = false
                                showIShare = true
                                MusicPlayerState.expanded = false
                            },
                        )
                    }
                }
            } else {
                val pVisible by remember(sheetMorph) {
                    derivedStateOf { sheetMorph.progress.value > 0.001f }
                }
                if (pVisible) {
                    val fallbackLeftPx = with(density) { 14.dp.toPx() }
                    val fallbackWidthPx = with(density) { (screenWidthDp - 28.dp).toPx() }.coerceAtLeast(1f)
                    val miniLeftPx = if (miniPlayerSlotWidthPx > 0f) miniPlayerSlotLeftPx + fallbackLeftPx else fallbackLeftPx
                    val miniWidthPx = if (miniPlayerSlotWidthPx > 0f) (miniPlayerSlotWidthPx - fallbackLeftPx * 2f).coerceAtLeast(1f) else fallbackWidthPx
                    val miniHeightPx = if (miniPlayerSlotHeightPx > 0f) miniPlayerSlotHeightPx else with(density) { 54.dp.toPx() }
                    val miniRadiusPx = miniHeightPx * 0.5f
                    val nonFlagshipMiniRect = androidx.compose.ui.geometry.Rect(
                        left = miniLeftPx,
                        top = targetMiniTopPx,
                        right = miniLeftPx + miniWidthPx,
                        bottom = targetMiniTopPx + miniHeightPx,
                    )
                    val sheetWindowShape = remember {
                        object : Shape {
                            var left = 0f
                            var top = 0f
                            var width = 1f
                            var height = 1f
                            var radiusPx = 0f
                            override fun createOutline(
                                size: Size,
                                layoutDirection: LayoutDirection,
                                density: androidx.compose.ui.unit.Density,
                            ): Outline {
                                val r = radiusPx.coerceAtLeast(0f)
                                val rect = Rect(left, top, left + width.coerceAtLeast(1f), top + height.coerceAtLeast(1f))
                                return if (r <= 0.5f) {
                                    Outline.Rectangle(rect)
                                } else {
                                    Outline.Rounded(RoundRect(rect, CornerRadius(r, r)))
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = sheetMorph.progress.value.coerceIn(0f, 1f)
                                val cornerNorm = (p / 0.85f).coerceIn(0f, 1f)
                                val cornerEased = cornerNorm * cornerNorm * (3f - 2f * cornerNorm)
                                sheetWindowShape.left = lerpFloat(miniLeftPx, 0f, p)
                                sheetWindowShape.top = lerpFloat(targetMiniTopPx, 0f, p)
                                sheetWindowShape.width = lerpFloat(miniWidthPx, screenWidthPx, p)
                                sheetWindowShape.height = lerpFloat(miniHeightPx, screenHeightPx, p)
                                sheetWindowShape.radiusPx = lerpFloat(miniRadiusPx, 0f, cornerEased)
                                shape = sheetWindowShape
                                clip = p < 0.999f || sheetWindowShape.radiusPx > 0.5f
                                shadowElevation = lerpFloat(16.dp.toPx(), 0f, p)
                            }
                            .background(Color.Black)
                            .sheetMorphDrag(
                                morph = sheetMorph,
                                canStartAt = { offset, bounds ->
                                    settingsState.playerSwipeDownAnywhere ||
                                        bounds.height <= 0 ||
                                        offset.y <= bounds.height * 0.54f
                                },
                            )
                    ) {
                        ITuneMusicPlayer(
                            sheetProgress = 1f,
                            sheetProgressProvider = { sheetMorph.progress.value },
                            miniPlayerRectPx = nonFlagshipMiniRect,
                            onCollapse = {
                                MusicPlayerState.expanded = false
                            },
                            onOpenIShare = {
                                showSettings = false
                                showIShare = true
                                MusicPlayerState.expanded = false
                            },
                        )
                    }
                }
            }
        }

        // Dedicated Separate Apple-Styled Online FM Radio Player with Continuous 1:1 Morphing
        if (onlineRadioState.hasActiveSession && onlineRadioState.currentStation != null) {
            val rp = radioSheetMorph.progress.value.coerceIn(0f, 1f)
            if (rp > 0.001f) {
                val fallbackBottomDp = if (showFloatingNavBar) 66.dp + 2.dp else 8.dp
                val fallbackMiniTopPx = screenHeightPx - with(density) { (fallbackBottomDp + 54.dp).toPx() }
                val targetMiniTopPx = if (radioMiniPlayerSlotTopPx > 0f) radioMiniPlayerSlotTopPx else fallbackMiniTopPx

                val curTopPx = lerpFloat(targetMiniTopPx, 0f, rp)
                val curLeftPx = lerpFloat(with(density) { 14.dp.toPx() }, 0f, rp)
                val curWidthPx = lerpFloat(with(density) { (screenWidthDp - 28.dp).toPx() }, screenWidthPx, rp)
                val curHeightPx = lerpFloat(with(density) { 54.dp.toPx() }, screenHeightPx, rp)
                val curRadiusDp = lerpDp(27.dp, 0.dp, rp).coerceAtLeast(0.dp)
                val curShadowDp = lerpDp(16.dp, 0.dp, rp).coerceAtLeast(0.dp)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(curLeftPx.roundToInt(), curTopPx.roundToInt()) }
                        .size(
                            width = with(density) { curWidthPx.toDp() },
                            height = with(density) { curHeightPx.toDp() },
                        )
                        .shadow(
                            elevation = curShadowDp,
                            shape = RoundedCornerShape(curRadiusDp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                        )
                        .clip(RoundedCornerShape(curRadiusDp))
                        .background(Color.Black)
                        .sheetMorphDrag(radioSheetMorph),
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(width = screenWidthDp, height = screenHeightDp),
                    ) {
                        AppleRadioPlayerOverlay(
                            state = onlineRadioState,
                            sheetProgress = rp,
                            onCollapse = { OnlineRadioController.setPlayerExpanded(false) },
                        )
                    }
                }
            }
        }

        if (showHomeGoogleLogin) {
            GoogleLoginScreen(
                mode = WebSessionMode.SIGN_IN,
                initialCookie = null,
                onSignedIn = {
                    showHomeGoogleLogin = false
                    Toast.makeText(context, context.getString(R.string.toast_google_account_connected), Toast.LENGTH_SHORT).show()
                },
                onClose = { showHomeGoogleLogin = false },
                modifier = Modifier.fillMaxSize(),
            )
        }

        AnimatedVisibility(
            visible = showIRecognition,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            IRecognitionScreen(
                onClose = { showIRecognition = false },
            )
        }

        if (!deferStartupPrompts && !showDeveloperNewsScreen) {
            DeveloperNewsPopupDialog(
                onNavigateToNews = {
                    showDeveloperNewsScreen = true
                }
            )
        }

        availableUpdate?.takeIf { it.tag != dismissedUpdateTag }?.let { release ->
            AppUpdatePopupDialog(
                release = release,
                onDismiss = { dismissedUpdateTag = release.tag },
            )
        }

        if (showHangingAccountSwitcher) {
            val activeAcc by MultiAccountManager.activeAccount.collectAsStateWithLifecycle()
            HangingProfileIconsPopup(
                accounts = accountsList,
                activeAccount = activeAcc,
                onDismiss = { showHangingAccountSwitcher = false },
                onSelectAccount = { acc, bounds ->
                    showHangingAccountSwitcher = false
                    switchingSourceBounds = bounds
                    switchingTargetAccount = acc
                },
                onAddNewAccount = {
                    showHangingAccountSwitcher = false
                    onAddNewAccount()
                },
            )
        }

        switchingTargetAccount?.let { targetAcc ->
            AccountSwitchTransitionOverlay(
                targetAccount = targetAcc,
                sourceAvatarBounds = switchingSourceBounds,
                onComplete = {
                    switchingTargetAccount = null
                    switchingSourceBounds = null
                },
            )
        }

        val activeWrap = wrapData
        val showWrapCompassOrb = activeWrap != null &&
            !activeWrap.isEmpty &&
            WrapReleaseSchedule.isWrapAvailable() &&
            !wrapOrbRevealed &&
            !deferStartupPrompts &&
            currentScreen == AppScreen.HOME &&
            !showWrapExperience &&
            !artistHostController.isOpen &&
            !showSettings &&
            !showSources &&
            !showIShare &&
            !showDynamicIsland &&
            !showDeveloperNewsScreen &&
            !showHomeGoogleLogin &&
            !showIRecognition &&
            !MusicPlayerState.expanded

        if (showWrapCompassOrb && activeWrap != null) {
            WrapCompassOrbOverlay(
                year = activeWrap.year,
                hasMiniPlayer = hasMiniPlayer,
                onTapOrb = { centerOffset ->
                    wrapRevealOrigin = centerOffset
                    WrapRepository.markOrbRevealed(context, activeWrap.year)
                    WrapRepository.refreshWrap(context, activeWrap.year)
                    showWrapExperience = true
                },
            )
        }

        if (showWrapExperience && activeWrap != null) {
            WrapExperienceDialog(
                data = activeWrap,
                displayName = settingsState.displayName,
                revealOrigin = wrapRevealOrigin,
                onDismiss = {
                    showWrapExperience = false
                    wrapRevealOrigin = null
                },
            )
        }

        if (showRollPopup) {
            HeroRollSelectPopup(
                pool = rollPool,
                currentPlayingId = MusicPlayerState.currentTrack?.id,
                isPlaying = MusicPlayerState.isPlaying,
                initialAutoRoll = autoRollOnPopupOpen,
                onPlayItem = { item, queue -> onFeedItemClick(item, queue) },
                onDismiss = {
                    showRollPopup = false
                    autoRollOnPopupOpen = false
                },
            )
        }
    }
}


/** Renders one shelf in the Apple Music layout that fits its content. */
@Composable
private fun HomeFeedShelfRow(
    shelf: HomeFeedShelf,
    onItemClick: (HomeFeedItem, List<HomeFeedItem>) -> Unit,
    onItemMenuClick: (HomeFeedItem, Offset) -> Unit,
) {
    when {
        shelf.isSongShelf -> {
            val tracks = remember(shelf) { shelf.items.mapNotNull { it.toMusicTrack() } }
            val songsCountLabel = stringResource(R.string.home_songs_count, tracks.size)
            val title = if (shelf.strapline.isBlank()) {
                shelf.title
            } else {
                shelf.strapline.lowercase().replaceFirstChar { it.uppercase() } + " " + shelf.title
            }
            LatestSongsSection(
                songColumns = emptyList(),
                personalizedTracks = tracks,
                sectionTitle = title,
                onSeeAllClick = {
                    if (tracks.isNotEmpty()) {
                        MusicPlayerState.pendingArtistNav = PendingArtistNav(
                            browseId = "home_shelf:${shelf.key}",
                            name = title,
                            subtitle = songsCountLabel,
                            thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                            initialType = BrowseType.PLAYLIST,
                            preloadedSongs = tracks,
                        )
                    }
                },
                onPersonalizedTrackClick = { t -> MusicPlayerState.play(t, tracks) },
                onPersonalizedTrackMenuWithOffsetClick = { t, offset ->
                    val feedItem = shelf.items.firstOrNull { it.videoId == t.id }
                        ?: HomeFeedItem(
                            kind = HomeItemKind.SONG,
                            title = t.title,
                            subtitle = t.artists,
                            videoId = t.id,
                            thumbnailUrl = t.thumbnailUrl,
                            artistName = t.artists,
                            artistId = t.artistId,
                            albumName = t.album,
                            albumId = t.albumId,
                            isExplicit = t.isExplicit,
                        )
                    onItemMenuClick(feedItem, offset)
                },
            )
        }
        shelf.isArtistShelf -> ArtistCircleShelf(
            shelf = shelf,
            onItemClick = { onItemClick(it, shelf.items) },
            onItemMenuClick = onItemMenuClick,
        )
        shelf.isVideoShelf -> WideCardShelf(
            shelf = shelf,
            onItemClick = { onItemClick(it, shelf.items) },
            onItemMenuClick = onItemMenuClick,
        )
        else -> SquareCardShelf(
            shelf = shelf,
            onItemClick = { onItemClick(it, shelf.items) },
            onItemMenuClick = onItemMenuClick,
        )
    }
}
