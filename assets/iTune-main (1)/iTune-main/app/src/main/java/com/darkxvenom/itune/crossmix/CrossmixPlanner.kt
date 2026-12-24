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

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CrossmixPlan(
    val style: CrossmixStyle,
    val variation: Int,
    val lengthBeats: Int,
    val swapBeat: Int,
    val outStartMs: Long,
    val outBeatMs: Double,
    val inCueMs: Long,
    val inMediaPerBeat: Double,
    val inSpeed: Float,
    val outSpeed: Float = 1f,
    val beatMatched: Boolean,
    val inStartBeat: Float,
    val yieldAmount: Float = 0f,
    val exactLengthBeats: Float? = null,
    val exactSwapBeat: Float? = null,
    val isPlainFade: Boolean = false,
) {
    val effectiveLengthBeats: Float get() = exactLengthBeats ?: lengthBeats.toFloat()
    val effectiveSwapBeat: Float get() = exactSwapBeat ?: swapBeat.toFloat()
    val effectiveTailBeats: Int get() = if (isPlainFade) 0 else style.tailBeats
    val displayLabel: String get() = if (isPlainFade) "Crossfade" else style.label

    fun inMediaAt(beat: Float): Double = inCueMs + (beat - effectiveSwapBeat) * inMediaPerBeat
    val inStartMs: Long get() = inMediaAt(inStartBeat).toLong().coerceAtLeast(0L)
    fun outMediaAt(beat: Float): Double = outStartMs + beat * outBeatMs
    val outReleaseMs: Long get() = outMediaAt(effectiveLengthBeats + effectiveTailBeats + 1f).toLong()
    val inSettledBeat: Float get() = effectiveLengthBeats + 8f
}

data class CrossmixTrackInput(
    val mediaId: String,
    val durationMs: Long,
    val analysis: TrackAnalysis?,
    val lyrics: String?,
)

object CrossmixPlanner {
    const val MaxLeadMs = 30_000L
    const val MaxEntryMs = 120_000L

    private const val ClashPerBeat = 0.35f
    private const val YieldCost = 0.3f
    private const val MaxOverlapMs = 16_000.0
    private const val MaxCalmOverlapMs = 24_000.0
    private const val MaxUnmatchedOverlapMs = 8_500.0
    private const val MinOverlapMs = 3_500.0
    private const val MinFastOverlapMs = 6_000.0
    private const val MaxSkippedMusicS = 12f
    private const val SharpEnergyChange = 0.3f
    private const val CalmEnergy = 0.45f
    private const val GestureBonus = 0.3f
    private const val AlwaysMixMinOverlapMs = 6_000.0
    private const val NoStretchSpeedUp = 0.0029f
    private const val ForcedBlendMs = 10_000.0

    fun planFixedCrossfade(
        outgoingDurationMs: Long,
        fadeMs: Long,
        outAnalysis: TrackAnalysis? = null,
        inAnalysis: TrackAnalysis? = null,
    ): CrossmixPlan {
        val safeFadeMs = fadeMs.coerceIn(1_000L, max(1_000L, outgoingDurationMs / 3L))
        val naturalEnd = if (outAnalysis != null && outAnalysis.complete && outAnalysis.trailingSilenceStartMs > outgoingDurationMs / 2) {
            min(outgoingDurationMs, outAnalysis.trailingSilenceStartMs)
        } else {
            outgoingDurationMs
        }
        val start = (naturalEnd - safeFadeMs).coerceAtLeast(0L)
        val beats = 16
        val beatMs = safeFadeMs.toDouble() / beats
        val cue = inAnalysis?.leadingSilenceEndMs?.coerceAtMost(MaxEntryMs) ?: 0L
        return CrossmixPlan(
            style = CrossmixStyle.SilkBlend,
            variation = 0,
            lengthBeats = beats,
            swapBeat = beats / 2,
            outStartMs = start,
            outBeatMs = beatMs,
            inCueMs = (cue + (beats / 2.0) * beatMs).toLong(),
            inMediaPerBeat = beatMs,
            inSpeed = 1f,
            outSpeed = 1f,
            beatMatched = false,
            inStartBeat = 0f,
            isPlainFade = true,
        )
    }

    fun plan(
        outgoing: CrossmixTrackInput,
        incoming: CrossmixTrackInput,
        settings: CrossmixSettings = CrossmixSettings.Default,
    ): CrossmixPlan {
        val out = outgoing.analysis
        val inc = incoming.analysis
        val naturalEnd = naturalEnd(outgoing)
        val windowStart = (outgoing.durationMs - MaxLeadMs).coerceAtLeast(0L)

        fun noPlan() = if (settings.alwaysMix) {
            forcedBlend(outgoing, incoming, naturalEnd, out)
        } else {
            smoothFade(outgoing, incoming, naturalEnd)
        }
        if (out == null || !out.isBeatReliable) return noPlan()
        val outGrid = out.localGrid((naturalEnd - 12_000L).coerceAtLeast(0L)) ?: return noPlan()

        val maxSpeedUp = if (settings.stretches) settings.tempoMatch.maxSpeedUp else NoStretchSpeedUp
        val tempo = tempoFactor(out, inc, maxSpeedUp)
        val keyDistance = Harmony.camelotDistance(out.key, inc?.key)?.takeIf {
            out.keyConfidence > 0.3f && (inc?.keyConfidence ?: 0f) > 0.3f
        }
        val keyClash = keyDistance != null && keyDistance >= 3
        val outLines = parseLines(outgoing.lyrics)
        val inLines = parseLines(incoming.lyrics)
        val bars = out.barStartsMs()
        val exits = exitPoints(out, bars, outGrid, windowStart, naturalEnd)
        val outVoice = Voice(outLines, out.vocal)
        val inVoice = Voice(inLines, inc?.vocal)
        val vocalPair = outVoice.average(windowStart.toDouble(), naturalEnd.toDouble()) * inVoice.average(0.0, 60_000.0)
        val calmMatch = tempo != null && max(out.vibe.energy, inc?.vibe?.energy ?: 0.5f) < CalmEnergy
        val latestLanding = if (incoming.durationMs > 0L) min(MaxEntryMs, incoming.durationMs / 4) else MaxEntryMs
        val gesture = pairGesture(out, inc)
        val scratchOut = FxParams()
        val scratchIn = FxParams()

        data class Candidate(val plan: CrossmixPlan, val score: Float)
        val candidates = ArrayList<Candidate>()
        val variation = if (60_000.0 / outGrid.periodMs >= 118.0) 1 else 0

        fun consider(style: CrossmixStyle, picked: Boolean) {
            if (style.needsBeatMatch && tempo == null) return
            if (settings.alwaysMix && !picked && !style.blendsBoth) return
            var styleFit = styleFit(style, out, inc, tempo != null, keyDistance, outLines, naturalEnd, vocalPair)
            if (picked) styleFit = max(styleFit, 0f) else if (styleFit <= -5f) return
            val bonus = if (tempo == null && style == gesture) GestureBonus else 0f
            val locked = tempo != null && (style.needsBeatMatch || !style.entersAtEnd)
            for (length in style.lengths) {
                if (!style.entersAtEnd && !overlapFits(length, length * outGrid.periodMs, tempo != null, calmMatch, settings)) continue
                val swap = style.swapAt(length)
                for (exit in exits) {
                    val period = exit.grid.periodMs
                    val start = (exit.swapMs - swap * period).toLong()
                    val end = (start + length * period).toLong()
                    if (start < windowStart || end > naturalEnd - 150L) continue
                    val exitScore = exitScore(out, bars, exit.grid, exit.swapMs, end, naturalEnd, outLines, style) ?: continue
                    val landing = pickLanding(style, out, inc, exit.swapMs, swap, period, tempo, locked, outVoice, inVoice, latestLanding) ?: continue
                    val match = if (locked) beatMatch(inc!!, landing.timeMs, tempo!!, period, maxSpeedUp) else null
                    if (style.needsBeatMatch && match == null) continue
                    val inBeat = match?.inBeatMs ?: period
                    val heardFrom = if (style.entersAtEnd) length.toFloat() else 0f
                    val heardMs = landing.timeMs + (heardFrom - swap) * inBeat
                    if (heardMs < -1.0) continue
                    val preRoll = min(4f, (heardMs / inBeat).toFloat()).coerceAtLeast(0f)
                    val plan = CrossmixPlan(
                        style = style,
                        variation = variation,
                        lengthBeats = length,
                        swapBeat = swap,
                        outStartMs = start,
                        outBeatMs = period,
                        inCueMs = landing.timeMs,
                        inMediaPerBeat = inBeat,
                        inSpeed = match?.inSpeed ?: 1f,
                        outSpeed = match?.outSpeed ?: 1f,
                        beatMatched = match != null,
                        inStartBeat = heardFrom - preRoll,
                    )
                    val lengthFit = lengthFit(style, length, out, inc, keyClash)
                    var chosen = plan
                    val found = vocalClash(plan, outVoice, inVoice, scratchOut, scratchIn)
                    var clash = found.beats * ClashPerBeat
                    if (clash > 0.08f && !style.entersAtEnd && style != CrossmixStyle.FarAway && style != CrossmixStyle.Dampen) {
                        val yielding = plan.copy(yieldAmount = (found.sharedShare / 0.5f).coerceIn(0.35f, 1f))
                        val yieldClash = vocalClash(yielding, outVoice, inVoice, scratchOut, scratchIn).beats * ClashPerBeat + YieldCost
                        if (yieldClash < clash) {
                            chosen = yielding
                            clash = yieldClash
                        }
                    }
                    candidates += Candidate(chosen, styleFit + bonus + exitScore + landing.score + lengthFit - clash)
                }
            }
        }

        settings.style?.let { consider(it, picked = true) }
        if (candidates.isEmpty()) {
            for (style in CrossmixStyle.entries) {
                if (style.use == StyleUse.Flavour) continue
                if (!settings.stunts && style.use != StyleUse.Everyday) continue
                consider(style, picked = false)
            }
        }

        if (candidates.isEmpty()) return noPlan()
        return candidates.maxWith(
            compareBy<Candidate> { it.score }
                .thenBy { it.plan.lengthBeats }
                .thenByDescending { it.plan.style.ordinal }
                .thenBy { it.plan.outStartMs }
        ).plan
    }

    private class Voice(private val lines: List<Line>, private val curve: FloatArray?) {
        fun at(ms: Double): Float {
            if (lines.isNotEmpty()) return if (lines.any { ms >= it.start - 200 && ms <= it.end }) 1f else 0f
            val values = curve?.takeIf { it.isNotEmpty() } ?: return 0.35f
            val second = (ms / 1_000.0).toInt()
            return if (second in values.indices) values[second] * 0.85f else 0f
        }

        fun average(fromMs: Double, toMs: Double): Float {
            if (toMs <= fromMs) return at(fromMs)
            var sum = 0f; var count = 0; var t = fromMs
            while (t <= toMs) { sum += at(t); count++; t += 500.0 }
            return sum / max(1, count)
        }
    }

    private fun clarity(p: FxParams): Float {
        val words = (ln(p.highCutHz / 400f) / ln(3_500f / 400f)).coerceIn(0f, 1f)
        val body = 1f - (ln(max(p.lowCutHz, 20f) / 900f) / ln(3_200f / 900f)).coerceIn(0f, 1f)
        return (p.gain * p.midBand.coerceIn(0f, 1.2f) * words * body * (1f - 0.5f * p.gateDepth)).coerceAtLeast(0f)
    }

    private class Clash(val beats: Float, val sharedShare: Float)

    private fun vocalClash(plan: CrossmixPlan, outVoice: Voice, inVoice: Voice, a: FxParams, b: FxParams): Clash {
        val style = plan.style
        val length = plan.lengthBeats.toFloat()
        val swap = plan.swapBeat.toFloat()
        val last = length + style.tailBeats
        var clash = 0f; var shared = 0; var beat = 0f
        while (beat <= last) {
            style.evaluate(CrossmixRole.Outgoing, beat, length, swap, plan.variation, a)
            style.evaluate(CrossmixRole.Incoming, beat, length, swap, plan.variation, b)
            if (plan.yieldAmount > 0f) {
                style.yieldVocals(CrossmixRole.Outgoing, beat, length, swap, plan.yieldAmount, a)
                style.yieldVocals(CrossmixRole.Incoming, beat, length, swap, plan.yieldAmount, b)
            }
            val outSings = outVoice.at(plan.outMediaAt(beat))
            val inSings = inVoice.at(plan.inMediaAt(beat))
            if (beat < length && outSings > 0.5f && inSings > 0.5f) shared++
            val both = clarity(a) * clarity(b)
            if (both > 0.02f) clash += both * outSings * inSings
            beat += 1f
        }
        return Clash(clash, shared / length.coerceAtLeast(1f))
    }

    internal fun continuity(out: TrackAnalysis, inc: TrackAnalysis?, beatMatchable: Boolean, keyDistance: Int?): Float {
        if (inc == null || !beatMatchable) return 0f
        val energy = 1f - (abs(inc.vibe.energy - out.vibe.energy) / 0.35f).coerceIn(0f, 1f)
        val groove = min(out.vibe.danceability, inc.vibe.danceability).coerceIn(0f, 1f)
        val key = when {
            keyDistance == null -> 0.6f
            keyDistance <= 1 -> 1f
            keyDistance == 2 -> 0.5f
            else -> 0f
        }
        val bass = 1f - abs(inc.vibe.bassWeight - out.vibe.bassWeight).coerceIn(0f, 1f)
        return (energy * 0.35f + groove * 0.3f + key * 0.25f + bass * 0.1f).coerceIn(0f, 1f)
    }

    private class Tempo(val factor: Float, val inBeatMs: Double)
    private data class Match(val inBeatMs: Double, val inSpeed: Float, val outSpeed: Float)

    private fun tempoFactor(out: TrackAnalysis, inc: TrackAnalysis?, maxSpeedUp: Float): Tempo? {
        if (inc == null || !inc.isBeatReliable) return null
        val outBpm = out.bpm ?: return null
        val inBpm = inc.bpm ?: return null
        for (factor in floatArrayOf(1f, 2f, 0.5f)) {
            val ratio = outBpm / (inBpm * factor)
            if (ratio in 1f / (1f + maxSpeedUp)..(1f + maxSpeedUp)) return Tempo(factor, 60_000.0 / (inBpm * factor))
        }
        return null
    }

    private fun beatMatch(inc: TrackAnalysis, landingMs: Long, tempo: Tempo, outBeatMs: Double, maxSpeedUp: Float): Match? {
        val local = inc.localGrid(landingMs)?.periodMs ?: return null
        val inBeat = local / tempo.factor
        val ratio = (inBeat / outBeatMs).toFloat()
        if (abs(ratio - 1f) < 0.003f) return Match(inBeat, 1f, 1f)
        if (ratio > 1f) return if (ratio - 1f > maxSpeedUp) null else Match(inBeat, ratio, 1f)
        val outUp = 1f / ratio
        return if (outUp - 1f > maxSpeedUp) null else Match(inBeat, 1f, outUp)
    }

    private fun pairGesture(out: TrackAnalysis, inc: TrackAnalysis?): CrossmixStyle {
        var hash = 17
        hash = hash * 31 + ((out.bpm ?: 0f) * 10f).roundToInt()
        hash = hash * 31 + ((inc?.bpm ?: 0f) * 10f).roundToInt()
        hash = hash * 31 + (out.key?.hashCode() ?: 0)
        hash = hash * 31 + (inc?.key?.hashCode() ?: 0)
        return UnmatchedGestures[Math.floorMod(hash, UnmatchedGestures.size)]
    }

    private val UnmatchedGestures = listOf(CrossmixStyle.FilterSweep, CrossmixStyle.SilkBlend, CrossmixStyle.EchoOut)

    private fun styleFit(
        style: CrossmixStyle,
        out: TrackAnalysis,
        inc: TrackAnalysis?,
        beatMatchable: Boolean,
        keyDistance: Int?,
        outLines: List<Line>,
        naturalEnd: Long,
        vocalPair: Float,
    ): Float {
        val outEnergy = out.energyAround(naturalEnd - 10_000L, 16_000L)
        val inEnergy = inc?.vibe?.energy ?: 0.5f
        val delta = inEnergy - out.vibe.energy
        if (style.use == StyleUse.Lift && delta < SharpEnergyChange) return -10f
        if (style.use == StyleUse.Fall && -delta < SharpEnergyChange) return -10f
        val dance = min(out.vibe.danceability, inc?.vibe?.danceability ?: 0.4f)
        val calm = 1f - max(out.vibe.energy, inEnergy)
        val clash = keyDistance != null && keyDistance >= 3
        val harmonic = keyDistance != null && keyDistance <= 1
        val vocalsNearEnd = outLines.any { it.end > naturalEnd - 8_000L }
        val outro = outEnergy < 0.45f
        val overlaps = !style.entersAtEnd
        val continuous = continuity(out, inc, beatMatchable, keyDistance)

        var score = when (style) {
            CrossmixStyle.SilkBlend -> 0.55f + dance * 0.3f + calm * 0.2f + (if (!beatMatchable) 0.25f else 0f)
            CrossmixStyle.BassSwap -> 0.4f + dance * 1.4f + out.vibe.bassWeight * 0.4f
            CrossmixStyle.FilterSweep -> 0.5f + dance * 0.2f + (if (!beatMatchable) 0.3f else 0f) + (if (clash) 0.3f else 0f)
            CrossmixStyle.EchoOut -> 0.38f + (if (!beatMatchable) 0.3f else 0f) + max(0f, -delta) * 0.4f + (if (vocalsNearEnd) 0.15f else 0f)
            CrossmixStyle.VocalHandoff -> 0.1f + (if (vocalsNearEnd) 0.9f else -0.6f) + (if (!beatMatchable) 0.3f else 0f)
            CrossmixStyle.DropCut -> 0.1f + dance * 0.9f + inEnergy * 0.5f + max(0f, delta) * 0.4f
            CrossmixStyle.HarmonicGlide -> 0.2f + (if (harmonic) 1.1f else -0.8f) + dance * 0.3f
            CrossmixStyle.FarAway -> 0.05f + vocalPair * 1.5f + calm * 0.5f + (1f - dance) * 0.2f
            CrossmixStyle.Dampen -> 0.05f + vocalPair * 1.4f + dance * 0.1f
            CrossmixStyle.HighPassLift -> 0.3f + delta * 1.4f + dance * 0.3f
            CrossmixStyle.Backspin -> 0.2f + out.vibe.energy * 0.5f + delta * 0.6f
            CrossmixStyle.LoopRoll -> 0.2f + dance * 0.9f + delta * 0.6f
            CrossmixStyle.RiserBuild -> 0.1f + delta * 1.6f + dance * 0.4f
            CrossmixStyle.ThunderDrop -> 0.1f + delta * 1.3f + out.vibe.bassWeight * 0.4f
            CrossmixStyle.TapeStop -> 0.2f - delta * 0.6f + out.vibe.energy * 0.3f
            CrossmixStyle.PowerDown -> 0.15f - delta * 0.9f + (if (out.vibe.minor) 0.2f else 0f)
            CrossmixStyle.Downlifter -> 0.15f - delta * 1.3f
            else -> -10f
        }
        if (overlaps && clash && style != CrossmixStyle.FilterSweep) score -= 0.6f
        if (outro && style.entersAtEnd && style != CrossmixStyle.VocalHandoff && style != CrossmixStyle.EchoOut) score -= 0.3f
        score += when (style) {
            CrossmixStyle.BassSwap, CrossmixStyle.HarmonicGlide -> continuous * 1.6f
            CrossmixStyle.SilkBlend -> continuous * 1.0f
            CrossmixStyle.FilterSweep -> continuous * 0.5f
            CrossmixStyle.Backspin, CrossmixStyle.TapeStop, CrossmixStyle.PowerDown, CrossmixStyle.DropCut,
            CrossmixStyle.ThunderDrop, CrossmixStyle.LoopRoll, CrossmixStyle.RiserBuild, CrossmixStyle.HighPassLift,
            CrossmixStyle.Downlifter -> -continuous * 1.3f
            else -> -continuous * 0.4f
        }
        return score
    }

    private fun overlapFits(length: Int, lengthMs: Double, matched: Boolean, calmMatch: Boolean, settings: CrossmixSettings): Boolean {
        val setting = settings.length
        val longest = when {
            !matched -> MaxUnmatchedOverlapMs
            calmMatch -> MaxCalmOverlapMs
            else -> MaxOverlapMs
        } * setting.scale
        val counted = if (60_000.0 * length / lengthMs >= 140.0) MinFastOverlapMs else MinOverlapMs
        val shortest = if (settings.alwaysMix) max(counted, AlwaysMixMinOverlapMs) else counted
        return lengthMs in shortest..max(shortest * 1.35, longest) && (length < 32 || calmMatch || setting == CrossmixLength.LONG)
    }

    private class Exit(val swapMs: Long, val grid: LocalGrid)

    private fun exitPoints(out: TrackAnalysis, bars: LongArray, grid: LocalGrid, fromMs: Long, toMs: Long): List<Exit> {
        val inWindow = bars.filter { it in fromMs..toMs }
        if (inWindow.isNotEmpty()) {
            return inWindow.map { bar ->
                val local = out.localGrid(bar) ?: grid
                Exit(local.snap(bar), local)
            }
        }
        val points = ArrayList<Exit>()
        var t = grid.snap(fromMs).toDouble()
        while (t <= toMs) {
            if (t >= fromMs) points += Exit(t.toLong(), grid)
            t += 4 * grid.periodMs
        }
        return points
    }

    private fun exitScore(
        out: TrackAnalysis,
        bars: LongArray,
        grid: LocalGrid,
        swapMs: Long,
        endMs: Long,
        naturalEnd: Long,
        lines: List<Line>,
        style: CrossmixStyle,
    ): Float? {
        val skipped = out.audibleSeconds(endMs, naturalEnd)
        if (skipped > MaxSkippedMusicS) return null
        val lateness = -max(0f, skipped - 4f) * 0.06f
        val barIndex = bars.indexOfFirst { abs(it - swapMs) < grid.periodMs / 3 }
        val phrase = if (barIndex < 0) 0f else when (out.phraseLevel(barIndex)) {
            8 -> 1f; 4 -> 0.6f; 2 -> 0.25f; else -> 0f
        }
        val drop = (out.energyAround(swapMs - 3_000L, 4_000L) - out.energyAround(swapMs + 3_000L, 4_000L)).coerceIn(-0.3f, 0.5f)
        val midLine = lines.any { swapMs > it.start + 300L && swapMs < it.end - 200L }
        val afterLine = lines.any { swapMs - it.end in 0L..2_500L }
        var lyric = (if (midLine) -0.35f else 0f) + (if (afterLine) 0.15f else 0f)
        if (style == CrossmixStyle.VocalHandoff) lyric *= 2f
        return phrase * 0.9f + lateness + drop * 0.6f + lyric
    }

    private data class Landing(val timeMs: Long, val score: Float)

    private fun pickLanding(
        style: CrossmixStyle,
        out: TrackAnalysis,
        inc: TrackAnalysis?,
        swapMs: Long,
        swapBeat: Int,
        outBeatMs: Double,
        tempo: Tempo?,
        locked: Boolean,
        outVoice: Voice,
        inVoice: Voice,
        latestMs: Long,
    ): Landing? {
        val inBeat = tempo?.inBeatMs ?: outBeatMs
        val runUpMs = if (style.entersAtEnd) 0.0 else swapBeat * inBeat
        if (inc == null) return Landing(runUpMs.toLong(), 0f)
        val start = inc.leadingSilenceEndMs
        val bars = inc.barStartsMs()
        val outEnergy = out.energyAround(swapMs - 4_000L)
        val needsGrid = !style.entersAtEnd && tempo != null
        val outSinging = if (style.entersAtEnd) 0f else outVoice.average(swapMs - swapBeat * outBeatMs, swapMs.toDouble())
        val fromTop = (start + runUpMs).toLong()
        val candidates = ArrayList<Long>()
        if (style.entersAtEnd) candidates += start
        if (!style.entersAtEnd && fromTop <= latestMs) candidates += fromTop
        for (bar in bars) if (bar in start..latestMs && bar - runUpMs >= 0.0) candidates += bar
        var best: Landing? = null
        for (time in candidates.distinct()) {
            val barIndex = bars.indexOfFirst { abs(it - time) < 60L }
            val phrase = when {
                style.entersAtEnd && time == start -> 0.7f
                barIndex < 0 -> 0f
                else -> when (inc.phraseLevel(barIndex)) {
                    8 -> 1f; 4 -> 0.5f; else -> 0.1f
                }
            }
            val section = if (barIndex >= 0 && barIndex in inc.sectionBars) 0.3f else 0f
            val before = inc.energyAround(time - 3_000L, 4_000L)
            val after = inc.energyAround(time + 3_000L, 4_000L)
            val energyFit = if (style.entersAtEnd) {
                (after - before).coerceIn(-0.2f, 0.5f) + (1f - abs(after - max(outEnergy, 0.6f))) * 0.5f
            } else {
                val bassRise = inc.bassAround(time + 3_000L, 4_000L) - inc.bassAround(time - 3_000L, 4_000L)
                ((after - before) + 0.5f * bassRise).coerceIn(-0.2f, 0.6f) * 1.2f + (1f - abs(after - max(outEnergy, 0.55f))) * 0.3f
            }
            val heardFrom = (time - runUpMs).coerceAtLeast(0.0)
            val skipPenalty = (heardFrom - start).coerceAtLeast(0.0).toFloat() / 60_000f * 0.45f
            val inSinging = if (style.entersAtEnd) 0f else inVoice.average(heardFrom, time.toDouble())
            val grid = inc.localGrid(time)
            val gridless = needsGrid && grid == null
            val score = phrase * 0.8f + section + energyFit - skipPenalty - inSinging * (0.25f + outSinging * 0.9f) - (if (gridless) 2f else 0f)
            val landing = if (locked && grid != null) grid.snap(time) else time
            if (best == null || score > best.score) best = Landing(landing, score)
        }
        return best
    }

    private fun lengthFit(style: CrossmixStyle, length: Int, out: TrackAnalysis, inc: TrackAnalysis?, keyClash: Boolean): Float {
        val calm = 1f - max(out.vibe.energy, inc?.vibe?.energy ?: 0.5f)
        val longest = style.lengths.last().toFloat()
        var fit = (length / longest - 0.5f) * (calm - 0.4f) * 0.6f
        if (keyClash && !style.entersAtEnd && length > 8) fit -= 0.3f
        return fit
    }

    private fun smoothFade(outgoing: CrossmixTrackInput, incoming: CrossmixTrackInput, naturalEnd: Long): CrossmixPlan {
        val lines = parseLines(outgoing.lyrics)
        val fadeMs = 9_000L
        val latestStart = (naturalEnd - fadeMs).coerceAtLeast(0L)
        val earliestStart = (outgoing.durationMs - MaxLeadMs).coerceAtLeast(0L)
        val afterLyrics = lines.lastOrNull { it.end in earliestStart..latestStart }?.end
        val start = (afterLyrics ?: latestStart).coerceIn(earliestStart, latestStart.coerceAtLeast(earliestStart))
        val beatMs = fadeMs / 16.0
        val style = CrossmixStyle.Dampen
        val swap = style.swapAt(16)
        val cue = incoming.analysis?.leadingSilenceEndMs?.coerceAtMost(MaxEntryMs) ?: 0L
        return CrossmixPlan(
            style = style,
            variation = 0,
            lengthBeats = 16,
            swapBeat = swap,
            outStartMs = start,
            outBeatMs = beatMs,
            inCueMs = (cue + swap * beatMs).toLong(),
            inMediaPerBeat = beatMs,
            inSpeed = 1f,
            beatMatched = false,
            inStartBeat = 0f,
        )
    }

    private fun forcedBlend(outgoing: CrossmixTrackInput, incoming: CrossmixTrackInput, naturalEnd: Long, out: TrackAnalysis?): CrossmixPlan {
        val style = CrossmixStyle.FilterSweep
        val beats = 16
        val beatMs = out?.bpm?.takeIf { it in 70f..180f }?.let { 60_000.0 / it } ?: (ForcedBlendMs / beats)
        val lengthMs = (beatMs * beats).toLong()
        val lines = parseLines(outgoing.lyrics)
        val latestStart = (naturalEnd - lengthMs).coerceAtLeast(0L)
        val earliestStart = (outgoing.durationMs - MaxLeadMs).coerceAtLeast(0L)
        val afterLyrics = lines.lastOrNull { it.end in earliestStart..latestStart }?.end
        val start = (afterLyrics ?: latestStart).coerceIn(earliestStart, latestStart.coerceAtLeast(earliestStart))
        val swap = style.swapAt(beats)
        val cue = incoming.analysis?.leadingSilenceEndMs?.coerceAtMost(MaxEntryMs) ?: 0L
        return CrossmixPlan(
            style = style,
            variation = 0,
            lengthBeats = beats,
            swapBeat = swap,
            outStartMs = start,
            outBeatMs = beatMs,
            inCueMs = (cue + swap * beatMs).toLong(),
            inMediaPerBeat = beatMs,
            inSpeed = 1f,
            beatMatched = false,
            inStartBeat = 0f,
        )
    }

    private fun naturalEnd(track: CrossmixTrackInput): Long {
        val analysis = track.analysis
        val silence = analysis?.trailingSilenceStartMs?.takeIf { analysis.complete && it > track.durationMs / 2 }
        return min(track.durationMs, silence ?: track.durationMs)
    }

    private data class Line(val start: Long, val end: Long)
    private val LrcStamp = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

    private fun parseLines(lyrics: String?): List<Line> {
        if (lyrics.isNullOrBlank()) return emptyList()
        val parsed = ArrayList<Pair<Long, String>>()
        lyrics.lineSequence().forEach { line ->
            val match = LrcStamp.find(line) ?: return@forEach
            val minVal = match.groupValues[1].toLongOrNull() ?: return@forEach
            val secVal = match.groupValues[2].toLongOrNull() ?: return@forEach
            val msStr = match.groupValues[3]
            val msVal = when (msStr.length) {
                1 -> (msStr.toLongOrNull() ?: 0L) * 100L
                2 -> (msStr.toLongOrNull() ?: 0L) * 10L
                3 -> msStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = line.substring(match.range.last + 1).trim()
            if (text.isNotEmpty()) parsed += (minVal * 60_000L + secVal * 1_000L + msVal) to text
        }
        parsed.sortBy { it.first }
        return parsed.mapIndexed { idx, (time, _) ->
            val next = parsed.getOrNull(idx + 1)?.first ?: (time + 4_000L)
            Line(time, min(next, time + 8_000L))
        }
    }
}
