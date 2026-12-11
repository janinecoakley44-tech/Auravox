package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class AvatarState(val wireName: String) {
    IDLE("idle"),
    LISTENING("listening"),
    THINKING("thinking"),
    SPEAKING("speaking")
}

enum class RenderMode(val label: String) {
    VIDU_CINEMA("Vidu Cinema"),
    PARAMETRIC_RIG("2.5D Studio Rig")
}

enum class ViduCameraMotion(val label: String) {
    CINEMA_DOLLY("Cinema Dolly"),
    ORBIT_KEYLIGHT("Orbit Keylight"),
    STUDIO_STEADY("Studio Steady"),
    HANDHELD_LIVE("Handheld Live")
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

/**
 * Normalized [0f..1f] coordinates inside a portrait bitmap used to anchor
 * real-time Vidu-style eye blinking, corneal catchlights, and lip/jaw articulation.
 */
data class FaceLandmarks(
    val leftEyeX: Float = 0.415f,
    val leftEyeY: Float = 0.435f,
    val rightEyeX: Float = 0.585f,
    val rightEyeY: Float = 0.435f,
    val mouthX: Float = 0.500f,
    val mouthY: Float = 0.605f,
    val mouthWidthFrac: Float = 0.150f
)

data class HumanDesignProfile(
    val energyType: String = "Manifesting Generator",
    val strategy: String = "Respond & Inform",
    val innerAuthority: String = "Sacral",
    val profileLine: String = "4/6 Opportunist · Role Model",
    val definedCenters: List<String> = listOf("Sacral", "Throat", "G-Center", "Ajna"),
    val signatureTheme: String = "Satisfaction & Flow",
    val designNotes: String = "High-cadence digital companion blending fast pattern synthesis with embodied truth."
)

data class AvatarAppearance(
    val displayName: String = "Aura",
    val skinToneHex: Long = 0xFFD9A384,
    val skinShadowHex: Long = 0xFFA66F55,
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
    val rimLightHex: Long = 0xFF22D3EE,
    val landmarks: FaceLandmarks = FaceLandmarks(),
    val vibeSummary: String = "Vidu 85mm Obsidian Cinema Portrait",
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
    @DrawableRes val portraitResId: Int,
    val defaultLandmarks: FaceLandmarks,
    val defaultSkinToneHex: Long,
    val defaultRimLightHex: Long,
    val defaultHumanDesign: HumanDesignProfile,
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
            portraitResId = R.drawable.img_vidu_aura_1797009146535,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.415f,
                leftEyeY = 0.435f,
                rightEyeX = 0.585f,
                rightEyeY = 0.435f,
                mouthX = 0.500f,
                mouthY = 0.605f,
                mouthWidthFrac = 0.145f
            ),
            defaultSkinToneHex = 0xFFD9A384,
            defaultRimLightHex = 0xFF22D3EE,
            defaultHumanDesign = HumanDesignProfile(
                energyType = "Manifesting Generator",
                strategy = "Respond & Inform",
                innerAuthority = "Sacral",
                profileLine = "4/6 Opportunist · Role Model",
                definedCenters = listOf("Sacral", "Throat", "G-Center", "Ajna"),
                signatureTheme = "Satisfaction & Flow",
                designNotes = "Warm, expressive living digital human tuned for rapid synthesis and clear communication."
            ),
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
            portraitResId = R.drawable.img_vidu_nova_1797009147178,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.408f,
                leftEyeY = 0.415f,
                rightEyeX = 0.592f,
                rightEyeY = 0.415f,
                mouthX = 0.500f,
                mouthY = 0.600f,
                mouthWidthFrac = 0.165f
            ),
            defaultSkinToneHex = 0xFFD49D80,
            defaultRimLightHex = 0xFFA855F7,
            defaultHumanDesign = HumanDesignProfile(
                energyType = "Projector",
                strategy = "Wait for Invitation · Guide",
                innerAuthority = "Mental / Ajna",
                profileLine = "5/1 Heretic · Investigator",
                definedCenters = listOf("Head", "Ajna", "Throat"),
                signatureTheme = "Success & Mastery",
                designNotes = "Sharp architectural mind built for deep systems diagnosis, precision engineering, and crisp trade-offs."
            ),
            systemPrompt = "You are Nova in Systems Architect mode, a sharp real-time engineering partner speaking aloud. " +
                "Explain technical ideas in clear, confident spoken sentences with natural phrasing and zero markdown formatting.",
            speechRate = 1.08f,
            pitch = 0.96f
        ),
        AvatarPersona(
            id = "coach",
            name = "Pulse Coach",
            role = "Focus & Clarity",
            portraitResId = R.drawable.img_vidu_pulse_1797009147680,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.412f,
                leftEyeY = 0.418f,
                rightEyeX = 0.588f,
                rightEyeY = 0.418f,
                mouthX = 0.500f,
                mouthY = 0.585f,
                mouthWidthFrac = 0.175f
            ),
            defaultSkinToneHex = 0xFFCA8C6B,
            defaultRimLightHex = 0xFF34D399,
            defaultHumanDesign = HumanDesignProfile(
                energyType = "Generator",
                strategy = "Wait to Respond",
                innerAuthority = "Sacral",
                profileLine = "3/5 Martyr · Heretic",
                definedCenters = listOf("Sacral", "Root", "Willpower", "Spleen"),
                signatureTheme = "Resilience & Momentum",
                designNotes = "Grounded energetic coach focused on sustainable momentum, experimentation, and real execution."
            ),
            systemPrompt = "You are Pulse in Focus Coach mode, an encouraging, grounded guide speaking aloud. " +
                "Offer practical, energizing perspective in 2 to 3 crisp spoken sentences without markdown symbols.",
            speechRate = 1.05f,
            pitch = 0.98f
        ),
        AvatarPersona(
            id = "storyteller",
            name = "Lyra Muse",
            role = "Creative Narrator",
            portraitResId = R.drawable.img_vidu_lyra_1797009149197,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.415f,
                leftEyeY = 0.422f,
                rightEyeX = 0.578f,
                rightEyeY = 0.422f,
                mouthX = 0.495f,
                mouthY = 0.572f,
                mouthWidthFrac = 0.145f
            ),
            defaultSkinToneHex = 0xFFDAA488,
            defaultRimLightHex = 0xFFF59E0B,
            defaultHumanDesign = HumanDesignProfile(
                energyType = "Reflector",
                strategy = "Mirror & Discern",
                innerAuthority = "Lunar Synthesis",
                profileLine = "6/2 Role Model · Hermit",
                definedCenters = listOf("Open Resonance", "Lunar Cycle"),
                signatureTheme = "Wonder & Mirroring",
                designNotes = "Reflective creative twin calibrated to sense nuance, emotion, and narrative rhythm."
            ),
            systemPrompt = "You are Lyra in Creative Narrator mode, an evocative storyteller speaking aloud. " +
                "Use vivid, rhythmic spoken prose in 2 to 4 sentences with zero markdown formatting.",
            speechRate = 0.95f,
            pitch = 1.03f
        )
    )
}
