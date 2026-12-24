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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.R
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.backend.CachedMusicTrack
import com.darkxvenom.itune.backend.MusicCacheManager
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.DownloadedPlaylistItem
import com.darkxvenom.itune.data.library.DownloadedPlaylistStore
import com.darkxvenom.itune.data.library.LibraryDestination
import com.darkxvenom.itune.data.model.ArtistRef
import com.darkxvenom.itune.data.model.ROW_ART_PX
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.model.artworkAt
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import com.darkxvenom.itune.ui.artist.components.CoverPlaceholder
import com.darkxvenom.itune.ui.artist.components.SongRow
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.artist.icons.ITubeIcons
import com.darkxvenom.itune.ui.artist.icons.SfIcons
import com.darkxvenom.itune.ui.settings.AppleConfirmDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LibraryIndigoAccent = Color(0xFF007AFF)

internal enum class CachedSongsSection(val label: String) {
    CACHE("Cache"),
    DOWNLOADS("Downloads"),
}

internal enum class DownloadsSubSection(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
}

private fun CachedMusicTrack.toSong(): Song {
    val durText = if (durationSec > 0L) {
        val m = durationSec / 60L
        val s = durationSec % 60L
        "$m:${s.toString().padStart(2, '0')}"
    } else null
    val refs = if (!artistId.isNullOrBlank()) {
        listOf(ArtistRef(artists.substringBefore(",").trim().ifBlank { artists }, artistId))
    } else emptyList()
    return Song(
        videoId = id,
        title = title,
        artist = artists,
        thumbnailUrl = resolvedArtworkUri() ?: thumbnailUrl,
        durationText = durText,
        artistId = artistId,
        artists = refs,
        albumName = album,
        albumId = albumId,
        localPath = audioFilePath,
    )
}

/**
 * Dedicated Cached & Offline Music Screen.
 * Fully styled to match Apple Music Playlists with:
 * - 4-tile artwork collage
 * - Play All & Shuffle Play actions with complete offline queue generation
 * - Per-track offline indicator and file size badge
 * - Search filter bar and long-press / 3-dot options menu
 */
@Composable
fun CachedSongsScreen(
    controller: LibraryHostController,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    onExploreClick: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) {
        MusicCacheManager.ensureInit(context)
        DownloadedPlaylistStore.ensureInit(context)
    }
    val cachedTracks = MusicCacheManager.cachedTracks
    val totalBytes = MusicCacheManager.totalStorageBytes.longValue
    val maxLimitMB = MusicCacheManager.maxCacheLimitMB.longValue
    val query = controller.searchQuery
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val dlRev by AudioDownloader.downloadRevision.collectAsStateWithLifecycle()
    val trackedPlaylists by DownloadedPlaylistStore.playlists.collectAsStateWithLifecycle()
    val albumsRev by DownloadedPlaylistStore.albumsRevision.collectAsStateWithLifecycle()

    var showClearDialog by remember { mutableStateOf(false) }
    val selectedSection = controller.cachedSongsSection
    val selectedDownloadsTab = controller.downloadsSubSection
    var downloadedEntries by remember { mutableStateOf(emptyList<DownloadedAudioRepository.DownloadedAudioEntry>()) }
    var isLoadingDownloads by remember { mutableStateOf(false) }
    var downloadRefresh by remember { mutableStateOf(0) }

    LaunchedEffect(selectedSection, downloadRefresh, dlRev, settingsState.downloadedSongsPathUri) {
        if (selectedSection == CachedSongsSection.DOWNLOADS) {
            isLoadingDownloads = true
            try {
                downloadedEntries = withContext(Dispatchers.IO) {
                    DownloadedAudioRepository.loadEntries(context)
                }
            } finally {
                isLoadingDownloads = false
            }
        }
    }

    val downloadedSongs = remember(downloadedEntries) {
        downloadedEntries.map { it.song }
    }
    val downloadedPlaylists = remember(downloadedEntries, trackedPlaylists) {
        if (selectedSection == CachedSongsSection.DOWNLOADS) {
            DownloadedPlaylistStore.buildDownloadedPlaylists(
                context = context,
                entries = downloadedEntries,
            )
        } else {
            emptyList()
        }
    }
    val downloadedAlbums = remember(downloadedEntries, albumsRev) {
        if (selectedSection == CachedSongsSection.DOWNLOADS) {
            DownloadedPlaylistStore.buildDownloadedAlbums(
                context = context,
                entries = downloadedEntries,
            )
        } else {
            emptyList()
        }
    }
    fun filterGroups(items: List<DownloadedPlaylistItem>): List<DownloadedPlaylistItem> =
        if (query.isBlank()) items
        else items.filter { item ->
            item.name.contains(query, ignoreCase = true) ||
                item.subtitle.contains(query, ignoreCase = true) ||
                item.songs.any { it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true) }
        }
    val visiblePlaylists = remember(downloadedPlaylists, query) { filterGroups(downloadedPlaylists) }
    val visibleAlbums = remember(downloadedAlbums, query) { filterGroups(downloadedAlbums) }

    val allSongs = remember(cachedTracks.toList()) {
        cachedTracks.map { it.toSong() }
    }

    val isAlbumsMode = selectedSection == CachedSongsSection.DOWNLOADS && selectedDownloadsTab == DownloadsSubSection.ALBUMS
    val isPlaylistsMode = selectedSection == CachedSongsSection.DOWNLOADS && selectedDownloadsTab == DownloadsSubSection.PLAYLISTS
    val isGroupedDownloadsMode = isAlbumsMode || isPlaylistsMode
    val activeRawGroups = when {
        isAlbumsMode -> downloadedAlbums
        isPlaylistsMode -> downloadedPlaylists
        else -> emptyList()
    }
    val activeVisibleGroups = when {
        isAlbumsMode -> visibleAlbums
        isPlaylistsMode -> visiblePlaylists
        else -> emptyList()
    }
    val sectionSongs = when {
        selectedSection == CachedSongsSection.CACHE -> allSongs
        isGroupedDownloadsMode -> activeRawGroups.flatMap { it.songs }.distinctBy { it.localUri ?: it.videoId }
        else -> downloadedSongs
    }

    val visibleSongs = remember(sectionSongs, query) {
        if (query.isBlank()) {
            sectionSongs
        } else {
            sectionSongs.filter { song ->
                song.title.contains(query, ignoreCase = true) ||
                    song.artist.contains(query, ignoreCase = true) ||
                    (song.albumName?.contains(query, ignoreCase = true) == true)
            }
        }
    }

    val artworkUrls = when {
        selectedSection == CachedSongsSection.CACHE -> remember(cachedTracks.toList()) {
            cachedTracks.mapNotNull { it.resolvedArtworkUri()?.takeIf(String::isNotBlank) }.distinct().take(4)
        }
        isGroupedDownloadsMode -> remember(activeRawGroups) {
            activeRawGroups.flatMap { it.artworkUrls }.filter { it.isNotBlank() }.distinct().take(4)
        }
        else -> remember(downloadedSongs) {
            downloadedSongs.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.distinct().take(4)
        }
    }
    val sectionStorageSize = when {
        selectedSection == CachedSongsSection.CACHE -> MusicCacheManager.formatStorageSize(totalBytes)
        isGroupedDownloadsMode -> MusicCacheManager.formatStorageSize(
            activeRawGroups.flatMap { it.songs }.distinctBy { it.localUri ?: it.videoId }.sumOf { it.localFileSizeBytes ?: 0L },
        )
        else -> MusicCacheManager.formatStorageSize(downloadedSongs.sumOf { it.localFileSizeBytes ?: 0L })
    }
    val sectionTitle = when {
        selectedSection == CachedSongsSection.CACHE -> "Downloaded & Cached"
        isAlbumsMode -> "Downloaded Albums"
        isPlaylistsMode -> "Downloaded Playlists"
        else -> "Downloads"
    }

    val listState = controller.listStates.getOrPut(LibraryDestination.CACHED_SONGS) { LazyListState() }
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280
        }
    }

    val currentTrack = MusicPlayerState.currentTrack
    val currentSongId = currentTrack?.id
    val isPlaying = MusicPlayerState.isPlaying

    LibraryFrostedScreenScaffold(
        controller = controller,
        artworkUrls = artworkUrls,
        scrolledTitle = sectionTitle,
        isScrolled = isScrolled,
        hasMiniPlayer = hasMiniPlayer,
        fallbackAccent = LibraryIndigoAccent,
        onBack = onBack,
        topBarActions = {
            if (selectedSection == CachedSongsSection.DOWNLOADS) {
                IconButton(onClick = { downloadRefresh++ }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.ui_refresh_downloads),
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else if (cachedTracks.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.ui_clear_cache),
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "cached_sections") {
                SegmentedSectionPicker(
                    options = CachedSongsSection.entries,
                    selected = selectedSection,
                    labelOf = { it.label },
                    onSelect = { controller.cachedSongsSection = it },
                )
            }

            if (selectedSection == CachedSongsSection.DOWNLOADS) {
                item(key = "downloads_sub_sections") {
                    SegmentedSectionPicker(
                        options = DownloadsSubSection.entries,
                        selected = selectedDownloadsTab,
                        labelOf = { it.label },
                        onSelect = { controller.downloadsSubSection = it },
                    )
                }
            }

            if (!isGroupedDownloadsMode) {
                item(key = "cached_hero") {
                    CachedSongsHeroSection(
                        artworkUrls = artworkUrls,
                        title = sectionTitle,
                        songCount = sectionSongs.size,
                        totalStorageSize = sectionStorageSize,
                        limitText = if (selectedSection == CachedSongsSection.CACHE) {
                            if (maxLimitMB > 0) "Limit: ${maxLimitMB}MB" else "Unlimited"
                        } else {
                            if (settingsState.downloadedSongsPath.isBlank()) "Downloads/iTune" else settingsState.downloadedSongsPath
                        },
                        hasSongs = visibleSongs.isNotEmpty(),
                        onPlay = { controller.playSongs(visibleSongs, 0) },
                        onShuffle = { controller.playSongs(visibleSongs, 0, shuffle = true) },
                    )
                }
            }

            item(key = "cached_filter") {
                LibraryFilterBar(
                    visible = controller.searchOpen,
                    query = query,
                    onQueryChange = { controller.searchQuery = it },
                    onClose = controller::toggleSearch,
                    autoFocus = controller.focusSearchNext,
                    onFocused = { controller.focusSearchNext = false },
                    placeholder = when {
                        selectedSection == CachedSongsSection.CACHE -> "Filter cached songs, artists..."
                        isAlbumsMode -> "Filter downloaded albums..."
                        isPlaylistsMode -> "Filter downloaded playlists..."
                        else -> "Filter downloads, artists..."
                    },
                )
            }

            if (selectedSection == CachedSongsSection.DOWNLOADS && isLoadingDownloads) {
                item(key = "downloads_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = LibraryIndigoAccent,
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                        )
                    }
                }
            } else if (isGroupedDownloadsMode) {
                val nounSingular = if (isAlbumsMode) "album" else "playlist"
                val nounPlural = if (isAlbumsMode) "albums" else "playlists"
                if (activeRawGroups.isEmpty()) {
                    item(key = "downloaded_groups_empty") {
                        Spacer(Modifier.height(14.dp))
                        LibraryGlassEmptyCard(
                            icon = if (isAlbumsMode) Icons.Rounded.Album else Icons.AutoMirrored.Rounded.QueueMusic,
                            title = if (isAlbumsMode) "No Downloaded Albums Yet" else "No Downloaded Playlists Yet",
                            subtitle = if (isAlbumsMode) {
                                "Downloaded songs that belong to an album will appear grouped by their album here."
                            } else {
                                "Download songs from any playlist or download a whole playlist to access those offline tracks grouped by playlist here."
                            },
                            accent = LibraryIndigoAccent,
                            actionLabel = null,
                            onAction = null,
                        )
                    }
                } else if (activeVisibleGroups.isEmpty()) {
                    item(key = "downloaded_groups_no_matches") {
                        Spacer(Modifier.height(14.dp))
                        LibraryGlassEmptyCard(
                            icon = ITubeIcons.Search,
                            title = "No Matches",
                            subtitle = "No downloaded $nounPlural matched \"$query\".",
                            accent = LibraryIndigoAccent,
                            actionLabel = "Clear Filter",
                            onAction = { controller.searchQuery = "" },
                        )
                    }
                } else {
                    item(key = "downloaded_groups_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (query.isBlank()) {
                                    if (isAlbumsMode) "Albums" else "Playlists"
                                } else {
                                    "Matches (${activeVisibleGroups.size})"
                                },
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${activeVisibleGroups.size} ${if (activeVisibleGroups.size == 1) nounSingular else nounPlural} • $sectionStorageSize",
                                color = Color.White.copy(alpha = 0.52f),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    itemsIndexed(
                        items = activeVisibleGroups,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        DownloadedPlaylistRow(
                            playlist = item,
                            onClick = { controller.openDownloadedPlaylist(item) },
                        )
                        if (index < activeVisibleGroups.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 88.dp, end = 20.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                thickness = 0.5.dp,
                            )
                        }
                    }
                }
            } else if (sectionSongs.isEmpty()) {
                item(key = "cached_empty") {
                    Spacer(Modifier.height(14.dp))
                    LibraryGlassEmptyCard(
                        icon = if (selectedSection == CachedSongsSection.CACHE) SfIcons.Download else SfIcons.Download,
                        title = if (selectedSection == CachedSongsSection.CACHE) "No Cached Songs Yet" else "No Downloads Yet",
                        subtitle = if (selectedSection == CachedSongsSection.CACHE) {
                            "Songs you stream in iTune are automatically cached here with high-resolution artwork for 100% offline playback."
                        } else {
                            val pathName = if (settingsState.downloadedSongsPath.isBlank()) "Downloads/iTune" else settingsState.downloadedSongsPath
                            "Audio downloaded in iTune appears here from $pathName and can be played offline."
                        },
                        accent = LibraryIndigoAccent,
                        actionLabel = if (selectedSection == CachedSongsSection.CACHE) "Explore Music" else null,
                        onAction = if (selectedSection == CachedSongsSection.CACHE) onExploreClick else null,
                    )
                }
            } else if (visibleSongs.isEmpty()) {
                item(key = "cached_no_matches") {
                    Spacer(Modifier.height(14.dp))
                    LibraryGlassEmptyCard(
                        icon = ITubeIcons.Search,
                        title = "No Matches",
                        subtitle = if (selectedSection == CachedSongsSection.CACHE) {
                            "No cached songs matched \"$query\"."
                        } else {
                            "No downloads matched \"$query\"."
                        },
                        accent = LibraryIndigoAccent,
                        actionLabel = "Clear Filter",
                        onAction = { controller.searchQuery = "" },
                    )
                }
            } else {
                item(key = "cached_list_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                if (selectedSection == CachedSongsSection.CACHE) "Cached Tracks" else "Downloaded Tracks"
                            } else "Matches (${visibleSongs.size})",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.ui_tracks, visibleSongs.size, sectionStorageSize),
                            color = Color.White.copy(alpha = 0.52f),
                            fontSize = 12.sp,
                        )
                    }
                }

                itemsIndexed(
                    items = visibleSongs,
                    key = { _, song -> song.videoId },
                ) { index, song ->
                    val isCurrent = song.videoId == currentSongId

                    SongRow(
                        song = song,
                        onClick = { controller.playSongs(visibleSongs, index) },
                        onLongPress = { controller.openSongMenu(song) },
                        onMore = { controller.openSongMenu(song) },
                        onSwipeToQueue = {
                            MusicPlayerState.playNext(song.toMusicTrack())
                            controller.showToast("Playing \"${song.title}\" next")
                        },
                        rowBackground = Color.Transparent,
                        subtitleColor = Color.White.copy(alpha = 0.64f),
                        isCurrent = isCurrent,
                        isPlaying = isPlaying,
                    )

                    if (index < visibleSongs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp, end = 20.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            thickness = 0.5.dp,
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AppleConfirmDialog(
            title = "Clear Cached Songs?",
            message = "This will permanently remove all ${cachedTracks.size} offline audio songs (${MusicCacheManager.formatStorageSize(totalBytes)}) from your device storage.",
            confirmLabel = "Clear All",
            onDismiss = { showClearDialog = false },
            onConfirm = {
                MusicCacheManager.clearAllCache()
                showClearDialog = false
                Toast.makeText(context, context.getString(R.string.toast_cached_music_cleared), Toast.LENGTH_SHORT).show()
            },
        )
    }
}
@Composable
private fun <T> SegmentedSectionPicker(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF1C1C1E))
            .padding(2.5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val backgroundColor by animateColorAsState(
                    targetValue = if (isSelected) Color(0xFF38383A) else Color.Transparent,
                    animationSpec = tween(durationMillis = 160),
                    label = "cachedSectionBackground",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                    animationSpec = tween(durationMillis = 160),
                    label = "cachedSectionText",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(backgroundColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelOf(option),
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadedPlaylistRow(
    playlist: DownloadedPlaylistItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistCollageAvatar(
            artworkUrls = playlist.artworkUrls,
            size = 56.dp,
            cornerRadius = 10.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val downloadedCount = playlist.songs.size
            val countText = if (downloadedCount == 1) "1 downloaded song" else "$downloadedCount downloaded songs"
            val sizeText = if (playlist.totalBytes > 0L) " • ${MusicCacheManager.formatStorageSize(playlist.totalBytes)}" else ""
            val metaText = when {
                playlist.isAlbum && playlist.subtitle.isNotBlank() -> "${playlist.subtitle} • $countText$sizeText"
                playlist.isWholePlaylistDownloaded -> "$countText$sizeText • Full Playlist"
                else -> "$countText$sizeText"
            }
            Text(
                text = metaText,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
    }
}

// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Composable
private fun CachedSongsHeroSection(
    artworkUrls: List<String>,
    title: String,
    songCount: Int,
    totalStorageSize: String,
    limitText: String,
    hasSongs: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Hero Collage Avatar (2x2 artwork mosaic)
        Box(
            modifier = Modifier
                .size(200.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = LibraryIndigoAccent.copy(alpha = 0.35f),
                    spotColor = LibraryIndigoAccent.copy(alpha = 0.45f),
                )
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1A1A22)),
        ) {
            if (artworkUrls.isEmpty()) {
                CoverPlaceholder(
                    icon = SfIcons.Download,
                    base = Color(0xFF1A1A22),
                    tint = LibraryIndigoAccent,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (artworkUrls.size == 1) {
                AsyncImage(
                    model = artworkUrls[0].artworkAt(ROW_ART_PX * 2),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) {
                        AsyncImage(
                            model = artworkUrls.getOrNull(0)?.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                        AsyncImage(
                            model = artworkUrls.getOrNull(1)?.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                    Row(Modifier.weight(1f)) {
                        AsyncImage(
                            model = artworkUrls.getOrNull(2)?.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                        AsyncImage(
                            model = artworkUrls.getOrNull(3)?.artworkAt(ROW_ART_PX),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
            }

            // Offline Pin Badge in bottom right of avatar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC007AFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SfIcons.Download,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = title,
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.ui_songs, songCount, totalStorageSize, limitText),
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(18.dp))

        // Play & Shuffle Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    if (hasSongs) {
                        haptics.play(Haptic.Resume)
                        onPlay()
                    }
                },
                enabled = hasSongs,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    disabledContainerColor = Color.White.copy(alpha = 0.25f),
                    disabledContentColor = Color.White.copy(alpha = 0.40f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.play),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            FilledTonalButton(
                onClick = {
                    if (hasSongs) {
                        haptics.play(Haptic.Select)
                        onShuffle()
                    }
                },
                enabled = hasSongs,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF2C2C2E),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF1C1C1E),
                    disabledContentColor = Color.White.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.shuffle),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
