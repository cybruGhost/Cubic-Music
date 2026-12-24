package app.it.fast4x.rimusic.utils

private val playbackTimestamp = Regex("""\[(\d{1,3}):(\d{2})(?:[\.:](\d{1,3}))?]""")
private val playbackOffset = Regex("""(?im)^\[offset:([+-]?\d+)]\s*$""")

internal fun applyLrcTimingOffset(timedLyrics: String): String {
    val offsetMs = playbackOffset.find(timedLyrics)
        ?.groupValues
        ?.getOrNull(1)
        ?.toLongOrNull()
        ?: return timedLyrics

    val shifted = playbackTimestamp.replace(timedLyrics) { match ->
        val minutes = match.groupValues[1].toLongOrNull() ?: return@replace match.value
        val seconds = match.groupValues[2].toLongOrNull() ?: return@replace match.value
        if (seconds !in 0L..59L) return@replace match.value
        val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        val adjustedMs = (minutes * 60_000L + seconds * 1_000L + fraction + offsetMs)
            .coerceAtLeast(0L)
        val adjustedMinutes = adjustedMs / 60_000L
        val adjustedSeconds = (adjustedMs % 60_000L) / 1_000L
        val adjustedMillis = adjustedMs % 1_000L
        "[%02d:%02d.%03d]".format(adjustedMinutes, adjustedSeconds, adjustedMillis)
    }

    return shifted.lineSequence()
        .filterNot { playbackOffset.matches(it.trim()) }
        .joinToString("\n")
        .trim()
}
