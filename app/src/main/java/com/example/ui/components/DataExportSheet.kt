package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.HumanDesignCodeEngine
import com.example.data.DataExportHelper
import com.example.ui.DigitalHumanUiState
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAura
import kotlinx.coroutines.delay

private enum class ExportFormatTab(val label: String) {
    REPORT("Readable Report"),
    JSON("Full JSON"),
    TRANSCRIPT("Chat Transcript"),
    HUMAN_DESIGN("Human Design JS")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataExportSheet(
    uiState: DigitalHumanUiState,
    codeLabState: CodeLabUiState,
    userEmail: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf(ExportFormatTab.REPORT) }
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800)
            copiedFeedback = false
        }
    }

    val previewText = remember(selectedTab, uiState, codeLabState, userEmail) {
        when (selectedTab) {
            ExportFormatTab.REPORT -> DataExportHelper.buildFullAppDataReport(uiState, codeLabState, userEmail)
            ExportFormatTab.JSON -> DataExportHelper.buildFullAppDataJson(uiState, codeLabState, userEmail)
            ExportFormatTab.TRANSCRIPT -> DataExportHelper.buildTranscriptText(
                messages = uiState.messages,
                assistantLabel = uiState.appearance.displayName.uppercase()
            )
            ExportFormatTab.HUMAN_DESIGN -> HumanDesignCodeEngine().serializeToExecutableCode(
                identity = uiState.identity,
                humanDesign = uiState.humanDesign,
                appearance = uiState.appearance,
                renderMode = uiState.renderMode,
                cameraMotion = uiState.cameraMotion,
                speechRate = uiState.speechRate
            )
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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DataObject,
                    contentDescription = null,
                    tint = CyanPulse
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Retrieve & Export App Data",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${uiState.memories.size} memories · ${uiState.skills.size} skills · ${uiState.checkpoints.size} ckpts · ${uiState.messages.size} msgs",
                        style = MaterialTheme.typography.labelSmall,
                        color = VioletAura
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExportFormatTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurfaceElevated,
                            labelColor = TextSecondary,
                            selectedContainerColor = CyanDeep,
                            selectedLabelColor = CyanGlow
                        ),
                        modifier = Modifier.testTag("export_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioObsidian,
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 310.dp)
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            text = previewText,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("export_preview_text")
                        )
                    }
                }
            }

            Text(
                text = "Tip: Long-press anywhere in the preview above to select partial text, or copy/share everything below.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (DataExportHelper.copyToClipboard(context, selectedTab.label, previewText)) {
                            copiedFeedback = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (copiedFeedback) EmeraldReady else CyanPulse,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_all_data_button")
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copiedFeedback) "Copied!" else "Copy ${selectedTab.label}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = {
                        DataExportHelper.shareTextExport(
                            context = context,
                            subject = "AuraVox · ${selectedTab.label}",
                            text = previewText
                        )
                    },
                    border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_all_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share or save exported data",
                        tint = VioletAura,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", color = VioletAura, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
