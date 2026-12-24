package com.darkxvenom.itune.data.timetravel

import com.darkxvenom.itune.backend.MusicBackend
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplayAlbumMetadataTest {

    private fun runObj(
        text: String,
        browseId: String? = null,
        pageType: String? = null,
    ): JSONObject = JSONObject().apply {
        put("text", text)
        if (browseId != null || pageType != null) {
            val browseEp = JSONObject()
            if (browseId != null) browseEp.put("browseId", browseId)
            if (pageType != null) {
                browseEp.put(
                    "browseEndpointContextSupportedConfigs",
                    JSONObject().put(
                        "browseEndpointContextMusicConfig",
                        JSONObject().put("pageType", pageType),
                    ),
                )
            }
            put("navigationEndpoint", JSONObject().put("browseEndpoint", browseEp))
        }
    }

    @Test
    fun `parseBylineCredits preserves multi-artist ampersand and extracts real album`() {
        val runs = JSONArray()
            .put(runObj("Arijit Singh", "UC_arijit", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(" & "))
            .put(runObj("Pritam", "UC_pritam", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(" • "))
            .put(runObj("Raees", "MPREb_raees", "MUSIC_PAGE_TYPE_ALBUM"))
            .put(runObj(" • "))
            .put(runObj("2017"))

        val credits = MusicBackend.parseBylineCredits(runs)

        assertEquals("Arijit Singh & Pritam", credits.artists)
        assertEquals("UC_arijit", credits.artistId)
        assertEquals("Raees", credits.album)
        assertEquals("MPREb_raees", credits.albumId)
    }

    @Test
    fun `parseBylineCredits preserves multi-artist comma and extracts real album`() {
        val runs = JSONArray()
            .put(runObj("Talha Anjum", "UC_talha", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(", "))
            .put(runObj("Umair", "UC_umair", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(" • "))
            .put(runObj("Open Letter", "MPREb_openletter", "MUSIC_PAGE_TYPE_ALBUM"))
            .put(runObj(" • "))
            .put(runObj("2023"))

        val credits = MusicBackend.parseBylineCredits(runs)

        assertEquals("Talha Anjum, Umair", credits.artists)
        assertEquals("Open Letter", credits.album)
        assertEquals("MPREb_openletter", credits.albumId)
    }

    @Test
    fun `parseBylineCredits ignores views, ago, and standalone years without album link`() {
        val runs = JSONArray()
            .put(runObj("WizTheMc", "UC_wiz", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(" • "))
            .put(runObj("12M views"))
            .put(runObj(" • "))
            .put(runObj("2 years ago"))
            .put(runObj(" • "))
            .put(runObj("2024"))

        val credits = MusicBackend.parseBylineCredits(runs)

        assertEquals("WizTheMc", credits.artists)
        assertNull(credits.album)
        assertNull(credits.albumId)
    }

    @Test
    fun `parseBylineCredits keeps numeric album title when linked as album`() {
        val runs = JSONArray()
            .put(runObj("Taylor Swift", "UC_ts", "MUSIC_PAGE_TYPE_ARTIST"))
            .put(runObj(" • "))
            .put(runObj("1989", "MPREb_1989", "MUSIC_PAGE_TYPE_ALBUM"))
            .put(runObj(" • "))
            .put(runObj("2014"))

        val credits = MusicBackend.parseBylineCredits(runs)

        assertEquals("Taylor Swift", credits.artists)
        assertEquals("1989", credits.album)
        assertEquals("MPREb_1989", credits.albumId)
    }

    @Test
    fun `AlbumMetadataSanitizer rejects punctuation and metadata noise`() {
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("&", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize(",", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("'", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("12M views", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("2 years ago", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("3:45", null))
        assertEquals(null to null, AlbumMetadataSanitizer.sanitize("2024", null))

        assertEquals(
            "Raees" to "MPREb_raees",
            AlbumMetadataSanitizer.sanitize("Raees", "MPREb_raees"),
        )
        assertEquals(
            "1989" to "MPREb_1989",
            AlbumMetadataSanitizer.sanitize("1989", "MPREb_1989"),
        )
    }
}
