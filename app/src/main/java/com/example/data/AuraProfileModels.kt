package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CompanionMode(val label: String) {
    DIGITAL_TWIN("Digital You"),
    COMPANION("AI Companion");

    companion object {
        fun safeValueOf(raw: String?): CompanionMode =
            entries.firstOrNull { it.name == raw } ?: COMPANION
    }
}

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    GOAL("Goal"),
    CONTEXT("Context"),
    TRAIT("Trait");

    companion object {
        fun safeValueOf(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: CONTEXT
    }
}

enum class MemorySource(val label: String) {
    TRAINED("Trained"),
    EVOLVED("Self-Evolved");

    companion object {
        fun safeValueOf(raw: String?): MemorySource =
            entries.firstOrNull { it.name == raw } ?: TRAINED
    }
}

enum class SkillCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    CREATIVE("Creative"),
    LEARNING("Learning"),
    TECHNICAL("Technical");

    companion object {
        fun safeValueOf(raw: String?): SkillCategory =
            entries.firstOrNull { it.name == raw } ?: PRODUCTIVITY
    }
}

data class EvolutionProgression(
    val stageIndex: Int,
    val stageTitle: String,
    val score: Long,
    val nextThreshold: Long,
    val progressFraction: Float
)

fun computeEvolutionProgression(
    evolutionCount: Long,
    memoryCount: Int,
    activeSkillCount: Int
): EvolutionProgression {
    val score = (evolutionCount.coerceAtLeast(0L) * 2L) +
        memoryCount.coerceAtLeast(0).toLong() +
        (activeSkillCount.coerceAtLeast(0).toLong() * 2L)

    return when {
        score < 6L -> EvolutionProgression(
            stageIndex = 1,
            stageTitle = "Stage I · Awakening Seed",
            score = score,
            nextThreshold = 6L,
            progressFraction = (score.toFloat() / 6f).coerceIn(0.05f, 1f)
        )
        score < 16L -> EvolutionProgression(
            stageIndex = 2,
            stageTitle = "Stage II · Emerging Twin",
            score = score,
            nextThreshold = 16L,
            progressFraction = ((score - 6L).toFloat() / 10f).coerceIn(0.05f, 1f)
        )
        score < 32L -> EvolutionProgression(
            stageIndex = 3,
            stageTitle = "Stage III · Adaptive Resonance",
            score = score,
            nextThreshold = 32L,
            progressFraction = ((score - 16L).toFloat() / 16f).coerceIn(0.05f, 1f)
        )
        score < 54L -> EvolutionProgression(
            stageIndex = 4,
            stageTitle = "Stage IV · Sovereign Mirror",
            score = score,
            nextThreshold = 54L,
            progressFraction = ((score - 32L).toFloat() / 22f).coerceIn(0.05f, 1f)
        )
        else -> {
            val horizonSize = 24L
            val offset = score - 54L
            val tierOffset = (offset / horizonSize).toInt()
            val stageNum = 5 + tierOffset
            val tierBase = 54L + tierOffset * horizonSize
            val nextTarget = tierBase + horizonSize
            EvolutionProgression(
                stageIndex = stageNum,
                stageTitle = "Stage $stageNum · Continuous Evolution",
                score = score,
                nextThreshold = nextTarget,
                progressFraction = ((score - tierBase).toFloat() / horizonSize.toFloat()).coerceIn(0.05f, 0.99f)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class IdentityProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companionMode: String = CompanionMode.COMPANION.name,
    val avatarName: String = "Aura",
    val identityBio: String = "Adaptive voice-first digital companion designed to learn your thinking style.",
    val communicationStyle: String = "Warm & Direct",
    val warmthLevel: Int = 72,
    val curiosityLevel: Int = 68,
    val directnessLevel: Int = 64,
    val humorLevel: Int = 46,
    val autoEvolveMemory: Boolean = true,
    val evolutionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RetainedMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fact: String = "",
    val category: String = MemoryCategory.CONTEXT.name,
    val source: String = MemorySource.TRAINED.name,
    val confidence: Int = 90,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomSkill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val instruction: String = "",
    val category: String = SkillCategory.PRODUCTIVITY.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EvolutionCheckpoint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val stageTitle: String = "Stage I · Awakening Seed",
    val evolutionCount: Long = 0L,
    val memoryCount: Int = 0,
    val activeSkillCount: Int = 0,
    val companionMode: String = CompanionMode.COMPANION.name,
    val avatarName: String = "Aura",
    val communicationStyle: String = "Warm & Direct",
    val warmthLevel: Int = 72,
    val curiosityLevel: Int = 68,
    val directnessLevel: Int = 64,
    val humorLevel: Int = 46,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
