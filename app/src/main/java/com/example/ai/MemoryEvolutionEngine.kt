package com.example.ai

import android.util.Log
import com.example.data.IdentityProfile
import com.example.data.MemoryCategory
import com.example.data.RetainedMemory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val EVO_TAG = "MemoryEvolutionEngine"
private const val EVO_MODEL = "gemini-3.5-flash-lite"
private const val EVO_TIMEOUT_MS = 20_000L

data class EvolutionDelta(
    val newMemoryFact: String?,
    val memoryCategory: MemoryCategory,
    val confidence: Int,
    val warmthDelta: Int,
    val curiosityDelta: Int,
    val directnessDelta: Int,
    val humorDelta: Int,
    val growthNote: String?
) {
    val hasChanges: Boolean
        get() = !newMemoryFact.isNullOrBlank() ||
            warmthDelta != 0 ||
            curiosityDelta != 0 ||
            directnessDelta != 0 ||
            humorDelta != 0
}

/**
 * Steady, anti-looping, continuous self-evolving memory & personality engine.
 * Evolution is never finished: each non-duplicate turn advances insight smoothly while
 * AntiLoopGuard blocks circular or redundant updates.
 */
class MemoryEvolutionEngine {

    private var lastProcessedTurnNorm: String = ""

    private val evolutionSchema = Schema.obj(
        properties = mapOf(
            "shouldStoreMemory" to Schema.boolean(
                description = "True only if the turn revealed a genuinely new durable preference, goal, habit, trait, or context worth remembering."
            ),
            "memoryFact" to Schema.string(
                description = "Concise honest third-person memory statement (max 220 chars). Empty string if none."
            ),
            "memoryCategory" to Schema.enumeration(
                values = MemoryCategory.entries.map { it.name },
                description = "Category of the retained memory."
            ),
            "confidence" to Schema.integer(
                description = "Truthful confidence score from 60 to 100."
            ),
            "warmthDelta" to Schema.integer(
                description = "Steady personality shift (-2 to +2) for warmth."
            ),
            "curiosityDelta" to Schema.integer(
                description = "Steady personality shift (-2 to +2) for curiosity."
            ),
            "directnessDelta" to Schema.integer(
                description = "Steady personality shift (-2 to +2) for directness."
            ),
            "humorDelta" to Schema.integer(
                description = "Steady personality shift (-2 to +2) for humor."
            ),
            "growthNote" to Schema.string(
                description = "Honest 1-sentence summary of what evolved (max 100 chars), or empty string if unchanged."
            )
        ),
        optionalProperties = listOf("memoryFact", "growthNote")
    )

    private val evolutionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = EVO_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = evolutionSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun evolveFromTurn(
        userMessage: String,
        assistantReply: String,
        identity: IdentityProfile,
        existingMemories: List<RetainedMemory>
    ): EvolutionDelta? {
        if (userMessage.isBlank() || assistantReply.isBlank()) return null

        // Anti-looping gate: skip repeated identical/near-identical user turns
        val turnNorm = AntiLoopGuard.normalize(userMessage)
        if (turnNorm == lastProcessedTurnNorm ||
            (lastProcessedTurnNorm.isNotBlank() && AntiLoopGuard.tokenSimilarity(turnNorm, lastProcessedTurnNorm) >= 0.88)
        ) {
            return null
        }
        lastProcessedTurnNorm = turnNorm

        val existingList = existingMemories
            .take(15)
            .joinToString("\n") { "- [${it.category}] ${it.fact}" }
            .ifBlank { "(none yet)" }

        val prompt = """
            Analyze this conversation turn for steady, continuous self-evolution (growth is ongoing and never finished).
            Remain 100% truthful: never invent unstated user facts or exaggerate confidence.
            Current companion mode: ${identity.companionMode} (Name: ${identity.avatarName}, Evolution #${identity.evolutionCount})
            Current personality traits (0-100): warmth=${identity.warmthLevel}, curiosity=${identity.curiosityLevel}, directness=${identity.directnessLevel}, humor=${identity.humorLevel}

            Already stored memories (DO NOT duplicate or rephrase these):
            $existingList

            Turn:
            User: $userMessage
            Assistant: $assistantReply

            Rules:
            - Set shouldStoreMemory=true ONLY if there is a genuinely new, verifiable user preference, goal, trait, or skill context.
            - Keep memoryFact under 220 characters and completely distinct from existing memories.
            - Keep personality deltas steady and small (-2 to +2).
        """.trimIndent()

        return try {
            val jsonString = withTimeout(EVO_TIMEOUT_MS) {
                val buffer = StringBuilder()
                evolutionModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) return null

            val json = JSONObject(jsonString)
            val shouldStore = json.optBoolean("shouldStoreMemory", false)
            val rawFact = json.optString("memoryFact", "").trim().take(240)
            val isDuplicate = rawFact.isBlank() || AntiLoopGuard.isDuplicateMemory(
                candidateFact = rawFact,
                existingFacts = existingMemories.map { it.fact }
            )

            val finalFact = if (shouldStore && !isDuplicate) rawFact else null
            val category = MemoryCategory.safeValueOf(json.optString("memoryCategory"))
            val confidence = json.optInt("confidence", 85).coerceIn(60, 100)

            val warmthDelta = json.optInt("warmthDelta", 0).coerceIn(-2, 2)
            val curiosityDelta = json.optInt("curiosityDelta", 0).coerceIn(-2, 2)
            val directnessDelta = json.optInt("directnessDelta", 0).coerceIn(-2, 2)
            val humorDelta = json.optInt("humorDelta", 0).coerceIn(-2, 2)
            val growthNote = json.optString("growthNote", "").trim().take(120).ifBlank { null }

            val delta = EvolutionDelta(
                newMemoryFact = finalFact,
                memoryCategory = category,
                confidence = confidence,
                warmthDelta = warmthDelta,
                curiosityDelta = curiosityDelta,
                directnessDelta = directnessDelta,
                humorDelta = humorDelta,
                growthNote = growthNote
            )
            if (delta.hasChanges) delta else null
        } catch (e: TimeoutCancellationException) {
            Log.w(EVO_TAG, "Memory evolution timed out; skipping turn distillation.")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is RequestTimeoutException || e is QuotaExceededException || e is ServerException) {
                Log.w(EVO_TAG, "Memory evolution skipped due to transient AI error: ${e.message}")
            } else {
                Log.e(EVO_TAG, "Memory evolution failed", e)
            }
            null
        }
    }
}
