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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.CodeRunResult
import com.example.ai.CodeRuntimeMode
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
    onGenerateAndRun: () -> Unit,
    onRunSourceCode: () -> Unit,
    onShareResultToChat: (CodeRunResult) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                            text = "Code Lab · Write & Execute",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Real execution with verified un-faked outputs",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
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

            // AI Write & Run task prompt
            OutlinedTextField(
                value = codeLabState.taskPrompt,
                onValueChange = onTaskPromptChange,
                label = { Text("Ask Aura to write & execute code for…") },
                placeholder = { Text("e.g., Compute compound growth over 12 months at 7.5%") },
                maxLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VioletAura,
                    unfocusedBorderColor = StudioOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_task_input")
            )

            // Quick templates
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Prime sieve up to 100",
                    "Sort & stats on [18, 42, 7, 91, 33]",
                    "Calculate 12! factorial"
                ).forEach { samplePrompt ->
                    FilterChip(
                        selected = false,
                        onClick = { onTaskPromptChange(samplePrompt) },
                        label = { Text(samplePrompt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurfaceElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            OutlinedButton(
                onClick = onGenerateAndRun,
                enabled = !codeLabState.isRunning && codeLabState.taskPrompt.isNotBlank(),
                border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_run_code_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VioletAura)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI Write & Execute",
                    style = MaterialTheme.typography.titleSmall,
                    color = VioletAura
                )
            }

            // Direct code editor
            OutlinedTextField(
                value = codeLabState.sourceCode,
                onValueChange = onSourceCodeChange,
                label = {
                    Text(
                        if (codeLabState.runtimeMode == CodeRuntimeMode.LOCAL_JS) {
                            "JavaScript Editor (On-Device Sandbox)"
                        } else {
                            "Python Editor (Cloud Sandbox)"
                        }
                    )
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                minLines = 5,
                maxLines = 9,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPulse,
                    unfocusedBorderColor = StudioOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_source_editor")
            )

            Button(
                onClick = onRunSourceCode,
                enabled = !codeLabState.isRunning && codeLabState.sourceCode.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPulse,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_code_button")
            ) {
                if (codeLabState.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = StudioObsidian,
                        strokeWidth = 2.4.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Executing…", style = MaterialTheme.typography.titleSmall)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (codeLabState.runtimeMode == CodeRuntimeMode.LOCAL_JS) {
                            "Run JavaScript Now"
                        } else {
                            "Execute Python in Cloud Sandbox"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            if (!codeLabState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoseDeep,
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = codeLabState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            codeLabState.lastResult?.let { result ->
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (result.succeeded) EmeraldReady else RoseError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${result.language.uppercase()} · ${result.outcome}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (result.succeeded) EmeraldReady else RoseError
                                )
                            }
                            Text(
                                text = "${result.elapsedMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        if (result.explanation.isNotBlank()) {
                            Text(
                                text = result.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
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
                            Text(
                                text = combinedOut,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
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
