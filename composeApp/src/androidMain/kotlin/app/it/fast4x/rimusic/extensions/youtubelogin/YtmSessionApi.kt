package app.it.fast4x.rimusic.extensions.youtubelogin

import app.cubic.android.core.network.NetworkQualityHelper
import app.cubic.android.core.network.enum.NetworkQuality
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.appRunningInBackground
import app.it.fast4x.rimusic.appVisibilityInBackground
import app.it.fast4x.rimusic.utils.SecureApiConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Request.Builder
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.TimeUnit

object YtmSessionApi {
    fun normalizeArtistBrowseId(artistId: String): String {
        val trimmed = artistId.trim()
        val unwrapped = trimmed.removePrefix("MPLA")
        return unwrapped.takeIf { it.startsWith("UC") } ?: trimmed
    }

    private val SESSION_ENDPOINT: String
        get() = SecureApiConfig.ytmSessionEndpoint
    private val SESSION_ORIGIN: String
        get() = SecureApiConfig.ytmSessionOrigin
    private const val SESSION_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36"
    private const val YTM_WEB_REMIX_VERSION = "1.20260707.12.00"
    private const val YTM_WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val activeCalls = Collections.synchronizedSet(mutableSetOf<Call>())
    private val visibilityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        visibilityScope.launch {
            appVisibilityInBackground.collect { isInBackground ->
                if (isInBackground) {
                    cancelActiveCalls()
                }
            }
        }
    }

    suspend fun fetchAccountInfo(cookies: String): Result<YtmAccountInfo> = withContext(Dispatchers.IO) {
        post("fetch", cookies) { json ->
            YtmAccountInfo(
                hasSession = json.optBoolean("hasSession", false),
                accountName = json.optString("accountName"),
                accountEmail = json.optString("accountEmail"),
                accountChannelHandle = json.optString("accountChannelHandle"),
                accountThumbnail = json.optString("accountThumbnail")
            )
        }
    }

    suspend fun listAccounts(cookies: String): Result<List<YtmLinkedAccount>> = withContext(Dispatchers.IO) {
        post("list_accounts", cookies) { json ->
            val accounts = json.optJSONArray("accounts") ?: JSONArray()
            List(accounts.length()) { index ->
                parseLinkedAccount(accounts.optJSONObject(index) ?: JSONObject())
            }.distinctBy { account ->
                listOf(
                    account.accountEmail.trim().lowercase(),
                    account.channelHandle.trim().lowercase(),
                    account.pageId.trim(),
                    account.accountName.trim().lowercase()
                ).joinToString("|")
            }
        }
    }

    suspend fun switchAccount(
        cookies: String,
        authUser: String,
        pageId: String?
    ): Result<YtmApiSession> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedCookies = YouTubeSessionStore.normalizeCookieString(cookies)
            require(normalizedCookies.isNotBlank()) { "No YouTube Music cookies found yet" }
            require(authUser.isNotBlank()) { "Missing authUser for selected account" }

            val body = JSONObject().put("cookies", normalizedCookies)

            val url = buildString {
                append(SESSION_ENDPOINT)
                append("?action=switch_account&authuser=").append(authUser.queryValue())
                if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
            }

            val request = Request.Builder()
                .url(url)
                .post(body.toString().toRequestBody(jsonMediaType))
                .sessionHeaders()
                .build()

            execute(request).use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(parseError(responseBody, response.code))
                }

                parseApiSession(parseResponseJson(responseBody, response.code), fallbackCookie = normalizedCookies)
            }
        }
    }

    suspend fun ensureScopedSession(session: YoutubeSession): YoutubeSession = withContext(Dispatchers.IO) {
        if (!YouTubeSessionStore.hasAuthCookies(session.cookie)) return@withContext session

        val accounts = listAccounts(session.cookie).getOrDefault(emptyList())
        val scopedAccount = accounts.firstOrNull { account ->
            session.authUser.isNotBlank() &&
                account.authUser == session.authUser &&
                account.pageId == session.pageId
        } ?: accounts.firstOrNull { it.isSelected }
            ?: return@withContext session

        if (scopedAccount.authUser == session.authUser && scopedAccount.pageId == session.pageId) {
            return@withContext session
        }

        val switched = scopedAccount.authUser
            .takeIf { it.isNotBlank() }
            ?.let { authUser ->
                switchAccount(
                    cookies = session.cookie,
                    authUser = authUser,
                    pageId = scopedAccount.pageId.ifBlank { null }
                ).getOrNull()
            }

        YouTubeSessionStore.saveSession(
            context = appContext(),
            session = YoutubeSession(
                cookie = switched?.cookie?.ifBlank { session.cookie } ?: session.cookie,
                visitorData = switched?.visitorData?.ifBlank { session.visitorData } ?: session.visitorData,
                dataSyncId = switched?.dataSyncId?.ifBlank { session.dataSyncId } ?: session.dataSyncId,
                authUser = switched?.authUser?.ifBlank { scopedAccount.authUser } ?: scopedAccount.authUser,
                pageId = switched?.pageId?.ifBlank { scopedAccount.pageId } ?: scopedAccount.pageId,
                accountName = switched?.accountName?.ifBlank { scopedAccount.accountName } ?: scopedAccount.accountName,
                accountEmail = switched?.accountEmail?.ifBlank { scopedAccount.accountEmail } ?: scopedAccount.accountEmail,
                accountChannelHandle = switched?.accountChannelHandle?.ifBlank { scopedAccount.channelHandle }
                    ?: scopedAccount.channelHandle,
                accountThumbnail = switched?.accountThumbnail?.ifBlank { scopedAccount.accountThumbnail }
                    ?: scopedAccount.accountThumbnail,
                lastAccountRefreshAt = System.currentTimeMillis()
            ),
            makePreferred = true
        )
    }

    suspend fun fetchPlaylists(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmPlaylist>> = withContext(Dispatchers.IO) {
        val direct = runCatching {
            YtmPlaylistReader.playlists { browseId, continuation ->
                browsePlaylistPage(cookies, authUser, pageId, browseId, continuation)
            }
        }
        direct.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (direct.isSuccess) direct else fetchPlaylistsFromProxy(cookies, authUser, pageId)
    }

    private suspend fun fetchPlaylistsFromProxy(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmPlaylist>> = postLibrary("playlists", cookies, authUser, pageId) { json ->
        val arr = json.optJSONArray("playlists") ?: JSONArray()
        List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            val subtitle = item.firstField("subtitle")
            val playlistId = item.firstField("playlistId", "browseId", "rawPlaylistId")
                .normalizedPlaylistId()
            val title = item.firstField("title", "name")
            val thumbnail = item.firstField("thumbnail", "thumbnailUrl")
            YtmPlaylist(
                playlistId = playlistId,
                browseId = item.firstField("browseId", "playlistId", "rawPlaylistId")
                    .normalizedPlaylistId()
                    .ifBlank { playlistId },
                rawPlaylistId = item.firstField("rawPlaylistId").ifBlank {
                    if (playlistId.isBlank() || playlistId == "LM") playlistId else "VL$playlistId"
                },
                title = title,
                name = item.firstField("name", "title").ifBlank { title },
                thumbnail = thumbnail,
                thumbnailUrl = item.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
                songCount = item.firstField("songCount").ifBlank { extractSongCount(subtitle) },
                subtitle = subtitle
            )
        }
    }.onSuccess { playlists ->
        Timber.d("YtmSessionApi parsed playlists count=%d", playlists.size)
    }

    suspend fun fetchHomeFeed(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null,
        continuation: String? = null,
        debug: Boolean = false,
        maxPages: Int = 50,
        guest: Boolean = false
    ): Result<YtmHomeFeed> = postHomeFeed(
        cookies = cookies,
        authUser = authUser,
        pageId = pageId,
        continuation = continuation,
        debug = debug,
        maxPages = maxPages,
        guest = guest
    ) { json ->
        val arr = json.optJSONArray("sections") ?: JSONArray()
        val sections = List(arr.length()) { index ->
            val section = arr.optJSONObject(index) ?: JSONObject()
            val items = section.optJSONArray("items") ?: JSONArray()
            YtmHomeSection(
                title = section.optString("title").normalizedField(),
                subtitle = section.optString("subtitle").normalizedField(),
                browseId = section.optString("browseId").normalizedField(),
                params = section.optString("params").normalizedField(),
                type = section.optString("type").normalizedField(),
                itemCount = section.optInt("itemCount"),
                hasMore = section.optBoolean("hasMore"),
                items = List(items.length()) { itemIndex ->
                    val item = items.optJSONObject(itemIndex) ?: JSONObject()
                    YtmHomeSectionItem(
                        id = item.optString("id").normalizedField(),
                        videoId = item.optString("videoId").normalizedField(),
                        playlistId = item.optString("playlistId").normalizedField(),
                        browseId = item.optString("browseId").normalizedField(),
                        title = item.optString("title").normalizedField(),
                        subtitle = item.optString("subtitle").normalizedField(),
                        artistsText = item.optString("artistsText").normalizedField(),
                        artistId = item.optString("artistId").normalizedField(),
                        artistIds = item.optJSONArray("artistIds")?.let { artistIds ->
                            List(artistIds.length()) { artistIndex -> artistIds.optString(artistIndex).normalizedField() }
                                .filter { it.isNotBlank() }
                        } ?: emptyList(),
                        album = item.optString("album").normalizedField(),
                        albumId = item.optString("albumId").normalizedField(),
                        thumbnail = item.optString("thumbnail").normalizedField(),
                        thumbnailUrl = item.optString("thumbnailUrl").normalizedField(),
                        type = item.optString("type").normalizedField()
                    )
                }
            )
        }
        YtmHomeFeed(
            sections = sections,
            continuation = json.optString("continuation")
                .normalizedField()
                .takeIf { it.isNotBlank() },
            hasMore = json.optBoolean("hasMore"),
            pagesFetched = json.optInt("pagesFetched"),
            rawJson = json.optJSONObject("raw")?.toString(),
        parseErrors = parseErrors(json)
        )
    }

    suspend fun fetchAllHomeFeed(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null,
        debug: Boolean = false,
        maxPages: Int = 50,
        guest: Boolean = false,
        safetyCap: Int = 5
    ): Result<YtmHomeFeed> = withContext(Dispatchers.IO) {
        runCatching {
            val firstPage = YouTubeRequestThrottler.run {
                fetchHomeFeed(
                    cookies = cookies,
                    authUser = authUser,
                    pageId = pageId,
                    debug = debug,
                    maxPages = maxPages,
                    guest = guest
                ).getOrThrow()
            }

            val sections = firstPage.sections.toMutableList()
            val parseErrors = firstPage.parseErrors.toMutableList()
            var continuation = firstPage.continuation
            var hasMore = firstPage.hasMore
            var pagesFetched = firstPage.pagesFetched
            var iterations = 1

            while (hasMore && !continuation.isNullOrBlank() && iterations < safetyCap) {
                val nextPage = YouTubeRequestThrottler.run {
                    fetchHomeFeed(
                        cookies = cookies,
                        authUser = authUser,
                        pageId = pageId,
                        continuation = continuation,
                        debug = debug,
                        maxPages = maxPages,
                        guest = guest
                    ).getOrThrow()
                }

                sections += nextPage.sections
                parseErrors += nextPage.parseErrors
                continuation = nextPage.continuation
                hasMore = nextPage.hasMore
                pagesFetched += nextPage.pagesFetched
                iterations++
            }

            firstPage.copy(
                sections = sections.distinctBy { section ->
                    listOf(
                        section.title,
                        section.browseId,
                        section.params,
                        section.type,
                        section.items.take(3).joinToString(",") { item ->
                            item.id.ifBlank { item.videoId.ifBlank { item.playlistId.ifBlank { item.browseId } } }
                        }
                    ).joinToString("|")
                },
                continuation = continuation,
                hasMore = hasMore,
                pagesFetched = pagesFetched,
                parseErrors = parseErrors
            )
        }
    }

    suspend fun fetchPlaylistSongs(
        cookies: String,
        playlistId: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmSong>> = withContext(Dispatchers.IO) {
        val direct = runCatching {
            YtmPlaylistReader.songs(playlistId) { browseId, continuation ->
                browsePlaylistPage(cookies, authUser, pageId, browseId, continuation)
            }
        }
        direct.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (direct.isSuccess) return@withContext direct
        Timber.w("Direct playlist read failed: %s", direct.exceptionOrNull()?.javaClass?.simpleName)
        val fallback = fetchPlaylistSongsFromProxy(cookies, playlistId, authUser, pageId)
        // An empty proxy response after a failed authenticated browse is not proof of deletion.
        if (fallback.getOrNull()?.isEmpty() == true) {
            Result.failure(IOException("Could not confirm an empty playlist", direct.exceptionOrNull()))
        } else fallback
    }

    private suspend fun browsePlaylistPage(
        cookies: String, authUser: String?, pageId: String?,
        browseId: String?, continuation: String?
    ): JSONObject = YouTubeRequestThrottler.run {
        val normalizedCookies = YouTubeSessionStore.normalizeCookieString(cookies)
        val body = JSONObject().put(
            "context",
            buildYtmContext(normalizedCookies, authUser, pageId)
        )
        if (browseId != null) body.put("browseId", browseId)
        if (continuation != null) body.put("continuation", continuation)
        val request = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
            .ytmEditPlaylistHeaders(normalizedCookies, authUser, pageId)
            .post(body.toString().toRequestBody(jsonMediaType)).build()
        execute(request).use { response ->
            if (!response.isSuccessful) throw IOException("Playlist browse HTTP " + response.code)
            val source = response.body?.source() ?: throw IOException("Empty playlist response")
            val limit = 8L * 1024L * 1024L
            if (source.request(limit + 1)) throw IOException("Playlist response too large")
            JSONObject(source.readUtf8())
        }
    }

    private suspend fun fetchPlaylistSongsFromProxy(
        cookies: String,
        playlistId: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmSong>> = withContext(Dispatchers.IO) {
        val normalizedPlaylistId = playlistId.normalizedPlaylistId()
        require(normalizedPlaylistId.isNotBlank()) { "Missing playlistId" }
        val url = buildString {
            append(SESSION_ENDPOINT)
            append("?action=playlist_songs")
            append("&playlistId=").append(normalizedPlaylistId.queryValue())
            if (!authUser.isNullOrBlank()) append("&authuser=").append(authUser.queryValue())
            if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
        }
        postUrl(url, cookies, parse = { json ->
            require(json.optJSONArray("songs") != null) { "Playlist response has no songs field" }
            require(!json.optBoolean("hasMore") && json.optString("continuation").normalizedField().isBlank()) {
                "Incomplete playlist response"
            }
            parseSongs(json)
        }).onSuccess { songs ->
            Timber.d(
                "YtmSessionApi parsed playlist songs playlistId=%s count=%d",
                normalizedPlaylistId,
                songs.size
            )
        }
    }

    suspend fun fetchLikedSongs(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmSong>> = postLibrary("liked_songs", cookies, authUser, pageId, ::parseSongs)

    suspend fun addVideosToPlaylist(
        cookies: String,
        playlistId: String,
        videoIds: List<String>,
        authUser: String? = null,
        pageId: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedCookies = YouTubeSessionStore.normalizeCookieString(cookies)
            require(normalizedCookies.isNotBlank()) { "No YouTube Music cookies found yet" }
            val normalizedPlaylistId = playlistId.removePrefix("VL").trim()
            require(normalizedPlaylistId.isNotBlank()) { "Missing playlistId" }
            val normalizedVideoIds = videoIds
                .map { it.substringAfterLast("/").trim() }
            require(normalizedVideoIds.isNotEmpty()) { "No YouTube video ids to add" }
            require(normalizedVideoIds.all { VIDEO_ID_REGEX.matches(it) }) {
                "Playlist contains an invalid YouTube video id"
            }
            val validVideoIds = normalizedVideoIds.distinct()

            var inserted = 0
            validVideoIds.chunked(100).forEach { chunk ->
                val request = Request.Builder()
                    .url("https://music.youtube.com/youtubei/v1/browse/edit_playlist?prettyPrint=false")
                    .post(
                        buildEditPlaylistBody(
                            playlistId = normalizedPlaylistId,
                            videoIds = chunk,
                            cookies = normalizedCookies,
                            authUser = authUser,
                            pageId = pageId
                        ).toString().toRequestBody(jsonMediaType)
                    )
                    .ytmEditPlaylistHeaders(
                        cookies = normalizedCookies,
                        authUser = authUser,
                        pageId = pageId
                    )
                    .build()

                execute(request).use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException(parseError(body, response.code))
                    }

                    val responseJson = runCatching { JSONObject(body) }
                        .getOrElse {
                            throw IOException(
                                "YouTube Music returned an unreadable playlist edit response",
                                it
                            )
                        }
                    val editResults = responseJson.optJSONArray("playlistEditResults")
                    val actionResults = responseJson.optJSONArray("actions")
                    val confirmedCount = when {
                        editResults != null -> editResults.length()
                        actionResults != null -> actionResults.length()
                        else -> 0
                    }
                    if (confirmedCount < chunk.size) {
                        throw IOException(
                            "YouTube Music confirmed " + confirmedCount +
                                " of " + chunk.size + " playlist additions"
                        )
                    }
                    inserted += confirmedCount
                }
            }
            inserted
        }
    }

    suspend fun fetchHistory(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmSong>> = postLibrary("history", cookies, authUser, pageId, ::parseSongs)

    suspend fun fetchArtists(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmArtist>> = postLibrary("artists", cookies, authUser, pageId) { json ->
        val arr = json.optJSONArray("artists") ?: JSONArray()
        List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            YtmArtist(
                browseId = item.firstField("browseId", "artistId", "id", "channelId"),
                name = item.firstField("name", "title", "artist"),
                thumbnail = item.firstField("thumbnail", "thumbnailUrl"),
                subscribers = item.firstField("subscribers", "subscriberCount")
            )
        }
    }.onSuccess { artists ->
        Timber.d("YtmSessionApi parsed artists count=%d", artists.size)
    }

    suspend fun fetchAlbums(
        cookies: String,
        authUser: String? = null,
        pageId: String? = null
    ): Result<List<YtmAlbum>> = postLibrary("albums", cookies, authUser, pageId) { json ->
        val arr = json.optJSONArray("albums") ?: JSONArray()
        List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            YtmAlbum(
                browseId = item.optString("browseId").normalizedField(),
                playlistId = item.optString("playlistId").normalizedField(),
                title = item.optString("title").normalizedField(),
                artist = item.optString("artist").normalizedField(),
                thumbnail = item.optString("thumbnail").normalizedField(),
                year = item.optString("year").normalizedField(),
                type = item.optString("type").normalizedField()
            )
        }
    }

    suspend fun fetchArtist(
        cookies: String,
        artistId: String,
        authUser: String? = null,
        pageId: String? = null,
        guest: Boolean = false
    ): Result<YtmArtistDetail> {
        val safeArtistId = normalizeArtistBrowseId(artistId)
        if (safeArtistId.isBlank()) {
            Timber.w("YtmSessionApi fetchArtist skipped blank artist id")
            return Result.success(YtmArtistDetail())
        }
        val action = if (guest) "guest_artist" else "artist"
        val url = buildString {
            append(SESSION_ENDPOINT)
            append("?action=").append(action)
            append("&id=").append(safeArtistId.queryValue())
            if (!authUser.isNullOrBlank()) append("&authuser=").append(authUser.queryValue())
            if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
        }
        return postUrl(url, if (guest) "" else cookies, ::parseArtistDetail, allowEmptyCookies = guest)
            .onSuccess { artist ->
                Timber.d(
                    "YtmSessionApi parsed artist id=%s name=%s songs=%d albums=%d singles=%d related=%d",
                    safeArtistId,
                    artist.name,
                    artist.songs.size,
                    artist.albums.size,
                    artist.singles.size,
                    artist.related.size
                )
            }
    }

    suspend fun fetchAlbum(
        cookies: String,
        albumId: String,
        authUser: String? = null,
        pageId: String? = null,
        guest: Boolean = false
    ): Result<YtmAlbumDetail> {
        require(albumId.isNotBlank()) { "Missing album id" }
        val action = if (guest) "guest_album" else "album"
        val url = buildString {
            append(SESSION_ENDPOINT)
            append("?action=").append(action)
            append("&id=").append(albumId.queryValue())
            if (!authUser.isNullOrBlank()) append("&authuser=").append(authUser.queryValue())
            if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
        }
        return postUrl(url, if (guest) "" else cookies, ::parseAlbumDetail, allowEmptyCookies = guest)
    }

    private fun execute(request: Request): Response {
        ensureForeground("YtmSessionApi")
        val call = httpClient.newCall(request)
        activeCalls += call
        return try {
            call.execute().also {
                Timber.d("YtmSessionApi %s %s -> %s", request.method, request.url, it.code)
            }
        } catch (e: IOException) {
            throw IOException(describeConnectivityFailure(e.message), e)
        } finally {
            activeCalls -= call
        }
    }

    private fun parseLinkedAccount(json: JSONObject): YtmLinkedAccount =
        YtmLinkedAccount(
            accountName = json.optString("accountName").normalizedField(),
            accountEmail = json.optString("accountEmail").normalizedField(),
            channelHandle = json.optString("channelHandle").normalizedField(),
            accountThumbnail = json.optString("accountThumbnail").normalizedField(),
            subscribers = json.optString("subscribers").normalizedField(),
            isSelected = json.optBoolean("isSelected"),
            authUser = json.optString("authUser").normalizedField(),
            pageId = json.optString("pageId").normalizedField()
        )

    private fun parseApiSession(json: JSONObject, fallbackCookie: String): YtmApiSession =
        YtmApiSession(
            hasSession = json.optBoolean("hasSession", true),
            cookie = json.optString("cookies").normalizedField().ifBlank {
                json.optString("cookie").normalizedField().ifBlank { fallbackCookie }
            },
            visitorData = json.optString("visitorData").normalizedField(),
            dataSyncId = json.optString("dataSyncId").normalizedField(),
            authUser = json.optString("authUser").normalizedField(),
            pageId = json.optString("pageId").normalizedField(),
            accountName = json.optString("accountName").normalizedField(),
            accountEmail = json.optString("accountEmail").normalizedField(),
            accountChannelHandle = json.optString("accountChannelHandle").normalizedField(),
            accountThumbnail = json.optString("accountThumbnail").normalizedField()
        )

    private fun parseSongs(json: JSONObject): List<YtmSong> {
        val songs = json.optJSONArray("songs") ?: JSONArray()
        return List(songs.length()) { index ->
            val item = songs.optJSONObject(index) ?: JSONObject()
            val videoId = item.firstField("videoId", "id")
            val artist = item.firstField("artist", "artistsText")
            val artistsText = item.firstField("artistsText", "artist")
            val thumbnail = item.firstField("thumbnail", "thumbnailUrl")
            val duration = item.firstField("duration", "durationText")
            YtmSong(
                id = item.firstField("id", "videoId").ifBlank { videoId },
                videoId = videoId,
                title = item.firstField("title", "name"),
                artist = artist,
                artistsText = artistsText,
                artistId = item.firstField("artistId", "browseId"),
                artistIds = item.optJSONArray("artistIds")?.let { artistIds ->
                    List(artistIds.length()) { artistIndex -> artistIds.optString(artistIndex).normalizedField() }
                        .filter { it.isNotBlank() }
                } ?: emptyList(),
                artists = item.optJSONArray("artists")?.let { artists ->
                    List(artists.length()) { artistIndex ->
                        val artist = artists.optJSONObject(artistIndex) ?: JSONObject()
                        YtmArtistRef(
                            id = artist.firstField("id", "artistId", "browseId"),
                            name = artist.firstField("name", "title")
                        )
                    }
                        .filter { it.id.isNotBlank() || it.name.isNotBlank() }
                } ?: emptyList(),
                album = item.optString("album").normalizedField(),
                albumId = item.optString("albumId").normalizedField(),
                thumbnail = thumbnail,
                thumbnailUrl = item.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
                duration = duration,
                durationText = item.firstField("durationText", "duration").ifBlank { duration },
                setVideoId = item.optString("setVideoId").normalizedField(),
                position = item.optInt("position", -1),
                dateAdded = item.optString("dateAdded").normalizedField(),
                isAvailable = item.optBoolean("isAvailable", true)
            )
        }
    }

    private fun parseArtistDetail(json: JSONObject): YtmArtistDetail {
        val envelope = json.firstObject("data", "result") ?: json
        val artist = envelope.optJSONObject("artist") ?: envelope
        fun firstArray(vararg names: String): JSONArray? =
            artist.firstArray(*names) ?: envelope.firstArray(*names) ?: json.firstArray(*names)
        val thumbnail = artist.firstField("thumbnail", "thumbnailUrl")
        return YtmArtistDetail(
            browseId = artist.firstField("browseId", "artistId", "id", "channelId"),
            name = artist.firstField("name", "title", "artist"),
            description = artist.firstField("description", "bio"),
            subscribers = artist.firstField("subscribers", "subscriberCount"),
            thumbnail = thumbnail,
            thumbnailUrl = artist.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
            songs = parseArtistTracks(firstArray("songs", "tracks", "topSongs")),
            albums = parseArtistAlbumRefs(firstArray("albums", "releases")),
            singles = parseArtistAlbumRefs(firstArray("singles")),
            videos = parseArtistTracks(firstArray("videos", "musicVideos")),
            related = parseRelatedArtists(firstArray("related", "relatedArtists", "similarArtists"))
        )
    }

    private fun parseAlbumDetail(json: JSONObject): YtmAlbumDetail =
        YtmAlbumDetail(
            browseId = json.optString("browseId").normalizedField(),
            playlistId = json.optString("playlistId").normalizedField(),
            title = json.optString("title").normalizedField(),
            artist = json.optString("artist").normalizedField(),
            artistId = json.optString("artistId").normalizedField(),
            year = json.optString("year").normalizedField(),
            description = json.optString("description").normalizedField(),
            thumbnail = json.optString("thumbnail").normalizedField(),
            thumbnailUrl = json.optString("thumbnailUrl").normalizedField(),
            trackCount = json.optInt("trackCount"),
            durationText = json.optString("durationText").normalizedField(),
            tracks = parseAlbumTracks(json.optJSONArray("tracks"))
        )

    private fun parseArtistTracks(arr: JSONArray?): List<YtmArtistTrack> {
        arr ?: return emptyList()
        return List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            val thumbnail = item.firstField("thumbnail", "thumbnailUrl")
            YtmArtistTrack(
                videoId = item.firstField("videoId", "id"),
                title = item.firstField("title", "name"),
                album = item.optString("album").normalizedField(),
                albumId = item.optString("albumId").normalizedField(),
                thumbnail = thumbnail,
                thumbnailUrl = item.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
                duration = item.firstField("duration", "durationText")
            )
        }.filter { it.videoId.isNotBlank() && it.title.isNotBlank() }
    }

    private fun parseArtistAlbumRefs(arr: JSONArray?): List<YtmArtistAlbumRef> {
        arr ?: return emptyList()
        return List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            val thumbnail = item.firstField("thumbnail", "thumbnailUrl")
            YtmArtistAlbumRef(
                browseId = item.firstField("browseId", "albumId", "id"),
                playlistId = item.optString("playlistId").normalizedField(),
                title = item.firstField("title", "name"),
                year = item.optString("year").normalizedField(),
                thumbnail = thumbnail,
                thumbnailUrl = item.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
                type = item.optString("type").normalizedField()
            )
        }.filter { it.browseId.isNotBlank() || it.playlistId.isNotBlank() || it.title.isNotBlank() }
    }

    private fun parseRelatedArtists(arr: JSONArray?): List<YtmRelatedArtist> {
        arr ?: return emptyList()
        return List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            val thumbnail = item.firstField("thumbnail", "thumbnailUrl")
            YtmRelatedArtist(
                browseId = item.firstField("browseId", "artistId", "id", "channelId"),
                name = item.firstField("name", "title", "artist"),
                thumbnail = thumbnail,
                thumbnailUrl = item.firstField("thumbnailUrl", "thumbnail").ifBlank { thumbnail },
                subscribers = item.firstField("subscribers", "subscriberCount")
            )
        }.filter { it.browseId.isNotBlank() || it.name.isNotBlank() }
    }

    private fun parseAlbumTracks(arr: JSONArray?): List<YtmAlbumTrack> {
        arr ?: return emptyList()
        return List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            YtmAlbumTrack(
                videoId = item.optString("videoId").normalizedField(),
                title = item.optString("title").normalizedField(),
                artistsText = item.optString("artistsText").normalizedField(),
                artistIds = item.optJSONArray("artistIds")?.let { artistIds ->
                    List(artistIds.length()) { artistIndex -> artistIds.optString(artistIndex).normalizedField() }
                        .filter { it.isNotBlank() }
                } ?: emptyList(),
                duration = item.optString("duration").normalizedField(),
                trackNumber = item.optInt("trackNumber", index + 1),
                thumbnail = item.optString("thumbnail").normalizedField(),
                thumbnailUrl = item.optString("thumbnailUrl").normalizedField()
            )
        }.filter { it.videoId.isNotBlank() && it.title.isNotBlank() }
    }

    private fun extractSongCount(subtitle: String): String =
        Regex("(\\d+)\\s+(?:tracks?|songs?)", RegexOption.IGNORE_CASE)
            .find(subtitle)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()

    private suspend fun <T> postLibrary(
        action: String,
        cookies: String,
        authUser: String?,
        pageId: String?,
        parse: (JSONObject) -> T
    ): Result<T> {
        val url = buildString {
            append(SESSION_ENDPOINT)
            append("?action=").append(action)
            if (!authUser.isNullOrBlank()) append("&authuser=").append(authUser.queryValue())
            if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
        }
        return postUrl(url, cookies, parse)
    }

    private suspend fun <T> postHomeFeed(
        cookies: String,
        authUser: String?,
        pageId: String?,
        continuation: String?,
        debug: Boolean,
        maxPages: Int,
        guest: Boolean,
        parse: (JSONObject) -> T
    ): Result<T> {
        val action = if (guest) "guest_home" else "home"
        val url = buildString {
            append(SESSION_ENDPOINT)
            append("?action=").append(action)
            if (!authUser.isNullOrBlank()) append("&authuser=").append(authUser.queryValue())
            if (!pageId.isNullOrBlank()) append("&pageid=").append(pageId.queryValue())
            if (!continuation.isNullOrBlank()) append("&continuation=").append(continuation.queryValue())
            if (debug) append("&debug=1")
            append("&maxPages=").append(maxPages.coerceIn(1, 50))
        }
        return postUrl(url, if (guest) "" else cookies, parse, allowEmptyCookies = guest)
    }

    private suspend fun <T> post(
        action: String,
        cookies: String,
        parse: (JSONObject) -> T
    ): Result<T> = postUrl("$SESSION_ENDPOINT?action=$action", cookies, parse)

    private suspend fun <T> postUrl(
        url: String,
        cookies: String,
        parse: (JSONObject) -> T,
        allowEmptyCookies: Boolean = false
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedCookies = YouTubeSessionStore.normalizeCookieString(cookies)
            require(allowEmptyCookies || normalizedCookies.isNotBlank()) { "No YouTube Music cookies found yet" }

            val request = Request.Builder()
                .url(url)
                .post(JSONObject().put("cookies", normalizedCookies).toString().toRequestBody(jsonMediaType))
                .sessionHeaders()
                .build()

            execute(request).use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(parseError(body, response.code))
                }
                parse(parseResponseJson(body, response.code))
            }
        }
    }

    private fun ensureForeground(owner: String) {
        if (appRunningInBackground) {
            throw CancellationException("$owner skipped while app is in background")
        }
    }

    private fun cancelActiveCalls() {
        val calls = synchronized(activeCalls) { activeCalls.toList() }
        calls.forEach { call ->
            runCatching { call.cancel() }
                .onFailure { Timber.w(it, "YtmSessionApi failed cancelling background call") }
        }
        activeCalls.clear()
    }

    private fun parseResponseJson(body: String, statusCode: Int): JSONObject {
        val trimmed = body.trim()
        if (trimmed.isBlank()) {
            throw IOException("Server returned an empty response (status $statusCode).")
        }
        if (trimmed.startsWith("<")) {
            throw IOException("Server returned HTML instead of JSON (status $statusCode).")
        }
        return runCatching { JSONObject(trimmed) }.getOrElse { error ->
            throw IOException("Server returned invalid JSON (status $statusCode): ${error.message}", error)
        }
    }

    private fun parseError(body: String, statusCode: Int): String {
        val trimmed = body.trim()
        if (trimmed.isBlank()) return describeHttpFailure(statusCode)
        if (trimmed.startsWith("<")) return "Server returned HTML instead of JSON (status $statusCode)."

        val json = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return "Server returned invalid JSON (status $statusCode)."

        return json.optString("error").ifBlank {
            json.optString("message").ifBlank {
                describeHttpFailure(statusCode)
            }
        }
    }

    private fun describeConnectivityFailure(originalMessage: String?): String {
        val context = appContext()
        val isAvailable = NetworkQualityHelper.isNetworkAvailable(context)
        val isConnected = NetworkQualityHelper.isNetworkConnected(context)
        val quality = NetworkQualityHelper.getCurrentNetworkQuality(context)

        return when {
            !isAvailable -> "No internet connection available."
            !isConnected -> "Internet connection is present but not validated yet."
            quality == NetworkQuality.LOW -> "Connection is weak. Loading may buffer or fail temporarily."
            !originalMessage.isNullOrBlank() -> originalMessage
            else -> "Network request failed."
        }
    }

    private fun describeHttpFailure(statusCode: Int): String =
        when (statusCode) {
            401, 403 -> "Session expired or account access was denied."
            404 -> "Requested YouTube Music resource was not found."
            in 500..599 -> "YouTube Music session service is having trouble right now."
            else -> "Request failed with status $statusCode"
        }

    private fun parseErrors(json: JSONObject): List<YtmParseError> {
        val arr = json.optJSONArray("parseErrors") ?: return emptyList()
        return List(arr.length()) { index ->
            val item = arr.optJSONObject(index) ?: JSONObject()
            YtmParseError(
                where = item.optString("where").normalizedField(),
                reason = item.optString("reason").normalizedField(),
                sample = item.opt("sample")?.toString()?.takeIf { it.isNotBlank() }
            )
        }
    }

    private fun String.normalizedField(): String =
        trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()

    private fun JSONObject.firstField(vararg names: String): String =
        names.asSequence()
            .map { name -> optString(name).normalizedField() }
            .firstOrNull { value -> value.isNotBlank() }
            .orEmpty()

    private fun JSONObject.firstArray(vararg names: String): JSONArray? =
        names.asSequence()
            .mapNotNull { name -> optJSONArray(name) }
            .firstOrNull()

    private fun JSONObject.firstObject(vararg names: String): JSONObject? =
        names.asSequence()
            .mapNotNull { name -> optJSONObject(name) }
            .firstOrNull()

    private fun String.normalizedPlaylistId(): String {
        val normalized = normalizedField()
        return if (normalized.equals("LM", ignoreCase = true)) "LM" else normalized.removePrefix("VL").trim()
    }

    private fun String.queryValue(): String =
        URLEncoder.encode(this, Charsets.UTF_8.name())

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

    private fun buildEditPlaylistBody(
        playlistId: String,
        videoIds: List<String>,
        cookies: String,
        authUser: String?,
        pageId: String?
    ): JSONObject =
        JSONObject()
            .put("context", buildYtmContext(cookies, authUser, pageId))
            .put("playlistId", playlistId)
            .put(
                "actions",
                JSONArray().also { actions ->
                    videoIds.forEach { videoId ->
                        actions.put(
                            JSONObject()
                                .put("action", "ACTION_ADD_VIDEO")
                                .put("addedVideoId", videoId)
                        )
                    }
                }
            )

    private fun buildYtmContext(
        cookies: String,
        authUser: String?,
        pageId: String?
    ): JSONObject {
        val session = findAccountSession(cookies, authUser, pageId)
        val client = JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", YTM_WEB_REMIX_VERSION)
            .put("hl", "en")
            .put("gl", "US")
            .put("platform", "DESKTOP")

        session?.visitorData
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { client.put("visitorData", it) }

        return JSONObject()
            .put("client", client)
            .put("request", JSONObject().put("useSsl", true))
            .also { context ->
                session?.dataSyncId
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { dataSyncId ->
                        context.put("user", JSONObject().put("onBehalfOfUser", dataSyncId))
                    }
            }
    }

    private fun findAccountSession(
        cookies: String,
        authUser: String?,
        pageId: String?
    ): YoutubeSession? {
        val normalizedCookies = YouTubeSessionStore.normalizeCookieString(cookies)
        if (normalizedCookies.isBlank()) return null

        val normalizedAuthUser = authUser?.trim().orEmpty()
        val normalizedPageId = pageId?.trim().orEmpty()
        val cookieMatches = YouTubeSessionStore.getSessions().filter { session ->
            YouTubeSessionStore.normalizeCookieString(session.cookie) == normalizedCookies
        }
        return cookieMatches.firstOrNull { session ->
            (normalizedAuthUser.isBlank() || session.authUser == normalizedAuthUser) &&
                (normalizedPageId.isBlank() || session.pageId == normalizedPageId)
        } ?: cookieMatches.firstOrNull()
            ?.takeIf { normalizedAuthUser.isBlank() && normalizedPageId.isBlank() }
    }

    private fun Builder.ytmEditPlaylistHeaders(
        cookies: String,
        authUser: String?,
        pageId: String?
    ): Builder {
        header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Content-Type", "application/json")
            .header("Cookie", cookies)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("User-Agent", YTM_WEB_USER_AGENT)
            .header("X-Origin", "https://music.youtube.com")
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-Youtube-Client-Name", "67")
            .header("X-Youtube-Client-Version", YTM_WEB_REMIX_VERSION)
            .header("X-Youtube-Bootstrap-Logged-In", "true")
            .header("Authorization", sapisidHash(cookies))
        val accountSession = findAccountSession(cookies, authUser, pageId)
        accountSession?.visitorData
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { header("X-Goog-Visitor-Id", it) }
        val safeAuthUser = authUser
            ?.trim()
            ?.takeIf { value -> value.all { it.isDigit() } }
            ?: accountSession?.authUser?.trim()?.takeIf { value -> value.all { it.isDigit() } }
            ?: "0"
        header("X-Goog-Authuser", safeAuthUser)
        if (!pageId.isNullOrBlank()) header("X-Goog-PageId", pageId)
        return this
    }

    private fun sapisidHash(cookies: String): String {
        val sapisid = Regex("""(?:^|;\s*)(?:SAPISID|__Secure-3PAPISID|__Secure-1PAPISID)=([^;]+)""")
            .find(cookies)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()
        require(sapisid.isNotBlank()) { "Missing SAPISID cookie for YouTube Music playlist edits" }
        val timestamp = System.currentTimeMillis() / 1000L
        val input = "$timestamp $sapisid https://music.youtube.com"
        val digest = MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestamp}_$digest"
    }

    private fun Builder.sessionHeaders(): Builder =
        header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Content-Type", "application/json")
            .header("DNT", "1")
            .header("Origin", SESSION_ORIGIN)
            .header("Referer", "$SESSION_ORIGIN/")
            .header("Sec-CH-UA", "\"Google Chrome\";v=\"147\", \"Not.A/Brand\";v=\"8\", \"Chromium\";v=\"147\"")
            .header("Sec-CH-UA-Mobile", "?0")
            .header("Sec-CH-UA-Platform", "\"Windows\"")
            .header("Sec-Fetch-Dest", "empty")
            .header("Sec-Fetch-Mode", "cors")
            .header("Sec-Fetch-Site", "same-origin")
            .header("User-Agent", SESSION_USER_AGENT)
}
