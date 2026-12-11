package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarAppearance
import com.example.model.AvatarPersona
import com.example.model.AvatarState
import com.example.model.FacialHairStyle
import com.example.model.HairStyle
import com.example.model.LiveVisemeState
import com.example.model.RenderMode
import com.example.model.ViduCameraMotion
import com.example.ui.theme.AmberThink
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAura
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DigitalHumanStage(
    avatarState: AvatarState,
    selectedPersona: AvatarPersona,
    liveViseme: LiveVisemeState,
    appearance: AvatarAppearance,
    personaLabel: String,
    renderMode: RenderMode,
    cameraMotion: ViduCameraMotion,
    soulShieldEnabled: Boolean,
    sourcePhotoBitmap: Bitmap?,
    studioPortraitBitmap: Bitmap?,
    micLevel: Float,
    onOpenPhotoGenerator: () -> Unit,
    onToggleSoulShield: () -> Unit,
    onCycleCameraMotion: () -> Unit,
    onToggleRenderMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stageDescription = stringResource(R.string.cd_avatar_stage)

    var clockSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNano = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                clockSec = (now - startNano) / 1_000_000_000f
            }
        }
    }

    val visemeSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessHigh
    )
    val smoothJaw by animateFloatAsState(liveViseme.jawOpen, visemeSpring, label = "jaw")
    val smoothWidth by animateFloatAsState(liveViseme.mouthWidth, visemeSpring, label = "width")
    val smoothRound by animateFloatAsState(liveViseme.lipRound, visemeSpring, label = "round")
    val smoothTeeth by animateFloatAsState(liveViseme.teethVisible, visemeSpring, label = "teeth")
    val smoothPress by animateFloatAsState(liveViseme.lipPress, visemeSpring, label = "press")
    val smoothEnergy by animateFloatAsState(
        if (avatarState == AvatarState.LISTENING) micLevel else liveViseme.vocalEnergy,
        visemeSpring,
        label = "energy"
    )

    val accentColor by animateColorAsState(
        targetValue = when (avatarState) {
            AvatarState.IDLE -> CyanPulse
            AvatarState.LISTENING -> EmeraldReady
            AvatarState.THINKING -> AmberThink
            AvatarState.SPEAKING -> CyanGlow
        },
        animationSpec = tween(300),
        label = "accentColor"
    )

    val secondaryHalo by animateColorAsState(
        targetValue = when (avatarState) {
            AvatarState.THINKING -> AmberThink.copy(alpha = 0.45f)
            AvatarState.LISTENING -> EmeraldReady.copy(alpha = 0.45f)
            else -> VioletAura.copy(alpha = 0.40f)
        },
        animationSpec = tween(300),
        label = "secondaryHalo"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "haloOrbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = stageDescription },
        shape = RoundedCornerShape(28.dp),
        color = StudioSurface.copy(alpha = 0.68f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.46f),
                    StudioOutline.copy(alpha = 0.6f)
                )
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (renderMode == RenderMode.VIDU_CINEMA) {
                ViduLivingPortraitLayer(
                    persona = selectedPersona,
                    appearance = appearance,
                    cameraMotion = cameraMotion,
                    avatarState = avatarState,
                    clockSec = clockSec,
                    orbitAngle = orbitAngle,
                    accentColor = accentColor,
                    soulShieldEnabled = soulShieldEnabled,
                    sourcePhotoBitmap = sourcePhotoBitmap,
                    studioPortraitBitmap = studioPortraitBitmap,
                    jawOpen = smoothJaw,
                    mouthWidth = smoothWidth,
                    lipRound = smoothRound,
                    teethVisible = smoothTeeth,
                    lipPress = smoothPress,
                    vocalEnergy = smoothEnergy,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLifelikeDigitalHuman(
                        clockSec = clockSec,
                        orbitAngle = orbitAngle,
                        avatarState = avatarState,
                        appearance = appearance,
                        accentColor = accentColor,
                        secondaryHalo = secondaryHalo,
                        soulShieldEnabled = soulShieldEnabled,
                        jawOpen = smoothJaw,
                        mouthWidth = smoothWidth,
                        lipRound = smoothRound,
                        teethVisible = smoothTeeth,
                        lipPress = smoothPress,
                        vocalEnergy = smoothEnergy
                    )
                }
            }

            // Top-left live state indicator
            StatePill(
                avatarState = avatarState,
                accentColor = accentColor,
                displayName = appearance.displayName,
                personaLabel = personaLabel,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )

            // Top-right quick actions: Soul Shield badge + Photo Avatar trigger
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onToggleSoulShield,
                    shape = RoundedCornerShape(999.dp),
                    color = StudioObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(
                        1.dp,
                        if (soulShieldEnabled) EmeraldReady.copy(alpha = 0.7f) else StudioOutline
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("soul_shield_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Coded Soul Shield",
                            tint = if (soulShieldEnabled) EmeraldReady else TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (soulShieldEnabled) "SHIELD" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (soulShieldEnabled) EmeraldReady else TextSecondary
                        )
                    }
                }

                Surface(
                    onClick = onOpenPhotoGenerator,
                    shape = CircleShape,
                    color = StudioObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("photo_avatar_button")
                ) {
                    Box(
                        modifier = Modifier.size(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sourcePhotoBitmap != null) {
                            Image(
                                bitmap = sourcePhotoBitmap.asImageBitmap(),
                                contentDescription = "Photo Avatar Source",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Generate avatar from photo",
                                tint = CyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Bottom live closed captions + viseme HUD
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = avatarState == AvatarState.SPEAKING && liveViseme.activeSentence.isNotBlank(),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(220))
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioObsidian.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = liveViseme.activeSentence,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onToggleRenderMode,
                            shape = RoundedCornerShape(14.dp),
                            color = StudioObsidian.copy(alpha = 0.80f),
                            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("render_mode_toggle_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Switch Vidu Cinema and 2.5D Rig mode",
                                    tint = CyanGlow,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (renderMode == RenderMode.VIDU_CINEMA) "VIDU" else "2.5D",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
                                )
                            }
                        }

                        if (renderMode == RenderMode.VIDU_CINEMA) {
                            Surface(
                                onClick = onCycleCameraMotion,
                                shape = RoundedCornerShape(14.dp),
                                color = StudioObsidian.copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("camera_motion_pill")
                            ) {
                                Text(
                                    text = cameraMotion.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    VisemeHudPill(
                        avatarState = avatarState,
                        liveViseme = liveViseme,
                        jawOpen = smoothJaw,
                        vocalEnergy = smoothEnergy,
                        accentColor = accentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun StatePill(
    avatarState: AvatarState,
    accentColor: Color,
    displayName: String,
    personaLabel: String,
    modifier: Modifier = Modifier
) {
    val stateLabel = when (avatarState) {
        AvatarState.IDLE -> stringResource(R.string.state_idle)
        AvatarState.THINKING -> stringResource(R.string.state_thinking)
        AvatarState.SPEAKING -> stringResource(R.string.state_speaking)
        AvatarState.LISTENING -> stringResource(R.string.state_listening)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(StudioObsidian.copy(alpha = 0.76f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = "$displayName · $stateLabel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VisemeHudPill(
    avatarState: AvatarState,
    liveViseme: LiveVisemeState,
    jawOpen: Float,
    vocalEnergy: Float,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioObsidian.copy(alpha = 0.78f))
            .border(1.dp, StudioOutline.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "VISEME ${liveViseme.viseme.code.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = if (avatarState == AvatarState.SPEAKING) accentColor else TextSecondary
        )
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(StudioSurfaceElevated)
        ) {
            val meter = maxOf(jawOpen, vocalEnergy).coerceIn(0.06f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(meter)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor)
            )
        }
        Text(
            text = String.format("%.2f", maxOf(liveViseme.weight, vocalEnergy)),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}



private fun DrawScope.drawLifelikeDigitalHuman(
    clockSec: Float,
    orbitAngle: Float,
    avatarState: AvatarState,
    appearance: AvatarAppearance,
    accentColor: Color,
    secondaryHalo: Color,
    soulShieldEnabled: Boolean,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float,
    vocalEnergy: Float
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val unit = minDim / 260f

    val skinBase = Color(appearance.skinToneHex)
    val skinShadow = Color(appearance.skinShadowHex)
    val skinHighlight = lerp(skinBase, Color.White, 0.24f)
    val hairBase = Color(appearance.hairColorHex)
    val hairHighlight = Color(appearance.hairHighlightHex)
    val irisColor = Color(appearance.eyeColorHex)
    val lipColor = Color(appearance.lipToneHex)
    val attireColor = Color(appearance.attireColorHex)
    val attireShadow = lerp(attireColor, Color.Black, 0.45f)

    // Natural breathing and acoustic-driven head micro-motion
    val breath = sin(clockSec * 1.55f) * 2.1f * unit
    val headBob = when (avatarState) {
        AvatarState.SPEAKING -> (vocalEnergy * 3.0f * unit) + sin(clockSec * 4.6f) * 1.2f * unit
        AvatarState.THINKING -> sin(clockSec * 1.7f) * 1.3f * unit
        AvatarState.LISTENING -> sin(clockSec * 2.8f) * 1.0f * unit
        AvatarState.IDLE -> sin(clockSec * 1.55f) * 0.8f * unit
    }
    val headTiltDeg = when (avatarState) {
        AvatarState.THINKING -> 4.0f + sin(clockSec * 1.1f) * 1.3f
        AvatarState.SPEAKING -> sin(clockSec * 2.2f) * (1.4f + vocalEnergy * 1.6f)
        AvatarState.LISTENING -> -2.0f + sin(clockSec * 1.4f) * 0.7f
        AvatarState.IDLE -> sin(clockSec * 0.75f) * 1.0f
    }

    val centerX = w * 0.5f
    val headCenterY = h * 0.44f + headBob
    val haloRadius = 94f * unit * (1f + vocalEnergy * 0.11f)

    // 1. Studio key light & resonance backdrop
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.22f + vocalEnergy * 0.14f),
                secondaryHalo.copy(alpha = 0.11f),
                Color.Transparent
            ),
            center = Offset(centerX, headCenterY),
            radius = haloRadius * 1.5f
        ),
        radius = haloRadius * 1.5f,
        center = Offset(centerX, headCenterY)
    )

    if (soulShieldEnabled) {
        drawCodedSoulShield(
            cx = centerX,
            cy = headCenterY,
            radius = haloRadius * 1.04f,
            clockSec = clockSec,
            orbitAngle = orbitAngle,
            accentColor = accentColor,
            vocalEnergy = vocalEnergy
        )
    }

    // 2. Back hair layer behind shoulders and head
    drawBackHairLayer(
        cx = centerX,
        cy = headCenterY,
        unit = unit,
        faceAspect = appearance.faceAspect,
        hairStyle = appearance.hairStyle,
        hairBase = hairBase,
        hairHighlight = hairHighlight
    )

    // 3. Natural shoulders, collarbone & tailored studio attire
    val shoulderTopY = headCenterY + 66f * unit + breath * 0.65f
    val shoulderPath = Path().apply {
        moveTo(centerX - 92f * unit, h + 12f)
        cubicTo(
            centerX - 84f * unit, shoulderTopY + 12f * unit,
            centerX - 42f * unit, shoulderTopY - 4f * unit,
            centerX - 22f * unit, shoulderTopY - 8f * unit
        )
        lineTo(centerX + 22f * unit, shoulderTopY - 8f * unit)
        cubicTo(
            centerX + 42f * unit, shoulderTopY - 4f * unit,
            centerX + 84f * unit, shoulderTopY + 12f * unit,
            centerX + 92f * unit, h + 12f
        )
        close()
    }
    drawPath(
        path = shoulderPath,
        brush = Brush.verticalGradient(
            colors = listOf(attireColor, attireShadow),
            startY = shoulderTopY,
            endY = h
        )
    )
    // Open collar / neckline skin V-notch for natural human anatomy
    val necklinePath = Path().apply {
        moveTo(centerX - 23f * unit, shoulderTopY - 8f * unit)
        quadraticTo(centerX, shoulderTopY + 26f * unit, centerX + 23f * unit, shoulderTopY - 8f * unit)
        close()
    }
    drawPath(
        path = necklinePath,
        brush = Brush.verticalGradient(
            colors = listOf(skinShadow, skinBase),
            startY = shoulderTopY - 8f * unit,
            endY = shoulderTopY + 26f * unit
        )
    )

    // Neck with sternocleidomastoid & under-chin ambient occlusion shadow
    val neckW = 34f * unit
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(lerp(skinShadow, Color.Black, 0.25f), skinBase),
            startY = headCenterY + 34f * unit,
            endY = shoulderTopY + 10f * unit
        ),
        topLeft = Offset(centerX - neckW * 0.5f, headCenterY + 30f * unit),
        size = Size(neckW, 44f * unit),
        cornerRadius = CornerRadius(12f * unit, 12f * unit)
    )

    // 4. Head, realistic 3D-shaded face, eyes, hair, glasses, facial hair & viseme mouth
    rotate(degrees = headTiltDeg, pivot = Offset(centerX, headCenterY)) {
        val chinDrop = jawOpen * 5.6f * unit
        val faceW = 45.5f * unit * appearance.faceAspect
        val faceTopY = headCenterY - 58f * unit
        val chinY = headCenterY + 54f * unit + chinDrop

        // Realistic ears
        drawNaturalEar(centerX - faceW * 0.99f, headCenterY + 2f * unit, unit, isLeft = true, skinBase, skinShadow)
        drawNaturalEar(centerX + faceW * 0.99f, headCenterY + 2f * unit, unit, isLeft = false, skinBase, skinShadow)

        // Head contour with natural cheekbones & jawline
        val headPath = Path().apply {
            moveTo(centerX, faceTopY)
            cubicTo(
                centerX + faceW * 1.02f, faceTopY,
                centerX + faceW * 1.00f, headCenterY + 4f * unit,
                centerX + faceW * 0.78f, headCenterY + 26f * unit + chinDrop * 0.35f
            )
            cubicTo(
                centerX + faceW * 0.50f, chinY - 4f * unit,
                centerX + faceW * 0.20f, chinY,
                centerX, chinY
            )
            cubicTo(
                centerX - faceW * 0.20f, chinY,
                centerX - faceW * 0.50f, chinY - 4f * unit,
                centerX - faceW * 0.78f, headCenterY + 26f * unit + chinDrop * 0.35f
            )
            cubicTo(
                centerX - faceW * 1.00f, headCenterY + 4f * unit,
                centerX - faceW * 1.02f, faceTopY,
                centerX, faceTopY
            )
            close()
        }

        // Subsurface skin lighting (upper-left warm key light -> lower-right contour)
        drawPath(
            path = headPath,
            brush = Brush.radialGradient(
                colors = listOf(skinHighlight, skinBase, skinShadow),
                center = Offset(centerX - 11f * unit, headCenterY - 20f * unit),
                radius = 96f * unit
            )
        )

        // Subtle studio rim light on face contour
        drawPath(
            path = headPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.28f),
                    Color.Transparent,
                    VioletAura.copy(alpha = 0.22f)
                )
            ),
            style = Stroke(width = 1.6f * unit)
        )

        // Warm cheek subsurface blush
        val blushColor = lerp(lipColor, skinBase, 0.45f).copy(alpha = 0.26f)
        drawOval(
            color = blushColor,
            topLeft = Offset(centerX - 33f * unit, headCenterY + 6f * unit),
            size = Size(18f * unit, 11f * unit)
        )
        drawOval(
            color = blushColor,
            topLeft = Offset(centerX + 15f * unit, headCenterY + 6f * unit),
            size = Size(18f * unit, 11f * unit)
        )

        // Optional facial hair (stubble or beard) synced to chinDrop
        if (appearance.facialHair != FacialHairStyle.NONE) {
            drawFacialHair(
                cx = centerX,
                cy = headCenterY,
                faceW = faceW,
                chinY = chinY,
                unit = unit,
                style = appearance.facialHair,
                hairColor = hairBase
            )
        }

        // Blinking & eye gaze
        val blinkPhase = clockSec % 3.6f
        val eyeOpen = when {
            blinkPhase < 0.065f -> 1f - (blinkPhase / 0.065f)
            blinkPhase < 0.145f -> (blinkPhase - 0.065f) / 0.08f
            else -> 1f
        }.coerceIn(0.06f, 1f)

        val gazeX = when (avatarState) {
            AvatarState.THINKING -> (2.5f + sin(clockSec * 1.9f) * 1.2f) * unit
            AvatarState.SPEAKING -> sin(clockSec * 1.1f) * 0.7f * unit
            else -> sin(clockSec * 0.65f) * 0.6f * unit
        }
        val gazeY = if (avatarState == AvatarState.THINKING) -1.9f * unit else 0f

        val eyeY = headCenterY - 6f * unit
        val eyeOffsetX = 18f * unit

        // Eyebrows driven by vocal energy & thinking state
        val browLift = when (avatarState) {
            AvatarState.SPEAKING -> -vocalEnergy * 2.8f * unit
            AvatarState.THINKING -> 1.1f * unit
            else -> 0f
        }
        drawNaturalEyebrow(
            cx = centerX - eyeOffsetX,
            cy = eyeY - 12f * unit + browLift,
            isLeft = true,
            unit = unit,
            thickness = appearance.eyebrowThickness,
            hairColor = hairBase,
            isThinking = avatarState == AvatarState.THINKING
        )
        drawNaturalEyebrow(
            cx = centerX + eyeOffsetX,
            cy = eyeY - 12f * unit + browLift,
            isLeft = false,
            unit = unit,
            thickness = appearance.eyebrowThickness,
            hairColor = hairBase,
            isThinking = avatarState == AvatarState.THINKING
        )

        // Realistic eyes
        drawLifelikeEye(
            cx = centerX - eyeOffsetX,
            cy = eyeY,
            unit = unit,
            openness = eyeOpen,
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = irisColor,
            skinShadow = skinShadow
        )
        drawLifelikeEye(
            cx = centerX + eyeOffsetX,
            cy = eyeY,
            unit = unit,
            openness = eyeOpen,
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = irisColor,
            skinShadow = skinShadow
        )

        // Realistic 3D nose bridge, tip highlight & subtle nostrils
        drawNaturalNose(centerX, headCenterY, unit, skinHighlight, skinShadow)

        // Philtrum subtle shading
        drawLine(
            color = skinShadow.copy(alpha = 0.35f),
            start = Offset(centerX - 1.5f * unit, headCenterY + 18f * unit),
            end = Offset(centerX - 1.5f * unit, headCenterY + 25f * unit),
            strokeWidth = 1.1f * unit
        )
        drawLine(
            color = skinShadow.copy(alpha = 0.35f),
            start = Offset(centerX + 1.5f * unit, headCenterY + 18f * unit),
            end = Offset(centerX + 1.5f * unit, headCenterY + 25f * unit),
            strokeWidth = 1.1f * unit
        )

        // Articulated realistic viseme mouth
        drawRealisticVisemeMouth(
            cx = centerX,
            cy = headCenterY + 30.5f * unit + jawOpen * 1.4f * unit,
            unit = unit,
            jawOpen = jawOpen,
            mouthWidth = mouthWidth,
            lipRound = lipRound,
            teethVisible = teethVisible,
            lipPress = lipPress,
            lipColor = lipColor
        )

        // Optional glasses frames
        if (appearance.hasGlasses) {
            drawGlassesFrames(
                cx = centerX,
                eyeY = eyeY,
                eyeOffsetX = eyeOffsetX,
                unit = unit,
                frameColor = Color(appearance.glassesColorHex)
            )
        }

        // Front hair crown / bangs layered over forehead
        drawFrontHairLayer(
            cx = centerX,
            cy = headCenterY,
            faceW = faceW,
            faceTopY = faceTopY,
            unit = unit,
            hairStyle = appearance.hairStyle,
            hairBase = hairBase,
            hairHighlight = hairHighlight
        )
    }

    // Thinking orbital indicator
    if (avatarState == AvatarState.THINKING) {
        for (idx in 0..2) {
            val phase = clockSec * 4.2f + idx * (2f * PI.toFloat() / 3f)
            val dx = cos(phase) * 20f * unit
            val dy = sin(phase) * 6f * unit
            val alpha = (0.45f + 0.5f * ((sin(phase) + 1f) * 0.5f)).coerceIn(0.2f, 1f)
            drawCircle(
                color = AmberThink.copy(alpha = alpha),
                radius = 3.2f * unit,
                center = Offset(centerX + dx, headCenterY - 82f * unit + dy)
            )
        }
    }
}

internal fun DrawScope.drawCodedSoulShield(
    cx: Float,
    cy: Float,
    radius: Float,
    clockSec: Float,
    orbitAngle: Float,
    accentColor: Color,
    vocalEnergy: Float
) {
    val shieldTint = lerp(EmeraldReady, accentColor, 0.45f)
    val hexPath = Path()
    val sides = 6
    val pulseR = radius * (1f + sin(clockSec * 2.2f) * 0.015f + vocalEnergy * 0.04f)

    rotate(degrees = orbitAngle * 0.25f, pivot = Offset(cx, cy)) {
        for (i in 0 until sides) {
            val angle = (i * 60.0) * PI / 180.0
            val px = cx + (cos(angle) * pulseR).toFloat()
            val py = cy + (sin(angle) * pulseR).toFloat()
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()

        drawPath(
            path = hexPath,
            color = shieldTint.copy(alpha = 0.28f + vocalEnergy * 0.25f),
            style = Stroke(width = 1.6f, join = StrokeJoin.Round)
        )

        for (i in 0 until sides) {
            val angle = (i * 60.0) * PI / 180.0
            val px = cx + (cos(angle) * pulseR).toFloat()
            val py = cy + (sin(angle) * pulseR).toFloat()
            drawCircle(
                color = shieldTint.copy(alpha = 0.65f),
                radius = 3.2f,
                center = Offset(px, py)
            )
        }
    }

    rotate(degrees = -orbitAngle * 0.4f, pivot = Offset(cx, cy)) {
        drawArc(
            color = shieldTint.copy(alpha = 0.36f),
            startAngle = 18f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(cx - pulseR * 0.94f, cy - pulseR * 0.94f),
            size = Size(pulseR * 1.88f, pulseR * 1.88f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
        drawArc(
            color = CyanPulse.copy(alpha = 0.32f),
            startAngle = 198f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(cx - pulseR * 0.94f, cy - pulseR * 0.94f),
            size = Size(pulseR * 1.88f, pulseR * 1.88f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawNaturalEar(
    cx: Float,
    cy: Float,
    unit: Float,
    isLeft: Boolean,
    skinBase: Color,
    skinShadow: Color
) {
    val offset = if (isLeft) -3.5f * unit else 3.5f * unit
    drawOval(
        brush = Brush.verticalGradient(listOf(skinBase, skinShadow)),
        topLeft = Offset(cx + offset - 5.5f * unit, cy - 11f * unit),
        size = Size(11f * unit, 22f * unit)
    )
    drawOval(
        color = skinShadow.copy(alpha = 0.45f),
        topLeft = Offset(cx + offset - 2.6f * unit, cy - 6f * unit),
        size = Size(5.2f * unit, 12f * unit)
    )
}

private fun DrawScope.drawBackHairLayer(
    cx: Float,
    cy: Float,
    unit: Float,
    faceAspect: Float,
    hairStyle: HairStyle,
    hairBase: Color,
    hairHighlight: Color
) {
    val w = 52f * unit * faceAspect
    val top = cy - 72f * unit
    val bottom = when (hairStyle) {
        HairStyle.SHORT_CROP, HairStyle.SLICK_BACK -> cy + 12f * unit
        HairStyle.WAVED_BOB -> cy + 56f * unit
        HairStyle.LONG_FLOWING -> cy + 108f * unit
        HairStyle.CURLY_CROWN -> cy + 44f * unit
    }
    val spread = when (hairStyle) {
        HairStyle.CURLY_CROWN -> 1.24f
        HairStyle.LONG_FLOWING -> 1.18f
        HairStyle.WAVED_BOB -> 1.14f
        else -> 1.03f
    }
    val backPath = Path().apply {
        moveTo(cx - w * spread, cy)
        cubicTo(cx - w * spread, top, cx + w * spread, top, cx + w * spread, cy)
        cubicTo(
            cx + w * spread * 1.06f, bottom,
            cx - w * spread * 1.06f, bottom,
            cx - w * spread, cy
        )
        close()
    }
    drawPath(
        path = backPath,
        brush = Brush.verticalGradient(listOf(hairHighlight, hairBase))
    )
}

private fun DrawScope.drawFrontHairLayer(
    cx: Float,
    cy: Float,
    faceW: Float,
    faceTopY: Float,
    unit: Float,
    hairStyle: HairStyle,
    hairBase: Color,
    hairHighlight: Color
) {
    val crownPath = Path().apply {
        when (hairStyle) {
            HairStyle.SHORT_CROP, HairStyle.SLICK_BACK -> {
                moveTo(cx - faceW * 0.96f, cy - 20f * unit)
                cubicTo(
                    cx - faceW * 0.85f, faceTopY - 12f * unit,
                    cx + faceW * 0.85f, faceTopY - 12f * unit,
                    cx + faceW * 0.96f, cy - 20f * unit
                )
                quadraticTo(cx, cy - 39f * unit, cx - faceW * 0.96f, cy - 20f * unit)
            }
            HairStyle.CURLY_CROWN -> {
                moveTo(cx - faceW * 1.06f, cy - 14f * unit)
                cubicTo(
                    cx - faceW * 1.12f, faceTopY - 22f * unit,
                    cx + faceW * 1.12f, faceTopY - 22f * unit,
                    cx + faceW * 1.06f, cy - 14f * unit
                )
                cubicTo(
                    cx + faceW * 0.55f, cy - 35f * unit,
                    cx - faceW * 0.55f, cy - 35f * unit,
                    cx - faceW * 1.06f, cy - 14f * unit
                )
            }
            else -> {
                // Soft parted sweep for WAVED_BOB / LONG_FLOWING
                moveTo(cx - faceW * 0.98f, cy - 12f * unit)
                cubicTo(
                    cx - faceW * 0.88f, faceTopY - 14f * unit,
                    cx + faceW * 0.88f, faceTopY - 14f * unit,
                    cx + faceW * 0.98f, cy - 12f * unit
                )
                cubicTo(
                    cx + faceW * 0.45f, cy - 36f * unit,
                    cx - faceW * 0.08f, cy - 33f * unit,
                    cx - faceW * 0.20f, cy - 26f * unit
                )
                cubicTo(
                    cx - faceW * 0.48f, cy - 34f * unit,
                    cx - faceW * 0.78f, cy - 22f * unit,
                    cx - faceW * 0.98f, cy - 12f * unit
                )
            }
        }
        close()
    }
    drawPath(
        path = crownPath,
        brush = Brush.linearGradient(
            colors = listOf(hairBase, hairHighlight, hairBase),
            start = Offset(cx - faceW, faceTopY),
            end = Offset(cx + faceW, cy)
        )
    )
}

private fun DrawScope.drawFacialHair(
    cx: Float,
    cy: Float,
    faceW: Float,
    chinY: Float,
    unit: Float,
    style: FacialHairStyle,
    hairColor: Color
) {
    val alpha = if (style == FacialHairStyle.STUBBLE) 0.22f else 0.82f
    val beardPath = Path().apply {
        moveTo(cx - faceW * 0.82f, cy + 16f * unit)
        cubicTo(
            cx - faceW * 0.62f, chinY + 2f * unit,
            cx + faceW * 0.62f, chinY + 2f * unit,
            cx + faceW * 0.82f, cy + 16f * unit
        )
        quadraticTo(cx, cy + 24f * unit, cx - faceW * 0.82f, cy + 16f * unit)
        close()
    }
    drawPath(path = beardPath, color = hairColor.copy(alpha = alpha))
}

private fun DrawScope.drawNaturalEyebrow(
    cx: Float,
    cy: Float,
    isLeft: Boolean,
    unit: Float,
    thickness: Float,
    hairColor: Color,
    isThinking: Boolean
) {
    val dir = if (isLeft) -1f else 1f
    val innerY = if (isThinking) cy + 1.8f * unit else cy
    val browPath = Path().apply {
        moveTo(cx - dir * 8.0f * unit, innerY)
        quadraticTo(cx, cy - 3.4f * unit, cx + dir * 9.0f * unit, cy + 1.3f * unit)
    }
    drawPath(
        path = browPath,
        color = hairColor.copy(alpha = 0.88f),
        style = Stroke(width = 2.6f * unit * thickness, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawLifelikeEye(
    cx: Float,
    cy: Float,
    unit: Float,
    openness: Float,
    gazeX: Float,
    gazeY: Float,
    irisColor: Color,
    skinShadow: Color
) {
    val eyeW = 17.5f * unit
    val eyeH = (9.2f * unit * openness).coerceAtLeast(1.3f * unit)

    // Upper eyelid crease
    drawArc(
        color = skinShadow.copy(alpha = 0.55f),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(cx - eyeW * 0.56f, cy - eyeH * 1.45f),
        size = Size(eyeW * 1.12f, eyeH * 1.6f),
        style = Stroke(width = 1.2f * unit, cap = StrokeCap.Round)
    )

    // Sclera with soft perimeter shadow
    val eyePath = Path().apply {
        moveTo(cx - eyeW * 0.5f, cy)
        quadraticTo(cx, cy - eyeH, cx + eyeW * 0.5f, cy)
        quadraticTo(cx, cy + eyeH * 0.82f, cx - eyeW * 0.5f, cy)
        close()
    }
    drawPath(
        path = eyePath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
            center = Offset(cx, cy),
            radius = eyeW * 0.55f
        )
    )

    if (openness > 0.22f) {
        val irisCenter = Offset(cx + gazeX, cy + gazeY)
        val irisR = (4.6f * unit * openness.coerceAtMost(1f)).coerceAtLeast(1.5f * unit)
        val darkRim = lerp(irisColor, Color.Black, 0.55f)
        val innerFiber = lerp(irisColor, Color.White, 0.25f)

        drawCircle(color = darkRim, radius = irisR, center = irisCenter)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(innerFiber, irisColor, darkRim),
                center = irisCenter,
                radius = irisR * 0.9f
            ),
            radius = irisR * 0.88f,
            center = irisCenter
        )
        drawCircle(color = Color(0xFF090D16), radius = irisR * 0.44f, center = irisCenter)
        // Corneal window glint
        drawCircle(
            color = Color.White.copy(alpha = 0.94f),
            radius = irisR * 0.23f,
            center = Offset(irisCenter.x - irisR * 0.34f, irisCenter.y - irisR * 0.34f)
        )
    }

    // Upper & subtle lower lash line
    val upperLash = Path().apply {
        moveTo(cx - eyeW * 0.54f, cy)
        quadraticTo(cx, cy - eyeH * 1.04f, cx + eyeW * 0.54f, cy)
    }
    drawPath(
        path = upperLash,
        color = Color(0xFF1E1B18),
        style = Stroke(width = 2.2f * unit, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawNaturalNose(
    cx: Float,
    headCenterY: Float,
    unit: Float,
    skinHighlight: Color,
    skinShadow: Color
) {
    // Soft bridge highlight
    drawLine(
        color = skinHighlight.copy(alpha = 0.42f),
        start = Offset(cx, headCenterY - 6f * unit),
        end = Offset(cx, headCenterY + 12f * unit),
        strokeWidth = 3.2f * unit,
        cap = StrokeCap.Round
    )
    // Nose tip shadow & nostrils
    val noseShadow = Path().apply {
        moveTo(cx - 6.5f * unit, headCenterY + 14.5f * unit)
        quadraticTo(cx, headCenterY + 18.5f * unit, cx + 6.5f * unit, headCenterY + 14.5f * unit)
    }
    drawPath(
        path = noseShadow,
        color = skinShadow.copy(alpha = 0.72f),
        style = Stroke(width = 1.8f * unit, cap = StrokeCap.Round)
    )
    drawCircle(
        color = skinShadow.copy(alpha = 0.55f),
        radius = 1.4f * unit,
        center = Offset(cx - 4.2f * unit, headCenterY + 15.2f * unit)
    )
    drawCircle(
        color = skinShadow.copy(alpha = 0.55f),
        radius = 1.4f * unit,
        center = Offset(cx + 4.2f * unit, headCenterY + 15.2f * unit)
    )
}

private fun DrawScope.drawGlassesFrames(
    cx: Float,
    eyeY: Float,
    eyeOffsetX: Float,
    unit: Float,
    frameColor: Color
) {
    val lensW = 24f * unit
    val lensH = 16f * unit
    val leftRect = Offset(cx - eyeOffsetX - lensW * 0.5f, eyeY - lensH * 0.5f)
    val rightRect = Offset(cx + eyeOffsetX - lensW * 0.5f, eyeY - lensH * 0.5f)

    drawRoundRect(
        color = frameColor.copy(alpha = 0.88f),
        topLeft = leftRect,
        size = Size(lensW, lensH),
        cornerRadius = CornerRadius(5f * unit, 5f * unit),
        style = Stroke(width = 2.1f * unit)
    )
    drawRoundRect(
        color = frameColor.copy(alpha = 0.88f),
        topLeft = rightRect,
        size = Size(lensW, lensH),
        cornerRadius = CornerRadius(5f * unit, 5f * unit),
        style = Stroke(width = 2.1f * unit)
    )
    drawLine(
        color = frameColor.copy(alpha = 0.88f),
        start = Offset(cx - eyeOffsetX + lensW * 0.5f, eyeY - 1.5f * unit),
        end = Offset(cx + eyeOffsetX - lensW * 0.5f, eyeY - 1.5f * unit),
        strokeWidth = 2.0f * unit
    )
}

private fun DrawScope.drawRealisticVisemeMouth(
    cx: Float,
    cy: Float,
    unit: Float,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float,
    lipColor: Color
) {
    val halfW = (10.5f + mouthWidth * 13.0f) * unit
    val openH = (jawOpen * 14.5f * (1f - lipPress * 0.9f)).coerceAtLeast(0.5f * unit)
    val cornerLift = (1f - lipRound) * 2.0f * unit
    val upperLipShade = lerp(lipColor, Color.Black, 0.20f)
    val lowerLipHighlight = lerp(lipColor, Color.White, 0.22f)

    if (openH > 1.7f * unit) {
        val cavityPath = Path().apply {
            moveTo(cx - halfW * 0.92f, cy - cornerLift * 0.3f)
            quadraticTo(cx, cy - openH * 0.44f, cx + halfW * 0.92f, cy - cornerLift * 0.3f)
            quadraticTo(cx, cy + openH * 1.12f, cx - halfW * 0.92f, cy - cornerLift * 0.3f)
            close()
        }
        drawPath(path = cavityPath, color = Color(0xFF280B14))

        if (teethVisible > 0.18f && openH > 2.8f * unit) {
            val teethH = (openH * 0.38f * teethVisible).coerceAtMost(4.4f * unit)
            drawRoundRect(
                color = Color(0xFFF8FAFC).copy(alpha = (teethVisible * 0.92f).coerceIn(0f, 0.95f)),
                topLeft = Offset(cx - halfW * 0.60f, cy - openH * 0.25f),
                size = Size(halfW * 1.20f, teethH),
                cornerRadius = CornerRadius(2.4f * unit, 2.4f * unit)
            )
        }

        if (jawOpen > 0.38f) {
            drawOval(
                color = Color(0xFFB14B65).copy(alpha = 0.85f),
                topLeft = Offset(cx - halfW * 0.46f, cy + openH * 0.34f),
                size = Size(halfW * 0.92f, openH * 0.46f)
            )
        }
    }

    val upperLip = Path().apply {
        moveTo(cx - halfW, cy - cornerLift * 0.5f)
        quadraticTo(cx - halfW * 0.4f, cy - openH * 0.46f - 2.7f * unit, cx, cy - openH * 0.38f - 1.5f * unit)
        quadraticTo(cx + halfW * 0.4f, cy - openH * 0.46f - 2.7f * unit, cx + halfW, cy - cornerLift * 0.5f)
    }

    val lowerLip = Path().apply {
        moveTo(cx - halfW, cy - cornerLift * 0.5f)
        quadraticTo(cx, cy + openH * 1.12f + 2.4f * unit, cx + halfW, cy - cornerLift * 0.5f)
    }

    drawPath(
        path = upperLip,
        color = upperLipShade,
        style = Stroke(width = 2.7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = lowerLip,
        color = lipColor,
        style = Stroke(width = 3.2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Specular sheen on lower lip
    drawArc(
        color = lowerLipHighlight.copy(alpha = 0.5f),
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(cx - halfW * 0.35f, cy + openH * 0.55f),
        size = Size(halfW * 0.70f, 3.0f * unit),
        style = Stroke(width = 1.2f * unit, cap = StrokeCap.Round)
    )

    if (openH <= 1.9f * unit) {
        drawLine(
            color = Color(0xFF3E1824).copy(alpha = 0.72f),
            start = Offset(cx - halfW * 0.85f, cy),
            end = Offset(cx + halfW * 0.85f, cy),
            strokeWidth = 1.4f * unit,
            cap = StrokeCap.Round
        )
    }
}
