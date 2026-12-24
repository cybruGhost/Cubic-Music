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

package com.darkxvenom.itune.audio

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaCodecList
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.provider.Settings
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.TransitionEngine
import com.darkxvenom.itune.audio.mixer.MixerAudioProcessor
import com.darkxvenom.itune.audio.mixer.MixerStore
import com.darkxvenom.itune.audio.stage.StageAudioProcessor
import com.darkxvenom.itune.audio.stage.StageListener
import com.darkxvenom.itune.audio.stage.StageNative
import com.darkxvenom.itune.audio.stage.StageObject
import com.darkxvenom.itune.audio.stage.StageOutput
import com.darkxvenom.itune.audio.stage.StageParams
import com.darkxvenom.itune.audio.stage.StagePresets
import com.darkxvenom.itune.audio.stage.StageSettings
import com.darkxvenom.itune.audio.stage.StageSource
import com.darkxvenom.itune.data.library.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

@Immutable
data class EqPresetSpec(
    val name: String,
    val levelsMb: List<Int>,
)

val AirBeatsEqPresets: List<EqPresetSpec> = listOf(
    EqPresetSpec("Flat", listOf(0, 0, 0, 0, 0)),
    EqPresetSpec("Bass+", listOf(850, 650, 150, -100, -200)),
    EqPresetSpec("Treble+", listOf(-200, -100, 150, 650, 850)),
    EqPresetSpec("8D Space", listOf(450, -250, 350, -150, 700)),
    EqPresetSpec("Vocal", listOf(-300, 100, 850, 350, -150)),
    EqPresetSpec("Rock", listOf(650, 250, -250, 350, 700)),
    EqPresetSpec("Pop", listOf(-100, 350, 650, 300, -100)),
    EqPresetSpec("Dance", listOf(750, 500, 0, 350, 600)),
    EqPresetSpec("Electronic", listOf(700, 250, -150, 500, 850)),
    EqPresetSpec("Jazz", listOf(350, 150, 250, 450, 300)),
    EqPresetSpec("Classical", listOf(300, 200, 150, 350, 550)),
    EqPresetSpec("Night", listOf(-350, -150, 150, 250, 100)),
    EqPresetSpec("Low-Pass", listOf(30, 1500, -1500, -1500, -1500)),
)

enum class NormalizationProfile(val label: String, val targetLufs: Float, val baseGainMb: Int) {
    DYNAMIC("Dynamic", -16f, 0),
    STREAMING("Balanced", -14f, 350),
    LOUD("Loud", -11f, 750),
}

@Immutable
data class PlayerPillBadge(
    @param:DrawableRes val iconRes: Int,
    val text: String,
    val isBrandedITune: Boolean,
)
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Immutable
data class AudioEngineUiState(
    val dolbyAtmosEnabled: Boolean = false,
    val dolbyHardwareSupported: Boolean = false,
    val dolbyWidthWide: Boolean = true,
    val eightDAudioEnabled: Boolean = false,
    val eightDAudioLevel: Int = 8,
    val spatialAudioEnabled: Boolean = false,
    val spatialWidth: Float = 2.5f,
    val spatialCrossfeed: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqHardwareAttached: Boolean = false,
    val eqPreset: String = "Flat",
    val eqBandsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val eqFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val eqMinMb: Int = -1500,
    val eqMaxMb: Int = 1500,
    val lowPassFilterEnabled: Boolean = false,
    val lowPassFilterActive: Boolean = false,
    val lowPassAlwaysOn: Boolean = false,
    val lowPassCutoffHz: Float = 900f,
    val lowPassDepth: Float = 1.0f,
    val djEnabled: Boolean = false,
    val djBoostEnabled: Boolean = false,
    val djBoostPercent: Int = 100,
    val echoEnabled: Boolean = false,
    val echoDelayMs: Int = 280,
    val echoFeedback: Float = 0.40f,
    val echoWetMix: Float = 0.45f,
    val echoPingPong: Boolean = true,
    val filterSweep: Float = 0.0f,
    val flangerEnabled: Boolean = false,
    val flangerRate: Float = 0.5f,
    val flangerDepth: Float = 0.5f,
    val saturation: Float = 0.0f,
    val tempoSpeed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val turntableLinked: Boolean = false,
    val normalizationEnabled: Boolean = false,
    val normalizationProfile: NormalizationProfile = NormalizationProfile.STREAMING,
    val normalizationOffsetMb: Int = 0,
    val activeAppliedGainMb: Int = 0,
    val bypassAllEffects: Boolean = false,
    val bitPerfectEnabled: Boolean = false,
    val bitPerfectActive: Boolean = false,
    val pillBadge: PlayerPillBadge = PlayerPillBadge(R.drawable.graphic_eq, "iMusic • 128k", true),
    // Studio / Audio Lab extended DSP states
    val reverb: ReverbSettings = ReverbSettings(),
    val eightDSpeedHz: Float = 0.15f,
    val eightDDepth: Float = 0.85f,
    val eightDReverbLevel: Float = 0.4f,
    val spatialMode: SpatialMode = SpatialMode.CROSSFEED,
    val spatialCutoffHz: Float = 700f,
    val spatialFeedDb: Float = 4.5f,
    val spatialSpeakerAngle: Float = 30f,
    val spatialAmount: Float = 1f,
    val monoEnabled: Boolean = false,
    val loudness: LoudnessSettings = LoudnessSettings(),
    val volumeCurve: VolumeCurveSettings = VolumeCurveSettings(),
    val playbackSpeed: Float = 1f,
    val preservePitch: Boolean = true,
    val pitchSemitones: Float = 0f,
    val eqNodes: List<ParametricEQBand> = StudioEqPresets.flatNodes(),
    val eqPreampDb: Double = 0.0,
    val eqAutoPreamp: Boolean = true,
    val eqPresetId: String? = StudioEqPresets.FlatId,
    val customEqPresets: List<CustomEqPreset> = emptyList(),
    val autoEqCorrection: AutoEqCorrection? = null,
    val autoEqCorrectionEnabled: Boolean = true,
    val fxPresets: List<FxPreset> = emptyList(),
    val activeFxPresetId: String? = null,
    val stage: StageSettings = StageSettings(),
    val stageOutput: StageOutput = StageOutput.PhoneSpeaker,
)

/**
 * Full AirBeats-sourced DSP audio engine manager for iTune:
 * Drives Dolby Atmos spatializer, 8D 360° orbit, Spatial width/crossfeed,
 * Android hardware 5-band Equalizer (dots + sliders), Studio DJ Console (Echo/Mixer/Turntable/200% Boost),
 * LoudnessEnhancer Audio Normalization (Sound Check), Pure Audio Bypass, and USB Bit-Perfect lock.
 */
@UnstableApi
object AudioEngineManager {
    private const val TAG = "AudioEngine"
    private const val PREFS = "itune_audio_engine_prefs"
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    @Volatile
    var stageParams: StageParams = StageParams.Off
        private set

    /**
     * Per-deck isolated DSP processor bundle so primary and transition ExoPlayer instances
     * never contend on shared filter/ring state during zero-lag crossfades or AutoMix overlaps.
     */
    class DeckFxRack internal constructor(
        val mixerProcessor: MixerAudioProcessor,
        val stageProcessor: StageAudioProcessor,
        val djProcessor: DjAudioProcessor,
        val spatialProcessor: SpatialAudioProcessor,
        val eightDProcessor: EightDAudioProcessor,
        val reverbProcessor: ReverbAudioProcessor,
        val loudnessProcessor: LoudnessAudioProcessor,
        val parametricEqProcessor: ParametricEqAudioProcessor,
        val lowPassProcessor: LowPassAudioProcessor,
    ) {
        fun processors(): Array<androidx.media3.common.audio.AudioProcessor> = arrayOf(
            parametricEqProcessor,
            mixerProcessor,
            stageProcessor,
            djProcessor,
            spatialProcessor,
            eightDProcessor,
            reverbProcessor,
            loudnessProcessor,
            lowPassProcessor,
        )
    }

    private val deckRacks = java.util.concurrent.CopyOnWriteArrayList<DeckFxRack>()

    fun createDeckRack(): DeckFxRack {
        val rack = DeckFxRack(
            mixerProcessor = MixerAudioProcessor { MixerStore.active && !_state.value.bypassAllEffects && !(_state.value.bitPerfectEnabled && _state.value.bitPerfectActive) },
            stageProcessor = StageAudioProcessor(
                contextProvider = { appContext },
                paramsProvider = { stageParams },
            ),
            djProcessor = DjAudioProcessor(),
            spatialProcessor = SpatialAudioProcessor(),
            eightDProcessor = EightDAudioProcessor(),
            reverbProcessor = ReverbAudioProcessor(),
            loudnessProcessor = LoudnessAudioProcessor(),
            parametricEqProcessor = ParametricEqAudioProcessor(),
            lowPassProcessor = LowPassAudioProcessor(),
        )
        deckRacks.add(rack)
        syncDeckRack(rack, _state.value)
        return rack
    }

    fun releaseDeckRack(rack: DeckFxRack?) {
        if (rack != null) deckRacks.remove(rack)
    }

    fun primaryStageLevels(): FloatArray {
        for (i in deckRacks.indices.reversed()) {
            val levels = deckRacks[i].stageProcessor.stageLevels
            if (levels.any { it > 0.001f }) return levels
        }
        return stageProcessor.stageLevels
    }

    val mixerProcessor = MixerAudioProcessor { MixerStore.active && !_state.value.bypassAllEffects && !(_state.value.bitPerfectEnabled && _state.value.bitPerfectActive) }
    val stageProcessor = StageAudioProcessor(
        contextProvider = { appContext },
        paramsProvider = { stageParams },
    )
    val djProcessor = DjAudioProcessor()
    val spatialProcessor = SpatialAudioProcessor()
    val eightDProcessor = EightDAudioProcessor()
    val lowPassProcessor = LowPassAudioProcessor()
    val parametricEqProcessor = ParametricEqAudioProcessor()
    val reverbProcessor = ReverbAudioProcessor()
    val loudnessProcessor = LoudnessAudioProcessor()
    val visualizerManager = AudioVisualizerManager(scope)

    private val studioJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val curveSamplingFrequencies = ResponseCurve.logSpaced(120)

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var hardwareEq: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var sessionIdProvider: (() -> Int)? = null
    private var onApplyPlaybackParams: ((PlaybackParameters) -> Unit)? = null
    private var onReapplyVolume: (() -> Unit)? = null
    private var lastAppliedPlaybackParams: PlaybackParameters? = null

    private val _state = MutableStateFlow(AudioEngineUiState())
    val state: StateFlow<AudioEngineUiState> = _state.asStateFlow()

    fun init(
        context: Context,
        getSessionId: () -> Int,
        applyPlaybackParams: (PlaybackParameters) -> Unit,
        reapplyVolume: (() -> Unit)? = null,
    ) {
        val ctx = context.applicationContext
        appContext = ctx
        sessionIdProvider = getSessionId
        onApplyPlaybackParams = applyPlaybackParams
        if (reapplyVolume != null) onReapplyVolume = reapplyVolume

        if (prefs == null) {
            prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            MixerStore.init(ctx)
            loadPersistedState()
            scope.launch {
                AudioOutputManager.state.collectLatest { out ->
                    val cur = _state.value
                    val resolvedOut = StageOutput.fromEntry(ctx, out.activeDevice)
                    if (cur.bitPerfectEnabled != out.bitPerfectEnabled ||
                        cur.bitPerfectActive != out.bitPerfectActive ||
                        cur.stageOutput != resolvedOut
                    ) {
                        _state.value = cur.copy(
                            bitPerfectEnabled = out.bitPerfectEnabled,
                            bitPerfectActive = out.bitPerfectActive,
                            stageOutput = resolvedOut,
                        )
                        reconcileAllEffects()
                    }
                }
            }
        }
        LowPassFilterController.init(ctx)
        reconcileAllEffects()
    }

    fun attachAudioSession(sessionId: Int, isPlaying: Boolean) {
        visualizerManager.isPlaying = isPlaying
        if (sessionId > 0) {
            visualizerManager.start(sessionId)
        }
        if (sessionId > 0 && sessionId != attachedSessionId) {
            // Keep existing effects alive during an active dual-deck crossfade so the retiring
            // deck does not clip mid-blend; only refresh LoudnessEnhancer for the active session.
            val mixingActive = TransitionEngine.active
            if (!mixingActive) {
                releaseEffects()
            } else {
                attachedSessionId = C.AUDIO_SESSION_ID_UNSET
            }
            attachedSessionId = sessionId
            val s = _state.value
            val locked = s.bypassAllEffects || (s.bitPerfectEnabled && s.bitPerfectActive)
            if (!locked && (s.normalizationEnabled || (s.djEnabled && s.djBoostEnabled))) {
                setupLoudnessEnhancer(sessionId)
                reconcileAllEffects()
            }
        }
    }

    fun reloadBackupState() {
        if (prefs == null) return
        loadPersistedState()
        reconcileAllEffects()
    }

    fun updatePlayingState(isPlaying: Boolean) {
        visualizerManager.isPlaying = isPlaying
        val sid = sessionIdProvider?.invoke() ?: C.AUDIO_SESSION_ID_UNSET
        if (isPlaying && sid > 0) {
            visualizerManager.start(sid)
        }
    }

    // ── Master Effect Toggles & Individual Parameter Setters ──

    fun setDolbyAtmosEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("dolby_enabled", enabled)?.apply()
            cur.copy(dolbyAtmosEnabled = enabled)
        }
        appContext?.let { SettingsStore.setBoolean(it, SettingsStore.KEY_DOLBY_ATMOS, enabled) }
    }

    fun setDolbyWidthWide(wide: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("dolby_wide", wide)?.apply()
            cur.copy(dolbyWidthWide = wide)
        }
    }

    fun setEightDAudioEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("eight_d_enabled", enabled)?.apply()
            cur.copy(eightDAudioEnabled = enabled)
        }
    }

    fun setEightDAudioLevel(level: Int) {
        val clamped = level.coerceIn(1, 16)
        val hz = (0.035f + (clamped - 1) * 0.0163f).coerceIn(0.05f, 0.50f)
        val depth = (0.45f + (clamped - 1) * (0.55f / 15f)).coerceIn(0f, 1f)
        val rev = (0.20f + (clamped - 1) * (0.65f / 15f)).coerceIn(0f, 1f)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putInt("eight_d_level", clamped)
                putFloat("eight_d_speed_hz", hz)
                putFloat("eight_d_depth", depth)
                putFloat("eight_d_reverb", rev)
                apply()
            }
            cur.copy(
                eightDAudioLevel = clamped,
                eightDSpeedHz = hz,
                eightDDepth = depth,
                eightDReverbLevel = rev,
                activeFxPresetId = null,
            )
        }
    }

    fun updateEightD(
        enabled: Boolean = _state.value.eightDAudioEnabled,
        speedHz: Float = _state.value.eightDSpeedHz,
        depth: Float = _state.value.eightDDepth,
        reverbLevel: Float = _state.value.eightDReverbLevel,
    ) {
        val sHz = speedHz.coerceIn(0.05f, 0.50f)
        val d = depth.coerceIn(0f, 1f)
        val r = reverbLevel.coerceIn(0f, 1f)
        val derivedLevel = (1 + ((sHz - 0.035f) / 0.0163f).roundToInt()).coerceIn(1, 16)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putBoolean("eight_d_enabled", enabled)
                putInt("eight_d_level", derivedLevel)
                putFloat("eight_d_speed_hz", sHz)
                putFloat("eight_d_depth", d)
                putFloat("eight_d_reverb", r)
                apply()
            }
            cur.copy(
                eightDAudioEnabled = enabled,
                eightDAudioLevel = derivedLevel,
                eightDSpeedHz = sHz,
                eightDDepth = d,
                eightDReverbLevel = r,
                activeFxPresetId = null,
            )
        }
    }

    fun setSpatialAudioEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("spatial_enabled", enabled)?.apply()
            cur.copy(spatialAudioEnabled = enabled, activeFxPresetId = null)
        }
    }

    fun setSpatialWidth(width: Float) {
        val clamped = width.coerceIn(1.0f, 3.0f)
        val amt = ((clamped - 1.0f) / 2.0f).coerceIn(0f, 1f)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putFloat("spatial_width", clamped)
                putFloat("spatial_amount", amt)
                apply()
            }
            cur.copy(spatialWidth = clamped, spatialAmount = amt, activeFxPresetId = null)
        }
    }

    fun setSpatialCrossfeed(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("spatial_crossfeed", enabled)?.apply()
            cur.copy(spatialCrossfeed = enabled, activeFxPresetId = null)
        }
    }

    fun updateSpatial(
        enabled: Boolean = _state.value.spatialAudioEnabled,
        mode: SpatialMode = _state.value.spatialMode,
        cutoffHz: Float = _state.value.spatialCutoffHz,
        feedDb: Float = _state.value.spatialFeedDb,
        speakerAngle: Float = _state.value.spatialSpeakerAngle,
        amount: Float = _state.value.spatialAmount,
    ) {
        val cut = cutoffHz.coerceIn(300f, 1500f)
        val feed = feedDb.coerceIn(1f, 15f)
        val angle = speakerAngle.coerceIn(10f, 90f)
        val amt = amount.coerceIn(0f, 1f)
        val width = (1.0f + amt * 2.0f).coerceIn(1.0f, 3.0f)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putBoolean("spatial_enabled", enabled)
                putString("spatial_mode", mode.name)
                putFloat("spatial_cutoff_hz", cut)
                putFloat("spatial_feed_db", feed)
                putFloat("spatial_speaker_angle", angle)
                putFloat("spatial_amount", amt)
                putFloat("spatial_width", width)
                apply()
            }
            cur.copy(
                spatialAudioEnabled = enabled,
                spatialMode = mode,
                spatialCutoffHz = cut,
                spatialFeedDb = feed,
                spatialSpeakerAngle = angle,
                spatialAmount = amt,
                spatialWidth = width,
                spatialCrossfeed = mode == SpatialMode.CROSSFEED,
                activeFxPresetId = null,
            )
        }
    }

    fun setMonoEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("mono_enabled", enabled)?.apply()
            cur.copy(monoEnabled = enabled, activeFxPresetId = null)
        }
    }

    fun updateReverb(transform: (ReverbSettings) -> ReverbSettings) {
        updateAndSave { cur ->
            val next = transform(cur.reverb)
            prefs?.edit()?.putString("reverb_json", studioJson.encodeToString(next))?.apply()
            cur.copy(reverb = next, activeFxPresetId = null)
        }
    }

    fun updateLoudness(transform: (LoudnessSettings) -> LoudnessSettings) {
        updateAndSave { cur ->
            val next = transform(cur.loudness).let {
                it.copy(boostDb = it.boostDb.coerceIn(0f, 12f), compression = it.compression.coerceIn(0f, 1f))
            }
            prefs?.edit()?.putString("loudness_json", studioJson.encodeToString(next))?.apply()
            cur.copy(loudness = next, activeFxPresetId = null)
        }
    }

    fun updateVolumeCurve(transform: (VolumeCurveSettings) -> VolumeCurveSettings) {
        updateAndSave { cur ->
            val next = transform(cur.volumeCurve).let {
                it.copy(exponent = it.exponent.coerceIn(1f, 4f), limit = it.limit.coerceIn(0.2f, 1f))
            }
            prefs?.edit()?.putString("volume_curve_json", studioJson.encodeToString(next))?.apply()
            cur.copy(volumeCurve = next, activeFxPresetId = null)
        }
        onReapplyVolume?.invoke()
    }

    fun shapeVolume(linearVolume: Float): Float = _state.value.volumeCurve.shape(linearVolume)

    fun updatePlaybackSpeedPitch(
        speed: Float = _state.value.playbackSpeed,
        preservePitch: Boolean = _state.value.preservePitch,
        pitchSemitones: Float = _state.value.pitchSemitones,
    ) {
        val spd = speed.coerceIn(0.5f, 2.0f)
        val semi = pitchSemitones.coerceIn(-12f, 12f)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putFloat("fx_speed", spd)
                putBoolean("fx_preserve_pitch", preservePitch)
                putFloat("fx_pitch_semitones", semi)
                apply()
            }
            cur.copy(
                playbackSpeed = spd,
                preservePitch = preservePitch,
                pitchSemitones = semi,
                activeFxPresetId = null,
            )
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        if (_state.value.bypassAllEffects && enabled) return
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("eq_enabled", enabled)?.apply()
            cur.copy(eqEnabled = enabled)
        }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        if (_state.value.lowPassFilterActive) {
            LowPassFilterController.cancelActiveEffect()
        }
        val cur = _state.value
        if (bandIndex !in cur.eqBandsMb.indices) return
        val clamped = levelMb.coerceIn(cur.eqMinMb, cur.eqMaxMb)
        val updated = cur.eqBandsMb.toMutableList().apply { this[bandIndex] = clamped }
        val updatedNodes = StudioEqPresets.fromFiveBandMb(updated, cur.eqFrequenciesHz)
        prefs?.edit()?.apply {
            putInt("eq_band_$bandIndex", clamped)
            putString("eq_preset", "Custom")
            putString("eq_preset_id", null)
            putString("eq_nodes_json", studioJson.encodeToString(updatedNodes))
            putBoolean("eq_enabled", true)
            apply()
        }
        _state.value = cur.copy(
            eqEnabled = !cur.bypassAllEffects,
            eqPreset = "Custom",
            eqPresetId = null,
            eqBandsMb = updated,
            eqNodes = updatedNodes,
        )
        reconcileAllEffects()
    }

    fun applyEqPreset(preset: EqPresetSpec) {
        if (_state.value.lowPassFilterActive) {
            LowPassFilterController.cancelActiveEffect()
        }
        val cur = _state.value
        val mapped = cur.eqBandsMb.indices.map { idx ->
            preset.levelsMb.getOrElse(idx) { 0 }.coerceIn(cur.eqMinMb, cur.eqMaxMb)
        }
        val nodes = StudioEqPresets.fromFiveBandMb(mapped, cur.eqFrequenciesHz)
        val presetId = StudioEqPresets.BuiltIn.firstOrNull { it.name.equals(preset.name, ignoreCase = true) }?.id
        prefs?.edit()?.apply {
            putBoolean("eq_enabled", preset.name != "Flat")
            putString("eq_preset", preset.name)
            putString("eq_preset_id", presetId)
            putString("eq_nodes_json", studioJson.encodeToString(nodes))
            mapped.forEachIndexed { idx, v -> putInt("eq_band_$idx", v) }
            apply()
        }
        _state.value = cur.copy(
            eqEnabled = !cur.bypassAllEffects && preset.name != "Flat",
            eqPreset = preset.name,
            eqPresetId = presetId,
            eqBandsMb = mapped,
            eqNodes = nodes,
        )
        reconcileAllEffects()
    }

    // ── Studio Parametric EQ, Custom Presets, AutoEQ & FX Presets ──

    fun updateEqNode(index: Int, transform: (ParametricEQBand) -> ParametricEQBand) {
        if (_state.value.lowPassFilterActive) LowPassFilterController.cancelActiveEffect()
        val cur = _state.value
        if (index !in cur.eqNodes.indices) return
        val nextNodes = cur.eqNodes.toMutableList().apply { this[index] = transform(this[index]) }
        val syncedMb = syncFiveBandFromNodes(nextNodes, cur)
        prefs?.edit()?.apply {
            putString("eq_nodes_json", studioJson.encodeToString(nextNodes))
            putString("eq_preset_id", null)
            putString("eq_preset", "Custom")
            syncedMb.forEachIndexed { idx, v -> putInt("eq_band_$idx", v) }
            apply()
        }
        _state.value = cur.copy(
            eqNodes = nextNodes,
            eqPresetId = null,
            eqPreset = "Custom",
            eqBandsMb = syncedMb,
        )
        reconcileAllEffects()
    }

    fun addEqNode(frequency: Double, gain: Double = 0.0): Int {
        val cur = _state.value
        if (cur.eqNodes.size >= ParametricEQ.MAX_BANDS) return -1
        val node = ParametricEQBand(
            frequency = frequency.coerceIn(20.0, 20_000.0),
            gain = gain.coerceIn(-12.0, 12.0),
            q = 1.0,
            filterType = FilterType.PK,
        )
        val nextNodes = cur.eqNodes + node
        prefs?.edit()?.apply {
            putString("eq_nodes_json", studioJson.encodeToString(nextNodes))
            putString("eq_preset_id", null)
            putString("eq_preset", "Custom")
            apply()
        }
        _state.value = cur.copy(eqNodes = nextNodes, eqPresetId = null, eqPreset = "Custom")
        reconcileAllEffects()
        return nextNodes.lastIndex
    }

    fun removeEqNode(index: Int) {
        val cur = _state.value
        if (cur.eqNodes.size <= 1 || index !in cur.eqNodes.indices) return
        val nextNodes = cur.eqNodes.filterIndexed { i, _ -> i != index }
        val syncedMb = syncFiveBandFromNodes(nextNodes, cur)
        prefs?.edit()?.apply {
            putString("eq_nodes_json", studioJson.encodeToString(nextNodes))
            putString("eq_preset_id", null)
            putString("eq_preset", "Custom")
            syncedMb.forEachIndexed { idx, v -> putInt("eq_band_$idx", v) }
            apply()
        }
        _state.value = cur.copy(eqNodes = nextNodes, eqPresetId = null, eqPreset = "Custom", eqBandsMb = syncedMb)
        reconcileAllEffects()
    }

    fun applyStudioEqPreset(id: String) {
        if (_state.value.lowPassFilterActive) LowPassFilterController.cancelActiveEffect()
        val cur = _state.value
        val builtIn = StudioEqPresets.BuiltIn.firstOrNull { it.id == id }
        val custom = cur.customEqPresets.firstOrNull { it.id == id }
        val nextNodes = builtIn?.nodes ?: custom?.nodes ?: return
        val nextPreamp = custom?.preamp ?: cur.eqPreampDb
        val nextName = builtIn?.name ?: custom?.name ?: "Custom"
        val syncedMb = syncFiveBandFromNodes(nextNodes, cur)
        prefs?.edit()?.apply {
            putBoolean("eq_enabled", id != StudioEqPresets.FlatId || cur.eqEnabled)
            putString("eq_preset_id", id)
            putString("eq_preset", nextName)
            putString("eq_nodes_json", studioJson.encodeToString(nextNodes))
            putFloat("eq_preamp_db", nextPreamp.toFloat())
            syncedMb.forEachIndexed { idx, v -> putInt("eq_band_$idx", v) }
            apply()
        }
        _state.value = cur.copy(
            eqEnabled = if (id == StudioEqPresets.FlatId) cur.eqEnabled else !cur.bypassAllEffects,
            eqPresetId = id,
            eqPreset = nextName,
            eqNodes = nextNodes,
            eqPreampDb = nextPreamp,
            eqBandsMb = syncedMb,
        )
        reconcileAllEffects()
    }

    fun setEqPreampDb(db: Double) {
        val clamped = db.coerceIn(-12.0, 6.0)
        updateAndSave { cur ->
            prefs?.edit()?.putFloat("eq_preamp_db", clamped.toFloat())?.apply()
            cur.copy(eqPreampDb = clamped)
        }
    }

    fun setEqAutoPreamp(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("eq_auto_preamp", enabled)?.apply()
            cur.copy(eqAutoPreamp = enabled)
        }
    }

    fun autoHeadroomDb(s: AudioEngineUiState = _state.value): Double {
        if (!s.eqAutoPreamp) return 0.0
        val bands = activeEqBands(s)
        if (bands.isEmpty()) return 0.0
        val response = ResponseCurve(curveSamplingFrequencies).response(bands)
        var worst = 0.0
        for (i in curveSamplingFrequencies.indices) {
            val over = response[i] - PeakLimiter.boostRoomDb(curveSamplingFrequencies[i])
            if (over > worst) worst = over
        }
        return -worst
    }

    fun saveCustomEqPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val cur = _state.value
        val preset = CustomEqPreset(
            id = "user_${System.currentTimeMillis()}",
            name = trimmed,
            nodes = cur.eqNodes,
            preamp = cur.eqPreampDb,
        )
        val updated = cur.customEqPresets + preset
        prefs?.edit()?.apply {
            putString("custom_eq_presets_json", studioJson.encodeToString(updated))
            putString("eq_preset_id", preset.id)
            putString("eq_preset", preset.name)
            apply()
        }
        _state.value = cur.copy(customEqPresets = updated, eqPresetId = preset.id, eqPreset = preset.name)
    }

    fun renameCustomEqPreset(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val cur = _state.value
        val updated = cur.customEqPresets.map { if (it.id == id) it.copy(name = trimmed) else it }
        prefs?.edit()?.putString("custom_eq_presets_json", studioJson.encodeToString(updated))?.apply()
        _state.value = cur.copy(
            customEqPresets = updated,
            eqPreset = if (cur.eqPresetId == id) trimmed else cur.eqPreset,
        )
    }

    fun deleteCustomEqPreset(id: String) {
        val cur = _state.value
        val updated = cur.customEqPresets.filterNot { it.id == id }
        val cleared = cur.eqPresetId == id
        prefs?.edit()?.apply {
            putString("custom_eq_presets_json", studioJson.encodeToString(updated))
            if (cleared) {
                putString("eq_preset_id", null)
                putString("eq_preset", "Custom")
            }
            apply()
        }
        _state.value = cur.copy(
            customEqPresets = updated,
            eqPresetId = if (cleared) null else cur.eqPresetId,
            eqPreset = if (cleared) "Custom" else cur.eqPreset,
        )
    }

    fun setAutoEqCorrection(correction: AutoEqCorrection?) {
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                if (correction == null) remove("autoeq_correction_json")
                else putString("autoeq_correction_json", studioJson.encodeToString(correction))
                apply()
            }
            cur.copy(
                autoEqCorrection = correction,
                eqEnabled = if (correction != null && cur.autoEqCorrectionEnabled) !cur.bypassAllEffects else cur.eqEnabled,
            )
        }
    }

    fun setAutoEqCorrectionEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("autoeq_enabled", enabled)?.apply()
            cur.copy(autoEqCorrectionEnabled = enabled)
        }
    }

    fun saveFxPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val s = _state.value
        val preset = FxPreset(
            id = "fx_${System.currentTimeMillis()}",
            name = trimmed,
            dolbyAtmosEnabled = s.dolbyAtmosEnabled,
            dolbyWidthWide = s.dolbyWidthWide,
            eightDAudioEnabled = s.eightDAudioEnabled,
            eightDSpeedHz = s.eightDSpeedHz,
            eightDDepth = s.eightDDepth,
            eightDReverbLevel = s.eightDReverbLevel,
            spatialAudioEnabled = s.spatialAudioEnabled,
            spatialMode = s.spatialMode,
            spatialCutoffHz = s.spatialCutoffHz,
            spatialFeedDb = s.spatialFeedDb,
            spatialSpeakerAngle = s.spatialSpeakerAngle,
            spatialAmount = s.spatialAmount,
            monoEnabled = s.monoEnabled,
            reverb = s.reverb,
            loudness = s.loudness,
            volumeCurve = s.volumeCurve,
            playbackSpeed = s.playbackSpeed,
            preservePitch = s.preservePitch,
            pitchSemitones = s.pitchSemitones,
        )
        val updated = s.fxPresets + preset
        prefs?.edit()?.apply {
            putString("fx_presets_json", studioJson.encodeToString(updated))
            putString("fx_active_preset_id", preset.id)
            apply()
        }
        _state.value = s.copy(fxPresets = updated, activeFxPresetId = preset.id)
    }

    fun applyFxPreset(id: String) {
        val cur = _state.value
        val p = cur.fxPresets.firstOrNull { it.id == id } ?: return
        val derived8D = (1 + ((p.eightDSpeedHz - 0.035f) / 0.0163f).roundToInt()).coerceIn(1, 16)
        updateAndSave {
            prefs?.edit()?.apply {
                putBoolean("dolby_enabled", p.dolbyAtmosEnabled)
                putBoolean("dolby_wide", p.dolbyWidthWide)
                putBoolean("eight_d_enabled", p.eightDAudioEnabled)
                putInt("eight_d_level", derived8D)
                putFloat("eight_d_speed_hz", p.eightDSpeedHz)
                putFloat("eight_d_depth", p.eightDDepth)
                putFloat("eight_d_reverb", p.eightDReverbLevel)
                putBoolean("spatial_enabled", p.spatialAudioEnabled)
                putString("spatial_mode", p.spatialMode.name)
                putFloat("spatial_cutoff_hz", p.spatialCutoffHz)
                putFloat("spatial_feed_db", p.spatialFeedDb)
                putFloat("spatial_speaker_angle", p.spatialSpeakerAngle)
                putFloat("spatial_amount", p.spatialAmount)
                putFloat("spatial_width", (1.0f + p.spatialAmount * 2.0f).coerceIn(1f, 3f))
                putBoolean("mono_enabled", p.monoEnabled)
                putString("reverb_json", studioJson.encodeToString(p.reverb))
                putString("loudness_json", studioJson.encodeToString(p.loudness))
                putString("volume_curve_json", studioJson.encodeToString(p.volumeCurve))
                putFloat("fx_speed", p.playbackSpeed)
                putBoolean("fx_preserve_pitch", p.preservePitch)
                putFloat("fx_pitch_semitones", p.pitchSemitones)
                putString("fx_active_preset_id", p.id)
                apply()
            }
            cur.copy(
                dolbyAtmosEnabled = p.dolbyAtmosEnabled,
                dolbyWidthWide = p.dolbyWidthWide,
                eightDAudioEnabled = p.eightDAudioEnabled,
                eightDAudioLevel = derived8D,
                eightDSpeedHz = p.eightDSpeedHz,
                eightDDepth = p.eightDDepth,
                eightDReverbLevel = p.eightDReverbLevel,
                spatialAudioEnabled = p.spatialAudioEnabled,
                spatialMode = p.spatialMode,
                spatialCutoffHz = p.spatialCutoffHz,
                spatialFeedDb = p.spatialFeedDb,
                spatialSpeakerAngle = p.spatialSpeakerAngle,
                spatialAmount = p.spatialAmount,
                spatialWidth = (1.0f + p.spatialAmount * 2.0f).coerceIn(1f, 3f),
                spatialCrossfeed = p.spatialMode == SpatialMode.CROSSFEED,
                monoEnabled = p.monoEnabled,
                reverb = p.reverb,
                loudness = p.loudness,
                volumeCurve = p.volumeCurve,
                playbackSpeed = p.playbackSpeed,
                preservePitch = p.preservePitch,
                pitchSemitones = p.pitchSemitones,
                activeFxPresetId = p.id,
            )
        }
        onReapplyVolume?.invoke()
    }

    fun releaseFxPreset() {
        prefs?.edit()?.remove("fx_active_preset_id")?.apply()
        _state.value = _state.value.copy(activeFxPresetId = null)
    }

    fun renameFxPreset(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val cur = _state.value
        val updated = cur.fxPresets.map { if (it.id == id) it.copy(name = trimmed) else it }
        prefs?.edit()?.putString("fx_presets_json", studioJson.encodeToString(updated))?.apply()
        _state.value = cur.copy(fxPresets = updated)
    }

    fun deleteFxPreset(id: String) {
        val cur = _state.value
        val updated = cur.fxPresets.filterNot { it.id == id }
        val activeId = if (cur.activeFxPresetId == id) null else cur.activeFxPresetId
        prefs?.edit()?.apply {
            putString("fx_presets_json", studioJson.encodeToString(updated))
            if (activeId == null) remove("fx_active_preset_id")
            apply()
        }
        _state.value = cur.copy(fxPresets = updated, activeFxPresetId = activeId)
    }

    private fun syncFiveBandFromNodes(nodes: List<ParametricEQBand>, cur: AudioEngineUiState): List<Int> =
        cur.eqFrequenciesHz.mapIndexed { idx, hz ->
            val targetFreq = hz.toDouble()
            val nearest = nodes.minByOrNull { abs(it.frequency - targetFreq) }
            val mb = ((nearest?.gain ?: 0.0) * 100.0).roundToInt()
            mb.coerceIn(cur.eqMinMb, cur.eqMaxMb)
        }

    private fun activeEqBands(s: AudioEngineUiState): List<ParametricEQBand> = buildList {
        addAll(s.eqNodes.filter { it.enabled })
        if (s.autoEqCorrectionEnabled) {
            s.autoEqCorrection?.filters?.filterTo(this) { it.enabled }
        }
    }

    fun setLowPassFilterEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("low_pass_filter_enabled", enabled)?.apply()
            cur.copy(lowPassFilterEnabled = enabled)
        }
        if (enabled) {
            LowPassFilterController.onEffectToggledOn()
        } else {
            LowPassFilterController.cancelActiveEffect()
        }
        appContext?.let { SettingsStore.setBoolean(it, SettingsStore.KEY_LOW_PASS_FILTER, enabled) }
    }

    fun updateLowPassSettings(
        alwaysOn: Boolean = _state.value.lowPassAlwaysOn,
        cutoffHz: Float = _state.value.lowPassCutoffHz,
        depth: Float = _state.value.lowPassDepth,
    ) {
        val cut = cutoffHz.coerceIn(250f, 4000f)
        val dep = depth.coerceIn(0f, 1f)
        if (alwaysOn && _state.value.lowPassFilterActive) {
            LowPassFilterController.cancelActiveEffect()
        }
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putBoolean("low_pass_always_on", alwaysOn)
                putFloat("low_pass_cutoff_hz", cut)
                putFloat("low_pass_depth", dep)
                apply()
            }
            cur.copy(
                lowPassAlwaysOn = alwaysOn,
                lowPassCutoffHz = cut,
                lowPassDepth = dep,
            )
        }
    }

    fun applyLowPassInstant(bands: List<Int>): Boolean {
        val cur = _state.value
        if (cur.bypassAllEffects || (cur.bitPerfectEnabled && cur.bitPerfectActive)) return false
        val levels = cur.eqBandsMb.indices.map { index ->
            bands.getOrElse(index) { 0 }.coerceIn(cur.eqMinMb, cur.eqMaxMb)
        }
        _state.value = cur.copy(
            eqEnabled = true,
            eqPreset = "Low-Pass",
            eqBandsMb = levels,
            lowPassFilterActive = true,
        )
        // Drive the 2-pole Cytomic SVF LowPassAudioProcessor directly on every deck so the sweep
        // stays sample-accurate across track switches and dual-deck overlaps without hardware EQ clicks.
        val lpMix = cur.lowPassDepth.coerceIn(0f, 1f)
        lowPassProcessor.cutoffHz = cur.lowPassCutoffHz
        lowPassProcessor.mix = lpMix
        deckRacks.forEach {
            it.lowPassProcessor.cutoffHz = cur.lowPassCutoffHz
            it.lowPassProcessor.mix = lpMix
        }
        reconcileAllEffects()
        return true
    }

    fun setLowPassProcessorMix(mix: Float) {
        val clamped = mix.coerceIn(0f, 1f)
        lowPassProcessor.mix = clamped
        deckRacks.forEach { it.lowPassProcessor.mix = clamped }
    }

    fun applyLowPassInterpolated(bands: List<Int>) {
        val cur = _state.value
        _state.value = cur.copy(
            eqBandsMb = cur.eqBandsMb.indices.map { index ->
                bands.getOrElse(index) { 0 }.coerceIn(cur.eqMinMb, cur.eqMaxMb)
            },
        )
    }

    fun restoreEqAfterLowPass(
        originalEnabled: Boolean,
        originalPreset: String,
        originalBands: List<Int>,
        bandsAlreadyRestoredGradually: Boolean = false,
    ) {
        lowPassProcessor.mix = 0f
        deckRacks.forEach { it.lowPassProcessor.mix = 0f }
        val cur = _state.value
        hardwareEq?.let { eq ->
            runCatching {
                if (!bandsAlreadyRestoredGradually) {
                    originalBands.forEachIndexed { idx, mb ->
                        if (idx < eq.numberOfBands) {
                            eq.setBandLevel(idx.toShort(), mb.coerceIn(cur.eqMinMb, cur.eqMaxMb).toShort())
                        }
                    }
                }
                eq.enabled = false
            }
        }
        _state.value = cur.copy(
            eqEnabled = originalEnabled,
            eqPreset = originalPreset,
            eqBandsMb = originalBands,
            lowPassFilterActive = false,
        )
        reconcileAllEffects()
    }

    fun resetEqualizer() {
        applyStudioEqPreset(StudioEqPresets.FlatId)
        setEqualizerEnabled(false)
        setEqPreampDb(0.0)
    }

    fun setDjEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("dj_enabled", enabled)?.apply()
            if (!enabled) {
                cur.copy(
                    djEnabled = false,
                    djBoostEnabled = false,
                    djBoostPercent = 100,
                    echoEnabled = false,
                    echoWetMix = 0f,
                    filterSweep = 0f,
                    flangerEnabled = false,
                    saturation = 0f,
                    tempoSpeed = 1.0f,
                    pitch = 1.0f,
                    turntableLinked = false,
                )
            } else {
                cur.copy(djEnabled = true)
            }
        }
    }

    fun setDjBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(100, 200)
        updateAndSave { cur ->
            prefs?.edit()?.apply {
                putInt("dj_boost_percent", clamped)
                putBoolean("dj_boost_enabled", clamped > 100)
                apply()
            }
            cur.copy(
                djEnabled = if (clamped > 100) true else cur.djEnabled,
                djBoostEnabled = clamped > 100,
                djBoostPercent = clamped,
            )
        }
    }

    fun setEchoEnabled(enabled: Boolean) = updateDjField { it.copy(djEnabled = true, echoEnabled = enabled) }
    fun setEchoDelayMs(ms: Int) = updateDjField { it.copy(djEnabled = true, echoDelayMs = ms.coerceIn(40, 800)) }
    fun setEchoFeedback(fb: Float) = updateDjField { it.copy(djEnabled = true, echoFeedback = fb.coerceIn(0.05f, 0.85f)) }
    fun setEchoWetMix(mix: Float) = updateDjField { it.copy(djEnabled = true, echoWetMix = mix.coerceIn(0f, 1f)) }
    fun setEchoPingPong(pp: Boolean) = updateDjField { it.copy(djEnabled = true, echoPingPong = pp) }
    fun setFilterSweep(sweep: Float) = updateDjField { it.copy(djEnabled = true, filterSweep = sweep.coerceIn(-1f, 1f)) }
    fun setFlangerEnabled(on: Boolean) = updateDjField { it.copy(djEnabled = true, flangerEnabled = on) }
    fun setFlangerRate(rate: Float) = updateDjField { it.copy(djEnabled = true, flangerRate = rate.coerceIn(0.1f, 4.0f)) }
    fun setFlangerDepth(depth: Float) = updateDjField { it.copy(djEnabled = true, flangerDepth = depth.coerceIn(0f, 1f)) }
    fun setSaturation(sat: Float) = updateDjField { it.copy(djEnabled = true, saturation = sat.coerceIn(0f, 1f)) }

    fun setDjTempoAndPitch(speed: Float, pitch: Float) {
        val spd = speed.coerceIn(0.5f, 2.0f)
        val pch = pitch.coerceIn(0.5f, 2.0f)
        updateDjField {
            it.copy(
                djEnabled = true,
                tempoSpeed = spd,
                pitch = pch,
            )
        }
    }

    fun setDjTurntableLinked(linked: Boolean) {
        updateDjField { cur ->
            val nextPitch = if (linked) cur.tempoSpeed else cur.pitch
            cur.copy(turntableLinked = linked, pitch = nextPitch)
        }
    }

    fun applyDjPreset(preset: DjPreset) {
        val next = when (preset) {
            DjPreset.DEFAULT -> _state.value.copy(
                djEnabled = false,
                djBoostEnabled = false,
                djBoostPercent = 100,
                echoEnabled = false,
                echoDelayMs = 280,
                echoFeedback = 0.40f,
                echoWetMix = 0f,
                echoPingPong = false,
                filterSweep = 0f,
                flangerEnabled = false,
                flangerRate = 0.5f,
                flangerDepth = 0f,
                saturation = 0f,
                tempoSpeed = 1.0f,
                pitch = 1.0f,
                turntableLinked = false,
            )
            DjPreset.CLUB_BOOTH -> _state.value.copy(
                djEnabled = true,
                djBoostEnabled = true,
                djBoostPercent = 130,
                echoEnabled = true,
                echoDelayMs = 180,
                echoFeedback = 0.30f,
                echoWetMix = 0.35f,
                echoPingPong = true,
                filterSweep = -0.15f,
                flangerEnabled = false,
                saturation = 0.20f,
                tempoSpeed = 1.0f,
                pitch = 1.0f,
            )
            DjPreset.SLOWED_REVERB -> _state.value.copy(
                djEnabled = true,
                echoEnabled = true,
                echoDelayMs = 380,
                echoFeedback = 0.55f,
                echoWetMix = 0.50f,
                echoPingPong = true,
                filterSweep = -0.25f,
                flangerEnabled = false,
                saturation = 0.15f,
                turntableLinked = true,
                tempoSpeed = 0.85f,
                pitch = 0.85f,
            )
            DjPreset.NIGHTCORE -> _state.value.copy(
                djEnabled = true,
                echoEnabled = false,
                filterSweep = 0.20f,
                flangerEnabled = false,
                saturation = 0.10f,
                turntableLinked = true,
                tempoSpeed = 1.25f,
                pitch = 1.25f,
            )
            DjPreset.BASS_BOMB -> _state.value.copy(
                djEnabled = true,
                djBoostEnabled = true,
                djBoostPercent = 160,
                echoEnabled = false,
                filterSweep = -0.35f,
                flangerEnabled = false,
                saturation = 0.40f,
                tempoSpeed = 1.0f,
                pitch = 1.0f,
            )
            DjPreset.LOFI_VINYL -> _state.value.copy(
                djEnabled = true,
                echoEnabled = true,
                echoDelayMs = 120,
                echoFeedback = 0.25f,
                echoWetMix = 0.30f,
                echoPingPong = false,
                filterSweep = -0.50f,
                flangerEnabled = true,
                flangerRate = 0.2f,
                flangerDepth = 0.25f,
                saturation = 0.35f,
                tempoSpeed = 0.95f,
                pitch = 0.95f,
            )
            DjPreset.SPACE_ECHO -> _state.value.copy(
                djEnabled = true,
                echoEnabled = true,
                echoDelayMs = 450,
                echoFeedback = 0.65f,
                echoWetMix = 0.60f,
                echoPingPong = true,
                filterSweep = 0f,
                flangerEnabled = true,
                flangerRate = 0.4f,
                flangerDepth = 0.35f,
                saturation = 0.10f,
                tempoSpeed = 1.0f,
                pitch = 1.0f,
            )
        }
        _state.value = next
        reconcileAllEffects()
    }

    fun setNormalizationEnabled(enabled: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("norm_enabled", enabled)?.apply()
            cur.copy(normalizationEnabled = enabled)
        }
        appContext?.let { SettingsStore.setBoolean(it, SettingsStore.KEY_SOUND_CHECK, enabled) }
    }

    fun setNormalizationProfile(profile: NormalizationProfile) {
        updateAndSave { cur ->
            prefs?.edit()?.putString("norm_profile", profile.name)?.apply()
            cur.copy(normalizationProfile = profile)
        }
    }

    fun setNormalizationOffsetMb(offsetMb: Int) {
        val clamped = offsetMb.coerceIn(-1200, 1200)
        updateAndSave { cur ->
            prefs?.edit()?.putInt("norm_offset_mb", clamped)?.apply()
            cur.copy(normalizationOffsetMb = clamped)
        }
    }

    fun setBypassAllEffects(bypass: Boolean) {
        updateAndSave { cur ->
            prefs?.edit()?.putBoolean("bypass_all", bypass)?.apply()
            cur.copy(bypassAllEffects = bypass)
        }
    }

    fun setBitPerfectEnabled(enabled: Boolean) {
        AudioOutputManager.setBitPerfectEnabled(enabled)
    }

    // ── 3D Sims (Native C++ HRTF Spatial Room) ──

    fun updateStage(transform: (StageSettings) -> StageSettings) {
        updateAndSave { cur ->
            val updated = transform(cur.stage)
            if (updated.enabled) {
                appContext?.let { ctx ->
                    scope.launch(Dispatchers.Default) { StageNative.ensureHrtfLoaded(ctx) }
                }
            }
            prefs?.edit()?.putString("stage_json", studioJson.encodeToString(updated))?.apply()
            cur.copy(stage = updated, activeFxPresetId = null)
        }
    }

    fun updateStageListener(transform: (StageListener) -> StageListener) {
        updateStage { it.copy(listener = transform(it.listener), presetId = null) }
    }

    fun updateStageObject(id: Int, transform: (StageObject) -> StageObject) {
        updateStage { s ->
            s.copy(
                objects = s.objects.map { if (it.id == id) transform(it) else it },
                presetId = null,
            )
        }
    }

    fun addStageObject(source: StageSource): Int? {
        val current = _state.value.stage
        val existing = current.objects.count { it.source == source }
        if (existing >= StageNative.Copies) return null
        val newId = (current.objects.maxOfOrNull { it.id } ?: -1) + 1
        val offset = existing * 0.14f
        val obj = when (source) {
            StageSource.Vocal -> StageObject(newId, source, (0f + offset).coerceIn(-0.9f, 0.9f), 0.42f, 0.45f)
            StageSource.Center -> StageObject(newId, source, (0f - offset).coerceIn(-0.9f, 0.9f), 0.40f, 0.52f)
            StageSource.Left -> StageObject(newId, source, (-0.62f + offset).coerceIn(-0.9f, 0.9f), 0.40f, 0.42f)
            StageSource.Right -> StageObject(newId, source, (0.62f - offset).coerceIn(-0.9f, 0.9f), 0.40f, 0.42f)
            StageSource.Ambience -> StageObject(newId, source, 0f, (0.72f - offset).coerceIn(0.1f, 0.95f), -0.65f, width = 0.7f)
            StageSource.Sub -> StageObject(newId, source, (-0.5f + offset * 2f).coerceIn(-0.9f, 0.9f), 0.06f, 0.55f)
        }
        updateStage { s -> s.copy(objects = s.objects + obj, presetId = null) }
        return newId
    }

    fun removeStageObject(id: Int) {
        updateStage { s -> s.copy(objects = s.objects.filterNot { it.id == id }, presetId = null) }
    }

    fun applyStagePreset(presetId: String) {
        val preset = StagePresets.All.firstOrNull { it.id == presetId } ?: return
        updateStage { StagePresets.apply(it, preset) }
    }

    fun setStageOutputKind(key: String, speaker: Boolean?) {
        updateStage { s ->
            val nextMap = if (speaker == null) s.outputKinds - key else s.outputKinds + (key to speaker)
            s.copy(outputKinds = nextMap)
        }
    }

    fun openSystemDolbyOrAudioEffects(context: Context): Boolean {
        val sid = sessionIdProvider?.invoke() ?: C.AUDIO_SESSION_ID_UNSET
        val candidates = listOf(
            Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                if (sid > 0) putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sid)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            },
            Intent("com.samsung.android.settings.sound.DolbyAtmosActivity"),
            Intent("miui.intent.action.DOLBY_ATMOS"),
            Intent("com.oplus.audio.effect.DOLBY"),
            Intent("com.dolby.intent.action.DAXAPPUI_MAIN"),
            Intent(Settings.ACTION_SOUND_SETTINGS),
        )
        for (intent in candidates) {
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            }
        }
        return false
    }

    fun release() {
        visualizerManager.stop()
        lowPassProcessor.mix = 0f
        releaseEffects()
    }

    // ── Internal DSP Synchronization ──

    private inline fun updateDjField(transform: (AudioEngineUiState) -> AudioEngineUiState) {
        _state.value = transform(_state.value)
        reconcileAllEffects()
    }

    private inline fun updateAndSave(transform: (AudioEngineUiState) -> AudioEngineUiState) {
        _state.value = transform(_state.value)
        reconcileAllEffects()
    }

    private fun syncDeckRack(rack: DeckFxRack, s: AudioEngineUiState) {
        val locked = s.bypassAllEffects || (s.bitPerfectEnabled && s.bitPerfectActive)
        rack.lowPassProcessor.bypass = locked
        rack.lowPassProcessor.cutoffHz = s.lowPassCutoffHz
        if (!locked && s.lowPassAlwaysOn) {
            rack.lowPassProcessor.mix = s.lowPassDepth.coerceIn(0f, 1f)
        } else if (locked || !s.lowPassFilterActive) {
            rack.lowPassProcessor.mix = 0f
        }

        rack.spatialProcessor.bypass = locked || stageParams.enabled
        rack.spatialProcessor.enabled = !locked && !stageParams.enabled && (s.dolbyAtmosEnabled || s.spatialAudioEnabled)
        rack.spatialProcessor.mono = !locked && s.monoEnabled
        rack.spatialProcessor.widthGain = when {
            s.dolbyAtmosEnabled && s.dolbyWidthWide -> 2.75f
            s.dolbyAtmosEnabled -> 2.25f
            else -> s.spatialWidth
        }
        rack.spatialProcessor.crossfeedEnabled = if (s.dolbyAtmosEnabled) true else s.spatialCrossfeed
        rack.spatialProcessor.mode = if (s.dolbyAtmosEnabled) SpatialMode.CROSSFEED else s.spatialMode
        rack.spatialProcessor.cutoffHz = s.spatialCutoffHz
        rack.spatialProcessor.feedDb = s.spatialFeedDb
        rack.spatialProcessor.speakerAngle = s.spatialSpeakerAngle
        rack.spatialProcessor.amount = if (s.dolbyAtmosEnabled) 1.0f else s.spatialAmount

        rack.eightDProcessor.bypass = locked
        rack.eightDProcessor.enabled = !locked && s.eightDAudioEnabled
        rack.eightDProcessor.level = s.eightDAudioLevel
        rack.eightDProcessor.rotationSpeedHzOverride = s.eightDSpeedHz
        rack.eightDProcessor.depthOverride = s.eightDDepth
        rack.eightDProcessor.reverbLevelOverride = s.eightDReverbLevel

        rack.reverbProcessor.bypass = locked
        rack.reverbProcessor.settings = s.reverb
        rack.loudnessProcessor.bypass = locked
        rack.loudnessProcessor.settings = s.loudness

        rack.djProcessor.bypass = locked
        rack.djProcessor.enabled = !locked && s.djEnabled
        rack.djProcessor.echoEnabled = s.echoEnabled
        rack.djProcessor.echoDelayMs = s.echoDelayMs
        rack.djProcessor.echoFeedback = s.echoFeedback
        rack.djProcessor.echoWetMix = s.echoWetMix
        rack.djProcessor.echoPingPong = s.echoPingPong
        rack.djProcessor.filterSweep = s.filterSweep
        rack.djProcessor.flangerEnabled = s.flangerEnabled
        rack.djProcessor.flangerRate = s.flangerRate
        rack.djProcessor.flangerDepth = s.flangerDepth
        rack.djProcessor.saturation = s.saturation

        val parametricActive = !locked && !s.lowPassFilterActive && s.eqEnabled
        rack.parametricEqProcessor.bypass = locked
        if (parametricActive) {
            val bands = activeEqBands(s)
            val totalPreamp = s.eqPreampDb + autoHeadroomDb(s) + (if (s.autoEqCorrectionEnabled) s.autoEqCorrection?.preamp ?: 0.0 else 0.0)
            rack.parametricEqProcessor.applyProfile(ParametricEQ(preamp = totalPreamp, bands = bands))
        } else {
            rack.parametricEqProcessor.disable()
        }
    }

    private fun reconcileAllEffects() {
        val s = _state.value
        val locked = s.bypassAllEffects || (s.bitPerfectEnabled && s.bitPerfectActive)

        // 0. 3D Sims (Native C++ HRTF Spatial Room): takes priority over standard spatializer when enabled
        stageParams = if (locked) StageParams.Off else s.stage.toParams(s.stageOutput.isSpeaker(s.stage))
        deckRacks.forEach { syncDeckRack(it, s) }

        lowPassProcessor.bypass = locked
        lowPassProcessor.cutoffHz = s.lowPassCutoffHz
        if (!locked && s.lowPassAlwaysOn) {
            lowPassProcessor.mix = s.lowPassDepth.coerceIn(0f, 1f)
        } else if (locked || !s.lowPassFilterActive) {
            lowPassProcessor.mix = 0f
        }

        // 1. Spatial, Mono & Dolby Atmos PCM processor
        spatialProcessor.bypass = locked || stageParams.enabled
        spatialProcessor.enabled = !locked && !stageParams.enabled && (s.dolbyAtmosEnabled || s.spatialAudioEnabled)
        spatialProcessor.mono = !locked && s.monoEnabled
        spatialProcessor.widthGain = when {
            s.dolbyAtmosEnabled && s.dolbyWidthWide -> 2.75f
            s.dolbyAtmosEnabled -> 2.25f
            else -> s.spatialWidth
        }
        spatialProcessor.crossfeedEnabled = if (s.dolbyAtmosEnabled) true else s.spatialCrossfeed
        spatialProcessor.mode = if (s.dolbyAtmosEnabled) SpatialMode.CROSSFEED else s.spatialMode
        spatialProcessor.cutoffHz = s.spatialCutoffHz
        spatialProcessor.feedDb = s.spatialFeedDb
        spatialProcessor.speakerAngle = s.spatialSpeakerAngle
        spatialProcessor.amount = if (s.dolbyAtmosEnabled) 1.0f else s.spatialAmount

        // 2. 8D 360° Orbital PCM processor
        eightDProcessor.bypass = locked
        eightDProcessor.enabled = !locked && s.eightDAudioEnabled
        eightDProcessor.level = s.eightDAudioLevel
        eightDProcessor.rotationSpeedHzOverride = s.eightDSpeedHz
        eightDProcessor.depthOverride = s.eightDDepth
        eightDProcessor.reverbLevelOverride = s.eightDReverbLevel

        // 2b. Stereo Freeverb Reverb & Loudness Compressor processors
        reverbProcessor.bypass = locked
        reverbProcessor.settings = s.reverb
        loudnessProcessor.bypass = locked
        loudnessProcessor.settings = s.loudness

        // 3. DJ Studio PCM processor + ExoPlayer speed/pitch (combining DJ Deck & Audio FX Speed)
        djProcessor.bypass = locked
        djProcessor.enabled = !locked && s.djEnabled
        djProcessor.echoEnabled = s.echoEnabled
        djProcessor.echoDelayMs = s.echoDelayMs
        djProcessor.echoFeedback = s.echoFeedback
        djProcessor.echoWetMix = s.echoWetMix
        djProcessor.echoPingPong = s.echoPingPong
        djProcessor.filterSweep = s.filterSweep
        djProcessor.flangerEnabled = s.flangerEnabled
        djProcessor.flangerRate = s.flangerRate
        djProcessor.flangerDepth = s.flangerDepth
        djProcessor.saturation = s.saturation

        val djSpeed = if (!locked && s.djEnabled) s.tempoSpeed else 1.0f
        val djPitch = if (!locked && s.djEnabled) s.pitch else 1.0f
        val fxPitch = if (!locked) {
            if (s.preservePitch) 2f.pow(s.pitchSemitones / 12f) else s.playbackSpeed
        } else {
            1.0f
        }
        val effSpeed = (if (locked) 1.0f else s.playbackSpeed * djSpeed).coerceIn(0.25f, 4.0f)
        val effPitch = (if (locked) 1.0f else fxPitch * djPitch).coerceIn(0.25f, 4.0f)
        val nextParams = PlaybackParameters(effSpeed, effPitch)
        val prevParams = lastAppliedPlaybackParams
        if (prevParams == null ||
            kotlin.math.abs(prevParams.speed - nextParams.speed) > 0.0005f ||
            kotlin.math.abs(prevParams.pitch - nextParams.pitch) > 0.0005f
        ) {
            lastAppliedPlaybackParams = nextParams
            onApplyPlaybackParams?.invoke(nextParams)
        }

        // 4. Parametric 64-bit Biquad EQ (handles multi-node, AutoEQ, Shelf/Pass, Preamp)
        val eq = hardwareEq
        val sid = sessionIdProvider?.invoke() ?: C.AUDIO_SESSION_ID_UNSET
        val parametricActive = !locked && !s.lowPassFilterActive && s.eqEnabled
        parametricEqProcessor.bypass = locked
        if (parametricActive) {
            val bands = activeEqBands(s)
            val totalPreamp = s.eqPreampDb + autoHeadroomDb(s) + (if (s.autoEqCorrectionEnabled) s.autoEqCorrection?.preamp ?: 0.0 else 0.0)
            parametricEqProcessor.applyProfile(ParametricEQ(preamp = totalPreamp, bands = bands))
        } else {
            parametricEqProcessor.disable()
        }

        if (eq != null) {
            runCatching { eq.enabled = false }
        }

        // 5. LoudnessEnhancer (Audio Normalization + Master Boost)
        val normGain = if (!locked && s.normalizationEnabled) {
            (s.normalizationProfile.baseGainMb + s.normalizationOffsetMb).coerceIn(-1200, 1500)
        } else {
            0
        }
        val boostFrac = ((s.djBoostPercent - 100) / 100f).coerceIn(0f, 1f)
        val boostGain = if (!locked && s.djEnabled && s.djBoostEnabled) (boostFrac * 1800).toInt() else 0
        val totalGainMb = (normGain + boostGain).coerceIn(-1200, 3000)

        if (loudnessEnhancer == null && sid > 0 && (totalGainMb != 0 || s.normalizationEnabled || s.djBoostEnabled)) {
            setupLoudnessEnhancer(sid)
        }
        runCatching {
            val le = loudnessEnhancer
            if (le != null) {
                val shouldEnable = !locked && (s.normalizationEnabled || (s.djEnabled && s.djBoostEnabled))
                le.setTargetGain(totalGainMb)
                le.enabled = shouldEnable && totalGainMb != 0
            }
        }

        // 6. Player Quality Pill Badge
        val badge = computePillBadge(s, locked)
        if (_state.value.activeAppliedGainMb != totalGainMb || _state.value.pillBadge != badge) {
            _state.value = _state.value.copy(
                activeAppliedGainMb = totalGainMb,
                pillBadge = badge,
            )
        }
    }

    private fun computePillBadge(s: AudioEngineUiState, locked: Boolean): PlayerPillBadge =
        resolveAudioEnginePillBadge(s, locked)

    private fun setupHardwareEqualizer(sessionId: Int) {
        runCatching {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val count = eq.numberOfBands.toInt().coerceAtLeast(1)
            val cur = _state.value
            val freqs = (0 until count).map { idx -> (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20) }
            val levels = (0 until count).map { idx ->
                cur.eqBandsMb.getOrElse(idx) { 0 }.coerceIn(range[0].toInt(), range[1].toInt())
            }
            levels.forEachIndexed { idx, v -> eq.setBandLevel(idx.toShort(), v.toShort()) }
            val locked = cur.bypassAllEffects || (cur.bitPerfectEnabled && cur.bitPerfectActive)
            eq.enabled = !locked && cur.lowPassFilterActive
            hardwareEq = eq
            _state.value = cur.copy(
                eqHardwareAttached = true,
                eqMinMb = range[0].toInt(),
                eqMaxMb = range[1].toInt(),
                eqFrequenciesHz = freqs,
                eqBandsMb = levels,
            )
        }.onFailure { error ->
            hardwareEq = null
            Log.w(TAG, "Couldn't attach hardware Equalizer; software audio processing will be used", error)
        }
    }

    private fun setupLoudnessEnhancer(sessionId: Int) {
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
        }.onFailure {
            loudnessEnhancer = null
        }
    }

    private fun releaseEffects() {
        runCatching { hardwareEq?.enabled = false; hardwareEq?.release() }
        hardwareEq = null
        runCatching { loudnessEnhancer?.enabled = false; loudnessEnhancer?.release() }
        loudnessEnhancer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun loadPersistedState() {
        val p = prefs ?: return
        val hasAtmosDecoder = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.contains("eac3", ignoreCase = true) }
            }
        }.getOrDefault(false)

        val bands = (0 until 5).map { idx -> p.getInt("eq_band_$idx", 0) }
        val profile = runCatching {
            NormalizationProfile.valueOf(p.getString("norm_profile", NormalizationProfile.STREAMING.name) ?: "")
        }.getOrDefault(NormalizationProfile.STREAMING)
        val reverb = p.getString("reverb_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<ReverbSettings>(raw) }.getOrNull()
        } ?: ReverbSettings()
        val loudness = p.getString("loudness_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<LoudnessSettings>(raw) }.getOrNull()
        } ?: LoudnessSettings()
        val volumeCurve = p.getString("volume_curve_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<VolumeCurveSettings>(raw) }.getOrNull()
        } ?: VolumeCurveSettings()
        val eqNodes = p.getString("eq_nodes_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<List<ParametricEQBand>>(raw) }.getOrNull()
        }?.takeIf { it.isNotEmpty() } ?: StudioEqPresets.fromFiveBandMb(bands)
        val customEqPresets = p.getString("custom_eq_presets_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<List<CustomEqPreset>>(raw) }.getOrNull()
        } ?: emptyList()
        val autoEq = p.getString("autoeq_correction_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<AutoEqCorrection>(raw) }.getOrNull()
        }
        val fxPresets = p.getString("fx_presets_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<List<FxPreset>>(raw) }.getOrNull()
        } ?: emptyList()
        val stageSettings = p.getString("stage_json", null)?.let { raw ->
            runCatching { studioJson.decodeFromString<StageSettings>(raw) }.getOrNull()
        } ?: StageSettings()
        if (stageSettings.enabled) {
            appContext?.let { ctx ->
                scope.launch(Dispatchers.Default) { StageNative.ensureHrtfLoaded(ctx) }
            }
        }
        val initialOut = StageOutput.fromEntry(appContext, AudioOutputManager.state.value.activeDevice)
        val spatialMode = runCatching {
            SpatialMode.valueOf(p.getString("spatial_mode", SpatialMode.CROSSFEED.name) ?: SpatialMode.CROSSFEED.name)
        }.getOrDefault(SpatialMode.CROSSFEED)

        val eightDLevel = p.getInt("eight_d_level", 8).coerceIn(1, 16)
        val eightDSpeedHz = p.getFloat("eight_d_speed_hz", 0.035f + (eightDLevel - 1) * 0.0163f).coerceIn(0.05f, 0.50f)
        val eightDDepth = p.getFloat("eight_d_depth", 0.85f).coerceIn(0f, 1f)
        val eightDReverb = p.getFloat("eight_d_reverb", 0.4f).coerceIn(0f, 1f)

        _state.value = AudioEngineUiState(
            dolbyAtmosEnabled = p.getBoolean("dolby_enabled", false),
            dolbyHardwareSupported = hasAtmosDecoder,
            dolbyWidthWide = p.getBoolean("dolby_wide", true),
            eightDAudioEnabled = p.getBoolean("eight_d_enabled", false),
            eightDAudioLevel = eightDLevel,
            eightDSpeedHz = eightDSpeedHz,
            eightDDepth = eightDDepth,
            eightDReverbLevel = eightDReverb,
            spatialAudioEnabled = p.getBoolean("spatial_enabled", false),
            spatialWidth = p.getFloat("spatial_width", 2.5f).coerceIn(1.0f, 3.0f),
            spatialCrossfeed = p.getBoolean("spatial_crossfeed", true),
            spatialMode = spatialMode,
            spatialCutoffHz = p.getFloat("spatial_cutoff_hz", 700f).coerceIn(300f, 1500f),
            spatialFeedDb = p.getFloat("spatial_feed_db", 4.5f).coerceIn(1f, 15f),
            spatialSpeakerAngle = p.getFloat("spatial_speaker_angle", 30f).coerceIn(10f, 90f),
            spatialAmount = p.getFloat("spatial_amount", 1f).coerceIn(0f, 1f),
            monoEnabled = p.getBoolean("mono_enabled", false),
            eqEnabled = p.getBoolean("eq_enabled", false),
            eqPreset = p.getString("eq_preset", "Flat") ?: "Flat",
            eqPresetId = p.getString("eq_preset_id", StudioEqPresets.FlatId),
            eqBandsMb = bands,
            eqNodes = eqNodes,
            eqPreampDb = p.getFloat("eq_preamp_db", 0f).toDouble().coerceIn(-12.0, 6.0),
            eqAutoPreamp = p.getBoolean("eq_auto_preamp", true),
            customEqPresets = customEqPresets,
            autoEqCorrection = autoEq,
            autoEqCorrectionEnabled = p.getBoolean("autoeq_enabled", true),
            djEnabled = p.getBoolean("dj_enabled", false),
            djBoostEnabled = p.getBoolean("dj_boost_enabled", false),
            djBoostPercent = p.getInt("dj_boost_percent", 100).coerceIn(100, 200),
            normalizationEnabled = p.getBoolean("norm_enabled", false),
            normalizationProfile = profile,
            normalizationOffsetMb = p.getInt("norm_offset_mb", 0).coerceIn(-1200, 1200),
            bypassAllEffects = p.getBoolean("bypass_all", false),
            lowPassFilterEnabled = p.getBoolean("low_pass_filter_enabled", false),
            lowPassAlwaysOn = p.getBoolean("low_pass_always_on", false),
            lowPassCutoffHz = p.getFloat("low_pass_cutoff_hz", 900f).coerceIn(250f, 4000f),
            lowPassDepth = p.getFloat("low_pass_depth", 1.0f).coerceIn(0f, 1f),
            reverb = reverb,
            loudness = loudness,
            volumeCurve = volumeCurve,
            playbackSpeed = p.getFloat("fx_speed", 1f).coerceIn(0.5f, 2f),
            preservePitch = p.getBoolean("fx_preserve_pitch", true),
            pitchSemitones = p.getFloat("fx_pitch_semitones", 0f).coerceIn(-12f, 12f),
            fxPresets = fxPresets,
            activeFxPresetId = p.getString("fx_active_preset_id", null),
            stage = stageSettings,
            stageOutput = initialOut,
        )
    }
}

internal fun resolveAudioEnginePillBadge(
    s: AudioEngineUiState,
    locked: Boolean = s.bypassAllEffects || (s.bitPerfectEnabled && s.bitPerfectActive),
): PlayerPillBadge {
    return when {
        s.bitPerfectActive && s.bitPerfectEnabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_output_bit_perfect,
            text = "Bit-Perfect",
            isBrandedITune = false,
        )
        s.bypassAllEffects -> PlayerPillBadge(
            iconRes = R.drawable.ic_fx_bypass,
            text = "Pure Direct",
            isBrandedITune = false,
        )
        !locked && s.dolbyAtmosEnabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_dolby_atmos,
            text = "Dolby Atmos",
            isBrandedITune = false,
        )
        !locked && s.stage.enabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_fx_spatial,
            text = "3D Sims",
            isBrandedITune = false,
        )
        !locked && s.eightDAudioEnabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_fx_8d,
            text = "${s.eightDAudioLevel}D Audio",
            isBrandedITune = false,
        )
        !locked && s.djEnabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_dj_console,
            text = "DJ Studio",
            isBrandedITune = false,
        )
        !locked && s.reverb.enabled -> PlayerPillBadge(
            iconRes = R.drawable.graphic_eq,
            text = "Reverb",
            isBrandedITune = false,
        )
        !locked && (s.lowPassAlwaysOn || s.lowPassFilterActive) -> PlayerPillBadge(
            iconRes = R.drawable.ic_fx_low_pass,
            text = "Low-Pass",
            isBrandedITune = false,
        )
        !locked && s.spatialAudioEnabled -> PlayerPillBadge(
            iconRes = R.drawable.ic_fx_spatial,
            text = "Spatial Audio",
            isBrandedITune = false,
        )
        else -> PlayerPillBadge(
            iconRes = R.drawable.graphic_eq,
            text = "iMusic • 128k",
            isBrandedITune = true,
        )
    }
}
