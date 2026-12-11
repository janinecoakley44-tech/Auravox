package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.ai.ViduStudioLook
import com.example.model.AvatarAppearance
import com.example.model.AvatarPersona
import com.example.model.AvatarPersonas
import com.example.model.RenderMode
import com.example.model.ViduCameraMotion
import com.example.ui.PhotoGenState
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseError
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAura

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoAvatarSheet(
    appearance: AvatarAppearance,
    selectedPersona: AvatarPersona,
    renderMode: RenderMode,
    cameraMotion: ViduCameraMotion,
    sourcePhotoBitmap: Bitmap?,
    studioPortraitBitmap: Bitmap?,
    photoGenState: PhotoGenState,
    onSelectPersona: (AvatarPersona) -> Unit,
    onSelectRenderMode: (RenderMode) -> Unit,
    onSelectCameraMotion: (ViduCameraMotion) -> Unit,
    onPhotoUriPicked: (android.net.Uri) -> Unit,
    onGenerateStudioPortrait: (ViduStudioLook) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedLook by remember { mutableStateOf(ViduStudioLook.CINEMA_OBSIDIAN) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoUriPicked(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = CyanPulse)
                Column {
                    Text(
                        text = "Vidu Digital Human Casting",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Photorealistic 60fps living portraits, camera motion & reference-to-human casting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Stage Render Mode selector
            Text(
                text = "STAGE RENDER MODE",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RenderMode.entries.forEach { mode ->
                    val selected = renderMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRenderMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurfaceElevated,
                            labelColor = TextSecondary,
                            selectedContainerColor = CyanDeep,
                            selectedLabelColor = CyanGlow
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("casting_render_${mode.name.lowercase()}")
                    )
                }
            }

            // Camera Motion Selector
            Text(
                text = "VIDU CAMERA RIG MOTION",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ViduCameraMotion.entries.forEach { motion ->
                    FilterChip(
                        selected = cameraMotion == motion,
                        onClick = { onSelectCameraMotion(motion) },
                        label = { Text(motion.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurfaceElevated,
                            labelColor = TextSecondary,
                            selectedContainerColor = CyanDeep,
                            selectedLabelColor = CyanGlow
                        )
                    )
                }
            }

            // Instant Photorealistic Vidu Cast presets
            Text(
                text = "PHOTOREALISTIC VIDU CAST",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AvatarPersonas.defaultList.forEach { persona ->
                    val isSelected = selectedPersona.id == persona.id && sourcePhotoBitmap == null
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) CyanPulse else StudioOutline
                        ),
                        modifier = Modifier
                            .width(108.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPersona(persona) }
                            .testTag("vidu_cast_${persona.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                painter = painterResource(id = persona.portraitResId),
                                contentDescription = persona.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Text(
                                text = persona.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) CyanGlow else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = persona.defaultHumanDesign.energyType,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Reference Photo summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val activePreview = studioPortraitBitmap ?: sourcePhotoBitmap
                    if (activePreview != null) {
                        Image(
                            bitmap = activePreview.asImageBitmap(),
                            contentDescription = "Selected photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Image(
                            painter = painterResource(id = selectedPersona.portraitResId),
                            contentDescription = selectedPersona.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appearance.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = appearance.vibeSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ColorSwatch(Color(appearance.skinToneHex))
                            ColorSwatch(Color(appearance.hairColorHex))
                            ColorSwatch(Color(appearance.eyeColorHex))
                            ColorSwatch(Color(appearance.rimLightHex))
                        }
                    }
                }
            }

            when (photoGenState) {
                is PhotoGenState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = CyanPulse,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = photoGenState.statusLabel,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                is PhotoGenState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RoseDeep,
                        border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = photoGenState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                PhotoGenState.Idle -> Unit
            }

            // Pick Photo button (zero-permission PickVisualMedia)
            Button(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = photoGenState !is PhotoGenState.Loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPulse,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_photo_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (sourcePhotoBitmap == null) "Cast From Reference Photo" else "Pick Another Reference Photo",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            // Vidu Studio Lighting Look + Nano Banana Portrait Synthesis
            if (sourcePhotoBitmap != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ViduStudioLook.entries.forEach { look ->
                        FilterChip(
                            selected = selectedLook == look,
                            onClick = { selectedLook = look },
                            label = { Text(look.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = StudioSurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = CyanDeep,
                                selectedLabelColor = CyanGlow
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onGenerateStudioPortrait(selectedLook) },
                    enabled = photoGenState !is PhotoGenState.Loading,
                    border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_studio_portrait_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = VioletAura
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Synthesize ${selectedLook.label} Portrait (Blaze)",
                        style = MaterialTheme.typography.titleSmall,
                        color = VioletAura
                    )
                }
            }

            if (appearance.isFromPhoto || studioPortraitBitmap != null || sourcePhotoBitmap != null) {
                OutlinedButton(
                    onClick = onResetToDefault,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_avatar_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reset to Cast Preset", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
    )
}
