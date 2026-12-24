package app.it.fast4x.rimusic.ui.screens.home.apple

import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.Database
import app.cubic.android.lastfm.LastFmResolvedArtist
import app.cubic.android.lastfm.LastFmTasteRepository
import app.cubic.android.lastfm.lastFmEnabledKey
import app.cubic.android.lastfm.lastFmSessionKey
import app.cubic.android.lastfm.lastFmUsernameKey
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.NavRoutes
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeRequestThrottler
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeSessionStore
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmHomeSection
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmHomeSectionItem
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmSessionApi
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.repository.QuickPicksRepository
import app.it.fast4x.rimusic.notifications.AppNotificationConfig
import app.it.fast4x.rimusic.ui.screens.home.HomeFeedSessionCache
import app.it.fast4x.rimusic.ui.screens.home.BecauseYouListenedShelfRow
import app.it.fast4x.rimusic.ui.screens.home.rememberBecauseYouListenedShelves
import app.it.fast4x.rimusic.ui.screens.home.isNewerVersion
import app.it.fast4x.rimusic.ui.screens.home.notificationDataFromRawJson
import app.it.fast4x.rimusic.ui.screens.settings.isYouTubeLoggedIn
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.asSong
import app.it.fast4x.rimusic.utils.encryptedPreferences
import app.it.fast4x.rimusic.utils.forcePlayAtIndex
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import app.it.fast4x.rimusic.utils.preferences
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.ytAccountChannelHandleKey
import app.it.fast4x.rimusic.utils.ytCookieKey
import app.kreate.android.R
import app.kreate.android.BuildConfig
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import com.mikepenz.hypnoticcanvas.shaderBackground
import com.mikepenz.hypnoticcanvas.shaders.BlackCherryCosmos
import com.mikepenz.hypnoticcanvas.shaders.GoldenMagma
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.YtMusic
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.relatedPage
import it.fast4x.innertube.requests.HomePage
import it.fast4x.innertube.requests.discoverPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Duration
import kotlin.random.Random

private enum class AppleHomeItemKind {
    Song,
    Album,
    Artist,
    Playlist,
}

private data class AppleHomeItem(
    val stableId: String,
    val kind: AppleHomeItemKind,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val destinationId: String = "",
    val mediaItem: MediaItem? = null,
)

private data class AppleHomeSection(
    val title: String,
    val items: List<AppleHomeItem>,
)

private fun mergeAppleHomeSections(
    vararg sources: List<AppleHomeSection>,
): List<AppleHomeSection> {
    val merged = linkedMapOf<String, AppleHomeSection>()
    sources.forEach { sections ->
        sections.forEach { section ->
            val title = section.title.trim().lowercase()
            if (title.isBlank() || section.items.isEmpty()) return@forEach
            // Different continuation rows often reuse a heading. Merging solely by title
            // collapsed a rich feed into a handful of oversized carousels.
            val key = "$title:${section.items.take(3).joinToString("|") { it.stableId }}"
            val existing = merged[key]
            merged[key] = if (existing == null) {
                section
            } else {
                existing.copy(
                    items = (existing.items + section.items)
                        .distinctBy(AppleHomeItem::stableId)
                )
            }
        }
    }
    return merged.values.toList()
}

private fun Innertube.Item?.toAppleHomeItem(): AppleHomeItem? = when (this) {
    is Innertube.SongItem -> asSong
        .takeIf { song -> song.id.isYouTubeVideoId() && song.title.isNotBlank() }
        ?.let { song ->
            AppleHomeItem(
                stableId = "song:${song.id}",
                kind = AppleHomeItemKind.Song,
                title = song.title,
                subtitle = song.artistsText.orEmpty(),
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                mediaItem = song.asMediaItem,
            )
        }

    is Innertube.VideoItem -> asSong
        .takeIf { song -> song.id.isYouTubeVideoId() && song.title.isNotBlank() }
        ?.let { song ->
            AppleHomeItem(
                stableId = "video:${song.id}",
                kind = AppleHomeItemKind.Song,
                title = song.title,
                subtitle = song.artistsText.orEmpty(),
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                mediaItem = song.asMediaItem,
            )
        }

    is Innertube.AlbumItem -> key.takeIf(String::isNotBlank)?.let { id ->
        AppleHomeItem(
            stableId = "album:$id",
            kind = AppleHomeItemKind.Album,
            title = info?.name.orEmpty(),
            subtitle = authors?.joinToString(", ") { author -> author.name.orEmpty() }.orEmpty(),
            thumbnailUrl = thumbnail?.url.orEmpty(),
            destinationId = id,
        )
    }

    is Innertube.ArtistItem -> key.takeIf(String::isNotBlank)?.let { id ->
        AppleHomeItem(
            stableId = "artist:$id",
            kind = AppleHomeItemKind.Artist,
            title = info?.name.orEmpty(),
            subtitle = subscribersCountText.orEmpty(),
            thumbnailUrl = thumbnail?.url.orEmpty(),
            destinationId = id,
        )
    }

    is Innertube.PlaylistItem -> key.takeIf(String::isNotBlank)?.let { id ->
        AppleHomeItem(
            stableId = "playlist:$id",
            kind = AppleHomeItemKind.Playlist,
            title = info?.name.orEmpty(),
            subtitle = channel?.name.orEmpty(),
            thumbnailUrl = thumbnail?.url.orEmpty(),
            destinationId = id,
        )
    }

    else -> null
}

private fun isAppleMadeForYouSection(title: String): Boolean {
    val normalized = title.trim().lowercase()
    return normalized == "for you" ||
        "made for you" in normalized ||
        "mixed for you" in normalized ||
        "quick pick" in normalized ||
        "daily discover" in normalized ||
        "trending songs for you" in normalized ||
        "fresh find" in normalized
}

private fun Song.toAppleMadeForYouItem(): AppleHomeItem? =
    takeIf { song -> song.id.isYouTubeVideoId() && song.title.isNotBlank() }
        ?.let { song ->
            AppleHomeItem(
                stableId = "song:${song.id}",
                kind = AppleHomeItemKind.Song,
                title = song.title,
                subtitle = song.artistsText.orEmpty(),
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                mediaItem = song.asMediaItem,
            )
        }

private fun LastFmResolvedArtist.toAppleHomeItem(): AppleHomeItem? =
    id.takeIf(String::isNotBlank)?.let { destination ->
        AppleHomeItem(
            stableId = "artist:$destination",
            kind = AppleHomeItemKind.Artist,
            title = name,
            subtitle = subscribersText.orEmpty(),
            thumbnailUrl = thumbnailUrl.orEmpty(),
            destinationId = destination,
        )
    }

private fun YtmHomeSectionItem.toAppleHomeItem(): AppleHomeItem? {
    val normalizedType = type.lowercase()
    val image = thumbnailUrl.ifBlank { thumbnail }
    return when (normalizedType) {
        "song", "video" -> {
            val sourceId = videoId.trim().ifBlank { id.trim() }
            if (!sourceId.isYouTubeVideoId() || title.isBlank()) return null
            val song = Song(
                id = sourceId,
                title = title,
                artistsText = artistsText.ifBlank { subtitle }.ifBlank { null },
                durationText = null,
                thumbnailUrl = image.ifBlank { null },
            )
            AppleHomeItem(
                stableId = "song:$sourceId",
                kind = AppleHomeItemKind.Song,
                title = title,
                subtitle = artistsText.ifBlank { subtitle },
                thumbnailUrl = image,
                mediaItem = song.asMediaItem,
            )
        }

        "album" -> browseId.ifBlank { albumId }.ifBlank { playlistId }
            .takeIf(String::isNotBlank)
            ?.let { destination ->
                AppleHomeItem(
                    stableId = "album:$destination",
                    kind = AppleHomeItemKind.Album,
                    title = title,
                    subtitle = artistsText.ifBlank { subtitle },
                    thumbnailUrl = image,
                    destinationId = destination,
                )
            }

        "artist" -> browseId.ifBlank { artistId }
            .takeIf(String::isNotBlank)
            ?.let { destination ->
                AppleHomeItem(
                    stableId = "artist:$destination",
                    kind = AppleHomeItemKind.Artist,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = image,
                    destinationId = destination,
                )
            }

        "playlist" -> playlistId.ifBlank { browseId }
            .takeIf(String::isNotBlank)
            ?.let { destination ->
                AppleHomeItem(
                    stableId = "playlist:$destination",
                    kind = AppleHomeItemKind.Playlist,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = image,
                    destinationId = destination,
                )
            }

        else -> null
    }
}

private fun HomePage.toAppleHomeSections(): List<AppleHomeSection> = sections.mapNotNull { section ->
    section.items.mapNotNull { item -> item.toAppleHomeItem() }
        .distinctBy(AppleHomeItem::stableId)
        .takeIf(List<AppleHomeItem>::isNotEmpty)
        ?.let { items -> AppleHomeSection(section.title, items) }
}

private fun List<YtmHomeSection>.toAppleHomeSections(): List<AppleHomeSection> = mapNotNull { section ->
    section.items.mapNotNull(YtmHomeSectionItem::toAppleHomeItem)
        .distinctBy(AppleHomeItem::stableId)
        .takeIf(List<AppleHomeItem>::isNotEmpty)
        ?.let { items -> AppleHomeSection(section.title, items) }
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleHomeScreen(
    navController: NavController,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
) {
    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val scope = rememberCoroutineScope()
    val isSignedIn = isYouTubeLoggedIn()
    val preferences = remember(context) { context.preferences }
    val securePreferences = remember(context) { context.encryptedPreferences }
    var lastFmEnabled by remember(preferences) {
        mutableStateOf(preferences.getBoolean(lastFmEnabledKey, true))
    }
    var lastFmSession by remember(securePreferences) {
        mutableStateOf(securePreferences.getString(lastFmSessionKey, "").orEmpty())
    }
    var lastFmUsername by remember(securePreferences) {
        mutableStateOf(securePreferences.getString(lastFmUsernameKey, "").orEmpty())
    }
    val lastFmConnected = lastFmEnabled && lastFmSession.isNotBlank() && lastFmUsername.isNotBlank()
    DisposableEffect(preferences, securePreferences) {
        val generalListener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == lastFmEnabledKey) lastFmEnabled = changed.getBoolean(key, true)
        }
        val accountListener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            when (key) {
                lastFmSessionKey -> lastFmSession = changed.getString(key, "").orEmpty()
                lastFmUsernameKey -> lastFmUsername = changed.getString(key, "").orEmpty()
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(generalListener)
        securePreferences.registerOnSharedPreferenceChangeListener(accountListener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(generalListener)
            securePreferences.unregisterOnSharedPreferenceChangeListener(accountListener)
        }
    }
    val activeCookie by rememberPreference(ytCookieKey, "")
    val activeHandle by rememberPreference(ytAccountChannelHandleKey, "")
    val accountKey = activeHandle.ifBlank { activeCookie.hashCode().toString() }
    val cachedSections = remember(accountKey) {
        mergeAppleHomeSections(
            HomeFeedSessionCache.signedSections(accountKey).orEmpty().toAppleHomeSections(),
            HomeFeedSessionCache.publicGuestSections.orEmpty().toAppleHomeSections(),
            HomeFeedSessionCache.directHomePage?.toAppleHomeSections().orEmpty(),
        )
    }
    val cachedNewReleases = remember(accountKey) {
        HomeFeedSessionCache.discoverPage
            ?.newReleaseAlbums
            .orEmpty()
            .mapNotNull { album -> album.toAppleHomeItem() }
            .distinctBy(AppleHomeItem::stableId)
    }

    var sections by remember(accountKey) { mutableStateOf(cachedSections) }
    var madeForYouItems by remember { mutableStateOf<List<AppleHomeItem>>(emptyList()) }
    var recentlyPlayedItems by remember { mutableStateOf<List<AppleHomeItem>>(emptyList()) }
    var onRepeatItems by remember { mutableStateOf<List<AppleHomeItem>>(emptyList()) }
    var newReleases by remember { mutableStateOf(cachedNewReleases) }
    var tasteArtistItems by remember { mutableStateOf<List<AppleHomeItem>>(emptyList()) }
    var tasteAlbumItems by remember { mutableStateOf<List<AppleHomeItem>>(emptyList()) }
    var lastFmSongs by remember(lastFmUsername, lastFmConnected) {
        mutableStateOf(
            if (lastFmConnected) LastFmTasteRepository.cached(context, lastFmUsername)
            else emptyList()
        )
    }
    var lastFmArtists by remember(lastFmUsername, lastFmConnected) {
        mutableStateOf(
            if (lastFmConnected) LastFmTasteRepository.cachedArtists(context, lastFmUsername)
            else emptyList()
        )
    }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableIntStateOf(0) }
    var cachedNotificationJson by rememberPreference("homeQuickPicksNotificationJson", "")
    val homeNotice = remember(cachedNotificationJson) {
        notificationDataFromRawJson(cachedNotificationJson)
    }
    val hasNewUpdate = homeNotice?.let {
        isNewerVersion(it.version, BuildConfig.VERSION_NAME)
    } == true
    var today by remember { mutableStateOf(LocalDate.now()) }
    val showRewindBanner = today.monthValue == 12 && today.dayOfMonth in 6..31
    val rewindShader = remember { if (Random.nextBoolean()) BlackCherryCosmos else GoldenMagma }

    LaunchedEffect(Unit) {
        while (true) {
            val now = ZonedDateTime.now()
            today = now.toLocalDate()
            val nextMidnight = today.plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L))
        }
    }

    LaunchedEffect(Unit) {
        try {
            val localSections = withContext(Dispatchers.IO) {
                val recent = Database.eventTable.findSongsLastPlayed(limit = 12).first()
                val frequent = Database.eventTable.findSongsMostPlayedBetween(from = 0, limit = 12).first()
                recent to frequent
            }
            recentlyPlayedItems = localSections.first.mapNotNull(Song::toAppleMadeForYouItem)
                .distinctBy(AppleHomeItem::stableId)
            onRepeatItems = localSections.second.mapNotNull(Song::toAppleMadeForYouItem)
                .distinctBy(AppleHomeItem::stableId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Local history is optional; a failed query must not block the Home page.
        }
    }

    LaunchedEffect(refreshGeneration) {
        val forceNoticeRefresh = isRefreshing
        val remote = withContext(Dispatchers.IO) {
            AppNotificationConfig.fetch("notification", forceRefresh = forceNoticeRefresh)
        }
        if (remote != null) cachedNotificationJson = remote.toString()
    }

    // Last.fm uses the same local taste snapshot as Quick Picks. It appears immediately and
    // refreshes independently, so slow artist/song matching never holds the Apple feed hostage.
    LaunchedEffect(lastFmConnected, lastFmUsername, refreshGeneration) {
        if (!lastFmConnected) {
            lastFmSongs = emptyList()
            lastFmArtists = emptyList()
            return@LaunchedEffect
        }
        val forceRefresh = isRefreshing
        try {
            coroutineScope {
                val songs = async(Dispatchers.IO) {
                    LastFmTasteRepository.load(context, lastFmUsername, forceRefresh)
                }
                val artists = async(Dispatchers.IO) {
                    LastFmTasteRepository.loadArtists(context, lastFmUsername, forceRefresh)
                }
                lastFmSongs = songs.await()
                lastFmArtists = artists.await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A recommendation outage must not blank the cached feed or close Home.
        }
    }

    suspend fun load(forceReload: Boolean) = withContext(Dispatchers.IO) {
        coroutineScope {
            val casualMadeForYou = async {
                QuickPicksRepository.loadCasualPlayedRecommendations(
                    limit = 12,
                    forceRefresh = forceReload,
                )
            }
            val guestHome = async {
                (if (!forceReload) HomeFeedSessionCache.freshDirectHomePage() else null)
                    ?: YtMusic.getHomePage(setLogin = false).getOrNull()
                        .also(HomeFeedSessionCache::storeDirectHome)
            }
            val discover = async {
                (if (!forceReload) HomeFeedSessionCache.freshDiscoverPage() else null)
                    ?: Innertube.discoverPage().getOrNull()
                        .also(HomeFeedSessionCache::storeDiscover)
            }
            val publicGuestHome = async {
                (if (!forceReload) HomeFeedSessionCache.freshPublicGuestSections() else null)
                    ?: YtmSessionApi.fetchAllHomeFeed(
                        cookies = "",
                        guest = true,
                        maxPages = 50,
                        safetyCap = 5,
                    ).getOrNull()?.sections.orEmpty()
                        .also(HomeFeedSessionCache::storePublicGuest)
            }
            val signedHome = async {
                if (!isSignedIn) {
                    HomeFeedSessionCache.clearSigned()
                    return@async emptyList<YtmHomeSection>()
                }
                if (!forceReload) {
                    HomeFeedSessionCache.freshSignedSections(accountKey)?.let { return@async it }
                }
                val session = YouTubeSessionStore.applyCurrentSession(context)
                    ?.let { YtmSessionApi.ensureScopedSession(it) }
                    ?: return@async emptyList()
                if (!YouTubeSessionStore.hasAuthCookies(session.cookie)) return@async emptyList()
                YouTubeRequestThrottler.run {
                    YtmSessionApi.fetchAllHomeFeed(
                        cookies = session.cookie,
                        authUser = session.authUser.ifBlank { null },
                        pageId = session.pageId.ifBlank { null },
                        maxPages = 3,
                        safetyCap = 2,
                    ).getOrNull()?.sections.orEmpty()
                        .also { sections -> HomeFeedSessionCache.storeSigned(accountKey, sections) }
                }
            }

            val guestSections = guestHome.await()?.toAppleHomeSections().orEmpty()
            sections = mergeAppleHomeSections(cachedSections, guestSections)
            val authenticatedSections = signedHome.await().toAppleHomeSections()
            sections = mergeAppleHomeSections(authenticatedSections, sections)
            val publicSections = publicGuestHome.await().toAppleHomeSections()
            val refreshedSections = mergeAppleHomeSections(
                authenticatedSections, publicSections, guestSections,
            )
            if (refreshedSections.isNotEmpty()) sections = refreshedSections
            val refreshedReleases = discover.await()
                ?.newReleaseAlbums
                .orEmpty()
                .mapNotNull { album -> album.toAppleHomeItem() }
                .distinctBy(AppleHomeItem::stableId)
            if (refreshedReleases.isNotEmpty()) newReleases = refreshedReleases
            val casualSongs = casualMadeForYou.await()
                .filterNot { BlockedArtists.blocksSong(it) }
            madeForYouItems = casualSongs
                .mapNotNull(Song::toAppleMadeForYouItem)
                .distinctBy(AppleHomeItem::stableId)
                .take(12)

            val relatedArtists = mutableListOf<Innertube.ArtistItem>()
            val relatedAlbums = mutableListOf<Innertube.AlbumItem>()
            casualSongs
                .filter { song -> song.id.isYouTubeVideoId() }
                .distinctBy(Song::id)
                .take(4)
                .forEach { seed ->
                    var relatedPage: Innertube.RelatedPage? = null
                    repeat(2) { attempt ->
                        if (relatedPage == null) {
                            relatedPage = runCatching {
                                Innertube.relatedPage(NextBody(videoId = seed.id))
                            }.getOrNull()?.getOrNull()
                            if (relatedPage == null && attempt == 0) delay(180L)
                        }
                    }
                    relatedArtists += relatedPage?.artists.orEmpty()
                    relatedAlbums += relatedPage?.albums.orEmpty()
                }
            tasteArtistItems = relatedArtists
                .filter { artist -> artist.key.startsWith("UC") }
                .distinctBy { artist -> artist.key }
                .mapNotNull { artist -> artist.toAppleHomeItem() }
                .take(16)
            tasteAlbumItems = relatedAlbums
                .distinctBy { album -> album.key }
                .mapNotNull { album -> album.toAppleHomeItem() }
                .take(16)
        }
    }

    LaunchedEffect(isSignedIn, activeCookie, activeHandle, refreshGeneration) {
        if (refreshGeneration == 0) isLoading = true
        runCatching { load(forceReload = isRefreshing) }
        isLoading = false
        isRefreshing = false
    }

    // Refresh stale sections while this page remains open. The session cache still renders the
    // existing content immediately; this only causes a background re-check after its five-minute
    // freshness window, so the user no longer has to pull the page manually.
    LaunchedEffect(Unit) {
        while (true) {
            delay(5 * 60 * 1000L)
            refreshGeneration++
        }
    }

    fun playSection(section: AppleHomeSection, selected: AppleHomeItem) {
        val queue = section.items.mapNotNull(AppleHomeItem::mediaItem)
        if (queue.isEmpty()) return
        val startIndex = queue.indexOfFirst { item -> item.mediaId == selected.mediaItem?.mediaId }
            .takeIf { index -> index >= 0 }
            ?: 0
        binder?.stopRadio()
        binder?.player?.forcePlayAtIndex(queue, startIndex)
    }

    val madeForYouTitle = stringResource(R.string.apple_made_for_you)
    val remoteMadeForYouSongs = sections
        .filter { section -> isAppleMadeForYouSection(section.title) }
        .flatMap(AppleHomeSection::items)
        .filter { item -> item.kind == AppleHomeItemKind.Song }
    val madeForYouSection = remember(madeForYouItems, remoteMadeForYouSongs, madeForYouTitle) {
        AppleHomeSection(
            title = madeForYouTitle,
            items = madeForYouItems.ifEmpty { remoteMadeForYouSongs }
                .distinctBy(AppleHomeItem::stableId)
                .take(18),
        )
    }
    val lastFmSongsTitle = stringResource(R.string.apple_lastfm_discoveries)
    val lastFmSongsSection = remember(lastFmSongs, lastFmSongsTitle) {
        AppleHomeSection(
            title = lastFmSongsTitle,
            items = lastFmSongs.mapNotNull(Song::toAppleMadeForYouItem)
                .distinctBy(AppleHomeItem::stableId),
        )
    }
    val lastFmArtistsTitle = stringResource(R.string.lastfm_artist_recommendations)
    val lastFmArtistsSection = remember(lastFmArtists, lastFmArtistsTitle) {
        AppleHomeSection(
            title = lastFmArtistsTitle,
            items = lastFmArtists.mapNotNull(LastFmResolvedArtist::toAppleHomeItem)
                .distinctBy(AppleHomeItem::stableId),
        )
    }
    val tasteArtistsTitle = stringResource(R.string.artists_for_your_taste)
    val tasteArtistsSection = remember(tasteArtistItems, tasteArtistsTitle) {
        AppleHomeSection(
            title = tasteArtistsTitle,
            items = tasteArtistItems,
        )
    }
    val becauseYouListenedShelves = rememberBecauseYouListenedShelves(refreshGeneration)
    val relatedAlbumsTitle = stringResource(R.string.related_albums)
    val relatedAlbumSections = remember(sections, tasteAlbumItems, relatedAlbumsTitle) {
        val remoteAlbums = sections.filter { section ->
            val title = section.title.lowercase()
            "related album" in title || "albums for you" in title
        }.flatMap { section -> section.items.filter { it.kind == AppleHomeItemKind.Album } }
        (tasteAlbumItems + remoteAlbums)
            .distinctBy(AppleHomeItem::stableId)
            .takeIf(List<AppleHomeItem>::isNotEmpty)
            ?.let { listOf(AppleHomeSection(relatedAlbumsTitle, it)) }
            .orEmpty()
    }
    val playlistSections = sections
        .mapNotNull { section ->
            section.items.filter { item -> item.kind == AppleHomeItemKind.Playlist }
                .takeIf(List<AppleHomeItem>::isNotEmpty)
                ?.let { items -> AppleHomeSection(section.title, items) }
        }
    val remainingSections = sections
        .mapNotNull { section ->
            val title = section.title.lowercase()
            val isRelatedAlbumSection = "related album" in title || "albums for you" in title
            section.items.filterNot { item ->
                item.kind == AppleHomeItemKind.Playlist ||
                    (isRelatedAlbumSection && item.kind == AppleHomeItemKind.Album)
            }
                .takeIf(List<AppleHomeItem>::isNotEmpty)
                ?.let { items -> AppleHomeSection(section.title, items) }
        }
    val feedSections = playlistSections + remainingSections
    val midFeedIndex = feedSections.size / 2

    val screenBackground = Brush.verticalGradient(
        colors = listOf(
            colorPalette().accent.copy(alpha = 0.10f),
            colorPalette().background0,
            colorPalette().background0,
        ),
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                isRefreshing = true
                refreshGeneration++
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        if (isLoading && sections.isEmpty() && newReleases.isEmpty() &&
            recentlyPlayedItems.isEmpty() && onRepeatItems.isEmpty() &&
            madeForYouSection.items.isEmpty() && lastFmSongsSection.items.isEmpty() &&
            lastFmArtistsSection.items.isEmpty() && relatedAlbumSections.isEmpty() &&
            becauseYouListenedShelves.isEmpty()) {
            CircularProgressIndicator(
                color = colorPalette().accent,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(screenBackground),
                contentPadding = PaddingValues(top = 8.dp, bottom = Dimensions.bottomSpacer + 20.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                if (recentlyPlayedItems.isNotEmpty()) {
                    item(key = "apple-recently-played") {
                        val section = AppleHomeSection(
                            title = stringResource(R.string.apple_recently_played),
                            items = recentlyPlayedItems,
                        )
                        AppleHomeSectionRow(
                            section = section,
                            onItemClick = { item -> scope.launch { playSection(section, item) } },
                        )
                    }
                }
                if (onRepeatItems.isNotEmpty()) {
                    item(key = "apple-on-repeat") {
                        val section = AppleHomeSection(
                            title = stringResource(R.string.apple_on_repeat),
                            items = onRepeatItems,
                        )
                        AppleHomeSectionRow(
                            section = section,
                            onItemClick = { item -> scope.launch { playSection(section, item) } },
                        )
                    }
                }

                if (madeForYouSection.items.isNotEmpty()) {
                    item(key = "apple-made-for-you") {
                        AppleHomeSectionRow(
                            section = madeForYouSection,
                            featured = true,
                            onItemClick = { item ->
                                scope.launch { playSection(madeForYouSection, item) }
                            },
                        )
                    }
                }

                if (lastFmSongsSection.items.isNotEmpty()) {
                    item(key = "apple-lastfm-songs") {
                        AppleHomeSectionRow(
                            section = lastFmSongsSection,
                            onItemClick = { item -> scope.launch { playSection(lastFmSongsSection, item) } },
                        )
                    }
                }

                if (newReleases.isNotEmpty()) {
                    item(key = "apple-new-releases") {
                        AppleHomeSectionRow(
                            section = AppleHomeSection(
                                title = stringResource(R.string.new_albums),
                                items = newReleases,
                            ),
                            featured = true,
                            onItemClick = { item -> onAlbumClick(item.destinationId) },
                        )
                    }
                }
                if (showRewindBanner) {
                    item(key = "apple-rewind") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .height(80.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .shaderBackground(rewindShader)
                                .clickable { navController.navigate(NavRoutes.rewind.name) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.14f)),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "REWIND",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = today.year.toString(),
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                if (tasteArtistsSection.items.isNotEmpty()) {
                    item(key = "apple-taste-artists") {
                        AppleHomeSectionRow(
                            section = tasteArtistsSection,
                            onItemClick = { item -> onArtistClick(item.destinationId) },
                        )
                    }
                }

                if (lastFmArtistsSection.items.isNotEmpty()) {
                    item(key = "apple-lastfm-artists") {
                        AppleHomeSectionRow(
                            section = lastFmArtistsSection,
                            onItemClick = { item -> onArtistClick(item.destinationId) },
                        )
                    }
                }

                items(
                    items = relatedAlbumSections,
                    key = { section -> "apple-related-albums:${section.items.first().stableId}" },
                ) { section ->
                    AppleHomeSectionRow(
                        section = section,
                        onItemClick = { item -> onAlbumClick(item.destinationId) },
                    )
                }
                items(
                    items = becauseYouListenedShelves,
                    key = { shelf -> "apple-because:${shelf.seed.id}" },
                ) { shelf ->
                    BecauseYouListenedShelfRow(shelf = shelf, navController = navController) { selected ->
                        val queue = shelf.songs
                            .filterNot { BlockedArtists.blocksSong(it) }
                            .map { it.asMediaItem }
                        val index = queue.indexOfFirst { it.mediaId == selected.id }
                            .takeIf { it >= 0 } ?: 0
                        if (queue.isNotEmpty()) {
                            binder?.stopRadio()
                            binder?.player?.forcePlayAtIndex(queue, index)
                        }
                    }
                }

                items(
                    items = feedSections.take(midFeedIndex),
                    key = { section -> "apple-feed:${section.title}:${section.items.first().stableId}" },
                ) { section ->
                    AppleHomeSectionRow(
                        section = section,
                        onItemClick = { item ->
                            when (item.kind) {
                                AppleHomeItemKind.Song -> scope.launch { playSection(section, item) }
                                AppleHomeItemKind.Album -> onAlbumClick(item.destinationId)
                                AppleHomeItemKind.Artist -> onArtistClick(item.destinationId)
                                AppleHomeItemKind.Playlist -> onPlaylistClick(item.destinationId)
                            }
                        },
                    )
                }

                if (homeNotice != null && (hasNewUpdate || homeNotice.show) &&
                    (hasNewUpdate || (homeNotice.showText &&
                        (homeNotice.title.isNotBlank() || homeNotice.contents.isNotBlank())))
                ) {
                    item(key = "apple-home-notice") {
                        GlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clickable(enabled = hasNewUpdate) {
                                    navController.currentBackStackEntry
                                        ?.savedStateHandle
                                        ?.set("settings_tab_index", 8)
                                    navController.navigate(NavRoutes.settings.name)
                                },
                            cornerRadius = 16.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(if (hasNewUpdate) 8.dp else 2.dp),
                            ) {
                                if (hasNewUpdate) {
                                    Image(
                                        painter = painterResource(R.drawable.critical_update_cubic),
                                        contentDescription = stringResource(R.string.critical_update_artwork),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Text(
                                        text = stringResource(R.string.critical_fixes_ready),
                                        color = colorPalette().text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.update_versions,
                                            homeNotice.version,
                                            BuildConfig.VERSION_NAME,
                                        ),
                                        color = colorPalette().textSecondary,
                                        fontSize = 12.sp,
                                    )
                                    Text(
                                        text = stringResource(R.string.update_now),
                                        color = colorPalette().accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                } else {
                                    if (homeNotice.title.isNotBlank()) {
                                        Text(
                                            text = homeNotice.title,
                                            color = colorPalette().text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (homeNotice.contents.isNotBlank()) {
                                        Text(
                                            text = homeNotice.contents,
                                            color = colorPalette().textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(
                    items = feedSections.drop(midFeedIndex),
                    key = { section -> "apple-feed:${section.title}:${section.items.first().stableId}" },
                ) { section ->
                    AppleHomeSectionRow(
                        section = section,
                        onItemClick = { item ->
                            when (item.kind) {
                                AppleHomeItemKind.Song -> scope.launch { playSection(section, item) }
                                AppleHomeItemKind.Album -> onAlbumClick(item.destinationId)
                                AppleHomeItemKind.Artist -> onArtistClick(item.destinationId)
                                AppleHomeItemKind.Playlist -> onPlaylistClick(item.destinationId)
                            }
                        },
                    )
                }

                if (sections.isEmpty() && newReleases.isEmpty() &&
                    recentlyPlayedItems.isEmpty() && onRepeatItems.isEmpty() &&
                    madeForYouSection.items.isEmpty() && lastFmSongsSection.items.isEmpty() &&
                    lastFmArtistsSection.items.isEmpty() && relatedAlbumSections.isEmpty() &&
                    becauseYouListenedShelves.isEmpty()) {
                    item(key = "apple-empty") {
                        GlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.page_not_been_loaded),
                                color = colorPalette().textSecondary,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 40.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A frosted, translucent surface: soft gradient fill + a hairline highlight border
 * that catches light along the top edge, plus a diffuse shadow. This is what stands
 * in for real backdrop-blur "glass" without needing a blur-behind renderer.
 */
@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colorPalette().background1.copy(alpha = 0.55f),
                        colorPalette().background2.copy(alpha = 0.35f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.02f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(0f, 220f),
                ),
                shape = shape,
            ),
    ) {
        content()
    }
}

@Composable
private fun AppleHomeSectionRow(
    section: AppleHomeSection,
    onItemClick: (AppleHomeItem) -> Unit,
    featured: Boolean = false,
) {
    val blockedArtists by BlockedArtists.entries.collectAsState()
    val blockedSongs by BlockedArtists.songs.collectAsState()
    val visibleItems = remember(section.items, blockedArtists, blockedSongs) {
        section.items.filterNot { item ->
            BlockedArtists.blocksHomeItem(
                type = item.kind.name,
                title = item.title,
                artistsText = item.subtitle,
                songId = item.mediaItem?.mediaId.orEmpty(),
                artistId = item.destinationId,
                artistSnapshot = blockedArtists,
                songSnapshot = blockedSongs,
            )
        }
    }
    if (visibleItems.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colorPalette().accent,
                                colorPalette().accent.copy(alpha = 0.3f),
                            ),
                        ),
                    ),
            )
            Text(
                text = section.title,
                color = colorPalette().text,
                fontSize = if (featured) 24.sp else 21.sp,
                lineHeight = if (featured) 28.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(
                items = visibleItems.take(18),
                key = AppleHomeItem::stableId,
            ) { item ->
                AppleHomeTile(item = item, featured = featured, onClick = { onItemClick(item) })
            }
        }
    }
}

@Composable
private fun AppleHomeTile(
    item: AppleHomeItem,
    onClick: () -> Unit,
    featured: Boolean = false,
) {
    val tileSize = if (featured) 176.dp else 156.dp
    val imageShape = if (item.kind == AppleHomeItemKind.Artist) CircleShape else RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .width(tileSize)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(tileSize)
                .shadow(
                    elevation = 10.dp,
                    shape = imageShape,
                    ambientColor = Color.Black.copy(alpha = 0.30f),
                    spotColor = Color.Black.copy(alpha = 0.40f),
                )
                .clip(imageShape)
                .background(colorPalette().background2)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                    ),
                    shape = imageShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (item.thumbnailUrl.isNotBlank()) {
                Image(
                    painter = ImageCacheFactory.Painter(item.thumbnailUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // subtle bottom scrim so a play affordance / future badges stay legible
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.18f).compositeOver(Color.Transparent),
                                ),
                                startY = 0f,
                            ),
                        ),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    colorPalette().accent.copy(alpha = 0.35f),
                                    colorPalette().background2,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item.title.firstOrNull()?.uppercase().orEmpty(),
                        color = colorPalette().text,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = colorPalette().text,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    color = colorPalette().textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
