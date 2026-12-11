package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AvatarAppearance
import com.example.ui.PhotoGenState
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
    sourcePhotoBitmap: Bitmap?,
    studioPortraitBitmap: Bitmap?,
    useStudioPortrait: Boolean,
    photoGenState: PhotoGenState,
    onPhotoUriPicked: (android.net.Uri) -> Unit,
    onGenerateStudioPortrait: () -> Unit,
    onToggleStudioPortrait: (Boolean) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Generate Avatar From Photo",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Pick any portrait or selfie. Gemini extracts skin tone, hair, eyes, glasses, and facial proportions into an animated digital human rig.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            // Current extracted avatar summary & photo preview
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
                    if (sourcePhotoBitmap != null) {
                        Image(
                            bitmap = sourcePhotoBitmap.asImageBitmap(),
                            contentDescription = "Selected photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioObsidian),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = CyanPulse
                            )
                        }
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
                            ColorSwatch(Color(appearance.lipToneHex))
                        }
                    }
                }
            }

            // Loading / Error status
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
                    text = if (sourcePhotoBitmap == null) "Choose Photo" else "Pick Another Photo",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            // Optional AI Studio Portrait generation via gemini-nano-banana-2.1
            if (sourcePhotoBitmap != null) {
                OutlinedButton(
                    onClick = onGenerateStudioPortrait,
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
                        text = "Render Studio AI Portrait (Blaze)",
                        style = MaterialTheme.typography.titleSmall,
                        color = VioletAura
                    )
                }
            }

            if (studioPortraitBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useStudioPortrait,
                        onClick = { onToggleStudioPortrait(false) },
                        label = { Text("Animated Lip-Sync Rig") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = useStudioPortrait,
                        onClick = { onToggleStudioPortrait(true) },
                        label = { Text("Studio AI Portrait") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (appearance.isFromPhoto || studioPortraitBitmap != null) {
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
                    Text("Reset to Default Aura", color = TextSecondary)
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
