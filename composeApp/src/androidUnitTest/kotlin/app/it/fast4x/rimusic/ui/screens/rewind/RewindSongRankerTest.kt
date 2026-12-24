package app.it.fast4x.rimusic.ui.screens.rewind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RewindSongRankerTest {
    @Test fun completePlaysDoNotFavorLongerSongs() {
        val longSong = RewindSongRanker.score(360_000, listOf(360_000, 360_000))
        val shortSong = RewindSongRanker.score(180_000, listOf(180_000, 180_000))
        assertEquals(shortSong, longSong, 0.000001)
    }

    @Test fun repeatListensAndCompletionBothCount() {
        val complete = RewindSongRanker.score(180_000, listOf(180_000, 180_000))
        val briefStarts = RewindSongRanker.score(180_000, listOf(20_000, 20_000))
        assertTrue(complete > briefStarts)
        assertTrue(briefStarts > RewindSongRanker.score(180_000, listOf(20_000)))
    }

    @Test fun onePlaybackSessionCanContainMultipleLoops() {
        assertEquals(2.0, RewindSongRanker.score(180_000, listOf(360_000)), 0.000001)
        assertEquals(0.5, RewindSongRanker.score(180_000, listOf(90_000)), 0.000001)
    }

    @Test fun unknownDurationUsesRecordedPlaysWithoutGuessingLength() {
        assertEquals(2.0, RewindSongRanker.score(0, listOf(80_000, 35_000)), 0.000001)
        assertEquals(0.0, RewindSongRanker.score(0, listOf(0, -1)), 0.000001)
    }
}
