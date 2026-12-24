/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 */

package com.darkxvenom.itune.data.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceRegistryDefaultsTest {
    @Test
    fun freshInstallSeedsHiResJioSaavnYouTubeInDefaultPriority() {
        val sources = SourceRegistry.sourcesForInit(emptyList(), forceDefaultPriority = false)

        assertEquals(
            listOf(SourceKind.HIRES, SourceKind.JIOSAAVN, SourceKind.YOUTUBE, SourceKind.TIDAL),
            sources.map { it.kind },
        )
        assertTrue(sources[0].enabled)
        assertTrue(sources[1].enabled)
        assertTrue(sources[2].enabled)
        assertFalse(sources[3].enabled)
    }

    @Test
    fun migrationPromotesHiResJioSaavnYouTubeAheadOfExtrasAndDisablesDefaultTidal() {
        val addon = SourceConfig(kind = SourceKind.ADDON, baseUrl = "https://example.com")
        val customTidal = SourceConfig(kind = SourceKind.TIDAL, id = "custom-tidal", baseUrl = "https://custom-tidal.example")
        val stored = listOf(
            SourceConfig(kind = SourceKind.TIDAL, id = "builtin-tidal", baseUrl = "https://tracks.monochrome.st", enabled = true),
            SourceConfig(kind = SourceKind.HIRES, enabled = true),
            SourceConfig(kind = SourceKind.JIOSAAVN, enabled = false),
            SourceConfig(kind = SourceKind.YOUTUBE, enabled = true),
            addon,
            customTidal,
        )

        val sources = SourceRegistry.sourcesForInit(stored, forceDefaultPriority = true)

        assertEquals(
            listOf(
                SourceKind.HIRES,
                SourceKind.JIOSAAVN,
                SourceKind.YOUTUBE,
                SourceKind.ADDON,
                SourceKind.TIDAL,
                SourceKind.TIDAL,
            ),
            sources.map { it.kind },
        )
        assertTrue(sources[0].enabled)
        assertTrue(sources[1].enabled)
        assertTrue(sources[2].enabled)
        assertEquals(addon.id, sources[3].id)
        assertEquals(customTidal.id, sources[4].id)
        assertFalse(sources[5].enabled)
    }

    @Test
    fun subsequentLaunchPreservesUserChoicesAndRestoresDisabledYouTube() {
        val stored = listOf(
            SourceConfig(kind = SourceKind.JIOSAAVN, enabled = true),
            SourceConfig(kind = SourceKind.YOUTUBE, enabled = false),
            SourceConfig(kind = SourceKind.HIRES, enabled = false),
            SourceConfig(kind = SourceKind.TIDAL, id = "builtin-tidal", enabled = true),
        )

        val sources = SourceRegistry.sourcesForInit(stored, forceDefaultPriority = false)

        assertEquals(
            listOf(SourceKind.JIOSAAVN, SourceKind.YOUTUBE, SourceKind.HIRES, SourceKind.TIDAL),
            sources.map { it.kind },
        )
        assertTrue(sources[0].enabled)
        assertTrue(sources[1].enabled)
        assertFalse(sources[2].enabled)
        assertTrue(sources[3].enabled)
    }

    @Test
    fun sourceUpdatesCannotDisableYouTubeMusic() {
        val youtube = SourceConfig(kind = SourceKind.YOUTUBE, enabled = false)

        val sources = SourceRegistry.ensureYoutubeEnabled(listOf(youtube))

        assertTrue(sources.single().enabled)
    }
}
