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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.CodeRunResult
import com.example.ai.CodeRuntimeMode
import com.example.data.DataExportHelper
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.RoseDeep
import com.example.ui.theme.RoseError
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAura

data class CodeLabUiState(
    val runtimeMode: CodeRuntimeMode = CodeRuntimeMode.LOCAL_JS,
    val taskPrompt: String = "",
    val sourceCode: String = DEFAULT_JS_SAMPLE,
    val isRunning: Boolean = false,
    val lastResult: CodeRunResult? = null,
    val appliedSummary: String? = null,
    val errorMessage: String? = null
)

const val DEFAULT_JS_SAMPLE = """// On-device JS Sandbox — edit & execute directly
function fibonacci(n) {
  const seq = [0, 1];
  for (let i = 2; i < n; i++) seq.push(seq[i - 1] + seq[i - 2]);
  return seq.slice(0, n);
}
const result = fibonacci(10);
console.log("First 10 Fibonacci:", JSON.stringify(result));
return result[result.length - 1];"""

const val DEFAULT_PY_SAMPLE = """# Cloud Python Sandbox — runs via Gemini Tool.codeExecution()
def primes_up_to(limit):
    return [n for n in range(2, limit + 1) if all(n % d != 0 for d in range(2, int(n**0.5) + 1))]

p = primes_up_to(50)
print("Primes <= 50:", p)
print("Sum:", sum(p))"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeLabSheet(
    codeLabState: CodeLabUiState,
    onSelectRuntimeMode: (CodeRuntimeMode) -> Unit,
    onTaskPromptChange: (String) -> Unit,
    onSourceCodeChange: (String) -> Unit,
    onLoadCurrentHumanDesign: () -> Unit,
    onLoadBirthChartScript: () -> Unit,
    onGenerateAndRun: () -> Unit,
    onGenerateHumanDesignCode: () -> Unit,
    onRunSourceCode: () -> Unit,
    onExecuteAndApplyHumanDesign: () -> Unit,
    onShareResultToChat: (CodeRunResult) -> Unit,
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
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = CyanPulse
                )
                Column {
                    Text(
                        text = "Code Lab & Human Design Code",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Write, execute, and hot-reload Human Design DNA & real Python/JS sandboxes",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Runtime toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodeRuntimeMode.entries.forEach { mode ->
                    val selected = codeLabState.runtimeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRuntimeMode(mode) },
                        label = {
                            Text(mode.label, style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurfaceElevated,
                            labelColor = TextSecondary,
                            selectedContainerColor = CyanDeep,
                            selectedLabelColor = CyanGlow
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("runtime_chip_${mode.name.lowercase()}")
                    )
                }
            }

            // Quick Human Design Code loaders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = onLoadCurrentHumanDesign,
                    label = { Text("Load Active Human Design DNA", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = CyanGlow
                    ),
                    modifier = Modifier.testTag("load_human_design_dna_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = onLoadBirthChartScript,
                    label = { Text("Synthesize HD Chart Script", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = VioletAura
                    ),
                    modifier = Modifier.testTag("load_hd_chart_script_chip")
                )
            }

            // AI Write & Run task prompt
            OutlinedTextField(
                value = codeLabState.taskPrompt,
                onValueChange = onTaskPromptChange,
                label = { Text("Prompt for Code or Human Design Adaptation…") },
                placeholder = { Text("e.g., Projector 5/1 Vidu strategist with neon purple rim light & 0.96x voice") },
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VioletAura,
                    unfocusedBorderColor = StudioOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_task_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onGenerateAndRun,
                    enabled = !codeLabState.isRunning && codeLabState.taskPrompt.isNotBlank(),
                    border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_run_code_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanPulse, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Write & Run",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanPulse
                    )
                }

                OutlinedButton(
                    onClick = onGenerateHumanDesignCode,
                    enabled = !codeLabState.isRunning && codeLabState.taskPrompt.isNotBlank(),
                    border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ai_author_human_design_button")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = VioletAura, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI Design DNA",
                        style = MaterialTheme.typography.labelLarge,
                        color = VioletAura
                    )
                }
            }

            // Direct code editor + Copy Code header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (codeLabState.runtimeMode == CodeRuntimeMode.LOCAL_JS) {
                        "JAVASCRIPT & HUMAN DESIGN CODE"
                    } else {
                        "PYTHON SOURCE (CLOUD SANDBOX)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (codeLabState.sourceCode.isNotBlank()) {
                    TextButton(
                        onClick = {
                            DataExportHelper.copyToClipboard(
                                context = context,
                                label = "Source Code",
                                text = codeLabState.sourceCode
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_code_source_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy source code",
                            tint = CyanPulse,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Code", style = MaterialTheme.typography.labelSmall, color = CyanPulse)
                    }
                }
            }

            OutlinedTextField(
                value = codeLabState.sourceCode,
                onValueChange = onSourceCodeChange,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                minLines = 6,
                maxLines = 10,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPulse,
                    unfocusedBorderColor = StudioOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_source_editor")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunSourceCode,
                    enabled = !codeLabState.isRunning && codeLabState.sourceCode.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPulse,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("run_code_button")
                ) {
                    if (codeLabState.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = StudioObsidian,
                            strokeWidth = 2.2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Running…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (codeLabState.runtimeMode == CodeRuntimeMode.LOCAL_JS) "Run JS" else "Run Python",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (codeLabState.runtimeMode == CodeRuntimeMode.LOCAL_JS) {
                    Button(
                        onClick = onExecuteAndApplyHumanDesign,
                        enabled = !codeLabState.isRunning && codeLabState.sourceCode.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletAura,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("apply_human_design_code_button")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Execute & Apply Live", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (!codeLabState.appliedSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.65f))
                ) {
                    SelectionContainer {
                        Text(
                            text = codeLabState.appliedSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldReady,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (!codeLabState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoseDeep,
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f))
                ) {
                    SelectionContainer {
                        Text(
                            text = codeLabState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            codeLabState.lastResult?.let { result ->
                val combinedOut = buildString {
                    if (result.stdout.isNotBlank()) {
                        append(result.stdout)
                    }
                    if (result.returnValue.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append("=> ")
                        append(result.returnValue)
                    }
                }.ifBlank { "(No output)" }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StudioObsidian,
                    border = BorderStroke(
                        1.dp,
                        if (result.succeeded) EmeraldReady.copy(alpha = 0.65f) else RoseError.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (result.succeeded) EmeraldReady else RoseError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${result.language.uppercase()} · ${result.outcome} (${result.elapsedMs}ms)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (result.succeeded) EmeraldReady else RoseError
                                )
                            }
                            IconButton(
                                onClick = {
                                    DataExportHelper.copyToClipboard(
                                        context = context,
                                        label = "Execution Output",
                                        text = combinedOut
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_code_output_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy execution output",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        if (result.explanation.isNotBlank()) {
                            SelectionContainer {
                                Text(
                                    text = result.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioSurfaceElevated)
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            SelectionContainer {
                                Text(
                                    text = combinedOut,
                                    style = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onShareResultToChat(result) },
                            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("share_code_result_button")
                        ) {
                            Text(
                                text = "Discuss Verified Output with Aura",
                                color = CyanPulse,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
