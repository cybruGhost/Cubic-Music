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

package com.darkxvenom.itune.data.tidal

import com.darkxvenom.itune.BuildConfig
import com.darkxvenom.itune.backend.Net
import com.darkxvenom.itune.data.sources.TrackLog
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request


/**
 * Talk to a hifi-api-compatible Tidal instance (binimum protocol v2).
 *
 * The instance holds its own Tidal tokens; this device needs no account, no
 * keys, no login — it just asks for search rows and stream URLs. Search and
 * manifests come from Tidal's catalogue through the instance, and the audio
 * bytes come straight from Tidal's CDN to ExoPlayer.
 *
 * Every parse is defensive ([JsonObject] walks, never strict models): Tidal's
 * rows vary by release and forks drift, and a strict model turns one odd row
 * into zero results. Network shape is per-call clients off the shared pool
 * with tight timeouts — a dead instance must fail fast so failover stays
 * invisible.
 */
object TidalApi {

    private const val TAG = "iTune"

    const val HI_RES = "HI_RES_LOSSLESS"
    const val LOSSLESS = "LOSSLESS"
    const val HIGH = "HIGH"
    const val LOW = "LOW"

    /** Qualities worth asking for, best first. */
    val LOSSLESS_TIERS = listOf(HI_RES, LOSSLESS)

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val quickClient by lazy {
        Net.client.newBuilder()
            .callTimeout(10, TimeUnit.SECONDS)
            .connectTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    /** Health probes only: a dead volunteer must fail in seconds, not timeouts. */
    private val probeClient by lazy {
        Net.client.newBuilder()
            .callTimeout(6, TimeUnit.SECONDS)
            .connectTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    /** Last-known protocol per instance: skips the doomed first attempt. */
    private val protocolMemo = mutableMapOf<String, Protocol>()

    @Synchronized
    fun noteProtocol(base: String, protocol: Protocol) {
        protocolMemo[base] = protocol
    }

    @Synchronized
    fun knownProtocol(base: String): Protocol? = protocolMemo[base]

    /** Drops a stale memo so the next search redetects (instances drift). */
    @Synchronized
    fun forgetProtocol(base: String) {
        protocolMemo.remove(base)
    }

    private val streamClient by lazy {
        Net.client.newBuilder()
            .callTimeout(20, TimeUnit.SECONDS)
            .connectTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    data class TidalTrack(
        val id: String,
        val title: String,
        val artist: String,
        val album: String?,
        val coverSlug: String?,
        /** Direct artwork URL when the catalogue hands one over (tracks protocol). */
        val artDirectUrl: String?,
        val durationSec: Int?,
        val explicit: Boolean?,
        val audioQuality: String?,
        /** Which protocol served this row — decides how it streams. */
        val protocol: Protocol,
    )

    enum class Protocol { RELAY, TRACKS, HIFI }

    /** Track ids carry their protocol so stream() never guesses. */
    fun packId(protocol: Protocol, id: String): String = when (protocol) {
        Protocol.RELAY -> "r:${id.removePrefix("td:")}"
        Protocol.TRACKS -> "t:$id"
        Protocol.HIFI -> id
    }

    fun unpackId(packed: String): Pair<Protocol, String> = when {
        packed.startsWith("r:") -> Protocol.RELAY to packed.removePrefix("r:")
        packed.startsWith("t:") -> Protocol.TRACKS to packed.removePrefix("t:")
        else -> Protocol.HIFI to packed
    }

    /**
     * Which endpoint minted a track id, and how long the row said it is.
     * Tracks ids resolve on the instance that served them; the memo keeps
     * stream() on that same instance instead of hoping ids are global, and
     * the duration powers the fake-guard below.
     */
    data class Origin(val base: String, val durationSec: Int?)

    private val originMemo = object : LinkedHashMap<String, Origin>(0, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Origin>) = size > 500
    }

    @Synchronized
    fun memoizeOrigin(packedId: String, base: String, durationSec: Int? = null) {
        originMemo[packedId] = Origin(base, durationSec)
    }

    @Synchronized
    fun originOf(packedId: String): Origin? = originMemo[packedId]

    /**
     * Total bytes behind a URL via a one-byte range probe, or null on any
     * failure. Never stalls playback: tight client, and a miss just skips
     * the check rather than the track.
     */
    suspend fun contentLength(url: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url)
                .header("Range", "bytes=0-0")
                .header("User-Agent", "iTune/v${BuildConfig.VERSION_NAME}")
                .build()
            probeClient.newCall(request).execute().use { response ->
                val total = response.header("Content-Range")
                    ?.substringAfterLast('/')?.toLongOrNull()
                    ?: response.header("Content-Length")?.toLongOrNull()
                total?.takeIf { it > 0 }
            }
        }.getOrNull()
    }

    data class TidalStream(
        val url: String,
        val quality: String,
        val mimeType: String?,
    )

    data class RelayStream(
        val url: String,
        val codec: String,
        val container: String,
        val manifest: String,
        val bitDepth: Int?,
        val sampleRate: Int?,
        val bitrate: Int?,
    )

    /** Refused: reachable, but not a hifi-api instance (or not v2). */
    class Incompatible(message: String) : IOException(message)

    /** The instance root, normalised — scheme + host, no trailing slash. */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https" && parsed.scheme != "http") return null
        val port = if (parsed.port != defaultPort(parsed.scheme)) ":${parsed.port}" else ""
        val path = parsed.encodedPath.trimEnd('/').takeIf { it.isNotEmpty() && it != "/" }.orEmpty()
        return "${parsed.scheme}://${parsed.host}$port$path"
    }

    private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

    /** A string field, or null when absent, blank, or not a string. */
    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    /**
     * The instance's protocol version, or null when the body is not a
     * hifi-api root document. Pure so the gate is unit-testable.
     */
    fun parseVersion(body: String): String? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        return root.str("version")?.takeIf { it.startsWith("2.") }
    }

    /** One GET against the instance root; the version string or null. Throws on transport failure. */
    suspend fun probe(base: String): String? = withContext(Dispatchers.IO) {
        val body = get("$base/", probeClient)
        parseVersion(body)
    }

    /**
     * Best-effort probe for identification: any failure reads as "not
     * Tidal". Tracks protocol first (the live standard), hifi-api v2 after.
     */
    suspend fun probeBestEffort(rawUrl: String): String? {
        val base = normalize(rawUrl) ?: return null
        if (runCatching { searchTracks(base, "a", 1) }.getOrNull() != null) return "tracks"
        return runCatching { probe(base) }.getOrNull()
    }

    fun parseSearch(body: String): List<TidalTrack> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val data = root["data"] as? JsonObject ?: return emptyList()
        val items = data["items"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { it as? JsonObject }.mapNotNull { parseTrack(it) }
    }

    private fun parseTrack(o: JsonObject): TidalTrack? {
        // Tidal ids are ints; read the raw content so both `123` and `"123"` work.
        val id = (o["id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return null
        val title = o.str("title") ?: return null
        val artistObj = o["artist"] as? JsonObject
        val artistNames = (o["artists"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.str("name") }
            .orEmpty()
        val artist = (artistNames + listOfNotNull(artistObj?.str("name")))
            .distinct().joinToString(", ").ifBlank { "Unknown Artist" }
        val album = o["album"] as? JsonObject
        return TidalTrack(
            id = id,
            title = title,
            artist = artist,
            album = album?.str("title"),
            coverSlug = album?.str("cover"),
            artDirectUrl = null,
            durationSec = (o["duration"] as? JsonPrimitive)?.content?.toIntOrNull(),
            explicit = (o["explicit"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            audioQuality = o.str("audioQuality"),
            protocol = Protocol.HIFI,
        )
    }

    // ── Relay protocol (itune-tidal-relay Worker) ─────────────────────────

    fun isRelayHealth(body: String): Boolean {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return false
        val ok = (root["ok"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() == true
        return ok && root.str("provider") == "tidal"
    }

    suspend fun probeRelay(base: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val code = getWithCode("$base/health", probeClient)
            code.ok && isRelayHealth(code.body)
        }.getOrDefault(false)
    }

    fun parseRelaySearch(body: String): List<TidalTrack>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        val items = (root["tracks"] as? JsonArray) ?: return null
        return items.mapNotNull { it as? JsonObject }.mapNotNull { parseRelayTrack(it) }
    }

    private fun parseRelayTrack(o: JsonObject): TidalTrack? {
        val rawId = o.str("id") ?: return null
        val id = rawId.removePrefix("td:").takeIf { it.isNotBlank() } ?: return null
        val title = o.str("title") ?: return null
        val artist = o.str("artist") ?: "Unknown Artist"
        val rawDuration = (o["duration"] as? JsonPrimitive)?.content?.toLongOrNull()
        val durationSec = rawDuration?.let { if (it > 10_000) ((it + 500) / 1000).toInt() else it.toInt() }
        val art = o.str("artworkURL") ?: o.str("artwork")
        return TidalTrack(
            id = id,
            title = title,
            artist = artist,
            album = o.str("album"),
            coverSlug = null,
            artDirectUrl = art,
            durationSec = durationSec,
            explicit = (o["explicit"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            audioQuality = o.str("audioQuality") ?: "LOSSLESS",
            protocol = Protocol.RELAY,
        )
    }

    suspend fun searchRelay(base: String, query: String, limit: Int = 25): List<TidalTrack>? =
        withContext(Dispatchers.IO) {
            val url = "$base/search?q=${encode(query)}"
            val code = getWithCode(url, streamClient, TidalInstances.headersFor(base))
            if (!code.ok) throw IOException("HTTP ${code.code}")
            parseRelaySearch(code.body)?.take(limit)
        }

    suspend fun streamRelay(base: String, tidalId: String, allowAac: Boolean): RelayStream? =
        withContext(Dispatchers.IO) {
            val cleanId = tidalId.removePrefix("td:")
            val suffix = if (allowAac) "&aac=1" else ""
            val url = "$base/stream/td:${encode(cleanId)}?client=media3$suffix"
            val code = getWithCode(url, streamClient, TidalInstances.headersFor(base))
            if (code.code == 429 || code.code == 502 || code.code == 503 || code.code == 504) {
                throw IOException("relay overloaded (HTTP ${code.code})")
            }
            if (!code.ok) return@withContext null
            parseRelayStream(code.body)
        }

    fun parseRelayStream(body: String): RelayStream? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        val streamUrl = root.str("url") ?: return null
        return RelayStream(
            url = streamUrl,
            codec = root.str("codec") ?: "flac",
            container = root.str("container") ?: "flac",
            manifest = root.str("manifest") ?: "none",
            bitDepth = (root["bitDepth"] as? JsonPrimitive)?.content?.toIntOrNull(),
            sampleRate = (root["sampleRate"] as? JsonPrimitive)?.content?.toIntOrNull(),
            bitrate = (root["bitrate"] as? JsonPrimitive)?.content?.toIntOrNull(),
        )
    }

    // ── Tracks protocol (tracks.monochrome.st family) ─────────────────────
    //
    // Search rows hand over direct artwork URLs, and `GET {base}/track/{id}`
    // IS the FLAC bytes (verified: `fLaC` magic, 206 ranges) — no manifest
    // dance, no per-track request. This is the live standard; hifi-api v2
    // below stays as fallback for instances that still speak it.

    /**
     * Tracks-protocol rows, or null when the body is not that shape (so the
     * caller can fall back to hifi). An empty-but-shaped answer is a real
     * empty result, not a mismatch.
     */
    fun parseTracksSearch(body: String): List<TidalTrack>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        val items = (root["tracks"] as? JsonArray) ?: return null
        return items.mapNotNull { it as? JsonObject }.mapNotNull { parseTracksTrack(it) }
    }

    private fun parseTracksTrack(o: JsonObject): TidalTrack? {
        val rawId = o.str("trackId") ?: o.str("id") ?: return null
        val id = rawId.takeIf { it.isNotBlank() } ?: return null
        val title = o.str("title") ?: return null
        val names = (o["artistNames"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content }
            .orEmpty()
        val fromArtists = (o["artists"] as? JsonArray)
            ?.mapNotNull { ((it as? JsonObject)?.str("name")) }
            .orEmpty()
        val artist = (names + fromArtists).distinct().joinToString(", ").ifBlank { "Unknown Artist" }
        // Duration arrives in seconds or millis — millis would read as hours.
        // Rounded like upstream rather than truncated.
        val rawDuration = (o["duration"] as? JsonPrimitive)?.content?.toLongOrNull()
        val durationSec = rawDuration?.let { if (it > 10_000) ((it + 500) / 1000).toInt() else it.toInt() }
        val art = o.str("artwork") ?: o.str("cover") ?: o.str("image")
        return TidalTrack(
            id = id,
            title = title,
            artist = artist,
            album = o.str("albumTitle") ?: o.str("releaseTitle"),
            coverSlug = null,
            artDirectUrl = art,
            durationSec = durationSec,
            explicit = (o["explicit"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            audioQuality = "LOSSLESS",
            protocol = Protocol.TRACKS,
        )
    }

    suspend fun searchTracks(base: String, query: String, limit: Int = 25): List<TidalTrack>? =
        withContext(Dispatchers.IO) {
            val url = buildString {
                append(base)
                append("/search/tracks?q=")
                append(encode(query))
                append("&limit=")
                append(limit.coerceIn(1, 50))
            }
            val code = getWithCode(url, streamClient)
            if (!code.ok) throw IOException("HTTP ${code.code}")
            parseTracksSearch(code.body)
        }

    /** The direct FLAC URL — no request needed, the path IS the stream. */
    fun tracksStreamUrl(base: String, id: String): String = "$base/track/$id"

    /**
     * Either protocol counts: tracks instances have no version document, so
     * liveness is a shape-checked `limit=1` search on the probe client —
     * cheap enough to run across the whole pool.
     */
    suspend fun isLive(base: String): Boolean = withContext(Dispatchers.IO) {
        if (probeRelay(base)) {
            noteProtocol(base, Protocol.RELAY)
            return@withContext true
        }
        val tracks = runCatching {
            val url = "$base/search/tracks?q=a&limit=1"
            parseTracksSearch(get(url, probeClient))
        }.getOrNull()
        if (tracks != null) {
            noteProtocol(base, Protocol.TRACKS)
            return@withContext true
        }
        runCatching {
            probe(base)?.also { noteProtocol(base, Protocol.HIFI) } != null
        }.getOrDefault(false)
    }

    suspend fun search(base: String, query: String, limit: Int = 25): List<TidalTrack> =
        withContext(Dispatchers.IO) {
            val url = checkNotNull("$base/search/?s=${encode(query)}&limit=${limit.coerceIn(1, 50)}"
                .toHttpUrlOrNull()) { "bad instance url" }.toString()
            parseSearch(get(url, streamClient))
        }

    /**
     * The playable stream inside a `/track/` response, or null when the
     * instance has no playable rendition (DRM, empty manifest). Pure.
     */
    fun pickStream(body: String): TidalStream? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        val data = root["data"] as? JsonObject ?: return null
        val encoded = data.str("manifest") ?: return null
        // java.util (not android.util) so this stays plain-JVM-testable;
        // minSdk 26 carries it on device too.
        val decoded = runCatching {
            java.util.Base64.getMimeDecoder().decode(encoded).toString(Charsets.UTF_8)
        }.getOrNull() ?: return null
        val manifest = runCatching { json.parseToJsonElement(decoded) }.getOrNull() as? JsonObject
            ?: return null
        val encryption = manifest.str("encryptionType")
        if (encryption != null && encryption != "NONE") return null
        val urls = (manifest["urls"] as? JsonArray)
            ?.mapNotNull { ((it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.takeIf(String::isNotBlank)) }
            .orEmpty()
        val first = urls.firstOrNull() ?: return null
        return TidalStream(
            url = first,
            quality = data.str("audioQuality").orEmpty(),
            mimeType = manifest.str("mimeType") ?: manifest.str("codecs"),
        )
    }

    /**
     * A stream URL for [tidalId] at the first playable tier in [qualities].
     * Null when the catalogue has no playable rendition (a miss, not an
     * error — the resolver moves on). Transport failures and instance-side
     * overload (429/502/503/504) throw so the caller fails over.
     */
    suspend fun streamUrl(base: String, tidalId: String, qualities: List<String>): TidalStream? =
        withContext(Dispatchers.IO) {
            for (quality in qualities) {
                val url = "$base/track/?id=${encode(tidalId)}&quality=$quality"
                val code = getWithCode(url, streamClient)
                if (code.code == 429 || code.code == 502 || code.code == 503 || code.code == 504) {
                    throw IOException("instance overloaded (HTTP ${code.code})")
                }
                if (!code.ok) continue
                pickStream(code.body)?.let { return@withContext it }
            }
            null
        }

    fun coverUrl(slug: String, px: Int = 640): String =
        "https://resources.tidal.com/images/${slug.replace("-", "/")}/${px}x${px}.jpg"

    private data class Body(val ok: Boolean, val code: Int, val body: String)

    private fun get(
        url: String,
        client: okhttp3.OkHttpClient,
        headers: Map<String, String> = emptyMap(),
    ): String {
        val body = getWithCode(url, client, headers)
        if (!body.ok) throw IOException("HTTP ${body.code}")
        return body.body
    }

    private fun getWithCode(
        url: String,
        client: okhttp3.OkHttpClient,
        headers: Map<String, String> = emptyMap(),
    ): Body {
        val builder = Request.Builder().url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "iTune/v${BuildConfig.VERSION_NAME}")
        headers.forEach { (k, v) -> builder.header(k, v) }
        val request = builder.build()
        client.newCall(request).execute().use { response ->
            val text = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
            TrackLog.d(TAG, "tidal ${response.code} ${redact(url)}")
            return Body(response.isSuccessful, response.code, text)
        }
    }

    private fun encode(raw: String): String =
        runCatching { java.net.URLEncoder.encode(raw, "UTF-8") }.getOrDefault(raw)

    // Logs carry the path only — never the host, never secrets. The pool is
    // a sealed appliance; its addresses must not surface in diagnostics.
    private fun redact(url: String): String {
        val noSecrets = url.replace(Regex("([?&])(token|secret)=[^&]*"), "$1$2=…")
        return noSecrets.replace(Regex("^https?://[^/]+"), "")
    }
}
