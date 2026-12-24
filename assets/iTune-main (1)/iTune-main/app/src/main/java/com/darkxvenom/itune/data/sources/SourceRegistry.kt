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

package com.darkxvenom.itune.data.sources

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.darkxvenom.itune.data.sources.TrackLog
import com.darkxvenom.itune.data.sources.addon.AddonClient
import com.darkxvenom.itune.data.sources.addon.AddonException
import com.darkxvenom.itune.data.sources.addon.DetectedFormat
import com.darkxvenom.itune.data.sources.addon.SourceFormats
import com.darkxvenom.itune.data.tidal.TidalInstances
import com.darkxvenom.itune.data.tidal.TidalApi
import com.darkxvenom.itune.playback.audio.LosslessOutput
import com.darkxvenom.itune.data.library.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import java.util.UUID

object SourceRegistry {

    private const val TAG = "iTune"

    private lateinit var prefs: SharedPreferences

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Every configured source, enabled or not. */
    val configs = MutableStateFlow<List<SourceConfig>>(emptyList())

    /**
     * Built instances, keyed by config id, rebuilt whenever [configs] changes.
     *
     * Held rather than constructed per call so that a source with any warmed
     * state — a module whose index has already been fetched — keeps it across
     * tracks instead of re-probing on every resolve.
     */
    private var instances: Map<String, MusicSource> = emptyMap()

    fun init(context: Context) {
        // Same repair and degradation as AuthStore; see EncryptedPrefs.
        prefs = context.getSharedPreferences("itune_sources", Context.MODE_PRIVATE)

        val stored = prefs.getString(KEY_SOURCES, null)?.let(::decodeStored) ?: emptyList()
        val defaultPriorityDone = prefs.getBoolean(KEY_DEFAULT_PRIORITY_V2, false)
        val after = sourcesForInit(stored, forceDefaultPriority = !defaultPriorityDone)

        // Publish state and the migration marker in one preferences edit so a
        // process death cannot leave old source order or states behind.
        publish(after, persist = false)
        if (!defaultPriorityDone) {
            SettingsStore.setBoolean(context, SettingsStore.KEY_JIOSAAVN_PROVIDER, true)
        }
        if (after != stored || !defaultPriorityDone) {
            prefs.edit()
                .putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), after))
                .putBoolean(KEY_DEFAULT_PRIORITY_V2, true)
                .apply()
        }
    }

    /**
     * Built-in seeding and one-time source migrations, kept pure for tests.
     *
     * Default priority order is Hi-Res Lossless (1st), JioSaavn (2nd), and
     * YouTube Music (3rd), with built-in Tidal placed 4th and off by default.
     * Once [KEY_DEFAULT_PRIORITY_V2] is recorded, manual user ordering and
     * toggles are preserved across subsequent launches.
     */
    internal fun sourcesForInit(
        stored: List<SourceConfig>,
        forceDefaultPriority: Boolean,
    ): List<SourceConfig> {
        // Seeded rather than persisted-on-first-write, so existing installs
        // receive newly added core providers in the current default priority.
        val retained = stored.filterNot { it.kind == SourceKind.MODULE }
        val seeded = retained + BUILT_IN_KINDS
            .filter { kind -> retained.none { it.kind == kind } }
            .map { kind ->
                SourceConfig(
                    kind = kind,
                    id = if (kind == SourceKind.TIDAL) DEFAULT_TIDAL_SOURCE_ID else UUID.randomUUID().toString(),
                    label = if (kind == SourceKind.TIDAL) TIDAL_DISPLAY_NAME else "",
                    baseUrl = if (kind == SourceKind.TIDAL) TidalInstances.BUNDLED.first().url else "",
                    enabled = kind != SourceKind.TIDAL,
                )
            }

        val updated = if (stored.isEmpty() || forceDefaultPriority) {
            prioritizeDefaultOrder(
                seeded.map { config ->
                    when {
                        config.kind == SourceKind.HIRES || config.kind == SourceKind.JIOSAAVN || config.kind == SourceKind.YOUTUBE ->
                            config.copy(enabled = true)
                        config.kind == SourceKind.TIDAL && config.id == DEFAULT_TIDAL_SOURCE_ID ->
                            config.copy(enabled = false)
                        else -> config
                    }
                },
            )
        } else {
            seeded
        }

        return ensureYoutubeEnabled(updated)
    }

    /** Default priority order: 1st Hi-Res Lossless, 2nd JioSaavn, 3rd YouTube Music, then addons/Tidal. */
    private fun prioritizeDefaultOrder(configs: List<SourceConfig>): List<SourceConfig> {
        val hiRes = configs.firstOrNull { it.kind == SourceKind.HIRES }
        val jioSaavn = configs.firstOrNull { it.kind == SourceKind.JIOSAAVN }
        val youtube = configs.firstOrNull { it.kind == SourceKind.YOUTUBE }
        val defaultTidal = configs.firstOrNull { it.kind == SourceKind.TIDAL && it.id == DEFAULT_TIDAL_SOURCE_ID }
            ?: configs.firstOrNull { it.kind == SourceKind.TIDAL }
        val primary = listOfNotNull(hiRes, jioSaavn, youtube)
        val primaryAndTidalIds = (primary + listOfNotNull(defaultTidal)).mapTo(HashSet()) { it.id }
        val customExtras = configs.filterNot { it.id in primaryAndTidalIds }
        return primary + customExtras + listOfNotNull(defaultTidal)
    }

    /** YouTube Music is the required last-resort catalogue provider. */
    internal fun ensureYoutubeEnabled(configs: List<SourceConfig>): List<SourceConfig> =
        configs.map { config ->
            if (config.kind == SourceKind.YOUTUBE && !config.enabled) config.copy(enabled = true)
            else config
        }

    /**
     * Decodes a stored source list one entry at a time rather than as a
     * single list, so one entry naming a kind this build no longer has —
     * left over from before a kind was retired — doesn't take every other
     * entry down with it. A strict `List<SourceConfig>` decode fails whole:
     * one bad enum value and the user's real, working module config is
     * silently gone along with it.
     */
    private fun decodeStored(raw: String): List<SourceConfig> {
        val elements = runCatching { json.parseToJsonElement(raw).jsonArray }
            .getOrElse { return emptyList() }
        return elements.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement(SourceConfig.serializer(), element) }
                .onFailure { TrackLog.w(TAG, "dropping unreadable stored source: ${it.message}") }
                .getOrNull()
        }
    }

    /**
     * Enabled sources in their saved priority order.
     *
     * The user's standing choice and nothing else. Both playback and downloads
     * start here, so disabling JioSaavn or an addon excludes it from both. A
     * stream is budgeted further by [activeForPlayback]; downloads deliberately
     * apply no connection-quality ceiling — see [SourceResolver.forDownload].
     */
    fun active(): List<MusicSource> =
        enabledConfigs(configs.value)
            .mapNotNull { instances[it.id] }

    /**
     * [active], minus the addons whose manifest said `allowDownloads: 0`. A
     * download walks this instead, so the next source in line serves it.
     */
    fun activeForDownload(): List<MusicSource> =
        active().filter { config(it.configId)?.allowDownloads != false }

    /**
     * Records what an addon's manifest said about downloads and lossless
     * output, if it changed.
     *
     * Does not rebuild the source the way an edit does — see [configuredBy] —
     * because nothing about where it points has changed, and this is called
     * from inside that source's own requests.
     */
    fun updatePolicy(configId: String, allowDownloads: Boolean, checkValidLossless: Boolean) {
        val current = config(configId) ?: return
        if (current.allowDownloads == allowDownloads && current.checkValidLossless == checkValidLossless) return
        TrackLog.d(
            TAG,
            "${current.displayName}: manifest now says allowDownloads=$allowDownloads " +
                "checkValidLossless=$checkValidLossless",
        )
        publish(
            configs.value.map {
                if (it.id == configId) it.copy(allowDownloads = allowDownloads, checkValidLossless = checkValidLossless) else it
            },
        )
    }

    /** The common eligibility gate used by playback and download source walks. */
    internal fun enabledConfigs(configs: List<SourceConfig>): List<SourceConfig> =
        configs.filter { it.enabled && it.isComplete }

    /**
     * [active], minus the sources the ceiling on the connection in hand does
     * not pay for — see [AudioQuality.permits].
     *
     * Every path that starts or plans a *stream* asks this rather than
     * [active], so the Wi-Fi and mobile-data rungs stay two independent
     * answers to "what does this minute cost" and switching networks switches
     * between them. Downloads deliberately keep asking [active]: what a saved
     * file is worth is [DownloadQuality][com.darkxvenom.itune.data.settings.DownloadQuality]'s
     * question, and when it may be fetched is
     * [AppSettings.wifiOnlyDownloads][com.darkxvenom.itune.data.settings.AppSettings.wifiOnlyDownloads]'s.
     */
    fun activeForPlayback(): List<MusicSource> {
        return active()
    }

    fun instance(configId: String): MusicSource? = instances[configId]

    fun config(configId: String): SourceConfig? = configs.value.firstOrNull { it.id == configId }

    /**
     * Drops completed addon track answers for an explicit quality retry.
     *
     * Empty responses are normally legitimate and cached, but an addon whose
     * upstream was temporarily down can express that outage as HTTP 200 with
     * no rows. The listener pressing "Upgrade quality" is an explicit request
     * to ask again now, not to repeat that cached answer or a previously issued
     * stream URL. In-flight calls stay shared so a quick second press cannot
     * duplicate work already on the wire.
     */
    fun clearCompletedAddonTrackCalls() {
        instances.values
            .filterIsInstance<AddonSource>()
            .forEach(AddonSource::clearCompletedTrackCalls)
    }

    // ── Editing ─────────────────────────────────────────────────────────

    fun add(config: SourceConfig) = publish(configs.value + config.tidied())

    fun update(config: SourceConfig) =
        config.tidied().let { tidied ->
            publish(configs.value.map { if (it.id == tidied.id) tidied else it })
        }

    /**
     * The config as it should be stored, rather than as it was typed.
     *
     * Only addons have anything to tidy, and only their URL: the two forms
     * people paste — the addon's root and its `manifest.json` — address the
     * same server, and storing them as typed makes two configs that behave
     * identically look different on screen and compare unequal in
     * [configuredBy], which would rebuild a warm source over a cosmetic edit.
     * Normalising here rather than in the editor keeps it true for every caller
     * and not just the one with a text field.
     */
    private fun SourceConfig.tidied(): SourceConfig =
        if (kind == SourceKind.ADDON) copy(baseUrl = AddonClient.normalizeBase(baseUrl)) else this

    fun remove(configId: String) {
        val target = config(configId) ?: return
        if (target.kind in BUILT_IN_KINDS &&
            (target.kind != SourceKind.TIDAL || target.id == DEFAULT_TIDAL_SOURCE_ID)
        ) return
        publish(configs.value.filterNot { it.id == configId })
    }

    /**
     * Turns one source on or off.
     */
    fun setEnabled(configId: String, enabled: Boolean) {
        publish(configs.value.map { if (it.id == configId) it.copy(enabled = enabled) else it })
    }

    /**
     * Puts the addons in [orderedIds], which is the order they will be asked in.
     *
     * The stored list *is* the priority order and needs no rank field to carry
     * it: [active] sorts by [SourceKind.ordinal] and Kotlin's sort is stable,
     * so two sources of the same kind keep the order they are held in here.
     * Writing a rank alongside would be a second source of truth for a fact the
     * list already states, and the two would drift the first time one was
     * written without the other.
     *
     * Ids that name nothing are dropped and addons the caller forgot to mention
     * are appended, so a list that has moved on since the drag started — an
     * addon removed on another screen, say — reorders what it can rather than
     * deleting the rest. Everything that is not an addon keeps its place, since
     * its rank is decided by its kind and is not the user's to set.
     */

    fun reorderAll(orderedIds: List<String>) {
        val current = configs.value
        val byId = current.associateBy { it.id }
        val moved = orderedIds.mapNotNull(byId::get)
        val missed = current.filterNot { config -> moved.any { it.id == config.id } }
        publish(moved + missed)
    }

    fun restoreDefaults() {
        publish(sourcesForInit(configs.value, forceDefaultPriority = true))
    }

    fun reorderAddons(orderedIds: List<String>) {
        val addons = configs.value.filter { it.kind.isUserAdded }
        if (addons.size < 2) return
        val byId = addons.associateBy { it.id }
        val moved = orderedIds.mapNotNull(byId::get)
        val missed = addons.filterNot { config -> moved.any { it.id == config.id } }
        val reordered = moved + missed
        if (reordered.map { it.id } == addons.map { it.id }) return
        publish(reordered + configs.value.filterNot { it.kind.isUserAdded })
    }

    private fun publish(next: List<SourceConfig>, persist: Boolean = true) {
        val normalized = ensureYoutubeEnabled(next)
        configs.value = normalized
        // Rebuilt against the previous map so that an untouched source keeps
        // the instance it already had, rather than being replaced by an
        // identical-but-cold one every time an unrelated row is toggled.
        val previous = instances
        instances = normalized.associate { config ->
            val existing = previous[config.id]?.takeIf { it.configuredBy(config) }
            config.id to (existing ?: build(config))
        }
        // Whatever the rebuild above left behind, told so. An addon that was
        // edited or removed is holding a manifest, a set of search answers and
        // a handful of stream URLs that all describe the server it used to
        // point at, and its client's own scope keeps them alive whether or not
        // anything still references the source. Serving one of those afterwards
        // would be answering a question about the old address with the new one
        // selected.
        previous.values.filterNot { it in instances.values }
            .filterIsInstance<AddonSource>()
            .forEach { it.release() }
        if (persist && ::prefs.isInitialized) {
            prefs.edit()
                .putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), normalized))
                .apply()
        }
    }

    /**
     * Works out what is at [url] and returns a config that speaks to it, or a
     * refusal saying what was found instead.
     *
     * This is what makes the editor accept "any JSON" rather than one shape.
     * The kind is *detected* rather than chosen up front: pasting an addon's
     * root, an addon's `manifest.json`, or a module index all end here, and
     * which [MusicSource] gets built is decided by what the server actually
     * returned. Anything recognised but unplayable — an extension registry, a
     * manifest that cannot stream — comes back as a failure carrying a line
     * written for the person reading it.
     *
     * [existing] is carried through so editing a saved source keeps its id and
     * its on/off state; a new source gets a fresh config.
     */
    suspend fun identify(url: String, existing: SourceConfig? = null): Result<SourceConfig> {
        // Tidal first: its root answers a version document no other format
        // shapes, and the probe is one cheap GET. Anything else falls through
        // to the addon/module detection untouched.
        TidalApi.probeBestEffort(url)?.let { version ->
            val base = TidalApi.normalize(url) ?: url.trim().trimEnd('/')
            val host = runCatching { android.net.Uri.parse(base).host }.getOrNull()
            return Result.success(
                (existing ?: SourceConfig(kind = SourceKind.TIDAL)).copy(
                    kind = SourceKind.TIDAL,
                    baseUrl = base,
                    label = existing?.label.orEmpty().ifBlank {
                        host?.takeIf { it.isNotBlank() } ?: SourceKind.TIDAL.label
                    },
                ),
            )
        }
        val detected = SourceFormats.identify(url).getOrElse { return Result.failure(it) }
        return when (detected) {
            is DetectedFormat.Addon -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.ADDON)).copy(
                    kind = SourceKind.ADDON,
                    baseUrl = detected.baseUrl,
                    label = detected.manifest.displayName,
                    allowDownloads = detected.manifest.downloadsAllowed,
                    checkValidLossless = detected.manifest.requiresLosslessOutput,
                ),
            )
            is DetectedFormat.ModuleIndex -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.CUSTOM_MODULE)).copy(
                    kind = SourceKind.CUSTOM_MODULE,
                    // The index URL itself, not a base: a module index is the
                    // document, where an addon's manifest only points at one.
                    baseUrl = detected.url,
                    label = existing?.label.orEmpty(),
                ),
            )
            is DetectedFormat.Unsupported -> Result.failure(AddonException(detected.reason))
        }
    }

    /**
     * The already-configured source pointing at [url], if there is one.
     *
     * Compared after [identify] has run rather than on the raw text, which is
     * what makes this catch the cases worth catching: an addon's root and its
     * `manifest.json` are the same server typed two ways, and both normalise to
     * one base before they reach here. A trailing slash, a `MANIFEST.JSON`, and
     * a host in a different case are all the same source too.
     *
     * [exceptId] is the source being edited, which is not its own duplicate —
     * without it, saving an existing addon without touching its URL would
     * refuse itself.
     */
    fun duplicateOf(url: String, exceptId: String? = null): SourceConfig? {
        val wanted = canonicalUrl(url)
        if (wanted.isEmpty()) return null
        return configs.value.firstOrNull { it.id != exceptId && canonicalUrl(it.baseUrl) == wanted }
    }

    /**
     * A URL reduced to the form two spellings of the same address share.
     *
     * Scheme and host are lowercased because they are case-insensitive; the
     * path deliberately is not, because on this protocol the path can carry a
     * user's token and two tokens differing only in case are two different
     * credentials. Falls back to the trimmed text when the URL will not parse,
     * so a malformed entry still compares equal to itself.
     */
    private fun canonicalUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        val path = parsed.encodedPath.trimEnd('/')
        val query = parsed.encodedQuery?.let { "?$it" }.orEmpty()
        return "${parsed.scheme}://${parsed.host}${if (parsed.port != defaultPort(parsed.scheme)) ":${parsed.port}" else ""}$path$query"
    }

    private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

    /**
     * Health-checks a config that hasn't been saved — what the editor's Test
     * button asks.
     *
     * Built fresh and thrown away rather than routed through [instances],
     * which hold the *stored* config: testing one of those would report on the
     * old address, which is precisely the state the user is in the middle of
     * correcting.
     */
    suspend fun probeCandidate(config: SourceConfig): SourceHealth = build(config).health()

    private fun build(config: SourceConfig): MusicSource = when (config.kind) {
        SourceKind.ADDON -> AddonSource(config)
        // Same protocol, same implementation — the kinds differ only in rank.
        SourceKind.CUSTOM_MODULE -> ModuleSource(config)
        SourceKind.MODULE -> ModuleSource(config)
        SourceKind.JIOSAAVN -> JioSaavnSource(config)
        SourceKind.TIDAL -> TidalSource(config)
        SourceKind.HIRES -> HiresDirectSource(config)
        SourceKind.YOUTUBE -> YouTubeSource(config)
    }

    /**
     * Whether an already-built instance still matches its stored config —
     * false after an edit that changes where it points, which is exactly when
     * the warm instance must be thrown away. The manifest switches are left
     * out: they change no address, and a source reads them live from here.
     */
    private fun MusicSource.configuredBy(config: SourceConfig): Boolean =
        this is ConfigBacked && this.config.withPolicyOf(config) == config

    /** Implemented by sources that carry their [SourceConfig], so [publish] can tell a real edit from a no-op. */
    internal interface ConfigBacked {
        val config: SourceConfig
    }

    // ── Track identity ──────────────────────────────────────────────────

    /**
     * A source-backed track's id, as it travels through the queue.
     *
     * Packed into the existing [Song.videoId][com.darkxvenom.itune.data.model.Song.videoId]
     * rather than added beside it: that field is the app's media id everywhere —
     * the queue, the notification, the history, the like state — and a second
     * identity field would have to be threaded through every one of them, with
     * each place that forgot silently falling back to treating the track as
     * YouTube's.
     */
    fun trackKey(configId: String, trackId: String) = "$PREFIX$configId$SEPARATOR$trackId"

    /** The `(configId, trackId)` inside a [trackKey], or null if this is an ordinary YouTube id. */
    fun parseTrackKey(key: String): Pair<String, String>? = SourceTrackKeys.parse(key)

    /** The playback URI for a source-backed track; [PlaybackService] resolves it at open time. */
    fun trackUri(configId: String, trackId: String): String =
        Uri.Builder()
            .scheme("itune")
            .authority("source")
            .appendQueryParameter("s", configId)
            .appendQueryParameter("t", trackId)
            .build()
            .toString()

    private val BUILT_IN_KINDS = listOf(SourceKind.HIRES, SourceKind.JIOSAAVN, SourceKind.YOUTUBE, SourceKind.TIDAL)

    private const val DEFAULT_TIDAL_SOURCE_ID = "builtin-tidal"

    /** The branded name of the sealed lossless source. */
    const val TIDAL_DISPLAY_NAME = "Tidal Hi-Fi"

    /** The branded name of the community Hi-Res source. */
    const val HIRES_DISPLAY_NAME = "Hi-Res Lossless"

    private const val KEY_SOURCES = "sources"
    /** One-shot migration setting default priority to 1st Hi-Res, 2nd JioSaavn, 3rd YouTube. */
    private const val KEY_DEFAULT_PRIORITY_V2 = "default_priority_hires_saavn_yt_v2"
    private const val PREFIX = "src:"
    private const val SEPARATOR = "::"
}
