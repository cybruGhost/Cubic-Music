package app.kreate.android.themed.rimusic.screen.home

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import app.kreate.android.R
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.relatedSongs
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.EXPLICIT_PREFIX
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.BuiltInPlaylist
import app.it.fast4x.rimusic.enums.DurationInMinutes
import app.it.fast4x.rimusic.enums.MaxTopPlaylistItems
import app.it.fast4x.rimusic.enums.RecommendationsNumber
import app.it.fast4x.rimusic.enums.SongSortBy
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.DownloadedMediaMetadata
import app.it.fast4x.rimusic.service.modern.LOCAL_KEY_PREFIX
import app.it.fast4x.rimusic.service.modern.isLocal
import app.it.fast4x.rimusic.thumbnailShape
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.ui.components.SwipeablePlaylistItem
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Button
import app.it.fast4x.rimusic.ui.items.SongItemPlaceholder
import app.it.fast4x.rimusic.ui.screens.settings.isYouTubeSyncEnabled
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.ui.styling.onOverlay
import app.it.fast4x.rimusic.ui.styling.overlay
import app.it.fast4x.rimusic.utils.MaxTopPlaylistItemsKey
import app.it.fast4x.rimusic.utils.Preference
import app.it.fast4x.rimusic.utils.Preference.HOME_SONGS_SORT_BY
import app.it.fast4x.rimusic.utils.Preference.HOME_SONGS_SORT_ORDER
import app.it.fast4x.rimusic.utils.addNext
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.center
import app.it.fast4x.rimusic.utils.color
import app.it.fast4x.rimusic.utils.durationTextToMillis
import app.it.fast4x.rimusic.utils.enqueue
import app.it.fast4x.rimusic.utils.excludeSongsWithDurationLimitKey
import app.it.fast4x.rimusic.utils.forcePlayAtIndex
import app.it.fast4x.rimusic.utils.includeLocalSongsKey
import app.it.fast4x.rimusic.utils.isDownloadedSong
import app.it.fast4x.rimusic.utils.manageDownload
import app.it.fast4x.rimusic.utils.parentalControlEnabledKey
import app.it.fast4x.rimusic.utils.PlaybackContextStore
import app.it.fast4x.rimusic.utils.recommendationsNumberKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.semiBold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import app.kreate.android.me.knighthat.component.SongItem
import app.kreate.android.me.knighthat.component.Sort
import app.kreate.android.me.knighthat.component.song.PeriodSelector
import app.kreate.android.me.knighthat.component.tab.DeleteAllDownloadedSongsDialog
import app.kreate.android.me.knighthat.component.tab.DownloadAllSongsDialog
import app.kreate.android.me.knighthat.component.tab.ExportSongsToCSVDialog
import app.kreate.android.me.knighthat.component.tab.HiddenSongs
import app.kreate.android.me.knighthat.component.tab.ItemSelector
import app.kreate.android.me.knighthat.component.tab.Search
import app.kreate.android.me.knighthat.database.ext.FormatWithSong
import app.kreate.android.themed.rimusic.component.AlphabetIndexBar
import app.kreate.android.themed.rimusic.component.buildSongAlphabetIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

private val homeSongsSnapshots = ConcurrentHashMap<BuiltInPlaylist, List<Song>>()

@UnstableApi
@ExperimentalFoundationApi
@Composable
fun HomeSongs(
    navController: NavController,
    builtInPlaylist: BuiltInPlaylist,
    lazyListState: LazyListState,
    itemSelector: ItemSelector<Song>,
    search: Search,
    buttons: MutableList<Button>,
    itemsOnDisplay: MutableList<Song>,
    getSongs: () -> List<Song>,
    onRecommendationCountChange: (Int) -> Unit = {},
    onRecommendationsLoadingChange: (Boolean) -> Unit = {},
    isRecommendationEnabled: Boolean = false,
) {
    // Essentials
    val binder = LocalPlayerServiceBinder.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    //<editor-fold defaultstate="collapsed" desc="Settings">
    val parentalControlEnabled by rememberPreference( parentalControlEnabledKey, false )
    val maxTopPlaylistItems by rememberPreference( MaxTopPlaylistItemsKey, MaxTopPlaylistItems.`10` )
    val includeLocalSongs by rememberPreference( includeLocalSongsKey, true )
    val excludeSongWithDurationLimit by rememberPreference( excludeSongsWithDurationLimitKey, DurationInMinutes.Disabled )
    val customDownloadUri by rememberPreference(MyDownloadHelper.CUSTOM_DOWNLOAD_URI_KEY, "")
    //</editor-fold>

    var items by remember(builtInPlaylist) {
        mutableStateOf(homeSongsSnapshots[builtInPlaylist].orEmpty())
    }
    var alphabetIndex by remember(builtInPlaylist) {
        mutableStateOf<Map<Char, Int>>(emptyMap())
    }
    var customFolderSongs by remember { mutableStateOf(emptyList<Song>()) }
    var ytmFavoritesSynced by remember { mutableStateOf(false) }

    val songSort = Sort ( HOME_SONGS_SORT_BY, HOME_SONGS_SORT_ORDER )
    val topPlaylists = PeriodSelector( Preference.HOME_SONGS_TOP_PLAYLIST_PERIOD )
    val hiddenSongs = HiddenSongs()
    val exportDialog = ExportSongsToCSVDialog(
        playlistName = builtInPlaylist.text,
        songs = getSongs
    )
    val downloadAllDialog = DownloadAllSongsDialog(
        getSongs = getSongs,
        redownloadExisting = builtInPlaylist == BuiltInPlaylist.CorruptDownloads,
        titleId = if (builtInPlaylist == BuiltInPlaylist.CorruptDownloads) {
            R.string.do_you_really_want_to_redownload_corrupt
        } else {
            R.string.do_you_really_want_to_download_all
        },
        menuTitleId = if (builtInPlaylist == BuiltInPlaylist.CorruptDownloads) {
            R.string.redownload_all_corrupt_songs
        } else {
            R.string.download
        },
        messageTitleId = if (builtInPlaylist == BuiltInPlaylist.CorruptDownloads) {
            R.string.redownload_all_corrupt_songs
        } else {
            R.string.info_download_all_songs
        }
    )
    val deleteDownloadsDialog = DeleteAllDownloadedSongsDialog( getSongs )

    /**
     * This variable tells [LazyColumn] to render [SongItemPlaceholder]
     * instead of [SongItem] queried from the database.
     *
     * This indication also tells user that songs are being loaded
     * and not it's definitely not freezing up.
     *
     * > This variable should **_NOT_** be set to `false` while inside **first** phrase,
     * and should **_NOT_** be set to `true` while in **second** phrase.
     */
    var isLoading by remember(builtInPlaylist) {
        mutableStateOf(!homeSongsSnapshots.containsKey(builtInPlaylist))
    }
    var loadedPlaylist by remember(builtInPlaylist) {
        mutableStateOf(homeSongsSnapshots[builtInPlaylist]?.let { builtInPlaylist })
    }

    LaunchedEffect(customDownloadUri) {
        customFolderSongs = emptyList()
        if (customDownloadUri.isBlank()) return@LaunchedEffect

        customFolderSongs = loadCustomDownloadFolderSongs(context, customDownloadUri)
    }

    //<editor-fold defaultstate="collapsed" desc="Smart recommendation state">
    val recommendationsNumber by rememberPreference( recommendationsNumberKey, RecommendationsNumber.Adaptive )
    var relatedSongs by remember { mutableStateOf(emptyList<Song>()) }
    var relatedSongsPositions by remember { mutableStateOf(emptyMap<Song, Int>()) }
    var isRecommendationsLoading by remember { mutableStateOf(false) }
    //</editor-fold>

    LaunchedEffect(builtInPlaylist) {
        if (builtInPlaylist == BuiltInPlaylist.Favorites && isYouTubeSyncEnabled() && !ytmFavoritesSynced) {
            app.it.fast4x.rimusic.utils.requestYtmLikedSongsSync { synced ->
                if (synced) ytmFavoritesSynced = true
            }
        }
    }

    val homeDownloadStates by MyDownloadHelper.downloads.collectAsState()
    val downloadRevision = remember(builtInPlaylist, homeDownloadStates) {
        when (builtInPlaylist) {
            BuiltInPlaylist.Downloaded -> {
                // Progress changes do not change which completed songs belong here.
                homeDownloadStates.values.asSequence()
                    .filter { it.state == Download.STATE_COMPLETED }
                    .map { it.request.id }
                    .sorted()
                    .toList()
                    .hashCode()
            }
            BuiltInPlaylist.CorruptDownloads -> homeDownloadStates.hashCode()
            else -> 0
        }
    }
    val customFolderRevision = if (builtInPlaylist == BuiltInPlaylist.Downloaded) {
        customFolderSongs.hashCode()
    } else {
        0
    }
    val songPlayCounts by remember(builtInPlaylist, topPlaylists.period, maxTopPlaylistItems) {
        if (builtInPlaylist == BuiltInPlaylist.Top) {
            Database.eventTable.findSongListeningStatsBetween(
                from = topPlaylists.period.timeStampInMillis(),
                limit = maxTopPlaylistItems.toInt()
            ).map { stats -> stats.associate { it.song.id to it.playCount } }
        } else {
            flowOf(emptyMap<String, Long>())
        }
    }.collectAsState(emptyMap(), Dispatchers.IO)

    // This phrase loads all songs across types into [items]
    // No filtration applied to this stage, only sort
    LaunchedEffect(
        builtInPlaylist,
        topPlaylists.period,
        songSort.sortBy,
        songSort.sortOrder,
        hiddenSongs.isFirstIcon,
        includeLocalSongs,
        excludeSongWithDurationLimit,
        maxTopPlaylistItems,
        customFolderRevision,
        downloadRevision,
    ) {
        val playlistChanged = loadedPlaylist != builtInPlaylist
        if (playlistChanged && !homeSongsSnapshots.containsKey(builtInPlaylist)) {
            items = emptyList()
            itemsOnDisplay.clear()
        }
        isLoading = playlistChanged && !homeSongsSnapshots.containsKey(builtInPlaylist)

        val retrievedSongs = when( builtInPlaylist ) {
            BuiltInPlaylist.All -> Database.songTable
                                           .sortAll( songSort.sortBy, songSort.sortOrder, excludeHidden = hiddenSongs.isHiddenExcluded() )
                                           .map { list ->
                                               // Include local songs if enabled
                                               list.fastFilter {
                                                   includeLocalSongs || !it.id.startsWith( LOCAL_KEY_PREFIX, true )
                                               }
                                           }

            BuiltInPlaylist.Downloaded -> {
                val customFolderSongsSnapshot = customFolderSongs
                val hasVisibleSongs = items.isNotEmpty()
                flow {
                    // Initialize/read the local download index away from the UI thread.
                    MyDownloadHelper.getDownloadManager(context.applicationContext)
                    MyDownloadHelper.getDownloads()
                    MyDownloadHelper.refreshDownloadedArtwork(context.applicationContext)

                    val completedDownloads = MyDownloadHelper.downloads.value.values
                        .filter { download -> download.state == Download.STATE_COMPLETED }
                    // The download manager's map iteration order is not chronological. Use its
                    // completion/update timestamp for Date Added, then keep that order when the
                    // richer Room rows are substituted below.
                    val downloadsForDisplay = if (songSort.sortBy == SongSortBy.DateAdded) {
                        songSort.sortOrder.applyTo(completedDownloads.sortedBy { it.updateTimeMs })
                    } else {
                        completedDownloads
                    }
                    val metadataRows = (downloadsForDisplay.map(Download::asFallbackSong) + customFolderSongsSnapshot)
                        .distinctBy(Song::id)

                    // Render persisted download metadata immediately, then replace it with
                    // richer database rows once the targeted query completes.
                    if (!hasVisibleSongs) {
                        emit(metadataRows.sortedForHome(songSort.sortBy, songSort.sortOrder))
                    }

                    // The completed local index is the Downloads list source of truth.
                    // A per-song integrity scan here can block on cache/DB work for
                    // every row and then remove rows after they have appeared.
                    val downloadIds = downloadsForDisplay.map { it.request.id }.distinct()
                    val songFlows = downloadIds.chunked(400).map(Database.songTable::findByIds)

                    if (songFlows.isEmpty()) {
                        emit(customFolderSongsSnapshot.sortedForHome(songSort.sortBy, songSort.sortOrder))
                    } else {
                        emitAll(
                            combine(songFlows) { rowChunks ->
                                val songsById = rowChunks.flatMap { rows -> rows }.associateBy(Song::id)
                                val indexedSongs = downloadsForDisplay.map { download ->
                                    songsById[download.request.id] ?: download.asFallbackSong()
                                }
                                // This is a read path. Writing fallback rows from a
                                // reactive query can trigger another query emission and
                                // repeatedly rebuild the visible list while it is scrolled.
                                (indexedSongs + customFolderSongsSnapshot)
                                    .distinctBy(Song::id)
                                    .sortedForHome(songSort.sortBy, songSort.sortOrder)
                            }
                        )
                    }
                }
            }

            BuiltInPlaylist.CorruptDownloads -> {
                val corruptDownloaded: Set<String> = MyDownloadHelper.getCorruptDownloadedSongIds()
                Database.songTable
                    .sortAll(songSort.sortBy, songSort.sortOrder)
                    .map { list ->
                        list.fastFilter { it.id in corruptDownloaded }
                            .sortedForHome(songSort.sortBy, songSort.sortOrder)
                    }
            }

            BuiltInPlaylist.Offline -> Database.formatTable
                                               .sortAllWithSongs( songSort.sortBy, songSort.sortOrder, excludeHidden = hiddenSongs.isHiddenExcluded() )
                                               .map { list ->
                                                   list.fastFilter {
                                                        val hasAnyCachedSpan = runCatching {
                                                            binder?.cache?.getCachedSpans(it.song.id)?.isNotEmpty() == true
                                                        }.getOrDefault(false)
                                                        val contentLength = it.format.contentLength
                                                        hasAnyCachedSpan || (
                                                            contentLength != null &&
                                                                binder?.cache?.isCached( it.song.id, 0, contentLength ) == true
                                                            )
                                                    }.map( FormatWithSong::song )
                                               }

            BuiltInPlaylist.Favorites -> Database.songTable.sortFavorites( songSort.sortBy, songSort.sortOrder )

            BuiltInPlaylist.Top -> Database.eventTable
                                           .findSongsMostPlayedBetween(
                                               from = topPlaylists.period.timeStampInMillis(),
                                               limit = maxTopPlaylistItems.toInt()
                                           )
                                           .map { list ->
                                               // Exclude songs with duration higher than what [excludeSongWithDurationLimit] is
                                               list.fastFilter { song ->
                                                   excludeSongWithDurationLimit == DurationInMinutes.Disabled
                                                           || song.durationText
                                                                  ?.let { durationTextToMillis(it) < excludeSongWithDurationLimit.asMillis } == true
                                               }
                                           }

            BuiltInPlaylist.OnDevice -> flowOf( emptyList() )
            BuiltInPlaylist.Blocked -> flowOf( emptyList() )
        }

        try {
            retrievedSongs.flowOn(Dispatchers.IO)
                .distinctUntilChanged()
                .collect { songs ->
                    homeSongsSnapshots[builtInPlaylist] = songs
                    items = songs
                    loadedPlaylist = builtInPlaylist
                    isLoading = false
                }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            isLoading = false
            Timber.e(error, "Failed to load Songs tab filter=%s", builtInPlaylist)
        }
    }

    LaunchedEffect(builtInPlaylist, isRecommendationEnabled, items) {
        val localOnlyPlaylist = builtInPlaylist == BuiltInPlaylist.Downloaded ||
            builtInPlaylist == BuiltInPlaylist.Offline ||
            builtInPlaylist == BuiltInPlaylist.CorruptDownloads ||
            builtInPlaylist == BuiltInPlaylist.OnDevice
        if (!isRecommendationEnabled || items.isEmpty() || localOnlyPlaylist) {
            relatedSongs = emptyList()
            isRecommendationsLoading = false
            onRecommendationsLoadingChange(false)
            return@LaunchedEffect
        }

        // If we already have recommendations and the list size hasn't changed significantly,
        // we don't recalculate to avoid unnecessary recalculations during playback
        if (relatedSongs.isNotEmpty() && 
            relatedSongs.size >= recommendationsNumber.calculateAdaptiveRecommendations(items.size) * 0.8) {
            return@LaunchedEffect
        }

        isRecommendationsLoading = true
        onRecommendationsLoadingChange(true)

        val targetRecommendations = recommendationsNumber.calculateAdaptiveRecommendations(items.size)
        val allRelatedSongs = mutableListOf<Song>()
        val existingSongIds = items.map { it.id }.toSet()

        val numberOfRequests = when {
            items.size <= 100 -> 1
            items.size <= 500 -> 3
            items.size <= 1000 -> 5
            items.size <= 2000 -> 8
            else -> 10
        }

        val seedSongs = items.shuffled().take(numberOfRequests)

        for (seedSong in seedSongs) {
            try {
                val requestBody = NextBody(videoId = seedSong.id)
                val relatedSongsResult = Innertube.relatedSongs(requestBody)?.getOrNull()

                relatedSongsResult?.songs?.forEach { songItem ->
                    songItem.info?.let { info ->
                        info.endpoint?.videoId?.let { videoId ->
                            if (!existingSongIds.contains(videoId)) {
                                val prefix = if (songItem.explicit) EXPLICIT_PREFIX else ""
                                val song = Song(
                                    id = "$prefix$videoId",
                                    title = info.name!!,
                                    artistsText = songItem.authors?.joinToString { author -> author.name ?: "" },
                                    durationText = songItem.durationText,
                                    thumbnailUrl = songItem.thumbnail?.url
                                )

                                if (!allRelatedSongs.any { it.id == song.id }) {
                                    allRelatedSongs.add(song)
                                }
                            }
                        }
                    }
                }

                if (numberOfRequests > 1) delay(200L)

            } catch (e: Exception) {
                continue
            }
        }

        relatedSongs = allRelatedSongs.take(targetRecommendations)
        
        // Assign stable positions to recommendations
        val newPositions = relatedSongs.associate { song ->
            song to (0..items.size).random()
        }
        relatedSongsPositions = newPositions
        
        isRecommendationsLoading = false
        onRecommendationsLoadingChange(false)
    }

    LaunchedEffect(items, search.inputValue, isRecommendationEnabled, relatedSongsPositions, parentalControlEnabled) {
        val query = search.inputValue
        val (filteredItems, newAlphabetIndex) = withContext(Dispatchers.Default) {
            val mergedItems = if (isRecommendationEnabled) {
                items.toMutableList().apply {
                    relatedSongsPositions.forEach { (song, position) ->
                        add(position.coerceIn(0, size), song)
                    }
                }
            } else {
                items
            }
            val seenIds = HashSet<String>(mergedItems.size)
            val filtered = ArrayList<Song>(mergedItems.size)
            val hasQuery = query.isNotBlank()
            for (song in mergedItems) {
                if (!seenIds.add(song.id)) continue
                if (parentalControlEnabled && song.title.startsWith(EXPLICIT_PREFIX, true)) continue
                if (hasQuery &&
                    !song.cleanTitle().contains(query, true) &&
                    !song.cleanArtistsText().contains(query, true)
                ) continue
                filtered.add(song)
            }
            filtered to if (!hasQuery && filtered.size >= 20) {
                buildSongAlphabetIndex(filtered)
            } else {
                emptyMap()
            }
        }
        alphabetIndex = newAlphabetIndex

        // The All tab can contain ten thousand rows. Searching SnapshotStateList
        // for every row was quadratic. Replace wholesale for All and for a large
        // tab switch; keep the fine-grained diff for normal Downloads updates.
        if (builtInPlaylist == BuiltInPlaylist.All ||
            (itemsOnDisplay.size > 2_000 && filteredItems.size < itemsOnDisplay.size / 2)
        ) {
            val sameOrder = itemsOnDisplay.size == filteredItems.size &&
                filteredItems.indices.all { itemsOnDisplay[it].id == filteredItems[it].id }
            if (sameOrder) {
                filteredItems.forEachIndexed { index, song ->
                    if (itemsOnDisplay[index] != song) itemsOnDisplay[index] = song
                }
            } else {
                itemsOnDisplay.clear()
                itemsOnDisplay.addAll(filteredItems)
            }
            return@LaunchedEffect
        }

        // Keep existing lazy-list items in place when a downloaded song's database
        // metadata/play count changes. Clearing and reinserting every row made the
        // whole screen animate and disturbed the user's scroll position.
        val targetIds = filteredItems.mapTo(HashSet<String>(filteredItems.size)) { it.id }
        for (index in itemsOnDisplay.lastIndex downTo 0) {
            if (itemsOnDisplay[index].id !in targetIds) itemsOnDisplay.removeAt(index)
        }
        filteredItems.forEachIndexed { index, song ->
            val existingIndex = if (itemsOnDisplay.getOrNull(index)?.id == song.id) {
                index
            } else {
                itemsOnDisplay.indexOfFirst { it.id == song.id }
            }
            when {
                existingIndex < 0 -> itemsOnDisplay.add(index, song)
                existingIndex != index -> {
                    itemsOnDisplay.removeAt(existingIndex)
                    itemsOnDisplay.add(index, song)
                }
                itemsOnDisplay[index] != song -> itemsOnDisplay[index] = song
            }
        }
    }

    LaunchedEffect( relatedSongs.size, isRecommendationEnabled ) {
        if (isRecommendationEnabled) {
            onRecommendationCountChange(relatedSongs.size)
        } else {
            onRecommendationCountChange(0)
        }
    }

    LaunchedEffect( builtInPlaylist ) {
        val firstButton = if( builtInPlaylist == BuiltInPlaylist.Top ) topPlaylists else songSort
        buttons.removeAll { it === songSort || it === topPlaylists || it === downloadAllDialog || it === deleteDownloadsDialog || it === exportDialog }
        buttons.add( 0, firstButton )
        buttons.add( minOf(3, buttons.size), downloadAllDialog )
        if (builtInPlaylist != BuiltInPlaylist.CorruptDownloads) {
            buttons.add( minOf(4, buttons.size), deleteDownloadsDialog )
        }
        if( exportDialog !in buttons ) buttons.add( exportDialog )
    }

    //<editor-fold defaultstate="collapsed" desc="Dialog Renders">
    exportDialog.Render()
    downloadAllDialog.Render()
    deleteDownloadsDialog.Render()
    //</editor-fold>

    val bulkDownloadIds by MyDownloadHelper.bulkDownloadIds.collectAsState()
    val downloadProgresses by MyDownloadHelper.progresses.collectAsState()
    val downloadStates = homeDownloadStates

    val visibleBulkDownloadSongs = remember(items, bulkDownloadIds, downloadStates) {
        if (bulkDownloadIds.isEmpty()) {
            emptyList()
        } else {
            val songsById = items.associateBy { it.id }
            bulkDownloadIds.mapNotNull { id ->
                songsById[id]?.takeIf { song ->
                    downloadStates[song.id]?.state in setOf(
                        Download.STATE_DOWNLOADING,
                        Download.STATE_QUEUED,
                        Download.STATE_RESTARTING
                    ) || MyDownloadHelper.isSongDownloaded(song.id)
                }
            }
        }
    }
    val listHeaderOffset = if (visibleBulkDownloadSongs.isNotEmpty()) 1 else 0

    Box(
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxSize()
    ) {
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(
                end = 34.dp,
                bottom = Dimensions.bottomSpacer
            ),
            modifier = Modifier.fillMaxSize()
        ) {
        if (visibleBulkDownloadSongs.isNotEmpty()) {
            val total = visibleBulkDownloadSongs.size
            val completed = visibleBulkDownloadSongs.count { song ->
                MyDownloadHelper.isSongDownloaded(song.id)
            }
            val active = visibleBulkDownloadSongs.count { song ->
                downloadStates[song.id]?.state in setOf(
                    Download.STATE_DOWNLOADING,
                    Download.STATE_QUEUED,
                    Download.STATE_RESTARTING
                )
            }
            val progress = (
                visibleBulkDownloadSongs.sumOf { song ->
                    when (downloadStates[song.id]?.state) {
                        Download.STATE_COMPLETED -> if (MyDownloadHelper.isSongDownloaded(song.id)) 1.0 else 0.0
                        Download.STATE_DOWNLOADING -> downloadProgresses[song.id]?.toDouble() ?: 0.0
                        else -> 0.0
                    }
                }.toFloat() / total.toFloat()
                ).coerceIn(0f, 1f)

            item(key = "bulk_download_progress") {
                Surface(
                    color = colorPalette().background1,
                    shape = thumbnailShape(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        BasicText(
                            text = context.getString(R.string.download_all_progress_title, completed, total),
                            style = typography().xs.semiBold,
                            maxLines = 1
                        )
                        BasicText(
                            text = context.getString(R.string.download_all_progress_subtitle, active),
                            style = typography().xxs.color(colorPalette().textSecondary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            color = colorPalette().accent,
                            trackColor = colorPalette().background3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        visibleBulkDownloadSongs
                            .firstOrNull { song ->
                                downloadStates[song.id]?.state in setOf(
                                    Download.STATE_DOWNLOADING,
                                    Download.STATE_QUEUED,
                                    Download.STATE_RESTARTING
                                )
                            }
                            ?.let { activeSong ->
                                BasicText(
                                    text = context.getString(
                                        R.string.download_all_progress_current_song,
                                        activeSong.title
                                    ),
                                    style = typography().xxs.color(colorPalette().text),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                    }
                }
            }
        }

        if (isLoading && itemsOnDisplay.isEmpty())
            items(
                count = 20,
                key = { it }
            ) { SongItemPlaceholder() }

        itemsIndexed(
            items = itemsOnDisplay,
            key = { index, song -> song.id.ifBlank { "home_song_$index" } }
        ) { index, song ->
            val mediaItem = song.asMediaItem

            val isLocal by remember { derivedStateOf { mediaItem.isLocal } }
            val isDownloaded = isLocal || if (builtInPlaylist == BuiltInPlaylist.Downloaded) {
                downloadStates[mediaItem.mediaId]?.state == Download.STATE_COMPLETED
            } else {
                isDownloadedSong(mediaItem.mediaId)
            }

            SwipeablePlaylistItem(
                mediaItem = mediaItem,
                onPlayNext = { binder?.player?.addNext( mediaItem ) },
                onDownload = {
                    if( builtInPlaylist != BuiltInPlaylist.OnDevice ) {
                        binder?.cache?.removeResource(mediaItem.mediaId)
                        Database.asyncTransaction {
                            formatTable.updateContentLengthOf( mediaItem.mediaId )
                        }
                        if ( !isLocal )
                            manageDownload(
                                context = context,
                                mediaItem = mediaItem,
                                downloadState = isDownloaded
                            )
                    }
                },
                onEnqueue = {
                    binder?.player?.enqueue(mediaItem)
                }
            ) {
                val isRecommended = song in relatedSongs

                SongItem(
                    song = song,
                    itemSelector = itemSelector,
                    navController = navController,
                    isRecommended = isRecommended,
                    modifier = if (builtInPlaylist == BuiltInPlaylist.Downloaded) Modifier else Modifier.animateItem(),
                    trailingContent = if (builtInPlaylist == BuiltInPlaylist.Top) {
                        {
                            BasicText(
                                text = context.getString(
                                    R.string.rewind_card_song_plays_meta,
                                    songPlayCounts[song.id] ?: 0L
                                ),
                                style = typography().xxs.semiBold.color(colorPalette().textSecondary),
                                maxLines = 1
                            )
                        }
                    } else null,
                    thumbnailOverlay = {
                        if ( songSort.sortBy == SongSortBy.PlayTime || builtInPlaylist == BuiltInPlaylist.Top ) {
                            var text = song.formattedTotalPlayTime
                            var typography = typography().xxs
                            var alignment = Alignment.BottomCenter

                            if( builtInPlaylist == BuiltInPlaylist.Top ) {
                                text = (index + 1).toString()
                                typography = typography().m
                                alignment = Alignment.Center
                            }

                            BasicText(
                                text = text,
                                style = typography.semiBold.center.color(colorPalette().onOverlay),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .align(alignment)
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                colorPalette().overlay
                                            )
                                        ),
                                        shape = thumbnailShape()
                                    )
                            )
                        }
                    },
                    onClick = {
                        search.hideIfEmpty()
                        binder?.let { activeBinder ->
                            val mediaItems = itemsOnDisplay.fastMap(Song::asMediaItem)
                            PlaybackContextStore.set(context.getString(R.string.playing_from_format, context.resources.getString(builtInPlaylist.textId)))
                            if (builtInPlaylist == BuiltInPlaylist.Downloaded) {
                                activeBinder.playFromDownloads(mediaItems, song.id)
                            } else {
                                activeBinder.stopRadio()
                                activeBinder.player.forcePlayAtIndex(mediaItems, mediaItems.indexOfFirst { it.mediaId == song.id })
                            }
                        }
                    }
                )
            }

        }
        }

        if (!isLoading && search.inputValue.isBlank() && alphabetIndex.size > 1 && itemsOnDisplay.size >= 20) {
            AlphabetIndexBar(
                alphabetIndex = alphabetIndex,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) { letter ->
                alphabetIndex[letter]?.let { songIndex ->
                    coroutineScope.launch {
                        lazyListState.animateScrollToItem(songIndex + listHeaderOffset)
                    }
                }
            }
        }
    }
}

private fun Download.asFallbackSong(): Song {
    return DownloadedMediaMetadata.decode(request.id, request.data)
}

private suspend fun loadCustomDownloadFolderSongs(
    context: android.content.Context,
    treeUriString: String,
): List<Song> = kotlinx.coroutines.withContext(Dispatchers.IO) {
    if (treeUriString.isBlank()) return@withContext emptyList()

    val root = DocumentFile.fromTreeUri(context, Uri.parse(treeUriString)) ?: return@withContext emptyList()
    root.walkAudioFiles().mapNotNull { file ->
        val fileUri = file.uri
        val fileName = file.name?.substringBeforeLast(".").orEmpty()
        if (file.length() < 1024L * 256L) return@mapNotNull null
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, fileUri)
            val metadataTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
            val metadataArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?.takeUnless { it.equals("unknown", ignoreCase = true) || it.equals("<unknown>", ignoreCase = true) }
            val filenameParts = splitArtistTitle(fileName)
            val title = metadataTitle ?: filenameParts?.second ?: fileName
            val artist = metadataArtist ?: filenameParts?.first
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 5_000L }
                ?: return@runCatching null
            Song(
                id = fileUri.toString(),
                title = title.ifBlank { file.name ?: fileUri.lastPathSegment.orEmpty() },
                artistsText = artist,
                durationText = durationMs.toDurationText(),
                thumbnailUrl = null
            )
        }.getOrNull().also {
            runCatching { retriever.release() }
        }
    }.distinctBy(Song::id)
}

private fun DocumentFile.walkAudioFiles(): List<DocumentFile> {
    if (!exists()) return emptyList()
    if (isFile) return listOfNotNull(takeIf { it.isPlayableAudioFile() })
    return listFiles().flatMap { child ->
        when {
            child.isDirectory -> child.walkAudioFiles()
            child.isPlayableAudioFile() -> listOf(child)
            else -> emptyList()
        }
    }
}

private fun List<Song>.sortedForHome(sortBy: SongSortBy, sortOrder: app.it.fast4x.rimusic.enums.SortOrder): List<Song> {
    if (sortBy in setOf(SongSortBy.DateAdded, SongSortBy.DatePlayed, SongSortBy.AlbumName)) {
        return toList()
    }

    val sorted = when (sortBy) {
        SongSortBy.PlayTime -> sortedBy(Song::totalPlayTimeMs)
        SongSortBy.RelativePlayTime -> sortedBy(Song::relativePlayTime)
        SongSortBy.Title -> sortedBy { it.cleanTitle().lowercase() }
        SongSortBy.Artist -> sortedBy { it.cleanArtistsText().lowercase() }
        SongSortBy.Duration -> sortedBy { durationTextToMillis(it.durationText.orEmpty()) }
        SongSortBy.DateLiked -> sortedBy { it.likedAt ?: Long.MIN_VALUE }
        SongSortBy.DateAdded,
        SongSortBy.DatePlayed,
        SongSortBy.AlbumName -> toList()
    }
    return sortOrder.applyTo(sorted)
}

private fun splitArtistTitle(name: String): Pair<String, String>? {
    val parts = name.split(Regex("\\s+-\\s+"), limit = 2)
    if (parts.size != 2) return null
    val artist = parts[0].trim()
    val title = parts[1].trim()
    return if (artist.isNotBlank() && title.isNotBlank()) artist to title else null
}

private fun DocumentFile.isPlayableAudioFile(): Boolean {
    val mime = type.orEmpty()
    if (mime.startsWith("audio/", ignoreCase = true)) return true
    val extension = name?.substringAfterLast('.', "").orEmpty().lowercase()
    return extension in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "mp4")
}

private fun Long.toDurationText(): String {
    val totalSeconds = (this / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
