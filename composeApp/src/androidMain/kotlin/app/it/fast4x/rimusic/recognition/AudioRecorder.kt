package app.it.fast4x.rimusic.recognition

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max

class AudioRecorder(private val scope: CoroutineScope) {
    private var instance: AudioRecord? = null
    private var job: Job? = null
    private val _active = MutableStateFlow(false)
    private val _duration = MutableStateFlow(0)
    private val _buffer = MutableStateFlow(ByteArray(0))

    val active = _active.asStateFlow()
    val duration = _duration.asStateFlow()
    val buffer = _buffer.asStateFlow()

    @Synchronized
    fun start() {
        if (_active.value) return
        reset()
        var recorder: AudioRecord? = null
        try {
            val source = AudioRecord(
                MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                CHANNEL_CONFIG, AUDIO_FORMAT, BUFFER_SIZE
            )
            recorder = source
            check(source.state == AudioRecord.STATE_INITIALIZED)
            source.startRecording()
            check(source.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            instance = source
            _active.value = true
            job = scope.launch(Dispatchers.IO) { loop(source) }.also { recordingJob ->
                recordingJob.invokeOnCompletion {
                    runCatching { source.stop() }
                    runCatching { source.release() }
                    synchronized(this@AudioRecorder) {
                        if (instance === source) {
                            instance = null
                            _active.value = false
                        }
                    }
                }
            }
        } catch (error: Exception) {
            runCatching { recorder?.release() }
            instance = null
            reset()
        }
    }

    @Synchronized
    fun stop() {
        val source = instance
        instance = null
        job?.cancel()
        job = null
        // Unblock AudioRecord.read now; cleanup must also work after the UI scope is cancelled.
        runCatching { source?.stop() }
        reset()
    }

    private suspend fun loop(source: AudioRecord) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(BUFFER_SIZE)
        try {
            while (coroutineContext.isActive && out.size() < MAX_SAMPLE_BYTES) {
                val read = source.read(chunk, 0, minOf(chunk.size, MAX_SAMPLE_BYTES - out.size()))
                if (read < 0) break
                if (read == 0) {
                    delay(10)
                    continue
                }
                out.write(chunk, 0, read)
                synchronized(this) {
                    if (instance !== source) return
                    _buffer.value = out.toByteArray()
                    _duration.value = out.size() / (SAMPLE_RATE * SAMPLE_WIDTH)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("AudioRecorder", "Microphone recording stopped", error)
        }
    }

    private fun reset() {
        _active.value = false
        _duration.value = 0
        _buffer.value = ByteArray(0)
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val SAMPLE_WIDTH = 2
        private const val MAX_SAMPLE_BYTES = SAMPLE_RATE * SAMPLE_WIDTH * 12
        private val BUFFER_SIZE = max(
            AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT) * 2,
            SAMPLE_RATE * SAMPLE_WIDTH
        )
    }
}
