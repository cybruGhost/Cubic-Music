package app.it.fast4x.rimusic.extensions.youtubelogin

import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.random.Random

object YouTubeRequestThrottler {
    private val mutex = Mutex()
    private var nextAllowedAt = 0L

    suspend fun <T> run(block: suspend () -> T): T {
        repeat(3) { attempt ->
            waitForTurn()
            try {
                return block()
            } catch (throwable: Throwable) {
                if (!throwable.isRateLimited() || attempt == 2) throw throwable
                val backoffMs = (3_000L shl attempt) + Random.nextLong(500L, 1_500L)
                postpone(backoffMs)
            }
        }

        error("Request throttler exhausted retries")
    }

    private suspend fun waitForTurn() {
        val waitMs = mutex.withLock {
            val now = System.currentTimeMillis()
            val scheduledAt = max(now, nextAllowedAt)
            // Reserve the next slot while holding the mutex. Parallel startup requests
            // must not observe the same open slot and issue a burst together.
            nextAllowedAt = scheduledAt + Random.nextLong(450L, 850L)
            scheduledAt - now
        }
        if (waitMs > 0) delay(waitMs)
    }

    private suspend fun postpone(durationMs: Long) {
        mutex.withLock {
            nextAllowedAt = max(nextAllowedAt, System.currentTimeMillis() + durationMs)
        }
        delay(durationMs)
    }

    private fun Throwable.isRateLimited(): Boolean =
        this is ClientRequestException && response.status.value == 429 ||
            message?.contains("429") == true ||
            message?.contains("Too Many Requests", ignoreCase = true) == true
}
