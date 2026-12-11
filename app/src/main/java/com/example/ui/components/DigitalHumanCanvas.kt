package com.example.ui.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarState
import com.example.model.LiveVisemeState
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
    liveViseme: LiveVisemeState,
    personaName: String,
    modifier: Modifier = Modifier
) {
    val stageDescription = stringResource(R.string.cd_avatar_stage)

    // Smooth continuous clock for breathing, blinking, and halo motion
    var clockSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNano = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                clockSec = (now - startNano) / 1_000_000_000f
            }
        }
    }

    // Fast spring smoothing for viseme blendshapes
    val visemeSpring = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessHigh
    )
    val smoothJaw by animateFloatAsState(liveViseme.jawOpen, visemeSpring, label = "jaw")
    val smoothWidth by animateFloatAsState(liveViseme.mouthWidth, visemeSpring, label = "width")
    val smoothRound by animateFloatAsState(liveViseme.lipRound, visemeSpring, label = "round")
    val smoothTeeth by animateFloatAsState(liveViseme.teethVisible, visemeSpring, label = "teeth")
    val smoothPress by animateFloatAsState(liveViseme.lipPress, visemeSpring, label = "press")

    val accentColor by animateColorAsState(
        targetValue = when (avatarState) {
            AvatarState.IDLE -> CyanPulse
            AvatarState.LISTENING -> EmeraldReady
            AvatarState.THINKING -> AmberThink
            AvatarState.SPEAKING -> CyanGlow
        },
        animationSpec = tween(320),
        label = "accentColor"
    )

    val secondaryHalo by animateColorAsState(
        targetValue = when (avatarState) {
            AvatarState.THINKING -> AmberThink.copy(alpha = 0.45f)
            AvatarState.LISTENING -> EmeraldReady.copy(alpha = 0.45f)
            else -> VioletAura.copy(alpha = 0.4f)
        },
        animationSpec = tween(320),
        label = "secondaryHalo"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "haloOrbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = stageDescription },
        shape = RoundedCornerShape(28.dp),
        color = StudioSurface.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.42f),
                    StudioOutline.copy(alpha = 0.55f)
                )
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawDigitalHumanAvatar(
                    clockSec = clockSec,
                    orbitAngle = orbitAngle,
                    avatarState = avatarState,
                    accentColor = accentColor,
                    secondaryHalo = secondaryHalo,
                    jawOpen = smoothJaw,
                    mouthWidth = smoothWidth,
                    lipRound = smoothRound,
                    teethVisible = smoothTeeth,
                    lipPress = smoothPress
                )
            }

            // Top-left live state indicator
            StatePill(
                avatarState = avatarState,
                accentColor = accentColor,
                personaName = personaName,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )

            // Bottom-center live viseme HUD pill
            VisemeHudPill(
                avatarState = avatarState,
                liveViseme = liveViseme,
                jawOpen = smoothJaw,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun StatePill(
    avatarState: AvatarState,
    accentColor: Color,
    personaName: String,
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
            .background(StudioObsidian.copy(alpha = 0.72f))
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
            text = "$personaName · $stateLabel",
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
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioObsidian.copy(alpha = 0.76f))
            .border(1.dp, StudioOutline.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "VISEME ${liveViseme.viseme.code.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = if (avatarState == AvatarState.SPEAKING) accentColor else TextSecondary
        )
        // Mini real-time jaw aperture meter
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(StudioSurfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(jawOpen.coerceIn(0.06f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor)
            )
        }
        Text(
            text = String.format("%.2f", liveViseme.weight),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

private fun DrawScope.drawDigitalHumanAvatar(
    clockSec: Float,
    orbitAngle: Float,
    avatarState: AvatarState,
    accentColor: Color,
    secondaryHalo: Color,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val unit = minDim / 260f

    // Subtle breathing & conversational head kinematics
    val breath = sin(clockSec * 1.6f) * 2.2f * unit
    val headBob = when (avatarState) {
        AvatarState.SPEAKING -> (jawOpen * 2.6f * unit) + sin(clockSec * 5.2f) * 1.4f * unit
        AvatarState.THINKING -> sin(clockSec * 1.8f) * 1.5f * unit
        AvatarState.LISTENING -> sin(clockSec * 3.0f) * 1.1f * unit
        AvatarState.IDLE -> sin(clockSec * 1.6f) * 0.9f * unit
    }
    val headTiltDeg = when (avatarState) {
        AvatarState.THINKING -> 4.2f + sin(clockSec * 1.2f) * 1.4f
        AvatarState.SPEAKING -> sin(clockSec * 2.4f) * 2.2f
        AvatarState.LISTENING -> -2.5f + sin(clockSec * 1.5f) * 0.8f
        AvatarState.IDLE -> sin(clockSec * 0.8f) * 1.1f
    }

    val centerX = w * 0.5f
    val headCenterY = h * 0.44f + headBob

    // 1. Ambient neural resonance halo
    val pulseScale = when (avatarState) {
        AvatarState.SPEAKING -> 1f + jawOpen * 0.12f
        AvatarState.THINKING -> 1f + sin(clockSec * 4.5f) * 0.05f
        AvatarState.LISTENING -> 1f + sin(clockSec * 6.0f) * 0.06f
        AvatarState.IDLE -> 1f + sin(clockSec * 1.6f) * 0.025f
    }
    val haloRadius = 92f * unit * pulseScale

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.24f),
                secondaryHalo.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset(centerX, headCenterY),
            radius = haloRadius * 1.45f
        ),
        radius = haloRadius * 1.45f,
        center = Offset(centerX, headCenterY)
    )

    // Orbiting telemetry ring
    rotate(degrees = orbitAngle, pivot = Offset(centerX, headCenterY)) {
        drawArc(
            color = accentColor.copy(alpha = if (avatarState == AvatarState.IDLE) 0.28f else 0.65f),
            startAngle = 0f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(centerX - haloRadius, headCenterY - haloRadius),
            size = Size(haloRadius * 2f, haloRadius * 2f),
            style = Stroke(width = 2.2f * unit, cap = StrokeCap.Round)
        )
        drawArc(
            color = secondaryHalo,
            startAngle = 185f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(centerX - haloRadius * 1.07f, headCenterY - haloRadius * 1.07f),
            size = Size(haloRadius * 2.14f, haloRadius * 2.14f),
            style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round)
        )
    }

    // 2. Sculpted Shoulders & Collarbone Silhouette
    val shoulderTopY = headCenterY + 64f * unit + breath * 0.6f
    val shoulderPath = Path().apply {
        moveTo(centerX - 86f * unit, h + 10f)
        cubicTo(
            centerX - 80f * unit, shoulderTopY + 12f * unit,
            centerX - 42f * unit, shoulderTopY - 4f * unit,
            centerX - 21f * unit, shoulderTopY - 8f * unit
        )
        lineTo(centerX + 21f * unit, shoulderTopY - 8f * unit)
        cubicTo(
            centerX + 42f * unit, shoulderTopY - 4f * unit,
            centerX + 80f * unit, shoulderTopY + 12f * unit,
            centerX + 86f * unit, h + 10f
        )
        close()
    }
    drawPath(
        path = shoulderPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1E2942),
                Color(0xFF0E1424)
            ),
            startY = shoulderTopY,
            endY = h
        )
    )
    drawPath(
        path = shoulderPath,
        color = accentColor.copy(alpha = 0.25f),
        style = Stroke(width = 1.5f * unit)
    )

    // Neck cylinder with soft shadow under chin
    val neckWidth = 34f * unit
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF141C2F), Color(0xFF273554)),
            startY = headCenterY + 34f * unit,
            endY = shoulderTopY + 18f * unit
        ),
        topLeft = Offset(centerX - neckWidth * 0.5f, headCenterY + 32f * unit),
        size = Size(neckWidth, 42f * unit),
        cornerRadius = CornerRadius(12f * unit, 12f * unit)
    )

    // 3. Head, Face, Eyes & Articulated Viseme Mouth (tilted smoothly)
    rotate(degrees = headTiltDeg, pivot = Offset(centerX, headCenterY)) {
        val chinDrop = jawOpen * 5.2f * unit
        val faceW = 46f * unit
        val faceTopY = headCenterY - 58f * unit
        val chinY = headCenterY + 54f * unit + chinDrop

        // Stylistic back hair / digital aura crest
        val crestPath = Path().apply {
            moveTo(centerX - faceW * 1.12f, headCenterY - 4f * unit)
            cubicTo(
                centerX - faceW * 1.18f, faceTopY - 10f * unit,
                centerX - faceW * 0.35f, faceTopY - 22f * unit,
                centerX, faceTopY - 20f * unit
            )
            cubicTo(
                centerX + faceW * 0.35f, faceTopY - 22f * unit,
                centerX + faceW * 1.18f, faceTopY - 10f * unit,
                centerX + faceW * 1.12f, headCenterY - 4f * unit
            )
            cubicTo(
                centerX + faceW * 1.05f, headCenterY + 24f * unit,
                centerX - faceW * 1.05f, headCenterY + 24f * unit,
                centerX - faceW * 1.12f, headCenterY - 4f * unit
            )
            close()
        }
        drawPath(
            path = crestPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1A2540), Color(0xFF2E1E59))
            )
        )

        // Ears / neural acoustic transducers
        val earColor = if (avatarState == AvatarState.LISTENING) EmeraldReady else accentColor
        drawRoundRect(
            color = Color(0xFF26334D),
            topLeft = Offset(centerX - faceW * 1.06f, headCenterY - 8f * unit),
            size = Size(9f * unit, 24f * unit),
            cornerRadius = CornerRadius(5f * unit, 5f * unit)
        )
        drawRoundRect(
            color = earColor.copy(alpha = 0.7f),
            topLeft = Offset(centerX - faceW * 1.04f, headCenterY - 2f * unit),
            size = Size(3.2f * unit, 12f * unit),
            cornerRadius = CornerRadius(2f * unit, 2f * unit)
        )
        drawRoundRect(
            color = Color(0xFF26334D),
            topLeft = Offset(centerX + faceW * 1.06f - 9f * unit, headCenterY - 8f * unit),
            size = Size(9f * unit, 24f * unit),
            cornerRadius = CornerRadius(5f * unit, 5f * unit)
        )
        drawRoundRect(
            color = earColor.copy(alpha = 0.7f),
            topLeft = Offset(centerX + faceW * 1.04f - 3.2f * unit, headCenterY - 2f * unit),
            size = Size(3.2f * unit, 12f * unit),
            cornerRadius = CornerRadius(2f * unit, 2f * unit)
        )

        // Sculpted Head Contour
        val headPath = Path().apply {
            moveTo(centerX, faceTopY)
            cubicTo(
                centerX + faceW * 1.02f, faceTopY,
                centerX + faceW * 1.02f, headCenterY + 6f * unit,
                centerX + faceW * 0.76f, headCenterY + 26f * unit + chinDrop * 0.4f
            )
            cubicTo(
                centerX + faceW * 0.50f, chinY - 4f * unit,
                centerX + faceW * 0.18f, chinY,
                centerX, chinY
            )
            cubicTo(
                centerX - faceW * 0.18f, chinY,
                centerX - faceW * 0.50f, chinY - 4f * unit,
                centerX - faceW * 0.76f, headCenterY + 26f * unit + chinDrop * 0.4f
            )
            cubicTo(
                centerX - faceW * 1.02f, headCenterY + 6f * unit,
                centerX - faceW * 1.02f, faceTopY,
                centerX, faceTopY
            )
            close()
        }

        drawPath(
            path = headPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE2E8F0),
                    Color(0xFFCBD5E1),
                    Color(0xFF94A3B8)
                ),
                center = Offset(centerX - 10f * unit, headCenterY - 18f * unit),
                radius = 95f * unit
            )
        )
        // Rim highlight on face contour
        drawPath(
            path = headPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.75f),
                    VioletAura.copy(alpha = 0.3f),
                    accentColor.copy(alpha = 0.55f)
                )
            ),
            style = Stroke(width = 1.8f * unit)
        )

        // Forehead holographic crown / hair sweep
        val bangsPath = Path().apply {
            moveTo(centerX - faceW * 0.94f, headCenterY - 18f * unit)
            cubicTo(
                centerX - faceW * 0.78f, faceTopY - 6f * unit,
                centerX + faceW * 0.78f, faceTopY - 6f * unit,
                centerX + faceW * 0.94f, headCenterY - 18f * unit
            )
            cubicTo(
                centerX + faceW * 0.45f, headCenterY - 36f * unit,
                centerX - faceW * 0.15f, headCenterY - 26f * unit,
                centerX - faceW * 0.94f, headCenterY - 18f * unit
            )
            close()
        }
        drawPath(
            path = bangsPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1E293B), Color(0xFF312E81))
            )
        )

        // Blink calculation (natural blink every 3.4s)
        val blinkPhase = clockSec % 3.4f
        val eyeOpen = when {
            blinkPhase < 0.07f -> 1f - (blinkPhase / 0.07f)
            blinkPhase < 0.15f -> (blinkPhase - 0.07f) / 0.08f
            else -> 1f
        }.coerceIn(0.08f, 1f)

        // Subtle gaze saccades when thinking
        val gazeX = when (avatarState) {
            AvatarState.THINKING -> (2.4f + sin(clockSec * 2.1f) * 1.4f) * unit
            AvatarState.SPEAKING -> sin(clockSec * 1.3f) * 1.0f * unit
            else -> sin(clockSec * 0.7f) * 0.8f * unit
        }
        val gazeY = when (avatarState) {
            AvatarState.THINKING -> -1.8f * unit
            else -> 0f
        }

        val eyeY = headCenterY - 6f * unit
        val eyeOffsetX = 18.5f * unit

        // Eyebrows (expressive lift when speaking, slight furrow when thinking)
        val browLift = when (avatarState) {
            AvatarState.SPEAKING -> -jawOpen * 2.4f * unit
            AvatarState.THINKING -> 1.2f * unit
            else -> 0f
        }
        drawEyebrow(centerX - eyeOffsetX, eyeY - 12.5f * unit + browLift, isLeft = true, unit = unit, isThinking = avatarState == AvatarState.THINKING)
        drawEyebrow(centerX + eyeOffsetX, eyeY - 12.5f * unit + browLift, isLeft = false, unit = unit, isThinking = avatarState == AvatarState.THINKING)

        // Eyes
        drawExpressiveEye(
            cx = centerX - eyeOffsetX,
            cy = eyeY,
            unit = unit,
            openness = eyeOpen,
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = accentColor
        )
        drawExpressiveEye(
            cx = centerX + eyeOffsetX,
            cy = eyeY,
            unit = unit,
            openness = eyeOpen,
            gazeX = gazeX,
            gazeY = gazeY,
            irisColor = accentColor
        )

        // Subtle bridge & nose contour
        val nosePath = Path().apply {
            moveTo(centerX, eyeY + 2f * unit)
            quadraticTo(
                centerX + 2.5f * unit, headCenterY + 13f * unit,
                centerX + 4f * unit, headCenterY + 15.5f * unit
            )
            quadraticTo(
                centerX, headCenterY + 17.5f * unit,
                centerX - 3.5f * unit, headCenterY + 15.5f * unit
            )
        }
        drawPath(
            path = nosePath,
            color = Color(0xFF64748B).copy(alpha = 0.55f),
            style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Soft cheek luminescence
        drawCircle(
            color = accentColor.copy(alpha = 0.11f),
            radius = 11f * unit,
            center = Offset(centerX - 24f * unit, headCenterY + 13f * unit)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.11f),
            radius = 11f * unit,
            center = Offset(centerX + 24f * unit, headCenterY + 13f * unit)
        )

        // 4. Articulated Viseme Mouth
        drawVisemeMouth(
            cx = centerX,
            cy = headCenterY + 30.5f * unit + jawOpen * 1.4f * unit,
            unit = unit,
            jawOpen = jawOpen,
            mouthWidth = mouthWidth,
            lipRound = lipRound,
            teethVisible = teethVisible,
            lipPress = lipPress,
            accentColor = accentColor
        )
    }

    // Thinking orbital dots above head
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

private fun DrawScope.drawEyebrow(
    cx: Float,
    cy: Float,
    isLeft: Boolean,
    unit: Float,
    isThinking: Boolean
) {
    val dir = if (isLeft) -1f else 1f
    val innerY = if (isThinking) cy + 1.8f * unit else cy
    val browPath = Path().apply {
        moveTo(cx - dir * 7.5f * unit, innerY)
        quadraticTo(cx, cy - 3.2f * unit, cx + dir * 8.5f * unit, cy + 1.2f * unit)
    }
    drawPath(
        path = browPath,
        color = Color(0xFF1E293B),
        style = Stroke(width = 2.4f * unit, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawExpressiveEye(
    cx: Float,
    cy: Float,
    unit: Float,
    openness: Float,
    gazeX: Float,
    gazeY: Float,
    irisColor: Color
) {
    val eyeW = 16.5f * unit
    val eyeH = (9.5f * unit * openness).coerceAtLeast(1.4f * unit)

    // Sclera almond shape
    val eyePath = Path().apply {
        moveTo(cx - eyeW * 0.5f, cy)
        quadraticTo(cx, cy - eyeH, cx + eyeW * 0.5f, cy)
        quadraticTo(cx, cy + eyeH * 0.85f, cx - eyeW * 0.5f, cy)
        close()
    }
    drawPath(path = eyePath, color = Color(0xFFF8FAFC))

    if (openness > 0.22f) {
        val irisCenter = Offset(cx + gazeX, cy + gazeY)
        val irisR = (4.5f * unit * openness.coerceAtMost(1f)).coerceAtLeast(1.5f * unit)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(irisColor, Color(0xFF1E3A5F)),
                center = irisCenter,
                radius = irisR
            ),
            radius = irisR,
            center = irisCenter
        )
        drawCircle(
            color = Color(0xFF090D16),
            radius = irisR * 0.48f,
            center = irisCenter
        )
        // Specular catchlight
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = irisR * 0.24f,
            center = Offset(irisCenter.x - irisR * 0.32f, irisCenter.y - irisR * 0.32f)
        )
    }

    // Upper lash line
    val lashPath = Path().apply {
        moveTo(cx - eyeW * 0.54f, cy)
        quadraticTo(cx, cy - eyeH * 1.05f, cx + eyeW * 0.54f, cy)
    }
    drawPath(
        path = lashPath,
        color = Color(0xFF0F172A),
        style = Stroke(width = 2.1f * unit, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawVisemeMouth(
    cx: Float,
    cy: Float,
    unit: Float,
    jawOpen: Float,
    mouthWidth: Float,
    lipRound: Float,
    teethVisible: Float,
    lipPress: Float,
    accentColor: Color
) {
    val halfW = (11f + mouthWidth * 13f) * unit
    val openH = (jawOpen * 14f * (1f - lipPress * 0.9f)).coerceAtLeast(0.6f * unit)
    val cornerLift = (1f - lipRound) * 1.8f * unit

    // Inner oral cavity when mouth is open
    if (openH > 1.8f * unit) {
        val cavityPath = Path().apply {
            moveTo(cx - halfW * 0.92f, cy - cornerLift * 0.3f)
            quadraticTo(cx, cy - openH * 0.45f, cx + halfW * 0.92f, cy - cornerLift * 0.3f)
            quadraticTo(cx, cy + openH * 1.15f, cx - halfW * 0.92f, cy - cornerLift * 0.3f)
            close()
        }
        drawPath(path = cavityPath, color = Color(0xFF1F0A14))

        // Upper teeth row
        if (teethVisible > 0.2f && openH > 3.0f * unit) {
            val teethHeight = (openH * 0.36f * teethVisible).coerceAtMost(4.2f * unit)
            drawRoundRect(
                color = Color(0xFFF1F5F9).copy(alpha = (teethVisible * 0.9f).coerceIn(0f, 0.95f)),
                topLeft = Offset(cx - halfW * 0.58f, cy - openH * 0.24f),
                size = Size(halfW * 1.16f, teethHeight),
                cornerRadius = CornerRadius(2f * unit, 2f * unit)
            )
        }

        // Subtle tongue silhouette on wide open vowels (aa / oh)
        if (jawOpen > 0.4f) {
            drawOval(
                color = Color(0xFF9F3E5B).copy(alpha = 0.85f),
                topLeft = Offset(cx - halfW * 0.48f, cy + openH * 0.32f),
                size = Size(halfW * 0.96f, openH * 0.48f)
            )
        }
    }

    // Upper lip contour (Cupid's bow)
    val upperLip = Path().apply {
        moveTo(cx - halfW, cy - cornerLift * 0.5f)
        quadraticTo(cx - halfW * 0.4f, cy - openH * 0.48f - 2.6f * unit, cx, cy - openH * 0.40f - 1.5f * unit)
        quadraticTo(cx + halfW * 0.4f, cy - openH * 0.48f - 2.6f * unit, cx + halfW, cy - cornerLift * 0.5f)
    }

    // Lower lip contour
    val lowerLip = Path().apply {
        moveTo(cx - halfW, cy - cornerLift * 0.5f)
        quadraticTo(cx, cy + openH * 1.12f + 2.2f * unit, cx + halfW, cy - cornerLift * 0.5f)
    }

    val lipColor = if (lipPress > 0.6f) Color(0xFF7C3A52) else Color(0xFF9D4B66)
    drawPath(
        path = upperLip,
        color = lipColor,
        style = Stroke(width = 2.6f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = lowerLip,
        color = lipColor.copy(alpha = 0.9f),
        style = Stroke(width = 3.0f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Center seam highlight when pressed/rest
    if (openH <= 2.0f * unit) {
        drawLine(
            color = Color(0xFF331424).copy(alpha = 0.75f),
            start = Offset(cx - halfW * 0.85f, cy),
            end = Offset(cx + halfW * 0.85f, cy),
            strokeWidth = 1.4f * unit,
            cap = StrokeCap.Round
        )
    } else {
        // Subtle cyber-luminescent lip rim when actively speaking
        drawPath(
            path = lowerLip,
            color = accentColor.copy(alpha = 0.25f),
            style = Stroke(width = 1.1f * unit, cap = StrokeCap.Round)
        )
    }
}
