package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.audio.VoiceInputManager
import com.example.model.AvatarPersona
import com.example.model.AvatarPersonas
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.LiveVisemeState
import com.example.model.PipelineTelemetry
import com.example.ui.components.DigitalHumanStage
import com.example.ui.components.PipelineInspectorSheet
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

private val STARTER_PROMPTS = listOf(
    "Introduce yourself and how your lip-sync works.",
    "Explain low-latency sentence streaming in 3 crisp sentences.",
    "Give me a 30-second morning focus briefing."
)

@Composable
fun DigitalHumanScreen(
    viewModel: DigitalHumanViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveViseme by viewModel.liveViseme.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showPipelineSheet by remember { mutableStateOf(false) }

    val voiceManager = remember(context) {
        VoiceInputManager(
            context = context,
            onListeningChanged = { viewModel.onVoiceListeningChanged(it) },
            onPartialResult = { viewModel.onVoicePartial(it) },
            onFinalResult = { viewModel.onVoiceFinal(it) },
            onError = { viewModel.onVoiceError(it) }
        )
    }

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.destroy() }
    }

    val micPermissionDeniedMsg = stringResource(R.string.error_mic_permission)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening()
        } else {
            viewModel.onVoiceError(micPermissionDeniedMsg)
        }
    }

    val handleMicTap = {
        if (uiState.isListening) {
            voiceManager.stopListening()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                viewModel.stopCurrentTurn()
                voiceManager.startListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Atmospheric generated studio backdrop with subtle vignette
        Image(
            painter = painterResource(id = R.drawable.img_studio_backdrop_1796998523556),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            StudioObsidian.copy(alpha = 0.55f),
                            StudioObsidian.copy(alpha = 0.86f),
                            StudioObsidian.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            val isWideLayout = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                StudioTopBar(
                    telemetry = uiState.telemetry,
                    isMuted = uiState.isMuted,
                    hasMessages = uiState.messages.isNotEmpty(),
                    onToggleMute = { viewModel.toggleMute() },
                    onOpenPipeline = { showPipelineSheet = true },
                    onClearSession = { viewModel.clearConversation() }
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (isWideLayout) {
                    // Canonical Supporting-Pane layout for tablets / foldables / landscape
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DigitalHumanStage(
                                avatarState = uiState.avatarState,
                                liveViseme = liveViseme,
                                personaName = uiState.selectedPersona.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            PersonaSelectorRow(
                                selectedPersona = uiState.selectedPersona,
                                onSelectPersona = { viewModel.selectPersona(it) }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ErrorBanner(
                                errorMessage = uiState.errorMessage,
                                onDismiss = { viewModel.dismissError() }
                            )
                            TranscriptSection(
                                messages = uiState.messages,
                                onSelectStarter = { viewModel.submitUserTurn(it) },
                                modifier = Modifier.weight(1f)
                            )
                            PromptInputBar(
                                draftInput = uiState.draftInput,
                                avatarState = uiState.avatarState,
                                isListening = uiState.isListening,
                                onDraftChange = { viewModel.updateDraftInput(it) },
                                onSend = { viewModel.submitUserTurn() },
                                onStop = { viewModel.stopCurrentTurn() },
                                onMicTap = handleMicTap
                            )
                        }
                    }
                } else {
                    // Handheld vertical portrait layout
                    DigitalHumanStage(
                        avatarState = uiState.avatarState,
                        liveViseme = liveViseme,
                        personaName = uiState.selectedPersona.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 264.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    PersonaSelectorRow(
                        selectedPersona = uiState.selectedPersona,
                        onSelectPersona = { viewModel.selectPersona(it) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ErrorBanner(
                        errorMessage = uiState.errorMessage,
                        onDismiss = { viewModel.dismissError() }
                    )

                    TranscriptSection(
                        messages = uiState.messages,
                        onSelectStarter = { viewModel.submitUserTurn(it) },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PromptInputBar(
                        draftInput = uiState.draftInput,
                        avatarState = uiState.avatarState,
                        isListening = uiState.isListening,
                        onDraftChange = { viewModel.updateDraftInput(it) },
                        onSend = { viewModel.submitUserTurn() },
                        onStop = { viewModel.stopCurrentTurn() },
                        onMicTap = handleMicTap
                    )
                }
            }
        }
    }

    if (showPipelineSheet) {
        PipelineInspectorSheet(
            telemetry = uiState.telemetry,
            eventLogs = uiState.eventLogs,
            speechRate = uiState.speechRate,
            isMuted = uiState.isMuted,
            onSpeechRateChange = { viewModel.updateSpeechRate(it) },
            onToggleMute = { viewModel.toggleMute() },
            onDismiss = { showPipelineSheet = false }
        )
    }
}

@Composable
private fun StudioTopBar(
    telemetry: PipelineTelemetry,
    isMuted: Boolean,
    hasMessages: Boolean,
    onToggleMute: () -> Unit,
    onOpenPipeline: () -> Unit,
    onClearSession: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = telemetry.ttfaMs?.let { "TTFA ${it}ms · ${telemetry.activeModel}" }
                    ?: "Real-Time Digital Human Studio",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                onClick = onOpenPipeline,
                shape = RoundedCornerShape(999.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pipeline_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Hub,
                        contentDescription = stringResource(R.string.cd_pipeline_inspector),
                        tint = CyanPulse,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Pipeline",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanGlow
                    )
                }
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mute_button")
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(R.string.cd_toggle_mute),
                    tint = if (isMuted) RoseError else MaterialTheme.colorScheme.onSurface
                )
            }

            if (hasMessages) {
                IconButton(
                    onClick = onClearSession,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.cd_clear_session),
                        tint = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonaSelectorRow(
    selectedPersona: AvatarPersona,
    onSelectPersona: (AvatarPersona) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvatarPersonas.defaultList.forEach { persona ->
            val selected = persona.id == selectedPersona.id
            FilterChip(
                selected = selected,
                onClick = { onSelectPersona(persona) },
                label = {
                    Text(
                        text = persona.name,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = StudioSurfaceElevated,
                    labelColor = TextSecondary,
                    selectedContainerColor = CyanDeep,
                    selectedLabelColor = CyanGlow
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = StudioOutline,
                    selectedBorderColor = CyanPulse.copy(alpha = 0.7f)
                ),
                modifier = Modifier.testTag("persona_chip_${persona.id}")
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    errorMessage: String?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = RoseDeep,
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss error",
                            tint = RoseError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptSection(
    messages: List<ChatMessage>,
    onSelectStarter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (messages.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = CyanPulse,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_conversation_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.empty_conversation_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .padding(horizontal = 12.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                STARTER_PROMPTS.forEachIndexed { idx, prompt ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStarter(prompt) }
                            .minimumInteractiveComponentSize()
                            .testTag("starter_chip_$idx")
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                MessageBubble(message = msg)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) CyanDeep.copy(alpha = 0.85f) else StudioSurfaceElevated,
            border = BorderStroke(
                width = 1.dp,
                color = if (message.isUser) CyanPulse.copy(alpha = 0.45f) else StudioOutline
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = if (message.isUser) "YOU" else "AURA",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isUser) CyanGlow else VioletAura
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = message.text.ifBlank { "Thinking…" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PromptInputBar(
    draftInput: String,
    avatarState: AvatarState,
    isListening: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMicTap: () -> Unit
) {
    val isBusy = avatarState == AvatarState.THINKING || avatarState == AvatarState.SPEAKING

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isListening) EmeraldReady.copy(alpha = 0.7f) else StudioOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onMicTap,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        if (isListening) EmeraldReady.copy(alpha = 0.2f) else Color.Transparent
                    )
                    .testTag("mic_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = if (isListening) {
                        stringResource(R.string.cd_mic_stop)
                    } else {
                        stringResource(R.string.cd_mic_input)
                    },
                    tint = if (isListening) EmeraldReady else TextSecondary
                )
            }

            OutlinedTextField(
                value = draftInput,
                onValueChange = onDraftChange,
                placeholder = {
                    Text(
                        text = if (isListening) {
                            stringResource(R.string.listening_prompt)
                        } else {
                            stringResource(R.string.hint_prompt)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = { if (draftInput.isNotBlank()) onSend() }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = CyanPulse
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("prompt_input")
            )

            if (isBusy) {
                Surface(
                    onClick = onStop,
                    shape = CircleShape,
                    color = RoseDeep,
                    border = BorderStroke(1.dp, RoseError),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("stop_button")
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = stringResource(R.string.cd_stop_turn),
                            tint = RoseError
                        )
                    }
                }
            } else {
                val canSend = draftInput.isNotBlank()
                Surface(
                    onClick = { if (canSend) onSend() },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) CyanPulse else StudioSurfaceElevated,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("send_button")
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (canSend) StudioObsidian else TextSecondary
                        )
                    }
                }
            }
        }
    }
}
