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
import android.util.Log
import com.darkxvenom.itune.backend.MusicCacheManager
import com.darkxvenom.itune.data.account.MultiAccountManager
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.data.timetravel.TimeTravelDatabaseHelper
import com.darkxvenom.itune.data.timetravel.TimeTravelRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

object WrapRepository {

    private const val TAG = "WrapRepository"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var preCachingAnthemId: String? = null

    @Volatile
    private var preloadJob: kotlinx.coroutines.Job? = null

    private val _wrapData = MutableStateFlow<YearWrapData?>(null)
    val wrapData: StateFlow<YearWrapData?> = _wrapData.asStateFlow()

    private val _storedYears = MutableStateFlow<List<Int>>(listOf(WrapReleaseSchedule.ACTIVE_WRAP_YEAR))
    val storedYears: StateFlow<List<Int>> = _storedYears.asStateFlow()

    private val _selectedTheme = MutableStateFlow(WrapThemePreset.CRIMSON_NOIR)
    val selectedTheme: StateFlow<WrapThemePreset> = _selectedTheme.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _orbRevealed = MutableStateFlow(false)
    val orbRevealed: StateFlow<Boolean> = _orbRevealed.asStateFlow()

    private val _archivedWraps = MutableStateFlow<List<YearWrapData>>(emptyList())
    val archivedWraps: StateFlow<List<YearWrapData>> = _archivedWraps.asStateFlow()

    fun ensureInit(context: Context) {
        val ctx = context.applicationContext
        if (appContext != null) return
        synchronized(this) {
            if (appContext != null) return
            appContext = ctx
            MultiAccountManager.init(ctx)
            _selectedTheme.value = WrapStorage.loadThemePreset(ctx)
            _orbRevealed.value = WrapStorage.hasOrbRevealedYear(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
            TimeTravelRepository.ensureInit(ctx)

            val accountId = MultiAccountManager.getActiveAccount()?.id
            scope.launch {
                MusicCacheManager.ensureInit(ctx)
                val cached = WrapStorage.loadWrap(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
                if (MultiAccountManager.getActiveAccount()?.id != accountId) return@launch
                if (cached != null) {
                    _wrapData.value = cached
                    WrapPreloader.warmCoilImages(ctx, cached)
                    delay(300)
                    if (MultiAccountManager.getActiveAccount()?.id != accountId) return@launch
                    preCacheAnthemIfNeeded(ctx, cached)
                    schedulePreloadAssets(ctx, cached)
                }
                _storedYears.value = (WrapStorage.listStoredYears(ctx) + WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
                    .distinct()
                    .sortedDescending()
                _archivedWraps.value = WrapStorage.loadArchivedWraps(ctx)
                refreshWrapInternal(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
            }
        }
    }

    /**
     * Resets in-memory Wrap state and reloads / recomputes exclusively for the newly active profile.
     */
    fun onAccountChanged(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        MultiAccountManager.init(ctx)
        preloadJob?.cancel()
        preloadJob = null
        preCachingAnthemId = null
        _selectedTheme.value = WrapStorage.loadThemePreset(ctx)
        _orbRevealed.value = WrapStorage.hasOrbRevealedYear(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
        val cached = WrapStorage.loadWrap(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
        _wrapData.value = cached
        _storedYears.value = (WrapStorage.listStoredYears(ctx) + WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
            .distinct()
            .sortedDescending()
        _archivedWraps.value = WrapStorage.loadArchivedWraps(ctx)
        TimeTravelRepository.ensureInit(ctx)
        val accountId = MultiAccountManager.getActiveAccount()?.id
        scope.launch {
            if (cached != null && !cached.isEmpty) {
                WrapPreloader.warmCoilImages(ctx, cached)
                preCacheAnthemIfNeeded(ctx, cached)
                schedulePreloadAssets(ctx, cached)
            }
            if (MultiAccountManager.getActiveAccount()?.id == accountId) {
                refreshWrapInternal(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
            }
        }
    }

    fun refreshWrap(context: Context? = appContext, year: Int = WrapReleaseSchedule.ACTIVE_WRAP_YEAR) {
        val ctx = (context ?: appContext)?.applicationContext ?: return
        appContext = ctx
        TimeTravelRepository.ensureInit(ctx)
        scope.launch {
            refreshWrapInternal(ctx, year)
        }
    }

    fun onPlaybackRecorded() {
        val ctx = appContext ?: return
        scope.launch {
            refreshWrapInternal(ctx, WrapReleaseSchedule.ACTIVE_WRAP_YEAR)
        }
    }

    private suspend fun refreshWrapInternal(ctx: Context, year: Int) {
        val targetAccountId = MultiAccountManager.getActiveAccount()?.id
        _isRefreshing.value = true
        try {
            val db = TimeTravelDatabaseHelper.getInstance(ctx)
            db.bootstrapExistingDataIfEmpty(ctx)
            val rawComputed = db.getYearWrapData(year)
            if (MultiAccountManager.getActiveAccount()?.id != targetAccountId) return
            val previous = if (year == WrapReleaseSchedule.ACTIVE_WRAP_YEAR) _wrapData.value else null
            val computed = WrapPreloader.carryForwardAssets(rawComputed, previous)
            WrapStorage.saveWrap(ctx, computed)
            if (year == WrapReleaseSchedule.ACTIVE_WRAP_YEAR) {
                _wrapData.value = computed
                preCacheAnthemIfNeeded(ctx, computed)
                schedulePreloadAssets(ctx, computed)
            }
            _storedYears.value = (WrapStorage.listStoredYears(ctx) + year).distinct().sortedDescending()
            _archivedWraps.value = WrapStorage.loadArchivedWraps(ctx)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compute and persist $year Wrap", e)
        } finally {
            _isRefreshing.value = false
        }
    }

    /**
     * Pre-caches the user's #1 most-played Wrap song ahead of time so opening Wrap starts
     * background playback immediately from local storage instead of waiting on stream resolution.
     */
    private fun preCacheAnthemIfNeeded(ctx: Context, wrap: YearWrapData) {
        if (!WrapReleaseSchedule.isWrapAvailable(wrap.year) || wrap.isEmpty) return
        if (SettingsStore.state.value.offlineMode) return
        val topSong = wrap.topSongs.firstOrNull() ?: return
        val track = topSong.toSong().toMusicTrack()
        if (track.id.isBlank()) return
        MusicCacheManager.ensureInit(ctx)
        if (MusicCacheManager.isTrackCached(track.id)) return
        if (preCachingAnthemId == track.id) return
        preCachingAnthemId = track.id
        MusicCacheManager.cacheTrackOnDemand(
            track = track,
            force = true,
            onComplete = { ok ->
                if (preCachingAnthemId == track.id) {
                    preCachingAnthemId = null
                }
                if (ok) {
                    Log.d(TAG, "Pre-cached ${wrap.year} Wrap anthem '${track.title}' for instant playback")
                }
            },
        )
    }

    fun warmForPresentation(context: Context, wrap: YearWrapData) {
        val ctx = context.applicationContext
        WrapPreloader.warmCoilImages(ctx, wrap)
        preCacheAnthemIfNeeded(ctx, wrap)
        schedulePreloadAssets(ctx, wrap)
    }

    private fun schedulePreloadAssets(ctx: Context, wrap: YearWrapData) {
        if (wrap.isEmpty) return
        if (preloadJob?.isActive == true) return
        val targetAccountId = MultiAccountManager.getActiveAccount()?.id
        preloadJob = scope.launch {
            runCatching {
                val enriched = WrapPreloader.preloadAll(ctx, wrap)
                if (MultiAccountManager.getActiveAccount()?.id != targetAccountId) return@launch
                val latest = _wrapData.value
                val finalData = if (latest != null && latest.year == enriched.year) {
                    WrapPreloader.carryForwardAssets(latest, enriched).copy(
                        listeningAge = enriched.listeningAge ?: latest.listeningAge,
                    )
                } else {
                    enriched
                }
                WrapStorage.saveWrap(ctx, finalData)
                if (finalData.year == WrapReleaseSchedule.ACTIVE_WRAP_YEAR &&
                    MultiAccountManager.getActiveAccount()?.id == targetAccountId
                ) {
                    _wrapData.value = finalData
                }
            }.onFailure { e ->
                Log.w(TAG, "Wrap asset preloading paused: ${e.message}")
            }
        }
    }

    fun setThemePreset(context: Context, preset: WrapThemePreset) {
        _selectedTheme.value = preset
        WrapStorage.saveThemePreset(context, preset)
    }

    fun shouldAutoOpenOnLaunch(context: Context): Boolean {
        val cal = Calendar.getInstance()
        val month1Based = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val year = WrapReleaseSchedule.ACTIVE_WRAP_YEAR
        if (!WrapReleaseSchedule.isAutoLaunchDate(month1Based, day)) return false
        if (WrapStorage.hasAutoShownYear(context, year)) return false
        return _wrapData.value?.isEmpty == false
    }

    fun markAutoShown(context: Context, year: Int = WrapReleaseSchedule.ACTIVE_WRAP_YEAR) {
        WrapStorage.markAutoShownYear(context, year)
    }

    fun markOrbRevealed(context: Context, year: Int = WrapReleaseSchedule.ACTIVE_WRAP_YEAR) {
        WrapStorage.markOrbRevealedYear(context, year)
        if (year == WrapReleaseSchedule.ACTIVE_WRAP_YEAR) {
            _orbRevealed.value = true
        }
        _archivedWraps.value = WrapStorage.loadArchivedWraps(context)
    }

    fun matchesWrapSearchQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase()
        if (q.length < 2) return false
        val keywords = listOf(
            "wrap", "wrapped", "wrape", "itune wrap", "2026 wrap", "my wrap",
            "replay", "recap", "time travel", "year in music", "2026",
        )
        return keywords.any { kw ->
            kw.contains(q) && q.length >= 3 || q.contains(kw)
        } || q == "2026"
    }
}
