package app.it.fast4x.rimusic.extensions.youtubelogin

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class YtmPlaylistReaderTest {
    private fun row(id: String, setId: String) = JSONObject("""{
        "musicResponsiveListItemRenderer": {
          "playlistItemData": {"videoId":"$id", "playlistSetVideoId":"$setId"},
          "flexColumns":[
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}},
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist","navigationEndpoint":{"browseEndpoint":{"browseId":"UCartist"}}}]}}},
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Album","navigationEndpoint":{"browseEndpoint":{"browseId":"MPREalbum"}}}]}}}
          ],
          "fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"runs":[{"text":"3:30"}]}}}]
        }}""")

    private fun page(rows: List<JSONObject>, token: String? = null): JSONObject {
        val shelf = JSONObject().put("contents", JSONArray(rows))
        if (token != null) shelf.put("continuations", JSONArray().put(JSONObject().put("nextContinuationData", JSONObject().put("continuation", token))))
        return JSONObject().put("contents", JSONObject().put("musicPlaylistShelfRenderer", shelf))
    }

    @Test fun readsIdFromOverlayWhenPlaylistItemDataIsAbsent() = runBlocking {
        val value = row("abcdefghijk", "set1")
        val item = value.getJSONObject("musicResponsiveListItemRenderer")
        item.remove("playlistItemData")
        item.put("overlay", JSONObject("""{"musicItemThumbnailOverlayRenderer":{"content":{
            "musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchEndpoint":{"videoId":"abcdefghijk"}}}
        }}}"""))
        assertEquals("abcdefghijk", YtmPlaylistReader.songs("PLtest") { _, _ -> page(listOf(value)) }.single().id)
    }

    @Test fun readsIdFromTitleEndpoint() = runBlocking {
        val value = row("abcdefghijk", "set1")
        val item = value.getJSONObject("musicResponsiveListItemRenderer")
        item.remove("playlistItemData")
        item.getJSONArray("flexColumns").getJSONObject(0)
            .getJSONObject("musicResponsiveListItemFlexColumnRenderer").getJSONObject("text")
            .getJSONArray("runs").getJSONObject(0).put("navigationEndpoint",
                JSONObject("""{"watchEndpoint":{"videoId":"abcdefghijk"}}"""))
        assertEquals("abcdefghijk", YtmPlaylistReader.songs("PLtest") { _, _ -> page(listOf(value)) }.single().id)
    }

    @Test fun undecodableRowsAreNotAnEmptyPlaylist() = runBlocking {
        val value = row("invalid-id", "set1")
        try {
            YtmPlaylistReader.songs("PLtest") { _, _ -> page(listOf(value)) }
            fail("Undecodable rows must not clear local songs")
        } catch (_: IOException) { }
    }

    @Test fun readsMusicShelfContinuations() = runBlocking {
        val songs = YtmPlaylistReader.songs("PLtest") { _, token ->
            if (token == null) page(listOf(row("abcdefghijk", "set1")), "next")
            else JSONObject().put("continuationContents", JSONObject().put("musicShelfContinuation",
                JSONObject().put("contents", JSONArray().put(row("12345678901", "set2")))))
        }
        assertEquals(2, songs.size)
    }

    @Test fun followsPagesAndPreservesTrackMetadata() = runBlocking {
        val calls = mutableListOf<Pair<String?, String?>>()
        val songs = YtmPlaylistReader.songs("VLPLtest") { id, token ->
            calls += id to token
            if (token == null) page(listOf(row("abcdefghijk", "set1")), "next")
            else page(listOf(row("12345678901", "set2")))
        }
        assertEquals(listOf("VLPLtest" to null, null to "next"), calls)
        assertEquals(listOf("abcdefghijk", "12345678901"), songs.map { it.id })
        assertEquals(listOf("set1", "set2"), songs.map { it.setVideoId })
        assertEquals(listOf(0, 1), songs.map { it.position })
        assertEquals("UCartist", songs.first().artistId)
        assertEquals("MPREalbum", songs.first().albumId)
        assertEquals("3:30", songs.first().duration)
    }

    @Test fun completeEmptyPlaylistIsDistinctFromFailure() = runBlocking {
        assertTrue(YtmPlaylistReader.songs("PLtest") { _, _ -> page(emptyList()) }.isEmpty())
        try {
            YtmPlaylistReader.songs("PLtest") { _, _ -> JSONObject("""{"contents":{"loginRequired":true}}""") }
            fail("A login response must not erase the stored playlist")
        } catch (_: IOException) { }
    }

    @Test fun failedContinuationDoesNotReturnPartialSongs() = runBlocking {
        try {
            YtmPlaylistReader.songs("PLtest") { _, token ->
                if (token != null) throw IOException("Disconnected")
                page(listOf(row("abcdefghijk", "set1")), "next")
            }
            fail("Partial playlist must not be committed")
        } catch (_: IOException) { }
    }

    @Test fun repeatedContinuationStopsWithoutDuplicates() = runBlocking {
        var calls = 0
        try {
            YtmPlaylistReader.songs("PLtest") { _, _ -> calls++; page(listOf(row("abcdefghijk", "set1")), "same") }
            fail("Repeated continuation must fail")
        } catch (_: IOException) { assertEquals(2, calls) }
    }

    @Test fun ignoresRecommendedSongsOutsidePlaylistShelf() = runBlocking {
        val response = page(listOf(row("abcdefghijk", "set1")))
        response.getJSONObject("contents").put("musicCarouselShelfRenderer", row("12345678901", "suggestion"))
        assertEquals(listOf("abcdefghijk"), YtmPlaylistReader.songs("PLtest") { _, _ -> response }.map { it.id })
    }

    @Test fun parsesContinuationActions() = runBlocking {
        val songs = YtmPlaylistReader.songs("PLtest") { _, token ->
            if (token == null) page(listOf(row("abcdefghijk", "set1")), "next")
            else JSONObject().put("onResponseReceivedActions", JSONArray().put(JSONObject().put("appendContinuationItemsAction",
                JSONObject().put("continuationItems", JSONArray().put(row("12345678901", "set2"))))))
        }
        assertEquals(2, songs.size)
    }
}
