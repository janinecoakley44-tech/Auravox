package com.example.ai

import android.util.Log
import com.example.model.AvatarPersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiSentenceStreamer"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val SENTENCE_BOUNDARY_REGEX = Regex("[.!?]+(\\s|$)")
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface StreamEvent {
    data class ModelSelected(val modelName: String) : StreamEvent
    data class FirstToken(val elapsedMs: Long) : StreamEvent
    data class PartialText(val fullTextSoFar: String) : StreamEvent
    data class SentenceReady(val sentence: String, val elapsedMs: Long) : StreamEvent
    data class Completed(val fullText: String) : StreamEvent
}

class GeminiSentenceStreamer {

    private val primaryModels = mutableMapOf<String, GenerativeModel>()
    private val fallbackModels = mutableMapOf<String, GenerativeModel>()

    private fun getModel(
        cache: MutableMap<String, GenerativeModel>,
        modelName: String,
        thinkingLevel: ThinkingLevel,
        persona: AvatarPersona
    ): GenerativeModel {
        return cache.getOrPut(persona.id) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        this.thinkingLevel = thinkingLevel
                    }
                },
                systemInstruction = content {
                    text(persona.systemPrompt)
                }
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    /**
     * Streams LLM tokens and yields complete sentences as boundaries arrive so TTS starts early,
     * with automatic split-timeout failover from gemini-4-hydrogen to gemini-3.5-flash-lite.
     */
    fun streamLlmSentences(
        history: List<Content>,
        userText: String,
        persona: AvatarPersona,
        turnStartMs: Long
    ): Flow<StreamEvent> = flow {
        val primary = getModel(primaryModels, PRIMARY_MODEL, ThinkingLevel.LOW, persona)
        val fallback = getModel(fallbackModels, FALLBACK_MODEL, ThinkingLevel.MINIMAL, persona)

        var emittedAnySentence = false

        suspend fun collectFromModel(model: GenerativeModel, modelName: String): String {
            emit(StreamEvent.ModelSelected(modelName))
            val chat = model.startChat(history = history)
            val sentenceBuffer = StringBuilder()
            val fullAccumulated = StringBuilder()
            var seenFirstToken = false

            chat.sendMessageStream(userText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!seenFirstToken) {
                        seenFirstToken = true
                        emit(StreamEvent.FirstToken(System.currentTimeMillis() - turnStartMs))
                    }
                    sentenceBuffer.append(delta)
                    fullAccumulated.append(delta)
                    emit(StreamEvent.PartialText(fullAccumulated.toString()))

                    // Yield complete sentences as punctuation + whitespace/end arrives
                    var match = SENTENCE_BOUNDARY_REGEX.find(sentenceBuffer)
                    while (match != null) {
                        val endIdx = match.range.last + 1
                        val rawSentence = sentenceBuffer.substring(0, endIdx).trim()
                        sentenceBuffer.delete(0, endIdx)
                        if (rawSentence.isNotEmpty()) {
                            emittedAnySentence = true
                            emit(
                                StreamEvent.SentenceReady(
                                    sentence = cleanForSpeech(rawSentence),
                                    elapsedMs = System.currentTimeMillis() - turnStartMs
                                )
                            )
                        }
                        match = SENTENCE_BOUNDARY_REGEX.find(sentenceBuffer)
                    }
                }
            }

            val tail = sentenceBuffer.toString().trim()
            if (tail.isNotEmpty()) {
                emittedAnySentence = true
                emit(
                    StreamEvent.SentenceReady(
                        sentence = cleanForSpeech(tail),
                        elapsedMs = System.currentTimeMillis() - turnStartMs
                    )
                )
            }

            return fullAccumulated.toString().trim()
        }

        val finalFullText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectFromModel(primary, PRIMARY_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            if (emittedAnySentence) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectFromModel(fallback, FALLBACK_MODEL)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAnySentence || !isTransientAiFailure(e)) {
                throw e
            }
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model hit transient failure; failing over to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectFromModel(fallback, FALLBACK_MODEL)
            }
        }

        emit(StreamEvent.Completed(finalFullText))
    }

    private fun cleanForSpeech(text: String): String {
        return text
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
