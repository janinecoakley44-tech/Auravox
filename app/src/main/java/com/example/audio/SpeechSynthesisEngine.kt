package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.model.LiveVisemeState
import com.example.model.SpeechChunkPayload
import com.example.model.SynthesizedWav
import com.example.model.VisemeFrame
import com.example.model.VoiceOption
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

private const val ENGINE_TAG = "SpeechSynthesisEngine"

class SpeechSynthesisEngine(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var tts: TextToSpeech? = null
    private val readySignal = CompletableDeferred<Boolean>()
    private val synthesisWaiters = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val speakWaiters = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    @Volatile
    private var muted: Boolean = false

    @Volatile
    private var speechRate: Float = 1.02f

    @Volatile
    private var voicePitch: Float = 1.02f

    @Volatile
    private var activeTrack: AudioTrack? = null

    private var visemeLoopJob: Job? = null

    private val _liveViseme = MutableStateFlow(LiveVisemeState())
    val liveViseme: StateFlow<LiveVisemeState> = _liveViseme.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _selectedVoiceName = MutableStateFlow("Auto Natural Voice")
    val selectedVoiceName: StateFlow<String> = _selectedVoiceName.asStateFlow()

    private var cachedSystemVoices: List<Voice> = emptyList()

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.let { engine ->
                        val langStatus = engine.setLanguage(Locale.US)
                        if (langStatus == TextToSpeech.LANG_MISSING_DATA ||
                            langStatus == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            engine.language = Locale.getDefault()
                        }
                        engine.setSpeechRate(speechRate)
                        engine.setPitch(voicePitch)
                        registerCallbacks(engine)
                        discoverHighQualityVoices(engine)
                    }
                    readySignal.complete(true)
                } else {
                    Log.w(ENGINE_TAG, "TTS failed to initialize: status=$status")
                    readySignal.complete(false)
                }
            }
        } catch (ex: Exception) {
            Log.e(ENGINE_TAG, "TTS construction error", ex)
            readySignal.complete(false)
        }
    }

    private fun discoverHighQualityVoices(engine: TextToSpeech) {
        try {
            val allVoices = engine.voices?.toList().orEmpty()
            val englishVoices = allVoices
                .filter { it.locale.language == Locale.getDefault().language || it.locale.language == "en" }
                .sortedWith(
                    compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                        .thenByDescending { it.quality }
                        .thenBy { it.name }
                )
            cachedSystemVoices = englishVoices

            val bestVoice = englishVoices.firstOrNull { !it.isNetworkConnectionRequired && it.quality >= Voice.QUALITY_NORMAL }
                ?: englishVoices.firstOrNull()

            if (bestVoice != null) {
                engine.voice = bestVoice
                _selectedVoiceName.value = formatVoiceDisplayName(bestVoice)
            }

            _availableVoices.value = englishVoices.take(8).map { v ->
                VoiceOption(
                    id = v.name,
                    displayName = formatVoiceDisplayName(v),
                    qualityLabel = when {
                        v.quality >= Voice.QUALITY_VERY_HIGH -> "HD Neural"
                        v.quality >= Voice.QUALITY_HIGH -> "High"
                        else -> "Standard"
                    },
                    isLocal = !v.isNetworkConnectionRequired
                )
            }
        } catch (ex: Exception) {
            Log.w(ENGINE_TAG, "Could not enumerate TTS voices", ex)
        }
    }

    private fun formatVoiceDisplayName(voice: Voice): String {
        val localeTag = "${voice.locale.language.uppercase()}-${voice.locale.country}"
        val shortCode = voice.name
            .substringAfter("-x-")
            .substringBefore("-local")
            .substringBefore("-network")
            .take(10)
            .uppercase()
        return if (shortCode.isNotBlank()) "$localeTag ($shortCode)" else localeTag
    }

    fun selectVoice(voiceId: String) {
        val match = cachedSystemVoices.firstOrNull { it.name == voiceId } ?: return
        tts?.voice = match
        _selectedVoiceName.value = formatVoiceDisplayName(match)
    }

    private fun registerCallbacks(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                val id = utteranceId ?: return
                synthesisWaiters.remove(id)?.complete(true)
                speakWaiters.remove(id)?.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val id = utteranceId ?: return
                synthesisWaiters.remove(id)?.complete(false)
                speakWaiters.remove(id)?.complete(Unit)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val id = utteranceId ?: return
                synthesisWaiters.remove(id)?.complete(false)
                speakWaiters.remove(id)?.complete(Unit)
            }
        })
    }

    fun configureVoice(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.6f, 1.8f)
        voicePitch = pitch.coerceIn(0.6f, 1.6f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(voicePitch)
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            stopActivePlaybackOnly()
        }
    }

    /**
     * Synthesizes real PCM audio bytes for the sentence so we get authentic byte counts,
     * true duration, and a 20ms RMS acoustic envelope before playback begins.
     */
    suspend fun synthesizeChunkAudio(baseChunk: SpeechChunkPayload): SpeechChunkPayload {
        val ready = readySignal.await()
        val engine = tts ?: return baseChunk
        if (!ready) return baseChunk

        return withContext(Dispatchers.IO) {
            val wavFile = File(appContext.cacheDir, "tts_${baseChunk.id}.wav")
            try {
                val synthId = "synth_${baseChunk.id}"
                val waiter = CompletableDeferred<Boolean>()
                synthesisWaiters[synthId] = waiter

                engine.setSpeechRate(speechRate)
                engine.setPitch(voicePitch)

                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, synthId)
                }
                val result = engine.synthesizeToFile(baseChunk.text, params, wavFile, synthId)
                if (result != TextToSpeech.SUCCESS) {
                    synthesisWaiters.remove(synthId)
                    return@withContext baseChunk
                }

                // Wait up to 4s for local WAV file synthesis
                val waitGuard = scope.launch {
                    delay(4_000L)
                    if (!waiter.isCompleted) {
                        synthesisWaiters.remove(synthId)
                        waiter.complete(false)
                    }
                }
                val ok = waiter.await()
                waitGuard.cancel()

                if (!ok) return@withContext baseChunk
                val parsed = WavAudioParser.parseWavFile(wavFile) ?: return@withContext baseChunk

                // Stretch phonetic visemes to match exact synthesized WAV duration
                val scale = if (baseChunk.estimatedDurationSec > 0.05) {
                    parsed.durationSec / baseChunk.estimatedDurationSec
                } else {
                    1.0
                }
                val alignedVisemes = baseChunk.visemes.map { frame ->
                    frame.copy(t = frame.t * scale)
                }

                baseChunk.copy(
                    audioByteCount = parsed.pcmBytes.size,
                    estimatedDurationSec = parsed.durationSec,
                    visemes = alignedVisemes,
                    synthesizedWav = parsed
                )
            } catch (ex: Exception) {
                Log.w(ENGINE_TAG, "WAV synthesis fallback for chunk ${baseChunk.id}", ex)
                baseChunk
            } finally {
                runCatching { wavFile.delete() }
            }
        }
    }

    /**
     * Plays synthesized PCM audio via hardware-timed AudioTrack while driving 60fps
     * viseme + real RMS vocal energy lip-sync locked to AudioTrack.playbackHeadPosition.
     */
    suspend fun playChunk(
        chunk: SpeechChunkPayload,
        onAudioStarted: () -> Unit
    ) {
        val wav = chunk.synthesizedWav
        if (muted || wav == null) {
            onAudioStarted()
            playTimedVisemes(chunk, wav)
            return
        }

        playPcmWithAudioTrack(chunk, wav, onAudioStarted)
    }

    private suspend fun playPcmWithAudioTrack(
        chunk: SpeechChunkPayload,
        wav: SynthesizedWav,
        onAudioStarted: () -> Unit
    ) {
        val channelMask = if (wav.channelCount >= 2) {
            AudioFormat.CHANNEL_OUT_STEREO
        } else {
            AudioFormat.CHANNEL_OUT_MONO
        }
        val minBuf = AudioTrack.getMinBufferSize(
            wav.sampleRate,
            channelMask,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(wav.pcmBytes.size)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(wav.sampleRate)
            .setChannelMask(channelMask)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(minBuf, wav.pcmBytes.size))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (ex: Exception) {
            Log.w(ENGINE_TAG, "AudioTrack init failed, falling back to TTS speak", ex)
            speakFallback(chunk, onAudioStarted)
            return
        }

        activeTrack = track
        try {
            val written = track.write(wav.pcmBytes, 0, wav.pcmBytes.size)
            if (written <= 0) {
                track.release()
                activeTrack = null
                speakFallback(chunk, onAudioStarted)
                return
            }

            val totalFrames = wav.pcmBytes.size / (2 * wav.channelCount)
            track.play()
            onAudioStarted()

            while (currentCoroutineContext().isActive) {
                if (muted) break
                val headFrames = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                val elapsedSec = headFrames.toDouble() / wav.sampleRate.toDouble()
                emitAcousticVisemeFrame(chunk.visemes, wav.rmsEnvelope, elapsedSec, chunk.text)

                if (headFrames >= totalFrames ||
                    track.playState != AudioTrack.PLAYSTATE_PLAYING
                ) {
                    break
                }
                delay(16L)
            }
        } finally {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
            if (activeTrack === track) {
                activeTrack = null
            }
            resetViseme(chunk.text)
        }
    }

    private suspend fun speakFallback(
        chunk: SpeechChunkPayload,
        onAudioStarted: () -> Unit
    ) {
        val engine = tts
        if (engine == null || muted) {
            onAudioStarted()
            playTimedVisemes(chunk, null)
            return
        }

        val done = CompletableDeferred<Unit>()
        speakWaiters[chunk.id] = done
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, chunk.id)
        }
        val queued = engine.speak(chunk.text, TextToSpeech.QUEUE_ADD, params, chunk.id)
        if (queued == TextToSpeech.ERROR) {
            speakWaiters.remove(chunk.id)
            onAudioStarted()
            playTimedVisemes(chunk, null)
            return
        }

        onAudioStarted()
        val syncJob = scope.launch {
            val start = System.currentTimeMillis()
            while (isActive && !done.isCompleted) {
                emitAcousticVisemeFrame(
                    frames = chunk.visemes,
                    rmsEnvelope = null,
                    timeSec = (System.currentTimeMillis() - start) / 1000.0,
                    sentence = chunk.text
                )
                delay(16L)
            }
        }
        try {
            done.await()
        } finally {
            syncJob.cancel()
            speakWaiters.remove(chunk.id)
            resetViseme(chunk.text)
        }
    }

    private suspend fun playTimedVisemes(chunk: SpeechChunkPayload, wav: SynthesizedWav?) {
        val durationMs = max(350L, (chunk.estimatedDurationSec * 1000.0).toLong())
        val startMs = System.currentTimeMillis()
        while (currentCoroutineContext().isActive) {
            val elapsedMs = System.currentTimeMillis() - startMs
            if (elapsedMs >= durationMs) break
            emitAcousticVisemeFrame(
                frames = chunk.visemes,
                rmsEnvelope = wav?.rmsEnvelope,
                timeSec = elapsedMs / 1000.0,
                sentence = chunk.text
            )
            delay(16L)
        }
        resetViseme(chunk.text)
    }

    private fun emitAcousticVisemeFrame(
        frames: List<VisemeFrame>,
        rmsEnvelope: FloatArray?,
        timeSec: Double,
        sentence: String
    ) {
        if (frames.isEmpty()) return
        val idx = frames.indexOfLast { it.t <= timeSec }.coerceAtLeast(0)
        val current = frames[idx]
        val next = frames.getOrNull(idx + 1) ?: current

        val deltaT = (next.t - current.t).coerceAtLeast(0.001)
        val alpha = if (next === current) 0f else ((timeSec - current.t) / deltaT).toFloat().coerceIn(0f, 1f)

        val a = current.viseme
        val b = next.viseme
        val phoneticWeight = mix(current.weight, next.weight, alpha)
        val dominant = if (alpha > 0.55f) b else a

        // Sample true 20ms RMS acoustic envelope if available
        val acousticEnergy = if (rmsEnvelope != null && rmsEnvelope.isNotEmpty()) {
            val binIdx = (timeSec / 0.020).toInt().coerceIn(0, rmsEnvelope.lastIndex)
            rmsEnvelope[binIdx]
        } else {
            phoneticWeight
        }

        // Fuse phonetic articulation shape with real acoustic energy so micro-pauses close lips cleanly
        val energyGate = if (rmsEnvelope != null) {
            (acousticEnergy * 1.15f).coerceIn(0f, 1f)
        } else {
            phoneticWeight
        }
        val blendedWeight = (phoneticWeight * 0.45f + energyGate * 0.55f).coerceIn(0f, 1f)

        _liveViseme.value = LiveVisemeState(
            viseme = if (energyGate < 0.06f) com.example.model.VisemeType.REST else dominant,
            weight = blendedWeight,
            vocalEnergy = acousticEnergy,
            jawOpen = mix(a.jawOpen, b.jawOpen, alpha) * energyGate,
            mouthWidth = mix(a.mouthWidth, b.mouthWidth, alpha),
            lipRound = mix(a.lipRound, b.lipRound, alpha),
            teethVisible = mix(a.teethVisible, b.teethVisible, alpha) * energyGate,
            lipPress = mix(a.lipPress, b.lipPress, alpha),
            activeSentence = sentence
        )
    }

    fun resetViseme(sentence: String = "") {
        _liveViseme.value = LiveVisemeState(activeSentence = sentence)
    }

    private fun stopActivePlaybackOnly() {
        runCatching {
            activeTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
        activeTrack = null
        tts?.stop()
    }

    fun stop() {
        visemeLoopJob?.cancel()
        synthesisWaiters.values.forEach { it.complete(false) }
        synthesisWaiters.clear()
        speakWaiters.values.forEach { it.complete(Unit) }
        speakWaiters.clear()
        stopActivePlaybackOnly()
        resetViseme()
    }

    fun shutdown() {
        stop()
        scope.cancel()
        tts?.shutdown()
        tts = null
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
