@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
package app.kreate.android.me.knighthat.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.ui.graphics.drawscope.Stroke
import app.it.fast4x.rimusic.utils.getDownloadProgress
import app.it.fast4x.rimusic.utils.DOWNLOAD_INDICATOR_SIZE_NORMAL
import app.it.fast4x.rimusic.utils.DOWNLOAD_INDICATOR_STROKE_WIDTH
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import app.kreate.android.R
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.EXPLICIT_PREFIX
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.DownloadedStateMedia
import app.it.fast4x.rimusic.enums.NavRoutes
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.modern.isLocal
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Clickable
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Descriptive
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Icon
import app.it.fast4x.rimusic.ui.components.themed.HeaderIconButton
import app.it.fast4x.rimusic.ui.components.themed.IconButton
import app.it.fast4x.rimusic.ui.components.themed.NowPlayingSongIndicator
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.ui.styling.favoritesIcon
import app.it.fast4x.rimusic.ui.styling.favoritesOverlay
import app.it.fast4x.rimusic.utils.conditional
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.disableScrollingTextKey
import app.it.fast4x.rimusic.utils.downloadedStateMedia
import app.it.fast4x.rimusic.utils.getDownloadState
import app.it.fast4x.rimusic.utils.getLikedIcon
import app.it.fast4x.rimusic.utils.isNowPlaying
import app.it.fast4x.rimusic.utils.medium
import app.it.fast4x.rimusic.utils.playlistindicatorKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.secondary
import app.it.fast4x.rimusic.utils.semiBold
import kotlinx.coroutines.Dispatchers
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import app.kreate.android.me.knighthat.component.menu.song.SongItemMenu
import app.kreate.android.me.knighthat.component.tab.ItemSelector
import timber.log.Timber
import app.it.fast4x.rimusic.utils.durationTextToMillis
import app.it.fast4x.rimusic.utils.formatAsTime


private interface SongIndicator: Icon {
    override val sizeDp: Dp
        get() = 18.dp
    override val color: Color
        @Composable
        get() = colorPalette().accent

    override fun onShortClick() { /* Does nothing */ }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun ToolBarButton() {
        val modifier = this.modifier
                                     .size(sizeDp)
                                     .combinedClickable(
                                         onClick = ::onShortClick,
                                         onLongClick = {
                                             if(this is Clickable)
                                                 this.onLongClick()
                                         }
                                     )

        IconButton(
            icon = iconId,
            color = color,
            enabled = isEnabled,
            onClick = {},
            modifier = modifier
        )

        Spacer( Modifier.padding(horizontal = 3.dp) )
    }
}

@Composable
fun SongText(
    text: String,
    style: TextStyle,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    modifier: Modifier = Modifier
) = BasicText(
    text = text,
    style = style,
    maxLines = 1,
    overflow = overflow,
    modifier = modifier
)

/**
 *  Displays information of a song.
 *
 *  [onLongClick] overrides song's menu
 *
 *  @param song record from database
 *  @param itemSelector optional field to enable select box
 *  @param navController optional field to detect whether the
 *  current location is playlist to hide playlist indicator.
 *  @param isRecommended whether this song is selected by algorithm
 *  @param modifier applied to the outermost layer but not its content
 *  @param showThumbnail whether to fetch/show thumbnail of this song.
 *  [thumbnailOverlay] will still being shown regardless the state of this value.
 *  @param onLongClick what happens when user holds this item for a short while
 *  @param trailingContent content being placed to the rightmost of the card
 *  @param onClick what happens when user tap on this item
 */
@UnstableApi
@ExperimentalFoundationApi
@Composable
fun SongItem(
    song: Song,
    itemSelector: ItemSelector<Song>? = null,
    navController: NavController? = null,
    isRecommended: Boolean = false,
    modifier: Modifier = Modifier,
    backgroundColor: Color = colorPalette().background0,
    showThumbnail: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    thumbnailOverlay: @Composable BoxScope.() -> Unit = {},
    onClick: () -> Unit = {}
) {
    // Essentials
    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val disableScrollingText by rememberPreference( disableScrollingTextKey, false )
    val hapticFeedback = LocalHapticFeedback.current

    val colorPalette = colorPalette()
    val blockedArtists by BlockedArtists.entries.collectAsState()
    val blockedSongs by BlockedArtists.songs.collectAsState()
    val blockedArtist = BlockedArtists.blockedArtistForSong(song, blockedArtists)
    val isBlocked = blockedArtist != null || BlockedArtists.isSongBlocked(song.id, blockedSongs)
    val player = binder?.player
    var isPlaying by remember(player, song.id) {
        mutableStateOf(player?.isNowPlaying(song.id) == true)
    }
    DisposableEffect(player, song.id) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                isPlaying = mediaItem?.mediaId == song.id
            }
        }
        player?.addListener(listener)
        isPlaying = player?.isNowPlaying(song.id) == true
        onDispose { player?.removeListener(listener) }
    }

    val menu = if( navController != null && onLongClick == null ) SongItemMenu( navController, song ) else null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy( 12.dp ),
        modifier = modifier.fillMaxWidth()
                           .clip( RoundedCornerShape(10.dp) )
                           .background( backgroundColor )
                           .conditional( isPlaying ) {
                               background( colorPalette.favoritesOverlay )
                           }
                           // This component must be placed before padding to prevent
                           // ripple effect to only highlight padded area
                           .combinedClickable(
                               onClick = onClick,
                               onLongClick = {
                                   hapticFeedback.performHapticFeedback( HapticFeedbackType.LongPress )

                                   onLongClick?.invoke()
                                   menu?.openMenu()
                               }
                           )
                           .padding(
                               vertical = Dimensions.itemsVerticalPadding,
                               horizontal = 16.dp
                           )
    )
 {
        // Song's thumbnail
        Box(
            Modifier.size( Dimensions.thumbnails.song )
        ) {
            // Actual thumbnail (from cache or fetch from url)
            if( showThumbnail ) {
                ImageCacheFactory.Thumbnail(
                    thumbnailUrl = app.kreate.android.me.knighthat.coil.resolveArtworkUrl(
                        song.id,
                        song.thumbnailUrl
                    ),
                    contentScale = ContentScale.FillHeight
                )
            }

            if( isPlaying )
                NowPlayingSongIndicator(
                    mediaId = song.id,
                    player = binder?.player
                )

            thumbnailOverlay()

            if( song.likedAt != null )
                HeaderIconButton(
                    onClick = {},
                    icon = getLikedIcon(),
                    color = colorPalette().favoritesIcon,
                    iconSize = 12.dp,
                    modifier = Modifier.align( Alignment.BottomStart )
                                       .absoluteOffset( x = (-8).dp )
                )
        }

        // Song's information
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy( 4.dp ),
            modifier = Modifier.weight( 1f )
        ) {
            Row( verticalAlignment = Alignment.CenterVertically ) {
                if (isBlocked) {
                    androidx.compose.material3.Icon(
                        painter = painterResource(R.drawable.blocked_entity),
                        contentDescription = stringResource(
                            if (blockedArtist != null) R.string.blocked_artist_label else R.string.blocked_song_label
                        ),
                        tint = Color(0xFFFF3B30),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.padding(horizontal = 3.dp))
                }
                // Show icon if song is recommended by the algorithm
                if( isRecommended )
                    object: SongIndicator {
                        override val iconId: Int = R.drawable.smart_shuffle
                    }.ToolBarButton()

                val showInPlaylistIndicator by rememberPreference( playlistindicatorKey,false )
                val isInPlaylistScreen = navController != null && NavRoutes.localPlaylist.isHere( navController )
                // Show icon if song belongs to a playlist,
                // except when in playlist.
                if( showInPlaylistIndicator && !isInPlaylistScreen ) {

                    val isExistedInAPlaylist by remember( showInPlaylistIndicator ) {
                        Database.songPlaylistMapTable.isMapped( song.id )
                    }.collectAsState( initial = false, context = Dispatchers.IO )

                    if( isExistedInAPlaylist )
                        object: SongIndicator, Descriptive {
                            override val iconId: Int = R.drawable.add_in_playlist
                            override val messageId: Int = R.string.playlistindicatorinfo2
                            override val sizeDp: Dp = 10.dp
                            override val modifier: Modifier =
                                Modifier.background(colorPalette().accent, CircleShape)
                                        .padding(all = 3.dp)
                            override val color: Color
                                @Composable
                                get() = colorPalette.text

                            override fun onShortClick() = super.onShortClick()
                        }.ToolBarButton()
                }

                if( song.title.startsWith(EXPLICIT_PREFIX) )
                    object: SongIndicator {
                        override val iconId: Int = R.drawable.explicit
                    }.ToolBarButton()

                // Song's name
                SongText(
                    text = cleanPrefix( song.title ),
                    style = typography().xs.semiBold,
                    modifier = Modifier.weight( 1f )
                                       .conditional( !disableScrollingText ) {
                                           basicMarquee( iterations = Int.MAX_VALUE )
                                       }
                )
            }

            Row( verticalAlignment = Alignment.CenterVertically ) {
                // Song's author
                SongText(
                    text = song.cleanArtistsText(),
                    style = typography().xs.semiBold.secondary,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight( 1f )
                                       .conditional( !disableScrollingText ) {
                                           basicMarquee( iterations = Int.MAX_VALUE )
                                       }
                )

                /*
                    Song's duration
                    If it's "null", show --:-- instead of leaving it empty
                 */
               SongText(
                text = song.durationText?.let { durationTextToMillis(it) }?.let { formatAsTime(it) } 
                    ?: song.durationText ?: "✨",
                style = typography().xxs.secondary.medium,
                modifier = Modifier.padding(top = 4.dp, start = 5.dp)
            )
                Spacer( Modifier.padding(horizontal = 4.dp) )

                // Show download icon when song is NOT local
                if( !song.isLocal ) {
                    val cacheState = downloadedStateMedia( song.id )
                    val downloadState = getDownloadState( song.id )

                    val color = when( cacheState ) {
                        DownloadedStateMedia.NOT_CACHED_OR_DOWNLOADED -> colorPalette().textDisabled
                        else                                          -> colorPalette().text
                    }

                    if (downloadState == Download.STATE_DOWNLOADING) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    binder?.cache?.removeResource( song.id )
                                    Database.asyncTransaction {
                                        formatTable.deleteBySongId( song.id )
                                    }
                                    MyDownloadHelper.handleDownload( context, song, true )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val progress = getDownloadProgress(song.id)
                            if (progress > 0.01f && downloadState == Download.STATE_DOWNLOADING) {
                                CircularWavyProgressIndicator(
                                    progress = { progress },
                                    color = colorPalette().accent,
                                    trackColor = colorPalette().textDisabled,
                                    modifier = Modifier.size(DOWNLOAD_INDICATOR_SIZE_NORMAL.dp),
                                    stroke = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { DOWNLOAD_INDICATOR_STROKE_WIDTH.dp.toPx() }),
                                    trackStroke = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { DOWNLOAD_INDICATOR_STROKE_WIDTH.dp.toPx() })
                                )
                            } else {
                                CircularWavyProgressIndicator(
                                    color = colorPalette().accent,
                                    trackColor = colorPalette().textDisabled,
                                    modifier = Modifier.size(DOWNLOAD_INDICATOR_SIZE_NORMAL.dp),
                                    stroke = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { DOWNLOAD_INDICATOR_STROKE_WIDTH.dp.toPx() }),
                                    trackStroke = Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { DOWNLOAD_INDICATOR_STROKE_WIDTH.dp.toPx() })
                                )
                            }
                        }
                    } else {
                        val icon = when( downloadState ) {
                            Download.STATE_REMOVING     -> R.drawable.download
                            else                        -> cacheState.iconId
                        }
                        Box(
                            modifier = Modifier.size(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(
                                icon = icon,
                                color = color,
                                modifier = Modifier.size(20.dp),
                                onClick = {
                                    binder?.cache?.removeResource( song.id )
                                    Database.asyncTransaction {
                                        formatTable.deleteBySongId( song.id )
                                    }
                                    MyDownloadHelper.handleDownload( context, song, true )
                                }
                            )
                            if (cacheState == DownloadedStateMedia.CACHED) {
                                BasicText(
                                    text = "\u273F",
                                    style = typography().xxs.medium.copy(color = androidx.compose.ui.graphics.Color(0xFFF5C542)),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .absoluteOffset(x = 2.dp, y = (-2).dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if( itemSelector != null ) {
            // It must watch for [selectedItems.size] for changes
            // Otherwise, state will stay the same
            val checkedState = remember( itemSelector.size ) {
                mutableStateOf( song in itemSelector )
            }

            if( itemSelector.isActive )
                Checkbox(
                    checked = checkedState.value,
                    onCheckedChange = {
                        checkedState.value = it
                        if ( it )
                            itemSelector.add( song )
                        else
                            itemSelector.remove( song )
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorPalette().accent,
                        uncheckedColor = colorPalette().text
                    ),
                    modifier = Modifier.scale( 0.7f )
                )
        }

        trailingContent?.invoke( this )
    }
}
