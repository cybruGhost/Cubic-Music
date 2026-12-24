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

package com.darkxvenom.itune.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicCacheManager
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.data.updates.AppUpdateManager
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.Haptics
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.settings.audiolab.rememberLabTime
import com.darkxvenom.itune.ui.settings.audiolab.rememberOnScreen
import com.darkxvenom.itune.ui.settings.audiolab.trackOnScreen
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun SettingsCategoryStudioBody(
    section: SettingsSection,
    state: SettingsUiState,
    activeOutputName: String,
    autoBackupEnabled: Boolean,
    haptics: Haptics,
    onOpenPicker: (SettingsEntry.Picker) -> Unit,
    onOpenSources: () -> Unit,
    onOpenAudioLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (section.id) {
            "audio_playback" -> PlaybackStudioHero(
                state = state,
                activeOutputName = activeOutputName,
                onOpenSources = onOpenSources,
                onOpenAudioLab = onOpenAudioLab,
            )
            "content_settings" -> ContentLocaleHero(state = state)
            "downloads_storage" -> StorageAllocationHero(state = state)
            "library_activity" -> LibrarySyncHero(state = state)
            "backup_restore" -> BackupVaultHero(autoBackupEnabled = autoBackupEnabled)
            "privacy_card" -> PrivacyShieldHero(state = state)
            "notifications_general" -> SystemStatusHero(state = state)
        }

        StudioSectionEntriesCard(
            entries = section.entries,
            haptics = haptics,
            onOpenPicker = onOpenPicker,
        )
    }
}

@Composable
private fun StudioSectionEntriesCard(
    entries: List<SettingsEntry>,
    haptics: Haptics,
    onOpenPicker: (SettingsEntry.Picker) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), shape),
    ) {
        entries.forEachIndexed { index, entry ->
            SettingsEntryRow(
                entry = entry,
                haptics = haptics,
                onOpenPicker = onOpenPicker,
            )
            if (index < entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 54.dp),
                    thickness = 0.5.dp,
                    color = SettingsDividerGrey,
                )
            }
        }
    }
}

@Composable
private fun PlaybackStudioHero(
    state: SettingsUiState,
    activeOutputName: String,
    onOpenSources: () -> Unit,
    onOpenAudioLab: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held) { true }

    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFA2D48).copy(alpha = 0.16f)),
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFFFA2D48), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (state.losslessAudio) {
                        stringResource(R.string.studio_lossless_path)
                    } else {
                        stringResource(R.string.studio_stream_tier, state.audioQuality)
                    },
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = LabColors.Primary,
                )
                Text(
                    text = stringResource(R.string.studio_output_download, activeOutputName, state.downloadQuality),
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LabColors.Stage)
                .trackOnScreen(onScreen),
        ) {
            val count = 28
            val barW = size.width / (count * 1.6f)
            val gap = (size.width - count * barW) / (count + 1)
            val baseAmp = if (state.losslessAudio) 0.78f else 0.48f
            for (i in 0 until count) {
                val wave = 0.45f + 0.55f * (0.5f + 0.5f * sin(time.value * 3.1f + i * 0.45f))
                val h = size.height * baseAmp * wave.coerceIn(0.2f, 0.9f)
                val x = gap + i * (barW + gap)
                val y = (size.height - h) / 2f
                drawRoundRect(
                    color = if (state.losslessAudio) Color(0xFFFA2D48).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.65f),
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CategoryQuickPill(
                icon = Icons.Rounded.Extension,
                label = stringResource(R.string.studio_sources_addons),
                onClick = onOpenSources,
                modifier = Modifier.weight(1f),
            )
            CategoryQuickPill(
                icon = Icons.Rounded.Tune,
                label = stringResource(R.string.settings_audio_lab_studio),
                onClick = onOpenAudioLab,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ContentLocaleHero(state: SettingsUiState) {
    HeroBannerCard(
        icon = Icons.Rounded.Language,
        accent = Color(0xFF5AC8FA),
        title = stringResource(R.string.studio_catalogue_locale),
        subtitle = stringResource(R.string.studio_country_language, state.contentCountry, state.contentLanguage),
        chips = listOf(
            stringResource(R.string.studio_explicit) to stringResource(
                if (state.hideExplicitContent) R.string.studio_filtered else R.string.studio_allowed
            ),
            stringResource(R.string.studio_region) to state.contentCountry.take(12),
        ),
    )
}

@Composable
private fun StorageAllocationHero(state: SettingsUiState) {
    val fontFamily = LocalAppFontFamily.current
    val cachedSongs = MusicCacheManager.cachedTracks.size
    val cachedBytes = MusicCacheManager.totalStorageBytes.longValue
    val cachedLabel = MusicCacheManager.formatStorageSize(cachedBytes)
    val limitMb = MusicCacheManager.maxCacheLimitMB.longValue
    val limitLabel = when (limitMb) {
        500L -> "500 MB"
        1024L -> "1 GB"
        2048L -> "2 GB"
        5120L -> "5 GB"
        10240L -> "10 GB"
        else -> stringResource(R.string.settings_unlimited)
    }
    val fraction by animateFloatAsState(
        targetValue = if (limitMb <= 0L) {
            (cachedBytes / (512f * 1024f * 1024f)).coerceIn(0.05f, 0.85f)
        } else {
            (cachedBytes / (limitMb * 1024f * 1024f)).coerceIn(0.03f, 1f)
        },
        animationSpec = tween(420),
        label = "storageBarFrac",
    )

    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34C759).copy(alpha = 0.16f)),
            ) {
                Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = Color(0xFF34C759), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.studio_cached_label, cachedLabel),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = LabColors.Primary,
                )
                Text(
                    text = stringResource(R.string.studio_cached_meta, cachedSongs, limitLabel, state.cachedSizeLabel),
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(LabColors.Row),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF34C759), Color(0xFF6BD9C4)))),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip(
                label = stringResource(R.string.studio_wifi_only),
                value = stringResource(if (state.downloadOverWifiOnly) R.string.on else R.string.settings_any),
                active = state.downloadOverWifiOnly,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                label = stringResource(R.string.studio_auto_save),
                value = stringResource(if (state.automaticDownloads) R.string.on else R.string.off),
                active = state.automaticDownloads,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LibrarySyncHero(state: SettingsUiState) {
    HeroBannerCard(
        icon = Icons.Rounded.CloudDone,
        accent = Color(0xFF6BD9C4),
        title = stringResource(R.string.studio_library_activity),
        subtitle = stringResource(
            if (state.syncLibrary) R.string.studio_cloud_sync_active_sub else R.string.studio_local_only_sub
        ),
        chips = listOf(
            stringResource(R.string.studio_cloud_sync) to stringResource(
                if (state.syncLibrary) R.string.studio_active else R.string.studio_paused
            ),
            stringResource(R.string.studio_history) to stringResource(
                if (state.useListeningHistory) R.string.on else R.string.off
            ),
            stringResource(R.string.studio_local_likes) to stringResource(
                if (state.addFavoriteSongs) R.string.studio_cloud else R.string.studio_cloud
            ).let {
                if (state.addFavoriteSongs) stringResource(R.string.settings_configured) else stringResource(R.string.studio_cloud)
            },
        ),
    )
}

@Composable
private fun BackupVaultHero(autoBackupEnabled: Boolean) {
    HeroBannerCard(
        icon = Icons.Rounded.Backup,
        accent = Color(0xFF0A84FF),
        title = stringResource(R.string.studio_encrypted_vault),
        subtitle = stringResource(R.string.studio_encrypted_vault_sub),
        chips = listOf(
            stringResource(R.string.studio_auto_daily) to stringResource(
                if (autoBackupEnabled) R.string.studio_scheduled else R.string.off
            ),
            stringResource(R.string.studio_encryption) to "AES",
        ),
    )
}

@Composable
private fun PrivacyShieldHero(state: SettingsUiState) {
    val activeShields = listOf(
        state.pauseSearchHistory,
        state.pauseListeningHistory,
        state.disableScreenshot,
    ).count { it }
    HeroBannerCard(
        icon = if (activeShields > 0) Icons.Rounded.Shield else Icons.Rounded.Lock,
        accent = Color(0xFFBF5AF2),
        title = if (activeShields == 0) {
            stringResource(R.string.studio_standard_privacy)
        } else {
            stringResource(R.string.studio_shields_active, activeShields)
        },
        subtitle = stringResource(R.string.studio_privacy_sub),
        chips = listOf(
            stringResource(R.string.search) to stringResource(
                if (state.pauseSearchHistory) R.string.studio_paused else R.string.studio_recorded
            ),
            stringResource(R.string.studio_history) to stringResource(
                if (state.pauseListeningHistory) R.string.studio_paused else R.string.studio_recorded
            ),
            stringResource(R.string.studio_screen) to stringResource(
                if (state.disableScreenshot) R.string.studio_blocked else R.string.open
            ),
        ),
    )
}

@Composable
private fun SystemStatusHero(state: SettingsUiState) {
    val statusText = stringResource(
        if (state.offlineMode) R.string.studio_offline_active else R.string.studio_online_ready
    )
    HeroBannerCard(
        icon = Icons.Rounded.NotificationsActive,
        accent = Color(0xFFFF9F0A),
        title = "iTune v${AppUpdateManager.installedVersion}",
        subtitle = stringResource(R.string.studio_build_status, AppUpdateManager.installedVersionCode, statusText),
        chips = listOf(
            stringResource(R.string.studio_proxy) to if (state.proxyEnabled) state.proxyType else stringResource(R.string.studio_direct),
            stringResource(R.string.studio_sleep_schedule) to stringResource(
                if (state.autoSleepTimerEnabled) R.string.studio_active else R.string.off
            ),
            stringResource(R.string.studio_dev_mode) to stringResource(
                if (state.developerMode) R.string.on else R.string.off
            ),
        ),
    )
}

@Composable
private fun HeroBannerCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    chips: List<Pair<String, String>>,
) {
    val fontFamily = LocalAppFontFamily.current
    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = (-0.02).em,
                    color = LabColors.Primary,
                )
                Text(
                    text = subtitle,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            chips.forEach { (k, v) ->
                StatusChip(label = k, value = v, active = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = LabColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) LabColors.Primary else LabColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressBounce(interaction, 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = LabColors.Secondary, modifier = Modifier.size(16.dp))
    }
}
