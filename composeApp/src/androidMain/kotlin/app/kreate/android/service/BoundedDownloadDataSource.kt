package app.kreate.android.service

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.EOFException
import java.io.IOException

/**
 * Exposes a complete progressive file while transferring bounded ranges.
 * Limiting just DataSpec.length would incorrectly mark the first chunk as a full download.
 */
@UnstableApi
internal class BoundedDownloadDataSource(
    private val upstream: DataSource,
    private val resolve: (DataSpec) -> DataSpec,
    private val refreshAfterRangeFailure: ((DataSpec, IOException) -> DataSpec?)? = null,
) : DataSource {
    private var original: DataSpec? = null
    private var resolved: DataSpec? = null
    private var position = 0L
    private var endExclusive: Long? = null
    private var chunkRemaining = 0L
    private var upstreamOpen = false

    override fun open(dataSpec: DataSpec): Long {
        close()
        val stream = try {
            resolve(dataSpec)
        } catch (error: Exception) {
            if (error is IOException) throw error
            throw IOException("Could not resolve the download stream", error)
        }
        original = dataSpec
        resolved = stream
        position = stream.position
        endExclusive = if (stream.length != C.LENGTH_UNSET.toLong()) {
            position + stream.length
        } else {
            stream.uri.getQueryParameter("clen")?.toLongOrNull()?.takeIf { it >= position }
        }
        openChunk(allowRefresh = true)
        return endExclusive?.minus(position) ?: C.LENGTH_UNSET.toLong()
    }

    private fun openChunk(allowRefresh: Boolean) {
        val stream = checkNotNull(resolved)
        val remaining = endExclusive?.minus(position)
        if (remaining != null && remaining <= 0L) {
            chunkRemaining = 0L
            return
        }
        val requested = minOf(remaining ?: CHUNK_BYTES, CHUNK_BYTES)
        try {
            upstreamOpen = true
            val reported = upstream.open(
                stream.buildUpon().setPosition(position).setLength(requested).build()
            )
            val contentRange = upstream.responseHeaders.entries
                .firstOrNull { it.key.equals("Content-Range", true) }?.value?.firstOrNull()
            val range = contentRange?.let { CONTENT_RANGE.matchEntire(it.trim()) }
            val rangeStart = range?.groupValues?.get(1)?.toLongOrNull()
            val rangeEnd = range?.groupValues?.get(2)?.toLongOrNull()
            if (contentRange != null && (rangeStart != position || rangeEnd == null || rangeEnd < position)) {
                throw IOException("Download server returned the wrong byte range")
            }
            val total = range?.groupValues?.get(3)?.toLongOrNull()
            if (total != null) {
                if (endExclusive == null) endExclusive = total
                else if (total < checkNotNull(endExclusive)) {
                    throw EOFException("Download content length changed")
                }
            }
            if (endExclusive == null && reported >= 0L && reported < requested) {
                endExclusive = position + reported
            }
            chunkRemaining = minOf(
                requested,
                endExclusive?.minus(position) ?: requested,
                rangeEnd?.let { it - position + 1L } ?: requested,
            )
        } catch (error: Exception) {
            runCatching { closeUpstream() }.onFailure { error.addSuppressed(it) }
            val ioError = error as? IOException
                ?: IOException("Could not open download byte range", error)
            if (allowRefresh) {
                val refreshed = original?.let { request ->
                    val recoveryRequest = request.buildUpon().setPosition(position).build()
                    runCatching { refreshAfterRangeFailure?.invoke(recoveryRequest, ioError) }
                        .onFailure(ioError::addSuppressed)
                        .getOrNull()
                }
                if (refreshed != null) {
                    resolved = refreshed
                    openChunk(allowRefresh = false)
                    return
                }
            }
            throw ioError
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        checkNotNull(resolved) { "Download source is not open" }
        if (endExclusive?.let { position >= it } == true) return C.RESULT_END_OF_INPUT
        if (chunkRemaining == 0L) {
            closeUpstream()
            openChunk(allowRefresh = true)
            if (chunkRemaining == 0L) return C.RESULT_END_OF_INPUT
        }
        val read = upstream.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt())
        if (read == C.RESULT_END_OF_INPUT) {
            if (endExclusive == null) {
                endExclusive = position
                return C.RESULT_END_OF_INPUT
            }
            throw EOFException("Download range ended before the declared file length")
        }
        position += read
        chunkRemaining -= read
        return read
    }

    private fun closeUpstream() {
        if (upstreamOpen) {
            upstreamOpen = false
            upstream.close()
        }
    }

    override fun close() {
        try {
            closeUpstream()
        } finally {
            resolved = null
            original = null
            endExclusive = null
            chunkRemaining = 0L
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: resolved?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders
    override fun addTransferListener(transferListener: TransferListener) =
        upstream.addTransferListener(transferListener)

    private companion object {
        // Most audio files fit in one 8 MiB request. The previous 512 KiB window reopened the
        // same signed CDN URL repeatedly and was rejected at exactly 1 MiB on real devices.
        // Large files remain bounded and can still refresh their URL between windows.
        const val CHUNK_BYTES = 8L * 1024L * 1024L
        val CONTENT_RANGE = Regex("bytes (\\d+)-(\\d+)/(\\d+|\\*)", RegexOption.IGNORE_CASE)
    }
}
