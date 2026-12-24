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

package com.darkxvenom.itune.crossmix

import com.darkxvenom.itune.crossmix.FxParams.Companion.OpenHz
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class FxParams {
    var gain = 1f
    var lowCutHz = 0f
    var highCutHz = OpenHz
    var resonance = 0.707f
    var lowBand = 1f
    var midBand = 1f
    var highBand = 1f
    var vocalCenterCut = 0f
    var sideCut = 0f
    var bassCut = 0f
    var echoSend = 0f
    var echoBeats = 0.75f
    var echoFeedback = 0.45f
    var echoTone = 0.6f
    var echoPingPong = false
    var reverbSend = 0f
    var reverbSize = 0.84f
    var reverbFreeze = 0f
    var gateDepth = 0f
    var gateDivision = 4f
    var gateDuty = 0.5f
    var flangerMix = 0f
    var flangerRateHz = 0.3f
    var crush = 0f
    var pan = 0f
    var width = 1f
    var orbit = 0f
    var orbitBeats = 8f
    var noiseLevel = 0f
    var noiseHz = 1_000f
    var deck = Deck.Live
    var deckAmount = 0f
    var deckMark = 0f

    fun reset() {
        gain = 1f; lowCutHz = 0f; highCutHz = OpenHz; resonance = 0.707f
        lowBand = 1f; midBand = 1f; highBand = 1f; vocalCenterCut = 0f; sideCut = 0f; bassCut = 0f
        echoSend = 0f; echoBeats = 0.75f; echoFeedback = 0.45f; echoTone = 0.6f; echoPingPong = false
        reverbSend = 0f; reverbSize = 0.84f; reverbFreeze = 0f
        gateDepth = 0f; gateDivision = 4f; gateDuty = 0.5f
        flangerMix = 0f; flangerRateHz = 0.3f; crush = 0f
        pan = 0f; width = 1f; orbit = 0f; orbitBeats = 8f
        noiseLevel = 0f; noiseHz = 1_000f
        deck = Deck.Live; deckAmount = 0f; deckMark = 0f
    }

    enum class Deck { Live, Loop, SpinBack, TapeStop }

    companion object {
        const val OpenHz = 20_000f
    }
}

enum class CrossmixRole { Outgoing, Incoming }

enum class StyleUse { Everyday, Lift, Fall, Flavour }

enum class CrossmixStyle(
    val label: String,
    val needsBeatMatch: Boolean,
    val entersAtEnd: Boolean,
    val lengths: IntArray,
    val tailBeats: Int = 0,
    val use: StyleUse = StyleUse.Flavour,
) {
    SilkBlend("Silk blend", false, false, intArrayOf(8, 16), use = StyleUse.Everyday),
    BassSwap("Bass swap", true, false, intArrayOf(8, 16, 32), use = StyleUse.Everyday),
    FilterSweep("Filter sweep", false, false, intArrayOf(8, 16), use = StyleUse.Everyday),
    HighPassLift("High-pass lift", false, true, intArrayOf(8, 16), use = StyleUse.Lift),
    EchoOut("Echo out", false, true, intArrayOf(4, 8), tailBeats = 12, use = StyleUse.Everyday),
    DubThrow("Dub throw", false, true, intArrayOf(8), tailBeats = 16),
    ReverbWash("Reverb wash", false, false, intArrayOf(16, 24), tailBeats = 16),
    Backspin("Backspin", false, true, intArrayOf(4, 8), use = StyleUse.Lift),
    RewindWash("Rewind wash", false, true, intArrayOf(8), tailBeats = 12),
    TapeStop("Tape stop", false, true, intArrayOf(4, 8), use = StyleUse.Fall),
    PowerDown("Power down", false, true, intArrayOf(8), tailBeats = 8, use = StyleUse.Fall),
    LoopRoll("Loop roll", false, true, intArrayOf(8, 16), use = StyleUse.Lift),
    StutterGate("Stutter gate", true, false, intArrayOf(16, 32)),
    RiserBuild("Riser build", false, true, intArrayOf(16, 32), tailBeats = 4, use = StyleUse.Lift),
    Downlifter("Downlifter", false, false, intArrayOf(8, 16), tailBeats = 8, use = StyleUse.Fall),
    PhaserGlide("Phaser glide", false, false, intArrayOf(16, 32)),
    LofiMelt("Lo-fi melt", false, false, intArrayOf(16, 24)),
    SpatialOrbit("Spatial orbit", false, false, intArrayOf(16, 32), tailBeats = 8),
    DopplerPass("Doppler pass", false, false, intArrayOf(8, 16)),
    VocalHandoff("Vocal hand-off", false, true, intArrayOf(4, 8), tailBeats = 8, use = StyleUse.Everyday),
    DropCut("Drop cut", true, true, intArrayOf(8, 16), use = StyleUse.Everyday),
    GateFade("Gate fade", true, false, intArrayOf(16, 32)),
    HarmonicGlide("Harmonic glide", true, false, intArrayOf(16, 32), use = StyleUse.Everyday),
    BreakdownBridge("Breakdown bridge", false, false, intArrayOf(16, 24), tailBeats = 4),
    ThunderDrop("Thunder drop", false, true, intArrayOf(8, 16), tailBeats = 12, use = StyleUse.Lift),
    FarAway("Fade to far", false, false, intArrayOf(8, 16), tailBeats = 8, use = StyleUse.Everyday),
    Dampen("Dampen", false, false, intArrayOf(8, 16), tailBeats = 6, use = StyleUse.Everyday);

    fun swapAt(length: Int): Int = if (entersAtEnd) length else length - min(8, length / 2)

    val blendsBoth: Boolean get() = !entersAtEnd && this != FarAway && this != Dampen

    fun evaluate(role: CrossmixRole, beat: Float, length: Float, swap: Float, variation: Int, out: FxParams) {
        out.reset()
        val p = (beat / length).coerceIn(0f, 1f)
        val swapShare = (swap / length).coerceIn(0.1f, 1f)
        val outgoing = role == CrossmixRole.Outgoing
        when (this) {
            SilkBlend -> if (outgoing) {
                out.gain = if (beat <= swap) 1f else fadeOut(ramp(beat, swap, length))
                out.highCutHz = sweepDown(ramp(beat, swap, length).pow(0.8f), OpenHz, 1_600f)
            } else {
                out.gain = fadeIn(ramp(beat, 0f, swap))
                out.lowCutHz = entryHighPass(p, 900f, 0.8f * swapShare)
            }
            BassSwap -> if (outgoing) {
                out.gain = if (beat <= swap) 1f else fadeOut(ramp(beat, swap, length))
                out.highCutHz = sweepDown(ramp(p, 0.3f, 1f), OpenHz, 2_200f)
            } else {
                out.gain = fadeIn(ramp(beat, 0f, swap))
                out.lowCutHz = entryHighPass(p, 520f, 0.9f * swapShare)
            }
            FilterSweep -> if (outgoing) {
                out.highCutHz = sweepDown(p.pow(0.6f), OpenHz, 300f)
                out.resonance = 0.707f + 0.15f * sin(PI.toFloat() * p)
                out.gain = fadeOut(ramp(p, 0.6f, 1f))
            } else {
                out.lowCutHz = entryHighPass(p, 1_200f, 0.6f)
                out.gain = fadeIn(ramp(p, 0f, 0.5f))
            }
            HighPassLift -> if (outgoing) {
                out.lowCutHz = sweepUp(ramp(p, 0f, 1f).pow(1.4f), 20f, 1_900f)
                out.resonance = 0.9f
                out.reverbSend = 0.25f * p
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.25f)
            }
            EchoOut -> if (outgoing) {
                out.echoBeats = 1f
                out.echoSend = ramp(beat, length - 1f, length - 0.05f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.echoFeedback = 0.45f
                out.echoTone = 0.55f
                out.highCutHz = sweepDown(ramp(beat, length - 1f, length), OpenHz, 9_000f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.5f)
                out.lowCutHz = sweepDown(ramp(beat, length, length + 2f), 420f, 0f)
            }
            DubThrow -> if (outgoing) {
                out.echoBeats = 0.5f
                out.echoPingPong = true
                out.echoSend = ramp(beat, length - 6f, length - 1f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.echoFeedback = 0.72f
                out.echoTone = 0.25f
                out.reverbSend = 0.18f * ramp(beat, length - 4f, length)
                out.highCutHz = sweepDown(ramp(beat, length - 4f, length), OpenHz, 1_800f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 1f)
                out.highCutHz = sweepUp(ramp(beat, length, length + 4f), 900f, OpenHz)
            }
            ReverbWash -> if (outgoing) {
                out.reverbSend = 0.95f * smooth(p)
                out.reverbSize = 0.9f
                out.reverbFreeze = ramp(p, 0.8f, 1f) * 0.6f
                out.highCutHz = sweepDown(ramp(p, 0.3f, 1f), OpenHz, 2_200f)
                out.gain = fadeOut(ramp(p, 0.15f, 0.9f))
                out.reverbSend *= cutAt(beat, length + 0.01f).coerceAtLeast(0f)
            } else {
                out.gain = fadeIn(ramp(p, 0.35f, 1f))
                out.highCutHz = sweepUp(ramp(p, 0.35f, 1f), 1_200f, OpenHz)
                out.reverbSend = 0.3f * (1f - ramp(p, 0.6f, 1f))
            }
            Backspin -> if (outgoing) {
                val spinBeats = if (variation % 2 == 0) 2f else 1.5f
                val t = ramp(beat, length - spinBeats, length)
                if (t > 0f) { out.deck = FxParams.Deck.SpinBack; out.deckAmount = t }
                out.highCutHz = sweepDown(t, OpenHz, 2_400f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.12f)
            }
            RewindWash -> if (outgoing) {
                val t = ramp(beat, length - 2f, length)
                if (t > 0f) { out.deck = FxParams.Deck.SpinBack; out.deckAmount = t }
                out.reverbSend = 0.75f * ramp(beat, length - 3f, length - 1f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.reverbSize = 0.92f
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.25f)
                out.highCutHz = sweepUp(ramp(beat, length, length + 4f), 700f, OpenHz)
            }
            TapeStop -> if (outgoing) {
                val stopBeats = if (variation % 2 == 0) 2f else 3f
                val t = ramp(beat, length - stopBeats, length)
                if (t > 0f) { out.deck = FxParams.Deck.TapeStop; out.deckAmount = t }
                out.highCutHz = sweepDown(t, OpenHz, 1_600f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.12f)
            }
            PowerDown -> if (outgoing) {
                val t = ramp(beat, length - 4f, length)
                if (t > 0f) { out.deck = FxParams.Deck.TapeStop; out.deckAmount = t }
                out.highCutHz = sweepDown(t, OpenHz, 900f)
                out.reverbSend = 0.5f * t * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 2f)
                out.lowCutHz = sweepDown(ramp(beat, length, length + 4f), 650f, 0f)
            }
            LoopRoll -> if (outgoing) {
                val rollStart = length - 4f
                if (beat >= rollStart) {
                    val step = (beat - rollStart).toInt().coerceIn(0, 3)
                    out.deck = FxParams.Deck.Loop
                    out.deckAmount = 1f / (1 shl step)
                    out.deckMark = rollStart + step
                }
                out.lowCutHz = sweepUp(ramp(beat, rollStart - 4f, length), 20f, 1_300f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.06f)
            }
            StutterGate -> if (outgoing) {
                out.gateDivision = if (variation % 2 == 0) 4f else 2f
                out.gateDepth = 0.9f * smooth(ramp(p, 0.1f, 0.8f))
                out.gateDuty = 0.55f - 0.3f * p
                out.echoSend = 0.18f * ramp(p, 0.5f, 1f)
                out.echoBeats = 0.25f
                out.gain = fadeOut(ramp(p, 0.75f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0.35f, 0.85f))
            }
            RiserBuild -> if (outgoing) {
                out.noiseLevel = 0.3f * ramp(p, 0.2f, 1f).pow(1.6f) * cutAt(beat, length)
                out.noiseHz = sweepUp(ramp(p, 0.2f, 1f), 350f, 9_000f)
                out.lowCutHz = sweepUp(ramp(p, 0.3f, 1f), 20f, 850f)
                out.reverbSend = 0.35f * ramp(p, 0.4f, 1f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.03f)
                out.lowBand = 1f + 0.18f * (1f - ramp(beat, length, length + 1f))
            }
            Downlifter -> if (outgoing) {
                out.noiseLevel = 0.22f * (1f - ramp(p, 0.05f, 0.6f)) * ramp(p, 0f, 0.05f)
                out.noiseHz = sweepDown(ramp(p, 0f, 0.6f), 7_000f, 280f)
                out.highCutHz = sweepDown(ramp(p, 0f, 0.8f), OpenHz, 600f)
                out.reverbSend = 0.45f * ramp(p, 0.1f, 0.7f)
                out.gain = fadeOut(ramp(p, 0.2f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0.3f, 1f))
                out.highCutHz = sweepUp(ramp(p, 0.3f, 1f), 1_800f, OpenHz)
            }
            PhaserGlide -> if (outgoing) {
                out.flangerMix = 0.65f * smooth(ramp(p, 0f, 0.6f))
                out.flangerRateHz = 0.2f + 0.3f * p
                out.gain = fadeOut(ramp(p, 0.2f, 1f))
            } else {
                out.flangerMix = 0.5f * (1f - ramp(p, 0.4f, 1f))
                out.flangerRateHz = 0.35f
                out.gain = fadeIn(ramp(p, 0f, 0.8f))
            }
            LofiMelt -> if (outgoing) {
                out.crush = 0.85f * smooth(ramp(p, 0f, 0.8f))
                out.highCutHz = sweepDown(ramp(p, 0f, 1f), OpenHz, 2_800f)
                out.width = 1f - 0.6f * p
                out.gain = fadeOut(ramp(p, 0.25f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0.1f, 0.9f))
                out.highCutHz = sweepUp(ramp(p, 0.1f, 1f), 2_800f, OpenHz)
                out.crush = 0.35f * (1f - ramp(p, 0.2f, 0.7f))
            }
            SpatialOrbit -> if (outgoing) {
                out.orbit = smooth(ramp(p, 0f, 0.8f))
                out.orbitBeats = if (variation % 2 == 0) 8f else 16f
                out.width = 1f + 0.6f * p
                out.reverbSend = 0.55f * ramp(p, 0.2f, 1f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.gain = fadeOut(ramp(p, 0.3f, 1f))
            } else {
                out.pan = -0.75f * (1f - smooth(ramp(p, 0.2f, 1f)))
                out.width = 0.3f + 0.7f * ramp(p, 0.3f, 1f)
                out.gain = fadeIn(ramp(p, 0.15f, 0.9f))
            }
            DopplerPass -> if (outgoing) {
                out.pan = 0.85f * smooth(p)
                out.highCutHz = sweepDown(ramp(p, 0.3f, 1f), OpenHz, 1_500f)
                out.gain = fadeOut(ramp(p, 0.2f, 1f))
            } else {
                out.pan = -0.85f * (1f - smooth(p))
                out.highCutHz = sweepUp(ramp(p, 0f, 0.7f), 1_500f, OpenHz)
                out.gain = fadeIn(ramp(p, 0f, 0.8f))
            }
            VocalHandoff -> if (outgoing) {
                out.reverbSend = 0.7f * ramp(beat, length - 1f, length) * cutAt(beat, length + 1f).coerceAtLeast(0f)
                out.reverbSize = 0.88f
                out.gain = cutAt(beat, length + 0.5f)
                out.highCutHz = sweepDown(ramp(beat, length - 1f, length + 0.5f), OpenHz, 3_000f)
            } else {
                out.gain = entry(beat, length, 1f)
                out.lowCutHz = sweepDown(ramp(beat, length, length + 2f), 300f, 0f)
            }
            DropCut -> if (outgoing) {
                out.lowCutHz = sweepUp(ramp(beat, length - 2f, length), 20f, 650f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.03f)
            }
            GateFade -> if (outgoing) {
                out.gateDivision = 2f
                out.gateDepth = smooth(ramp(p, 0f, 0.4f))
                out.gateDuty = 0.9f - 0.75f * p
                out.gain = fadeOut(ramp(p, 0.6f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0f, 0.6f))
            }
            HarmonicGlide -> if (outgoing) {
                out.midBand = 1f - 0.4f * ramp(p, 0.3f, 0.7f)
                out.highCutHz = sweepDown(ramp(p, 0.4f, 1f), OpenHz, 8_000f)
                out.gain = if (beat <= swap) 1f else fadeOut(ramp(beat, swap, length))
            } else {
                out.midBand = 0.5f + 0.5f * ramp(p, 0.3f, 0.7f)
                out.gain = fadeIn(ramp(beat, 0f, swap))
                out.lowCutHz = entryHighPass(p, 320f, 0.8f * swapShare)
            }
            BreakdownBridge -> if (outgoing) {
                out.highCutHz = sweepDown(ramp(p, 0f, 0.35f), OpenHz, 480f)
                out.resonance = 0.85f
                out.reverbSend = 0.3f * ramp(p, 0.2f, 0.7f)
                out.gain = fadeOut(ramp(p, 0.4f, 0.85f))
            } else {
                out.highCutHz = sweepUp(ramp(p, 0.6f, 1f), 480f, OpenHz)
                out.resonance = 0.85f - 0.15f * ramp(p, 0.6f, 1f)
                out.gain = fadeIn(ramp(p, 0.15f, 0.55f))
            }
            FarAway -> if (outgoing) {
                out.recede(smooth(ramp(p, 0f, 0.8f)), if (variation % 2 == 0) -1f else 1f)
                out.gain *= fadeOut(ramp(p, 0.55f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0f, 0.3f))
                out.lowCutHz = entryHighPass(p, 700f, 0.5f)
            }
            Dampen -> if (outgoing) {
                out.recede(0.85f * smooth(ramp(p, 0f, 0.35f)), 0f, room = 0.6f)
                out.gain *= fadeOut(ramp(p, 0.4f, 1f))
            } else {
                out.gain = fadeIn(ramp(p, 0f, 0.3f))
                out.lowCutHz = entryHighPass(p, 500f, 0.4f)
            }
            ThunderDrop -> if (outgoing) {
                out.lowBand = 1f - ramp(beat, length - 2f, length - 1f)
                out.echoBeats = 0.75f
                out.echoSend = 0.7f * ramp(beat, length - 2f, length - 0.5f) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.echoFeedback = 0.55f
                out.reverbSend = 0.45f * ramp(beat, length - 2f, length) * cutAt(beat, length + 0.01f).coerceAtLeast(0f)
                out.gain = cutAt(beat, length)
            } else {
                out.gain = entry(beat, length, 0.03f)
                out.lowBand = 1f + 0.25f * (1f - ramp(beat, length, length + 1f))
            }
        }
        if (!entersAtEnd) {
            val handed = ramp(beat, swap - 0.5f, swap)
            out.bassCut = if (outgoing) handed else 1f - handed
        }
        if (outgoing) {
            val feed = cutAt(beat, length + 1f)
            out.echoSend *= feed
            out.reverbSend *= feed
            out.noiseLevel *= feed
        } else if (beat < 0f) {
            out.gain = 0f
            out.echoSend = 0f
            out.reverbSend = 0f
            out.noiseLevel = 0f
        }
    }

    fun yieldVocals(role: CrossmixRole, beat: Float, length: Float, swap: Float, amount: Float, out: FxParams) {
        val a = amount.coerceIn(0f, 1f)
        if (a <= 0f) return
        val p = (beat / length).coerceIn(0f, 1f)
        if (role == CrossmixRole.Outgoing) {
            out.highCutHz = minOf(out.highCutHz, sweepDown(a * smooth(ramp(p, 0.05f, 0.5f)), OpenHz, 1_600f))
            out.gain *= 1f - 0.25f * a * smooth(ramp(p, 0.1f, 0.6f))
            out.gain *= 1f - a * smooth(ramp(beat, swap, swap + (length - swap) * 0.5f))
        } else if (beat >= 0f) {
            val openBy = (swap / length).coerceIn(0.1f, 1f)
            val top = 700f + 1_700f * a
            out.lowCutHz = max(out.lowCutHz, sweepDown(ramp(p, openBy * (0.3f + 0.4f * a), openBy), top, 0f))
        }
    }
}

private const val RewindMaxMs = 2_500f
private const val TapeStopMaxMs = 3_000f

fun TransportEffect.evaluate(role: CrossmixRole, p: Float, lengthMs: Float, out: FxParams) {
    out.reset()
    val t = p.coerceIn(0f, 1f)
    val leaving = role == CrossmixRole.Outgoing
    when (this) {
        TransportEffect.OFF -> out.gain = if (leaving) 1f - smooth(t) else smooth(t)
        TransportEffect.ECHO -> if (leaving) {
            out.gain = 1f - smooth(ramp(t, 0.05f, 0.7f))
            out.echoBeats = 0.75f
            out.echoSend = 0.85f * smooth(ramp(t, 0f, 0.4f))
            out.echoFeedback = 0.55f + 0.2f * ramp(t, 0.3f, 0.75f)
            out.echoTone = 0.55f - 0.25f * ramp(t, 0.5f, 1f)
            out.highCutHz = sweepDown(ramp(t, 0.45f, 1f), FxParams.OpenHz, 4_500f)
        } else {
            out.gain = smooth(ramp(t, 0f, 0.75f))
            out.echoBeats = 0.5f
            out.echoSend = 0.6f * smooth(ramp(t, 0f, 0.15f)) * (1f - smooth(ramp(t, 0.15f, 0.85f)))
            out.echoFeedback = 0.45f
            out.echoTone = 0.5f
            out.lowCutHz = sweepDown(ramp(t, 0f, 0.6f), 300f, 0f)
        }
        TransportEffect.REWIND -> if (leaving) {
            val spinStart = 1f - min(RewindMaxMs / lengthMs, 0.6f)
            val spin = ramp(t, spinStart, 1f)
            if (spin > 0f) { out.deck = FxParams.Deck.SpinBack; out.deckAmount = spin }
            out.highCutHz = sweepDown(spin, FxParams.OpenHz, 2_400f)
            out.reverbSend = 0.35f * spin
            out.gain = (1f - 0.25f * smooth(ramp(t, 0f, spinStart))) * (1f - smooth(ramp(spin, 0.6f, 1f)))
        } else {
            out.gain = smooth(ramp(t, 0f, 0.8f))
            out.highCutHz = sweepUp(ramp(t, 0f, 0.9f), 700f, FxParams.OpenHz)
            out.reverbSend = 0.4f * smooth(ramp(t, 0f, 0.15f)) * (1f - ramp(t, 0.3f, 1f))
        }
        TransportEffect.TAPE_STOP -> if (leaving) {
            val stopStart = 1f - min(TapeStopMaxMs / lengthMs, 0.7f)
            val stop = ramp(t, stopStart, 1f)
            if (stop > 0f) { out.deck = FxParams.Deck.TapeStop; out.deckAmount = stop }
            out.highCutHz = sweepDown(stop, FxParams.OpenHz, 1_600f)
            out.gain = (1f - 0.2f * smooth(ramp(t, 0f, stopStart))) * (1f - smooth(ramp(stop, 0.7f, 1f)))
        } else {
            out.gain = smooth(ramp(t, 0f, 0.7f))
            out.highCutHz = sweepUp(ramp(t, 0f, 1f), 900f, FxParams.OpenHz)
            out.crush = 0.3f * (1f - ramp(t, 0f, 0.6f))
        }
        TransportEffect.FAR_AWAY -> if (leaving) {
            out.gain = 1f - smooth(ramp(t, 0.5f, 1f))
            out.recede(smooth(ramp(t, 0f, 0.85f)), side = -1f)
        } else {
            out.gain = smooth(ramp(t, 0f, 0.35f))
            out.recede(1f - smooth(ramp(t, 0.1f, 0.95f)), side = 1f)
        }
        TransportEffect.REVERB -> if (leaving) {
            out.gain = 1f - smooth(ramp(t, 0.1f, 0.75f))
            out.reverbSend = 0.9f * smooth(ramp(t, 0f, 0.6f))
            out.reverbSize = 0.9f
            out.reverbFreeze = 0.6f * ramp(t, 0.7f, 1f)
            out.highCutHz = sweepDown(ramp(t, 0.2f, 1f), FxParams.OpenHz, 2_200f)
        } else {
            out.gain = smooth(ramp(t, 0.15f, 0.9f))
            out.reverbSend = 0.6f * smooth(ramp(t, 0f, 0.15f)) * (1f - smooth(ramp(t, 0.3f, 1f)))
            out.highCutHz = sweepUp(ramp(t, 0.1f, 0.9f), 1_200f, FxParams.OpenHz)
        }
        TransportEffect.FILTER -> if (leaving) {
            out.highCutHz = sweepDown(smooth(t), FxParams.OpenHz, 260f)
            out.resonance = 0.707f + 0.55f * sin(PI.toFloat() * t)
            out.gain = 1f - smooth(ramp(t, 0.55f, 1f))
        } else {
            out.lowCutHz = sweepDown(smooth(t), 1_400f, 0f)
            out.resonance = 0.707f + 0.35f * sin(PI.toFloat() * t)
            out.gain = smooth(ramp(t, 0f, 0.5f))
        }
    }
}

internal fun entryHighPass(p: Float, topHz: Float, openBy: Float): Float {
    val remaining = 1f - ramp(p, 0f, openBy)
    if (remaining <= 0f) return 0f
    return 20f * (topHz / 20f).pow(remaining.pow(0.35f))
}

fun headroom(own: Float, other: Float): Float {
    val power = own * own + other * other
    return if (power > 1f) 1f / sqrt(power) else 1f
}

fun FxParams.recede(distance: Float, side: Float, room: Float = 1f) {
    val d = distance.coerceIn(0f, 1f)
    if (d <= 0f) return
    gain *= 10f.pow(-12f * d.pow(1.25f) / 20f)
    highCutHz = minOf(highCutHz, sweep(d.pow(0.85f), FxParams.OpenHz, 950f))
    resonance += (0.62f - resonance) * d
    midBand *= 1f - 0.4f * d
    width *= 1f - 0.8f * d
    pan = (pan + side * 0.6f * d).coerceIn(-1f, 1f)
    reverbSend = max(reverbSend, 0.3f * room * d)
}

internal fun ramp(x: Float, a: Float, b: Float): Float =
    if (b <= a) (if (x >= b) 1f else 0f) else ((x - a) / (b - a)).coerceIn(0f, 1f)

internal fun smooth(x: Float): Float = x * x * (3f - 2f * x)
internal fun fadeOut(x: Float): Float = cos(x.coerceIn(0f, 1f) * PI.toFloat() / 2f)
internal fun fadeIn(x: Float): Float = sin(x.coerceIn(0f, 1f) * PI.toFloat() / 2f)
internal fun cutAt(beat: Float, at: Float): Float = 1f - ramp(beat, at - 0.0625f, at)
internal fun entry(beat: Float, at: Float, overBeats: Float): Float = fadeIn(ramp(beat, at, at + overBeats))
internal fun sweepDown(t: Float, from: Float, to: Float): Float = sweep(t, from, to)
internal fun sweepUp(t: Float, from: Float, to: Float): Float = sweep(t, from, to)

private fun sweep(t: Float, from: Float, to: Float): Float {
    if (t <= 0f) return from
    if (t >= 1f) return to
    val a = from.coerceAtLeast(20f)
    val b = to.coerceAtLeast(20f)
    val value = a * (b / a).pow(t)
    return if (to <= 0f && t >= 0.98f) 0f else value
}
