/* Internet-radio playback adapted from iTune's GPL-3.0 radio feature. */
package app.it.fast4x.rimusic.radio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.core.net.toUri
import app.kreate.android.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale

@UnstableApi
object OnlineRadioController : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(OnlineRadioUiState())
    val state: StateFlow<OnlineRadioUiState> = mutableState.asStateFlow()

    private var appContext: Context? = null
    private var player: Player? = null
    private var requestPlay: (() -> Unit)? = null
    private var catalogJob: Job? = null
    private var searchJob: Job? = null
    private var generation = 0
    private var triedFallback = false

    /** Bind radio UI state to Cubic's MediaSession player; radio never owns a second player. */
    fun bindPlayer(target: Player?, onPlay: (() -> Unit)? = null) {
        requestPlay = onPlay
        if (player === target) {
            syncFromPlayer()
            return
        }
        player?.removeListener(this)
        player = target
        target?.addListener(this)
        syncFromPlayer()
    }

    private fun syncFromPlayer() {
        val target = player ?: return
        val item = target.currentMediaItem
        val station = stationForMediaId(item?.mediaId)
        mutableState.value = mutableState.value.copy(
            currentStation = station,
            isPlaying = station != null && target.isPlaying,
            isBuffering = station != null && target.playbackState == Player.STATE_BUFFERING,
            liveMetadataTitle = null,
            streamError = null,
        )
    }

    private fun stationForMediaId(mediaId: String?): OnlineRadioStation? {
        val uuid = mediaId?.takeIf { it.startsWith(RADIO_MEDIA_ID_PREFIX) }
            ?.removePrefix(RADIO_MEDIA_ID_PREFIX)
            ?: return null
        val current = mutableState.value
        return (current.queue + current.favorites + current.stations + current.searchResults)
            .firstOrNull { it.uuid == uuid }
    }

    fun ensureInitialized(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val favorites = OnlineRadioRepository.loadFavorites(app)
        val savedCountry = OnlineRadioRepository.savedCountry(app)
        mutableState.value = mutableState.value.copy(
            selectedCountry = savedCountry,
            selectedCity = OnlineRadioRepository.savedCity(app),
            favorites = favorites,
            favoriteIds = favorites.mapTo(mutableSetOf()) { it.uuid },
        )
    }

    fun loadCatalog(forceRefresh: Boolean = false) {
        if (appContext == null) return
        val current = mutableState.value
        if (!forceRefresh && current.countries.isNotEmpty() && current.stations.isNotEmpty()) return
        catalogJob?.cancel()
        searchJob?.cancel()
        val requestGeneration = ++generation
        mutableState.value = current.copy(loadingCountries = true, loadingStations = true, searching = false, errorMessage = null)
        catalogJob = scope.launch {
            try {
                val countries = OnlineRadioRepository.countries()
                if (requestGeneration != generation) return@launch
                if (countries.isEmpty()) {
                    mutableState.value = mutableState.value.copy(
                        loadingCountries = false,
                        loadingStations = false,
                        errorMessage = "Could not load radio countries. Check your connection and retry.",
                    )
                    return@launch
                }
                val saved = OnlineRadioRepository.savedCountry(appContext!!)
                val localeCode = Locale.getDefault().country.uppercase(Locale.ROOT)
                val country = countries.firstOrNull { it.code == saved?.code }
                    ?: countries.firstOrNull { it.code == localeCode }
                    ?: countries.first()
                if (saved == null || saved.code != country.code) OnlineRadioRepository.saveCountry(appContext!!, country)
                mutableState.value = mutableState.value.copy(countries = countries, selectedCountry = country, loadingCountries = false)
                loadRegion(country, if (saved?.code == country.code) OnlineRadioRepository.savedCity(appContext!!) else RADIO_ALL_CITIES, requestGeneration)
            } catch (error: Exception) {
                if (requestGeneration == generation) mutableState.value = mutableState.value.copy(
                    loadingCountries = false,
                    loadingStations = false,
                    errorMessage = error.message ?: "Could not load radio stations.",
                )
            }
        }
    }

    fun refresh() = loadCatalog(forceRefresh = true)

    fun selectCountry(country: RadioCountryOption) {
        val context = appContext ?: return
        OnlineRadioRepository.saveCountry(context, country)
        OnlineRadioRepository.saveCity(context, RADIO_ALL_CITIES)
        val token = ++generation
        searchJob?.cancel()
        mutableState.value = mutableState.value.copy(
            selectedCountry = country,
            selectedCity = RADIO_ALL_CITIES,
            stations = emptyList(),
            cities = listOf(RadioCityOption(RADIO_ALL_CITIES, country.stationCount)),
            searchQuery = "",
            searchResults = emptyList(),
            searching = false,
            loadingCities = true,
            loadingStations = true,
            errorMessage = null,
        )
        catalogJob?.cancel()
        catalogJob = scope.launch { loadRegion(country, RADIO_ALL_CITIES, token) }
    }

    fun selectCity(city: String) {
        val country = mutableState.value.selectedCountry ?: return
        val normalized = city.ifBlank { RADIO_ALL_CITIES }
        appContext?.let { OnlineRadioRepository.saveCity(it, normalized) }
        val token = ++generation
        searchJob?.cancel()
        mutableState.value = mutableState.value.copy(
            selectedCity = normalized,
            stations = emptyList(),
            searchQuery = "",
            searchResults = emptyList(),
            searching = false,
            loadingStations = true,
            loadingMore = false,
            hasMore = false,
            nextOffset = 0,
            errorMessage = null,
        )
        catalogJob?.cancel()
        catalogJob = scope.launch { loadStationPage(country, normalized, 0, token, replace = true) }
    }

    private suspend fun loadRegion(country: RadioCountryOption, city: String, token: Int) {
        try {
            val cities = OnlineRadioRepository.cities(country)
            if (token != generation) return
            val validCity = if (city == RADIO_ALL_CITIES || cities.any { it.name == city }) city else RADIO_ALL_CITIES
            mutableState.value = mutableState.value.copy(cities = cities, selectedCity = validCity, loadingCities = false)
            if (validCity != city) appContext?.let { OnlineRadioRepository.saveCity(it, validCity) }
            loadStationPage(country, validCity, 0, token, replace = true)
        } catch (error: Exception) {
            if (token == generation) mutableState.value = mutableState.value.copy(
                loadingCities = false,
                loadingStations = false,
                errorMessage = error.message ?: "Could not load this region's stations.",
            )
        }
    }

    private suspend fun loadStationPage(country: RadioCountryOption, city: String, offset: Int, token: Int, replace: Boolean) {
        try {
            val page = OnlineRadioRepository.stationPage(country, city, offset)
            if (token != generation) return
            val latest = mutableState.value
            val stations = if (replace) page.stations else (latest.stations + page.stations).distinctBy { it.uuid }
            mutableState.value = latest.copy(
                stations = stations,
                loadingStations = false,
                loadingMore = false,
                hasMore = page.hasMore,
                nextOffset = offset + page.rawCount,
                errorMessage = if (stations.isEmpty()) "No stations found for this region." else null,
            )
            mutableState.value.searchQuery.takeIf { it.isNotBlank() }?.let(::updateSearch)
        } catch (error: Exception) {
            if (token == generation) mutableState.value = mutableState.value.copy(
                loadingStations = false,
                loadingMore = false,
                errorMessage = error.message ?: "Could not load stations.",
            )
        }
    }

    fun loadMore() {
        val current = mutableState.value
        val country = current.selectedCountry ?: return
        if (current.loadingStations || current.loadingMore || !current.hasMore || current.searchQuery.isNotBlank()) return
        val token = generation
        val offset = current.nextOffset
        mutableState.value = current.copy(loadingMore = true)
        catalogJob?.cancel()
        catalogJob = scope.launch { loadStationPage(country, current.selectedCity, offset, token, replace = false) }
    }

    fun updateSearch(query: String) {
        searchJob?.cancel()
        val clean = query.trim()
        val current = mutableState.value
        val local = if (clean.isBlank()) emptyList() else (current.stations + current.favorites)
            .distinctBy { it.uuid }
            .filter { it.name.contains(clean, true) || it.tags.any { tag -> tag.contains(clean, true) } }
        mutableState.value = current.copy(searchQuery = query, searchResults = local, searching = clean.isNotBlank())
        if (clean.isBlank()) return
        val country = current.selectedCountry
        if (country == null) {
            mutableState.value = mutableState.value.copy(searching = false)
            return
        }
        val city = current.selectedCity
        val token = generation
        searchJob = scope.launch {
            delay(350)
            val remote = runCatching { OnlineRadioRepository.search(country, city, clean) }.getOrDefault(emptyList())
            if (token != generation || mutableState.value.searchQuery.trim() != clean) return@launch
            mutableState.value = mutableState.value.copy(
                searchResults = (local + remote).distinctBy { it.uuid },
                searching = false,
            )
        }
    }

    fun toggleFavorite(station: OnlineRadioStation) {
        val updated = mutableState.value.favorites.toMutableList()
        if (station.uuid in mutableState.value.favoriteIds) updated.removeAll { it.uuid == station.uuid }
        else updated.add(0, station)
        val distinct = updated.distinctBy { it.uuid }
        appContext?.let { OnlineRadioRepository.saveFavorites(it, distinct) }
        mutableState.value = mutableState.value.copy(favorites = distinct, favoriteIds = distinct.mapTo(mutableSetOf()) { it.uuid })
    }

    fun playStation(station: OnlineRadioStation, queue: List<OnlineRadioStation>) {
        val target = player
        if (target == null) {
            mutableState.value = mutableState.value.copy(
                isBuffering = false,
                streamError = "The Cubic player is not ready yet. Try again in a moment.",
            )
            return
        }
        val actualQueue = (queue.ifEmpty { listOf(station) } + station).distinctBy { it.uuid }
        mutableState.value = mutableState.value.copy(
            currentStation = station,
            queue = actualQueue,
            streamError = null,
            liveMetadataTitle = null,
            isBuffering = true,
        )
        triedFallback = false
        runCatching {
            val items = actualQueue.map(::stationMediaItem)
            val selectedIndex = actualQueue.indexOfFirst { it.uuid == station.uuid }.coerceAtLeast(0)
            target.setMediaItems(items, selectedIndex, 0L)
            target.prepare()
            requestPlay?.invoke() ?: target.play()
        }.onFailure { error ->
            Timber.e(error, "Online radio could not start station=%s", station.uuid)
            mutableState.value = mutableState.value.copy(isBuffering = false, streamError = error.message ?: "Could not start this stream.")
        }
    }

    private fun stationMediaItem(station: OnlineRadioStation, url: String = station.streamUrl): MediaItem {
        val mediaId = "$RADIO_MEDIA_ID_PREFIX${station.uuid}"
        val artworkUri = station.faviconUrl?.toUri()
            ?: appContext?.let { "android.resource://${it.packageName}/${R.drawable.online_radio_artwork}".toUri() }
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(station.locationLabel)
            .setSubtitle("LIVE • ${station.locationLabel}")
            .setArtworkUri(artworkUri)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(url)
            .setMediaMetadata(metadata)
            .apply {
                if (station.isHls || url.contains(".m3u8", ignoreCase = true)) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .build()
    }

    fun togglePlayback() {
        val target = player ?: return
        if (target.isPlaying) target.pause() else if (mutableState.value.currentStation != null) {
            requestPlay?.invoke() ?: target.play()
        }
    }

    fun skipNext() = moveInQueue(1)
    fun skipPrevious() = moveInQueue(-1)

    private fun moveInQueue(delta: Int) {
        val current = mutableState.value
        val target = player ?: return
        if (current.queue.isEmpty() || !target.currentMediaItem?.mediaId.orEmpty().startsWith(RADIO_MEDIA_ID_PREFIX)) return
        val index = current.queue.indexOfFirst { it.uuid == current.currentStation?.uuid }.coerceAtLeast(0)
        val station = current.queue[(index + delta + current.queue.size) % current.queue.size]
        val stationIndex = current.queue.indexOfFirst { it.uuid == station.uuid }.coerceAtLeast(0)
        target.seekTo(stationIndex, 0L)
        target.prepare()
        requestPlay?.invoke() ?: target.play()
    }

    fun closeSession() {
        val target = player
        if (target?.currentMediaItem?.mediaId?.startsWith(RADIO_MEDIA_ID_PREFIX) == true) {
            runCatching {
                target.stop()
                target.clearMediaItems()
            }
        }
        mutableState.value = mutableState.value.copy(
            currentStation = null,
            queue = emptyList(),
            isPlaying = false,
            isBuffering = false,
            liveMetadataTitle = null,
            streamError = null,
        )
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        val isRadio = player?.currentMediaItem?.mediaId.orEmpty().startsWith(RADIO_MEDIA_ID_PREFIX)
        mutableState.value = mutableState.value.copy(
            isPlaying = isRadio && isPlaying,
            isBuffering = if (!isRadio || isPlaying) false else mutableState.value.isBuffering,
        )
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        val isRadio = player?.currentMediaItem?.mediaId.orEmpty().startsWith(RADIO_MEDIA_ID_PREFIX)
        mutableState.value = mutableState.value.copy(isBuffering = isRadio && playbackState == Player.STATE_BUFFERING)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val station = stationForMediaId(mediaItem?.mediaId)
        if (station == null) {
            mutableState.value = mutableState.value.copy(currentStation = null, queue = emptyList(), isPlaying = false, isBuffering = false, liveMetadataTitle = null, streamError = null)
            return
        }
        triedFallback = false
        mutableState.value = mutableState.value.copy(currentStation = station, liveMetadataTitle = null, streamError = null, isBuffering = player?.playbackState == Player.STATE_BUFFERING)
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
        if (player?.currentMediaItem?.mediaId.orEmpty().startsWith(RADIO_MEDIA_ID_PREFIX).not()) return
        val title = mediaMetadata.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        mutableState.value = mutableState.value.copy(liveMetadataTitle = title)
    }

    override fun onPlayerError(error: PlaybackException) {
        if (player?.currentMediaItem?.mediaId.orEmpty().startsWith(RADIO_MEDIA_ID_PREFIX).not()) return
        val station = mutableState.value.currentStation
        val target = player
        if (!triedFallback && station?.fallbackUrl?.startsWith("http") == true &&
            target?.currentMediaItem?.mediaId == "$RADIO_MEDIA_ID_PREFIX${station.uuid}" &&
            target.currentMediaItem?.localConfiguration?.uri?.toString() == station.streamUrl
        ) {
            triedFallback = true
            val index = target.currentMediaItemIndex
            if (index >= 0) {
                Timber.w(error, "Online radio primary stream failed station=%s; trying fallback", station.uuid)
                runCatching {
                    target.replaceMediaItem(index, stationMediaItem(station, station.fallbackUrl))
                    target.prepare()
                    requestPlay?.invoke() ?: target.play()
                }.onFailure { fallbackError ->
                    Timber.e(fallbackError, "Online radio fallback could not start station=%s", station.uuid)
                    mutableState.value = mutableState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        streamError = fallbackError.message ?: "This station's stream is unavailable.",
                    )
                }
            }
        } else {
            Timber.e(error, "Online radio stream unavailable station=%s", station?.uuid)
            mutableState.value = mutableState.value.copy(isPlaying = false, isBuffering = false, streamError = error.message ?: "This station's stream is unavailable.")
        }
    }
}
