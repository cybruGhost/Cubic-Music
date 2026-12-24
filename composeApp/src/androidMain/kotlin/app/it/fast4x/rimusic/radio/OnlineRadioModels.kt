/*
 * Internet-radio catalog adapted from iTune's GPL-3.0 radio feature.
 * Original project credits: DxV Studio, AirBeats, and Dark.
 */
package app.it.fast4x.rimusic.radio

import androidx.compose.runtime.Immutable

const val RADIO_ALL_CITIES = "All Cities / Regions"
const val RADIO_PAGE_SIZE = 80
const val RADIO_MEDIA_ID_PREFIX = "cubic-online-radio:"

@Immutable
data class RadioCountryOption(
    val code: String,
    val name: String,
    val apiName: String,
    val stationCount: Int,
)

@Immutable
data class RadioCityOption(val name: String, val stationCount: Int)

@Immutable
data class OnlineRadioStation(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val fallbackUrl: String = "",
    val homepage: String = "",
    val faviconUrl: String? = null,
    val countryCode: String = "",
    val countryName: String = "",
    val cityState: String = "",
    val language: String = "",
    val tags: List<String> = emptyList(),
    val codec: String = "",
    val bitrateKbps: Int = 0,
    val votes: Int = 0,
    val isHls: Boolean = false,
) {
    val locationLabel: String
        get() = listOf(cityState, countryName).filter(String::isNotBlank).distinct().joinToString(", ")
            .ifBlank { countryCode.ifBlank { "Internet radio" } }

    val detailsLabel: String
        get() = listOf(
            locationLabel,
            tags.take(2).joinToString(" • ").takeIf(String::isNotBlank),
            listOfNotNull(codec.takeIf(String::isNotBlank), bitrateKbps.takeIf { it > 0 }?.let { "${it}k" })
                .joinToString(" ").takeIf(String::isNotBlank),
        ).filterNotNull().joinToString(" • ")
}

@Immutable
data class OnlineRadioUiState(
    val countries: List<RadioCountryOption> = emptyList(),
    val selectedCountry: RadioCountryOption? = null,
    val cities: List<RadioCityOption> = listOf(RadioCityOption(RADIO_ALL_CITIES, 0)),
    val selectedCity: String = RADIO_ALL_CITIES,
    val stations: List<OnlineRadioStation> = emptyList(),
    val favorites: List<OnlineRadioStation> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val searchQuery: String = "",
    val searchResults: List<OnlineRadioStation> = emptyList(),
    val loadingCountries: Boolean = false,
    val loadingCities: Boolean = false,
    val loadingStations: Boolean = false,
    val loadingMore: Boolean = false,
    val searching: Boolean = false,
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
    val currentStation: OnlineRadioStation? = null,
    val queue: List<OnlineRadioStation> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val liveMetadataTitle: String? = null,
    val errorMessage: String? = null,
    val streamError: String? = null,
)
