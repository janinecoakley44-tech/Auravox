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
    REST("rest", jawOpen = 0.02f, mouthWidth = 0.52f, lipRound = 0.08f, teethVisible = 0.0f, lipPress = 0.18f),
    AA("aa", jawOpen = 0.90f, mouthWidth = 0.66f, lipRound = 0.24f, teethVisible = 0.74f, lipPress = 0.0f),
    EE("ee", jawOpen = 0.34f, mouthWidth = 0.92f, lipRound = 0.05f, teethVisible = 0.85f, lipPress = 0.0f),
    IH("ih", jawOpen = 0.46f, mouthWidth = 0.76f, lipRound = 0.12f, teethVisible = 0.64f, lipPress = 0.0f),
    OH("oh", jawOpen = 0.68f, mouthWidth = 0.42f, lipRound = 0.82f, teethVisible = 0.34f, lipPress = 0.0f),
    OO("oo", jawOpen = 0.36f, mouthWidth = 0.28f, lipRound = 0.95f, teethVisible = 0.12f, lipPress = 0.0f),
    FV("fv", jawOpen = 0.16f, mouthWidth = 0.64f, lipRound = 0.08f, teethVisible = 0.48f, lipPress = 0.52f),
    MBP("mbp", jawOpen = 0.0f, mouthWidth = 0.50f, lipRound = 0.05f, teethVisible = 0.0f, lipPress = 0.96f),
    L("l", jawOpen = 0.38f, mouthWidth = 0.58f, lipRound = 0.18f, teethVisible = 0.52f, lipPress = 0.0f)
}

enum class HairStyle {
    SHORT_CROP,
    WAVED_BOB,
    LONG_FLOWING,
    CURLY_CROWN,
    SLICK_BACK
}

enum class FacialHairStyle {
    NONE,
    STUBBLE,
    BEARD
}

data class AvatarAppearance(
    val displayName: String = "Aura",
    val skinToneHex: Long = 0xFFF0C4AC,
    val skinShadowHex: Long = 0xFFC88D72,
    val hairColorHex: Long = 0xFF231B24,
    val hairHighlightHex: Long = 0xFF4B3A4E,
    val hairStyle: HairStyle = HairStyle.WAVED_BOB,
    val eyeColorHex: Long = 0xFF3E6B89,
    val lipToneHex: Long = 0xFFB86370,
    val eyebrowThickness: Float = 1.0f,
    val faceAspect: Float = 1.0f,
    val hasGlasses: Boolean = false,
    val glassesColorHex: Long = 0xFFCBD5E1,
    val facialHair: FacialHairStyle = FacialHairStyle.NONE,
    val attireColorHex: Long = 0xFF1B253B,
    val vibeSummary: String = "Warm studio portrait rig",
    val isFromPhoto: Boolean = false
)

data class VisemeFrame(
    val t: Double,
    val viseme: VisemeType,
    val weight: Float,
    val charOffset: Int = 0
)

data class SynthesizedWav(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val channelCount: Int,
    val durationSec: Double,
    val rmsEnvelope: FloatArray
)

data class SpeechChunkPayload(
    val id: String,
    val text: String,
    val audioByteCount: Int,
    val estimatedDurationSec: Double,
    val visemes: List<VisemeFrame>,
    val synthesizedWav: SynthesizedWav? = null
)

data class LiveVisemeState(
    val viseme: VisemeType = VisemeType.REST,
    val weight: Float = 0f,
    val vocalEnergy: Float = 0f,
    val jawOpen: Float = VisemeType.REST.jawOpen,
    val mouthWidth: Float = VisemeType.REST.mouthWidth,
    val lipRound: Float = VisemeType.REST.lipRound,
    val teethVisible: Float = VisemeType.REST.teethVisible,
    val lipPress: Float = VisemeType.REST.lipPress,
    val activeSentence: String = ""
)

data class VoiceOption(
    val id: String,
    val displayName: String,
    val qualityLabel: String,
    val isLocal: Boolean
)

data class PipelineTelemetry(
    val ttftMs: Long? = null,
    val ttfsMs: Long? = null,
    val ttfaMs: Long? = null,
    val activeModel: String = "gemini-4-hydrogen",
    val activeVoiceName: String = "Auto Natural Voice",
    val shieldStatus: String = "ACTIVE",
    val shieldVerifiedTurns: Int = 0,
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
            systemPrompt = "You are Aura, an expressive, warm, lifelike digital human speaking aloud in a live video conversation. " +
                "Speak naturally with contractions, subtle pauses, and genuine warmth in 2 to 4 crisp sentences per turn unless asked for depth. " +
                "Avoid markdown bullets, asterisks, or code blocks since every word is spoken aloud.",
            speechRate = 1.02f,
            pitch = 1.02f
        ),
        AvatarPersona(
            id = "architect",
            name = "Nova Tech",
            role = "Systems Architect",
            systemPrompt = "You are Aura in Systems Architect mode, a sharp real-time engineering partner speaking aloud. " +
                "Explain technical ideas in clear, confident spoken sentences with natural phrasing and zero markdown formatting.",
            speechRate = 1.08f,
            pitch = 0.98f
        ),
        AvatarPersona(
            id = "coach",
            name = "Pulse Coach",
            role = "Focus & Clarity",
            systemPrompt = "You are Aura in Focus Coach mode, an encouraging, grounded guide speaking aloud. " +
                "Offer practical, energizing perspective in 2 to 3 crisp spoken sentences without markdown symbols.",
            speechRate = 1.05f,
            pitch = 1.05f
        ),
        AvatarPersona(
            id = "storyteller",
            name = "Lyra Muse",
            role = "Creative Narrator",
            systemPrompt = "You are Aura in Creative Narrator mode, an evocative storyteller speaking aloud. " +
                "Use vivid, rhythmic spoken prose in 2 to 4 sentences with zero markdown formatting.",
            speechRate = 0.95f,
            pitch = 1.01f
        )
    )
}
