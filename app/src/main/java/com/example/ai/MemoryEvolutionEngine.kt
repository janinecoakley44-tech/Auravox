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
 * Self-evolving memory retention & personality development engine.
 * After each conversation turn, distills durable insights about the user/twin and subtle
 * personality trait adaptations using Gemini structured JSON output.
 */
class MemoryEvolutionEngine {

    private val evolutionSchema = Schema.obj(
        properties = mapOf(
            "shouldStoreMemory" to Schema.boolean(
                description = "True only if the turn revealed a durable preference, goal, habit, trait, or context worth remembering across sessions."
            ),
            "memoryFact" to Schema.string(
                description = "Concise third-person memory statement (max 220 chars), e.g. 'Prefers concise engineering briefings in the morning.' Empty string if none."
            ),
            "memoryCategory" to Schema.enumeration(
                values = MemoryCategory.entries.map { it.name },
                description = "Category of the retained memory."
            ),
            "confidence" to Schema.integer(
                description = "Confidence score from 50 to 100."
            ),
            "warmthDelta" to Schema.integer(
                description = "Small personality adaptation (-3 to +3) for warmth based on user rapport."
            ),
            "curiosityDelta" to Schema.integer(
                description = "Small personality adaptation (-3 to +3) for curiosity based on exploratory topics."
            ),
            "directnessDelta" to Schema.integer(
                description = "Small personality adaptation (-3 to +3) for directness based on user preference."
            ),
            "humorDelta" to Schema.integer(
                description = "Small personality adaptation (-3 to +3) for humor based on conversational tone."
            ),
            "growthNote" to Schema.string(
                description = "Short 1-sentence summary of what evolved (max 100 chars), or empty string if unchanged."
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

        val existingList = existingMemories
            .take(15)
            .joinToString("\n") { "- [${it.category}] ${it.fact}" }
            .ifBlank { "(none yet)" }

        val prompt = """
            Analyze this single conversation turn to support self-evolving memory retention and personality growth.
            Current companion mode: ${identity.companionMode} (Name: ${identity.avatarName})
            Current personality traits (0-100): warmth=${identity.warmthLevel}, curiosity=${identity.curiosityLevel}, directness=${identity.directnessLevel}, humor=${identity.humorLevel}

            Already stored memories (DO NOT duplicate or rephrase these):
            $existingList

            Turn:
            User: $userMessage
            Assistant: $assistantReply

            Rules:
            - Set shouldStoreMemory=true ONLY if there is a genuinely new, durable user fact, preference, ongoing goal, skill context, or personal trait.
            - Keep memoryFact under 220 characters and completely distinct from existing memories.
            - Keep personality deltas subtle (between -3 and +3, often 0 when no clear shift occurred).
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
            val normalizedExisting = existingMemories.map { it.fact.trim().lowercase() }
            val isDuplicate = rawFact.isBlank() || normalizedExisting.any { existing ->
                existing == rawFact.lowercase() ||
                    existing.contains(rawFact.lowercase()) ||
                    rawFact.lowercase().contains(existing)
            }

            val finalFact = if (shouldStore && !isDuplicate) rawFact else null
            val category = MemoryCategory.safeValueOf(json.optString("memoryCategory"))
            val confidence = json.optInt("confidence", 85).coerceIn(50, 100)

            val warmthDelta = json.optInt("warmthDelta", 0).coerceIn(-3, 3)
            val curiosityDelta = json.optInt("curiosityDelta", 0).coerceIn(-3, 3)
            val directnessDelta = json.optInt("directnessDelta", 0).coerceIn(-3, 3)
            val humorDelta = json.optInt("humorDelta", 0).coerceIn(-3, 3)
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
