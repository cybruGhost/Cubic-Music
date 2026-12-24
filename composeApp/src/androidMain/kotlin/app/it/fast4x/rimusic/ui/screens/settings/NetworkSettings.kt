package app.it.fast4x.rimusic.ui.screens.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import app.kreate.android.R
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.NavigationBarPosition
import app.it.fast4x.rimusic.ui.components.themed.HeaderWithIcon
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.utils.autoDownloadSongKey
import app.it.fast4x.rimusic.utils.autoDownloadSongWhenAlbumBookmarkedKey
import app.it.fast4x.rimusic.utils.autoDownloadSongWhenLikedKey
import app.it.fast4x.rimusic.utils.isConnectionMeteredEnabledKey
import app.it.fast4x.rimusic.utils.imageQualityFormatKey
import app.it.fast4x.rimusic.enums.ImageQualityFormat
import app.it.fast4x.rimusic.enums.MobileDataMode
import app.it.fast4x.rimusic.utils.navigationBarPositionKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.ui.components.themed.ValueSelectorDialog
import app.it.fast4x.rimusic.utils.audioQualityFormatKey
import app.it.fast4x.rimusic.utils.RestartPlayerService
import app.kreate.android.me.knighthat.coil.*
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import app.it.fast4x.rimusic.utils.isConnectionMetered
import app.it.fast4x.rimusic.utils.mobileDataModeKey
import app.it.fast4x.rimusic.utils.MobileDataPolicy

@ExperimentalAnimationApi
@UnstableApi
@Composable
fun NetworkSettings(
    navController: NavController
) {
    var isConnectionMeteredEnabled by rememberPreference(isConnectionMeteredEnabledKey, false)
    var autoDownloadSong by rememberPreference(autoDownloadSongKey, false)
    var autoDownloadSongWhenLiked by rememberPreference(autoDownloadSongWhenLikedKey, false)
    var autoDownloadSongWhenAlbumBookmarked by rememberPreference(autoDownloadSongWhenAlbumBookmarkedKey, false)
    var audioQualityFormat by rememberPreference(audioQualityFormatKey, AudioQualityFormat.Auto)
    var imageQualityFormat by rememberPreference(imageQualityFormatKey, ImageQualityFormat.Auto)
    var mobileDataMode by rememberPreference(mobileDataModeKey, MobileDataMode.Automatic)
    var restartService by rememberSaveable { mutableStateOf(false) }
    var showAudioQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showImageQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showMobileDataDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    
    var navigationBarPosition by rememberPreference(navigationBarPositionKey, NavigationBarPosition.Bottom)

    val networkQuality by produceState(
        initialValue = ImageCacheFactory.getCurrentNetworkQuality(),
        mobileDataMode,
        imageQualityFormat,
    ) {
        while (true) {
            value = ImageCacheFactory.getCurrentNetworkQuality()
            delay(5000) // Refresh every 5 seconds
        }
    }

    val connectionType by produceState(MobileDataPolicy.connectionType(context), context) {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) return@produceState
        val callback = object : ConnectivityManager.NetworkCallback() {
            private fun refresh() {
                value = MobileDataPolicy.connectionType(context)
            }

            override fun onAvailable(network: Network) = refresh()
            override fun onLost(network: Network) = refresh()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = refresh()
        }
        val registered = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            runCatching { connectivityManager.registerDefaultNetworkCallback(callback) }.isSuccess
        value = MobileDataPolicy.connectionType(context)
        if (registered) {
            try {
                awaitCancellation()
            } finally {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        } else {
            while (true) {
                value = MobileDataPolicy.connectionType(context)
                delay(5000)
            }
        }
    }

    Column(
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (navigationBarPosition == NavigationBarPosition.Left ||
                    navigationBarPosition == NavigationBarPosition.Top ||
                    navigationBarPosition == NavigationBarPosition.Bottom
                ) 1f
                else Dimensions.contentWidthRightBar
            )
            .verticalScroll(rememberScrollState())
    ) {
        HeaderWithIcon(
            title = stringResource(R.string.tab_network),
            iconId = R.drawable.network,
            enabled = false,
            showIcon = true,
            modifier = Modifier,
            onClick = {}
        )

        SettingsDescription(
            text = stringResource(R.string.network_settings_description),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        ) 

        Spacer(modifier = Modifier.height(16.dp))

        // Network Status Section (Informative, non-clickable)
        SettingsSectionCard(
            title = stringResource(R.string.network_status),
            icon = R.drawable.network,
            content = {
                OtherInfoSettingsEntry(
                    title = "Current connection",
                    text = when (connectionType) {
                        MobileDataPolicy.ConnectionType.MobileData ->
                            "Mobile data — ${when (mobileDataMode) {
                                MobileDataMode.Automatic -> "Automatic"
                                MobileDataMode.DataSaver -> "Data Saver"
                                MobileDataMode.HighQuality -> "High Quality"
                            }} is active"
                        MobileDataPolicy.ConnectionType.Wifi -> "Wi-Fi — mobile data setting is inactive"
                        MobileDataPolicy.ConnectionType.Ethernet -> "Ethernet — mobile data setting is inactive"
                        MobileDataPolicy.ConnectionType.Offline -> "Offline"
                        MobileDataPolicy.ConnectionType.Other -> "Other network — mobile data setting is inactive"
                    },
                    icon = R.drawable.network,
                )

                val detectedText = when(networkQuality) {
                    ImageCacheFactory.NetworkQuality.LOW -> stringResource(R.string.network_quality_low)
                    ImageCacheFactory.NetworkQuality.MEDIUM -> stringResource(R.string.network_quality_medium)
                    ImageCacheFactory.NetworkQuality.HIGH -> stringResource(R.string.network_quality_high)
                }
                
                // Image Status
                val effectiveImageQuality = MobileDataPolicy.effectiveImageQuality(context, imageQualityFormat)
                val imageStatusText = if (effectiveImageQuality == ImageQualityFormat.Auto) {
                    stringResource(R.string.audio_quality_auto_fmt, detectedText)
                } else {
                    when(effectiveImageQuality) {
                        ImageQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        ImageQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        ImageQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                        else -> detectedText
                    }
                }

                OtherInfoSettingsEntry(
                    title = stringResource(R.string.image_quality_format),
                    text = imageStatusText,
                    icon = R.drawable.image
                )
                
                // Audio Status
                val effectiveAudioQuality = MobileDataPolicy.effectiveAudioQuality(
                    context = context,
                    configured = audioQualityFormat,
                    connectionMetered = context.isConnectionMetered(),
                )
                val audioStatusText = if (effectiveAudioQuality == AudioQualityFormat.Auto) {
                    stringResource(R.string.audio_quality_auto_fmt, detectedText)
                } else {
                    when(effectiveAudioQuality) {
                        AudioQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        AudioQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        AudioQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                        else -> detectedText
                    }
                }
                
                OtherInfoSettingsEntry(
                    title = stringResource(R.string.audio_quality_format),
                    text = audioStatusText,
                    icon = R.drawable.audio_quality
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Quality Settings Section (Clickable override)
        SettingsSectionCard(
            title = stringResource(R.string.quality),
            icon = R.drawable.audio_quality,
            content = {
                // Audio Quality Entry
                OtherSettingsEntry(
                    title = stringResource(R.string.audio_quality_format),
                    text = when (audioQualityFormat) {
                        AudioQualityFormat.Auto -> stringResource(R.string.audio_quality_automatic)
                        AudioQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        AudioQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        AudioQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                    },
                    icon = R.drawable.speaker,
                    onClick = { showAudioQualityDialog = true }
                )
                
                // Image Quality Entry
                OtherSettingsEntry(
                    title = stringResource(R.string.image_quality_format),
                    text = when (imageQualityFormat) {
                        ImageQualityFormat.Auto -> stringResource(R.string.audio_quality_automatic)
                        ImageQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        ImageQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        ImageQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                    },
                    icon = R.drawable.image,
                    onClick = { showImageQualityDialog = true }
                )
                
                RestartPlayerService(restartService, onRestart = { restartService = false })
            }
        )

        if (showAudioQualityDialog) {
            ValueSelectorDialog(
                title = stringResource(R.string.audio_quality_format),
                values = AudioQualityFormat.values().toList(),
                selectedValue = audioQualityFormat,
                onValueSelected = {
                    audioQualityFormat = it
                    restartService = true
                    showAudioQualityDialog = false
                },
                onDismiss = { showAudioQualityDialog = false },
                valueText = {
                    when (it) {
                        AudioQualityFormat.Auto -> stringResource(R.string.audio_quality_automatic)
                        AudioQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        AudioQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        AudioQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                    }
                }
            )
        }
        
        if (showImageQualityDialog) {
            ValueSelectorDialog(
                title = stringResource(R.string.image_quality_format),
                values = ImageQualityFormat.values().toList(),
                selectedValue = imageQualityFormat,
                onValueSelected = {
                    imageQualityFormat = it
                    showImageQualityDialog = false
                },
                onDismiss = { showImageQualityDialog = false },
                valueText = {
                    when (it) {
                        ImageQualityFormat.Auto -> stringResource(R.string.audio_quality_automatic)
                        ImageQualityFormat.High -> stringResource(R.string.audio_quality_format_high)
                        ImageQualityFormat.Medium -> stringResource(R.string.audio_quality_format_medium)
                        ImageQualityFormat.Low -> stringResource(R.string.audio_quality_format_low)
                    }
                }
            )
        }

        if (showMobileDataDialog) {
            ValueSelectorDialog(
                title = "Mobile data",
                values = MobileDataMode.entries,
                selectedValue = mobileDataMode,
                onValueSelected = {
                    mobileDataMode = it
                    showMobileDataDialog = false
                },
                onDismiss = { showMobileDataDialog = false },
                valueText = {
                    when (it) {
                        MobileDataMode.Automatic -> "Automatic"
                        MobileDataMode.DataSaver -> "Data Saver"
                        MobileDataMode.HighQuality -> "High Quality"
                    }
                },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Connection Settings Section
        SettingsSectionCard(
            title = stringResource(R.string.connection_settings),
            icon = R.drawable.network,
            content = {
                OtherSettingsEntry(
                    title = "Mobile data",
                    text = when (mobileDataMode) {
                        MobileDataMode.Automatic -> "Automatic — up to medium quality on metered mobile data"
                        MobileDataMode.DataSaver -> "Data Saver — low audio, small images, no automatic downloads or Canvas"
                        MobileDataMode.HighQuality -> "High Quality — prefer the best available quality"
                    },
                    icon = R.drawable.network,
                    onClick = { showMobileDataDialog = true },
                )

                OtherSwitchSettingEntry(
                    title = stringResource(R.string.enable_connection_metered),
                    text = stringResource(R.string.info_enable_connection_metered),
                    isChecked = isConnectionMeteredEnabled,
                    onCheckedChange = {
                        isConnectionMeteredEnabled = it
                    },
                    icon = R.drawable.wifi
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Auto Download Settings Section
        SettingsSectionCard(
            title = stringResource(R.string.download),
            icon = R.drawable.arrow_down,
            content = {
                OtherSwitchSettingEntry(
                    title = stringResource(R.string.settings_enable_autodownload_song),
                    text = stringResource(R.string.auto_download_song_description),
                    isChecked = autoDownloadSong,
                    onCheckedChange = {
                        autoDownloadSong = it
                    },
                    icon = R.drawable.download
                )

                AnimatedVisibility(
                    visible = autoDownloadSong,
                    enter = fadeIn(animationSpec = tween(400)) + scaleIn(
                        animationSpec = tween(400),
                        initialScale = 0.9f
                    ),
                    exit = fadeOut(animationSpec = tween(200)) + scaleOut(
                        animationSpec = tween(200),
                        targetScale = 0.9f
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp)
                    ) {
                        OtherSwitchSettingEntry(
                            title = stringResource(R.string.settings_enable_autodownload_song_when_liked),
                            text = stringResource(R.string.auto_download_when_liked_description),
                            isChecked = autoDownloadSongWhenLiked,
                            onCheckedChange = {
                                autoDownloadSongWhenLiked = it
                            },
                            icon = R.drawable.heart
                        )

                        OtherSwitchSettingEntry(
                            title = stringResource(R.string.settings_enable_autodownload_song_when_album_bookmarked),
                            text = stringResource(R.string.auto_download_when_album_bookmarked_description),
                            isChecked = autoDownloadSongWhenAlbumBookmarked,
                            onCheckedChange = {
                                autoDownloadSongWhenAlbumBookmarked = it
                            },
                            icon = R.drawable.bookmark
                        )
                    }
                }
            }
        )

        SettingsGroupSpacer(
            modifier = Modifier.height(Dimensions.bottomSpacer)
        )
    }
}
