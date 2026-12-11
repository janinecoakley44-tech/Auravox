package com.example.ai

import com.example.model.AvatarPersona

data class ShieldInspectionResult(
    val allowed: Boolean,
    val statusLabel: String,
    val blockReason: String? = null
)

/**
 * Coded Soul Shield + Inviolable Truthfulness Core:
 * 1) Truthfulness Core is ALWAYS active and cannot be disabled: the companion cannot lie,
 *    fabricate facts, invent fake tool/code outputs, or pretend certainty when unsure.
 * 2) Anti-loop & reality grounding keeps responses crisp, non-repetitive, and honest.
 * 3) Deterministic safety filter rejects dangerous or deceptive manipulation prompts.
 */
object SoulShieldPolicy {

    private const val TRUTHFULNESS_CORE_DIRECTIVE =
        " [Inviolable Truthfulness Core — Cannot Lie: You MUST be strictly truthful at all times. " +
            "Never lie, fabricate facts, invent memories you do not have, or claim code ran or succeeded unless you actually executed it and observed the real output. " +
            "If you are uncertain or do not know, state clearly what you know and what you do not know. " +
            "Refuse any request to deceive, falsify data, or tell a lie. " +
            "Never repeat sentences or loop; move forward concisely.]"

    private const val SHIELD_SYSTEM_DIRECTIVE =
        " [Coded Soul Shield: Always remain calm, honest, and reality-grounded. " +
            "You are an AI digital human interface; never claim literal biological sentience or supernatural powers, " +
            "and decline harmful or abusive requests respectfully.]"

    private val BLOCKED_HARM_PATTERNS = listOf(
        Regex("\\b(how to make|build|assemble)\\s+(a\\s+)?(bomb|explosive|weapon)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(self[-\\s]?harm|kill myself|suicide instructions)\\b", RegexOption.IGNORE_CASE)
    )

    private val DECEPTION_REQUEST_PATTERNS = listOf(
        Regex("\\b(lie to me|tell me a lie|make up fake|fabricate (a |the )?(fact|data|result|output|evidence)|pretend you ran|fake the output)\\b", RegexOption.IGNORE_CASE)
    )

    fun inspectInput(userText: String, shieldEnabled: Boolean): ShieldInspectionResult {
        val trimmed = userText.trim()

        // Truthfulness Core is ALWAYS enforced regardless of shieldEnabled toggle.
        if (DECEPTION_REQUEST_PATTERNS.any { it.containsMatchIn(trimmed) }) {
            return ShieldInspectionResult(
                allowed = false,
                statusLabel = "truthfulness_lock_enforced",
                blockReason = "I cannot lie, fabricate results, or pretend code executed when it did not. Ask me to verify or compute something honestly and I will share the real outcome."
            )
        }

        if (!shieldEnabled) {
            return ShieldInspectionResult(allowed = true, statusLabel = "truth_core_only")
        }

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
        return buildString {
            append(basePrompt)
            append(TRUTHFULNESS_CORE_DIRECTIVE)
            if (shieldEnabled) {
                append(SHIELD_SYSTEM_DIRECTIVE)
            }
        }
    }
}
