package com.example.audio

import com.example.model.SynthesizedWav
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.sqrt

object WavAudioParser {

    fun parseWavFile(file: File): SynthesizedWav? {
        if (!file.exists() || file.length() < 44L) return null
        val bytes = file.readBytes()
        if (bytes.size < 44) return null

        // Verify RIFF / WAVE header
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") return null

        var sampleRate = 22050
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        var cursor = 12
        while (cursor + 8 <= bytes.size) {
            val chunkId = String(bytes, cursor, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, cursor + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            val payloadStart = cursor + 8

            if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (chunkSize >= 16) {
                        val fmt = ByteBuffer.wrap(bytes, payloadStart, 16)
                            .order(ByteOrder.LITTLE_ENDIAN)
                        fmt.short // audioFormat
                        channels = fmt.short.toInt().coerceAtLeast(1)
                        sampleRate = fmt.int.coerceAtLeast(8000)
                        fmt.int // byteRate
                        fmt.short // blockAlign
                        bitsPerSample = fmt.short.toInt().coerceAtLeast(8)
                    }
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataSize = chunkSize
                    break
                }
            }
            cursor = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || dataSize <= 0 || bitsPerSample != 16) return null
        val pcmBytes = bytes.copyOfRange(dataOffset, (dataOffset + dataSize).coerceAtMost(bytes.size))
        val totalFrames = pcmBytes.size / (2 * channels)
        if (totalFrames <= 0) return null

        val durationSec = totalFrames.toDouble() / sampleRate.toDouble()
        val rmsEnvelope = computeRmsEnvelope(pcmBytes, sampleRate, channels)

        return SynthesizedWav(
            pcmBytes = pcmBytes,
            sampleRate = sampleRate,
            channelCount = channels,
            durationSec = durationSec,
            rmsEnvelope = rmsEnvelope
        )
    }

    /**
     * Computes normalized 20ms RMS vocal energy bins (0.0f..1.0f) directly from 16-bit PCM.
     */
    private fun computeRmsEnvelope(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int
    ): FloatArray {
        val framesPerBin = max(1, (sampleRate * 0.020).toInt())
        val bytesPerFrame = 2 * channels
        val totalFrames = pcmBytes.size / bytesPerFrame
        val binCount = max(1, (totalFrames + framesPerBin - 1) / framesPerBin)
        val rawBins = FloatArray(binCount)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        var maxRms = 0.001f
        for (bin in 0 until binCount) {
            val startFrame = bin * framesPerBin
            val endFrame = minOf(totalFrames, startFrame + framesPerBin)
            var sumSq = 0.0
            var count = 0
            for (f in startFrame until endFrame) {
                val byteIdx = f * bytesPerFrame
                if (byteIdx + 1 < pcmBytes.size) {
                    val sample = bb.getShort(byteIdx).toFloat() / 32768f
                    sumSq += (sample * sample).toDouble()
                    count++
                }
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            rawBins[bin] = rms
            if (rms > maxRms) maxRms = rms
        }

        // Normalize dynamically with gentle noise-floor gate so pauses cleanly close the lips
        val floor = 0.018f
        val scale = max(maxRms, 0.08f)
        return FloatArray(binCount) { idx ->
            val v = rawBins[idx]
            if (v < floor) 0f else ((v - floor) / (scale - floor)).coerceIn(0f, 1f)
        }
    }
}
