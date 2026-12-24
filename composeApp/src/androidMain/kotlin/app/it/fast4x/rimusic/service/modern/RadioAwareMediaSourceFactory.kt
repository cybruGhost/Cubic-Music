package app.it.fast4x.rimusic.service.modern

import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MediaSourceFactory
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * A radio manifest and its segments must use the same direct HTTP data source. Only the
 * first request carries the radio MediaItem's cache key; HLS segment requests do not.
 * Routing by MediaItem here keeps those requests out of Cubic's YouTube resolver/cache.
 */
@UnstableApi
internal class RadioAwareMediaSourceFactory(
    private val music: DefaultMediaSourceFactory,
    private val radio: DefaultMediaSourceFactory,
) : MediaSourceFactory {
    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSourceFactory = apply {
        music.setDrmSessionManagerProvider(provider)
        radio.setDrmSessionManagerProvider(provider)
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSourceFactory = apply {
        music.setLoadErrorHandlingPolicy(policy)
        radio.setLoadErrorHandlingPolicy(policy)
    }

    override fun getSupportedTypes(): IntArray = (music.supportedTypes + radio.supportedTypes)
        .distinct()
        .toIntArray()

    override fun createMediaSource(mediaItem: MediaItem): MediaSource =
        (if (mediaItem.isOnlineRadio) radio else music).createMediaSource(mediaItem)
}
