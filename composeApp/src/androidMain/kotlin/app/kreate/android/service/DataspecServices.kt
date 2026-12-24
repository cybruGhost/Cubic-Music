package app.kreate.android.service

import android.content.ContentResolver
import android.content.Context as AndroidContext
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.okhttp.OkHttpDataSource
import app.kreate.android.R
import app.kreate.android.Threads
import app.cubic.android.core.network.Store
import app.kreate.android.utils.CharUtils
import com.google.gson.Gson
import com.grack.nanojson.JsonObject
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.clients.YouTubeClient
import it.fast4x.innertube.clients.YouTubeLocale
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.radio.RADIO_MEDIA_ID_PREFIX
import it.fast4x.innertube.Innertube.SearchFilter
import it.fast4x.innertube.models.Context
import it.fast4x.innertube.models.PlayerResponse
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.models.bodies.SearchBody
import it.fast4x.innertube.requests.nextPage
import it.fast4x.innertube.requests.searchPage
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.models.Format
import app.it.fast4x.rimusic.service.LoginRequiredException
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.NoInternetException
import app.it.fast4x.rimusic.service.PlayableFormatNotFoundException
import app.it.fast4x.rimusic.service.UnknownException
import app.it.fast4x.rimusic.service.UnplayableException
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.utils.isNetworkConnected
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeRequestThrottler
import app.it.fast4x.rimusic.utils.isConnectionMetered
import app.it.fast4x.rimusic.utils.MobileDataPolicy
import app.it.fast4x.rimusic.utils.getPipedSession
import app.it.fast4x.rimusic.utils.preferences
import app.cubic.android.core.network.NetworkClientFactory
import app.cubic.android.core.utils.cipher.CipherDeobfuscator
import app.cubic.android.core.utils.potoken.PoTokenGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import app.kreate.android.me.knighthat.utils.Toaster
import it.fast4x.invidious.Invidious
import it.fast4x.piped.Piped
import org.jetbrains.annotations.Blocking
import org.jetbrains.annotations.NonBlocking
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeStreamHelper
import java.net.UnknownHostException
import java.text.Normalizer
import java.util.Locale
import it.fast4x.innertube.requests.player
import it.fast4x.innertube.utils.NewPipeUtils
import it.fast4x.innertube.utils.from
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber

private const val CHUNK_LENGTH = 8 * 1024 * 1024L // ArchiveTune-sized range; usually one request per song
private const val STREAM_RESOLVE_RETRIES = 2
private const val FORMAT_CACHE_EXPIRY_SAFETY_MS = 30_000L
private const val STREAM_CACHE_FALLBACK_TTL_MS = 5 * 60 * 1000L

/** Signed CDN URLs can pass a probe and still expire before Media3's next range request. */
internal fun Uri.isPlaybackStreamNearExpiry(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!isHierarchical) return false
    val expirySeconds = getQueryParameter("expire")?.toLongOrNull() ?: return false
    return expirySeconds <= (nowMs + FORMAT_CACHE_EXPIRY_SAFETY_MS) / 1_000L
}
private const val ANONYMOUS_IDENTITY_RENEWAL_COOLDOWN_MS = 3 * 60 * 1000L
private const val CIPHER_RESOLVE_TIMEOUT_MS = 2_500L
// NewPipe calls are blocking network/JS work; never let one stall a whole client pass.
private const val NEWPIPE_RESOLVE_TIMEOUT_MS = 3_500L
private const val INNERTUBE_CLIENT_TIMEOUT_MS = 10_000L
private const val STREAM_CLIENT_FAILURE_BACKOFF_MS = 10 * 60 * 1000L
private const val STREAM_CLIENT_PROTOCOL_BACKOFF_MS = 15 * 60 * 1000L
private const val STREAM_CLIENT_REJECTION_WINDOW_MS = 2 * 60 * 1000L
private const val VIDEO_INNERTUBE_CLIENT_TIMEOUT_MS = 6_000L
private const val LAST_SUCCESSFUL_YT_CLIENT_NOAUTH_KEY = "last_successful_yt_client_noauth"
private const val LAST_SUCCESSFUL_YT_VIDEO_CLIENT_NOAUTH_KEY = "last_successful_yt_video_client_noauth"
private const val VIDEO_STREAM_CACHE_TTL_MS = 8L * 60L * 1_000L
private const val VIDEO_STREAM_CACHE_MAX_ENTRIES = 48
private const val VIDEO_RESOLVER_CLIENT_TRUST_MS = 10L * 60L * 1_000L

private data class CachedVideoStream(
    val createdAtMs: Long,
    val stream: ResolvedVideoStream,
)

private val formatCache = mutableMapOf<String, Uri>()
private val formatExpiryByUrl = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val formatCacheLock = Any()
private val forceFormatResolveIds = mutableSetOf<String>()
private val failedStreamClientsUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val failedStreamClientProtocolsUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val streamClientPlaybackRejections = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val innertubeVideoStreamCache = java.util.concurrent.ConcurrentHashMap<String, CachedVideoStream>()
private val failedVideoResolverClientsUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val trustedVideoResolverClientsUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val sessionRecoveryLock = Any()
private var lastAnonymousIdentityRenewalMs = 0L

// Playback order adapted from Blazify's resolver. Account cookies are intentionally excluded:
// they remain available to browse/library calls, while media resolution uses a renewable visitor.
private val FALLBACK_CLIENTS = listOf(
    YouTubeClient.VISIONOS,
    YouTubeClient.WEB_CREATOR,
    YouTubeClient.TVHTML5,
    YouTubeClient.ANDROID_VR_1_43_32,
    YouTubeClient.ANDROID_VR_1_61_48,
    YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
    YouTubeClient.IOS,
    YouTubeClient.IPADOS,
    YouTubeClient.ANDROID_CREATOR,
    YouTubeClient.ANDROID_VR_NO_AUTH,
    YouTubeClient.MOBILE,
    YouTubeClient.WEB,
    YouTubeClient.WEB_REMIX,
    YouTubeClient.IOS_MUSIC,
    YouTubeClient.ANDROID_MUSIC,
    YouTubeClient.ANDROID_TESTSUITE,
    YouTubeClient.ANDROID_UNPLUGGED,
)

// Core playback first asks clients which normally expose a direct media URL. This keeps a
// player.js cipher rotation from putting every tap behind the expensive JavaScript solver.
// The broader fallback list remains available to the legacy recovery path, while downloads
// continue to use INNERTUBEX_DOWNLOAD_CLIENTS below.
private val CUBIC_FAST_PLAYBACK_CLIENTS = listOf(
    YouTubeClient.VISIONOS,
    YouTubeClient.ANDROID_VR_1_43_32,
    YouTubeClient.ANDROID_VR_1_61_48,
    YouTubeClient.ANDROID_VR_NO_AUTH,
    YouTubeClient.ANDROID_CREATOR,
    YouTubeClient.MOBILE,
    YouTubeClient.ANDROID_TESTSUITE,
    YouTubeClient.IOS,
    YouTubeClient.IPADOS,
)

// Cubic Bits uses dedicated public video profiles. Unlike the audio/download path these do not
// ask NewPipe for a signature timestamp first; public highlight videos normally return direct
// MP4 URLs from Android, with iOS as the quick fallback. Keep this isolated from core playback.
private val CUBIC_BITS_ANDROID = YouTubeClient(
    clientName = "ANDROID",
    clientVersion = "21.26.364",
    api_key = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w",
    clientId = "3",
    userAgent = "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
    osName = "Android",
    osVersion = "11",
    androidSdkVersion = 30,
    xClientName = 3,
    loginSupported = false,
    useSignatureTimestamp = false,
    includeUserAgentInContext = true,
)

private val CUBIC_BITS_IOS = YouTubeClient(
    clientName = "IOS",
    clientVersion = "21.26.4",
    api_key = "AIzaSyB-63vPrdThhKuerbB2N_l7Kwwcxj6yUAc",
    clientId = "5",
    userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
    osName = "iPhone",
    osVersion = "18.3.2.22D82",
    deviceMake = "Apple",
    deviceModel = "iPhone16,2",
    xClientName = 5,
    loginSupported = false,
    useSignatureTimestamp = false,
    includeUserAgentInContext = true,
)

private val VIDEO_RESOLVER_CLIENTS = listOf(CUBIC_BITS_ANDROID, CUBIC_BITS_IOS) +
    FALLBACK_CLIENTS.filterNot { it == YouTubeClient.MOBILE || it == YouTubeClient.IOS }

private val INNERTUBEX_DOWNLOAD_CLIENTS = listOf(
    YouTubeClient.ANDROID_VR_1_65_10,
    YouTubeClient.ANDROID_MUSIC,
    YouTubeClient.IOS,
    YouTubeClient.VISIONOS,
    YouTubeClient.MOBILE,
    YouTubeClient.ANDROID_VR_NO_AUTH,
    YouTubeClient.IPADOS,
    YouTubeClient.WEB_REMIX,
    YouTubeClient.WEB,
)

enum class PlaybackSourceKind(val label: String) {
    Unknown("Waiting"),
    Local("Local"),
    YouTubeAndroid("YouTube"),
    YouTubeIos("YouTube iOS"),
    YouTubeInnertube("YouTube Player"),
    Invidious("Invidious"),
    Piped("Piped")
}

data class PlaybackSourceStatus(
    val source: PlaybackSourceKind = PlaybackSourceKind.Unknown,
    val videoId: String = "",
    val isFallback: Boolean = false,
    val updatedAt: Long = 0L
)

data class ResolvedVideoStream(
    val url: String,
    val mimeType: String,
    val width: Int?,
    val height: Int?,
    val audioUrl: String? = null,
    val audioMimeType: String? = null,
)

object PlaybackSourceMonitor {
    private val _status = MutableStateFlow(PlaybackSourceStatus())
    val status: StateFlow<PlaybackSourceStatus> = _status.asStateFlow()

    fun report(source: PlaybackSourceKind, videoId: String, isFallback: Boolean = false) {
        val normalizedVideoId = videoId.trim()
        val current = _status.value
        if (
            current.source == source &&
            current.videoId == normalizedVideoId &&
            current.isFallback == isFallback
        ) return

        _status.value = PlaybackSourceStatus(
            source = source,
            videoId = normalizedVideoId,
            isFallback = isFallback,
            updatedAt = System.currentTimeMillis()
        )
    }
}

/**
 * Store id of song just added to the database.
 * This is created to reduce load to Room
 */
@set:Synchronized
private var justInserted: String = ""

/**
 * Reach out to `next` endpoint for song's information.
 *
 * Info includes:
 * - Titles
 * - Artist(s)
 * - Album
 * - Thumbnails
 * - Duration
 *
 * ### If song IS already inside database
 *
 * It'll replace unmodified columns with fetched data
 *
 * ### If song IS NOT already inside database
 *
 * New record will be created and insert into database
 *
 */
@Blocking
private fun upsertSongInfo( videoId: String ) = runBlocking {       // Use this to prevent suspension of thread while waiting for response from YT

    // Skip adding if it's just added in previous call
    if( videoId == justInserted ) return@runBlocking

    Innertube.nextPage( NextBody(videoId = videoId) )?.fold(
        onSuccess = { nextPage ->
            val songItem = nextPage.itemsPage?.items?.firstOrNull() ?: return@fold
            Database.upsert( songItem )
        },
        onFailure = {
            when( it ) {
                // [UnknownHostException] means no internet connection in most cases
                // Set [justInserted] to this video will skip subsequence calls
                is UnknownHostException -> justInserted = videoId
                else                    -> Toaster.e( R.string.failed_to_fetch_original_property )
            }
        }
    )
}

/**
 * Upsert provided format to the database
 */
@NonBlocking
private fun upsertSongFormat( videoId: String, format: PlayerResponse.StreamingData.Format ) {
    // Skip adding if it's just added in previous call
    if( videoId == justInserted ) return

    runCatching {
        val itag = format.itagValue ?: return@runCatching
        val bitrate = format.bitrateValue ?: 0

        Database.asyncTransaction {
                  // Ensure Song exists first to satisfy Foreign Key constraint
            songTable.insertIgnore(Song.makePlaceholder(videoId))

            formatTable.insertIgnore(Format(
                videoId,
                itag,
                format.mimeType,
                bitrate.toLong(),
                format.contentLengthValue,
                format.lastModifiedValue,
                format.loudnessDb?.toFloat()
            ))
        }

        // Format must be added successfully before setting variable
        justInserted = videoId
    }
}

/** Persists format metadata emitted by Cubic's streaming resolver without exposing DB internals. */
internal fun onCubicPlaybackFormatResolved(
    videoId: String,
    format: PlayerResponse.StreamingData.Format,
) = upsertSongFormat(videoId, format)

//<editor-fold defaultstate="collapsed" desc="Extractors">
private val jsonParser =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        useArrayPolymorphism = true
        explicitNulls = false
    }

private val decimalThumbnailDimensionRegex =
    Regex("""("(?:height|width)"\s*:\s*)(\d+)\.0(?=[,}])""")

private fun normalizePlayerResponseJson(json: String): String =
    decimalThumbnailDimensionRegex.replace(json) { match ->
        "${match.groupValues[1]}${match.groupValues[2]}"
    }

@UnstableApi
private fun checkPlayability( playabilityStatus: PlayerResponse.PlayabilityStatus? ) {
    if( playabilityStatus?.status != "OK" )
        when( playabilityStatus?.status ) {
            "LOGIN_REQUIRED"    -> throw LoginRequiredException()
            "UNPLAYABLE"        -> throw UnplayableException()
            else                -> throw UnknownException()
        }
}

private fun PlayerResponse.hasPlayableAudioFormats(): Boolean =
    streamingData?.adaptiveFormats?.any { it.isAudio && (!it.url.isNullOrBlank() || !it.signatureCipher.isNullOrBlank()) } == true ||
        streamingData?.formats?.any { it.isAudio && (!it.url.isNullOrBlank() || !it.signatureCipher.isNullOrBlank()) } == true

private fun PlayerResponse.hasPlayableVideoFormats(): Boolean =
    streamingData?.adaptiveFormats?.any { it.isVideo && it.hasStreamUrl() } == true ||
        streamingData?.formats?.any { it.isVideo && it.hasStreamUrl() } == true

private val preferredAudioItags = listOf(251, 774, 141, 140, 250, 249, 139, 171)
private val supportedAudioCodecHints = listOf("mp4a.", "opus")

private fun PlayerResponse.StreamingData.Format.hasStreamUrl(): Boolean =
    !url.isNullOrBlank() || !signatureCipher.isNullOrBlank()

private fun PlayerResponse.StreamingData.Format.isPlayableAudioCandidate(): Boolean {
    if (!isAudio || !hasStreamUrl()) return false

    val itag = itagValue
    val bitrate = bitrateValue
    if (itag == null || bitrate == null || bitrate <= 0) {
        Timber.w(
            "Rejecting incomplete audio format: itag=%s bitrate=%s mime=%s",
            itag,
            bitrate,
            mimeType
        )
        return false
    }

    val normalizedMimeType = mimeType.lowercase()
    return supportedAudioCodecHints.any { normalizedMimeType.contains(it) }
}

private fun List<PlayerResponse.StreamingData.Format>.preferAudioItag(order: List<Int>): PlayerResponse.StreamingData.Format? =
    order.firstNotNullOfOrNull { preferredItag -> firstOrNull { it.itagValue == preferredItag } }

private fun extractFormat(
    streamingData: PlayerResponse.StreamingData?,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): PlayerResponse.StreamingData.Format? {
    val audioFormats = buildList {
        streamingData?.adaptiveFormats
            ?.filter { it.isPlayableAudioCandidate() }
            ?.let(::addAll)
        streamingData?.formats
            ?.filter { it.isPlayableAudioCandidate() }
            ?.let(::addAll)
    }.distinctBy { it.itagValue ?: it.mimeType + it.url.orEmpty() + it.signatureCipher.orEmpty() }

    if (audioFormats.isEmpty()) return null

    return when (
        MobileDataPolicy.effectiveAudioQuality(
            context = appContext(),
            configured = audioQualityFormat,
            connectionMetered = connectionMetered,
        )
    ) {
        AudioQualityFormat.High ->
            audioFormats.preferAudioItag(listOf(251, 774, 141, 140, 250, 249, 139, 171))
                ?: audioFormats.maxByOrNull { it.bitrateValue ?: 0 }

        AudioQualityFormat.Medium ->
            audioFormats.preferAudioItag(listOf(140, 250, 251, 774, 141, 249, 139, 171))
                ?: audioFormats.maxByOrNull { it.bitrateValue ?: 0 }

        AudioQualityFormat.Low ->
            audioFormats.preferAudioItag(listOf(139, 249, 250, 140, 171, 251, 774, 141))
                ?: audioFormats.minByOrNull { it.bitrateValue ?: Int.MAX_VALUE }

        AudioQualityFormat.Auto ->
            audioFormats.preferAudioItag(preferredAudioItags)
                ?: audioFormats.maxByOrNull { it.bitrateValue ?: 0 }
    }
}

private fun extractVideoFormat(
    streamingData: PlayerResponse.StreamingData?
): PlayerResponse.StreamingData.Format? {
    val adaptive = streamingData?.adaptiveFormats.orEmpty()
        .filter { it.isVideo && it.hasStreamUrl() }
    val muxed = streamingData?.formats.orEmpty()
        .filter { it.isVideo && it.hasStreamUrl() }

    return (adaptive + muxed)
        .distinctBy { it.itagValue ?: it.mimeType + it.url.orEmpty() + it.signatureCipher.orEmpty() }
        .sortedWith(
            compareByDescending<PlayerResponse.StreamingData.Format> {
                it.mimeType.startsWith("video/mp4", ignoreCase = true)
            }.thenByDescending {
                it.mimeType.contains("avc1", ignoreCase = true)
            }.thenByDescending {
                when (it.heightValue ?: 0) {
                    360 -> 5
                    480 -> 4
                    240 -> 3
                    720 -> 2
                    144 -> 1
                    else -> 0
                }
            }.thenByDescending {
                it.bitrateValue ?: 0
            }
        )
        .firstOrNull()
}
private fun attachPlaybackClientIdentity(url: String, client: YouTubeClient? = null): String {
    if (client == null) return url

    return url.toHttpUrlOrNull()
        ?.newBuilder()
        ?.setQueryParameter("c", client.clientName)
        ?.setQueryParameter("cver", client.clientVersion)
        ?.build()
        ?.toString()
        ?: url
}

private fun YouTubeClient.needsNTransform(): Boolean =
    useWebPoTokens || clientName in setOf("WEB", "WEB_REMIX", "WEB_CREATOR", "TVHTML5")

private fun requestCipherStateRefresh(clientName: String?) {
    val normalized = clientName?.trim()?.uppercase() ?: return
    if (normalized !in setOf("WEB", "WEB_REMIX", "WEB_CREATOR", "TVHTML5")) return

    CoroutineScope(Threads.DATASPEC_DISPATCHER).launch {
        runCatching { CipherDeobfuscator.onStreamRejected() }
            .onFailure { Timber.w(it, "Could not refresh rejected playback cipher state") }
    }
}

/** Bounded, interruptible NewPipe URL resolution (signature + n-transform). */
private suspend fun newPipeStreamUrl(
    format: PlayerResponse.StreamingData.Format,
    videoId: String,
): String? {
    val result = withTimeoutOrNull(NEWPIPE_RESOLVE_TIMEOUT_MS) {
        runInterruptible(Dispatchers.IO) { NewPipeUtils.getStreamUrl(format, videoId) }
    }
    if (result == null) {
        Timber.w("NewPipe stream URL resolution timed out for %s", videoId)
        return null
    }
    return result
        .onFailure { Timber.w(it, "NewPipe failed to resolve YouTube stream URL for %s", videoId) }
        .getOrNull()
}

private suspend fun resolveFormatStreamUrl(
    videoId: String,
    format: PlayerResponse.StreamingData.Format,
    client: YouTubeClient? = null
): String? {
    val signatureCipher = format.signatureCipher?.takeIf { it.isNotBlank() }
    val directUrl = format.url?.takeIf { it.isNotBlank() }
    val decipheredUrl = signatureCipher?.let { cipher ->
        withTimeoutOrNull(CIPHER_RESOLVE_TIMEOUT_MS) {
            CipherDeobfuscator.deobfuscateStreamUrl(cipher, videoId)
        }
    }
    var rawUrl = directUrl ?: decipheredUrl

    if (rawUrl == null) {
        rawUrl = newPipeStreamUrl(format, videoId)
    }
    rawUrl ?: return null

    if (client?.needsNTransform() == true && Regex("[?&]n=").containsMatchIn(rawUrl)) {
        val original = rawUrl
        val transformed = withTimeoutOrNull(CIPHER_RESOLVE_TIMEOUT_MS) {
            CipherDeobfuscator.transformNParamInUrl(original)
        }
        if (!transformed.isNullOrBlank() && transformed != original) {
            rawUrl = transformed
        } else {
            // Blazify falls back to NewPipe when the local n-transform cannot follow a new
            // player.js shape. Never hand the known-throttled address to Media3 as success.
            val newPipeUrl = newPipeStreamUrl(format, videoId)
            if (!newPipeUrl.isNullOrBlank() && newPipeUrl != original) {
                rawUrl = newPipeUrl
            } else {
                Timber.w("No working n-transform available for %s via %s", videoId, client.clientName)
                requestCipherStateRefresh(client.clientName)
                return null
            }
        }
    }

    return attachPlaybackClientIdentity(rawUrl, client)
}
private fun YouTubeClient.playbackOrigin(): String? = when {
    clientName.startsWith("WEB") -> "https://music.youtube.com"
    clientName.startsWith("TVHTML5") -> "https://www.youtube.com"
    else -> null
}

private fun YouTubeClient.playbackReferer(): String? = when {
    clientName.startsWith("WEB") -> "https://music.youtube.com/"
    clientName.startsWith("TVHTML5") -> "https://www.youtube.com/tv"
    else -> null
}

@UnstableApi
private suspend fun getFormatUrl(
    videoId: String,
    cpn: String,
    responseJson: JsonObject,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    streamingDataPoToken: String? = null,
    appendPlaybackParameters: Boolean = true,
    ytClient: YouTubeClient? = null,
): Uri {
    val jsonString = normalizePlayerResponseJson(Gson().toJson(responseJson))
    val playerResponse = jsonParser.decodeFromString<PlayerResponse>( jsonString )

    return getFormatUrl(
        videoId = videoId,
        cpn = cpn,
        playerResponse = playerResponse,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered,
        streamingDataPoToken = streamingDataPoToken,
        appendPlaybackParameters = appendPlaybackParameters,
        ytClient = ytClient
    )
}

@UnstableApi
private suspend fun getFormatUrl(
    videoId: String,
    cpn: String,
    playerResponse: PlayerResponse,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    streamingDataPoToken: String? = null,
    appendPlaybackParameters: Boolean = true,
    ytClient: YouTubeClient? = null,
): Uri {
    checkPlayability( playerResponse.playabilityStatus )

    val format = extractFormat( playerResponse.streamingData, audioQualityFormat, connectionMetered )
        ?: throw PlayableFormatNotFoundException()
    // Must stay cancellable: a runBlocking here made every caller's timeout/budget unenforceable,
    // so one stuck cipher client could swallow the whole playback resolution window.
    val formatUrl = resolveFormatStreamUrl(videoId, format, ytClient)
        ?: throw PlayableFormatNotFoundException()

    Timber.d("Resolved audio stream for %s: itag=%s mime=%s bitrate=%s contentLength=%s isAudio=%s", videoId, format.itagValue, format.mimeType, format.bitrateValue, format.contentLengthValue, format.isAudio)
    CoroutineScope( Threads.DATASPEC_DISPATCHER ).launch { upsertSongFormat( videoId, format ) }

    val uri = formatUrl.toUri()
    if (!appendPlaybackParameters) return uri

    return uri.buildUpon()
        .appendQueryParameter( "cpn", cpn )
        .apply {
            streamingDataPoToken
                ?.takeIf { it.isNotBlank() }
                ?.let { appendQueryParameter("pot", it) }
        }
        .build()
}

@UnstableApi
suspend fun getAndroidReelFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): Uri {
    val cpn = CharUtils.randomString( 16 )
    val response = YoutubeStreamHelper.getAndroidReelPlayerResponse( ContentCountry.DEFAULT, Localization.DEFAULT, videoId, cpn )
    return getFormatUrl( videoId, cpn, response, audioQualityFormat, connectionMetered )
}

@UnstableApi
suspend fun getIosFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): Uri = getInnertubePlayerFormatUrl(
    videoId = videoId,
    audioQualityFormat = audioQualityFormat,
    connectionMetered = connectionMetered,
)

@UnstableApi
suspend fun getInnertubePlayerFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    forDownload: Boolean = false,
    allowIdentityRenewal: Boolean = true,
    clientPoolOverride: List<YouTubeClient>? = null,
): Uri {
    val locale = YouTubeLocale(
        gl = java.util.Locale.getDefault().country.takeIf { it.isNotEmpty() } ?: "US",
        hl = java.util.Locale.getDefault().language.takeIf { it.isNotEmpty() } ?: "en"
    )
    // Browsing may stay signed in, but playback never inherits that cookie/token pair. A stale
    // account session can make every otherwise-public stream fail together.
    val visitorData = Store.getIosVisitorData().ifBlank { Innertube.DEFAULT_VISITOR_DATA }
    val isLoggedIn = false
    val prefs = appContext().preferences
    val clientPool = clientPoolOverride
        ?: if (forDownload) INNERTUBEX_DOWNLOAD_CLIENTS else FALLBACK_CLIENTS
    val rememberedClientKey = if (forDownload) {
        LAST_SUCCESSFUL_YT_CLIENT_NOAUTH_KEY + "_download"
    } else {
        LAST_SUCCESSFUL_YT_CLIENT_NOAUTH_KEY
    }
    fun clientIdentity(client: YouTubeClient): String =
        if (forDownload) "${client.clientName}:${client.clientVersion}" else client.clientName
    val rememberedClientName = prefs.getString(rememberedClientKey, null)
    val prioritizedClients = rememberedClientName
        ?.let { clientName ->
            clientPool.firstOrNull { clientIdentity(it) == clientName }
                // iOS CDN addresses are spc-gated: a tiny validation range can succeed and the
                // following Media3 range can still be refused with 403. Do not keep promoting
                // one across tracks just because it once passed that probe.
                ?.takeUnless { it.useWebPoTokens || it.clientName.startsWith("IOS") }
                ?.let { rememberedClient ->
                    Timber.d(
                        "Prioritizing remembered Innertube client: %s (%s)",
                        rememberedClient.clientName,
                        "anonymous"
                    )
                    listOf(rememberedClient) + clientPool.filterNot { clientIdentity(it) == clientName }
                }
        }
        ?: clientPool
    val eligibleClients = prioritizedClients
        .filterNot { it.loginRequired && !isLoggedIn }
    val protocolEligibleClients = if (forDownload) {
        eligibleClients
    } else {
        eligibleClients.filterNot(::isStreamClientProtocolTemporarilyBlocked)
    }
    val clientsToTry = protocolEligibleClients
        .filterNot {
            if (forDownload) isDownloadClientRejected(videoId, it)
            else isStreamClientTemporarilyBlocked(videoId, it.clientName)
        }
        .ifEmpty {
            if (!forDownload && protocolEligibleClients.isNotEmpty()) {
                clearFailedStreamClients(videoId)
                Timber.d(
                    "Retrying all eligible Innertube clients after per-video block exhaustion for %s",
                    videoId
                )
            }
            if (forDownload) emptyList() else protocolEligibleClients
        }

    var signatureTimestamp: Int? = null
    var signatureTimestampAttempted = false
    suspend fun signatureTimestampFor(client: YouTubeClient): Int? {
        if (!client.useSignatureTimestamp) return null
        if (!signatureTimestampAttempted) {
            signatureTimestampAttempted = true
            signatureTimestamp = withTimeoutOrNull(NEWPIPE_RESOLVE_TIMEOUT_MS) {
                runInterruptible(Dispatchers.IO) { NewPipeUtils.getSignatureTimestamp(videoId) }
            }
                ?.onFailure { Timber.w(it, "Could not get signature timestamp for %s; using default", videoId) }
                ?.getOrNull()
        }
        return signatureTimestamp
    }

    var poToken: app.cubic.android.core.utils.potoken.PoTokenResult? = null
    var poTokenAttempted = false
    fun poTokenFor(client: YouTubeClient): app.cubic.android.core.utils.potoken.PoTokenResult? {
        if (!client.useWebPoTokens) return null
        if (!poTokenAttempted) {
            poTokenAttempted = true
            poToken = runCatching {
                PoTokenGenerator.shared.getWebClientPoToken(videoId, visitorData)
            }.onFailure {
                Timber.w(it, "Innertube PoToken generation failed for %s; continuing with fallback clients", videoId)
            }.getOrNull()
        }
        return poToken
    }

    var firstError: Throwable? = null
    var lastFailureReason: String? = null
    val playbackRequestContext = currentCoroutineContext()

    clientsToTry.forEachIndexed { index, ytClient ->
        if (ytClient.loginRequired && !isLoggedIn) {
            Timber.d("Skipping Innertube client %s for %s because login is required", ytClient.clientName, videoId)
            return@forEachIndexed
        }

        val context = ytClient.toContext(
            locale = locale,
            visitorData = visitorData,
            dataSyncId = null
        )
        val clientPoToken = poTokenFor(ytClient)
        val clientSignatureTimestamp = signatureTimestampFor(ytClient)

        val playerResponse = runCatching {
            Timber.d("Trying Innertube client (%d/%d): %s for %s", index + 1, clientsToTry.size, ytClient.clientName, videoId)
            suspend fun requestPlayerResponse(): PlayerResponse = withTimeout(INNERTUBE_CLIENT_TIMEOUT_MS) {
                YouTubeRequestThrottler.run {
                    Innertube.player(
                        videoId = videoId,
                        poToken = clientPoToken?.playerRequestPoToken,
                        context = context,
                        signatureTimestamp = clientSignatureTimestamp,
                        withLogin = false,
                    )
                }?.getOrThrow() ?: throw IllegalStateException("Null Innertube player response")
            }

            requestPlayerResponse()
        }.onFailure { error ->
            // The direct-client race is commonly cancelled when another resolver wins.
            // Do not report that cancellation as an Innertube client failure or keep
            // walking clients in a cancelled request. A timeout of this individual
            // client's inner request still leaves the caller active and can fall through.
            playbackRequestContext.ensureActive()
            if (firstError == null) firstError = error
            lastFailureReason = "${ytClient.clientName}: ${error::class.simpleName}: ${error.message}"
            val httpCode = error.httpStatusCode()
            if (httpCode != null) {
                Timber.w(
                    "Innertube client %s failed for %s (HTTP %d): %s",
                    ytClient.clientName,
                    videoId,
                    httpCode,
                    error.message,
                )
            } else {
                Timber.w(error, "Innertube client %s failed for %s", ytClient.clientName, videoId)
            }
            // Mark this client as temporarily failed for this video so we don't waste
            // a full retry pass (and a full INNERTUBE_CLIENT_TIMEOUT_MS) hammering a
            // client that just failed to even fetch a player response.
            if (!forDownload) markStreamClientFailedByName(videoId, ytClient.clientName)
            if (!forDownload && httpCode == 400) {
                restStreamClientProtocol(ytClient, "HTTP 400")
            }
        }.getOrNull() ?: return@forEachIndexed

        Timber.d(
            "Innertube client %s for %s returned status=%s audioFormats=%d",
            ytClient.clientName,
            videoId,
            playerResponse.playabilityStatus?.status,
            playerResponse.streamingData?.adaptiveFormats?.count { it.isAudio } ?: 0
        )

        if (playerResponse.playabilityStatus?.status != "OK") {
            lastFailureReason = "${ytClient.clientName}: status=${playerResponse.playabilityStatus?.status} reason=${playerResponse.playabilityStatus?.reason}"
            if (!forDownload) markStreamClientFailedByName(videoId, ytClient.clientName)
            return@forEachIndexed
        }

        if (!playerResponse.hasPlayableAudioFormats()) {
            lastFailureReason = "${ytClient.clientName}: no playable audio formats"
            if (!forDownload) markStreamClientFailedByName(videoId, ytClient.clientName)
            return@forEachIndexed
        }

        val cpn = CharUtils.randomString(16)
        val uri = runCatching {
            withTimeout(INNERTUBE_CLIENT_TIMEOUT_MS) {
                getFormatUrl(
                    videoId = videoId,
                    cpn = cpn,
                    playerResponse = playerResponse,
                    audioQualityFormat = audioQualityFormat,
                    connectionMetered = connectionMetered,
                    streamingDataPoToken = clientPoToken?.streamingDataPoToken,
                    appendPlaybackParameters = false,
                    ytClient = ytClient
                )
            }
        }.onFailure { error ->
            playbackRequestContext.ensureActive()
            if (firstError == null) firstError = error
            lastFailureReason = "${ytClient.clientName}: URL resolution failed: ${error.message}"
            Timber.w(error, "Innertube client %s URL resolution failed for %s", ytClient.clientName, videoId)
            // This is the case that used to bite hardest: a client (e.g. WEB_REMIX)
            // whose signature cipher can't be deciphered on this device would be
            // retried from scratch on every single call. Block it for this video now.
            if (!forDownload) markStreamClientFailedByName(videoId, ytClient.clientName)
            if (!forDownload && ytClient.needsNTransform()) {
                // A player.js shape that neither local nor NewPipe can decipher is process-wide,
                // not specific to this song. Rest that web profile so the next track reaches the
                // direct mobile/VR fallbacks without repeating the same expensive extraction.
                restStreamClientProtocol(ytClient, "cipher/n-transform unavailable")
            }
        }.getOrNull() ?: return@forEachIndexed

        val playableUri = uri.buildUpon()
            .appendQueryParameter("cpn", cpn)
            .apply {
                if (ytClient.useWebPoTokens) {
                    clientPoToken?.streamingDataPoToken
                        ?.takeIf { it.isNotBlank() }
                        ?.let { appendQueryParameter("pot", it) }
                }
            }
            .build()
        if (playableUri.isPlaybackStreamNearExpiry()) {
            lastFailureReason = "${ytClient.clientName}: signed stream URL expired during resolution"
            Timber.w("Ignoring near-expired stream URL from %s for %s", ytClient.clientName, videoId)
            return@forEachIndexed
        }
        val streamValidation = if (forDownload) null else NetworkClientFactory.validateStreamUrlDetailedCancellable(
            streamUrl = playableUri.toString(),
            expectedContentTypePrefix = "audio/",
            userAgent = ytClient.userAgent,
            origin = ytClient.playbackOrigin(),
            referer = ytClient.playbackReferer()
        )
        val isValid = if (forDownload) validateDownloadStream(playableUri)
            else streamValidation == NetworkClientFactory.StreamValidationResult.VALID
        if (!isValid) {
            lastFailureReason = "${ytClient.clientName}: stream URL validation failed"
            Timber.w("Innertube client %s stream URL validation failed for %s", ytClient.clientName, videoId)
            if (!forDownload) {
                // A connect/DNS timeout is not evidence that the cipher or token is bad.
                if (streamValidation != NetworkClientFactory.StreamValidationResult.TRANSPORT_FAILURE) {
                    requestCipherStateRefresh(ytClient.clientName)
                }
                markStreamClientFailedByName(videoId, ytClient.clientName)
                if (streamValidation != NetworkClientFactory.StreamValidationResult.TRANSPORT_FAILURE &&
                    ytClient.needsNTransform()) {
                    restStreamClientProtocol(ytClient, "rejected transformed stream URL")
                }
            }
            return@forEachIndexed
        }

        Timber.d("Innertube client %s stream resolved successfully for %s", ytClient.clientName, videoId)
        if (!ytClient.clientName.startsWith("IOS")) {
            prefs.edit().putString(rememberedClientKey, clientIdentity(ytClient)).apply()
        }
        rememberStreamExpiry(playableUri, playerResponse.streamingData)
        return playableUri
    }

    Timber.e("Innertube playback failed for %s: %s", videoId, lastFailureReason)
    val terminalError = firstError as? Exception ?: UnplayableException()
    if (
        !forDownload &&
        allowIdentityRenewal &&
        renewAnonymousPlaybackIdentity(videoId, terminalError)
    ) {
        return getInnertubePlayerFormatUrl(
            videoId = videoId,
            audioQualityFormat = audioQualityFormat,
            connectionMetered = connectionMetered,
            forDownload = false,
            allowIdentityRenewal = false,
            clientPoolOverride = clientPoolOverride,
        )
    }
    throw terminalError
}

/** A streaming-only result consumed by CubicPlaybackResolver. */
internal data class CubicResolvedPlaybackStream(
    val uri: Uri,
    val clientName: String,
    val requestHeaders: Map<String, String> = emptyMap(),
    val expiresInSeconds: Int = 5 * 60,
)

/**
 * Resolve with direct-url clients before entering a JavaScript cipher pipeline.
 * This is intentionally separate from the download resolver.
 */
@UnstableApi
internal suspend fun resolveCubicFastPlaybackStream(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
): CubicResolvedPlaybackStream = resolveCubicInnertubePlaybackStream(
    videoId = videoId,
    audioQualityFormat = audioQualityFormat,
    connectionMetered = connectionMetered,
    clientPool = CUBIC_FAST_PLAYBACK_CLIENTS,
    allowIdentityRenewal = false,
)

/**
 * Last-chance streaming recovery: the full client pool (including web/TV clients that need the
 * local or NewPipe cipher) plus one anonymous visitor renewal. Used only after every faster
 * route failed, so a song that *can* be played is not reported as unplayable.
 */
@UnstableApi
internal suspend fun resolveCubicRecoveryPlaybackStream(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
): CubicResolvedPlaybackStream {
    // Keep the rejected source out of the first recovery pass. The resolver will clear
    // per-video exclusions only if every eligible client has already been exhausted.
    return resolveCubicInnertubePlaybackStream(
        videoId = videoId,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered,
        clientPool = FALLBACK_CLIENTS,
        allowIdentityRenewal = true,
    )
}

@UnstableApi
private suspend fun resolveCubicInnertubePlaybackStream(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    clientPool: List<YouTubeClient>,
    allowIdentityRenewal: Boolean,
): CubicResolvedPlaybackStream {
    val uri = getInnertubePlayerFormatUrl(
        videoId = videoId,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered,
        forDownload = false,
        allowIdentityRenewal = allowIdentityRenewal,
        clientPoolOverride = clientPool,
    )
    if (uri.isPlaybackStreamNearExpiry()) {
        throw java.io.IOException("Signed stream URL expired during resolution for $videoId")
    }
    val clientName = uri.getQueryParameter("c").orEmpty().ifBlank { "CUBIC_DIRECT" }
    val clientVersion = uri.getQueryParameter("cver")
    val client = clientPool.firstOrNull {
        it.clientName == clientName && (clientVersion == null || it.clientVersion == clientVersion)
    }
    val headers = buildMap {
        client?.userAgent?.takeIf(String::isNotBlank)?.let { put("User-Agent", it) }
        client?.playbackOrigin()?.let { put("Origin", it) }
        client?.playbackReferer()?.let { put("Referer", it) }
    }
    val nowSeconds = System.currentTimeMillis() / 1_000L
    val expiresInSeconds = uri.getQueryParameter("expire")
        ?.toLongOrNull()
        ?.minus(nowSeconds)
        ?.coerceIn(0L, 6L * 60L * 60L)
        ?.toInt()
        ?: 5 * 60
    return CubicResolvedPlaybackStream(uri, clientName, headers, expiresInSeconds)
}

/** Last-resort public-provider recovery for streaming; never used by downloads. */
internal suspend fun resolveCubicAlternatePlaybackStream(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
): CubicResolvedPlaybackStream {
    val uri = resolveAlternateProviderFormatUrl(
        videoId = videoId,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered,
        isFallback = true,
    )
    if (uri.isPlaybackStreamNearExpiry()) {
        throw java.io.IOException("Alternate stream URL expired during resolution for $videoId")
    }
    val source = PlaybackSourceMonitor.status.value.source.label
    return CubicResolvedPlaybackStream(
        uri = uri,
        clientName = source.ifBlank { "CUBIC_FALLBACK" },
    )
}

@UnstableApi
suspend fun getInnertubeVideoStream(
    videoId: String,
    audioQualityFormat: AudioQualityFormat = AudioQualityFormat.Auto,
    connectionMetered: Boolean = false,
    includeAudio: Boolean = false,
): ResolvedVideoStream {
    val locale = YouTubeLocale(
        gl = java.util.Locale.getDefault().country.takeIf { it.isNotEmpty() } ?: "US",
        hl = java.util.Locale.getDefault().language.takeIf { it.isNotEmpty() } ?: "en"
    )
    val visitorData = Store.getIosVisitorData().ifBlank { Innertube.DEFAULT_VISITOR_DATA }
    val isLoggedIn = false
    val effectiveAudioQuality = MobileDataPolicy.effectiveAudioQuality(
        context = appContext(),
        configured = audioQualityFormat,
        connectionMetered = connectionMetered,
    )
    val sessionFingerprint = "anonymous"
    val cacheKey = "${videoId.trim()}:${locale.gl}:${locale.hl}:$includeAudio:${effectiveAudioQuality.name}:$connectionMetered:$sessionFingerprint"
    val now = System.currentTimeMillis()
    innertubeVideoStreamCache[cacheKey]?.let { cached ->
        if (now - cached.createdAtMs < VIDEO_STREAM_CACHE_TTL_MS) {
            Timber.d("Using cached video stream for %s", videoId)
            return cached.stream
        }
        innertubeVideoStreamCache.remove(cacheKey, cached)
    }

    val prefs = appContext().preferences
    val rememberedClientKey = LAST_SUCCESSFUL_YT_VIDEO_CLIENT_NOAUTH_KEY
    val rememberedClientName = prefs.getString(rememberedClientKey, null)
    val prioritizedVideoClients = rememberedClientName
        ?.let { name ->
            VIDEO_RESOLVER_CLIENTS.firstOrNull { "${it.clientName}:${it.clientVersion}" == name }
                ?.let { remembered ->
                    listOf(remembered) + VIDEO_RESOLVER_CLIENTS.filterNot {
                        "${it.clientName}:${it.clientVersion}" == name
                    }
                }
        }
        ?: VIDEO_RESOLVER_CLIENTS
    val eligibleVideoClients = prioritizedVideoClients.filterNot { it.loginRequired && !isLoggedIn }
    val clientsToTry = eligibleVideoClients
        .filterNot { isVideoResolverClientTemporarilyBlocked(videoId, it) }
        .ifEmpty {
            clearVideoResolverClientFailures(videoId)
            eligibleVideoClients
        }

    var signatureTimestamp: Int? = null
    var signatureTimestampAttempted = false
    suspend fun signatureTimestampFor(client: YouTubeClient): Int? {
        if (!client.useSignatureTimestamp) return null
        if (!signatureTimestampAttempted) {
            signatureTimestampAttempted = true
            signatureTimestamp = NewPipeUtils.getSignatureTimestamp(videoId).getOrNull()
        }
        return signatureTimestamp
    }

    var poToken: app.cubic.android.core.utils.potoken.PoTokenResult? = null
    var poTokenAttempted = false
    fun poTokenFor(client: YouTubeClient): app.cubic.android.core.utils.potoken.PoTokenResult? {
        if (!client.useWebPoTokens) return null
        if (!poTokenAttempted) {
            poTokenAttempted = true
            poToken = runCatching {
                PoTokenGenerator.shared.getWebClientPoToken(videoId, visitorData)
            }.onFailure {
                Timber.w(it, "Video PoToken generation failed for %s", videoId)
            }.getOrNull()
        }
        return poToken
    }

    var firstError: Throwable? = null
    var lastFailureReason = "no client attempted"

    clientsToTry.forEachIndexed { index, ytClient ->
        if (ytClient.loginRequired && !isLoggedIn) return@forEachIndexed

        val clientPoToken = poTokenFor(ytClient)
        val context = ytClient.toContext(
            locale = locale,
            visitorData = visitorData,
            dataSyncId = null
        )
        val playerResponse = runCatching {
            Timber.d(
                "Trying video Innertube client (%d/%d): %s for %s",
                index + 1,
                clientsToTry.size,
                ytClient.clientName,
                videoId
            )
            withTimeout(VIDEO_INNERTUBE_CLIENT_TIMEOUT_MS) {
                YouTubeRequestThrottler.run {
                    Innertube.player(
                        videoId = videoId,
                        poToken = clientPoToken?.playerRequestPoToken,
                        context = context,
                        signatureTimestamp = signatureTimestampFor(ytClient),
                        withLogin = false,
                    )
                }?.getOrThrow() ?: throw IllegalStateException("Null Innertube video response")
            }
        }.onFailure { error ->
            if (firstError == null) firstError = error
            lastFailureReason = "${ytClient.clientName}: ${error.message}"
            Timber.w(error, "Video Innertube client %s failed for %s", ytClient.clientName, videoId)
            markVideoResolverClientFailed(videoId, ytClient)
        }.getOrNull() ?: return@forEachIndexed

        if (
            playerResponse.playabilityStatus?.status != "OK" ||
            !playerResponse.hasPlayableVideoFormats() ||
            (includeAudio && !playerResponse.hasPlayableAudioFormats())
        ) {
            lastFailureReason =
                "${ytClient.clientName}: status=${playerResponse.playabilityStatus?.status}, missing required formats"
            markVideoResolverClientFailed(videoId, ytClient)
            return@forEachIndexed
        }

        val videoFormat = extractVideoFormat(playerResponse.streamingData) ?: return@forEachIndexed
        val audioFormat = if (includeAudio) {
            extractFormat(
                streamingData = playerResponse.streamingData,
                audioQualityFormat = audioQualityFormat,
                connectionMetered = connectionMetered,
            ) ?: return@forEachIndexed
        } else {
            null
        }
        val rawUrls = runCatching {
            withTimeout(VIDEO_INNERTUBE_CLIENT_TIMEOUT_MS) {
                val videoUrl = resolveFormatStreamUrl(videoId, videoFormat, ytClient)
                    ?: throw PlayableFormatNotFoundException()
                val audioUrl = audioFormat?.let { format ->
                    resolveFormatStreamUrl(videoId, format, ytClient)
                        ?: throw PlayableFormatNotFoundException()
                }
                videoUrl to audioUrl
            }
        }.onFailure {
            if (firstError == null) firstError = it
            lastFailureReason = "${ytClient.clientName}: paired video/audio URL resolution failed"
            markVideoResolverClientFailed(videoId, ytClient)
        }.getOrNull() ?: return@forEachIndexed

        val cpn = CharUtils.randomString(16)
        fun playbackUri(rawUrl: String): Uri = rawUrl.toUri().buildUpon()
            .appendQueryParameter("cpn", cpn)
            .apply {
                if (ytClient.useWebPoTokens) {
                    clientPoToken?.streamingDataPoToken
                        ?.takeIf(String::isNotBlank)
                        ?.let { appendQueryParameter("pot", it) }
                }
            }
            .build()
        val playableVideoUri = playbackUri(rawUrls.first)
        val playableAudioUri = rawUrls.second?.let(::playbackUri)

        val clientIdentity = "${ytClient.clientName}:${ytClient.clientVersion}"
        val clientTrusted = (trustedVideoResolverClientsUntil[clientIdentity] ?: 0L) > now
        val (videoIsValid, audioIsValid) = if (clientTrusted) {
            true to (playableAudioUri != null || !includeAudio)
        } else {
            // Probe the adaptive video and audio together. Sequential probes made every fresh
            // Cubic Bits card pay the network round-trip twice before Media3 could even prepare.
            coroutineScope {
                val videoProbe = async(Dispatchers.IO) {
                    NetworkClientFactory.validateStreamUrlCancellable(
                        streamUrl = playableVideoUri.toString(),
                        expectedContentTypePrefix = "video/",
                        userAgent = ytClient.userAgent,
                        origin = ytClient.playbackOrigin(),
                        referer = ytClient.playbackReferer()
                    )
                }
                val audioProbe = playableAudioUri?.let { uri ->
                    async(Dispatchers.IO) {
                        NetworkClientFactory.validateStreamUrlCancellable(
                            streamUrl = uri.toString(),
                            expectedContentTypePrefix = "audio/",
                            userAgent = ytClient.userAgent,
                            origin = ytClient.playbackOrigin(),
                            referer = ytClient.playbackReferer()
                        )
                    }
                }
                videoProbe.await() to (audioProbe?.await() ?: !includeAudio)
            }
        }
        if (!videoIsValid || !audioIsValid) {
            lastFailureReason = "${ytClient.clientName}: paired video/audio URL validation failed"
            trustedVideoResolverClientsUntil.remove(clientIdentity)
            markVideoResolverClientFailed(videoId, ytClient)
            return@forEachIndexed
        }

        trustedVideoResolverClientsUntil[clientIdentity] =
            System.currentTimeMillis() + VIDEO_RESOLVER_CLIENT_TRUST_MS
        prefs.edit().putString(rememberedClientKey, clientIdentity).apply()
        audioFormat?.let { format ->
            CoroutineScope(Threads.DATASPEC_DISPATCHER).launch { upsertSongFormat(videoId, format) }
        }
        Timber.d(
            "Resolved video stream for %s using %s: itag=%s mime=%s size=%sx%s",
            videoId,
            ytClient.clientName,
            videoFormat.itagValue,
            videoFormat.mimeType,
            videoFormat.widthValue,
            videoFormat.heightValue
        )
        val resolved = ResolvedVideoStream(
            url = playableVideoUri.toString(),
            mimeType = videoFormat.mimeType.substringBefore(";"),
            width = videoFormat.widthValue,
            height = videoFormat.heightValue,
            audioUrl = playableAudioUri?.toString(),
            audioMimeType = audioFormat?.mimeType?.substringBefore(";"),
        )
        synchronized(innertubeVideoStreamCache) {
            if (innertubeVideoStreamCache.size >= VIDEO_STREAM_CACHE_MAX_ENTRIES) {
                innertubeVideoStreamCache.entries.minByOrNull { it.value.createdAtMs }?.let { oldest ->
                    innertubeVideoStreamCache.remove(oldest.key, oldest.value)
                }
            }
            innertubeVideoStreamCache[cacheKey] = CachedVideoStream(System.currentTimeMillis(), resolved)
        }
        return resolved
    }

    Timber.e("Innertube video resolution failed for %s: %s", videoId, lastFailureReason)
    throw (firstError as? Exception ?: PlayableFormatNotFoundException())
}

/** Discard a rejected preview URL so the next resolution can try another Innertube client. */
fun invalidateInnertubeVideoStream(videoId: String, rejectedUrl: String?) {
    val normalizedId = videoId.trim()
    val cachePrefix = "$normalizedId:"
    innertubeVideoStreamCache.keys.removeIf { it.startsWith(cachePrefix) }

    val rejectedUri = rejectedUrl?.toHttpUrlOrNull() ?: return
    val clientName = rejectedUri.queryParameter("c") ?: return
    val clientVersion = rejectedUri.queryParameter("cver") ?: return
    trustedVideoResolverClientsUntil.remove("$clientName:$clientVersion")
    VIDEO_RESOLVER_CLIENTS.firstOrNull { client ->
        client.clientName == clientName && client.clientVersion == clientVersion
    }?.let { client ->
        markVideoResolverClientFailed(normalizedId, client)
        Timber.w("Rejected Cubic Bits video stream for %s from %s; trying another client", normalizedId, clientName)
    }
}

private suspend fun resolvePrimaryFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    isFallback: Boolean = false
): Uri =
    getInnertubePlayerFormatUrl(videoId, audioQualityFormat, connectionMetered)
        .also { PlaybackSourceMonitor.report(PlaybackSourceKind.YouTubeInnertube, videoId, isFallback) }

private fun <T> pickPreferredFormat(
    high: T?,
    medium: T?,
    low: T?,
    auto: T?,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): T? = when (
    MobileDataPolicy.effectiveAudioQuality(
        context = appContext(),
        configured = audioQualityFormat,
        connectionMetered = connectionMetered,
    )
) {
    AudioQualityFormat.High -> high
    AudioQualityFormat.Medium -> medium
    AudioQualityFormat.Low -> low
    AudioQualityFormat.Auto -> auto
}

private suspend fun getInvidiousFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): Uri {
    val response = Invidious.api.videos(videoId)?.getOrThrow()
        ?: throw IllegalStateException("Invidious response unavailable")
    val format = pickPreferredFormat(
        high = response.highestQualityFormat,
        medium = response.mediumQualityFormat,
        low = response.lowestQualityFormat,
        auto = response.autoMaxQualityFormat,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered
    ) ?: throw IllegalStateException("No playable Invidious format found")

    return format.url?.toUri() ?: throw IllegalStateException("Invidious format URL unavailable")
}

private suspend fun getPipedFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean
): Uri {
    val pipedSession = getPipedSession()
    if (pipedSession.token.isBlank() || pipedSession.apiBaseUrl.toString().isBlank()) {
        throw IllegalStateException("Piped session unavailable")
    }

    val streams = Piped.media.audioStreams(pipedSession.toApiSession(), videoId)?.getOrThrow()
        ?: throw IllegalStateException("Piped audio streams unavailable")
    val sortedStreams = streams
        .filter { !it.videoOnly && it.url.isNotBlank() }
        .sortedBy { it.bitrate }

    val format = pickPreferredFormat(
        high = sortedStreams.lastOrNull(),
        medium = sortedStreams.getOrNull(sortedStreams.lastIndex / 2),
        low = sortedStreams.firstOrNull(),
        auto = sortedStreams.lastOrNull(),
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered
    ) ?: throw IllegalStateException("No playable Piped format found")

    return format.url.toUri()
}

private suspend fun resolveAlternateProviderFormatUrl(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    isFallback: Boolean = true
): Uri =
    runCatching {
        getInvidiousFormatUrl(videoId, audioQualityFormat, connectionMetered)
            .also { PlaybackSourceMonitor.report(PlaybackSourceKind.Invidious, videoId, isFallback) }
    }.recoverCatching {
        getPipedFormatUrl(videoId, audioQualityFormat, connectionMetered)
            .also { PlaybackSourceMonitor.report(PlaybackSourceKind.Piped, videoId, isFallback) }
    }.getOrThrow()

internal suspend fun findReplacementVideoId(
    videoId: String,
    titleHint: String? = null,
    artistHint: String? = null,
    durationHint: String? = null,
    excludedVideoIds: Set<String> = emptySet(),
    searchVideos: Boolean = false,
): String? {
    val excludedIds = excludedVideoIds + videoId
    val song = Database.songTable.findById(videoId).first()
    val title = cleanPrefix(song?.title ?: titleHint.orEmpty()).trim()
    if (title.isBlank()) return null

    val artists = (song?.artistsText ?: artistHint)
        ?.split(Regex("\\s*(?:,|;|\\||\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*", RegexOption.IGNORE_CASE))
        ?.map { cleanPrefix(it).trim() }
        ?.filter { it.isNotBlank() }
        .orEmpty()
    val expectedDurationSeconds = parseReplacementDurationSeconds(
        song?.durationText ?: durationHint
    )

    val queries = buildList {
        artists.firstOrNull()?.let { add("$title $it") }
        if (artists.size > 1) {
            add((listOf(title) + artists.take(2)).joinToString(" "))
        }
        add(title)
    }.distinct()

    fun normalizeMatchText(value: String): String =
        cleanPrefix(value)
            .lowercase(Locale.ROOT)
            .let { Normalizer.normalize(it, Normalizer.Form.NFKD) }
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\b(official|music video|official video|official audio|video|audio|lyrics|lyric video|visualizer|topic|vevo|hd|4k)\\b"), " ")
            .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    val versionMarkers = listOf(
        "acoustic",
        "cover",
        "demo",
        "edit",
        "extended",
        "instrumental",
        "karaoke",
        "live",
        "nightcore",
        "remaster",
        "remastered",
        "remix",
        "reverb",
        "slowed",
        "sped up",
    )

    fun hasVersionMarker(value: String, marker: String): Boolean =
        Regex("(?:^|\\s)${Regex.escape(marker)}(?:$|\\s)").containsMatchIn(value)

    fun tokenCoverage(expected: String, candidate: String): Float {
        val expectedTokens = expected.split(' ').filter { it.length > 1 }.toSet()
        if (expectedTokens.isEmpty()) return 0f
        val candidateTokens = candidate.split(' ').filter { it.length > 1 }.toSet()
        return expectedTokens.intersect(candidateTokens).size.toFloat() / expectedTokens.size
    }

    fun scoreCandidate(
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationText: String?,
    ): Int? {
        val expectedTitle = normalizeMatchText(title)
        val expectedArtists = artists.map(::normalizeMatchText).filter { it.isNotBlank() }
        val normalizedCandidateTitle = normalizeMatchText(candidateTitle)
        val normalizedCandidateArtist = normalizeMatchText(candidateArtist)

        if (normalizedCandidateTitle.isBlank()) return null
        if (
            Regex("\\b(mix|playlist|full album|compilation)\\b")
                .containsMatchIn(normalizedCandidateTitle)
        ) return null

        val versionMismatch = versionMarkers.any { marker ->
            hasVersionMarker(expectedTitle, marker) !=
                hasVersionMarker(normalizedCandidateTitle, marker)
        }
        if (versionMismatch) return null

        val titleExact = normalizedCandidateTitle == expectedTitle
        val titleContained =
            normalizedCandidateTitle.contains(expectedTitle) ||
                expectedTitle.contains(normalizedCandidateTitle)
        val expectedCoverage = tokenCoverage(expectedTitle, normalizedCandidateTitle)
        val candidateCoverage = tokenCoverage(normalizedCandidateTitle, expectedTitle)
        if (!titleExact && !titleContained && (expectedCoverage < 0.85f || candidateCoverage < 0.75f)) {
            return null
        }

        val artistMatches = expectedArtists.isEmpty() || expectedArtists.any { expectedArtist ->
            expectedArtist == normalizedCandidateArtist ||
                (
                    expectedArtist.length >= 4 &&
                        normalizedCandidateArtist.length >= 4 &&
                        (
                            normalizedCandidateArtist.contains(expectedArtist) ||
                                expectedArtist.contains(normalizedCandidateArtist)
                            )
                    ) ||
                (
                    tokenCoverage(expectedArtist, normalizedCandidateArtist) >= 0.8f &&
                        tokenCoverage(normalizedCandidateArtist, expectedArtist) >= 0.65f
                    )
        }
        if (!artistMatches || (expectedArtists.isNotEmpty() && normalizedCandidateArtist.isBlank())) {
            return null
        }
        if (expectedArtists.isEmpty() && expectedDurationSeconds == null) return null

        val candidateDurationSeconds = parseReplacementDurationSeconds(candidateDurationText)
        if (expectedDurationSeconds != null) {
            if (candidateDurationSeconds == null) return null
            val durationToleranceSeconds = maxOf(8, (expectedDurationSeconds * 0.04f).toInt())
            if (kotlin.math.abs(candidateDurationSeconds - expectedDurationSeconds) > durationToleranceSeconds) {
                return null
            }
        }

        return (if (titleExact) 120 else if (titleContained) 95 else 80) +
            (if (expectedArtists.isEmpty()) 0 else 70) +
            (if (expectedDurationSeconds == null) 0 else 30)
    }

    suspend fun searchReplacement(filter: SearchFilter): String? {
        var bestCandidate: Pair<String, Int>? = null

        for (query in queries) {
            val itemsPage = Innertube.searchPage(
                body = SearchBody(query = query, params = filter.value),
                fromMusicShelfRendererContent = { content ->
                    when (filter) {
                        SearchFilter.Song -> Innertube.SongItem.from(content)
                        SearchFilter.Video -> Innertube.VideoItem.from(content)
                        else -> null
                    }
                }
            )?.getOrNull()

            itemsPage?.items?.forEach { item ->
                if (!item.key.isYouTubeVideoId() || item.key in excludedIds) return@forEach

                val candidateTitle = when (item) {
                    is Innertube.SongItem -> item.info?.name.orEmpty()
                    is Innertube.VideoItem -> item.info?.name.orEmpty()
                    else -> ""
                }
                val candidateArtist = when (item) {
                    is Innertube.SongItem -> item.authors?.joinToString(", ") { it.name.orEmpty() }.orEmpty()
                    is Innertube.VideoItem -> item.authors?.joinToString(", ") { it.name.orEmpty() }.orEmpty()
                    else -> ""
                }
                val candidateDuration = when (item) {
                    is Innertube.SongItem -> item.durationText
                    is Innertube.VideoItem -> item.durationText
                    else -> null
                }
                val score = scoreCandidate(candidateTitle, candidateArtist, candidateDuration)
                    ?: return@forEach
                if (score > (bestCandidate?.second ?: Int.MIN_VALUE)) {
                    bestCandidate = item.key to score
                }
            }
            // Do not lose an exact result to a timeout in a redundant second search.
            val exactScore = 120 + (if (artists.isEmpty()) 0 else 70) +
                (if (expectedDurationSeconds == null) 0 else 30)
            if ((bestCandidate?.second ?: 0) >= exactScore) return bestCandidate?.first
        }

        return bestCandidate?.first
    }

    return searchReplacement(SearchFilter.Song)
        ?: if (searchVideos) searchReplacement(SearchFilter.Video) else null
}

/**
 * Download recovery is deliberately stricter than playback recovery. A downloaded file is
 * persistent, so an alternative source is only acceptable when the original row has enough
 * identity data to reject similarly named songs, covers, live versions, and duration changes.
 */
internal suspend fun findDownloadReplacementVideoId(
    videoId: String,
    excludedVideoIds: Set<String> = emptySet(),
): String? {
    val song = Database.songTable.findById(videoId).first() ?: return null
    val title = cleanPrefix(song.title).trim()
    val artist = song.artistsText?.trim().orEmpty()
    val duration = song.durationText?.trim().orEmpty()

    if (
        title.isBlank() ||
        artist.isBlank() ||
        parseReplacementDurationSeconds(duration) == null
    ) {
        Timber.w(
            "Download source recovery skipped for %s because exact identity metadata is incomplete",
            videoId,
        )
        return null
    }

    return findReplacementVideoId(
        videoId = videoId,
        titleHint = title,
        artistHint = artist,
        durationHint = duration,
        excludedVideoIds = excludedVideoIds,
    )
}

private fun parseReplacementDurationSeconds(value: String?): Int? {
    val rawParts = value?.trim()?.split(':') ?: return null
    val parts = rawParts.map { part -> part.toIntOrNull() ?: return null }
    if (parts.isEmpty() || parts.size > 3) return null

    return parts.fold(0) { total, part -> total * 60 + part }
        .takeIf { it > 0 }
}
//</editor-fold>

private fun failedStreamClientKey(videoId: String, clientName: String): String =
    "$videoId:${clientName.trim().uppercase()}"

private fun streamClientProtocolKey(client: YouTubeClient): String =
    "${client.clientName.trim().uppercase()}:${client.clientVersion.trim()}"

private fun isStreamClientProtocolTemporarilyBlocked(client: YouTubeClient): Boolean {
    val key = streamClientProtocolKey(client)
    val blockedUntil = failedStreamClientProtocolsUntil[key] ?: return false
    if (blockedUntil <= System.currentTimeMillis()) {
        failedStreamClientProtocolsUntil.remove(key, blockedUntil)
        return false
    }
    Timber.d(
        "Skipping temporarily incompatible Innertube client %s %s",
        client.clientName,
        client.clientVersion,
    )
    return true
}

private fun restStreamClientProtocol(client: YouTubeClient, reason: String) {
    failedStreamClientProtocolsUntil[streamClientProtocolKey(client)] =
        System.currentTimeMillis() + STREAM_CLIENT_PROTOCOL_BACKOFF_MS
    Timber.w(
        "Temporarily resting Innertube client protocol %s %s after %s",
        client.clientName,
        client.clientVersion,
        reason,
    )
}

private fun isStreamClientTemporarilyBlocked(videoId: String, clientName: String): Boolean {
    val key = failedStreamClientKey(videoId, clientName)
    val blockedUntil = failedStreamClientsUntil[key] ?: return false
    if (blockedUntil <= System.currentTimeMillis()) {
        failedStreamClientsUntil.remove(key)
        return false
    }
    Timber.d("Skipping temporarily blocked Innertube client %s for %s", clientName, videoId)
    return true
}

private fun clearFailedStreamClients(videoId: String) {
    val prefix = "$videoId:"
    failedStreamClientsUntil.keys.removeIf { it.startsWith(prefix) }
    streamClientPlaybackRejections.keys.removeIf { it.startsWith(prefix) }
}

/**
 * Blocks a client immediately when it cannot resolve a playable URL. Actual CDN rejection is
 * handled separately so a single expired or stale URL gets one fresh resolution before its
 * otherwise-working client is excluded.
 */
private fun markStreamClientFailedByName(videoId: String, clientName: String) {
    if (clientName.isBlank()) return
    failedStreamClientsUntil[failedStreamClientKey(videoId, clientName)] =
        System.currentTimeMillis() + STREAM_CLIENT_FAILURE_BACKOFF_MS
}

private fun videoResolverClientKey(videoId: String, client: YouTubeClient): String =
    "$videoId:${client.clientName}:${client.clientVersion}"

private fun isVideoResolverClientTemporarilyBlocked(videoId: String, client: YouTubeClient): Boolean {
    val key = videoResolverClientKey(videoId, client)
    val blockedUntil = failedVideoResolverClientsUntil[key] ?: return false
    if (blockedUntil <= System.currentTimeMillis()) {
        failedVideoResolverClientsUntil.remove(key, blockedUntil)
        return false
    }
    return true
}

private fun markVideoResolverClientFailed(videoId: String, client: YouTubeClient) {
    failedVideoResolverClientsUntil[videoResolverClientKey(videoId, client)] =
        System.currentTimeMillis() + STREAM_CLIENT_FAILURE_BACKOFF_MS
}

private fun clearVideoResolverClientFailures(videoId: String) {
    val prefix = "$videoId:"
    failedVideoResolverClientsUntil.keys.removeIf { it.startsWith(prefix) }
}

private fun registerStreamClientPlaybackRejection(videoId: String, clientName: String) {
    if (clientName.isBlank()) return

    val key = failedStreamClientKey(videoId, clientName)
    val now = System.currentTimeMillis()
    if (clientName.trim().uppercase().startsWith("IOS")) {
        streamClientPlaybackRejections.remove(key)
        markStreamClientFailedByName(videoId, clientName)
        Timber.w(
            "Temporarily blocked spc-gated Innertube client %s immediately for %s",
            clientName,
            videoId,
        )
        return
    }
    val firstRejectionAt = streamClientPlaybackRejections[key]

    if (
        firstRejectionAt == null ||
        now - firstRejectionAt > STREAM_CLIENT_REJECTION_WINDOW_MS
    ) {
        streamClientPlaybackRejections[key] = now
        requestCipherStateRefresh(clientName)
        Timber.w(
            "Refreshing rejected Innertube client %s once before temporary exclusion for %s",
            clientName,
            videoId
        )
        return
    }

    streamClientPlaybackRejections.remove(key)
    markStreamClientFailedByName(videoId, clientName)
    Timber.w(
        "Temporarily blocked Innertube client %s for %s after repeated playback rejection",
        clientName,
        videoId
    )
}

private fun Uri.streamClientName(): String? =
    getQueryParameter("c")?.trim()?.takeIf { it.isNotBlank() }

/** Read-only snapshot for another output; never changes local playback recovery state. */
internal fun cachedPlaybackStreamForOutput(videoId: String): Uri? =
    CubicPlaybackResolver.cachedStreamUri(videoId)
        ?: synchronized(formatCacheLock) {
            if (videoId in forceFormatResolveIds) return@synchronized null
            formatCache.entries.firstOrNull { (key, uri) ->
                key.startsWith("$videoId:") && !uri.isExpiredSoon()
            }?.value
        }

fun invalidateFormatCache(
    videoId: String? = null,
    markClientFailed: Boolean = false,
    rejectedUri: Uri? = null,
) {
    if (videoId.isNullOrBlank()) {
        CubicPlaybackResolver.clear()
    } else {
        CubicPlaybackResolver.invalidate(
            videoId,
            rejectCurrentClient = markClientFailed,
            rejectedClientName = rejectedUri?.streamClientName(),
        )
    }
    synchronized(formatCacheLock) {
        if (videoId.isNullOrBlank()) {
            val count = formatCache.size
            formatCache.clear()
            formatExpiryByUrl.clear()
            forceFormatResolveIds.clear()
            failedStreamClientsUntil.clear()
            streamClientPlaybackRejections.clear()
            Timber.w("Cleared all cached stream URLs (%d entries)", count)
        } else {
            val prefix = "$videoId:"
            val removedUris = formatCache.keys
                .filter { it.startsWith(prefix) }
                .mapNotNull { formatCache.remove(it) }
            removedUris.forEach { formatExpiryByUrl.remove(it.toString()) }
            if (markClientFailed) {
                // Clearing every quality's cache entry must not quarantine unrelated clients.
                val rejectedClient = rejectedUri?.streamClientName()
                    ?: removedUris.firstNotNullOfOrNull { it.streamClientName() }
                rejectedClient?.let { clientName ->
                    registerStreamClientPlaybackRejection(videoId, clientName)
                }
            }
            forceFormatResolveIds.add(videoId)
            if (removedUris.isNotEmpty()) {
                Timber.w("Cleared %d cached stream URL(s) for %s", removedUris.size, videoId)
            }
        }
    }
}

private fun consumeForceFormatResolve(videoId: String): Boolean =
    synchronized(formatCacheLock) {
        forceFormatResolveIds.remove(videoId)
    }

private fun Throwable.httpStatusCode(): Int? = when (this) {
    is ClientRequestException -> response.status.value
    is ServerResponseException -> response.status.value
    else -> cause?.httpStatusCode()
}

private fun PlayerResponse.StreamingData?.expiresInSecondsValue(): Long? =
    this?.expiresInSeconds
        ?.toString()
        ?.trim('"')
        ?.toDoubleOrNull()
        ?.toLong()
        ?.takeIf { it > 0L }

private fun rememberStreamExpiry(uri: Uri, streamingData: PlayerResponse.StreamingData?) {
    val now = System.currentTimeMillis()
    val responseExpiry = streamingData.expiresInSecondsValue()
        ?.let { seconds -> now + seconds.coerceAtMost(24 * 60 * 60L) * 1000L }
    val urlExpiry = uri.getQueryParameter("expire")
        ?.toLongOrNull()
        ?.times(1000L)
        ?.takeIf { it > now }
    val expiresAt = listOfNotNull(responseExpiry, urlExpiry).minOrNull()
        ?: now + STREAM_CACHE_FALLBACK_TTL_MS
    formatExpiryByUrl[uri.toString()] = expiresAt
}

private suspend fun renewAnonymousPlaybackIdentity(videoId: String, cause: Throwable): Boolean {
    val now = System.currentTimeMillis()
    val shouldRenew = synchronized(sessionRecoveryLock) {
        if (now - lastAnonymousIdentityRenewalMs < ANONYMOUS_IDENTITY_RENEWAL_COOLDOWN_MS) {
            false
        } else {
            lastAnonymousIdentityRenewalMs = now
            true
        }
    }
    if (!shouldRenew) return false

    Timber.w(cause, "Blazify playback recovery: renewing anonymous visitor for %s", videoId)
    Store.invalidateAnonymousPlaybackIdentity()
    val freshVisitor = withTimeoutOrNull(8_000L) { Store.getIosVisitorData() }
        ?.takeIf { it.isNotBlank() }
        ?: return false
    clearFailedStreamClients(videoId)
    invalidateFormatCache(videoId)
    consumeForceFormatResolve(videoId)
    appContext().preferences.edit()
        .remove(LAST_SUCCESSFUL_YT_CLIENT_NOAUTH_KEY)
        .apply()
    Timber.i("Blazify playback recovery: anonymous visitor renewed for %s (%d chars)", videoId, freshVisitor.length)
    return true
}

private fun Uri.isExpiredSoon(): Boolean {
    val now = System.currentTimeMillis()
    val urlExpiry = getQueryParameter("expire")?.toLongOrNull()?.times(1000L)
    val trackedExpiry = formatExpiryByUrl[toString()]
    val expiresAt = listOfNotNull(urlExpiry, trackedExpiry).minOrNull() ?: return false
    val expired = now >= expiresAt - FORMAT_CACHE_EXPIRY_SAFETY_MS
    if (expired) formatExpiryByUrl.remove(toString())
    return expired
}

@UnstableApi
fun DataSpec.process(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
    chunkedPlayback: Boolean = true,
    useCachedFormatUrl: Boolean = true
): DataSpec {
    if (!isNetworkConnected(appContext())) {
        throw NoInternetException()
    }

    if (!useCachedFormatUrl) {
        CubicPlaybackResolver.invalidate(videoId, rejectCurrentClient = false)
    }
    consumeForceFormatResolve(videoId)

    return CubicPlaybackResolver.process(
        dataSpec = this,
        videoId = videoId,
        audioQualityFormat = audioQualityFormat,
        connectionMetered = connectionMetered,
        allowBoundedRange = chunkedPlayback,
    )
}

//<editor-fold defaultstate="collapsed" desc="Data source factories">
@UnstableApi
internal fun createCubicPlaybackResolvingDataSourceFactory(
    context: AndroidContext,
    audioQualityFormat: AudioQualityFormat,
    maintainSongMetadata: Boolean,
): DataSource.Factory {
    val playbackHttpClient = NetworkClientFactory.getClientWithTimeout(15, 30)
        .newBuilder()
        .cache(null)
        .build()
    val upstreamFactory = DefaultDataSource.Factory(
        context,
        OkHttpDataSource.Factory(playbackHttpClient)
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity",
                )
            ),
    )

    return ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
        if (dataSpec.key?.startsWith(RADIO_MEDIA_ID_PREFIX) == true) {
            // Live radio belongs to Cubic's MediaSession, but is not a YouTube ID and must not
            // be cached as a finite music file or sent through the YouTube resolver.
            return@Factory dataSpec.buildUpon()
                .setLength(C.LENGTH_UNSET.toLong())
                .setFlags(dataSpec.flags or DataSpec.FLAG_DONT_CACHE_IF_LENGTH_UNKNOWN)
                .build()
        }
        val videoId = dataSpec.key
            ?: dataSpec.uri.getQueryParameter("v")
            ?: dataSpec.uri.toString().substringAfter("watch?v=")
        val isLocal = dataSpec.uri.scheme == ContentResolver.SCHEME_CONTENT ||
            dataSpec.uri.scheme == ContentResolver.SCHEME_FILE

        if (isLocal) {
            PlaybackSourceMonitor.report(PlaybackSourceKind.Local, videoId)
            return@Factory dataSpec
        }

        if (maintainSongMetadata) {
            CoroutineScope(Threads.DATASPEC_DISPATCHER).launch { upsertSongInfo(videoId) }
        }

        dataSpec.process(videoId, audioQualityFormat, context.isConnectionMetered())
            .buildUpon()
            .setKey(videoId)
            .build()
    }
}

@UnstableApi
fun PlayerServiceModern.createDataSourceFactory(): DataSource.Factory {
    downloadCache = MyDownloadHelper.getDownloadCache(applicationContext)
    val resolvingDataSourceFactory = createCubicPlaybackResolvingDataSourceFactory(
        context = applicationContext,
        audioQualityFormat = audioQualityFormat,
        maintainSongMetadata = true,
    )

    val lruCacheFactory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(resolvingDataSourceFactory)

    val cacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(downloadCache)
        .setUpstreamDataSourceFactory(lruCacheFactory)
        .setCacheWriteDataSinkFactory(null)
        .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)

    // Completed downloads are checked first, then Cubic's playback cache. Only a true cache
    // miss reaches the streaming resolver, matching the stable cache-first player pipeline.
    return ResolvingDataSource.Factory(cacheDataSourceFactory) { dataSpec ->
        if (dataSpec.key?.startsWith(RADIO_MEDIA_ID_PREFIX) == true) {
            return@Factory dataSpec.buildUpon()
                .setLength(C.LENGTH_UNSET.toLong())
                .setFlags(dataSpec.flags or DataSpec.FLAG_DONT_CACHE_IF_LENGTH_UNKNOWN)
                .build()
        }
        val videoId = dataSpec.key
            ?: dataSpec.uri.toString().substringAfter("watch?v=")
        val isLocal = dataSpec.uri.scheme == ContentResolver.SCHEME_CONTENT || dataSpec.uri.scheme == ContentResolver.SCHEME_FILE

        if (isLocal || MyDownloadHelper.isDownloadCached(videoId)) {
            PlaybackSourceMonitor.report(PlaybackSourceKind.Local, videoId)
        }
        dataSpec.buildUpon().setKey(videoId).build()
    }
}

private val downloadStreamUrls = java.util.concurrent.ConcurrentHashMap<String, Uri>()
private val rejectedDownloadClients = java.util.concurrent.ConcurrentHashMap<String, Long>()
private val downloadHttpClient by lazy {
    NetworkClientFactory.getClientWithTimeout(15, 30).newBuilder().cache(null).build()
}

internal fun invalidateDownloadStream(videoId: String) {
    downloadStreamUrls.remove(videoId)
}

internal fun resetDownloadStreamRecovery(videoId: String) {
    invalidateDownloadStream(videoId)
    rejectedDownloadClients.keys.removeAll { it.startsWith("$videoId:") }
}

internal fun rejectDownloadStream(videoId: String) {
    val uri = downloadStreamUrls.remove(videoId) ?: return
    val clientName = uri.getQueryParameter("c") ?: return
    val version = uri.getQueryParameter("cver") ?: return
    val now = android.os.SystemClock.elapsedRealtime()
    rejectedDownloadClients.entries.removeAll { it.value <= now }
    rejectedDownloadClients["$videoId:$clientName:$version"] = now + 5 * 60_000L
}

private fun isDownloadClientRejected(videoId: String, client: YouTubeClient): Boolean =
    (rejectedDownloadClients["$videoId:${client.clientName}:${client.clientVersion}"] ?: 0L) >
        android.os.SystemClock.elapsedRealtime()

private fun downloadRequestHeaders(uri: Uri): Map<String, String> {
    val client = INNERTUBEX_DOWNLOAD_CLIENTS.firstOrNull {
        it.clientName == uri.getQueryParameter("c") &&
            it.clientVersion == uri.getQueryParameter("cver")
    }
    return buildMap {
        put("Accept", "*/*")
        put("Accept-Encoding", "identity")
        // InnerTubeX deliberately omits client identity headers for these media transports.
        if (client != null && client.clientName !in setOf("ANDROID_VR", "VISIONOS", "TVHTML5_SIMPLY")) {
            put("User-Agent", client.userAgent)
            client.playbackOrigin()?.let { put("Origin", it) }
            client.playbackReferer()?.let { put("Referer", it) }
        }
    }
}

private fun validateDownloadStream(uri: Uri): Boolean {
    val length = uri.getQueryParameter("clen")?.toLongOrNull()
    val offsets = listOf(0L, 512L * 1024L, 1024L * 1024L)
        .filter { length == null || it < length }
    return try {
        offsets.all { offset ->
            val request = okhttp3.Request.Builder().url(uri.toString())
                .apply { downloadRequestHeaders(uri).forEach { (name, value) -> header(name, value) } }
                .header("Range", "bytes=$offset-$offset")
                .build()
            val call = downloadHttpClient.newCall(request)
            call.timeout().timeout(8, java.util.concurrent.TimeUnit.SECONDS)
            call.execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val rangeStart = response.header("Content-Range")
                    ?.substringAfter("bytes ", "")?.substringBefore('-')?.toLongOrNull()
                val validRange = when (response.code) {
                    206 -> rangeStart == offset
                    200 -> offset == 0L
                    else -> false
                }
                validRange &&
                    (contentType.startsWith("audio/") || contentType.startsWith("application/octet-stream")) &&
                    (response.body?.byteStream()?.read() ?: -1) != -1
            }
        }
    } catch (_: java.io.IOException) {
        false
    }
}

@UnstableApi
private fun DataSpec.withDownloadStream(uri: Uri): DataSpec {
    val replacedHeaders = setOf("range", "user-agent", "origin", "referer", "cookie", "authorization")
    val headers = httpRequestHeaders.filterKeys { it.lowercase() !in replacedHeaders } +
        downloadRequestHeaders(uri)
    return buildUpon().setUri(uri).setHttpRequestHeaders(headers).build()
}

@UnstableApi
private fun DataSpec.processInnertubeXDownload(
    videoId: String,
    audioQualityFormat: AudioQualityFormat,
    connectionMetered: Boolean,
): DataSpec = runBlocking(Dispatchers.IO) {
    if (!isNetworkConnected(appContext())) throw NoInternetException()
    downloadStreamUrls[videoId]?.let { return@runBlocking withDownloadStream(it) }

    var lastFailure: Throwable? = null
    repeat(STREAM_RESOLVE_RETRIES) { attempt ->
        val resolvedUri = runCatching {
            getInnertubePlayerFormatUrl(
                videoId = videoId,
                audioQualityFormat = audioQualityFormat,
                connectionMetered = connectionMetered,
                forDownload = true,
            )
        }.onFailure { error ->
            lastFailure = error
            Timber.w(
                error,
                "InnertubeX download resolution failed on attempt %d/%d for %s",
                attempt + 1,
                STREAM_RESOLVE_RETRIES,
                videoId,
            )
        }.getOrNull()

        if (resolvedUri != null) {
            downloadStreamUrls[videoId] = resolvedUri
            return@runBlocking withDownloadStream(resolvedUri)
        }

        if (attempt < STREAM_RESOLVE_RETRIES - 1) delay(500L * (attempt + 1))
    }

    throw (lastFailure as? Exception ?: UnplayableException())
}

@UnstableApi
fun MyDownloadHelper.createDataSourceFactory(): DataSource.Factory {
    // Keep the extracting client's headers and download-specific IOException retry semantics.
    val upstreamFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(downloadHttpClient)

    val resolvingDataSourceFactory = DataSource.Factory {
        fun resolveDownload(dataSpec: DataSpec): DataSpec {
            val sourceVideoId = dataSpec.uri.takeIf { it.isHierarchical }?.getQueryParameter("v")
                ?.takeIf { it.isYouTubeVideoId() }
                ?: dataSpec.key?.takeIf { it.isYouTubeVideoId() }
                ?: dataSpec.uri.toString().substringAfter("watch?v=").substringBefore('&')
            val downloadId = dataSpec.key
                ?.takeIf { it.isYouTubeVideoId() }
                ?: sourceVideoId

            CoroutineScope(Threads.DATASPEC_DISPATCHER).launch { upsertSongInfo(downloadId) }

            return runCatching {
                dataSpec.processInnertubeXDownload(
                    videoId = sourceVideoId,
                    audioQualityFormat = audioQualityFormat,
                    connectionMetered = appContext().isConnectionMetered()
                )
                    .buildUpon()
                    // A recovered source may use another video ID, but DownloadManager and the
                    // cache must continue to own the original song identity.
                    .setKey(downloadId)
                    .build()
            }.onFailure {
                Timber.e(
                    it,
                    "Failed to resolve download DataSpec for %s (source=%s).",
                    downloadId,
                    sourceVideoId,
                )
            }.getOrThrow()
        }

        BoundedDownloadDataSource(
            upstream = upstreamFactory.createDataSource(),
            resolve = ::resolveDownload,
            refreshAfterRangeFailure = refresh@{ original, error ->
                val sourceVideoId = original.uri.takeIf { it.isHierarchical }
                    ?.getQueryParameter("v")
                    ?.takeIf { it.isYouTubeVideoId() }
                    ?: original.key?.takeIf { it.isYouTubeVideoId() }
                    ?: return@refresh null
                val responseCode = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                    ?.responseCode
                if (responseCode !in setOf(403, 410, 416)) {
                    return@refresh null
                }

                rejectDownloadStream(sourceVideoId)
                Timber.w(
                    "Refreshing rejected download stream for %s at byte=%d http=%d",
                    sourceVideoId,
                    original.position,
                    responseCode,
                )
                resolveDownload(original)
            },
        )
    }

    // DownloadManager owns the writable download cache. Returning only the resolver here
    // prevents partial cached playback chunks from being mistaken for completed downloads.
    return resolvingDataSourceFactory
}
//</editor-fold>
