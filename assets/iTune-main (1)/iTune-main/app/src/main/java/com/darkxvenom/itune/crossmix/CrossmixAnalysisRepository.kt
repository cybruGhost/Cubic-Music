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

import android.content.Context
import android.net.Uri
import android.os.Process
import android.util.Log
import android.util.LruCache
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.darkxvenom.itune.audio.StreamPcmDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@UnstableApi
class CrossmixAnalysisRepository(
    context: Context,
    private val dataSourceFactory: () -> DataSource.Factory,
) {
    private val memory = LruCache<String, TrackAnalysis>(16)
    private val inFlight = ConcurrentHashMap<String, Deferred<TrackAnalysis?>>()
    private val failures = ConcurrentHashMap<String, String>()
    private val cacheDir = File(context.cacheDir, "crossmix-analysis-v2").also { it.mkdirs() }

    private val dispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            runnable.run()
        }, "itune-crossmix-analysis").apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    fun release() {
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        runCatching { dispatcher.close() }
        memory.evictAll()
    }

    suspend fun analyze(item: MediaItem, wholeTrack: Boolean): TrackAnalysis? {
        val uri = item.localConfiguration?.uri ?: return null
        val mediaId = item.mediaId.ifBlank { uri.toString() }
        val cacheKey = item.localConfiguration?.customCacheKey?.takeIf { it.isNotBlank() } ?: mediaId
        usable(memory.get(mediaId), wholeTrack)?.let { return it }

        val key = "$mediaId|$wholeTrack"
        val job = inFlight.getOrPut(key) {
            scope.async(dispatcher, start = CoroutineStart.LAZY) {
                val timeoutMs = if (wholeTrack) 45_000L else 30_000L
                try {
                    usable(read(mediaId), wholeTrack)?.also { memory.put(mediaId, it); failures.remove(mediaId) }
                        ?: withTimeoutOrNull(timeoutMs) { decodeAndAnalyze(uri, cacheKey, wholeTrack) }?.also { analysis ->
                            failures.remove(mediaId)
                            memory.put(mediaId, analysis)
                            write(mediaId, analysis)
                        }
                } catch (error: Throwable) {
                    failures[mediaId] = error.message ?: error.javaClass.simpleName
                    Log.w("CrossmixAnalysis", "analysis skipped for $mediaId: ${error.message}")
                    null
                } finally {
                    inFlight.remove(key)
                }
            }
        }
        job.start()
        return job.await()
    }

    fun cached(mediaId: String): TrackAnalysis? = memory.get(mediaId) ?: read(mediaId)?.also { memory.put(mediaId, it) }

    fun lastFailure(mediaId: String): String? = failures[mediaId]

    private fun usable(analysis: TrackAnalysis?, wholeTrack: Boolean): TrackAnalysis? =
        analysis?.takeIf { !wholeTrack || it.complete }

    private suspend fun decodeAndAnalyze(uri: Uri, mediaId: String, wholeTrack: Boolean): TrackAnalysis {
        val analyzer = StreamingTrackAnalyzer()
        val limitUs = if (wholeTrack) MaxTrackMs * 1_000L else HeadMs * 1_000L
        val resampler = MonoResampler()
        val outcome = StreamPcmDecoder.decode(
            factory = dataSourceFactory(),
            uri = uri,
            key = mediaId,
            limitUs = limitUs,
        ) { pcm, channels, sampleRate, _ ->
            resampler.push(pcm, channels, sampleRate, analyzer)
        }
        val lastPresentationUs = outcome.lastPresentationUs
        val durationUs = outcome.durationUs
        val wholeStream = outcome.reachedEnd && (durationUs <= 0L || lastPresentationUs >= durationUs - 3_000_000L)
        val complete = wholeStream || lastPresentationUs >= MaxTrackMs * 1_000L
        return analyzer.finish(complete = wholeTrack && complete)
            ?: error("only ${lastPresentationUs / 1_000_000} s decoded")
    }

    private fun read(mediaId: String): TrackAnalysis? = runCatching {
        val file = cacheFile(mediaId)
        if (!file.exists()) return null
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != CacheVersion) return null
            TrackAnalysis(
                analyzedMs = input.readLong(),
                complete = input.readBoolean(),
                bpm = input.readFloat().takeUnless { it.isNaN() },
                bpmConfidence = input.readFloat(),
                beatsMs = input.readLongArray(),
                barBeats = input.readIntArray(),
                sectionBars = input.readIntArray(),
                key = input.readUTF().ifBlank { null },
                keyConfidence = input.readFloat(),
                leadingSilenceEndMs = input.readLong(),
                trailingSilenceStartMs = input.readLong(),
                energy = input.readFloatArray(),
                bass = input.readFloatArray(),
                brightness = input.readFloatArray(),
                vibe = Vibe(
                    energy = input.readFloat(),
                    danceability = input.readFloat(),
                    brightness = input.readFloat(),
                    bassWeight = input.readFloat(),
                    minor = input.readBoolean(),
                ),
                vocal = input.readFloatArray(),
                waveform = input.readFloatArray(),
            ).takeIf { a -> a.barBeats.all { it in a.beatsMs.indices } }
        }
    }.getOrNull()

    private fun write(mediaId: String, analysis: TrackAnalysis) = runCatching {
        val target = cacheFile(mediaId)
        val temp = File(target.parentFile, target.name + ".tmp")
        DataOutputStream(BufferedOutputStream(temp.outputStream())).use { out ->
            out.writeInt(CacheVersion)
            out.writeLong(analysis.analyzedMs)
            out.writeBoolean(analysis.complete)
            out.writeFloat(analysis.bpm ?: Float.NaN)
            out.writeFloat(analysis.bpmConfidence)
            out.writeLongArray(analysis.beatsMs)
            out.writeIntArray(analysis.barBeats)
            out.writeIntArray(analysis.sectionBars)
            out.writeUTF(analysis.key.orEmpty())
            out.writeFloat(analysis.keyConfidence)
            out.writeLong(analysis.leadingSilenceEndMs)
            out.writeLong(analysis.trailingSilenceStartMs)
            out.writeFloatArray(analysis.energy)
            out.writeFloatArray(analysis.bass)
            out.writeFloatArray(analysis.brightness)
            out.writeFloat(analysis.vibe.energy)
            out.writeFloat(analysis.vibe.danceability)
            out.writeFloat(analysis.vibe.brightness)
            out.writeFloat(analysis.vibe.bassWeight)
            out.writeBoolean(analysis.vibe.minor)
            out.writeFloatArray(analysis.vocal)
            out.writeFloatArray(analysis.waveform)
        }
        temp.renameTo(target)
        pruneDiskCache()
    }

    private fun pruneDiskCache() {
        val files = cacheDir.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") } ?: return
        if (files.size <= 350) return
        files.sortBy { it.lastModified() }
        for (i in 0 until files.size - 300) files[i].delete()
    }

    private fun cacheFile(mediaId: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(mediaId.toByteArray())
        val hex = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val b = digest[i].toInt() and 0xFF
            hex[i * 2] = HexChars[b ushr 4]
            hex[i * 2 + 1] = HexChars[b and 0x0F]
        }
        return File(cacheDir, String(hex))
    }

    private fun DataInputStream.readLongArray(): LongArray = LongArray(readInt().coerceIn(0, MaxCachedArray)) { readLong() }
    private fun DataInputStream.readFloatArray(): FloatArray = FloatArray(readInt().coerceIn(0, MaxCachedArray)) { readFloat() }
    private fun DataInputStream.readIntArray(): IntArray = IntArray(readInt().coerceIn(0, MaxCachedArray)) { readInt() }

    private fun DataOutputStream.writeLongArray(values: LongArray) {
        writeInt(values.size)
        values.forEach(::writeLong)
    }

    private fun DataOutputStream.writeFloatArray(values: FloatArray) {
        writeInt(values.size)
        values.forEach(::writeFloat)
    }

    private fun DataOutputStream.writeIntArray(values: IntArray) {
        writeInt(values.size)
        values.forEach(::writeInt)
    }

    private companion object {
        const val CacheVersion = 7
        const val MaxCachedArray = 200_000
        val HexChars = "0123456789abcdef".toCharArray()
        const val HeadMs = 150_000L
        const val MaxTrackMs = 15 * 60_000L
    }
}

private class MonoResampler {
    private val out = FloatArray(8_192)
    private var samples = ShortArray(0)
    private var count = 0
    private var position = 0.0
    private var previous = 0f

    fun push(pcm: java.nio.ShortBuffer, channels: Int, inputRate: Int, analyzer: StreamingTrackAnalyzer) {
        val step = inputRate.toDouble() / StreamingTrackAnalyzer.SampleRate
        val frames = pcm.remaining() / channels
        val total = frames * channels
        if (total <= 0) return
        if (samples.size < total) samples = ShortArray(total)
        pcm.get(samples, 0, total)
        val invScale = 1f / (32_768f * channels)
        var idx = 0
        for (frame in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) sum += samples[idx++]
            val current = sum * invScale
            while (position <= 1.0) {
                out[count++] = previous + (current - previous) * position.toFloat()
                if (count == out.size) { analyzer.feed(out, count); count = 0 }
                position += step
            }
            position -= 1.0
            previous = current
        }
        if (count > 0) { analyzer.feed(out, count); count = 0 }
    }
}
