package app.it.fast4x.rimusic.service


import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.applyCanvas
import app.it.fast4x.rimusic.appContext
import timber.log.Timber
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

//context(Context)
class BitmapProvider(
    private val scope: CoroutineScope,
    private val bitmapSize: Int,
    private val colorProvider: (isSystemInDarkMode: Boolean) -> Int
) {
    // Removed private val imageLoader

    var lastUri: Uri? = null
        private set

    var lastBitmap: Bitmap? = null
    private var lastIsSystemInDarkMode = false

    private var loadJob: Job? = null

    private lateinit var defaultBitmap: Bitmap

    val bitmap: Bitmap
        get() = validBitmapOrNull(lastBitmap) ?: defaultBitmap

    var listener: ((Bitmap?) -> Unit)? = null
        set(value) {
            field = value
            value?.invoke(lastBitmap)
        }

    init {
        setDefaultBitmap()
    }

    fun setDefaultBitmap(): Boolean {
        val isSystemInDarkMode = appContext().resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        if (::defaultBitmap.isInitialized && isSystemInDarkMode == lastIsSystemInDarkMode) return false

        lastIsSystemInDarkMode = isSystemInDarkMode

        runCatching {
            defaultBitmap =
                Bitmap.createBitmap(bitmapSize, bitmapSize, Bitmap.Config.ARGB_8888).applyCanvas {
                    drawColor(colorProvider(isSystemInDarkMode))
                }
        }.onFailure {
            Timber.e("Failed set default bitmap in BitmapProvider ${it.stackTraceToString()}")
        }

        return lastBitmap == null
    }

    fun load(uri: Uri?, onDone: (Bitmap) -> Unit) {
        // If URI is null, use the default bitmap
        if (uri == null) {
            lastUri = null
            lastBitmap = null
            onDone(bitmap)
            return
        }
        
        if (lastUri == uri) {
            onDone(bitmap)
            return
        }

        loadJob?.cancel()
        lastUri = uri
        // Never show the previous track's cover while the new artwork is loading.
        lastBitmap = null

        loadJob = scope.launch(Dispatchers.IO) {
            try {
                val loadedBitmap: Bitmap? = ImageCacheFactory.loadBitmap(uri.toString(), allowHardware = false)
                    ?.let { source ->
                        val largestSide = maxOf(source.width, source.height)
                        if (largestSide <= bitmapSize) source else {
                            val scale = bitmapSize.toFloat() / largestSide
                            Bitmap.createScaledBitmap(
                                source,
                                (source.width * scale).toInt().coerceAtLeast(1),
                                (source.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        }
                    }
                
                withContext(Dispatchers.Main) {
                    if (lastUri != uri) return@withContext
                    lastBitmap = validBitmapOrNull(loadedBitmap)
                    val safeBitmap = bitmap
                    onDone(safeBitmap)
                    listener?.invoke(validBitmapOrNull(lastBitmap))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e("Failed to load bitmap ${e.stackTraceToString()}")
                withContext(Dispatchers.Main) {
                    if (lastUri != uri) return@withContext
                    lastBitmap = null
                    val safeBitmap = bitmap
                    onDone(safeBitmap)
                    listener?.invoke(null)
                }
            }
        }
    }

    private fun validBitmapOrNull(bitmap: Bitmap?): Bitmap? {
        if (bitmap == null) return null
        if (bitmap.isRecycled) return null
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        return bitmap
    }
}
