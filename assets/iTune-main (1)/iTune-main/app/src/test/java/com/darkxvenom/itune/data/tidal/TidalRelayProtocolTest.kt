/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 */

package com.darkxvenom.itune.data.tidal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TidalRelayProtocolTest {

    @Test
    fun packAndUnpackPreservesRelayPrefix() {
        val packed = TidalApi.packId(TidalApi.Protocol.RELAY, "td:389123456")
        assertEquals("r:389123456", packed)

        val (protocol, id) = TidalApi.unpackId(packed)
        assertEquals(TidalApi.Protocol.RELAY, protocol)
        assertEquals("389123456", id)
    }

    @Test
    fun healthCheckRecognizesTidalRelayPayload() {
        assertTrue(TidalApi.isRelayHealth("""{"ok":true,"provider":"tidal"}"""))
        assertFalse(TidalApi.isRelayHealth("""{"ok":true,"provider":"qobuz"}"""))
        assertFalse(TidalApi.isRelayHealth("""{"version":"2.0.0"}"""))
    }

    @Test
    fun parseRelaySearchExtractsMetadata() {
        val body = """
            {
              "tracks": [
                {
                  "id": "td:389123456",
                  "title": "Timeless",
                  "artist": "The Weeknd, Playboi Carti",
                  "album": "Hurry Up Tomorrow",
                  "duration": 256,
                  "artworkURL": "https://resources.tidal.com/images/ab/cd/640x640.jpg",
                  "audioQuality": "HI_RES_LOSSLESS",
                  "explicit": true
                }
              ]
            }
        """.trimIndent()

        val rows = TidalApi.parseRelaySearch(body)
        assertNotNull(rows)
        assertEquals(1, rows!!.size)
        val track = rows.first()
        assertEquals(TidalApi.Protocol.RELAY, track.protocol)
        assertEquals("389123456", track.id)
        assertEquals("Timeless", track.title)
        assertEquals("The Weeknd, Playboi Carti", track.artist)
        assertEquals(256, track.durationSec)
        assertEquals("HI_RES_LOSSLESS", track.audioQuality)
        assertEquals(true, track.explicit)
    }

    @Test
    fun parseRelayStreamHandlesDashAndProgressivePayloads() {
        val dashBody = """
            {
              "url": "https://itune-tidal-relay.darkxvenom44.workers.dev/dash/td/389123456.mpd?exp=1800000000&sig=abc",
              "codec": "flac",
              "container": "fmp4",
              "manifest": "dash",
              "bitDepth": 24,
              "sampleRate": 96000,
              "bitrate": 4608
            }
        """.trimIndent()

        val dash = TidalApi.parseRelayStream(dashBody)
        assertNotNull(dash)
        assertEquals("dash", dash!!.manifest)
        assertEquals("fmp4", dash.container)
        assertEquals(24, dash.bitDepth)
        assertEquals(96000, dash.sampleRate)
        assertEquals(4608, dash.bitrate)

        assertNull(TidalApi.parseRelayStream("""{"error":"lossless_unavailable"}"""))
    }
}
