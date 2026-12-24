package app.kreate.android.me.knighthat.component.menu.player

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.blur
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import app.kreate.android.R
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.nextPage
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.MenuStyle
import app.it.fast4x.rimusic.enums.NavRoutes
import app.it.fast4x.rimusic.models.Info
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.ui.components.LocalMenuState
import app.it.fast4x.rimusic.ui.components.MenuState
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Button
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Clickable
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Descriptive
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Menu
import app.it.fast4x.rimusic.ui.components.tab.toolbar.MenuIcon
import app.it.fast4x.rimusic.ui.components.themed.ConfirmationDialog
import app.it.fast4x.rimusic.ui.components.themed.IconButton
import app.it.fast4x.rimusic.ui.components.themed.PlaylistsMenu
import app.it.fast4x.rimusic.ui.components.themed.SelectorDialog
import app.it.fast4x.rimusic.ui.styling.favoritesIcon
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.asSong
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.enqueue
import app.it.fast4x.rimusic.utils.menuStyleKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.saveImageToInternalStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.kreate.android.me.knighthat.component.SongItem
import app.kreate.android.me.knighthat.component.menu.GridMenu
import app.kreate.android.me.knighthat.component.menu.ListMenu
import app.kreate.android.me.knighthat.component.song.ChangeAuthorDialog
import app.kreate.android.me.knighthat.component.song.GoToAlbum
import app.kreate.android.me.knighthat.component.song.GoToArtist
import app.kreate.android.me.knighthat.component.song.RenameSongDialog
import app.kreate.android.me.knighthat.component.song.SongInformationDialog
import app.kreate.android.me.knighthat.component.tab.LikeComponent
import app.kreate.android.me.knighthat.component.tab.Radio
import app.kreate.android.me.knighthat.sync.YouTubeSync
import app.kreate.android.me.knighthat.utils.Toaster
import app.kreate.android.service.invalidateFormatCache
import coil.compose.AsyncImage
import timber.log.Timber
import kotlinx.coroutines.withContext

@UnstableApi
@ExperimentalFoundationApi
class PlayerItemMenu private constructor(
    private val navController: NavController,
    private val binder: PlayerServiceModern.Binder,
    private val mediaItem: MediaItem,
    override val menuState: MenuState,
    styleState: MutableState<MenuStyle>,
    private val onDismiss: () -> Unit,
    private val onClosePlayer: () -> Unit,
    private val onShowSleepTimer: () -> Unit,
    private val useITuneStyle: Boolean,
): Menu {

    companion object {
        fun create(
            navController: NavController,
            binder: PlayerServiceModern.Binder,
            mediaItem: MediaItem,
            menuState: MenuState,
            styleState: MutableState<MenuStyle>,
            onDismiss: () -> Unit,
            onClosePlayer: () -> Unit,
            onShowSleepTimer: () -> Unit,
            useITuneStyle: Boolean = true,
        ): PlayerItemMenu =
            PlayerItemMenu(
                navController = navController,
                binder = binder,
                mediaItem = mediaItem,
                menuState = menuState,
                styleState = styleState,
                onDismiss = onDismiss,
                onClosePlayer = onClosePlayer,
                onShowSleepTimer = onShowSleepTimer,
                useITuneStyle = useITuneStyle,
            )
    }

    lateinit var buttons: List<Button>
    override var menuStyle: MenuStyle by styleState

    @Composable
    override fun ListMenu() {
        val entries = buttons.filterIsInstance<MenuIcon>()
        if (useITuneStyle) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.24f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
            ) {
                entries.forEachIndexed { index, entry ->
                    ITuneLegacyMenuRow(entry)
                    if (index < entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp),
                            thickness = 0.5.dp,
                            color = Color.White.copy(alpha = 0.12f),
                        )
                    }
                }
            }
        } else {
            ListMenu.Menu {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.055f)),
                ) {
                    entries.forEachIndexed { index, entry ->
                        entry.ListMenuItem()
                        if (index < entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                thickness = 0.5.dp,
                                color = Color.White.copy(alpha = 0.10f),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun GridMenu() = GridMenu.Menu {
        items(buttons, Button::hashCode) {
            if (it is MenuIcon)
                it.GridMenuItem()
        }
    }

    @Composable
    override fun MenuComponent() {
        val mContext = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val coroutineScope = rememberCoroutineScope()
        val song = remember(mediaItem) { mediaItem.asSong }
        val songIsLiked by remember(song.id) {
            Database.songTable.isLiked(song.id)
        }.collectAsState(initial = false, Dispatchers.IO)

        fun refreshQueuedArtwork(player: Player, updatedMediaItem: MediaItem) {
            val updatedArtwork = updatedMediaItem.mediaMetadata.artworkUri
            for (index in 0 until player.mediaItemCount) {
                val queueItem = player.getMediaItemAt(index)
                val queueSongId = queueItem.mediaId.substringAfterLast("/")
                if (queueSongId == song.id) {
                    player.replaceMediaItem(
                        index,
                        queueItem.buildUpon()
                            .setMediaMetadata(
                                queueItem.mediaMetadata.buildUpon()
                                    .setArtworkUri(updatedArtwork)
                                    .build()
                            )
                            .build()
                    )
                }
            }
        }

        val uploadCoverLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri == null) {
                Toaster.w(R.string.thumbnail_not_selected)
                return@rememberLauncherForActivityResult
            }

            val safeSongId = song.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val savedUri = saveImageToInternalStorage(
                context = mContext,
                imageUri = uri,
                dirPath = "thumbnail/song",
                thumbnailName = "song_${safeSongId}_${System.currentTimeMillis()}"
            )

            if (savedUri != null) {
                val updatedSong = song.copy(thumbnailUrl = savedUri.toString())
                CoroutineScope(Dispatchers.IO).launch {
                    Database.songTable.updateReplace(updatedSong)
                }
                refreshQueuedArtwork(binder.player, updatedSong.asMediaItem)
                menuState.hide()
                Toaster.s(R.string.cover_saved)
            } else {
                Toaster.e(R.string.cover_save_failed)
            }
        }

        // Reactively collect Album and Artists (like the old menu)
        val albumData by remember(mediaItem.mediaId) {
            Database.albumTable.findBySongId(mediaItem.mediaId)
        }.collectAsState(null, Dispatchers.IO)
        
        val artistsData by remember(mediaItem.mediaId) {
            Database.artistTable.findBySongId(mediaItem.mediaId)
        }.collectAsState(emptyList(), Dispatchers.IO)
        val blockedArtists by BlockedArtists.entries.collectAsState()
        val blockedSongs by BlockedArtists.songs.collectAsState()
        val artistChoices = remember(artistsData, song.artistsText) {
            if (artistsData.isNotEmpty()) {
                artistsData.mapNotNull { artist ->
                    artist.name?.takeIf(String::isNotBlank)?.let { name -> artist.id to name }
                }
            } else {
                BlockedArtists.namesFromText(song.artistsText.orEmpty())
                    .map { name -> "" to name }
            }.distinctBy { (id, name) -> id.ifBlank { name.lowercase() } }
        }
        var showBlockArtistSelector by remember { mutableStateOf(false) }

        // Pre-create GoTo objects to avoid race condition on channelId lookup
        val goToArtistObj = remember(song) { GoToArtist(navController, song) }
        val goToAlbumObj = remember(song) { GoToAlbum(navController, song) }

        //<editor-fold defaultstate="collapsed" desc="Buttons">
        val renameSong = RenameSongDialog { song }
        val changeAuthor = ChangeAuthorDialog { song }
        val startRadio = Radio { listOf(song) }
        val addToFavorite = LikeComponent { listOf(song) }
        var showInformationDialog by remember { mutableStateOf(false) }
        
        val activityResultLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

        val equalizerButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.equalizer
                override val messageId: Int = R.string.equalizer
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)

                override fun onShortClick() {
                    try {
                        activityResultLauncher.launch(
                            Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                putExtra(
                                    AudioEffect.EXTRA_AUDIO_SESSION,
                                    binder.player.audioSessionId
                                )
                                putExtra(
                                    AudioEffect.EXTRA_PACKAGE_NAME,
                                    mContext.packageName
                                )
                                putExtra(
                                    AudioEffect.EXTRA_CONTENT_TYPE,
                                    AudioEffect.CONTENT_TYPE_MUSIC
                                )
                            }
                        )
                    } catch (e: ActivityNotFoundException) {
                        Toaster.w(R.string.info_not_find_application_audio)
                    }
                    menuState.hide()
                }
                override fun onLongClick() {}
            }
        }

        // Custom "Refetch" / "Update Song" button (from PlayerMenu logic)
        var showRefetchDialog by remember { mutableStateOf(false) }
        val informationButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.information
                override val messageId: Int = R.string.information
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)

                override fun onShortClick() {
                    showInformationDialog = true
                }

                override fun onLongClick() {}
            }
        }
        fun toggleArtistBlock(id: String, name: String) {
            val blocked = BlockedArtists.toggle(id, name, setOf(song.id))
            if (blocked) {
                runCatching { binder.pruneBlockedQueue() }
                    .onFailure { Timber.e(it, "Could not remove blocked artist from queue") }
                if (id.isNotBlank()) CoroutineScope(Dispatchers.IO).launch {
                    val mappedSongIds = runCatching {
                        Database.songArtistMapTable.allSongsBy(id).first()
                            .mapTo(mutableSetOf()) { it.id }
                    }.getOrDefault(mutableSetOf())
                    if (mappedSongIds.isNotEmpty()) {
                        BlockedArtists.addArtistSongIds(id, name, mappedSongIds)
                        withContext(Dispatchers.Main) {
                            runCatching { binder.pruneBlockedQueue() }
                                .onFailure { Timber.e(it, "Could not prune artist songs from queue") }
                        }
                    }
                }
            }
            Toaster.s(if (blocked) R.string.artist_blocked else R.string.artist_unblocked, name)
            menuState.hide()
        }
        val blockArtistButton = remember(artistChoices, blockedArtists) {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.people
                override val messageId: Int = R.string.block_artist
                @get:Composable
                override val menuIconTitle: String
                    get() = stringResource(
                        if (artistChoices.size == 1 && BlockedArtists.isBlocked(
                                artistChoices[0].first, artistChoices[0].second, blockedArtists
                            )) R.string.unblock_artist else R.string.block_artist
                    )

                override fun onShortClick() {
                    when (artistChoices.size) {
                        0 -> Toaster.w(R.string.artist_not_found)
                        1 -> {
                            val (id, name) = artistChoices.first()
                            toggleArtistBlock(id, name)
                        }
                        else -> showBlockArtistSelector = true
                    }
                }

                override fun onLongClick() {}
            }
        }
        val blockSongButton = remember(song, blockedSongs) {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.alert_circle
                override val messageId: Int = R.string.block_song
                @get:Composable
                override val menuIconTitle: String
                    get() = stringResource(
                        if (BlockedArtists.isSongBlocked(song.id, blockedSongs))
                            R.string.unblock_song else R.string.block_song
                    )

                override fun onShortClick() {
                    val blocked = BlockedArtists.toggleSong(song)
                    if (blocked) runCatching { binder.pruneBlockedQueue() }
                        .onFailure { Timber.e(it, "Could not remove blocked song from queue") }
                    Toaster.s(if (blocked) R.string.song_blocked else R.string.song_unblocked, song.cleanTitle())
                    menuState.hide()
                }

                override fun onLongClick() {}
            }
        }
        val refetchButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.refresh
                override val messageId: Int = R.string.update
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)
                
                override fun onShortClick() {
                    showRefetchDialog = true
                }
                override fun onLongClick() {}
            }
        }

        val uploadCoverButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.pencil
                override val messageId: Int = R.string.upload_cover
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)

                override fun onShortClick() {
                    uploadCoverLauncher.launch("image/*")
                }

                override fun onLongClick() {}
            }
        }

        // Sleep Timer
        val sleepTimerButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.sleep
                override val messageId: Int = R.string.sleep_timer
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)

                override fun onShortClick() {
                    onShowSleepTimer()
                }
                override fun onLongClick() {}
            }
        }

        // Add to Playlist
        val addToPlaylist = PlaylistsMenu.init(
            navController = navController,
            mediaItems = { _ -> listOf(song.asMediaItem) },
            onFailure = { throwable, preview ->
                Timber.e( "Failed to add songs to playlist ${preview.playlist.name} on PlayerItemMenu" )
                throwable.printStackTrace()
            },
            finalAction = {
                menuState.hide()
            }
        )

        // Listen On
        var showListenOnDialog by remember { mutableStateOf(false) }
        val listenOnButton = remember {
            object : MenuIcon, Descriptive, Clickable {
                override val iconId: Int = R.drawable.play
                override val messageId: Int = R.string.listen_on
                @get:Composable
                override val menuIconTitle: String get() = stringResource(messageId)

                override fun onShortClick() {
                    showListenOnDialog = true
                }
                override fun onLongClick() {}
            }
        }

        // Re-order to match screenshot exactly
        buttons = remember(song, albumData, artistsData, blockedArtists, blockedSongs) {
            mutableListOf<Button>().apply {
                add(informationButton)
                add(renameSong)
                add(changeAuthor)
                add(uploadCoverButton)
                add(startRadio)
                add(blockArtistButton)
                add(equalizerButton)
                add(sleepTimerButton)
                add(addToFavorite)
                add(blockSongButton)
                add(addToPlaylist)
                
                // Go to Album (Always visible, priority to direct navigation)
                add(object : MenuIcon, Descriptive, Clickable {
                    override val iconId: Int = R.drawable.album
                    override val messageId: Int = R.string.go_to_album
                    @get:Composable
                    override val menuIconTitle: String get() = stringResource(messageId)
                    
                    override fun onShortClick() {
                        val albumId = albumData?.id
                        if (!albumId.isNullOrBlank()) {
                            onDismiss()
                            onClosePlayer()
                            navController.navigate(NavRoutes.album.name + "/$albumId")
                        } else if (song.title.isNotBlank()) {
                            onDismiss()
                            onClosePlayer()
                            goToAlbumObj.onShortClick()
                        } else {
                            Toaster.w(R.string.album_not_found)
                        }
                    }
                    
                    override fun onLongClick() {}
                })
                
                // Go to Artist (Always visible)
                if (artistsData.isEmpty()) {
                    // No DB data: split artistsText to create per-artist buttons
                    val artistNames = song.artistsText
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?: emptyList()

                    if (artistNames.size <= 1) {
                        // Single artist - use GoToArtist fallback with Innertube lookup
                        add(object : MenuIcon, Descriptive, Clickable {
                            override val iconId: Int = R.drawable.people
                            override val messageId: Int = R.string.artists
                            @get:Composable
                            override val menuIconTitle: String get() = stringResource(R.string.more_of) + " ${song.cleanArtistsText()}"
                            override fun onShortClick() {
                                menuState.hide()
                                onClosePlayer()
                                goToArtistObj.onShortClick()
                            }
                            override fun onLongClick() {}
                        })
                    } else {
                        artistNames.forEach { artistName ->
                            add(object : MenuIcon, Descriptive, Clickable {
                                override val iconId: Int = R.drawable.people
                                override val messageId: Int = R.string.artists
                                @get:Composable
                                override val menuIconTitle: String get() = stringResource(R.string.more_of) + " $artistName"
                                override fun onShortClick() {
                                    menuState.hide()
                                    onClosePlayer()
                                    CoroutineScope(Dispatchers.IO).launch {
                                        Innertube.nextPage(NextBody(videoId = song.id))
                                            ?.getOrNull()
                                            ?.itemsPage?.items?.firstOrNull()
                                            ?.authors
                                            ?.find { it.name?.equals(artistName, ignoreCase = true) == true }
                                            ?.endpoint
                                            ?.takeIf { !it.browseId.isNullOrBlank() }
                                            ?.let {
                                                val path = "${it.browseId}?params=${it.params.orEmpty()}"
                                                NavRoutes.artist.navigateHere(navController, path)
                                            }
                                    }
                                }
                                override fun onLongClick() {}
                            })
                        }
                    }
                } else {
                    artistsData.forEach { artist ->
                        add(object : MenuIcon, Descriptive, Clickable {
                            override val iconId: Int = R.drawable.people
                            override val messageId: Int = R.string.artists
                            @get:Composable
                            override val menuIconTitle: String get() = stringResource(R.string.more_of) + " ${artist.name ?: ""}"
                            override fun onShortClick() {
                                menuState.hide()
                                onClosePlayer()
                                navController.navigate("${NavRoutes.artist.name}/${artist.id}")
                            }
                            override fun onLongClick() {}
                        })
                    }
                }

                add(listenOnButton)       // 10
                add(refetchButton)        // 11
            }
        }
        //</editor-fold>

        //<editor-fold desc="Dialog renders">
        renameSong.Render()
        changeAuthor.Render()

        if (showBlockArtistSelector) {
            SelectorDialog(
                onDismiss = { showBlockArtistSelector = false },
                title = stringResource(R.string.choose_artist_to_block),
                values = artistChoices.mapIndexed { index, (id, name) ->
                    val action = if (BlockedArtists.isBlocked(id, name, blockedArtists))
                        R.string.unblock_artist else R.string.block_artist
                    Info(index.toString(), "${mContext.getString(action)}: $name")
                },
                onValueSelected = { choiceIndex ->
                    artistChoices.getOrNull(choiceIndex.toIntOrNull() ?: -1)?.let { (id, name) ->
                        toggleArtistBlock(id, name)
                    }
                },
            )
        }

        if (showInformationDialog) {
            SongInformationDialog(
                song = song,
                albumTitle = albumData?.title,
                onDismiss = { showInformationDialog = false },
                onChangeTitle = renameSong::onShortClick,
                onChangeAuthors = changeAuthor::onShortClick,
                onUploadCover = { uploadCoverLauncher.launch("image/*") },
                onRefreshSong = { showRefetchDialog = true }
            )
        }
        if (showRefetchDialog) {
            ConfirmationDialog(
                text = stringResource(R.string.update_song),
                onDismiss = { showRefetchDialog = false },
                onConfirm = {
                    showRefetchDialog = false
                    menuState.hide()
                    coroutineScope.launch {
                        val refreshedSong = withContext(Dispatchers.IO) {
                            Innertube.nextPage(NextBody(videoId = song.id))
                                ?.getOrNull()
                                ?.itemsPage
                                ?.items
                                ?.firstOrNull()
                                ?.asSong
                                ?.copy(
                                    likedAt = song.likedAt,
                                    totalPlayTimeMs = 0L
                                )
                        }

                        if (refreshedSong == null) {
                            Toaster.e(R.string.song_update_failed)
                            return@launch
                        }

                        withContext(Dispatchers.IO) {
                            runCatching { binder.cache.removeResource(song.id) }
                                .onFailure { Timber.w(it, "Unable to clear playback cache for %s", song.id) }
                            runCatching { binder.downloadCache.removeResource(song.id) }
                                .onFailure { Timber.w(it, "Unable to clear download cache for %s", song.id) }
                            invalidateFormatCache(song.id)
                            Database.asyncTransaction {
                                formatTable.deleteBySongId(song.id)
                                formatTable.updateContentLengthOf(song.id)
                                songTable.updateReplace(refreshedSong)
                            }
                        }

                        val player = binder.player
                        val currentIndex = player.currentMediaItemIndex
                        val currentSongId = player.currentMediaItem?.mediaId?.substringAfterLast("/")
                        val wasPlaying = player.playWhenReady
                        val refreshedMetadata = refreshedSong.asMediaItem.mediaMetadata

                        for (index in 0 until player.mediaItemCount) {
                            val queueItem = player.getMediaItemAt(index)
                            if (queueItem.mediaId.substringAfterLast("/") == song.id) {
                                player.replaceMediaItem(
                                    index,
                                    queueItem.buildUpon()
                                        .setMediaMetadata(refreshedMetadata)
                                        .build()
                                )
                            }
                        }

                        if (currentSongId == song.id && currentIndex >= 0) {
                            player.seekTo(currentIndex, 0L)
                            player.prepare()
                            player.playWhenReady = wasPlaying
                        }
                        Toaster.s(R.string.song_updated)
                    }
                }
            )
        }

        if (showListenOnDialog) {
             SelectorDialog(
                title = stringResource(R.string.listen_on),
                onDismiss = { showListenOnDialog = false },
                values = listOf(
                    Info(
                        "https://youtube.com/watch?v=${mediaItem.mediaId}",
                        stringResource(R.string.listen_on_youtube)
                    ),
                    Info(
                        "https://music.youtube.com/watch?v=${mediaItem.mediaId}",
                        stringResource(R.string.listen_on_youtube_music)
                    ),
                    Info(
                        "https://piped.kavin.rocks/watch?v=${mediaItem.mediaId}&playerAutoPlay=true",
                        stringResource(R.string.listen_on_piped)
                    ),
                    Info(
                        "https://yewtu.be/watch?v=${mediaItem.mediaId}&autoplay=1",
                        stringResource(R.string.listen_on_invidious)
                    )
                ),
                onValueSelected = {
                    binder.player.pause()
                    showListenOnDialog = false
                    menuState.hide()
                    uriHandler.openUri(it)
                }
            )
        }
        //</editor-fold>
        

        if (useITuneStyle) {
            val screenHeight = LocalConfiguration.current.screenHeightDp.dp
            val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val maxPopupHeight = (screenHeight - statusBarInset - 110.dp).coerceAtLeast(280.dp)
            val artworkUrl = song.thumbnailUrl
                ?.takeIf(String::isNotBlank)
                ?: mediaItem.mediaMetadata.artworkUri?.toString()
            val glassShape = RoundedCornerShape(30.dp)

            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .heightIn(max = maxPopupHeight)
                    .clip(glassShape)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), glassShape),
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .blur(52.dp)
                            .graphicsLayer { scaleX = 1.35f; scaleY = 1.35f; alpha = 0.86f },
                    )
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF28262A).copy(alpha = 0.58f),
                                Color(0xFF1C1B1E).copy(alpha = 0.72f),
                                Color(0xFF141316).copy(alpha = 0.82f),
                            ),
                        ),
                    ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(width = 36.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.48f)),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.size(66.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        ) {
                            if (!artworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = artworkUrl,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            } else {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                            )
                            Text(
                                text = song.cleanArtistsText().orEmpty(),
                                color = Color.White.copy(alpha = 0.70f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        ITuneLegacyHeaderAction(R.drawable.cubic_itune_ic_menu_share, "Share") {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                            }
                            mContext.startActivity(Intent.createChooser(intent, null))
                        }
                        ITuneLegacyHeaderAction(R.drawable.cubic_itune_ic_menu_copy_link, "Copy link") {
                            val clipboard = mContext.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("Cubic Music track", "https://music.youtube.com/watch?v=${song.id}"),
                            )
                        }
                        ITuneLegacyHeaderAction(
                            if (songIsLiked) R.drawable.cubic_itune_ic_star_filled else R.drawable.cubic_itune_ic_star_outline,
                            if (songIsLiked) "Remove from favorites" else "Add to favorites",
                        ) {
                            coroutineScope.launch(Dispatchers.IO) {
                                YouTubeSync.toggleSongLike(mContext, song.asMediaItem)
                            }
                        }
                    }

                    ListMenu()
                }
            }
        } else Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colorPalette().background1.copy(alpha = 0.96f),
                            colorPalette().background0.copy(alpha = 0.99f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.background(colorPalette().background1.copy(alpha = 0.46f))
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Arrow Down",
                    tint = colorPalette().textSecondary,
                    modifier = Modifier.size(24.dp)
                )

                SongItem(
                    song = song,
                    modifier = Modifier.padding(
                        top = 5.dp,
                        bottom = 10.dp
                    ),
                    trailingContent = {
                        val isLiked = Database.songTable
                                .isLiked(song.id)
                                .collectAsState(initial = false, context = Dispatchers.IO)

                        Column {
                            IconButton(
                                icon = if (isLiked.value) R.drawable.heart else R.drawable.heart_outline,
                                color = colorPalette().favoritesIcon,
                            onClick = {
                                coroutineScope.launch(Dispatchers.IO) {
                                    YouTubeSync.toggleSongLike(mContext, song.asMediaItem)
                                }
                            },
                                modifier = Modifier.padding(all = 4.dp).size(20.dp)
                            )

                            IconButton(
                                icon = R.drawable.share_social,
                                color = colorPalette().text,
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                                    }

                                    mContext.startActivity(
                                        Intent.createChooser(intent, null)
                                    )
                                },
                                modifier = Modifier.padding(all = 4.dp).size(20.dp)
                            )
                        }
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.height(1.dp),
                    color = Color.White.copy(alpha = 0.14f),
                )
            }

            if (menuStyle == MenuStyle.List)
                ListMenu()
            else
                GridMenu()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ITuneLegacyMenuRow(entry: MenuIcon) {
    val enabled = entry.isEnabled
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .combinedClickable(
                enabled = enabled,
                onClick = entry::onShortClick,
                onLongClick = (entry as? Clickable)?.let { clickable ->
                    { clickable.onLongClick() }
                },
            )
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(entry.iconId),
            contentDescription = entry.menuIconTitle,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = if (enabled) 0.94f else 0.42f)),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(20.dp))
        Text(
            text = entry.menuIconTitle,
            color = Color.White.copy(alpha = if (enabled) 0.96f else 0.46f),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
        )
    }
}

@Composable
private fun ITuneLegacyHeaderAction(
    iconResource: Int,
    description: String,
    onClick: () -> Unit,
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .padding(start = 5.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(iconResource),
            contentDescription = description,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.96f)),
            modifier = Modifier.size(20.dp),
        )
    }
}
