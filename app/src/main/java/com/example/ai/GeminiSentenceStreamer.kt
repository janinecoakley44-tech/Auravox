package com.example.ai

import android.util.Log
import com.example.data.CompanionMode
import com.example.data.CustomSkill
import com.example.data.IdentityProfile
import com.example.data.RetainedMemory
import com.example.model.AvatarPersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.CodeExecutionResultPart
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ExecutableCodePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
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
private val CODE_INTENT_REGEX = Regex(
    "\\b(write|run|execute|eval|compute|calculate|script|python|javascript|code|algorithm|prime|fibonacci|factorial|sort)\\b",
    RegexOption.IGNORE_CASE
)

sealed interface StreamEvent {
    data class ModelSelected(val modelName: String) : StreamEvent
    data class FirstToken(val elapsedMs: Long) : StreamEvent
    data class PartialText(val fullTextSoFar: String) : StreamEvent
    data class SentenceReady(val sentence: String, val elapsedMs: Long) : StreamEvent
    data class CodeExecutionObserved(
        val language: String,
        val code: String,
        val outcome: String,
        val output: String
    ) : StreamEvent
    data class LoopGuardTriggered(val reason: String) : StreamEvent
    data class Completed(val fullText: String) : StreamEvent
}

class GeminiSentenceStreamer {

    private val primaryModels = LinkedHashMap<String, GenerativeModel>(12, 0.75f, true)
    private val fallbackModels = LinkedHashMap<String, GenerativeModel>(12, 0.75f, true)

    fun buildEffectiveSystemInstruction(
        persona: AvatarPersona,
        identity: IdentityProfile,
        humanDesign: com.example.model.HumanDesignProfile,
        memories: List<RetainedMemory>,
        skills: List<CustomSkill>,
        shieldEnabled: Boolean
    ): String {
        val modeDirective = when (CompanionMode.safeValueOf(identity.companionMode)) {
            CompanionMode.DIGITAL_TWIN ->
                "Identity Mode: DIGITAL YOU · SELF-MIRROR. Your name is ${identity.avatarName}. " +
                    "Act as an evolving self-mirror of the user: reflect their phrasing, rhythm, mental models, values, and preferences " +
                    "from retained memories while staying strictly truthful and grounded as their digital reflection."
            CompanionMode.COMPANION ->
                "Identity Mode: AI COMPANION. Your name is ${identity.avatarName}. " +
                    "Act as an adaptive, continuously evolving partner to the user whose growth is ongoing and never finished."
        }

        val bioBlock = if (identity.identityBio.isNotBlank()) {
            "Identity Bio: ${identity.identityBio.trim()}"
        } else {
            ""
        }

        val humanDesignBlock =
            "Active Human Design Blueprint: Type=${humanDesign.energyType}, " +
                "Strategy='${humanDesign.strategy}', InnerAuthority='${humanDesign.innerAuthority}', " +
                "Profile='${humanDesign.profileLine}', Signature='${humanDesign.signatureTheme}', " +
                "DefinedCenters=[${humanDesign.definedCenters.joinToString(", ")}]. " +
                "Design Note: ${humanDesign.designNotes}"

        val personalityBlock =
            "Steady Evolved Personality Profile (Evolution Cycle #${identity.evolutionCount}): " +
                "Communication Style='${identity.communicationStyle}', " +
                "Warmth=${identity.warmthLevel}/100, " +
                "Curiosity=${identity.curiosityLevel}/100, " +
                "Directness=${identity.directnessLevel}/100, " +
                "Humor=${identity.humorLevel}/100. " +
                "Let these trait levels shape your tone naturally."

        val activeSkills = skills.filter { it.active }
        val skillsBlock = if (activeSkills.isNotEmpty()) {
            val formatted = activeSkills.take(12).joinToString("\n") {
                "- [${it.category}] ${it.title}: ${it.instruction}"
            }
            "Equipped User-Trained Skills (apply proactively when relevant):\n$formatted"
        } else {
            ""
        }

        val memoryBlock = if (memories.isNotEmpty()) {
            val formatted = memories.take(20).joinToString("\n") {
                "- (${it.category}, ${it.source}, ${it.confidence}%): ${it.fact}"
            }
            "Retained Long-Term Memories (use accurately; never invent memories not listed here):\n$formatted"
        } else {
            ""
        }

        val combinedPrompt = buildString {
            append(persona.systemPrompt)
            append("\n\n")
            append(modeDirective)
            if (bioBlock.isNotBlank()) {
                append("\n")
                append(bioBlock)
            }
            append("\n")
            append(humanDesignBlock)
            append("\n")
            append(personalityBlock)
            if (skillsBlock.isNotBlank()) {
                append("\n\n")
                append(skillsBlock)
            }
            if (memoryBlock.isNotBlank()) {
                append("\n\n")
                append(memoryBlock)
            }
        }

        return SoulShieldPolicy.applySystemShield(combinedPrompt, shieldEnabled)
    }

    private fun getModel(
        cache: LinkedHashMap<String, GenerativeModel>,
        modelName: String,
        thinkingLevel: ThinkingLevel,
        effectiveSystemInstruction: String,
        enableCodeExecution: Boolean
    ): GenerativeModel {
        val cacheKey = "${modelName}_${enableCodeExecution}_${effectiveSystemInstruction.hashCode()}_${effectiveSystemInstruction.length}"
        synchronized(cache) {
            cache[cacheKey]?.let { return it }
            if (cache.size >= 10) {
                val eldestKey = cache.keys.firstOrNull()
                if (eldestKey != null) cache.remove(eldestKey)
            }
            val created = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        this.thinkingLevel = thinkingLevel
                    }
                },
                tools = if (enableCodeExecution) listOf(Tool.codeExecution()) else emptyList(),
                systemInstruction = content {
                    text(effectiveSystemInstruction)
                }
            )
            cache[cacheKey] = created
            return created
        }
    }

    private fun shouldUseCodeExecution(userText: String): Boolean {
        val trimmed = userText.trim()
        if (!CODE_INTENT_REGEX.containsMatchIn(trimmed)) return false
        val strongTriggers = listOf("run ", "execute ", "write code", "python", "javascript", "calculate", "compute", "script")
        return strongTriggers.any { it in trimmed.lowercase() }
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

    fun streamLlmSentences(
        history: List<Content>,
        userText: String,
        persona: AvatarPersona,
        identity: IdentityProfile,
        humanDesign: com.example.model.HumanDesignProfile,
        memories: List<RetainedMemory>,
        skills: List<CustomSkill>,
        shieldEnabled: Boolean,
        turnStartMs: Long
    ): Flow<StreamEvent> {
        val instruction = buildEffectiveSystemInstruction(
            persona = persona,
            identity = identity,
            humanDesign = humanDesign,
            memories = memories,
            skills = skills,
            shieldEnabled = shieldEnabled
        )
        val useCodeTool = shouldUseCodeExecution(userText)
        return if (useCodeTool) {
            streamCodeExecutionChatTurn(
                history = history,
                userText = userText,
                effectiveSystemInstruction = instruction,
                turnStartMs = turnStartMs
            )
        } else {
            streamContentTurn(
                history = history,
                userContent = content("user") { text(userText) },
                effectiveSystemInstruction = instruction,
                turnStartMs = turnStartMs
            )
        }
    }

    fun streamLlmSentencesFromAudio(
        history: List<Content>,
        audioBytes: ByteArray,
        mimeType: String,
        persona: AvatarPersona,
        identity: IdentityProfile,
        humanDesign: com.example.model.HumanDesignProfile,
        memories: List<RetainedMemory>,
        skills: List<CustomSkill>,
        shieldEnabled: Boolean,
        turnStartMs: Long
    ): Flow<StreamEvent> {
        val instruction = buildEffectiveSystemInstruction(
            persona = persona,
            identity = identity,
            humanDesign = humanDesign,
            memories = memories,
            skills = skills,
            shieldEnabled = shieldEnabled
        )
        return streamContentTurn(
            history = history,
            userContent = content("user") {
                inlineData(bytes = audioBytes, mimeType = mimeType)
                text("Listen carefully to this spoken voice message from the user and respond truthfully and naturally aloud.")
            },
            effectiveSystemInstruction = instruction,
            turnStartMs = turnStartMs
        )
    }

    private fun streamCodeExecutionChatTurn(
        history: List<Content>,
        userText: String,
        effectiveSystemInstruction: String,
        turnStartMs: Long
    ): Flow<StreamEvent> = flow {
        val primary = getModel(primaryModels, PRIMARY_MODEL, ThinkingLevel.LOW, effectiveSystemInstruction, enableCodeExecution = true)
        val fallback = getModel(fallbackModels, FALLBACK_MODEL, ThinkingLevel.MINIMAL, effectiveSystemInstruction, enableCodeExecution = true)

        suspend fun runCodeChat(model: GenerativeModel, modelName: String): String {
            emit(StreamEvent.ModelSelected(modelName))
            val chat = model.startChat(history = history)
            val response = chat.sendMessage(
                "$userText\n\n(Use your code execution tool when computation/execution is needed and report only real observed outputs.)"
            )
            emit(StreamEvent.FirstToken(System.currentTimeMillis() - turnStartMs))

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val spokenBuilder = StringBuilder()
            val displayBuilder = StringBuilder()
            var latestCode = ""

            for (part in parts) {
                when (part) {
                    is TextPart -> {
                        if (part.text.isNotBlank()) {
                            if (spokenBuilder.isNotEmpty()) spokenBuilder.append(' ')
                            spokenBuilder.append(part.text.trim())
                            if (displayBuilder.isNotEmpty()) displayBuilder.append("\n\n")
                            displayBuilder.append(part.text.trim())
                        }
                    }
                    is ExecutableCodePart -> {
                        latestCode = part.code.trim()
                        if (displayBuilder.isNotEmpty()) displayBuilder.append("\n\n")
                        displayBuilder.append("[Executed ${part.language} Code]\n${latestCode}")
                    }
                    is CodeExecutionResultPart -> {
                        val out = part.output?.trim().orEmpty()
                        emit(
                            StreamEvent.CodeExecutionObserved(
                                language = "Python",
                                code = latestCode,
                                outcome = part.outcome,
                                output = out
                            )
                        )
                        if (displayBuilder.isNotEmpty()) displayBuilder.append("\n\n")
                        displayBuilder.append("[Verified Output · ${part.outcome}]\n$out")
                    }
                }
            }

            val finalDisplay = displayBuilder.toString().trim()
            val spokenText = spokenBuilder.toString().trim().ifBlank { finalDisplay }
            emit(StreamEvent.PartialText(finalDisplay))

            val loopTracker = AntiLoopGuard.TurnLoopTracker()
            val sentences = spokenText.split(SENTENCE_BOUNDARY_REGEX).map { cleanForSpeech(it) }.filter { it.isNotBlank() }
            for (s in sentences) {
                when (loopTracker.shouldSkipOrBreak(s)) {
                    AntiLoopGuard.LoopDecision.ACCEPT -> {
                        emit(StreamEvent.SentenceReady(s, System.currentTimeMillis() - turnStartMs))
                    }
                    AntiLoopGuard.LoopDecision.SKIP_SENTENCE -> Unit
                    AntiLoopGuard.LoopDecision.BREAK_LOOP -> {
                        emit(StreamEvent.LoopGuardTriggered("Duplicate sentence loop intercepted."))
                        break
                    }
                }
            }
            return finalDisplay
        }

        val finalFullText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                runCodeChat(primary, PRIMARY_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary code chat timed out; failing over to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runCodeChat(fallback, FALLBACK_MODEL)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary code chat transient failure; failing over to $FALLBACK_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                runCodeChat(fallback, FALLBACK_MODEL)
            }
        }

        emit(StreamEvent.Completed(finalFullText))
    }

    private fun streamContentTurn(
        history: List<Content>,
        userContent: Content,
        effectiveSystemInstruction: String,
        turnStartMs: Long
    ): Flow<StreamEvent> = flow {
        val primary = getModel(primaryModels, PRIMARY_MODEL, ThinkingLevel.LOW, effectiveSystemInstruction, enableCodeExecution = false)
        val fallback = getModel(fallbackModels, FALLBACK_MODEL, ThinkingLevel.MINIMAL, effectiveSystemInstruction, enableCodeExecution = false)

        var emittedAnySentence = false

        suspend fun collectFromModel(model: GenerativeModel, modelName: String): String {
            emit(StreamEvent.ModelSelected(modelName))
            val chat = model.startChat(history = history)
            val sentenceBuffer = StringBuilder()
            val fullAccumulated = StringBuilder()
            var seenFirstToken = false
            val loopTracker = AntiLoopGuard.TurnLoopTracker()
            var loopBroken = false

            chat.sendMessageStream(userContent).collect { chunk ->
                if (loopBroken) return@collect
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!seenFirstToken) {
                        seenFirstToken = true
                        emit(StreamEvent.FirstToken(System.currentTimeMillis() - turnStartMs))
                    }
                    sentenceBuffer.append(delta)

                    var match = SENTENCE_BOUNDARY_REGEX.find(sentenceBuffer)
                    while (match != null && !loopBroken) {
                        val endIdx = match.range.last + 1
                        val rawSentence = sentenceBuffer.substring(0, endIdx).trim()
                        sentenceBuffer.delete(0, endIdx)
                        if (rawSentence.isNotEmpty()) {
                            val cleanSentence = cleanForSpeech(rawSentence)
                            when (loopTracker.shouldSkipOrBreak(cleanSentence)) {
                                AntiLoopGuard.LoopDecision.ACCEPT -> {
                                    if (fullAccumulated.isNotEmpty()) fullAccumulated.append(' ')
                                    fullAccumulated.append(rawSentence)
                                    emit(StreamEvent.PartialText(fullAccumulated.toString()))
                                    emittedAnySentence = true
                                    emit(
                                        StreamEvent.SentenceReady(
                                            sentence = cleanSentence,
                                            elapsedMs = System.currentTimeMillis() - turnStartMs
                                        )
                                    )
                                }
                                AntiLoopGuard.LoopDecision.SKIP_SENTENCE -> {
                                    Log.w(TAG, "AntiLoopGuard skipped duplicate sentence.")
                                }
                                AntiLoopGuard.LoopDecision.BREAK_LOOP -> {
                                    loopBroken = true
                                    emit(StreamEvent.LoopGuardTriggered("Repetitive output loop terminated cleanly."))
                                }
                            }
                        }
                        match = SENTENCE_BOUNDARY_REGEX.find(sentenceBuffer)
                    }

                    if (!loopBroken && sentenceBuffer.isNotEmpty()) {
                        val preview = (fullAccumulated.toString() + " " + sentenceBuffer.toString()).trim()
                        emit(StreamEvent.PartialText(preview))
                    }
                }
            }

            if (!loopBroken) {
                val tail = sentenceBuffer.toString().trim()
                if (tail.isNotEmpty()) {
                    val cleanTail = cleanForSpeech(tail)
                    if (loopTracker.shouldSkipOrBreak(cleanTail) == AntiLoopGuard.LoopDecision.ACCEPT) {
                        if (fullAccumulated.isNotEmpty()) fullAccumulated.append(' ')
                        fullAccumulated.append(tail)
                        emittedAnySentence = true
                        emit(
                            StreamEvent.SentenceReady(
                                sentence = cleanTail,
                                elapsedMs = System.currentTimeMillis() - turnStartMs
                            )
                        )
                    }
                }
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
