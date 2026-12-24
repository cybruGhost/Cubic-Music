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

package com.darkxvenom.itune.ui.settings.audiolab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AudioOutputUiState
import com.darkxvenom.itune.audio.AudioVisualizerStats
import com.darkxvenom.itune.audio.NativeBitPerfectBridge
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.ui.player.AudioEngineSubpageContent
import com.darkxvenom.itune.ui.player.EnginePopupPage
import com.darkxvenom.itune.ui.player.LocalEngineCardSurface
import com.darkxvenom.itune.ui.player.LocalEngineElevatedSurface
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val StreamQualityOptions = listOf(
    SettingsStore.QUALITY_EXTREME,
    SettingsStore.QUALITY_HIGH,
    SettingsStore.QUALITY_MEDIUM,
    SettingsStore.QUALITY_LOW,
)

private val CellularQualityOptions = listOf(
    "High Quality",
    "Standard",
    "Data Saver",
)

private val DownloadQualityOptions = listOf(
    "Best Available",
    "Maximum",
    "High",
    "Standard",
    "Data Saver",
)

private val PcmFormats = listOf(
    "16-bit PCM",
    "32-bit float PCM",
)

@Composable
internal fun AudioQualityLabScreen(
    settingsState: SettingsUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenSources: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val context = LocalContext.current
    val fontFamily = LocalAppFontFamily.current

    val streamQualityLabel = if (settingsState.losslessAudio) "Lossless Max" else settingsState.audioQuality

    AudioLabPage(
        title = LabTitle("Audio", "Quality", secondBadge = if (settingsState.losslessAudio) "LOSSLESS" else null),
        backLabel = backLabel,
        subtitle = "Streaming $streamQualityLabel · Downloads ${settingsState.downloadQuality}",
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
        art = { hidden -> QualityHeaderArt(lossless = settingsState.losslessAudio, hidden = hidden) },
    ) {
        LabSectionLabel("STREAMING")
        LabCard {
            LabToggleRow(
                title = "Lossless Audio",
                subtitle = if (settingsState.losslessAudio) {
                    "Request maximum studio fidelity whenever available"
                } else {
                    "Off · Uses your selected streaming bitrate preset"
                },
                checked = settingsState.losslessAudio,
                leadingDot = true,
                onCheckedChange = { enabled ->
                    SettingsStore.setBoolean(context, SettingsStore.KEY_LOSSLESS_AUDIO, enabled)
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Wi-Fi Streaming Quality",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = LabColors.Secondary,
            )
            Spacer(Modifier.height(6.dp))
            val streamIdx = StreamQualityOptions.indexOf(settingsState.audioQuality).coerceAtLeast(0)
            LabSelect(
                options = if (settingsState.losslessAudio) listOf("Lossless (Maximum Fidelity)") else StreamQualityOptions,
                selectedIndex = if (settingsState.losslessAudio) 0 else streamIdx,
                onSelect = { idx ->
                    if (!settingsState.losslessAudio && idx in StreamQualityOptions.indices) {
                        SettingsStore.setString(context, SettingsStore.KEY_AUDIO_QUALITY, StreamQualityOptions[idx])
                    }
                },
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Cellular Streaming",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = LabColors.Secondary,
            )
            Spacer(Modifier.height(6.dp))
            val cellIdx = CellularQualityOptions.indexOf(settingsState.cellularStreaming).coerceAtLeast(0)
            LabSegmented(
                options = CellularQualityOptions,
                selectedIndex = cellIdx,
                onSelect = { idx ->
                    SettingsStore.setString(context, SettingsStore.KEY_CELLULAR_STREAMING, CellularQualityOptions[idx])
                },
            )
        }

        Spacer(Modifier.height(18.dp))
        LabSectionLabel("OFFLINE & DOWNLOADS")
        LabCard {
            Text(
                text = "Download Quality",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = LabColors.Secondary,
            )
            Spacer(Modifier.height(6.dp))
            val dlIdx = DownloadQualityOptions.indexOf(settingsState.downloadQuality).coerceAtLeast(0)
            LabSelect(
                options = DownloadQualityOptions,
                selectedIndex = dlIdx,
                onSelect = { idx ->
                    SettingsStore.setString(context, SettingsStore.KEY_DOWNLOAD_QUALITY, DownloadQualityOptions[idx])
                },
            )
            Spacer(Modifier.height(12.dp))
            LabToggleRow(
                title = "Download over Wi-Fi Only",
                subtitle = "Prevent mobile data usage while caching tracks",
                checked = settingsState.downloadOverWifiOnly,
                onCheckedChange = { enabled ->
                    SettingsStore.setBoolean(context, SettingsStore.KEY_DOWNLOAD_WIFI_ONLY, enabled)
                },
            )
            Spacer(Modifier.height(6.dp))
            LabToggleRow(
                title = "Upgrade Cached Songs",
                subtitle = if (settingsState.jioSaavnProvider) {
                    "Replace cached streams with higher-fidelity sources"
                } else {
                    "Enable JioSaavn Provider in Sources to upgrade cached tracks"
                },
                checked = settingsState.upgradeCachedSongs,
                onCheckedChange = { enabled ->
                    SettingsStore.setBoolean(context, SettingsStore.KEY_UPGRADE_CACHED, enabled)
                },
            )
        }

        Spacer(Modifier.height(18.dp))
        LabSectionLabel("AUDIO SOURCES")
        LabCard(padding = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenSources)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Manage Streaming Sources",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = LabColors.Primary,
                    )
                    Text(
                        text = if (settingsState.jioSaavnProvider) "YouTube Music + JioSaavn active" else "Configure stream providers & priority",
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        color = LabColors.Secondary,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = LabColors.Secondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun AudioPassLabScreen(
    engineState: AudioEngineUiState,
    outputState: AudioOutputUiState,
    settingsState: SettingsUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenPipeline: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val fontFamily = LocalAppFontFamily.current
    val diagnostics by NativeBitPerfectBridge.diagnostics.collectAsStateWithLifecycle()

    val badge = when {
        outputState.bitPerfectActive -> "BIT-EXACT"
        engineState.bypassAllEffects -> "PURE PASS"
        engineState.bitPerfectEnabled -> "ARMED"
        else -> null
    }
    val activeDeviceName = outputState.activeDevice?.name ?: "Phone Speaker"
    val rateLabel = outputState.activeDevice?.sampleRateLabel ?: "${diagnostics.sampleRateHz / 1000} kHz"

    AudioLabPage(
        title = LabTitle("Bit-Perfect", "Pass", secondBadge = badge),
        backLabel = backLabel,
        subtitle = "$activeDeviceName · $rateLabel · ${settingsState.pcmOutputFormat}",
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
        art = { hidden -> BitPerfectHeaderArt(active = outputState.bitPerfectActive || engineState.bypassAllEffects, hidden = hidden) },
    ) {
        LabSectionLabel("HARDWARE OUTPUT")
        LabCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                outputState.bitPerfectActive -> Color(0xFF8BE07A)
                                outputState.usbDevicePresent -> Color(0xFF6BBAF2)
                                else -> Color(0xFFFFD866)
                            },
                        ),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = activeDeviceName,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = LabColors.Primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = outputState.bitPerfectFormatLabel
                            ?: if (outputState.usbDevicePresent) "USB-C DAC detected ($rateLabel)" else outputState.activeSummary,
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        color = LabColors.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            LabToggleRow(
                title = "USB Bit-Perfect DAC",
                subtitle = if (outputState.bitPerfectActive) {
                    "Locked directly to external DAC hardware"
                } else if (engineState.bitPerfectEnabled) {
                    "Armed · Engages automatically when USB DAC connects"
                } else {
                    "Bypass Android system mixer on compatible USB DACs"
                },
                checked = engineState.bitPerfectEnabled,
                leadingDot = true,
                onCheckedChange = { AudioEngineManager.setBitPerfectEnabled(it) },
            )
            Spacer(Modifier.height(6.dp))
            LabToggleRow(
                title = "Pure Audio Bypass",
                subtitle = "Disable all EQ, Reverb, Spatial & FX for an untouched signal",
                checked = engineState.bypassAllEffects,
                onCheckedChange = { AudioEngineManager.setBypassAllEffects(it) },
            )
        }

        Spacer(Modifier.height(18.dp))
        LabSectionLabel("PCM & NATIVE ENGINE")
        LabCard {
            Text(
                text = "PCM Output Encoding",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = LabColors.Secondary,
            )
            Spacer(Modifier.height(8.dp))
            val pcmIdx = PcmFormats.indexOf(settingsState.pcmOutputFormat).coerceAtLeast(0)
            LabSegmented(
                options = PcmFormats,
                selectedIndex = pcmIdx,
                onSelect = { idx -> MusicPlayerState.setPcmOutputFormat(PcmFormats[idx]) },
            )
            Spacer(Modifier.height(14.dp))
            LabPanel {
                DiagnosticRow("Native DSP", diagnostics.engineName)
                DiagnosticRow("Processing Mode", diagnostics.processingMode)
                DiagnosticRow("Bit Depth", "${diagnostics.inputBitDepth}-bit → ${diagnostics.targetBitDepth}-bit")
                DiagnosticRow("Sample Rate", "${diagnostics.sampleRateHz} Hz")
            }
        }

        Spacer(Modifier.height(18.dp))
        LabSectionLabel("SIGNAL INSPECTION")
        LabCard(padding = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenPipeline)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Inspect Signal Pipeline",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = LabColors.Primary,
                    )
                    Text(
                        text = if (engineState.bypassAllEffects || outputState.bitPerfectActive) {
                            "Direct passthrough · ${diagnostics.sampleRateHz} Hz"
                        } else {
                            "View full DSP chain from decoder to output"
                        },
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp,
                        color = LabColors.Secondary,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = LabColors.Secondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PipelineLabScreen(
    engineState: AudioEngineUiState,
    outputState: AudioOutputUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val context = LocalContext.current
    val currentTrack = MusicPlayerState.currentTrack

    AudioLabPage(
        title = LabTitle("Signal", "Pipeline"),
        backLabel = backLabel,
        subtitle = outputState.activeDevice?.name ?: "Phone Speaker",
        hasMiniPlayer = hasMiniPlayer,
        onBack = onBack,
    ) {
        CompositionLocalProvider(
            LocalEngineCardSurface provides LabColors.Card,
            LocalEngineElevatedSurface provides LabColors.Row,
        ) {
            AudioEngineSubpageContent(
                page = EnginePopupPage.PIPELINE,
                track = currentTrack,
                state = engineState,
                outputState = outputState,
                vizStats = vizStats,
                onOpenSystemDolby = { AudioEngineManager.openSystemDolbyOrAudioEffects(context) },
            )
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            color = LabColors.Secondary,
        )
        Text(
            text = value,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = LabColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QualityHeaderArt(lossless: Boolean, hidden: State<Boolean>) {
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        PictureCanvas { t, clock ->
            if (hidden.value) return@PictureCanvas
            val l = clock.level.level
            val bars = 12
            val barW = size.width / (bars * 1.9f)
            val gap = barW * 0.9f
            val startX = size.width * 0.12f
            val baseY = size.height * 0.78f
            val maxH = size.height * 0.56f
            val accent = if (lossless) Color(0xFFFFD866) else Color(0xFF6BBAF2)
            for (i in 0 until bars) {
                val wave = 0.5f + 0.5f * sin(t * 1.8f + i * 0.55f)
                val h = (0.24f + wave * 0.58f + l * 0.35f).coerceIn(0.18f, 1f) * maxH
                val x = startX + i * (barW + gap)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.22f)),
                    ),
                    topLeft = Offset(x, baseY - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}

@Composable
private fun BitPerfectHeaderArt(active: Boolean, hidden: State<Boolean>) {
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        PictureCanvas { t, clock ->
            if (hidden.value) return@PictureCanvas
            val l = clock.level.level
            val cx = size.width * 0.62f
            val cy = size.height * 0.48f
            val accent = if (active) Color(0xFF8BE07A) else Color(0xFF6BBAF2)
            for (ring in 1..3) {
                val pulse = 1f + 0.08f * sin(t * 1.6f - ring * 0.8f) + l * 0.14f
                val r = size.minDimension * 0.14f * ring * pulse
                drawCircle(
                    color = accent.copy(alpha = (0.48f / ring).coerceIn(0.1f, 0.5f)),
                    radius = r,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                )
            }
            val railY = cy
            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = Offset(size.width * 0.15f, railY),
                end = Offset(size.width * 0.92f, railY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val travel = ((t * 0.35f) % 1f)
            val dotX = size.width * (0.15f + travel * 0.77f)
            val dotGlow = 5.dp.toPx() + abs(sin(t * PI.toFloat())) * 3.dp.toPx()
            drawCircle(color = accent, radius = dotGlow, center = Offset(dotX, railY))
        }
    }
}
