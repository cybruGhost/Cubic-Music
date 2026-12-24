package app.kreate.android.service

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import app.cubic.android.core.network.Store
import app.cubic.android.core.utils.potoken.PoTokenGenerator
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.utils.MobileDataPolicy
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality as InnerTubeXAudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import io.ktor.client.HttpClient
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.PlayerResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonPrimitive

/**
 * Cubic Music's streaming-only InnerTubeX resolver.
 *
 * Downloads deliberately do not call this object. They retain Cubic's existing
 * [app.it.fast4x.rimusic.service.MyDownloadHelper] resolver and URL cache.
 */
internal object CubicPlaybackResolver {
    private const val TAG = "CubicPlaybackResolver"
    private const val DEFAULT_STREAM_TTL_SECONDS = 5 * 60
    private const val CLIENT_FAILURE_TTL_MS = 5 * 60 * 1_000L
    private const val SESSION_CHANGE_RETRY_DELAY_MS = 200L
    // Live device logs show the direct-client pool consuming the full 7s budget before
    // tokenless VISIONOS in InnerTubeX returns a stream in ~300ms. Move to that proven
    // fallback sooner instead of leaving the first audible frame buffered for 8+ seconds.
    // Direct clients and InnerTubeX now race in parallel, so each gets a real budget instead of
    // InnerTubeX only starting after the direct pool had already burned 4.5s.
    private const val FAST_DIRECT_BUDGET_MS = 8_000L
    private const val INNERTUBEX_BUDGET_MS = 8_000L
    private const val ALTERNATE_PROVIDER_BUDGET_MS = 6_000L
    private const val RECOVERY_BUDGET_MS = 10_000L
    private const val POTOKEN_RACE_RECOVERY_WAIT_MS = 8_500L
    // A single slow player.js/EJS solve used to disable InnerTubeX for 10 minutes, which left
    // many songs with no working route. Rest briefly instead.
    private const val SLOW_CIPHER_REST_MS = 90 * 1_000L
    private const val STARTUP_VISITOR_BUDGET_MS = 8_000L
    private const val STARTUP_RESOLVER_BUDGET_MS = 20_000L

    @Volatile
    private var applicationContext: Context? = null

    @Volatile
    private var currentBundle: ExtractionBundle? = null

    @Volatile
    private var prewarming = false

    @Volatile
    private var realPlaybackRequested = false

    private val bundleMutex = Mutex()
    private val cipherAttemptMutex = Mutex()
    private val resolverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streamUrlCache = StreamUrlCache()
    private val playbackDataCache = ConcurrentHashMap<String, PlaybackData>()
    private val clientFailedIds = ConcurrentHashMap<String, MutableMap<String, Long>>()
    private val inFlightResolutions = ConcurrentHashMap<ResolutionKey, Deferred<CachedStreamUrl>>()

    @Volatile
    private var slowCipherRestUntilMs = 0L

    @Synchronized
    fun initialize(context: Context) {
        if (applicationContext == null) applicationContext = context.applicationContext
    }

    suspend fun prewarm() {
        if (prewarming || realPlaybackRequested) return
        prewarming = true
        try {
            // Establish the same renewable anonymous identity used by Cubic's direct playback
            // clients before InnerTubeX prepares BotGuard. This stays separate from a signed-in
            // browse cookie: account expiry must never poison media playback.
            runCatching {
                withTimeoutOrNull(STARTUP_VISITOR_BUDGET_MS) {
                    Store.ensureIosVisitorData()
                }
            }.onFailure {
                Timber.tag(TAG).w(it, "Anonymous visitor pre-warm skipped")
            }

            // If the user tapped Play during the visitor step, the audible request wins. Normal
            // resolution can lazily prepare anything still missing without waiting for startup.
            if (realPlaybackRequested) {
                Timber.tag(TAG).d("Startup resolver pre-warm yielded to real playback")
                return
            }

            val completed = withTimeoutOrNull(STARTUP_RESOLVER_BUDGET_MS) {
                // InnerTubeX prepares player config, cipher code and the BotGuard token here.
                bundle().extractor.prewarm()
                true
            } == true
            if (!completed) {
                Timber.tag(TAG).w(
                    "Startup resolver pre-warm timed out; on-demand fallbacks remain available",
                )
            }
        } finally {
            prewarming = false
        }
    }

    suspend fun preload(
        videoId: String,
        audioQualityFormat: AudioQualityFormat,
        connectionMetered: Boolean,
        allowBoundedRange: Boolean = true,
    ) {
        val quality = effectiveQuality(audioQualityFormat, connectionMetered)
        if (streamUrlCache[videoId, quality] == null) {
            resolveStream(
                videoId = videoId,
                audioQuality = quality,
                configuredAudioQuality = audioQualityFormat,
                connectionMetered = connectionMetered,
                allowBoundedRange = allowBoundedRange,
            )
        }
    }

    fun invalidate(
        videoId: String,
        rejectCurrentClient: Boolean,
        rejectedClientName: String? = null,
    ) {
        val failedClient = rejectedClientName
            ?: streamUrlCache.clientName(videoId)
            ?: playbackDataCache[videoId]?.streamClient
        streamUrlCache.invalidate(videoId)
        playbackDataCache.remove(videoId)

        if (rejectCurrentClient && !failedClient.isNullOrBlank()) {
            markClientFailed(failedClient, videoId)
        }
    }

    fun clear() {
        streamUrlCache.clear()
        playbackDataCache.clear()
        clientFailedIds.clear()
        inFlightResolutions.values.forEach { it.cancel() }
        inFlightResolutions.clear()
        slowCipherRestUntilMs = 0L
    }

    fun clientName(videoId: String): String? =
        streamUrlCache.clientName(videoId) ?: playbackDataCache[videoId]?.streamClient

    fun cachedStreamUri(videoId: String) = streamUrlCache.cachedUrl(videoId)?.toUri()

    /** Request headers paired with the currently cached Cubic stream URL. */
    fun cachedStreamRequestHeaders(videoId: String): Map<String, String> =
        streamUrlCache.cachedRequestHeaders(videoId)

    suspend fun refreshAfterStreamRejection(): Boolean {
        val changed = bundle().cipherService.refreshAfterStreamRejection()
        if (changed) {
            // Keep per-video CDN rejections. Clearing them here makes the next attempt pick
            // the same client and repeat its 403, even when another client can play the song.
            slowCipherRestUntilMs = 0L
        }
        return changed
    }

    @UnstableApi
    fun process(
        dataSpec: DataSpec,
        videoId: String,
        audioQualityFormat: AudioQualityFormat,
        connectionMetered: Boolean,
        allowBoundedRange: Boolean = true,
    ): DataSpec {
        // Optional startup work must never take priority over an audible request.
        realPlaybackRequested = true
        val startedAt = System.nanoTime()
        return try {
            runBlocking(Dispatchers.IO) {
                val quality = effectiveQuality(audioQualityFormat, connectionMetered)
                streamUrlCache[videoId, quality]?.let { cached ->
                    PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId)
                    Timber.tag(TAG).d(
                        "RESOLUTION videoId=%s outcome=CACHE_HIT client=%s elapsedMs=%d",
                        videoId,
                        cached.clientName,
                        elapsedMs(startedAt),
                    )
                    return@runBlocking dataSpec.withResolvedStream(cached)
                }

                val resolved = resolveStream(
                    videoId = videoId,
                    audioQuality = quality,
                    configuredAudioQuality = audioQualityFormat,
                    connectionMetered = connectionMetered,
                    allowBoundedRange = allowBoundedRange,
                )
                PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId)
                Timber.tag(TAG).d(
                    "RESOLUTION videoId=%s outcome=OK client=%s elapsedMs=%d",
                    videoId,
                    resolved.clientName,
                    elapsedMs(startedAt),
                )
                dataSpec.withResolvedStream(resolved)
            }
        } catch (error: CancellationException) {
            if (error.cause is InterruptedException) {
                Timber.tag(TAG).w("Resolution interrupted for %s", videoId)
                throw IOException("Stream resolution interrupted for $videoId", error)
            }
            throw error
        } catch (error: InterruptedException) {
            Timber.tag(TAG).w("Resolution interrupted for %s", videoId)
            throw IOException("Stream resolution interrupted for $videoId", error)
        } catch (error: Exception) {
            Timber.tag(TAG).w(
                error,
                "RESOLUTION videoId=%s outcome=FAILED exception=%s elapsedMs=%d",
                videoId,
                error.javaClass.simpleName,
                elapsedMs(startedAt),
            )
            throw error
        }
    }

    private suspend fun resolveStream(
        videoId: String,
        audioQuality: InnerTubeXAudioQuality,
        configuredAudioQuality: AudioQualityFormat,
        connectionMetered: Boolean,
        allowBoundedRange: Boolean,
    ): CachedStreamUrl {
        var invalidationRetries = 0
        while (true) {
            streamUrlCache[videoId, audioQuality]?.let { return it }
            // A cache read can evict an expired URL and advance its generation.
            val expectedGeneration = streamUrlCache.generation(videoId)

            val key = ResolutionKey(videoId, audioQuality, allowBoundedRange, expectedGeneration)
            val candidate = resolverScope.async(start = CoroutineStart.LAZY) {
                resolveStreamOnce(
                    videoId = videoId,
                    audioQuality = audioQuality,
                    configuredAudioQuality = configuredAudioQuality,
                    connectionMetered = connectionMetered,
                    allowBoundedRange = allowBoundedRange,
                    expectedGeneration = expectedGeneration,
                )
            }
            val existing = inFlightResolutions.putIfAbsent(key, candidate)
            val active = existing ?: candidate.also { created ->
                created.invokeOnCompletion { inFlightResolutions.remove(key, created) }
                created.start()
            }
            if (existing != null) {
                candidate.cancel()
                Timber.tag(TAG).d("Joining in-flight resolution for %s", videoId)
            }

            try {
                return active.await()
            } catch (error: StreamInvalidatedDuringResolutionException) {
                val wasInvalidated = streamUrlCache.generation(videoId) != expectedGeneration
                if (!wasInvalidated || invalidationRetries >= 1) throw error
                invalidationRetries++
                Timber.tag(TAG).i(
                    "Stream resolution for %s overlapped cache invalidation; resolving once more",
                    videoId,
                )
            }
        }
    }

    private suspend fun resolveStreamOnce(
        videoId: String,
        audioQuality: InnerTubeXAudioQuality,
        configuredAudioQuality: AudioQualityFormat,
        connectionMetered: Boolean,
        allowBoundedRange: Boolean,
        expectedGeneration: Long,
    ): CachedStreamUrl {
        var lastFailure: Throwable? = null
        val startupPrewarmWasActive = prewarming || PoTokenGenerator.shared.isPrewarmInProgress

        // Race the direct-URL clients against InnerTubeX: whichever produces a stream first wins.
        // Previously these ran one after another, so a slow cipher/EJS solve (e.g. a failed
        // `sig` challenge) could exhaust the time and the track was reported as unplayable.
        val raceStartedAt = System.nanoTime()
        val directAttempt = resolverScope.async {
            runCatching {
                withTimeoutOrNull(FAST_DIRECT_BUDGET_MS) {
                    resolveCubicFastPlaybackStream(
                        videoId = videoId,
                        audioQualityFormat = configuredAudioQuality,
                        connectionMetered = connectionMetered,
                    )
                } ?: throw IOException("Fast direct playback exceeded ${FAST_DIRECT_BUDGET_MS}ms")
            }
        }
        val innerTubeAttempt = resolverScope.async {
            resolveInnerTubeXWithinBudget(
                videoId = videoId,
                audioQuality = audioQuality,
                allowBoundedRange = allowBoundedRange,
            )
        }
        try {
            var directDone = false
            var innerTubeDone = false
            while (!directDone || !innerTubeDone) {
                val winner = select<RaceResult> {
                    if (!directDone) directAttempt.onAwait { RaceResult.Direct(it) }
                    if (!innerTubeDone) innerTubeAttempt.onAwait { RaceResult.InnerTube(it) }
                }
                when (winner) {
                    is RaceResult.Direct -> {
                        directDone = true
                        val direct = winner.result.getOrElse { error ->
                            lastFailure = lastFailure ?: error
                            Timber.tag(TAG).d(
                                "Fast direct playback unavailable for %s (%s)",
                                videoId,
                                error.javaClass.simpleName,
                            )
                            null
                        } ?: continue
                        Timber.tag(TAG).d(
                            "Fast direct playback resolved %s via %s in %dms",
                            videoId,
                            direct.clientName,
                            elapsedMs(raceStartedAt),
                        )
                        PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId)
                        return rememberResolvedStream(videoId, direct, audioQuality, expectedGeneration)
                    }
                    is RaceResult.InnerTube -> {
                        innerTubeDone = true
                        val data = winner.result.getOrElse { error ->
                            lastFailure = error
                            null
                        } ?: continue
                        Timber.tag(TAG).d(
                            "InnerTubeX resolved %s via %s in %dms",
                            videoId,
                            data.streamClient,
                            elapsedMs(raceStartedAt),
                        )
                        return rememberInnerTubePlaybackData(videoId, data, audioQuality, expectedGeneration)
                    }
                }
            }
        } finally {
            directAttempt.cancel()
            innerTubeAttempt.cancel()
        }

        val alternateStartedAt = System.nanoTime()
        val alternate = runCatching {
            withTimeoutOrNull(ALTERNATE_PROVIDER_BUDGET_MS) {
                resolveCubicAlternatePlaybackStream(
                    videoId = videoId,
                    audioQualityFormat = configuredAudioQuality,
                    connectionMetered = connectionMetered,
                )
            }
        }.onFailure { lastFailure = it }.getOrNull()
        if (alternate != null) {
            Timber.tag(TAG).w(
                "Recovered playback for %s via %s in %dms",
                videoId,
                alternate.clientName,
                elapsedMs(alternateStartedAt),
            )
            return rememberResolvedStream(videoId, alternate, audioQuality, expectedGeneration)
        }

        // A first request can race startup BotGuard/PoToken preparation. Preserve the normal
        // fast and alternate routes above; only when all failed, wait briefly for that in-flight
        // warm-up and retry InnerTubeX once if it produced a usable token.
        if (startupPrewarmWasActive && awaitStartupPoToken(POTOKEN_RACE_RECOVERY_WAIT_MS)) {
            val tokenRetry = resolveInnerTubeXWithinBudget(videoId, audioQuality, allowBoundedRange)
                .onFailure { lastFailure = it }
                .getOrNull()
            if (tokenRetry != null) {
                Timber.tag(TAG).i("Recovered %s after startup PoToken warm-up", videoId)
                return rememberInnerTubePlaybackData(videoId, tokenRetry, audioQuality, expectedGeneration)
            }
        }

        // Last chance: the full client pool (web/TV clients with local or NewPipe cipher) and a
        // fresh anonymous identity. Slower, but far better than "song can't be played".
        val recoveryStartedAt = System.nanoTime()
        val recovered = runCatching {
            withTimeoutOrNull(RECOVERY_BUDGET_MS) {
                resolveCubicRecoveryPlaybackStream(
                    videoId = videoId,
                    audioQualityFormat = configuredAudioQuality,
                    connectionMetered = connectionMetered,
                )
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            lastFailure = error
        }.getOrNull()
        if (recovered != null) {
            Timber.tag(TAG).w(
                "Recovered playback for %s via full client pool (%s) in %dms",
                videoId,
                recovered.clientName,
                elapsedMs(recoveryStartedAt),
            )
            PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId)
            return rememberResolvedStream(videoId, recovered, audioQuality, expectedGeneration)
        }

        throw playbackException(
            videoId,
            lastFailure ?: IOException("No Cubic playback source resolved within the time budget"),
        )
    }

    private sealed interface RaceResult {
        class Direct(val result: Result<CubicResolvedPlaybackStream>) : RaceResult
        class InnerTube(val result: Result<PlaybackData>) : RaceResult
    }

    private suspend fun awaitStartupPoToken(timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) {
            while (prewarming) delay(50L)
            PoTokenGenerator.shared.awaitPrewarmResult(timeoutMs)
        } ?: false

    private fun rememberInnerTubePlaybackData(
        videoId: String,
        innerTubeData: PlaybackData,
        audioQuality: InnerTubeXAudioQuality,
        expectedGeneration: Long,
    ): CachedStreamUrl {
        val contentLength = innerTubeData.format.contentLengthValue ?: 1_000_000L
        val streamUrl = innerTubeData.streamUrl.toUri().buildUpon()
            .appendQueryParameter("range", "0-$contentLength")
            .build()
            .toString()
        val resolved = CubicResolvedPlaybackStream(
            uri = streamUrl.toUri(),
            clientName = innerTubeData.streamClient,
            requestHeaders = innerTubeData.streamHeaders,
            expiresInSeconds = innerTubeData.streamExpiresInSeconds,
        )
        PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId)
        val cached = rememberResolvedStream(
            videoId = videoId,
            resolved = resolved,
            audioQuality = audioQuality,
            expectedGeneration = expectedGeneration,
            requireBoundedRange = innerTubeData.requireBoundedRange,
            rangeChunkSizeBytes = innerTubeData.rangeChunkSizeBytes,
            useRangeChunks = innerTubeData.useRangeChunks,
        )
        playbackDataCache[videoId] = innerTubeData
        onCubicPlaybackFormatResolved(videoId, innerTubeData.format)
        return cached
    }

    private suspend fun resolveInnerTubeXWithinBudget(
        videoId: String,
        audioQuality: InnerTubeXAudioQuality,
        allowBoundedRange: Boolean,
    ): Result<PlaybackData> {
        val now = System.currentTimeMillis()
        if (now < slowCipherRestUntilMs) {
            return Result.failure(IOException("InnerTubeX cipher path is resting after a slow failure"))
        }
        // Wait for a concurrent resolution (e.g. next-track preload) instead of failing this
        // song outright; the wait counts against the same budget below.
        val attempt = resolverScope.async {
            cipherAttemptMutex.withLock {
                resolveInnerTubeXWithSessionRetry(videoId, audioQuality, allowBoundedRange)
            }
        }
        val resolved = try {
            withTimeoutOrNull(INNERTUBEX_BUDGET_MS) { attempt.await() }
        } catch (error: CancellationException) {
            // The attempt runs in resolverScope, not as our child: if the caller lost the race
            // or was cancelled, stop it so it does not keep holding the cipher lock.
            if (!attempt.isCancelled) {
                attempt.cancel()
                throw error
            }
            return Result.failure(error)
        } catch (error: Exception) {
            return Result.failure(error)
        }
        if (resolved != null) return Result.success(resolved)

        slowCipherRestUntilMs = System.currentTimeMillis() + SLOW_CIPHER_REST_MS
        attempt.cancel()
        Timber.tag(TAG).w(
            "InnerTubeX exceeded %dms for %s; resting the slow cipher path",
            INNERTUBEX_BUDGET_MS,
            videoId,
        )
        return Result.failure(IOException("InnerTubeX resolution exceeded ${INNERTUBEX_BUDGET_MS}ms"))
    }

    private suspend fun resolveInnerTubeXWithSessionRetry(
        videoId: String,
        audioQuality: InnerTubeXAudioQuality,
        allowBoundedRange: Boolean,
    ): PlaybackData {
        var lastSessionCancellation: CancellationException? = null
        for (attempt in 0..1) {
            try {
                if (attempt > 0) {
                    Timber.tag(TAG).d("Retrying %s after InnerTube session change", videoId)
                }
                return playerResponseForPlayback(videoId, audioQuality, allowBoundedRange)
                    .getOrElse { throw it }
            } catch (error: CancellationException) {
                if (
                    error.message?.contains("InnerTube session changed", ignoreCase = true) == true &&
                    attempt == 0
                ) {
                    lastSessionCancellation = error
                    delay(SESSION_CHANGE_RETRY_DELAY_MS)
                    continue
                }
                throw error
            }
        }
        throw lastSessionCancellation ?: CancellationException("InnerTubeX resolution cancelled")
    }

    private fun rememberResolvedStream(
        videoId: String,
        resolved: CubicResolvedPlaybackStream,
        audioQuality: InnerTubeXAudioQuality,
        expectedGeneration: Long,
        requireBoundedRange: Boolean = false,
        rangeChunkSizeBytes: Long = 0L,
        useRangeChunks: Boolean = false,
    ): CachedStreamUrl {
        val cached = CachedStreamUrl(
            url = resolved.uri.toString(),
            requestHeaders = resolved.requestHeaders,
            clientName = resolved.clientName,
            requireBoundedRange = requireBoundedRange,
            rangeChunkSizeBytes = rangeChunkSizeBytes,
            useRangeChunks = useRangeChunks,
        )
        val cachedSuccessfully = streamUrlCache.put(
            mediaId = videoId,
            url = cached.url,
            requestHeaders = cached.requestHeaders,
            clientName = cached.clientName,
            expiresInSeconds = resolved.expiresInSeconds,
            requireBoundedRange = cached.requireBoundedRange,
            rangeChunkSizeBytes = cached.rangeChunkSizeBytes,
            useRangeChunks = cached.useRangeChunks,
            quality = audioQuality,
            expectedGeneration = expectedGeneration,
        )
        if (!cachedSuccessfully) {
            throw StreamInvalidatedDuringResolutionException(
                "Stream expired or was invalidated during resolution for $videoId",
            )
        }
        return cached
    }

    private suspend fun playerResponseForPlayback(
        videoId: String,
        audioQuality: InnerTubeXAudioQuality,
        allowBoundedRange: Boolean,
    ): Result<PlaybackData> =
        try {
            val hints = ContentHints().withStreamCapabilities(
                allowHls = false,
                allowSabr = false,
                allowBoundedRange = allowBoundedRange,
            )
            val stream = requireNotNull(
                bundle().extractor.extract(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = failedClients(videoId),
                    audioQuality = audioQuality,
                    clientPlaybackNonce = generateClientPlaybackNonce(),
                )
            ) { "InnerTubeX returned no playable stream" }
            check(stream.sabrBootstrap == null) { "SABR is not supported by Cubic's Media3 source" }
            if (stream.audioUrl.toUri().isPlaybackStreamNearExpiry()) {
                throw IOException("InnerTubeX returned an expiring stream URL for $videoId")
            }
            Result.success(stream.toPlaybackData())
        } catch (error: CancellationException) {
            throw error
        } catch (error: StreamResolveException) {
            val cause = error.cause
            Result.failure(
                if (error.reason == StreamResolveException.Reason.NETWORK && cause != null) cause else error
            )
        } catch (error: Exception) {
            Result.failure(error)
        }

    private suspend fun bundle(): ExtractionBundle {
        return bundleMutex.withLock {
            val latestHttpClient = Innertube.client
            currentBundle?.takeIf { it.httpClient === latestHttpClient }?.let { current ->
                synchronizeSession(current)
                return@withLock current
            }

            currentBundle?.let { old ->
                runCatching { old.cipherService.dispose() }
                runCatching { old.innerTube.close() }
            }

            val externalSession = externalSession()
            val innerTube = com.metrolist.innertubex.InnerTube(latestHttpClient, logger = logger)
            applySession(innerTube, externalSession)
            val remoteStore = RemotePlayerConfigStore(latestHttpClient, configRepository, logger)
            val cipherService = YouTubeCipherService(latestHttpClient, remoteStore, logger)
            val extractor = InnerTubeExtractor(
                configParser = YtConfigParserImpl(
                    latestHttpClient,
                    innerTube,
                    remoteStore,
                    logger,
                ).withEmbeddedConfigFallback(),
                cipherService = cipherService,
                innerTube = innerTube,
                tokenProvider = tokenProvider,
                logger = logger,
            )
            ExtractionBundle(latestHttpClient, innerTube, cipherService, extractor, externalSession)
                .also { currentBundle = it }
        }
    }

    /**
     * Keep account/locale changes compatible with Cubic's existing browsing session without
     * overwriting visitor data that InnerTubeX refreshes internally during normal playback.
     */
    private fun synchronizeSession(bundle: ExtractionBundle) {
        val latest = externalSession()
        if (latest == bundle.externalSession) return
        applySession(bundle.innerTube, latest)
        bundle.externalSession = latest
        streamUrlCache.clear()
        playbackDataCache.clear()
        clientFailedIds.clear()
    }

    private fun applySession(
        innerTube: com.metrolist.innertubex.InnerTube,
        session: ExternalSession,
    ) {
        innerTube.locale = com.metrolist.innertubex.models.YouTubeLocale(
            gl = session.gl,
            hl = session.hl,
        )
        innerTube.replaceSession(
            cookie = session.cookie,
            visitorData = session.visitorData,
            dataSyncId = session.dataSyncId,
            authUser = "0",
            useLoginForBrowse = false,
        )
    }

    private fun externalSession() = ExternalSession(
        gl = Innertube.locale.gl.ifBlank { "US" },
        hl = Innertube.locale.hl.ifBlank { "en" },
        // Playback is intentionally anonymous. Signed-in cookies/dataSyncId remain available to
        // browse and library calls, but an expired account session cannot break stream extraction.
        cookie = null,
        visitorData = Store.cachedIosVisitorData().normalizedSessionValue(),
        dataSyncId = null,
    )

    private val configRepository: PlayerConfigRepository by lazy {
        val context = requireNotNull(applicationContext) { "CubicPlaybackResolver is not initialized" }
        AndroidPlayerConfigRepository(context)
    }

    private val tokenProvider = object : TokenProvider {
        override val capabilities = TokenProviderCapabilities(
            providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
            usesWebView = true,
        )

        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult? =
            (if (prewarming) {
                PoTokenGenerator.shared.prewarmWebClientPoToken(videoId, visitorData)
            } else {
                PoTokenGenerator.shared.getWebClientPoToken(videoId, visitorData)
            })?.let { token ->
                PoTokenResult(
                    playerRequestToken = token.playerRequestPoToken,
                    streamingDataToken = token.streamingDataPoToken,
                    visitorData = visitorData,
                )
            }
    }

    private val logger = InnerTubeLogger { event ->
        val details = event.details.entries.joinToString(prefix = " [", postfix = "]") {
            "${it.key}=${it.value}"
        }
        val message = event.message + details.takeUnless { event.details.isEmpty() }.orEmpty()
        when (event.level) {
            InnerTubeLogLevel.DEBUG -> Timber.tag(event.tag).d(message)
            InnerTubeLogLevel.INFO -> Timber.tag(event.tag).i(message)
            InnerTubeLogLevel.WARN -> Timber.tag(event.tag).w(message)
            InnerTubeLogLevel.ERROR -> Timber.tag(event.tag).e(message)
        }
    }

    private fun effectiveQuality(
        configured: AudioQualityFormat,
        connectionMetered: Boolean,
    ): InnerTubeXAudioQuality =
        when (
            MobileDataPolicy.effectiveAudioQuality(
                context = appContext(),
                configured = configured,
                connectionMetered = connectionMetered,
            )
        ) {
            AudioQualityFormat.High -> InnerTubeXAudioQuality.HIGH
            AudioQualityFormat.Low -> InnerTubeXAudioQuality.LOW
            else -> if (connectionMetered) InnerTubeXAudioQuality.LOW else InnerTubeXAudioQuality.AUTO
        }

    private fun markClientFailed(clientName: String, videoId: String) {
        clientFailedIds.getOrPut(clientName) { ConcurrentHashMap() }[videoId] = System.currentTimeMillis()
        Timber.tag(TAG).d("Excluded rejected client %s for %s", clientName, videoId)
    }

    private fun failedClients(videoId: String): Set<String> {
        val now = System.currentTimeMillis()
        return buildSet {
            clientFailedIds.forEach { (client, failures) ->
                failures.entries.removeIf { now - it.value >= CLIENT_FAILURE_TTL_MS }
                if (failures.containsKey(videoId)) add(client)
                if (failures.isEmpty()) clientFailedIds.remove(client, failures)
            }
        }
    }

    private fun playbackException(videoId: String, error: Throwable): PlaybackException =
        when {
            error is IOException -> PlaybackException(
                "Stream resolution IO error for $videoId: ${error.message}",
                error,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
            error.message?.contains("403") == true ||
                error.message?.contains("forbidden", ignoreCase = true) == true -> PlaybackException(
                "Stream forbidden for $videoId: ${error.message}",
                error,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            )
            error.message?.contains("410") == true ||
                error.message?.contains("expired", ignoreCase = true) == true -> PlaybackException(
                "Stream expired for $videoId: ${error.message}",
                error,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            )
            else -> PlaybackException(
                "Stream resolution failed for $videoId: ${error.message}",
                error,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
        }

    private fun ExtractedStream.toPlaybackData(): PlaybackData {
        val metadata = mediaMetadata
        val fullMimeType = if (codecs.isNullOrBlank()) {
            mimeType.orEmpty()
        } else {
            "${mimeType.orEmpty()}; codecs=\"$codecs\""
        }
        return PlaybackData(
            format = PlayerResponse.StreamingData.Format(
                itag = JsonPrimitive(itag),
                url = audioUrl,
                mimeType = fullMimeType,
                bitrate = JsonPrimitive(bitrate ?: 0),
                width = null,
                height = null,
                contentLength = contentLengthBytes?.let { JsonPrimitive(it) },
                quality = "",
                fps = null,
                qualityLabel = null,
                averageBitrate = bitrate?.let { JsonPrimitive(it) },
                audioQuality = null,
                approxDurationMs = metadata?.durationSeconds?.times(1000)?.toString(),
                audioSampleRate = sampleRate?.let { JsonPrimitive(it) },
                audioChannels = null,
                loudnessDb = loudnessDb,
                lastModified = null,
                signatureCipher = null,
            ),
            streamUrl = audioUrl,
            // The app currently builds with an older Kotlin toolchain than InnerTubeX. Keep a
            // deliberately short cache lifetime instead of exposing the library's newer
            // kotlin.time.Instant type across that compiler boundary. Signed URLs normally live
            // much longer, so five minutes remains conservative and forces predictable renewal.
            streamExpiresInSeconds = DEFAULT_STREAM_TTL_SECONDS,
            streamClient = clientName,
            streamHeaders = headers,
            requireBoundedRange = requireBoundedRange,
            rangeChunkSizeBytes = rangeChunkSizeBytes,
            useRangeChunks = useRangeChunks,
        )
    }

    private fun elapsedMs(startedAt: Long): Long = (System.nanoTime() - startedAt) / 1_000_000L

    private data class PlaybackData(
        val format: PlayerResponse.StreamingData.Format,
        val streamUrl: String,
        val streamExpiresInSeconds: Int,
        val streamClient: String,
        val streamHeaders: Map<String, String>,
        val requireBoundedRange: Boolean,
        val rangeChunkSizeBytes: Long,
        val useRangeChunks: Boolean,
    )

    private class StreamInvalidatedDuringResolutionException(message: String) : IOException(message)

    private data class ResolutionKey(
        val videoId: String,
        val audioQuality: InnerTubeXAudioQuality,
        val allowBoundedRange: Boolean,
        val generation: Long,
    )

    private data class ExtractionBundle(
        val httpClient: HttpClient,
        val innerTube: com.metrolist.innertubex.InnerTube,
        val cipherService: YouTubeCipherService,
        val extractor: InnerTubeExtractor,
        var externalSession: ExternalSession,
    )

    private data class ExternalSession(
        val gl: String,
        val hl: String,
        val cookie: String?,
        val visitorData: String?,
        val dataSyncId: String?,
    )

    private class AndroidPlayerConfigRepository(context: Context) : PlayerConfigRepository {
        private val preferences = context.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)

        override val enabled = true
        override val sourceUrl = PLAYER_CONFIG_URL
        override val defaultSourceUrl = PLAYER_CONFIG_URL
        override var cachedJson: String
            get() = preferences.getString("json", "").orEmpty()
            set(value) = preferences.edit().putString("json", value).apply()
        override var cachedAtMs: Long
            get() = preferences.getLong("cached_at_ms", 0L)
            set(value) = preferences.edit().putLong("cached_at_ms", value).apply()
        override var cachedSourceUrl: String
            get() = preferences.getString("source_url", "").orEmpty()
            set(value) = preferences.edit().putString("source_url", value).apply()
        override var cachedEtag: String
            get() = preferences.getString("etag", "").orEmpty()
            set(value) = preferences.edit().putString("etag", value).apply()

        private companion object {
            const val PLAYER_CONFIG_URL =
                "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"
        }
    }
}

private const val STREAM_EXPIRY_SAFETY_MS = 30_000L

private data class CachedStreamUrl(
    val url: String,
    val requestHeaders: Map<String, String>,
    val clientName: String,
    val requireBoundedRange: Boolean,
    val rangeChunkSizeBytes: Long,
    val useRangeChunks: Boolean,
)

private fun DataSpec.withResolvedStream(stream: CachedStreamUrl): DataSpec {
    val resolved = withUri(stream.url.toUri())
        .withRequestHeaders(httpRequestHeaders + stream.requestHeaders)
    if ((!stream.requireBoundedRange && !stream.useRangeChunks) || stream.rangeChunkSizeBytes <= 0L) {
        return resolved
    }
    val boundedLength = if (length == C.LENGTH_UNSET.toLong()) {
        stream.rangeChunkSizeBytes
    } else {
        minOf(length, stream.rangeChunkSizeBytes)
    }
    return resolved.subrange(0, boundedLength)
}

private class StreamUrlCache(
    private val maxEntries: Int = 500,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(
        val stream: CachedStreamUrl,
        val quality: InnerTubeXAudioQuality,
        val expiresAtMs: Long,
    )

    private val entries = object : LinkedHashMap<String, Entry>(0, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>): Boolean =
            size > maxEntries
    }
    private val generations = HashMap<String, Long>()

    operator fun get(mediaId: String, quality: InnerTubeXAudioQuality): CachedStreamUrl? =
        synchronized(entries) {
            val entry = entries[mediaId] ?: return@synchronized null
            if (entry.expiresAtMs <= now()) {
                entries.remove(mediaId)
                advanceGeneration(mediaId)
                return@synchronized null
            }
            if (entry.quality != quality) return@synchronized null
            entry.stream
        }

    fun clientName(mediaId: String): String? = synchronized(entries) {
        entries[mediaId]?.stream?.clientName
    }

    fun cachedUrl(mediaId: String): String? = synchronized(entries) {
        val entry = entries[mediaId] ?: return@synchronized null
        if (entry.expiresAtMs <= now()) {
            entries.remove(mediaId)
            advanceGeneration(mediaId)
            return@synchronized null
        }
        entry.stream.url
    }

    fun cachedRequestHeaders(mediaId: String): Map<String, String> = synchronized(entries) {
        val entry = entries[mediaId] ?: return@synchronized emptyMap()
        if (entry.expiresAtMs <= now()) {
            entries.remove(mediaId)
            advanceGeneration(mediaId)
            return@synchronized emptyMap()
        }
        entry.stream.requestHeaders
    }

    fun generation(mediaId: String): Long = synchronized(entries) {
        generations[mediaId] ?: 0L
    }

    fun put(
        mediaId: String,
        url: String,
        requestHeaders: Map<String, String>,
        clientName: String,
        expiresInSeconds: Int,
        requireBoundedRange: Boolean,
        rangeChunkSizeBytes: Long,
        useRangeChunks: Boolean,
        quality: InnerTubeXAudioQuality,
        expectedGeneration: Long,
    ): Boolean {
        val currentTimeMs = now()
        val ttlMs = expiresInSeconds.coerceAtLeast(0).toLong() * 1_000L
        val ttlExpiry = runCatching { Math.addExact(currentTimeMs, ttlMs) }.getOrDefault(Long.MAX_VALUE)
        val signedExpiry = runCatching {
            url.toUri().getQueryParameter("expire")?.toLongOrNull()?.let { Math.multiplyExact(it, 1_000L) }
        }.getOrNull()
        val earliestExpiry = minOf(ttlExpiry, signedExpiry ?: Long.MAX_VALUE)
        val expiresAt = if (earliestExpiry <= STREAM_EXPIRY_SAFETY_MS) 0L
            else earliestExpiry - STREAM_EXPIRY_SAFETY_MS
        synchronized(entries) {
            if ((generations[mediaId] ?: 0L) != expectedGeneration) return false
            if (expiresAt <= currentTimeMs) return false
            entries[mediaId] = Entry(
                stream = CachedStreamUrl(
                    url = url,
                    requestHeaders = requestHeaders.toMap(),
                    clientName = clientName,
                    requireBoundedRange = requireBoundedRange,
                    rangeChunkSizeBytes = rangeChunkSizeBytes,
                    useRangeChunks = useRangeChunks,
                ),
                quality = quality,
                expiresAtMs = expiresAt,
            )
            return true
        }
    }

    fun invalidate(mediaId: String) {
        synchronized(entries) {
            entries.remove(mediaId)
            advanceGeneration(mediaId)
        }
    }

    fun clear() {
        synchronized(entries) {
            entries.clear()
            generations.clear()
        }
    }

    private fun advanceGeneration(mediaId: String) {
        generations[mediaId] = (generations[mediaId] ?: 0L) + 1L
    }
}

private fun com.metrolist.innertubex.extraction.YtConfigParser.withEmbeddedConfigFallback():
    com.metrolist.innertubex.extraction.YtConfigParser =
    object : com.metrolist.innertubex.extraction.YtConfigParser by this {
        override suspend fun fetchConfig(videoId: String, useLoginCookies: Boolean) =
            try {
                this@withEmbeddedConfigFallback.fetchConfig(videoId, useLoginCookies)
            } catch (_: IllegalStateException) {
                this@withEmbeddedConfigFallback.fetchEmbeddedConfig(videoId, useLoginCookies = false)
            }
    }

private fun String?.normalizedSessionValue(): String? =
    this?.trim()?.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }
