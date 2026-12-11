package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import com.example.model.AvatarAppearance
import com.example.model.AvatarPersona
import com.example.model.AvatarState
import com.example.model.FaceLandmarks
import com.example.model.ViduCameraMotion
import com.example.ui.theme.StudioObsidian
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vidu-style Cinema Living Digital Human Renderer:
 * Combines hyper-realistic studio portraiture with 60fps 3D camera parallax,
 * dynamic rim lighting, volumetric depth bokeh, and crop-accurate facial landmark
 * eye-blinks & acoustic viseme lip-sync articulation.
 */
@Composable
fun ViduLivingPortraitLayer(
    persona: AvatarPersona,
    appearance: AvatarAppearance,
    cameraMotion: ViduCameraMotion,
    avatarState: AvatarState,
    clockSec: Float,
    orbitAngle: Float,
    accentColor: Color,
    soulShieldEnabled: Boolean,
    sourcePhotoBitmap: Bitmap?,
    studioPortraitBitmap: Bitmap?,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float,
    vocalEnergy: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density

    val bundledPortrait: ImageBitmap = remember(persona.portraitResId) {
        ImageBitmap.imageResource(context.resources, persona.portraitResId)
    }

    val activeImageBitmap: ImageBitmap = remember(studioPortraitBitmap, sourcePhotoBitmap, bundledPortrait) {
        when {
            studioPortraitBitmap != null -> studioPortraitBitmap.asImageBitmap()
            sourcePhotoBitmap != null -> sourcePhotoBitmap.asImageBitmap()
            else -> bundledPortrait
        }
    }

    val activeLandmarks: FaceLandmarks = remember(
        studioPortraitBitmap,
        sourcePhotoBitmap,
        appearance.isFromPhoto,
        appearance.landmarks,
        persona.defaultLandmarks
    ) {
        when {
            studioPortraitBitmap != null -> FaceLandmarks() // Generated studio portraits are centered 1:1/3:4
            sourcePhotoBitmap != null || appearance.isFromPhoto -> appearance.landmarks
            else -> persona.defaultLandmarks
        }
    }

    val activeSkinTone = remember(appearance.isFromPhoto, appearance.skinToneHex, persona.defaultSkinToneHex) {
        if (appearance.isFromPhoto) Color(appearance.skinToneHex) else Color(persona.defaultSkinToneHex)
    }
    val rimLightColor = remember(appearance.rimLightHex) { Color(appearance.rimLightHex) }

    // Compute 3D Vidu Cinema camera & head parallax transforms
    val energyBoost = vocalEnergy.coerceIn(0f, 1f)
    val breathScale = sin(clockSec * 1.35f) * 0.012f
    val stateTiltBias = when (avatarState) {
        AvatarState.THINKING -> 2.4f
        AvatarState.LISTENING -> -1.5f
        AvatarState.SPEAKING -> sin(clockSec * 2.4f) * (1.2f + energyBoost * 1.4f)
        AvatarState.IDLE -> 0f
    }

    val camScale: Float
    val camRotY: Float
    val camRotX: Float
    val camRotZ: Float
    val camPanX: Float
    val camPanY: Float

    when (cameraMotion) {
        ViduCameraMotion.CINEMA_DOLLY -> {
            camScale = 1.055f + breathScale + sin(clockSec * 0.55f) * 0.022f + energyBoost * 0.022f
            camRotY = sin(clockSec * 0.65f) * 3.4f
            camRotX = cos(clockSec * 0.8f) * 1.2f - jawOpen * 1.4f
            camRotZ = stateTiltBias * 0.45f
            camPanX = sin(clockSec * 0.45f) * 4f
            camPanY = cos(clockSec * 1.35f) * 2.5f
        }
        ViduCameraMotion.ORBIT_KEYLIGHT -> {
            camScale = 1.07f + breathScale + energyBoost * 0.020f
            camRotY = sin(clockSec * 0.9f) * 5.5f
            camRotX = sin(clockSec * 0.55f) * 1.8f
            camRotZ = sin(clockSec * 0.5f) * 1.1f + stateTiltBias * 0.4f
            camPanX = sin(clockSec * 0.9f) * -10f
            camPanY = sin(clockSec * 1.1f) * 3f
        }
        ViduCameraMotion.STUDIO_STEADY -> {
            camScale = 1.035f + breathScale * 0.7f + energyBoost * 0.014f
            camRotY = sin(clockSec * 0.4f) * 1.2f
            camRotX = sin(clockSec * 0.6f) * 0.6f
            camRotZ = stateTiltBias * 0.25f
            camPanX = 0f
            camPanY = sin(clockSec * 1.2f) * 1.5f
        }
        ViduCameraMotion.HANDHELD_LIVE -> {
            camScale = 1.06f + breathScale + energyBoost * 0.028f
            camRotY = sin(clockSec * 1.2f) * 3.0f + cos(clockSec * 2.7f) * 0.8f
            camRotX = cos(clockSec * 1.5f) * 1.5f - jawOpen * 1.8f
            camRotZ = sin(clockSec * 1.9f) * 1.3f + stateTiltBias * 0.5f
            camPanX = sin(clockSec * 1.4f) * 6f
            camPanY = cos(clockSec * 2.1f) * 4.5f
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Unified camera-transformed portrait + landmark-locked facial motion layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 20f * density
                    scaleX = camScale
                    scaleY = camScale
                    rotationY = camRotY
                    rotationX = camRotX
                    rotationZ = camRotZ
                    translationX = camPanX
                    translationY = camPanY
                }
        ) {
            Image(
                bitmap = activeImageBitmap,
                contentDescription = "Vidu Photorealistic Digital Human ${appearance.displayName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val bmpW = activeImageBitmap.width.toFloat().coerceAtLeast(1f)
                val bmpH = activeImageBitmap.height.toFloat().coerceAtLeast(1f)
                val cropScale = maxOf(size.width / bmpW, size.height / bmpH)
                val drawnW = bmpW * cropScale
                val drawnH = bmpH * cropScale
                val offsetX = (size.width - drawnW) * 0.5f
                val offsetY = (size.height - drawnH) * 0.5f

                fun mapPt(nx: Float, ny: Float): Offset =
                    Offset(offsetX + nx * drawnW, offsetY + ny * drawnH)

                val leftEyeCenter = mapPt(activeLandmarks.leftEyeX, activeLandmarks.leftEyeY)
                val rightEyeCenter = mapPt(activeLandmarks.rightEyeX, activeLandmarks.rightEyeY)
                val mouthCenter = mapPt(activeLandmarks.mouthX, activeLandmarks.mouthY)
                val eyeSpan = (rightEyeCenter.x - leftEyeCenter.x).coerceAtLeast(size.width * 0.08f)

                // 1. Natural blinking over the photorealistic portrait's exact eye landmarks
                val blinkPhase = clockSec % 3.45f
                val blinkClose = when {
                    blinkPhase < 0.06f -> blinkPhase / 0.06f
                    blinkPhase < 0.14f -> 1f - ((blinkPhase - 0.06f) / 0.08f)
                    else -> 0f
                }.coerceIn(0f, 1f)

                if (blinkClose > 0.04f) {
                    val eyeR = eyeSpan * 0.21f
                    drawViduEyelidBlink(leftEyeCenter, eyeR, blinkClose, activeSkinTone)
                    drawViduEyelidBlink(rightEyeCenter, eyeR, blinkClose, activeSkinTone)
                } else {
                    // Subtle dynamic corneal specular glint reacting to state & thinking gaze
                    val gazeShiftX = when (avatarState) {
                        AvatarState.THINKING -> (0.04f + sin(clockSec * 1.9f) * 0.03f) * eyeSpan
                        AvatarState.SPEAKING -> sin(clockSec * 1.2f) * 0.018f * eyeSpan
                        else -> sin(clockSec * 0.7f) * 0.012f * eyeSpan
                    }
                    val glintAlpha = (0.28f + energyBoost * 0.25f).coerceIn(0.2f, 0.65f)
                    val glintR = (eyeSpan * 0.028f).coerceAtLeast(1.8f)
                    drawCircle(
                        color = Color.White.copy(alpha = glintAlpha),
                        radius = glintR,
                        center = Offset(leftEyeCenter.x - eyeSpan * 0.025f + gazeShiftX, leftEyeCenter.y - eyeSpan * 0.02f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = glintAlpha),
                        radius = glintR,
                        center = Offset(rightEyeCenter.x - eyeSpan * 0.025f + gazeShiftX, rightEyeCenter.y - eyeSpan * 0.02f)
                    )
                }

                // 2. Real-time acoustic viseme lip/jaw articulation synced to speech audio
                val mouthW = (activeLandmarks.mouthWidthFrac * drawnW).coerceIn(size.width * 0.07f, size.width * 0.26f)
                if (avatarState == AvatarState.SPEAKING || jawOpen > 0.07f || energyBoost > 0.08f) {
                    drawViduAcousticMouthOverlay(
                        center = mouthCenter,
                        baseWidth = mouthW,
                        skinTone = activeSkinTone,
                        lipTone = Color(appearance.lipToneHex),
                        jawOpen = jawOpen,
                        mouthWidth = mouthWidth,
                        lipRound = lipRound,
                        teethVisible = teethVisible,
                        lipPress = lipPress,
                        vocalEnergy = energyBoost
                    )
                }
            }
        }

        // Fixed atmospheric Vidu cinema lighting, bokeh particles & Coded Soul Shield HUD
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawViduCinemaLightingAndBokeh(
                clockSec = clockSec,
                orbitAngle = orbitAngle,
                avatarState = avatarState,
                accentColor = accentColor,
                rimLightColor = rimLightColor,
                vocalEnergy = energyBoost,
                soulShieldEnabled = soulShieldEnabled
            )
        }
    }
}

private fun DrawScope.drawViduEyelidBlink(
    eyeCenter: Offset,
    eyeRadius: Float,
    blinkClose: Float,
    skinTone: Color
) {
    val lidBase = lerp(skinTone, Color(0xFF1A1412), 0.18f)
    val lidShadow = lerp(skinTone, Color.Black, 0.36f)
    val lidH = eyeRadius * 1.15f * blinkClose
    val lidW = eyeRadius * 2.15f

    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                lidBase.copy(alpha = 0.0f),
                lidBase.copy(alpha = 0.88f * blinkClose),
                lidShadow.copy(alpha = 0.92f * blinkClose)
            ),
            startY = eyeCenter.y - eyeRadius * 0.85f,
            endY = eyeCenter.y + lidH * 0.38f
        ),
        topLeft = Offset(eyeCenter.x - lidW * 0.5f, eyeCenter.y - eyeRadius * 0.72f),
        size = Size(lidW, lidH.coerceAtLeast(2f))
    )

    if (blinkClose > 0.45f) {
        val lashY = eyeCenter.y - eyeRadius * 0.18f + lidH * 0.34f
        val lashPath = Path().apply {
            moveTo(eyeCenter.x - lidW * 0.44f, lashY)
            quadraticTo(eyeCenter.x, lashY + eyeRadius * 0.22f, eyeCenter.x + lidW * 0.44f, lashY)
        }
        drawPath(
            path = lashPath,
            color = Color(0xFF191311).copy(alpha = 0.75f * blinkClose),
            style = Stroke(width = (eyeRadius * 0.14f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawViduAcousticMouthOverlay(
    center: Offset,
    baseWidth: Float,
    skinTone: Color,
    lipTone: Color,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float,
    vocalEnergy: Float
) {
    val effectiveOpen = (jawOpen * (1f - lipPress * 0.88f) + vocalEnergy * 0.18f).coerceIn(0f, 1f)
    if (effectiveOpen < 0.06f) return

    val halfW = baseWidth * (0.40f + mouthWidth * 0.24f) * (1f - lipRound * 0.24f)
    val openH = baseWidth * (0.08f + effectiveOpen * 0.44f)
    val lipBlend = lerp(lipTone, skinTone, 0.32f)

    // Subtle soft chin/jaw downward acoustic shadow
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(skinTone, Color.Black, 0.38f).copy(alpha = 0.35f * effectiveOpen),
                Color.Transparent
            ),
            center = Offset(center.x, center.y + openH * 1.35f),
            radius = halfW * 1.4f
        ),
        topLeft = Offset(center.x - halfW * 1.2f, center.y + openH * 0.55f),
        size = Size(halfW * 2.4f, openH * 1.6f)
    )

    // Inner oral aperture depth
    val aperturePath = Path().apply {
        moveTo(center.x - halfW * 0.88f, center.y)
        quadraticTo(center.x, center.y - openH * 0.34f, center.x + halfW * 0.88f, center.y)
        quadraticTo(center.x, center.y + openH * 1.15f, center.x - halfW * 0.88f, center.y)
        close()
    }
    drawPath(
        path = aperturePath,
        color = Color(0xFF1F0A10).copy(alpha = (0.72f * effectiveOpen).coerceIn(0.15f, 0.86f))
    )

    // Subtle upper teeth glint on vowels / wide syllables
    if (teethVisible > 0.20f && openH > baseWidth * 0.13f) {
        drawRoundRect(
            color = Color(0xFFF3F4F6).copy(alpha = (teethVisible * 0.62f * effectiveOpen).coerceIn(0f, 0.68f)),
            topLeft = Offset(center.x - halfW * 0.52f, center.y - openH * 0.16f),
            size = Size(halfW * 1.04f, (openH * 0.32f).coerceAtLeast(1.5f)),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }

    // Articulated lower lip specular sheen that drops with the jaw
    val lowerLipPath = Path().apply {
        moveTo(center.x - halfW * 0.90f, center.y)
        quadraticTo(center.x, center.y + openH * 1.25f, center.x + halfW * 0.90f, center.y)
    }
    drawPath(
        path = lowerLipPath,
        color = lipBlend.copy(alpha = (0.58f * effectiveOpen).coerceIn(0.15f, 0.72f)),
        style = Stroke(width = (baseWidth * 0.085f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawViduCinemaLightingAndBokeh(
    clockSec: Float,
    orbitAngle: Float,
    avatarState: AvatarState,
    accentColor: Color,
    rimLightColor: Color,
    vocalEnergy: Float,
    soulShieldEnabled: Boolean
) {
    val activeRim = lerp(rimLightColor, accentColor, 0.55f)

    // Subtle left/right cinema rim-light gradient sweep
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                activeRim.copy(alpha = 0.22f + vocalEnergy * 0.16f),
                Color.Transparent,
                Color.Transparent,
                accentColor.copy(alpha = 0.18f + vocalEnergy * 0.14f)
            )
        )
    )

    // Bottom vignette so closed captions & viseme HUD stay ultra-legible
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent,
                StudioObsidian.copy(alpha = 0.62f)
            )
        )
    )

    // Floating 60fps volumetric bokeh light motes
    for (idx in 0..7) {
        val seed = idx * 1.37f
        val xFrac = ((idx * 0.13f + sin(clockSec * 0.18f + seed) * 0.06f) + 0.08f).coerceIn(0.05f, 0.95f)
        val yFrac = (1f - ((clockSec * (0.03f + idx * 0.005f) + seed * 0.21f) % 1f))
        val moteAlpha = (0.10f + 0.16f * ((sin(clockSec * 1.4f + seed) + 1f) * 0.5f) + vocalEnergy * 0.08f)
            .coerceIn(0.05f, 0.35f)
        val radius = (2.4f + (idx % 3) * 1.4f) * (1f + vocalEnergy * 0.35f)
        drawCircle(
            color = if (idx % 2 == 0) activeRim.copy(alpha = moteAlpha) else Color.White.copy(alpha = moteAlpha * 0.7f),
            radius = radius,
            center = Offset(size.width * xFrac, size.height * yFrac)
        )
    }

    if (soulShieldEnabled) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.45f
        val radius = minOf(size.width, size.height) * 0.41f * (1f + vocalEnergy * 0.05f)
        drawCodedSoulShield(
            cx = cx,
            cy = cy,
            radius = radius,
            clockSec = clockSec,
            orbitAngle = orbitAngle,
            accentColor = accentColor,
            vocalEnergy = vocalEnergy
        )
    }
}
