package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DataExportHelper
import com.example.model.PipelineEventLog
import com.example.model.PipelineTelemetry
import com.example.model.VoiceOption
import com.example.ui.theme.AmberThink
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PipelineInspectorSheet(
    telemetry: PipelineTelemetry,
    eventLogs: List<PipelineEventLog>,
    speechRate: Float,
    isMuted: Boolean,
    soulShieldEnabled: Boolean,
    availableVoices: List<VoiceOption>,
    selectedVoiceName: String,
    onSelectVoice: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSoulShield: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.pipeline_sheet_title),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.pipeline_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(
                    label = "TTFT",
                    value = telemetry.ttftMs?.let { "${it}ms" } ?: "--",
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "1st SENTENCE",
                    value = telemetry.ttfsMs?.let { "${it}ms" } ?: "--",
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "TTFA",
                    value = telemetry.ttfaMs?.let { "${it}ms" } ?: "--",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(
                    label = "MODEL",
                    value = telemetry.activeModel,
                    modifier = Modifier.weight(1.5f)
                )
                MetricChip(
                    label = "SHIELD",
                    value = "${telemetry.shieldStatus} (${telemetry.shieldVerifiedTurns})",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Coded Soul Shield + Voice Synthesis Controls
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Coded Soul Shield",
                                tint = EmeraldReady
                            )
                            Column {
                                Text(
                                    text = "Coded Soul Shield",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Grounded AI identity & safety boundary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = soulShieldEnabled,
                            onCheckedChange = { onToggleSoulShield() },
                            modifier = Modifier.testTag("sheet_shield_switch")
                        )
                    }

                    HorizontalDivider(
                        color = StudioOutline.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(R.string.cd_toggle_mute),
                                tint = CyanPulse
                            )
                            Text(
                                text = "Voice Audio ($selectedVoiceName)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Switch(
                            checked = !isMuted,
                            onCheckedChange = { onToggleMute() },
                            modifier = Modifier.testTag("sheet_mute_switch")
                        )
                    }

                    if (availableVoices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableVoices.forEach { voice ->
                                val selected = voice.displayName == selectedVoiceName
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectVoice(voice.id) },
                                    label = {
                                        Text(
                                            text = "${voice.displayName} · ${voice.qualityLabel}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StudioObsidian,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = CyanDeep,
                                        selectedLabelColor = CyanGlow
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Speech Cadence",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = String.format("%.2fx", speechRate),
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse
                        )
                    }
                    Slider(
                        value = speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.75f..1.50f,
                        colors = SliderDefaults.colors(
                            thumbColor = CyanPulse,
                            activeTrackColor = CyanPulse
                        ),
                        modifier = Modifier.testTag("speech_rate_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AVATAR TRANSPORT STREAM (JSON)",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletAura
                )
                if (eventLogs.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            DataExportHelper.copyToClipboard(
                                context = context,
                                label = "Pipeline Logs",
                                text = DataExportHelper.buildLogsText(eventLogs)
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_pipeline_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy all pipeline logs",
                            tint = CyanPulse,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Logs", style = MaterialTheme.typography.labelSmall, color = CyanPulse)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(StudioObsidian)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(eventLogs, key = { it.id }) { log ->
                    val badgeColor = when (log.eventType) {
                        "speech_chunk" -> CyanPulse
                        "soul_shield" -> EmeraldReady
                        "state" -> if ("thinking" in log.jsonPayload) AmberThink else EmeraldReady
                        else -> VioletAura
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = log.eventType.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = badgeColor,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = log.timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            IconButton(
                                onClick = {
                                    DataExportHelper.copyToClipboard(
                                        context = context,
                                        label = "${log.eventType} JSON",
                                        text = log.jsonPayload
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_log_${log.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy log payload",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        SelectionContainer {
                            Text(
                                text = log.jsonPayload,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = StudioOutline.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = CyanPulse,
                maxLines = 1
            )
        }
    }
}
