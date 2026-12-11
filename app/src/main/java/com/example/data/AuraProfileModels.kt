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
