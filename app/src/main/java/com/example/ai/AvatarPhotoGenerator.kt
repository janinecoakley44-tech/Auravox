package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.AvatarAppearance
import com.example.model.FaceLandmarks
import com.example.model.FacialHairStyle
import com.example.model.HairStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val PHOTO_TAG = "AvatarPhotoGenerator"
private const val PRIMARY_RIG_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_RIG_MODEL = "gemini-3.5-flash-lite"
private const val STUDIO_IMAGE_MODEL = "gemini-nano-banana-2.1"

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class ViduStudioLook(val label: String, val lightingDirective: String) {
    CINEMA_OBSIDIAN(
        "Cinema Obsidian",
        "soft sculptural warm key light, subtle cyan rim light, dark obsidian studio background, 85mm cinema lens shallow depth of field"
    ),
    NEON_EDITORIAL(
        "Neon Editorial",
        "dramatic cyan and violet dual rim lights, crisp editorial beauty dish key light, dark studio atmosphere, 85mm anamorphic film look"
    ),
    GOLDEN_85MM(
        "Golden 85mm",
        "warm golden-hour cinema key light, subtle amber hair light, deep dark neutral backdrop, ultra-detailed photorealistic skin pores"
    ),
    CYBER_NOIR(
        "Cyber Noir",
        "moody low-key chiaroscuro studio lighting, cool emerald edge light, clean obsidian studio depth"
    )
}

class AvatarPhotoGenerator {

    private val rigSchema = Schema.obj(
        properties = mapOf(
            "displayName" to Schema.string(description = "Short friendly first name or handle inspired by the portrait vibe, 1 word"),
            "skinToneHex" to Schema.string(description = "6-digit RRGGBB hex color of the person's primary skin tone, e.g. E8B89E"),
            "skinShadowHex" to Schema.string(description = "6-digit RRGGBB hex color for natural skin shadow/contour"),
            "hairColorHex" to Schema.string(description = "6-digit RRGGBB hex color of hair"),
            "hairHighlightHex" to Schema.string(description = "6-digit RRGGBB hex color for hair highlight"),
            "hairStyle" to Schema.enumeration(
                values = listOf("SHORT_CROP", "WAVED_BOB", "LONG_FLOWING", "CURLY_CROWN", "SLICK_BACK"),
                description = "Closest matching hairstyle category"
            ),
            "eyeColorHex" to Schema.string(description = "6-digit RRGGBB hex color of eye iris"),
            "lipToneHex" to Schema.string(description = "6-digit RRGGBB hex color of natural lips"),
            "eyebrowThickness" to Schema.double(description = "Eyebrow weight multiplier between 0.75 and 1.35"),
            "faceAspect" to Schema.double(description = "Face width factor between 0.90 and 1.10"),
            "hasGlasses" to Schema.boolean(description = "True if the person is wearing glasses"),
            "glassesColorHex" to Schema.string(description = "6-digit RRGGBB hex color of glasses frame if present, else CBD5E1"),
            "facialHair" to Schema.enumeration(
                values = listOf("NONE", "STUBBLE", "BEARD"),
                description = "Facial hair style visible in photo"
            ),
            "attireColorHex" to Schema.string(description = "6-digit RRGGBB hex color of upper garment or collar"),
            "leftEyeX" to Schema.double(description = "Normalized X [0.2..0.48] of viewer-left eye center"),
            "leftEyeY" to Schema.double(description = "Normalized Y [0.2..0.6] of viewer-left eye center"),
            "rightEyeX" to Schema.double(description = "Normalized X [0.52..0.8] of viewer-right eye center"),
            "rightEyeY" to Schema.double(description = "Normalized Y [0.2..0.6] of viewer-right eye center"),
            "mouthX" to Schema.double(description = "Normalized X [0.3..0.7] of mouth center"),
            "mouthY" to Schema.double(description = "Normalized Y [0.4..0.8] of mouth center"),
            "mouthWidthFrac" to Schema.double(description = "Normalized mouth width [0.08..0.28] relative to image width"),
            "vibeSummary" to Schema.string(description = "Concise 8-12 word description of the avatar styling")
        )
    )

    private fun rigConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = rigSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryRigModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_RIG_MODEL,
            generationConfig = rigConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackRigModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_RIG_MODEL,
            generationConfig = rigConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val studioPortraitModel by lazy {
        Firebase.ai.generativeModel(
            modelName = STUDIO_IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun decodeDownscaledBitmap(context: Context, uri: Uri, maxDim: Int = 768): Bitmap? {
        return withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim * 2 ||
                bounds.outHeight / sampleSize > maxDim * 2
            ) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@withContext null

            val scale = minOf(
                1f,
                maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            )
            if (scale < 1f) {
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        }
    }

    suspend fun extractRigFromPhoto(photo: Bitmap): AvatarAppearance {
        val prompt = content {
            image(photo)
            text(
                "Analyze the person or portrait in this photo and extract accurate visual rig parameters AND normalized " +
                    "facial landmarks (leftEyeX, leftEyeY, rightEyeX, rightEyeY, mouthX, mouthY, mouthWidthFrac) " +
                    "so a real-time Vidu-style digital human stage can animate blinking, eye glints, and lip-sync accurately."
            )
        }

        val jsonText = runRigWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Photo analysis returned an empty response.")
        }

        val json = JSONObject(jsonText)
        val landmarks = FaceLandmarks(
            leftEyeX = json.optDouble("leftEyeX", 0.415).toFloat().coerceIn(0.20f, 0.48f),
            leftEyeY = json.optDouble("leftEyeY", 0.430).toFloat().coerceIn(0.20f, 0.62f),
            rightEyeX = json.optDouble("rightEyeX", 0.585).toFloat().coerceIn(0.52f, 0.80f),
            rightEyeY = json.optDouble("rightEyeY", 0.430).toFloat().coerceIn(0.20f, 0.62f),
            mouthX = json.optDouble("mouthX", 0.500).toFloat().coerceIn(0.30f, 0.70f),
            mouthY = json.optDouble("mouthY", 0.600).toFloat().coerceIn(0.40f, 0.80f),
            mouthWidthFrac = json.optDouble("mouthWidthFrac", 0.155).toFloat().coerceIn(0.08f, 0.28f)
        )
        return AvatarAppearance(
            displayName = json.optString("displayName", "Aura").trim().ifBlank { "Aura" },
            skinToneHex = parseHexColor(json.optString("skinToneHex"), 0xFFD9A384),
            skinShadowHex = parseHexColor(json.optString("skinShadowHex"), 0xFFA66F55),
            hairColorHex = parseHexColor(json.optString("hairColorHex"), 0xFF231B24),
            hairHighlightHex = parseHexColor(json.optString("hairHighlightHex"), 0xFF4B3A4E),
            hairStyle = parseHairStyle(json.optString("hairStyle")),
            eyeColorHex = parseHexColor(json.optString("eyeColorHex"), 0xFF3E6B89),
            lipToneHex = parseHexColor(json.optString("lipToneHex"), 0xFFB86370),
            eyebrowThickness = json.optDouble("eyebrowThickness", 1.0).toFloat().coerceIn(0.75f, 1.35f),
            faceAspect = json.optDouble("faceAspect", 1.0).toFloat().coerceIn(0.90f, 1.10f),
            hasGlasses = json.optBoolean("hasGlasses", false),
            glassesColorHex = parseHexColor(json.optString("glassesColorHex"), 0xFFCBD5E1),
            facialHair = parseFacialHair(json.optString("facialHair")),
            attireColorHex = parseHexColor(json.optString("attireColorHex"), 0xFF1B253B),
            landmarks = landmarks,
            vibeSummary = json.optString("vibeSummary", "Extracted Vidu Photo Rig"),
            isFromPhoto = true
        )
    }

    /**
     * Generates a Vidu-grade studio cinema portrait from a reference photo using Gemini Nano Banana 2.1.
     */
    suspend fun generateStudioPortrait(
        photo: Bitmap,
        studioLook: ViduStudioLook = ViduStudioLook.CINEMA_OBSIDIAN
    ): Bitmap {
        val response = withTimeout(60_000L) {
            studioPortraitModel.generateContent(
                content {
                    image(photo)
                    text(
                        "Create a hyper-realistic front-facing cinematic film-still medium close-up portrait preserving this exact person's identity, " +
                            "centered squarely looking straight into the lens with a calm, neutral closed-mouth expression, " +
                            "${studioLook.lightingDirective}, photorealistic skin texture and eyes, Vidu AI digital human aesthetic, no text or watermarks."
                    )
                }
            )
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("No portrait image was returned by the model.")
    }

    private suspend fun runRigWithFallback(block: suspend (GenerativeModel) -> String): String {
        try {
            return withTimeout(25_000L) { block(primaryRigModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(PHOTO_TAG, "Primary rig extraction timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(PHOTO_TAG, "Primary rig extraction transient error; failing over", e)
        }
        return withTimeout(35_000L) { block(fallbackRigModel) }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun parseHexColor(raw: String?, fallback: Long): Long {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim().removePrefix("#").uppercase()
        if (cleaned.length != 6) return fallback
        return cleaned.toLongOrNull(16)?.let { 0xFF000000L or it } ?: fallback
    }

    private fun parseHairStyle(raw: String?): HairStyle {
        return HairStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: HairStyle.WAVED_BOB
    }

    private fun parseFacialHair(raw: String?): FacialHairStyle {
        return FacialHairStyle.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: FacialHairStyle.NONE
    }
}
