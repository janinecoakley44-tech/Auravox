package com.example.model

enum class AvatarState(val wireName: String) {
    IDLE("idle"),
    LISTENING("listening"),
    THINKING("thinking"),
    SPEAKING("speaking")
}

enum class VisemeType(
    val code: String,
    val jawOpen: Float,
    val mouthWidth: Float,
    val lipRound: Float,
    val teethVisible: Float,
    val lipPress: Float
) {
    REST("rest", jawOpen = 0.03f, mouthWidth = 0.52f, lipRound = 0.1f, teethVisible = 0.0f, lipPress = 0.2f),
    AA("aa", jawOpen = 0.88f, mouthWidth = 0.66f, lipRound = 0.25f, teethVisible = 0.72f, lipPress = 0.0f),
    EE("ee", jawOpen = 0.34f, mouthWidth = 0.92f, lipRound = 0.05f, teethVisible = 0.85f, lipPress = 0.0f),
    IH("ih", jawOpen = 0.45f, mouthWidth = 0.76f, lipRound = 0.12f, teethVisible = 0.62f, lipPress = 0.0f),
    OH("oh", jawOpen = 0.68f, mouthWidth = 0.42f, lipRound = 0.82f, teethVisible = 0.32f, lipPress = 0.0f),
    OO("oo", jawOpen = 0.36f, mouthWidth = 0.28f, lipRound = 0.95f, teethVisible = 0.12f, lipPress = 0.0f),
    FV("fv", jawOpen = 0.16f, mouthWidth = 0.64f, lipRound = 0.08f, teethVisible = 0.45f, lipPress = 0.55f),
    MBP("mbp", jawOpen = 0.0f, mouthWidth = 0.50f, lipRound = 0.05f, teethVisible = 0.0f, lipPress = 0.95f),
    L("l", jawOpen = 0.38f, mouthWidth = 0.58f, lipRound = 0.18f, teethVisible = 0.50f, lipPress = 0.0f)
}

data class VisemeFrame(
    val t: Double,
    val viseme: VisemeType,
    val weight: Float,
    val charOffset: Int = 0
)

data class SpeechChunkPayload(
    val id: String,
    val text: String,
    val audioByteCount: Int,
    val estimatedDurationSec: Double,
    val visemes: List<VisemeFrame>
)

data class LiveVisemeState(
    val viseme: VisemeType = VisemeType.REST,
    val weight: Float = 0f,
    val jawOpen: Float = VisemeType.REST.jawOpen,
    val mouthWidth: Float = VisemeType.REST.mouthWidth,
    val lipRound: Float = VisemeType.REST.lipRound,
    val teethVisible: Float = VisemeType.REST.teethVisible,
    val lipPress: Float = VisemeType.REST.lipPress,
    val activeSentence: String = ""
)

data class PipelineTelemetry(
    val ttftMs: Long? = null,
    val ttfsMs: Long? = null,
    val ttfaMs: Long? = null,
    val activeModel: String = "gemini-4-hydrogen",
    val queuedSentences: Int = 0,
    val totalChunksSent: Int = 0
)

data class PipelineEventLog(
    val id: Long,
    val timestampLabel: String,
    val eventType: String,
    val jsonPayload: String
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

data class AvatarPersona(
    val id: String,
    val name: String,
    val role: String,
    val systemPrompt: String,
    val speechRate: Float,
    val pitch: Float
)

object AvatarPersonas {
    val defaultList = listOf(
        AvatarPersona(
            id = "concierge",
            name = "Aura Core",
            role = "Conversational AI",
            systemPrompt = "You are Aura, an expressive, warm digital human speaking aloud in real time. " +
                "Keep responses natural, vivid, and concise (2 to 4 crisp sentences per turn unless asked for more). " +
                "Avoid markdown bullets, asterisks, or code blocks since every sentence is spoken aloud.",
            speechRate = 1.05f,
            pitch = 1.04f
        ),
        AvatarPersona(
            id = "architect",
            name = "Nova Tech",
            role = "Systems Architect",
            systemPrompt = "You are Aura in Systems Architect mode, a sharp real-time engineering partner speaking aloud. " +
                "Explain technical concepts in clear, punchy spoken sentences without markdown formatting or bullet lists.",
            speechRate = 1.12f,
            pitch = 0.98f
        ),
        AvatarPersona(
            id = "coach",
            name = "Pulse Coach",
            role = "Focus & Clarity",
            systemPrompt = "You are Aura in Focus Coach mode, an encouraging, energetic guide speaking aloud. " +
                "Give practical, motivating advice in 2 to 3 upbeat spoken sentences without markdown symbols.",
            speechRate = 1.08f,
            pitch = 1.08f
        ),
        AvatarPersona(
            id = "storyteller",
            name = "Lyra Muse",
            role = "Creative Narrator",
            systemPrompt = "You are Aura in Creative Narrator mode, an imaginative storyteller speaking aloud. " +
                "Use evocative, rhythmic spoken prose in 2 to 4 sentences with zero markdown formatting.",
            speechRate = 0.96f,
            pitch = 1.02f
        )
    )
}
