package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiSentenceStreamer
import com.example.ai.StreamEvent
import com.example.audio.SpeechSynthesisEngine
import com.example.audio.VisemeGenerator
import com.example.model.AvatarPersona
import com.example.model.AvatarPersonas
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.LiveVisemeState
import com.example.model.PipelineEventLog
import com.example.model.PipelineTelemetry
import com.example.model.SpeechChunkPayload
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

private const val VM_TAG = "DigitalHumanViewModel"

data class DigitalHumanUiState(
    val avatarState: AvatarState = AvatarState.IDLE,
    val selectedPersona: AvatarPersona = AvatarPersonas.defaultList.first(),
    val messages: List<ChatMessage> = emptyList(),
    val telemetry: PipelineTelemetry = PipelineTelemetry(),
    val eventLogs: List<PipelineEventLog> = emptyList(),
    val isMuted: Boolean = false,
    val speechRate: Float = AvatarPersonas.defaultList.first().speechRate,
    val draftInput: String = "",
    val isListening: Boolean = false,
    val errorMessage: String? = null
)

class DigitalHumanViewModel(application: Application) : AndroidViewModel(application) {

    private val sentenceStreamer = GeminiSentenceStreamer()
    private val speechEngine = SpeechSynthesisEngine(application.applicationContext)

    private val conversationHistory = mutableListOf<Content>()
    private val logSequence = AtomicLong(0L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private var activeTurnJob: Job? = null

    private val _uiState = MutableStateFlow(DigitalHumanUiState())
    val uiState: StateFlow<DigitalHumanUiState> = _uiState.asStateFlow()

    val liveViseme: StateFlow<LiveVisemeState> = speechEngine.liveViseme

    init {
        val persona = _uiState.value.selectedPersona
        speechEngine.configureVoice(persona.speechRate, persona.pitch)
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    fun updateDraftInput(text: String) {
        _uiState.update { it.copy(draftInput = text) }
    }

    fun selectPersona(persona: AvatarPersona) {
        stopCurrentTurn()
        speechEngine.configureVoice(persona.speechRate, persona.pitch)
        _uiState.update {
            it.copy(
                selectedPersona = persona,
                speechRate = persona.speechRate,
                errorMessage = null
            )
        }
    }

    fun updateSpeechRate(newRate: Float) {
        val clamped = newRate.coerceIn(0.75f, 1.5f)
        speechEngine.configureVoice(clamped, _uiState.value.selectedPersona.pitch)
        _uiState.update { it.copy(speechRate = clamped) }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        speechEngine.setMuted(nextMuted)
        _uiState.update { it.copy(isMuted = nextMuted) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onVoiceListeningChanged(listening: Boolean) {
        _uiState.update { current ->
            val nextAvatarState = when {
                listening -> AvatarState.LISTENING
                current.avatarState == AvatarState.LISTENING -> AvatarState.IDLE
                else -> current.avatarState
            }
            current.copy(isListening = listening, avatarState = nextAvatarState)
        }
    }

    fun onVoicePartial(partial: String) {
        _uiState.update { it.copy(draftInput = partial) }
    }

    fun onVoiceFinal(spokenText: String) {
        _uiState.update { it.copy(draftInput = "", isListening = false) }
        submitUserTurn(spokenText)
    }

    fun onVoiceError(message: String) {
        _uiState.update { current ->
            val nextAvatarState = if (current.avatarState == AvatarState.LISTENING) {
                AvatarState.IDLE
            } else {
                current.avatarState
            }
            current.copy(
                isListening = false,
                avatarState = nextAvatarState,
                errorMessage = message
            )
        }
    }

    fun clearConversation() {
        stopCurrentTurn()
        conversationHistory.clear()
        _uiState.update {
            it.copy(
                messages = emptyList(),
                telemetry = PipelineTelemetry(),
                eventLogs = emptyList(),
                errorMessage = null
            )
        }
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    fun stopCurrentTurn() {
        activeTurnJob?.cancel()
        activeTurnJob = null
        speechEngine.stop()
        _uiState.update { current ->
            val finalizedMessages = current.messages.map { msg ->
                if (msg.isStreaming && msg.text.isBlank()) {
                    msg.copy(text = "(Interrupted)", isStreaming = false)
                } else {
                    msg.copy(isStreaming = false)
                }
            }
            current.copy(
                avatarState = AvatarState.IDLE,
                messages = finalizedMessages,
                telemetry = current.telemetry.copy(queuedSentences = 0)
            )
        }
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    fun submitUserTurn(rawPrompt: String? = null) {
        val userText = (rawPrompt ?: _uiState.value.draftInput).trim()
        if (userText.isEmpty()) return

        // Interrupt any active turn cleanly before starting the new turn
        activeTurnJob?.cancel()
        speechEngine.stop()

        val userMsgId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        val persona = _uiState.value.selectedPersona
        val activeRate = _uiState.value.speechRate
        val historySnapshot = conversationHistory.toList()

        _uiState.update { current ->
            current.copy(
                draftInput = if (rawPrompt == null) "" else current.draftInput,
                avatarState = AvatarState.THINKING,
                errorMessage = null,
                messages = current.messages +
                    ChatMessage(id = userMsgId, isUser = true, text = userText) +
                    ChatMessage(id = assistantMsgId, isUser = false, text = "", isStreaming = true),
                telemetry = PipelineTelemetry(
                    activeModel = "gemini-4-hydrogen",
                    queuedSentences = 0,
                    totalChunksSent = 0
                )
            )
        }

        appendEventLog("state", JSONObject().put("type", "state").put("state", "thinking"))

        activeTurnJob = viewModelScope.launch {
            val turnStartMs = System.currentTimeMillis()
            var finalAssistantText = ""
            var firstSentenceLogged = false
            var firstAudioLogged = false

            try {
                coroutineScope {
                    val speechQueue = Channel<SpeechChunkPayload>(Channel.UNLIMITED)

                    val consumerJob = launch {
                        for (chunk in speechQueue) {
                            _uiState.update { state ->
                                state.copy(
                                    telemetry = state.telemetry.copy(
                                        queuedSentences = (state.telemetry.queuedSentences - 1).coerceAtLeast(0)
                                    )
                                )
                            }

                            speechEngine.playChunk(chunk) {
                                if (!firstAudioLogged) {
                                    firstAudioLogged = true
                                    val ttfa = System.currentTimeMillis() - turnStartMs
                                    _uiState.update { state ->
                                        state.copy(
                                            avatarState = AvatarState.SPEAKING,
                                            telemetry = state.telemetry.copy(ttfaMs = ttfa)
                                        )
                                    }
                                    appendEventLog(
                                        "state",
                                        JSONObject().put("type", "state").put("state", "speaking")
                                    )
                                }
                            }
                        }
                    }

                    try {
                        sentenceStreamer.streamLlmSentences(
                            history = historySnapshot,
                            userText = userText,
                            persona = persona,
                            turnStartMs = turnStartMs
                        ).collect { event ->
                            when (event) {
                                is StreamEvent.ModelSelected -> {
                                    _uiState.update { state ->
                                        state.copy(
                                            telemetry = state.telemetry.copy(activeModel = event.modelName)
                                        )
                                    }
                                }

                                is StreamEvent.FirstToken -> {
                                    _uiState.update { state ->
                                        state.copy(
                                            telemetry = state.telemetry.copy(ttftMs = event.elapsedMs)
                                        )
                                    }
                                }

                                is StreamEvent.PartialText -> {
                                    updateAssistantMessage(assistantMsgId, event.fullTextSoFar, isStreaming = true)
                                }

                                is StreamEvent.SentenceReady -> {
                                    val chunk = VisemeGenerator.buildSpeechChunk(event.sentence, activeRate)
                                    if (!firstSentenceLogged) {
                                        firstSentenceLogged = true
                                        _uiState.update { state ->
                                            state.copy(
                                                telemetry = state.telemetry.copy(ttfsMs = event.elapsedMs)
                                            )
                                        }
                                    }
                                    _uiState.update { state ->
                                        state.copy(
                                            telemetry = state.telemetry.copy(
                                                queuedSentences = state.telemetry.queuedSentences + 1,
                                                totalChunksSent = state.telemetry.totalChunksSent + 1
                                            )
                                        )
                                    }
                                    appendSpeechChunkLog(chunk)
                                    speechQueue.send(chunk)
                                }

                                is StreamEvent.Completed -> {
                                    finalAssistantText = event.fullText
                                }
                            }
                        }
                    } finally {
                        speechQueue.close()
                    }

                    consumerJob.join()
                }

                if (finalAssistantText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(userText) })
                    conversationHistory.add(content("model") { text(finalAssistantText) })
                    updateAssistantMessage(assistantMsgId, finalAssistantText, isStreaming = false)
                } else {
                    removeEmptyAssistantBubble(assistantMsgId)
                    _uiState.update {
                        it.copy(errorMessage = "Model returned an empty response. Please try again.")
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        avatarState = AvatarState.IDLE,
                        telemetry = state.telemetry.copy(queuedSentences = 0)
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Streaming turn timed out", e)
                speechEngine.stop()
                removeEmptyAssistantBubble(assistantMsgId)
                _uiState.update {
                    it.copy(
                        avatarState = AvatarState.IDLE,
                        errorMessage = "Response timed out. Check your connection and try again."
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Digital human turn failed", e)
                speechEngine.stop()
                removeEmptyAssistantBubble(assistantMsgId)
                _uiState.update {
                    it.copy(
                        avatarState = AvatarState.IDLE,
                        errorMessage = e.localizedMessage ?: "Failed to generate response."
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            }
        }
    }

    private fun updateAssistantMessage(id: String, text: String, isStreaming: Boolean) {
        _uiState.update { current ->
            val updated = current.messages.map { msg ->
                if (msg.id == id) msg.copy(text = text, isStreaming = isStreaming) else msg
            }
            current.copy(messages = updated)
        }
    }

    private fun removeEmptyAssistantBubble(id: String) {
        _uiState.update { current ->
            val updated = current.messages.mapNotNull { msg ->
                if (msg.id == id && msg.text.isBlank()) null
                else if (msg.id == id) msg.copy(isStreaming = false)
                else msg
            }
            current.copy(messages = updated)
        }
    }

    private fun appendSpeechChunkLog(chunk: SpeechChunkPayload) {
        val visemeSample = JSONArray()
        chunk.visemes.take(6).forEach { frame ->
            visemeSample.put(
                JSONObject()
                    .put("t", frame.t)
                    .put("viseme", frame.viseme.code)
                    .put("weight", frame.weight.toDouble())
            )
        }
        val payload = JSONObject()
            .put("type", "speech_chunk")
            .put("text", chunk.text)
            .put("audio_bytes", chunk.audioByteCount)
            .put("viseme_count", chunk.visemes.size)
            .put("visemes_preview", visemeSample)
        appendEventLog("speech_chunk", payload)
    }

    private fun appendEventLog(eventType: String, json: JSONObject) {
        val entry = PipelineEventLog(
            id = logSequence.incrementAndGet(),
            timestampLabel = timeFormatter.format(Date()),
            eventType = eventType,
            jsonPayload = json.toString(2)
        )
        _uiState.update { current ->
            current.copy(eventLogs = (listOf(entry) + current.eventLogs).take(40))
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeTurnJob?.cancel()
        speechEngine.shutdown()
    }
}
