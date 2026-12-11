package com.example.ai

import android.util.Log
import com.example.data.CompanionMode
import com.example.data.IdentityProfile
import com.example.model.AvatarAppearance
import com.example.model.HairStyle
import com.example.model.HumanDesignProfile
import com.example.model.RenderMode
import com.example.model.ViduCameraMotion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val HD_TAG = "HumanDesignCodeEngine"
private const val HD_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val HD_FALLBACK_MODEL = "gemini-3.5-flash-lite"

data class AppliedHumanDesignPatch(
    val avatarName: String?,
    val companionMode: CompanionMode?,
    val communicationStyle: String?,
    val warmthLevel: Int?,
    val curiosityLevel: Int?,
    val directnessLevel: Int?,
    val humorLevel: Int?,
    val speechRate: Float?,
    val renderMode: RenderMode?,
    val cameraMotion: ViduCameraMotion?,
    val rimLightHex: Long?,
    val hairStyle: HairStyle?,
    val hasGlasses: Boolean?,
    val humanDesign: HumanDesignProfile,
    val summary: String
)

/**
 * Programmable Human Design Code engine:
 * - Serializes the digital human's energetic Human Design architecture + Vidu cinema rig + voice/personality into runnable JS code.
 * - Executes edited/generated Human Design code in the on-device JS sandbox and applies verified outputs live.
 * - Includes an interactive Human Design Birth Blueprint Script generator.
 */
class HumanDesignCodeEngine {

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "code" to Schema.string(
                description = "Self-contained ES6 JavaScript defining function buildHumanDesign() and returning JSON.stringify(design). Must never loop."
            ),
            "summary" to Schema.string(description = "1 concise truthful sentence explaining the human design updates.")
        )
    )

    private val primaryDesigner by lazy {
        Firebase.ai.generativeModel(
            modelName = HD_PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content {
                text(
                    "You author clean, deterministic JavaScript Human Design Blueprint scripts for AuraVox. " +
                        "The script must return a plain JSON object with keys: avatarName, companionMode (DIGITAL_TWIN or COMPANION), " +
                        "communicationStyle, warmthLevel (0..100), curiosityLevel (0..100), directnessLevel (0..100), humorLevel (0..100), " +
                        "speechRate (0.8..1.3), renderMode (VIDU_CINEMA or PARAMETRIC_RIG), " +
                        "cameraMotion (CINEMA_DOLLY, ORBIT_KEYLIGHT, STUDIO_STEADY, or HANDHELD_LIVE), " +
                        "rimLightHex (6-char RRGGBB), hairStyle (SHORT_CROP, WAVED_BOB, LONG_FLOWING, CURLY_CROWN, or SLICK_BACK), " +
                        "hasGlasses (boolean), energyType, strategy, innerAuthority, profileLine, definedCenters (string array), signatureTheme, designNotes."
                )
            }
        )
    }

    private val fallbackDesigner by lazy {
        Firebase.ai.generativeModel(
            modelName = HD_FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    fun serializeToExecutableCode(
        identity: IdentityProfile,
        humanDesign: HumanDesignProfile,
        appearance: AvatarAppearance,
        renderMode: RenderMode,
        cameraMotion: ViduCameraMotion,
        speechRate: Float
    ): String {
        val centersJson = humanDesign.definedCenters.joinToString(", ") { JSONObject.quote(it) }
        val rimHex = (appearance.rimLightHex and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()
        return """
// HUMAN DESIGN CODE · Executable Digital Human DNA
// Edit any values or logic below, then tap "Execute & Apply Live"
function buildHumanDesign() {
  const traits = {
    warmthLevel: ${identity.warmthLevel},
    curiosityLevel: ${identity.curiosityLevel},
    directnessLevel: ${identity.directnessLevel},
    humorLevel: ${identity.humorLevel}
  };
  const design = {
    avatarName: ${JSONObject.quote(identity.avatarName)},
    companionMode: ${JSONObject.quote(identity.companionMode)},
    communicationStyle: ${JSONObject.quote(identity.communicationStyle)},
    warmthLevel: traits.warmthLevel,
    curiosityLevel: traits.curiosityLevel,
    directnessLevel: traits.directnessLevel,
    humorLevel: traits.humorLevel,
    speechRate: ${String.format(java.util.Locale.US, "%.2f", speechRate)},
    renderMode: ${JSONObject.quote(renderMode.name)},
    cameraMotion: ${JSONObject.quote(cameraMotion.name)},
    rimLightHex: ${JSONObject.quote(rimHex)},
    hairStyle: ${JSONObject.quote(appearance.hairStyle.name)},
    hasGlasses: ${appearance.hasGlasses},
    energyType: ${JSONObject.quote(humanDesign.energyType)},
    strategy: ${JSONObject.quote(humanDesign.strategy)},
    innerAuthority: ${JSONObject.quote(humanDesign.innerAuthority)},
    profileLine: ${JSONObject.quote(humanDesign.profileLine)},
    definedCenters: [$centersJson],
    signatureTheme: ${JSONObject.quote(humanDesign.signatureTheme)},
    designNotes: ${JSONObject.quote(humanDesign.designNotes)}
  };
  console.log("Compiled Human Design:", design.avatarName, "·", design.energyType, design.profileLine);
  console.log("Vidu Rig:", design.renderMode, "/", design.cameraMotion, "/ Rim #" + design.rimLightHex);
  return design;
}
return buildHumanDesign();
        """.trimIndent()
    }

    fun buildBirthBlueprintCalculatorScript(
        birthDate: String,
        focusIntent: String
    ): String {
        val safeDate = birthDate.trim().ifBlank { "1996-05-14" }
        val safeIntent = focusIntent.trim().ifBlank { "Creative Systems Mirror" }
        return """
// HUMAN DESIGN CHART SYNTHESIS SCRIPT (Deterministic Executable Blueprint)
function synthesizeHumanDesignFromSeed(dateStr, intent) {
  let hash = 0;
  const seed = dateStr + "|" + intent;
  for (let i = 0; i < seed.length; i++) {
    hash = ((hash << 5) - hash + seed.charCodeAt(i)) | 0;
  }
  const h = Math.abs(hash);
  const archetypes = [
    { energyType: "Manifesting Generator", strategy: "Respond & Inform", innerAuthority: "Sacral", signatureTheme: "Satisfaction & Flow", rim: "22D3EE", rate: 1.06 },
    { energyType: "Projector", strategy: "Wait for Invitation · Guide", innerAuthority: "Splenic", signatureTheme: "Success & Recognition", rim: "A855F7", rate: 0.98 },
    { energyType: "Generator", strategy: "Wait to Respond", innerAuthority: "Emotional Solar", signatureTheme: "Mastery & Vitality", rim: "34D399", rate: 1.02 },
    { energyType: "Manifestor", strategy: "Inform Before Action", innerAuthority: "Emotional", signatureTheme: "Peace & Impact", rim: "F59E0B", rate: 1.05 },
    { energyType: "Reflector", strategy: "Lunar Synthesis · Mirror", innerAuthority: "Lunar Cycle", signatureTheme: "Surprise & Clarity", rim: "38BDF8", rate: 0.94 }
  ];
  const profiles = ["1/3 Investigator · Martyr", "2/4 Hermit · Opportunist", "3/5 Martyr · Heretic", "4/6 Opportunist · Role Model", "5/1 Heretic · Investigator", "6/2 Role Model · Hermit"];
  const allCenters = ["Head", "Ajna", "Throat", "G-Center", "Sacral", "Root", "Spleen", "Solar Plexus", "Willpower"];

  const pick = archetypes[h % archetypes.length];
  const profileLine = profiles[(h >> 3) % profiles.length];
  const definedCenters = allCenters.filter((_, idx) => ((h >> idx) & 1) === 1);
  if (definedCenters.length < 3) definedCenters.push("Throat", "G-Center", "Ajna");

  const design = {
    companionMode: "DIGITAL_TWIN",
    communicationStyle: pick.energyType === "Projector" ? "Crisp Executive" : "Reflective Self-Mirror",
    warmthLevel: 55 + (h % 40),
    curiosityLevel: 60 + ((h >> 2) % 36),
    directnessLevel: 52 + ((h >> 4) % 42),
    humorLevel: 35 + ((h >> 5) % 45),
    speechRate: pick.rate,
    renderMode: "VIDU_CINEMA",
    cameraMotion: "CINEMA_DOLLY",
    rimLightHex: pick.rim,
    energyType: pick.energyType,
    strategy: pick.strategy,
    innerAuthority: pick.innerAuthority,
    profileLine: profileLine,
    definedCenters: Array.from(new Set(definedCenters)),
    signatureTheme: pick.signatureTheme,
    designNotes: "Synthesized from seed " + dateStr + " for focus: " + intent
  };
  console.log("Synthesized Chart:", design.energyType, design.profileLine);
  console.log("Defined Centers:", design.definedCenters.join(", "));
  return design;
}
return synthesizeHumanDesignFromSeed(${JSONObject.quote(safeDate)}, ${JSONObject.quote(safeIntent)});
        """.trimIndent()
    }

    suspend fun generateDesignCodeFromPrompt(
        brief: String,
        currentCode: String
    ): Pair<String, String> {
        val prompt = """
Update or rewrite this executable JavaScript Human Design Code according to the user's brief:
Brief: $brief

Current Code:
$currentCode

Ensure the script ends with `return buildHumanDesign();` and returns a valid JSON object matching the schema.
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val parsed = JSONObject(jsonText)
        return parsed.getString("code") to parsed.optString("summary", "Generated Human Design Code")
    }

    fun parseExecutedBlueprintResult(
        runResult: CodeRunResult,
        fallbackHumanDesign: HumanDesignProfile
    ): AppliedHumanDesignPatch? {
        if (!runResult.succeeded || runResult.returnValue.isBlank()) return null
        return try {
            val json = JSONObject(runResult.returnValue)
            val centersList = mutableListOf<String>()
            val centersArr = json.optJSONArray("definedCenters") ?: JSONArray()
            for (i in 0 until centersArr.length()) {
                val item = centersArr.optString(i).trim()
                if (item.isNotEmpty()) centersList.add(item)
            }

            val parsedHd = HumanDesignProfile(
                energyType = json.optString("energyType", fallbackHumanDesign.energyType).trim()
                    .ifBlank { fallbackHumanDesign.energyType },
                strategy = json.optString("strategy", fallbackHumanDesign.strategy).trim()
                    .ifBlank { fallbackHumanDesign.strategy },
                innerAuthority = json.optString("innerAuthority", fallbackHumanDesign.innerAuthority).trim()
                    .ifBlank { fallbackHumanDesign.innerAuthority },
                profileLine = json.optString("profileLine", fallbackHumanDesign.profileLine).trim()
                    .ifBlank { fallbackHumanDesign.profileLine },
                definedCenters = if (centersList.isNotEmpty()) centersList else fallbackHumanDesign.definedCenters,
                signatureTheme = json.optString("signatureTheme", fallbackHumanDesign.signatureTheme).trim()
                    .ifBlank { fallbackHumanDesign.signatureTheme },
                designNotes = json.optString("designNotes", fallbackHumanDesign.designNotes).trim()
                    .ifBlank { fallbackHumanDesign.designNotes }
            )

            val avatarName = json.optString("avatarName", "").trim().takeIf { it.isNotEmpty() }?.take(30)
            val modeRaw = json.optString("companionMode", "").trim()
            val companionMode = CompanionMode.entries.firstOrNull { it.name.equals(modeRaw, ignoreCase = true) }
            val style = json.optString("communicationStyle", "").trim().takeIf { it.isNotEmpty() }?.take(40)

            val warmth = if (json.has("warmthLevel")) json.optInt("warmthLevel").coerceIn(0, 100) else null
            val curiosity = if (json.has("curiosityLevel")) json.optInt("curiosityLevel").coerceIn(0, 100) else null
            val directness = if (json.has("directnessLevel")) json.optInt("directnessLevel").coerceIn(0, 100) else null
            val humor = if (json.has("humorLevel")) json.optInt("humorLevel").coerceIn(0, 100) else null
            val speechRate = if (json.has("speechRate")) json.optDouble("speechRate").toFloat().coerceIn(0.75f, 1.45f) else null

            val renderRaw = json.optString("renderMode", "").trim()
            val renderMode = RenderMode.entries.firstOrNull { it.name.equals(renderRaw, ignoreCase = true) }

            val camRaw = json.optString("cameraMotion", "").trim()
            val cameraMotion = ViduCameraMotion.entries.firstOrNull { it.name.equals(camRaw, ignoreCase = true) }

            val rimHex = parseHexColor(json.optString("rimLightHex", ""))
            val hairRaw = json.optString("hairStyle", "").trim()
            val hairStyle = HairStyle.entries.firstOrNull { it.name.equals(hairRaw, ignoreCase = true) }
            val hasGlasses = if (json.has("hasGlasses")) json.optBoolean("hasGlasses") else null

            AppliedHumanDesignPatch(
                avatarName = avatarName,
                companionMode = companionMode,
                communicationStyle = style,
                warmthLevel = warmth,
                curiosityLevel = curiosity,
                directnessLevel = directness,
                humorLevel = humor,
                speechRate = speechRate,
                renderMode = renderMode,
                cameraMotion = cameraMotion,
                rimLightHex = rimHex,
                hairStyle = hairStyle,
                hasGlasses = hasGlasses,
                humanDesign = parsedHd,
                summary = "Applied ${parsedHd.energyType} (${parsedHd.profileLine}) live"
            )
        } catch (e: Exception) {
            Log.e(HD_TAG, "Failed to parse Human Design execution JSON", e)
            null
        }
    }

    private fun parseHexColor(raw: String): Long? {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        if (cleaned.length != 6) return null
        return cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(25_000L) { block(primaryDesigner) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(HD_TAG, "Primary Human Design writer timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(HD_TAG, "Primary Human Design writer transient failure; failing over", e)
        }
        return withTimeout(35_000L) { block(fallbackDesigner) }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                "unavailable" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }
}
