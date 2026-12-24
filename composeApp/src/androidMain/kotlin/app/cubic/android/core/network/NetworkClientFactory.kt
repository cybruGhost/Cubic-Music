package app.cubic.android.core.network
 
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.net.URI
import java.net.Proxy
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object NetworkClientFactory {
    enum class StreamValidationResult { VALID, REJECTED, TRANSPORT_FAILURE }
    private const val CHROME_WINDOWS_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.3"

    @Volatile
    private var client: OkHttpClient? = null

    @Volatile
    private var ktorClient: HttpClient? = null

    @Volatile
    private var ktorCachelessClient: HttpClient? = null

    @Volatile
    private var ktorTranslatorClient: HttpClient? = null

    private fun String.redactedUrl(): String =
        runCatching {
            val parsed = URI(this)
            "${parsed.scheme}://${parsed.host}${parsed.rawPath.orEmpty()}"
        }.getOrDefault("<stream-url>")

    fun configure(
        proxy: Proxy?,
        cacheDir: File?,
        connectTimeout: Long = 30L,
        readTimeout: Long = 30L
    ) {
        synchronized(this) {
            val currentClient = client
            if (currentClient == null) {
                val builder = OkHttpClient.Builder()
                    .connectTimeout(connectTimeout, TimeUnit.SECONDS)
                    .readTimeout(readTimeout, TimeUnit.SECONDS)
                    .proxy(proxy)
                
                if (cacheDir != null) {
                    builder.cache(Cache(cacheDir, 100L * 1024 * 1024)) // 100MB cache
                }
                
                client = builder.build()
            } else {
                client = currentClient.newBuilder()
                    .proxy(proxy)
                    .build()
            }
            // Reset Ktor clients to force reconfiguration with new proxy/settings
            ktorClient = null
            ktorCachelessClient = null
            ktorTranslatorClient = null
        }
    }

    private fun buildDefaultClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30L, TimeUnit.SECONDS)
            .readTimeout(30L, TimeUnit.SECONDS)
            .build()
    }

    fun getClient(): OkHttpClient {
        return client ?: synchronized(this) {
            client ?: buildDefaultClient().also { client = it }
        }
    }

    fun getCachelessClient(): OkHttpClient {
        return getClient().newBuilder()
            .cache(null)
            .build()
    }

    fun getClientWithTimeout(connect: Long, read: Long): OkHttpClient {
        return getClient().newBuilder()
            .connectTimeout(connect, TimeUnit.SECONDS)
            .readTimeout(read, TimeUnit.SECONDS)
            .build()
    }

    fun getTranslatorClient(): OkHttpClient {
        return getClient().newBuilder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        CHROME_WINDOWS_USER_AGENT
                    )
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    fun getTranslatorKtorClient(): HttpClient {
        return ktorTranslatorClient ?: synchronized(this) {
            ktorTranslatorClient ?: HttpClient(OkHttp) {
                engine {
                    preconfigured = getTranslatorClient()
                }
            }.also { ktorTranslatorClient = it }
        }
    }

    fun getKtorClient(cacheless: Boolean = true): HttpClient {
        return if (cacheless) {
            ktorCachelessClient ?: synchronized(this) {
                ktorCachelessClient ?: HttpClient(OkHttp) {
                    engine {
                        preconfigured = getCachelessClient()
                    }
                }.also { ktorCachelessClient = it }
            }
        } else {
            ktorClient ?: synchronized(this) {
                ktorClient ?: HttpClient(OkHttp) {
                    engine {
                        preconfigured = getClient()
                    }
                }.also { ktorClient = it }
            }
        }
    }

    fun validateStreamUrl(
        streamUrl: String,
        expectedContentTypePrefix: String? = null,
        userAgent: String = CHROME_WINDOWS_USER_AGENT,
        origin: String? = null,
        referer: String? = null
    ): Boolean = validateStreamUrlDetailed(
        streamUrl, expectedContentTypePrefix, userAgent, origin, referer
    ) == StreamValidationResult.VALID

    fun validateStreamUrlDetailed(
        streamUrl: String,
        expectedContentTypePrefix: String? = null,
        userAgent: String = CHROME_WINDOWS_USER_AGENT,
        origin: String? = null,
        referer: String? = null
    ): StreamValidationResult {
        fun Request.Builder.applyPlaybackHeaders(): Request.Builder = apply {
            header("User-Agent", userAgent)
            header("Accept", "*/*")
            header("Accept-Encoding", "identity")
            origin?.let { header("Origin", it) }
            referer?.let { header("Referer", it) }
        }

        fun responseIsUsable(response: okhttp3.Response): Boolean {
            // A rejected range (416) used to be treated as healthy, which allowed expired
            // stream URLs into Media3. Blazify's resolver only accepts an actual successful
            // ranged response, so Cubic now does the same.
            if (response.code !in 200..299) return false

            val contentType = response.header("Content-Type").orEmpty()
            val contentTypeMatches = expectedContentTypePrefix.isNullOrBlank() ||
                contentType.isBlank() ||
                contentType.startsWith(expectedContentTypePrefix, ignoreCase = true) ||
                contentType.startsWith("application/octet-stream", ignoreCase = true) ||
                (expectedContentTypePrefix == "audio/" && contentType.contains("audio", ignoreCase = true)) ||
                (expectedContentTypePrefix == "video/" && contentType.contains("video", ignoreCase = true))
            return contentTypeMatches
        }

        return try {
            val client = getClientWithTimeout(3, 4)
            val range = "bytes=0-1"
            val rangeRequest = Request.Builder()
                .url(streamUrl)
                .get()
                .header("Range", range)
                .applyPlaybackHeaders()
                .build()

            client.newCall(rangeRequest).execute().use { response ->
                val usable = responseIsUsable(response)
                if (!usable) {
                    Timber.w(
                        "Stream range validation failed code=%d contentType=%s expected=%s range=%s for URL: %s",
                        response.code,
                        response.header("Content-Type").orEmpty(),
                        expectedContentTypePrefix,
                        range,
                        streamUrl.redactedUrl()
                    )
                }
                if (usable) StreamValidationResult.VALID else StreamValidationResult.REJECTED
            }
        } catch (e: Exception) {
            val transportFailure = e is SocketTimeoutException || e is ConnectException ||
                e is UnknownHostException || e is NoRouteToHostException
            Timber.w(
                e,
                if (transportFailure) "validateStreamUrl connection failed for URL: %s"
                else "validateStreamUrl failed for URL: %s",
                streamUrl.redactedUrl()
            )
            if (transportFailure) StreamValidationResult.TRANSPORT_FAILURE
            else StreamValidationResult.REJECTED
        }
    }

    /**
     * Cancellable version used by playback resolution. The synchronous validator above is
     * retained for legacy callers, but OkHttp.execute() cannot be interrupted by a coroutine
     * timeout. Enqueueing the probe lets cancellation abort the socket request immediately.
     */
    suspend fun validateStreamUrlCancellable(
        streamUrl: String,
        expectedContentTypePrefix: String? = null,
        userAgent: String = CHROME_WINDOWS_USER_AGENT,
        origin: String? = null,
        referer: String? = null,
    ): Boolean = validateStreamUrlDetailedCancellable(
        streamUrl = streamUrl,
        expectedContentTypePrefix = expectedContentTypePrefix,
        userAgent = userAgent,
        origin = origin,
        referer = referer,
    ) == StreamValidationResult.VALID

    suspend fun validateStreamUrlDetailedCancellable(
        streamUrl: String,
        expectedContentTypePrefix: String? = null,
        userAgent: String = CHROME_WINDOWS_USER_AGENT,
        origin: String? = null,
        referer: String? = null,
    ): StreamValidationResult = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder()
            .url(streamUrl)
            .get()
            .header("Range", "bytes=0-1")
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
            .apply {
                origin?.let { header("Origin", it) }
                referer?.let { header("Referer", it) }
            }
            .build()
        val call = getClientWithTimeout(3, 4).newCall(request)
        continuation.invokeOnCancellation { call.cancel() }

        call.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, error: java.io.IOException) {
                if (!continuation.isActive) return
                Timber.w(
                    error,
                    "validateStreamUrl connection failed for URL: %s",
                    streamUrl.redactedUrl(),
                )
                continuation.resume(StreamValidationResult.TRANSPORT_FAILURE)
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val usable = response.use {
                    val contentType = it.header("Content-Type").orEmpty()
                    it.code in 200..299 && (
                        expectedContentTypePrefix.isNullOrBlank() ||
                            contentType.isBlank() ||
                            contentType.startsWith(expectedContentTypePrefix, ignoreCase = true) ||
                            contentType.startsWith("application/octet-stream", ignoreCase = true) ||
                            (expectedContentTypePrefix == "audio/" && contentType.contains("audio", ignoreCase = true)) ||
                            (expectedContentTypePrefix == "video/" && contentType.contains("video", ignoreCase = true))
                        )
                }
                if (!usable) {
                    Timber.w(
                        "Stream range validation failed code=%d expected=%s for URL: %s",
                        response.code,
                        expectedContentTypePrefix,
                        streamUrl.redactedUrl(),
                    )
                }
                if (continuation.isActive) {
                    continuation.resume(
                        if (usable) StreamValidationResult.VALID else StreamValidationResult.REJECTED,
                    )
                }
            }
        })
    }

    fun canReachYouTube(): Boolean {
        return try {
            val request = Request.Builder()
                .url("https://www.youtube.com/generate_204")
                .head()
                .header("User-Agent", CHROME_WINDOWS_USER_AGENT)
                .build()

            getClientWithTimeout(3, 3).newCall(request).execute().use { response ->
                response.code in 200..399 || response.code == 405
            }
        } catch (e: Exception) {
            Timber.w(e, "YouTube reachability check failed")
            false
        }
    }
}
