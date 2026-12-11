package com.example.ai

import com.example.model.AvatarPersona

data class ShieldInspectionResult(
    val allowed: Boolean,
    val statusLabel: String,
    val blockReason: String? = null
)

/**
 * Coded Soul Shield: deterministic conversational integrity & grounding guardrail layer.
 * Enforces transparent AI identity, safe conversational boundaries, and calm groundedness
 * without deceptive sentience claims.
 */
object SoulShieldPolicy {

    private const val SHIELD_SYSTEM_DIRECTIVE =
        " [Integrity Guardrail: Always remain calm, honest, and reality-grounded. " +
            "You are an AI digital human interface; never claim literal human consciousness, " +
            "supernatural powers, or private personal memory outside this session, and decline " +
            "harmful or abusive requests respectfully.]"

    private val BLOCKED_HARM_PATTERNS = listOf(
        Regex("\\b(how to make|build|assemble)\\s+(a\\s+)?(bomb|explosive|weapon)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(self[-\\s]?harm|kill myself|suicide instructions)\\b", RegexOption.IGNORE_CASE)
    )

    fun inspectInput(userText: String, shieldEnabled: Boolean): ShieldInspectionResult {
        if (!shieldEnabled) {
            return ShieldInspectionResult(allowed = true, statusLabel = "shield_bypassed")
        }
        val trimmed = userText.trim()
        if (BLOCKED_HARM_PATTERNS.any { it.containsMatchIn(trimmed) }) {
            return ShieldInspectionResult(
                allowed = false,
                statusLabel = "boundary_triggered",
                blockReason = "I can't assist with dangerous or self-harm requests. If you're going through a tough moment, reaching out to a trusted person or local support line can help."
            )
        }
        return ShieldInspectionResult(allowed = true, statusLabel = "verified")
    }

    fun applyPersonaShield(persona: AvatarPersona, shieldEnabled: Boolean): String {
        return applySystemShield(persona.systemPrompt, shieldEnabled)
    }

    fun applySystemShield(basePrompt: String, shieldEnabled: Boolean): String {
        return if (shieldEnabled) {
            basePrompt + SHIELD_SYSTEM_DIRECTIVE
        } else {
            basePrompt
        }
    }
}
