package app.cubic.android.cast

import org.junit.Assert.*
import org.junit.Test

class CastStreamRelayTest {
    @Test fun completeAndOpenEndedRanges() {
        assertEquals(0L to 999L, CastStreamRelay.parseRange(null, 1000))
        assertEquals(500L to 999L, CastStreamRelay.parseRange("bytes=500-", 1000))
        assertEquals(0L to 0L, CastStreamRelay.parseRange("bytes=0-0", 1000))
    }
    @Test fun suffixAndClampedRanges() {
        assertEquals(900L to 999L, CastStreamRelay.parseRange("bytes=-100", 1000))
        assertEquals(0L to 999L, CastStreamRelay.parseRange("bytes=-2000", 1000))
        assertEquals(500L to 999L, CastStreamRelay.parseRange("bytes=500-2000", 1000))
    }
    @Test fun rejectsInvalidAndMultipleRanges() {
        listOf("bytes=-", "bytes=1000-", "bytes=400-20", "bytes=0-1,3-4", "bytes=-0", "items=0-1",
            "bytes=999999999999999999999-").forEach { assertNull(it, CastStreamRelay.parseRange(it, 1000)) }
        assertNull(CastStreamRelay.parseRange(null, 0))
    }
}
