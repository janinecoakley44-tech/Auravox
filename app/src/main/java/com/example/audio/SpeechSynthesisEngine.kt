package com.example.audio

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.LiveVisemeState
import com.example.model.SpeechChunkPayload
import com.example.model.VisemeFrame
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

private const val TTS_TAG = "SpeechSynthesisEngine"

class SpeechSynthesisEngine(context: Context) {

    private val appContext = context.applicationContext
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var ttsEngine: TextToSpeech? = null
    private val initReady = CompletableDeferred<Boolean>()
    private val activeUtterances = ConcurrentHashMap<String, ActiveUtterance>()

    @Volatile
    private var muted: Boolean = false

    @Volatile
    private var rate: Float = 1.05f

    @Volatile
    private var pitch: Float = 1.02f

    private var frameLoopJob: Job? = null

    private val _liveViseme = MutableStateFlow(LiveVisemeState())
    val liveViseme: StateFlow<LiveVisemeState> = _liveViseme.asStateFlow()

    private class ActiveUtterance(
        val chunk: SpeechChunkPayload,
        val onAudioStarted: () -> Unit,
        val doneSignal: CompletableDeferred<Unit>
    ) {
        @Volatile
        var wordStartOffset: Int = -1

        @Volatile
        var wordAnchorMs: Long = 0L

        @Volatile
        var started: Boolean = false
    }

    init {
        try {
            ttsEngine = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsEngine?.let { engine ->
                        val result = engine.setLanguage(Locale.US)
                        if (result == TextToSpeech.LANG_MISSING_DATA ||
                            result == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            engine.language = Locale.getDefault()
                        }
                        engine.setSpeechRate(rate)
                        engine.setPitch(pitch)
                        registerProgressListener(engine)
                    }
                    initReady.complete(true)
                } else {
                    Log.w(TTS_TAG, "TTS initialization returned status=$status")
                    initReady.complete(false)
                }
            }
        } catch (ex: Exception) {
            Log.e(TTS_TAG, "Unable to create TextToSpeech instance", ex)
            initReady.complete(false)
        }
    }

    private fun registerProgressListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val id = utteranceId ?: return
                val utterance = activeUtterances[id] ?: return
                engineScope.launch {
                    if (!utterance.started) {
                        utterance.started = true
                        utterance.onAudioStarted()
                        launchVisemeLoop(utterance)
                    }
                }
            }

            override fun onRangeStart(
                utteranceId: String?,
                start: Int,
                end: Int,
                frame: Int
            ) {
                val id = utteranceId ?: return
                val utterance = activeUtterances[id] ?: return
                utterance.wordStartOffset = start
                utterance.wordAnchorMs = System.currentTimeMillis()
            }

            override fun onDone(utteranceId: String?) {
                val id = utteranceId ?: return
                activeUtterances.remove(id)?.doneSignal?.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val id = utteranceId ?: return
                activeUtterances.remove(id)?.doneSignal?.complete(Unit)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TTS_TAG, "TTS error code=$errorCode id=$utteranceId")
                val id = utteranceId ?: return
                activeUtterances.remove(id)?.doneSignal?.complete(Unit)
            }
        })
    }

    fun configureVoice(speechRate: Float, voicePitch: Float) {
        rate = speechRate.coerceIn(0.6f, 1.8f)
        pitch = voicePitch.coerceIn(0.6f, 1.6f)
        ttsEngine?.setSpeechRate(rate)
        ttsEngine?.setPitch(pitch)
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            ttsEngine?.stop()
        }
    }

    suspend fun playChunk(
        chunk: SpeechChunkPayload,
        onAudioStarted: () -> Unit
    ) {
        val ready = initReady.await()
        val engine = ttsEngine

        if (muted || !ready || engine == null) {
            onAudioStarted()
            runSilentVisemes(chunk)
            return
        }

        val utterance = ActiveUtterance(
            chunk = chunk,
            onAudioStarted = onAudioStarted,
            doneSignal = CompletableDeferred()
        )
        activeUtterances[chunk.id] = utterance

        engine.setSpeechRate(rate)
        engine.setPitch(pitch)

        val bundle = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, chunk.id)
        }
        val queued = engine.speak(chunk.text, TextToSpeech.QUEUE_ADD, bundle, chunk.id)
        if (queued == TextToSpeech.ERROR) {
            activeUtterances.remove(chunk.id)
            onAudioStarted()
            runSilentVisemes(chunk)
            return
        }

        try {
            val timeoutMs = ((chunk.estimatedDurationSec * 1000.0) + 6000.0).toLong()
            val timeoutGuard = engineScope.launch {
                delay(timeoutMs)
                if (!utterance.doneSignal.isCompleted) {
                    activeUtterances.remove(chunk.id)
                    utterance.doneSignal.complete(Unit)
                }
            }
            utterance.doneSignal.await()
            timeoutGuard.cancel()
        } finally {
            activeUtterances.remove(chunk.id)
            frameLoopJob?.cancel()
        }
    }

    private fun launchVisemeLoop(utterance: ActiveUtterance) {
        frameLoopJob?.cancel()
        frameLoopJob = engineScope.launch {
            val frames = utterance.chunk.visemes
            if (frames.isEmpty()) return@launch
            val beginMs = System.currentTimeMillis()
            var lastWordChar = -1
            var anchorSec = 0.0

            while (isActive && !utterance.doneSignal.isCompleted) {
                val nowMs = System.currentTimeMillis()
                val charIdx = utterance.wordStartOffset
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    charIdx >= 0 &&
                    charIdx != lastWordChar
                ) {
                    lastWordChar = charIdx
                    val target = frames.firstOrNull { it.charOffset >= charIdx }
                    if (target != null) {
                        anchorSec = target.t
                    }
                }

                val elapsedSec = if (lastWordChar >= 0 && utterance.wordAnchorMs > 0L) {
                    anchorSec + ((nowMs - utterance.wordAnchorMs) / 1000.0)
                } else {
                    (nowMs - beginMs) / 1000.0
                }

                updateInterpolatedViseme(frames, elapsedSec, utterance.chunk.text)
                delay(16L)
            }
            resetViseme(utterance.chunk.text)
        }
    }

    private suspend fun runSilentVisemes(chunk: SpeechChunkPayload) {
        val frames = chunk.visemes
        if (frames.isEmpty()) return
        val durationMs = max(350L, (chunk.estimatedDurationSec * 1000.0).toLong())
        val beginMs = System.currentTimeMillis()

        while (currentCoroutineContext().isActive) {
            val elapsed = System.currentTimeMillis() - beginMs
            if (elapsed >= durationMs) break
            updateInterpolatedViseme(frames, elapsed / 1000.0, chunk.text)
            delay(16L)
        }
        resetViseme(chunk.text)
    }

    private fun updateInterpolatedViseme(
        frames: List<VisemeFrame>,
        timeSec: Double,
        sentence: String
    ) {
        val currentIdx = frames.indexOfLast { it.t <= timeSec }.coerceAtLeast(0)
        val current = frames[currentIdx]
        val next = frames.getOrNull(currentIdx + 1) ?: current

        val deltaT = (next.t - current.t).coerceAtLeast(0.001)
        val blend = if (next === current) 0f else ((timeSec - current.t) / deltaT).toFloat().coerceIn(0f, 1f)

        val from = current.viseme
        val to = next.viseme
        val blendedWeight = mix(current.weight, next.weight, blend)
        val dominant = if (blend > 0.55f) to else from

        _liveViseme.value = LiveVisemeState(
            viseme = dominant,
            weight = blendedWeight,
            jawOpen = mix(from.jawOpen * current.weight, to.jawOpen * next.weight, blend),
            mouthWidth = mix(from.mouthWidth, to.mouthWidth, blend),
            lipRound = mix(from.lipRound, to.lipRound, blend),
            teethVisible = mix(from.teethVisible * current.weight, to.teethVisible * next.weight, blend),
            lipPress = mix(from.lipPress, to.lipPress, blend),
            activeSentence = sentence
        )
    }

    fun resetViseme(sentence: String = "") {
        _liveViseme.value = LiveVisemeState(activeSentence = sentence)
    }

    fun stop() {
        frameLoopJob?.cancel()
        activeUtterances.values.forEach { it.doneSignal.complete(Unit) }
        activeUtterances.clear()
        ttsEngine?.stop()
        resetViseme()
    }

    fun shutdown() {
        stop()
        engineScope.cancel()
        ttsEngine?.shutdown()
        ttsEngine = null
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
