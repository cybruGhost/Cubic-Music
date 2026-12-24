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

package com.darkxvenom.itune.data.wrap

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.okhttp.OkHttpDataSource
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.darkxvenom.itune.backend.Net
import com.darkxvenom.itune.backend.lyrics.LyricsHelper
import com.darkxvenom.itune.data.artist.AppleArtistArtRepository
import com.darkxvenom.itune.data.artist.ArtistSignatureRepository
import com.darkxvenom.itune.data.artist.ArtistStateStore
import com.darkxvenom.itune.data.artist.CanvasCache
import com.darkxvenom.itune.data.artist.SongInfoRepository
import com.darkxvenom.itune.data.canvas.CanvasRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.data.timetravel.TimeTravelDatabaseHelper
import com.darkxvenom.itune.data.timetravel.TopSongStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Background zero-lag media preloader for iTune Wrap.
 * Pre-warms Coil image caches, resolves song release years for Listening Age,
 * resolves and caches Canvas MP4 videos directly into Media3's [CanvasCache],
 * fetches track lyrics, and retrieves artist signatures/logos beforehand so slides
 * open instantaneously without buffering or stuttering.
 */
object WrapPreloader {

    private const val TAG = "WrapPreloader"
    private const val MAX_CANVAS_PRELOAD_BYTES = 12L * 1024L * 1024L
    private val cachedCanvasUrls = ConcurrentHashMap.newKeySet<String>()
    private val inFlightCanvasUrls = ConcurrentHashMap.newKeySet<String>()

    /** Preserves already-preloaded media/age metadata across Wrap DB recomputations. */
    fun carryForwardAssets(fresh: YearWrapData, previous: YearWrapData?): YearWrapData {
        if (previous == null || previous.year != fresh.year) return fresh
        val mergedYears = HashMap(previous.songReleaseYears).apply { putAll(fresh.songReleaseYears) }
        val mergedSongs = HashMap(previous.songMediaAssets).apply { putAll(fresh.songMediaAssets) }
        val mergedArtists = HashMap(previous.artistMediaAssets).apply { putAll(fresh.artistMediaAssets) }
        return fresh.copy(
            songReleaseYears = mergedYears,
            songMediaAssets = mergedSongs,
            artistMediaAssets = mergedArtists,
            listeningAge = fresh.listeningAge ?: previous.listeningAge,
        )
    }

    /** Enqueues every image referenced across the Wrap into Coil's memory & disk cache. */
    fun warmCoilImages(context: Context, wrap: YearWrapData) {
        val loader = context.applicationContext.imageLoader
        val urls = buildSet {
            wrap.topSongs.forEach { it.artworkUrl?.takeIf(String::isNotBlank)?.let(::add) }
            wrap.topArtists.forEach { it.artworkUrl?.takeIf(String::isNotBlank)?.let(::add) }
            wrap.topAlbums.forEach { it.artworkUrl?.takeIf(String::isNotBlank)?.let(::add) }
            wrap.monthlyStats.forEach {
                it.topSongArtwork?.takeIf(String::isNotBlank)?.let(::add)
                it.topArtistArtwork?.takeIf(String::isNotBlank)?.let(::add)
            }
            wrap.peakDay?.topSongArtwork?.takeIf(String::isNotBlank)?.let(::add)
            wrap.bingeRecord?.artworkUrl?.takeIf(String::isNotBlank)?.let(::add)
            wrap.artistTopTracks.values.flatten().forEach { it.artworkUrl?.takeIf(String::isNotBlank)?.let(::add) }
            wrap.artistMediaAssets.values.forEach { a ->
                a.heroArtworkUrl?.takeIf(String::isNotBlank)?.let(::add)
                a.appleLogoUrl?.takeIf(String::isNotBlank)?.let(::add)
                a.signatureUrl?.takeIf(String::isNotBlank)?.let(::add)
            }
        }
        urls.forEach { url ->
            val req = ImageRequest.Builder(context.applicationContext)
                .data(url)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            loader.enqueue(req)
        }
    }

    suspend fun preloadAll(context: Context, wrap: YearWrapData): YearWrapData = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        warmCoilImages(ctx, wrap)
        if (SettingsStore.state.value.offlineMode || wrap.isEmpty) return@withContext wrap

        ArtistStateStore.ensureInit(ctx)

        // Build deduplicated target songs: Top 6 overall + Top 4 of #1 Artist
        val targetSongs = buildList {
            addAll(wrap.topSongs.take(6))
            val topArtistKey = wrap.topArtists.firstOrNull()?.artistName?.lowercase(Locale.ROOT)
            if (topArtistKey != null) {
                wrap.artistTopTracks[topArtistKey].orEmpty().take(4).forEach { candidate ->
                    if (none { it.songId == candidate.songId }) add(candidate)
                }
            }
        }

        val gate = Semaphore(3)

        // 1. Resolve missing release years (for authentic Listening Age calculation)
        val yearCandidates = (wrap.topSongs + wrap.artistTopTracks.values.flatten())
            .distinctBy { it.songId }
            .take(15)
        val resolvedYears = HashMap(wrap.songReleaseYears)
        val missingYearSongs = yearCandidates.filter { it.songId !in resolvedYears }
        if (missingYearSongs.isNotEmpty()) {
            val fetchedYears = coroutineScope {
                missingYearSongs.map { stat ->
                    async {
                        gate.withPermit {
                            stat.songId to lookupSongReleaseYear(stat, wrap.year)
                        }
                    }
                }.awaitAll()
            }
            val newlyResolved = mutableMapOf<String, Int>()
            for ((sid, yr) in fetchedYears) {
                if (yr != null && yr in 1920..wrap.year) {
                    resolvedYears[sid] = yr
                    newlyResolved[sid] = yr
                }
            }
            if (newlyResolved.isNotEmpty()) {
                TimeTravelDatabaseHelper.getInstance(ctx).updateSongReleaseYears(newlyResolved)
            }
        }

        val db = TimeTravelDatabaseHelper.getInstance(ctx)
        val recomputedAge = db.computeListeningAgeFromYearMap(
            wrapYear = wrap.year,
            songs = yearCandidates.map { stat ->
                Triple(stat, resolvedYears[stat.songId], stat.durationSec.coerceAtLeast(30L))
            },
        ) ?: wrap.listeningAge

        // 2. Resolve Canvas videos, byte-precache Canvas MP4 into CanvasCache, & fetch Lyrics
        val songAssets = HashMap(wrap.songMediaAssets)
        val songJobs = coroutineScope {
            targetSongs.map { stat ->
                async {
                    gate.withPermit {
                        val existing = songAssets[stat.songId]
                        val musicTrack = stat.toSong().toMusicTrack()

                        var canvasUrl = existing?.canvasUrl
                        var canvasFallback = existing?.canvasFallbackUrl
                        var canvasSource = existing?.canvasSource
                        if (canvasUrl.isNullOrBlank()) {
                            val art = runCatching {
                                CanvasRepository.canvasFor(musicTrack)
                                    ?: stat.album?.takeIf(String::isNotBlank)?.let { alb ->
                                        CanvasRepository.canvasForAlbum(alb, stat.artist)
                                    }
                            }.getOrNull()
                            if (art != null) {
                                canvasUrl = art.url
                                canvasFallback = art.fallbackUrl
                                canvasSource = art.source.name
                            }
                        }

                        if (!canvasUrl.isNullOrBlank()) {
                            precacheCanvasVideo(ctx, canvasUrl)
                        }

                        var lyrics = existing?.lyricsLines.orEmpty()
                        if (lyrics.isEmpty()) {
                            lyrics = fetchHighlightedLyrics(stat)
                        }

                        WrapSongMediaAsset(
                            songId = stat.songId,
                            title = stat.title,
                            artist = stat.artist,
                            album = stat.album,
                            artworkUrl = stat.artworkUrl,
                            canvasUrl = canvasUrl,
                            canvasFallbackUrl = canvasFallback,
                            canvasSource = canvasSource,
                            lyricsLines = lyrics,
                            releaseYear = resolvedYears[stat.songId] ?: existing?.releaseYear,
                        )
                    }
                }
            }
        }.awaitAll()

        songJobs.forEach { asset -> songAssets[asset.songId] = asset }

        // 3. Resolve Apple Artist Art (Hero portrait, Logo, Motion video) + Signatures for Top 3 Artists
        val artistAssets = HashMap(wrap.artistMediaAssets)
        val sigEnabled = ArtistStateStore.signatureApiEnabled.value
        val sigBase = ArtistSignatureRepository.effectiveBaseUrl(sigEnabled, ArtistStateStore.signatureApiUrl.value)

        val artistJobs = coroutineScope {
            wrap.topArtists.take(3).map { aStat ->
                val key = aStat.artistName.lowercase(Locale.ROOT)
                async {
                    gate.withPermit {
                        val existing = artistAssets[key]
                        val primaryArtist = aStat.artistName
                            .split(",", "&", "•", "feat.", "Feat.")
                            .firstOrNull()?.trim().orEmpty().ifBlank { aStat.artistName }
                        val topTitlesForArtist = wrap.artistTopTracks[key].orEmpty().map { it.title }
                            .ifEmpty {
                                wrap.topSongs.filter {
                                    it.artist.contains(aStat.artistName, true) || it.artist.contains(primaryArtist, true)
                                }.map { it.title }
                            }
                            .ifEmpty { listOf(aStat.artistName, primaryArtist) }

                        val appleArt = runCatching {
                            AppleArtistArtRepository.artFor(
                                browseId = aStat.artistId ?: "wrap_$key",
                                artistName = aStat.artistName,
                                catalogue = { topTitlesForArtist },
                            ) ?: if (!primaryArtist.equals(aStat.artistName, ignoreCase = true)) {
                                AppleArtistArtRepository.artFor(
                                    browseId = "wrap_${primaryArtist.lowercase(Locale.ROOT)}",
                                    artistName = primaryArtist,
                                    catalogue = { topTitlesForArtist },
                                )
                            } else null
                        }.getOrNull()

                        val sig = if (existing?.signatureUrl == null && sigBase != null) {
                            runCatching {
                                ArtistSignatureRepository.signatureFor(aStat.artistName, sigBase)
                                    ?: ArtistSignatureRepository.signatureFor(primaryArtist, sigBase)
                            }.getOrNull()
                        } else null

                        val motionUrl = appleArt?.videoUrl ?: existing?.motionVideoUrl
                        if (!motionUrl.isNullOrBlank()) {
                            precacheCanvasVideo(ctx, motionUrl)
                        }

                        key to WrapArtistMediaAsset(
                            artistName = aStat.artistName,
                            artistId = aStat.artistId,
                            heroArtworkUrl = appleArt?.heroUrl ?: existing?.heroArtworkUrl ?: aStat.artworkUrl,
                            appleLogoUrl = appleArt?.logoUrl ?: existing?.appleLogoUrl,
                            logoAspect = appleArt?.logoAspect ?: existing?.logoAspect ?: 2.4f,
                            motionVideoUrl = motionUrl,
                            signatureUrl = sig?.imageUrl ?: existing?.signatureUrl,
                            signatureIsSvg = sig?.let { it.format == "svg" } ?: existing?.signatureIsSvg ?: false,
                            signatureAspect = sig?.aspect ?: existing?.signatureAspect ?: 2.4f,
                        )
                    }
                }
            }
        }.awaitAll()

        artistJobs.forEach { (k, asset) -> artistAssets[k] = asset }

        val updated = wrap.copy(
            listeningAge = recomputedAge,
            songReleaseYears = resolvedYears,
            songMediaAssets = songAssets,
            artistMediaAssets = artistAssets,
        )
        warmCoilImages(ctx, updated)
        updated
    }

    private fun lookupSongReleaseYear(stat: TopSongStat, maxYear: Int): Int? {
        // Fast iTunes Search lookup first (reliable releaseDate across catalogs)
        val cleanTitle = stat.title.substringBefore("(").substringBefore("[").trim()
        val cleanArtist = stat.artist.substringBefore(",").substringBefore("&").trim()
        val query = "$cleanTitle $cleanArtist".trim()
        if (query.isNotBlank()) {
            runCatching {
                val url = "https://itunes.apple.com/search?term=${URLEncoder.encode(query, "UTF-8")}&entity=song&limit=3"
                val req = Request.Builder().url(url).header("User-Agent", Net.USER_AGENT).build()
                Net.client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use null
                    val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONObject(i) ?: continue
                        val yr = row.optString("releaseDate").take(4).toIntOrNull()
                        if (yr != null && yr in 1920..maxYear) return yr
                    }
                }
            }
        }
        // Fallback: synchronous Innertube/YouTube SongInfoRepository lookup if YouTube video ID
        return kotlinx.coroutines.runBlocking {
            runCatching {
                SongInfoRepository.load(stat.toSong()).releaseYear?.toIntOrNull()?.takeIf { it in 1920..maxYear }
            }.getOrNull()
        }
    }

    private suspend fun fetchHighlightedLyrics(stat: TopSongStat): List<WrapTimedLyric> {
        val loaded = runCatching {
            LyricsHelper.loadLyricsWithRaw(
                songId = stat.songId,
                title = stat.title,
                artist = stat.artist,
                durationSec = stat.durationSec.toInt().coerceAtLeast(0),
            )
        }.getOrNull() ?: return emptyList()

        val cleanLines = loaded.lines
            .map { line ->
                WrapTimedLyric(
                    timeMs = line.timeMs,
                    text = line.text.trim(),
                )
            }
            .filter { l ->
                l.text.length in 6..120 &&
                    !l.text.startsWith("[") &&
                    !l.text.startsWith("♪") &&
                    !l.text.contains("instrumental", ignoreCase = true)
            }

        if (cleanLines.isEmpty()) return emptyList()
        // Pick an evocative middle/chorus slice (or start from line 2) so Canvas displays strong lines immediately
        val startIdx = if (cleanLines.size > 10) (cleanLines.size / 4).coerceAtMost(cleanLines.size - 8) else 0
        return cleanLines.subList(startIdx, minOf(cleanLines.size, startIdx + 10))
    }

    @OptIn(UnstableApi::class)
    private fun precacheCanvasVideo(context: Context, url: String) {
        if (url.contains(".m3u8", ignoreCase = true)) return
        if (cachedCanvasUrls.contains(url) || !inFlightCanvasUrls.add(url)) return
        try {
            val cache = CanvasCache.ensureInit(context)
            if (cache.isCached(url, 0L, 64L * 1024L)) {
                cachedCanvasUrls.add(url)
                return
            }
            val dataSource = CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(Net.client).setUserAgent(Net.USER_AGENT))
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()

            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(url))
                .setLength(MAX_CANVAS_PRELOAD_BYTES)
                .build()

            CacheWriter(dataSource, dataSpec, ByteArray(128 * 1024), null).cache()
            cachedCanvasUrls.add(url)
            Log.d(TAG, "Pre-cached Canvas video into SimpleCache: ${url.take(64)}")
        } catch (t: Throwable) {
            Log.d(TAG, "Canvas preload skipped/partial: ${t.message}")
        } finally {
            inFlightCanvasUrls.remove(url)
        }
    }
}
