package app.it.fast4x.rimusic.ui.screens.rewind

/** Converts recorded listening time to full-play equivalents without favoring long tracks. */
internal object RewindSongRanker {
    fun score(durationMs: Long, playedTimesMs: List<Long>): Double =
        playedTimesMs.sumOf { recordedMs ->
            if (recordedMs <= 0L) return@sumOf 0.0
            if (durationMs <= 0L) {
                // No trustworthy duration: use recorded play count, never a guessed length.
                1.0
            } else {
                // PlaybackStats can span multiple repeats of the same song. Do not cap
                // at one play: a six-minute listen to a three-minute track is two plays.
                recordedMs.toDouble() / durationMs.toDouble()
            }
        }
}
