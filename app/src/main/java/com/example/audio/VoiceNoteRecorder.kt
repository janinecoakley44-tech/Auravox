package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val REC_TAG = "VoiceNoteRecorder"
private const val SAMPLE_RATE = 16_000

data class RecordedVoiceNote(
    val wavBytes: ByteArray,
    val durationSec: Int
)

class VoiceNoteRecorder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: AudioRecord? = null
    private var readJob: Job? = null
    private var pcmBuffer = ByteArrayOutputStream()
    private var recordStartMs: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        if (_isRecording.value) return true

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val instance = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (ex: Exception) {
            Log.e(REC_TAG, "Failed to initialize AudioRecord", ex)
            return false
        }

        if (instance.state != AudioRecord.STATE_INITIALIZED) {
            instance.release()
            return false
        }

        pcmBuffer = ByteArrayOutputStream()
        recordStartMs = System.currentTimeMillis()
        _elapsedSec.value = 0
        _rmsLevel.value = 0f
        _isRecording.value = true
        recorder = instance

        instance.startRecording()
        readJob = scope.launch {
            val chunk = ByteArray(minBuf)
            while (isActive && _isRecording.value) {
                val read = instance.read(chunk, 0, chunk.size)
                if (read > 0) {
                    synchronized(pcmBuffer) {
                        pcmBuffer.write(chunk, 0, read)
                    }
                    _rmsLevel.value = computeChunkRms(chunk, read)
                    _elapsedSec.value = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt()
                }
            }
        }
        return true
    }

    fun stopAndBuildWav(): RecordedVoiceNote? {
        if (!_isRecording.value) return null
        _isRecording.value = false
        readJob?.cancel()
        readJob = null

        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _rmsLevel.value = 0f

        val rawPcm = synchronized(pcmBuffer) { pcmBuffer.toByteArray() }
        val durationSec = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt().coerceAtLeast(1)
        if (rawPcm.size < 1600) return null

        val wavBytes = wrapPcmAsWav(rawPcm, SAMPLE_RATE, 1, 16)
        return RecordedVoiceNote(wavBytes = wavBytes, durationSec = durationSec)
    }

    fun cancel() {
        _isRecording.value = false
        readJob?.cancel()
        readJob = null
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _rmsLevel.value = 0f
        _elapsedSec.value = 0
    }

    fun destroy() {
        cancel()
        scope.cancel()
    }

    private fun computeChunkRms(bytes: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        val bb = ByteBuffer.wrap(bytes, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        val samples = length / 2
        for (i in 0 until samples) {
            val s = bb.getShort(i * 2).toFloat() / 32768f
            sumSq += (s * s).toDouble()
        }
        val rms = sqrt(sumSq / samples).toFloat()
        return (rms * 4.5f).coerceIn(0f, 1f)
    }

    private fun wrapPcmAsWav(
        pcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val totalDataLen = pcm.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        return header + pcm
    }
}
