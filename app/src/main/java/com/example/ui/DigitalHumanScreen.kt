package com.example.ui

import android.Manifest
import android.app.Application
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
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
import androidx.compose.material3.TextButton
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
import com.example.data.CompanionMode
import com.example.data.DataExportHelper
import com.example.data.computeEvolutionProgression
import com.example.model.AvatarPersona
import com.example.model.AvatarPersonas
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.PipelineTelemetry
import com.example.ui.components.CodeLabSheet
import com.example.ui.components.DataExportSheet
import com.example.ui.components.DigitalHumanStage
import com.example.ui.components.IdentityMemorySkillsSheet
import com.example.ui.components.PhotoAvatarSheet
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
    "Introduce yourself, your truthfulness rule, and mirror my style.",
    "Write and run Python code to sum the first 30 prime numbers.",
    "Remember that I value direct engineering feedback and continuous growth."
)

private enum class PendingMicAction {
    DICTATE,
    RECORD_VOICE_NOTE
}

@Composable
fun DigitalHumanScreen(
    currentUserId: String,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: DigitalHumanViewModel = viewModel(
        key = currentUserId,
        factory = DigitalHumanViewModel.provideFactory(application, currentUserId)
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val codeLabState by viewModel.codeLabState.collectAsStateWithLifecycle()
    val liveViseme by viewModel.liveViseme.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val selectedVoiceName by viewModel.selectedVoiceName.collectAsStateWithLifecycle()
    val recorderRms by viewModel.recorderRms.collectAsStateWithLifecycle()
    val recorderElapsedSec by viewModel.recorderElapsedSec.collectAsStateWithLifecycle()
    val dictationRms by viewModel.dictationRms.collectAsStateWithLifecycle()

    val micLevel = if (uiState.isRecordingVoiceNote) recorderRms else dictationRms

    var showPipelineSheet by remember { mutableStateOf(false) }
    var showPhotoSheet by remember { mutableStateOf(false) }
    var showStudioSheet by remember { mutableStateOf(false) }
    var showCodeLabSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var pendingMicAction by remember { mutableStateOf<PendingMicAction?>(null) }

    val voiceManager = remember(context) {
        VoiceInputManager(
            context = context,
            onListeningChanged = { viewModel.onVoiceListeningChanged(it) },
            onRmsLevel = { viewModel.onVoiceRmsLevel(it) },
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
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            when (action) {
                PendingMicAction.RECORD_VOICE_NOTE -> {
                    voiceManager.stopListening()
                    viewModel.startVoiceNoteRecording()
                }
                PendingMicAction.DICTATE, null -> {
                    viewModel.stopCurrentTurn()
                    voiceManager.startListening()
                }
            }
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
                pendingMicAction = PendingMicAction.DICTATE
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val handleRecordVoiceNote = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            voiceManager.stopListening()
            viewModel.startVoiceNoteRecording()
        } else {
            pendingMicAction = PendingMicAction.RECORD_VOICE_NOTE
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val personaModeLabel = if (CompanionMode.safeValueOf(uiState.identity.companionMode) == CompanionMode.DIGITAL_TWIN) {
        "Self-Mirror · ${uiState.selectedPersona.name}"
    } else {
        uiState.selectedPersona.name
    }

    val progression = remember(uiState.identity.evolutionCount, uiState.memories.size, uiState.skills) {
        computeEvolutionProgression(
            evolutionCount = uiState.identity.evolutionCount,
            memoryCount = uiState.memories.size,
            activeSkillCount = uiState.skills.count { it.active }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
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
                    avatarName = uiState.appearance.displayName,
                    stageIndex = progression.stageIndex,
                    evolutionCount = uiState.identity.evolutionCount,
                    checkpointCount = uiState.checkpoints.size,
                    telemetry = uiState.telemetry,
                    isMuted = uiState.isMuted,
                    hasMessages = uiState.messages.isNotEmpty(),
                    onOpenCodeLab = { showCodeLabSheet = true },
                    onOpenStudio = { showStudioSheet = true },
                    onOpenExport = { showExportSheet = true },
                    onToggleMute = { viewModel.toggleMute() },
                    onOpenPipeline = { showPipelineSheet = true },
                    onClearSession = { viewModel.clearConversation() }
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (isWideLayout) {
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
                                selectedPersona = uiState.selectedPersona,
                                liveViseme = liveViseme,
                                appearance = uiState.appearance,
                                personaLabel = personaModeLabel,
                                renderMode = uiState.renderMode,
                                cameraMotion = uiState.cameraMotion,
                                soulShieldEnabled = uiState.soulShieldEnabled,
                                sourcePhotoBitmap = uiState.sourcePhotoBitmap,
                                studioPortraitBitmap = uiState.studioPortraitBitmap,
                                micLevel = micLevel,
                                onOpenPhotoGenerator = { showPhotoSheet = true },
                                onToggleSoulShield = { viewModel.toggleSoulShield() },
                                onCycleCameraMotion = { viewModel.cycleCameraMotion() },
                                onToggleRenderMode = { viewModel.toggleRenderMode() },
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
                            GrowthBanner(
                                growthNote = uiState.latestGrowthNote,
                                onDismiss = { viewModel.dismissGrowthNote() }
                            )
                            TranscriptSection(
                                messages = uiState.messages,
                                assistantLabel = uiState.appearance.displayName.uppercase(),
                                onSelectStarter = { viewModel.submitUserTurn(it) },
                                onOpenExport = { showExportSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                            PromptInputBar(
                                draftInput = uiState.draftInput,
                                avatarState = uiState.avatarState,
                                isListening = uiState.isListening,
                                isRecordingVoiceNote = uiState.isRecordingVoiceNote,
                                recorderRms = recorderRms,
                                recorderElapsedSec = recorderElapsedSec,
                                onDraftChange = { viewModel.updateDraftInput(it) },
                                onSend = { viewModel.submitUserTurn() },
                                onStop = { viewModel.stopCurrentTurn() },
                                onMicTap = handleMicTap,
                                onStartVoiceNote = handleRecordVoiceNote,
                                onCancelVoiceNote = { viewModel.cancelVoiceNoteRecording() },
                                onSendVoiceNote = { viewModel.stopAndSendVoiceNoteRecording() }
                            )
                        }
                    }
                } else {
                    DigitalHumanStage(
                        avatarState = uiState.avatarState,
                        selectedPersona = uiState.selectedPersona,
                        liveViseme = liveViseme,
                        appearance = uiState.appearance,
                        personaLabel = personaModeLabel,
                        renderMode = uiState.renderMode,
                        cameraMotion = uiState.cameraMotion,
                        soulShieldEnabled = uiState.soulShieldEnabled,
                        sourcePhotoBitmap = uiState.sourcePhotoBitmap,
                        studioPortraitBitmap = uiState.studioPortraitBitmap,
                        micLevel = micLevel,
                        onOpenPhotoGenerator = { showPhotoSheet = true },
                        onToggleSoulShield = { viewModel.toggleSoulShield() },
                        onCycleCameraMotion = { viewModel.cycleCameraMotion() },
                        onToggleRenderMode = { viewModel.toggleRenderMode() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 210.dp, max = 278.dp)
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
                    GrowthBanner(
                        growthNote = uiState.latestGrowthNote,
                        onDismiss = { viewModel.dismissGrowthNote() }
                    )

                    TranscriptSection(
                        messages = uiState.messages,
                        assistantLabel = uiState.appearance.displayName.uppercase(),
                        onSelectStarter = { viewModel.submitUserTurn(it) },
                        onOpenExport = { showExportSheet = true },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PromptInputBar(
                        draftInput = uiState.draftInput,
                        avatarState = uiState.avatarState,
                        isListening = uiState.isListening,
                        isRecordingVoiceNote = uiState.isRecordingVoiceNote,
                        recorderRms = recorderRms,
                        recorderElapsedSec = recorderElapsedSec,
                        onDraftChange = { viewModel.updateDraftInput(it) },
                        onSend = { viewModel.submitUserTurn() },
                        onStop = { viewModel.stopCurrentTurn() },
                        onMicTap = handleMicTap,
                        onStartVoiceNote = handleRecordVoiceNote,
                        onCancelVoiceNote = { viewModel.cancelVoiceNoteRecording() },
                        onSendVoiceNote = { viewModel.stopAndSendVoiceNoteRecording() }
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
            soulShieldEnabled = uiState.soulShieldEnabled,
            availableVoices = availableVoices,
            selectedVoiceName = selectedVoiceName,
            onSelectVoice = { viewModel.selectVoice(it) },
            onSpeechRateChange = { viewModel.updateSpeechRate(it) },
            onToggleMute = { viewModel.toggleMute() },
            onToggleSoulShield = { viewModel.toggleSoulShield() },
            onDismiss = { showPipelineSheet = false }
        )
    }

    if (showPhotoSheet) {
        PhotoAvatarSheet(
            appearance = uiState.appearance,
            selectedPersona = uiState.selectedPersona,
            renderMode = uiState.renderMode,
            cameraMotion = uiState.cameraMotion,
            sourcePhotoBitmap = uiState.sourcePhotoBitmap,
            studioPortraitBitmap = uiState.studioPortraitBitmap,
            photoGenState = uiState.photoGenState,
            onSelectPersona = { viewModel.selectPersona(it) },
            onSelectRenderMode = { viewModel.setRenderMode(it) },
            onSelectCameraMotion = { viewModel.setCameraMotion(it) },
            onPhotoUriPicked = { viewModel.onPhotoPicked(it) },
            onGenerateStudioPortrait = { look -> viewModel.generateAiStudioPortraitFromCurrentPhoto(look) },
            onResetToDefault = { viewModel.resetAvatarToDefault() },
            onDismiss = {
                viewModel.dismissPhotoError()
                showPhotoSheet = false
            }
        )
    }

    if (showStudioSheet) {
        IdentityMemorySkillsSheet(
            identity = uiState.identity,
            humanDesign = uiState.humanDesign,
            memories = uiState.memories,
            skills = uiState.skills,
            checkpoints = uiState.checkpoints,
            userEmail = userEmail,
            onSaveIdentity = { viewModel.saveIdentity(it) },
            onOpenHumanDesignCode = {
                showStudioSheet = false
                viewModel.loadCurrentHumanDesignIntoCodeLab()
                showCodeLabSheet = true
            },
            onOpenExportData = {
                showStudioSheet = false
                showExportSheet = true
            },
            onAddMemory = { fact, cat -> viewModel.trainMemory(fact, cat) },
            onDeleteMemory = { viewModel.deleteMemory(it) },
            onAddSkill = { title, inst, cat -> viewModel.addSkill(title, inst, cat) },
            onToggleSkill = { id, active -> viewModel.toggleSkill(id, active) },
            onDeleteSkill = { viewModel.deleteSkill(it) },
            onCreateCheckpoint = { label -> viewModel.createManualCheckpoint(label) },
            onRestoreCheckpoint = { cp -> viewModel.restoreCheckpoint(cp) },
            onDeleteCheckpoint = { id -> viewModel.deleteCheckpoint(id) },
            onSignOut = {
                showStudioSheet = false
                onSignOut()
            },
            onDismiss = { showStudioSheet = false }
        )
    }

    if (showCodeLabSheet) {
        CodeLabSheet(
            codeLabState = codeLabState,
            onSelectRuntimeMode = { viewModel.setCodeRuntimeMode(it) },
            onTaskPromptChange = { viewModel.updateCodeLabPrompt(it) },
            onSourceCodeChange = { viewModel.updateCodeLabSource(it) },
            onLoadCurrentHumanDesign = { viewModel.loadCurrentHumanDesignIntoCodeLab() },
            onLoadBirthChartScript = { viewModel.loadBirthHumanDesignScriptIntoCodeLab() },
            onGenerateAndRun = { viewModel.generateAndRunCodeLabTask() },
            onGenerateHumanDesignCode = { viewModel.generateHumanDesignCodeFromPrompt() },
            onRunSourceCode = { viewModel.runCodeLabSource() },
            onExecuteAndApplyHumanDesign = { viewModel.executeAndApplyHumanDesignCode() },
            onShareResultToChat = { result ->
                showCodeLabSheet = false
                viewModel.shareCodeResultToChat(result)
            },
            onDismiss = { showCodeLabSheet = false }
        )
    }

    if (showExportSheet) {
        DataExportSheet(
            uiState = uiState,
            codeLabState = codeLabState,
            userEmail = userEmail,
            onDismiss = { showExportSheet = false }
        )
    }
}

@Composable
private fun StudioTopBar(
    avatarName: String,
    stageIndex: Int,
    evolutionCount: Long,
    checkpointCount: Int,
    telemetry: PipelineTelemetry,
    isMuted: Boolean,
    hasMessages: Boolean,
    onOpenCodeLab: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenExport: () -> Unit,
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
                text = avatarName.ifBlank { stringResource(R.string.app_name) },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = telemetry.ttfaMs?.let { "TTFA ${it}ms · Stg $stageIndex · Evo #$evolutionCount" }
                    ?: "Stage $stageIndex · Evo #$evolutionCount · $checkpointCount ckpts",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                onClick = onOpenCodeLab,
                shape = RoundedCornerShape(999.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.5f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("code_lab_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = "Open Code Lab to write and execute code",
                        tint = EmeraldReady,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Code",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                onClick = onOpenStudio,
                shape = RoundedCornerShape(999.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.55f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("studio_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = "Open Companion Identity, Memory, Skills and Checkpoints Studio",
                        tint = VioletAura,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onOpenExport,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("export_data_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Retrieve, copy, or export all app data",
                    tint = CyanGlow,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onOpenPipeline,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pipeline_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Hub,
                    contentDescription = stringResource(R.string.cd_pipeline_inspector),
                    tint = CyanPulse,
                    modifier = Modifier.size(20.dp)
                )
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
private fun GrowthBanner(
    growthNote: String?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(visible = !growthNote.isNullOrBlank()) {
        if (!growthNote.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = VioletAura,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Steady Evolution: $growthNote",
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
                            contentDescription = "Dismiss growth update",
                            tint = TextSecondary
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
    assistantLabel: String,
    onSelectStarter: (String) -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
        Column(modifier = modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        val transcript = DataExportHelper.buildTranscriptText(messages, assistantLabel)
                        DataExportHelper.copyToClipboard(context, "Chat Transcript", transcript)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("copy_chat_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = CyanPulse,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "Copy Chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPulse
                    )
                }
                TextButton(
                    onClick = onOpenExport,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("retrieve_all_data_chip")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = VioletAura,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = "Export All",
                        style = MaterialTheme.typography.labelSmall,
                        color = VioletAura
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(message = msg, assistantLabel = assistantLabel)
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    assistantLabel: String
) {
    val context = LocalContext.current
    var copiedRecently by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            kotlinx.coroutines.delay(1500)
            copiedRecently = false
        }
    }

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
            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (message.isUser) "YOU" else assistantLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isUser) CyanGlow else VioletAura
                    )
                    if (message.text.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val label = if (message.isUser) "Prompt" else "$assistantLabel Reply"
                                if (DataExportHelper.copyToClipboard(context, label, message.text)) {
                                    copiedRecently = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = if (copiedRecently) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy message text",
                                tint = if (copiedRecently) EmeraldReady else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                SelectionContainer {
                    Text(
                        text = message.text.ifBlank { "Thinking…" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PromptInputBar(
    draftInput: String,
    avatarState: AvatarState,
    isListening: Boolean,
    isRecordingVoiceNote: Boolean,
    recorderRms: Float,
    recorderElapsedSec: Int,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMicTap: () -> Unit,
    onStartVoiceNote: () -> Unit,
    onCancelVoiceNote: () -> Unit,
    onSendVoiceNote: () -> Unit
) {
    val isBusy = avatarState == AvatarState.THINKING || avatarState == AvatarState.SPEAKING

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isRecordingVoiceNote -> RoseError.copy(alpha = 0.8f)
                isListening -> EmeraldReady.copy(alpha = 0.7f)
                else -> StudioOutline
            }
        )
    ) {
        if (isRecordingVoiceNote) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onCancelVoiceNote,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_voice_note_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Cancel voice note",
                        tint = RoseError
                    )
                }

                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(RoseError)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recording Voice Message · ${recorderElapsedSec}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(StudioSurfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(recorderRms.coerceIn(0.08f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(RoseError)
                        )
                    }
                }

                Surface(
                    onClick = onSendVoiceNote,
                    shape = CircleShape,
                    color = CyanPulse,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("send_voice_note_button")
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send recorded voice note",
                            tint = StudioObsidian
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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

                IconButton(
                    onClick = onStartVoiceNote,
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("record_voice_note_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FiberManualRecord,
                        contentDescription = "Record audio voice note",
                        tint = if (isBusy) TextSecondary.copy(alpha = 0.4f) else RoseError.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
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
}
