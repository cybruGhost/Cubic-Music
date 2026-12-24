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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.components.LocalAppBackdrop
import com.darkxvenom.itune.ui.artist.components.LocalLiquidGlassEnabled
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.rememberLayerBackdrop
import com.darkxvenom.itune.ui.artist.components.isGlassSupported
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.artist.theme.ITubeArtistTheme
import com.darkxvenom.itune.ui.player.EnginePopupPage
import com.darkxvenom.itune.ui.settings.audiolab.AudioFxLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabHubScreen
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabRoute
import com.darkxvenom.itune.ui.settings.audiolab.AudioPassLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.AudioQualityLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.DjConsoleLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.DolbyAtmosLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.EightDAudioLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.EqualizerLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.LowPassLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.NormalizationLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.PipelineLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.ReverbLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.SpatialAudioLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.SpeedPitchLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.TransitionLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.VolumeCurveLabScreen
import com.darkxvenom.itune.ui.settings.audiolab.mixer.BusScreen
import com.darkxvenom.itune.ui.settings.audiolab.mixer.LiveprogEditorScreen
import com.darkxvenom.itune.ui.settings.audiolab.mixer.MixerScreen
import com.darkxvenom.itune.ui.settings.audiolab.stage.StageLabScreen

private fun EnginePopupPage.toAudioLabRoute(): AudioLabRoute = when (this) {
    EnginePopupPage.MAIN -> AudioLabRoute.HUB
    EnginePopupPage.DOLBY_ATMOS -> AudioLabRoute.DOLBY_ATMOS
    EnginePopupPage.EIGHT_D -> AudioLabRoute.EIGHT_D
    EnginePopupPage.SPATIAL -> AudioLabRoute.SPATIAL
    EnginePopupPage.EQUALIZER -> AudioLabRoute.EQUALIZER
    EnginePopupPage.DJ_CONSOLE -> AudioLabRoute.DJ_CONSOLE
    EnginePopupPage.NORMALIZATION -> AudioLabRoute.NORMALIZATION
    EnginePopupPage.BIT_PERFECT -> AudioLabRoute.BIT_PERFECT
    EnginePopupPage.PIPELINE -> AudioLabRoute.PIPELINE
}

private fun AudioLabRoute.parentLabel(): String = when (this) {
    AudioLabRoute.HUB -> "Audio Lab"
    AudioLabRoute.AUDIO_FX -> "Audio FX"
    AudioLabRoute.STAGE -> "3D Sims"
    AudioLabRoute.MIXER -> "Sound Mixer"
    AudioLabRoute.MIXER_BUS -> "Channel"
    AudioLabRoute.LIVEPROG -> "Liveprog"
    AudioLabRoute.EQUALIZER -> "Equalizer"
    AudioLabRoute.TRANSITION -> "Transition"
    AudioLabRoute.QUALITY -> "Audio Quality"
    AudioLabRoute.BIT_PERFECT -> "Bit-Perfect"
    AudioLabRoute.DOLBY_ATMOS -> "Dolby Atmos"
    AudioLabRoute.EIGHT_D -> "8D Audio"
    AudioLabRoute.SPATIAL -> "Spatial"
    AudioLabRoute.LOW_PASS -> "Low-Pass"
    AudioLabRoute.REVERB -> "Reverb"
    AudioLabRoute.SPEED_PITCH -> "Speed & Pitch"
    AudioLabRoute.VOLUME_CURVE -> "Volume Curve"
    AudioLabRoute.DJ_CONSOLE -> "DJ Studio"
    AudioLabRoute.NORMALIZATION -> "Loudness"
    AudioLabRoute.PIPELINE -> "Pipeline"
}

/**
 * Target entry override for [SettingsAudioEffectScreen] when jumping straight to an Audio Lab
 * screen that has no [EnginePopupPage] equivalent (such as Transitions or Low-Pass Filter).
 */
enum class SettingsAudioLabTarget {
    DEFAULT,
    TRANSITION,
    LOW_PASS,
    REVERB,
    SPEED_PITCH,
    VOLUME_CURVE,
}

/**
 * Full-screen Audio Lab studio & Settings audio effects host supporting deep links directly into
 * any effect sub-page or into the animated Audio Lab hub (`Equalizer`, `Audio FX`, `Audio Quality`,
 * `Transition`, `Bit-Perfect Pass`, `DJ Studio`, `Dolby Atmos`, `8D Audio`, `Spatial`, `Normalization`).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun SettingsAudioEffectScreen(
    initialPage: EnginePopupPage,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    startAtTransition: Boolean = false,
    targetOverride: SettingsAudioLabTarget = SettingsAudioLabTarget.DEFAULT,
    onOpenSources: () -> Unit = {},
) {
    val haptics = rememberHaptics()
    val appBackdrop = rememberLayerBackdrop()

    val engineState by AudioEngineManager.state.collectAsStateWithLifecycle()
    val outputState by AudioOutputManager.state.collectAsStateWithLifecycle()
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val vizStats by AudioEngineManager.visualizerManager.stats.collectAsStateWithLifecycle()
    val mixerStateHolder = MixerStore.state.collectAsStateWithLifecycle()
    val mixerState by mixerStateHolder
    val mixerPresets by MixerStore.presets.collectAsStateWithLifecycle()
    var selectedBusId by remember { mutableIntStateOf(0) }
    var selectedSlotUid by remember { mutableLongStateOf(0L) }

    val entryRoute = remember(initialPage, startAtTransition, targetOverride) {
        when {
            targetOverride == SettingsAudioLabTarget.TRANSITION || startAtTransition -> AudioLabRoute.TRANSITION
            targetOverride == SettingsAudioLabTarget.LOW_PASS -> AudioLabRoute.LOW_PASS
            targetOverride == SettingsAudioLabTarget.REVERB -> AudioLabRoute.REVERB
            targetOverride == SettingsAudioLabTarget.SPEED_PITCH -> AudioLabRoute.SPEED_PITCH
            targetOverride == SettingsAudioLabTarget.VOLUME_CURVE -> AudioLabRoute.VOLUME_CURVE
            else -> initialPage.toAudioLabRoute()
        }
    }
    var routeStack by remember(entryRoute) { mutableStateOf(listOf(entryRoute)) }
    var navigatingBack by remember { mutableStateOf(false) }

    fun pushRoute(route: AudioLabRoute) {
        haptics.play(Haptic.Tap)
        if (routeStack.lastOrNull() == route) return
        navigatingBack = false
        routeStack = routeStack + route
    }

    fun popRouteOrExit() {
        haptics.play(Haptic.Tap)
        if (routeStack.size > 1) {
            navigatingBack = true
            routeStack = routeStack.dropLast(1)
        } else {
            onBack()
        }
    }

    BackHandler { popRouteOrExit() }

    val currentRoute = routeStack.lastOrNull() ?: entryRoute
    val backLabel = if (routeStack.size > 1) {
        routeStack[routeStack.size - 2].parentLabel()
    } else {
        stringResource(R.string.ui_settings)
    }

    ITubeArtistTheme {
        CompositionLocalProvider(
            LocalAppBackdrop provides appBackdrop,
            LocalLiquidGlassEnabled provides isGlassSupported(),
        ) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        if (navigatingBack) {
                            (fadeIn(tween(180)) + slideInHorizontally(tween(240)) { -it / 5 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 5 })
                        } else {
                            (fadeIn(tween(180)) + slideInHorizontally(tween(240)) { it / 5 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { -it / 5 })
                        }
                    },
                    label = "audioLabRouteContent",
                ) { route ->
                    when (route) {
                        AudioLabRoute.HUB -> AudioLabHubScreen(
                            engineState = engineState,
                            outputState = outputState,
                            settingsState = settingsState,
                            vizStats = vizStats,
                            hasMiniPlayer = hasMiniPlayer,
                            onNavigate = ::pushRoute,
                            onBack = ::popRouteOrExit,
                            mixerState = mixerState,
                        )
                        AudioLabRoute.AUDIO_FX -> AudioFxLabScreen(
                            engineState = engineState,
                            vizStats = vizStats,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenInner = ::pushRoute,
                            onBack = ::popRouteOrExit,
                            mixerState = mixerState,
                        )
                        AudioLabRoute.STAGE -> StageLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.MIXER -> MixerScreen(
                            stateHolder = mixerStateHolder,
                            presets = mixerPresets,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenBus = { id ->
                                selectedBusId = id
                                pushRoute(AudioLabRoute.MIXER_BUS)
                            },
                            onEditScript = { uid ->
                                selectedSlotUid = uid
                                pushRoute(AudioLabRoute.LIVEPROG)
                            },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.MIXER_BUS -> BusScreen(
                            state = mixerStateHolder,
                            busId = selectedBusId,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onEditScript = { uid ->
                                selectedSlotUid = uid
                                pushRoute(AudioLabRoute.LIVEPROG)
                            },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.LIVEPROG -> LiveprogEditorScreen(
                            state = mixerState,
                            uid = selectedSlotUid,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.EQUALIZER -> EqualizerLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.TRANSITION -> TransitionLabScreen(
                            settingsState = settingsState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.QUALITY -> AudioQualityLabScreen(
                            settingsState = settingsState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenSources = onOpenSources,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.BIT_PERFECT -> AudioPassLabScreen(
                            engineState = engineState,
                            outputState = outputState,
                            settingsState = settingsState,
                            vizStats = vizStats,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenPipeline = { pushRoute(AudioLabRoute.PIPELINE) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.PIPELINE -> PipelineLabScreen(
                            engineState = engineState,
                            outputState = outputState,
                            vizStats = vizStats,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.DOLBY_ATMOS -> DolbyAtmosLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.EIGHT_D -> EightDAudioLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.SPATIAL -> SpatialAudioLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.LOW_PASS -> LowPassLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.REVERB -> ReverbLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.SPEED_PITCH -> SpeedPitchLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.VOLUME_CURVE -> VolumeCurveLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.NORMALIZATION -> NormalizationLabScreen(
                            engineState = engineState,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onOpenAllFx = { pushRoute(AudioLabRoute.AUDIO_FX) },
                            onBack = ::popRouteOrExit,
                        )
                        AudioLabRoute.DJ_CONSOLE -> DjConsoleLabScreen(
                            engineState = engineState,
                            outputState = outputState,
                            vizStats = vizStats,
                            hasMiniPlayer = hasMiniPlayer,
                            backLabel = backLabel,
                            onBack = ::popRouteOrExit,
                        )
                    }
                }
            }
        }
    }
}
