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

import android.content.Context
import android.content.SharedPreferences
import com.darkxvenom.itune.backend.Net
import com.darkxvenom.itune.data.sources.TrackLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request


/**
 * The pool of hifi-api instances behind the single Tidal source: the
 * primary URL from settings first, then live community instances.
 *
 * Instances are volunteers' servers and rot constantly (Tidal bans
 * aggressively), so nothing here is trusted until probed from *this*
 * device: [endpoints] health-checks on a short memory and the source walks
 * whatever answered. The public list refreshes from [REMOTE_URL] at most
 * daily while [autoUpdate] is on — off, and the app never fetches anything
 * except the instances it actually streams from.
 */
object TidalInstances {

    private const val TAG = "iTune"

    /** Curated list, refreshed without an app release by editing this file on main. */
    const val REMOTE_URL =
        "https://raw.githubusercontent.com/d0x-dev/iTune/main/tidal-instances.json"

    const val DEFAULT_RELAY_URL = "https://itune-tidal-relay.darkxvenom44.workers.dev"
    private const val DEFAULT_RELAY_ACCESS = "068cc7d5800ca427eeb0a71b5de99703d6fd9849e52a60d3"

    @Serializable
    data class Entry(val url: String, val label: String = "", val verified: Boolean = false)

    @Serializable
    private data class RemoteList(val instances: List<Entry> = emptyList())

    /**
     * Bundled fallback. First entry is iTune's Cloudflare Tidal relay; legacy
     * Monochrome / QQDL hosts remain as best-effort fallbacks.
     */
    val BUNDLED = listOf(
        Entry(DEFAULT_RELAY_URL, "iTune Tidal Relay", verified = true),
        Entry("https://tracks.monochrome.st", "Monochrome Tracks"),
        Entry("https://api.monochrome.tf", "Monochrome (official)"),
        Entry("https://wolf.qqdl.site", "Lucida / QQDL"),
        Entry("https://maus.qqdl.site", "Lucida / QQDL"),
        Entry("https://vogel.qqdl.site", "Lucida / QQDL"),
        Entry("https://katze.qqdl.site", "Lucida / QQDL"),
        Entry("https://hund.qqdl.site", "Lucida / QQDL"),
        Entry("https://tidal.kinoplus.online", "Kinoplus"),
    )

    private val LEGACY_BUNDLED_URLS = setOf(
        "https://tracks.monochrome.st",
        "https://api.monochrome.tf",
        "https://wolf.qqdl.site",
        "https://maus.qqdl.site",
        "https://vogel.qqdl.site",
        "https://katze.qqdl.site",
        "https://hund.qqdl.site",
        "https://tidal.kinoplus.online",
    )

    fun headersFor(baseUrl: String): Map<String, String> =
        if (TidalApi.normalize(baseUrl) == DEFAULT_RELAY_URL) {
            mapOf("X-Access-Token" to DEFAULT_RELAY_ACCESS)
        } else {
            emptyMap()
        }

    private const val FILE = "itune_tidal"
    private const val KEY_PUBLIC_JSON = "tidal_public_json"
    private const val KEY_LAST_FETCH = "tidal_last_fetch"
    private const val KEY_AUTO_UPDATE = "tidal_auto_update"

    private const val FETCH_INTERVAL_MS = 24 * 60 * 60 * 1000L
    // Half an hour: probes are network, and a pool that was alive minutes
    // ago is alive now. Every search/stream would otherwise pay the slow
    // volunteer's timeout on each new track.
    private const val HEALTH_TTL_MS = 30 * 60 * 1000L

    private lateinit var prefs: SharedPreferences

    private val json = Json { ignoreUnknownKeys = true }

    private val _autoUpdate = MutableStateFlow(true)
    val autoUpdate: StateFlow<Boolean> = _autoUpdate.asStateFlow()

    /** Last known reachability per instance URL; null means never probed. */
    private val _health = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val health: StateFlow<Map<String, Boolean>> = _health.asStateFlow()

    private var healthAt = 0L
    private val lock = Any()

    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _autoUpdate.value = prefs.getBoolean(KEY_AUTO_UPDATE, true)
    }

    fun setAutoUpdate(value: Boolean) {
        _autoUpdate.value = value
        if (this::prefs.isInitialized) prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()
    }

    /** The public pool: fetched list when fresh, else the bundled candidates. */
    fun public(): List<Entry> {
        if (!this::prefs.isInitialized) return BUNDLED
        val raw = prefs.getString(KEY_PUBLIC_JSON, null) ?: return BUNDLED
        return runCatching { json.decodeFromString(RemoteList.serializer(), raw).instances }
            .getOrNull()?.takeIf { it.isNotEmpty() } ?: BUNDLED
    }

    /** Refreshes the public pool from [REMOTE_URL]; keeps the old list on any failure. */
    suspend fun refresh(force: Boolean = false): List<Entry> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch() < FETCH_INTERVAL_MS) return@withContext public()
        if (!_autoUpdate.value) return@withContext public()
        val fetched = runCatching { fetchRemote() }.getOrNull()
        if (fetched.isNullOrEmpty()) {
            TrackLog.d(TAG, "tidal instance list refresh failed, keeping ${public().size} known")
            return@withContext public()
        }
        // this@ required: withContext's scope is the implicit receiver here,
        // and this::prefs would resolve against it instead of this object.
        val ready = this@TidalInstances::prefs.isInitialized
        synchronized(lock) {
            if (ready) {
                prefs.edit()
                    .putString(KEY_PUBLIC_JSON, json.encodeToString(RemoteList.serializer(), RemoteList(fetched)))
                    .putLong(KEY_LAST_FETCH, now)
                    .apply()
            }
        }
        TrackLog.d(TAG, "tidal instance list refreshed: ${fetched.size} entries")
        fetched
    }

    /**
     * Endpoints to try, in order: the primary URL first, then the public
     * pool minus the primary. Unreachable instances are filtered by a cached
     * health pass so a dead volunteer doesn't cost a timeout per track.
     */
    suspend fun endpoints(primaryRaw: String): List<String> {
        val primary = TidalApi.normalize(primaryRaw)
        val hasCustomPrimary = primary != null && primary !in LEGACY_BUNDLED_URLS
        val ordered = buildList {
            if (hasCustomPrimary) add(primary!!)
            add(DEFAULT_RELAY_URL)
            if (primary != null && !hasCustomPrimary) add(primary)
            public().mapNotNullTo(this) { TidalApi.normalize(it.url) }
        }.distinct()
        if (ordered.size <= 1) return ordered
        return probeAll(ordered).filter { it.second }.map { it.first }
            .takeIf { it.isNotEmpty() } ?: ordered
    }

    private suspend fun probeAll(urls: List<String>): List<Pair<String, Boolean>> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            synchronized(lock) {
                if (now - healthAt < HEALTH_TTL_MS && _health.value.keys.containsAll(urls)) {
                    return@withContext urls.map { it to (_health.value[it] ?: false) }
                }
            }
            val results = urls.map { url ->
                async {
                    // Either protocol counts: tracks instances have no
                    // version document, hifi ones do — isLive tries both.
                    val ok = runCatching { TidalApi.isLive(url) }.getOrDefault(false)
                    url to ok
                }
            }.awaitAll()
            synchronized(lock) {
                _health.value = _health.value + results.toMap()
                healthAt = now
            }
            TrackLog.d(TAG, "tidal health: ${results.count { it.second }} of ${results.size} instances live")
            results
        }

    private fun lastFetch(): Long =
        if (this::prefs.isInitialized) prefs.getLong(KEY_LAST_FETCH, 0L) else 0L

    private fun fetchRemote(): List<Entry> {
        val request = Request.Builder().url(REMOTE_URL)
            .header("Accept", "application/json")
            .build()
        Net.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) error("empty list")
            return json.decodeFromString(RemoteList.serializer(), body).instances
                .filter { it.url.isNotBlank() }
        }
    }
}
