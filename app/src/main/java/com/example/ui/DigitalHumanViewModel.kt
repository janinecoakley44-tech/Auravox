package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AvatarPhotoGenerator
import com.example.ai.CodeExecutionEngine
import com.example.ai.CodeRunResult
import com.example.ai.CodeRuntimeMode
import com.example.ai.GeminiSentenceStreamer
import com.example.ai.HumanDesignCodeEngine
import com.example.ai.MemoryEvolutionEngine
import com.example.ai.SoulShieldPolicy
import com.example.ai.StreamEvent
import com.example.ai.ViduStudioLook
import com.example.audio.SpeechSynthesisEngine
import com.example.audio.VisemeGenerator
import com.example.audio.VoiceNoteRecorder
import com.example.data.AuraProfileRepository
import com.example.data.CustomSkill
import com.example.data.EvolutionCheckpoint
import com.example.data.IdentityProfile
import com.example.data.MemoryCategory
import com.example.data.MemorySource
import com.example.data.RetainedMemory
import com.example.data.SkillCategory
import com.example.data.computeEvolutionProgression
import com.example.model.AvatarAppearance
import com.example.model.AvatarPersona
import com.example.model.AvatarPersonas
import com.example.model.AvatarState
import com.example.model.ChatMessage
import com.example.model.HumanDesignProfile
import com.example.model.LiveVisemeState
import com.example.model.PipelineEventLog
import com.example.model.PipelineTelemetry
import com.example.model.RenderMode
import com.example.model.SpeechChunkPayload
import com.example.model.ViduCameraMotion
import com.example.model.VoiceOption
import com.example.ui.components.CodeLabUiState
import com.example.ui.components.DEFAULT_JS_SAMPLE
import com.example.ui.components.DEFAULT_PY_SAMPLE
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

private const val VM_TAG = "DigitalHumanViewModel"

sealed interface PhotoGenState {
    data object Idle : PhotoGenState
    data class Loading(val statusLabel: String) : PhotoGenState
    data class Error(val message: String) : PhotoGenState
}

data class DigitalHumanUiState(
    val avatarState: AvatarState = AvatarState.IDLE,
    val selectedPersona: AvatarPersona = AvatarPersonas.defaultList.first(),
    val appearance: AvatarAppearance = AvatarAppearance(),
    val identity: IdentityProfile = IdentityProfile(),
    val humanDesign: HumanDesignProfile = AvatarPersonas.defaultList.first().defaultHumanDesign,
    val renderMode: RenderMode = RenderMode.VIDU_CINEMA,
    val cameraMotion: ViduCameraMotion = ViduCameraMotion.CINEMA_DOLLY,
    val memories: List<RetainedMemory> = emptyList(),
    val skills: List<CustomSkill> = emptyList(),
    val checkpoints: List<EvolutionCheckpoint> = emptyList(),
    val latestGrowthNote: String? = null,
    val sourcePhotoBitmap: Bitmap? = null,
    val studioPortraitBitmap: Bitmap? = null,
    val photoGenState: PhotoGenState = PhotoGenState.Idle,
    val soulShieldEnabled: Boolean = true,
    val messages: List<ChatMessage> = emptyList(),
    val telemetry: PipelineTelemetry = PipelineTelemetry(),
    val eventLogs: List<PipelineEventLog> = emptyList(),
    val isMuted: Boolean = false,
    val speechRate: Float = AvatarPersonas.defaultList.first().speechRate,
    val draftInput: String = "",
    val isListening: Boolean = false,
    val isRecordingVoiceNote: Boolean = false,
    val errorMessage: String? = null
)

class DigitalHumanViewModel(
    private val application: Application,
    private val userId: String,
    private val repository: AuraProfileRepository
) : ViewModel() {

    companion object {
        fun provideFactory(
            application: Application,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DigitalHumanViewModel(
                    application = application,
                    userId = userId,
                    repository = AuraProfileRepository(application)
                )
            }
        }
    }

    private val sentenceStreamer = GeminiSentenceStreamer()
    private val memoryEvolutionEngine = MemoryEvolutionEngine()
    private val codeExecutionEngine = CodeExecutionEngine(application.applicationContext)
    private val humanDesignEngine = HumanDesignCodeEngine()
    private val speechEngine = SpeechSynthesisEngine(application.applicationContext)
    private val photoGenerator = AvatarPhotoGenerator()
    private val voiceRecorder = VoiceNoteRecorder()

    private val conversationHistory = mutableListOf<Content>()
    private val logSequence = AtomicLong(0L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private var activeTurnJob: Job? = null
    private var activePhotoJob: Job? = null
    private var activeEvolutionJob: Job? = null
    private var activeCodeJob: Job? = null

    private val _uiState = MutableStateFlow(
        DigitalHumanUiState(identity = IdentityProfile(id = "active", userId = userId))
    )
    val uiState: StateFlow<DigitalHumanUiState> = _uiState.asStateFlow()

    private val _codeLabState = MutableStateFlow(CodeLabUiState())
    val codeLabState: StateFlow<CodeLabUiState> = _codeLabState.asStateFlow()

    val liveViseme: StateFlow<LiveVisemeState> = speechEngine.liveViseme
    val availableVoices: StateFlow<List<VoiceOption>> = speechEngine.availableVoices
    val selectedVoiceName: StateFlow<String> = speechEngine.selectedVoiceName
    val recorderRms: StateFlow<Float> = voiceRecorder.rmsLevel
    val recorderElapsedSec: StateFlow<Int> = voiceRecorder.elapsedSec

    private val _dictationRms = MutableStateFlow(0f)
    val dictationRms: StateFlow<Float> = _dictationRms.asStateFlow()

    init {
        val persona = _uiState.value.selectedPersona
        speechEngine.configureVoice(persona.speechRate, persona.pitch)

        observeProfileStreams()

        viewModelScope.launch {
            speechEngine.selectedVoiceName.collect { voiceName ->
                _uiState.update { state ->
                    state.copy(
                        telemetry = state.telemetry.copy(activeVoiceName = voiceName)
                    )
                }
            }
        }
        appendEventLog(
            "soul_shield",
            JSONObject()
                .put("type", "soul_shield")
                .put("status", "active")
                .put("truthfulness_core", "locked_on")
        )
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    private fun observeProfileStreams() {
        viewModelScope.launch {
            repository.observeIdentity(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(VM_TAG, "Identity stream failed", error)
                    _uiState.update {
                        it.copy(errorMessage = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to sync identity.")
                    }
                }
                .collect { identity ->
                    _uiState.update { state ->
                        val updatedAppearance = if (!state.appearance.isFromPhoto) {
                            state.appearance.copy(displayName = identity.avatarName)
                        } else {
                            state.appearance
                        }
                        state.copy(
                            identity = identity,
                            appearance = updatedAppearance
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeMemories(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(VM_TAG, "Memories stream failed", error)
                    _uiState.update {
                        it.copy(errorMessage = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to sync memories.")
                    }
                }
                .collect { memories ->
                    _uiState.update { it.copy(memories = memories) }
                }
        }

        viewModelScope.launch {
            repository.observeSkills(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(VM_TAG, "Skills stream failed", error)
                    _uiState.update {
                        it.copy(errorMessage = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to sync skills.")
                    }
                }
                .collect { skills ->
                    _uiState.update { it.copy(skills = skills) }
                }
        }

        viewModelScope.launch {
            repository.observeCheckpoints(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(VM_TAG, "Checkpoints stream failed", error)
                    _uiState.update {
                        it.copy(errorMessage = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to sync checkpoints.")
                    }
                }
                .collect { checkpoints ->
                    _uiState.update { it.copy(checkpoints = checkpoints) }
                }
        }
    }

    // --- Code Lab & Executable Human Design Code ---

    fun setCodeRuntimeMode(mode: CodeRuntimeMode) {
        _codeLabState.update { current ->
            val shouldSwapDefault = current.sourceCode == DEFAULT_JS_SAMPLE || current.sourceCode == DEFAULT_PY_SAMPLE
            current.copy(
                runtimeMode = mode,
                sourceCode = if (shouldSwapDefault) {
                    if (mode == CodeRuntimeMode.LOCAL_JS) DEFAULT_JS_SAMPLE else DEFAULT_PY_SAMPLE
                } else {
                    current.sourceCode
                },
                appliedSummary = null,
                errorMessage = null
            )
        }
    }

    fun updateCodeLabPrompt(prompt: String) {
        _codeLabState.update { it.copy(taskPrompt = prompt) }
    }

    fun updateCodeLabSource(code: String) {
        _codeLabState.update { it.copy(sourceCode = code, appliedSummary = null) }
    }

    fun loadCurrentHumanDesignIntoCodeLab() {
        val state = _uiState.value
        val script = humanDesignEngine.serializeToExecutableCode(
            identity = state.identity,
            humanDesign = state.humanDesign,
            appearance = state.appearance,
            renderMode = state.renderMode,
            cameraMotion = state.cameraMotion,
            speechRate = state.speechRate
        )
        _codeLabState.update {
            it.copy(
                runtimeMode = CodeRuntimeMode.LOCAL_JS,
                sourceCode = script,
                appliedSummary = null,
                errorMessage = null
            )
        }
    }

    fun loadBirthHumanDesignScriptIntoCodeLab() {
        val promptSeed = _codeLabState.value.taskPrompt.trim().ifBlank {
            _uiState.value.humanDesign.designNotes
        }
        val script = humanDesignEngine.buildBirthBlueprintCalculatorScript(
            birthDate = "1996-05-14",
            focusIntent = promptSeed
        )
        _codeLabState.update {
            it.copy(
                runtimeMode = CodeRuntimeMode.LOCAL_JS,
                sourceCode = script,
                appliedSummary = null,
                errorMessage = null
            )
        }
    }

    fun generateHumanDesignCodeFromPrompt() {
        val snapshot = _codeLabState.value
        val brief = snapshot.taskPrompt.trim()
        if (brief.isEmpty() || snapshot.isRunning) return

        val state = _uiState.value
        val seedCode = snapshot.sourceCode.ifBlank {
            humanDesignEngine.serializeToExecutableCode(
                identity = state.identity,
                humanDesign = state.humanDesign,
                appearance = state.appearance,
                renderMode = state.renderMode,
                cameraMotion = state.cameraMotion,
                speechRate = state.speechRate
            )
        }

        activeCodeJob?.cancel()
        activeCodeJob = viewModelScope.launch {
            _codeLabState.update {
                it.copy(
                    runtimeMode = CodeRuntimeMode.LOCAL_JS,
                    isRunning = true,
                    appliedSummary = null,
                    errorMessage = null
                )
            }
            try {
                val (generatedCode, summary) = humanDesignEngine.generateDesignCodeFromPrompt(brief, seedCode)
                val execResult = codeExecutionEngine.runLocalJavaScript(generatedCode)
                val patch = humanDesignEngine.parseExecutedBlueprintResult(execResult, state.humanDesign)
                if (patch != null) {
                    applyHumanDesignPatch(patch)
                    _codeLabState.update {
                        it.copy(
                            isRunning = false,
                            sourceCode = generatedCode,
                            lastResult = execResult.copy(explanation = summary),
                            appliedSummary = "${patch.summary} · Saved live"
                        )
                    }
                } else {
                    _codeLabState.update {
                        it.copy(
                            isRunning = false,
                            sourceCode = generatedCode,
                            lastResult = execResult,
                            errorMessage = if (execResult.succeeded) {
                                "Code executed, but return object did not match Human Design schema."
                            } else {
                                execResult.stdout
                            }
                        )
                    }
                }
                appendCodeEventLog(execResult)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Human Design Code generation failed", e)
                _codeLabState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate Human Design Code."
                    )
                }
            }
        }
    }

    fun executeAndApplyHumanDesignCode() {
        val snapshot = _codeLabState.value
        val code = snapshot.sourceCode.trim()
        if (code.isEmpty() || snapshot.isRunning) return

        activeCodeJob?.cancel()
        activeCodeJob = viewModelScope.launch {
            _codeLabState.update { it.copy(isRunning = true, appliedSummary = null, errorMessage = null) }
            try {
                val result = codeExecutionEngine.runLocalJavaScript(code)
                val patch = humanDesignEngine.parseExecutedBlueprintResult(result, _uiState.value.humanDesign)
                if (patch != null) {
                    applyHumanDesignPatch(patch)
                    _codeLabState.update {
                        it.copy(
                            isRunning = false,
                            lastResult = result,
                            appliedSummary = "${patch.summary} · Active on Digital Human"
                        )
                    }
                } else {
                    _codeLabState.update {
                        it.copy(
                            isRunning = false,
                            lastResult = result,
                            errorMessage = if (result.succeeded) {
                                "Executed cleanly, but did not return a Human Design JSON object."
                            } else {
                                "Execution error — Human Design was not modified."
                            }
                        )
                    }
                }
                appendCodeEventLog(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Human Design Code apply failed", e)
                _codeLabState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Human Design execution failed."
                    )
                }
            }
        }
    }

    private suspend fun applyHumanDesignPatch(patch: com.example.ai.AppliedHumanDesignPatch) {
        val current = _uiState.value
        val nextIdentity = current.identity.copy(
            avatarName = patch.avatarName ?: current.identity.avatarName,
            companionMode = patch.companionMode?.name ?: current.identity.companionMode,
            communicationStyle = patch.communicationStyle ?: current.identity.communicationStyle,
            warmthLevel = patch.warmthLevel ?: current.identity.warmthLevel,
            curiosityLevel = patch.curiosityLevel ?: current.identity.curiosityLevel,
            directnessLevel = patch.directnessLevel ?: current.identity.directnessLevel,
            humorLevel = patch.humorLevel ?: current.identity.humorLevel
        )
        val nextRate = patch.speechRate ?: current.speechRate
        speechEngine.configureVoice(nextRate, current.selectedPersona.pitch)

        _uiState.update { state ->
            state.copy(
                identity = nextIdentity,
                humanDesign = patch.humanDesign,
                renderMode = patch.renderMode ?: state.renderMode,
                cameraMotion = patch.cameraMotion ?: state.cameraMotion,
                speechRate = nextRate,
                appearance = state.appearance.copy(
                    displayName = nextIdentity.avatarName,
                    rimLightHex = patch.rimLightHex ?: state.appearance.rimLightHex,
                    hairStyle = patch.hairStyle ?: state.appearance.hairStyle,
                    hasGlasses = patch.hasGlasses ?: state.appearance.hasGlasses
                ),
                latestGrowthNote = patch.summary
            )
        }
        repository.saveIdentityProfile(nextIdentity)
        appendEventLog(
            "human_design_code",
            JSONObject()
                .put("type", "human_design_applied")
                .put("energy_type", patch.humanDesign.energyType)
                .put("profile", patch.humanDesign.profileLine)
                .put("render_mode", (patch.renderMode ?: current.renderMode).name)
        )
    }

    fun runCodeLabSource() {
        val snapshot = _codeLabState.value
        val code = snapshot.sourceCode.trim()
        if (code.isEmpty() || snapshot.isRunning) return

        activeCodeJob?.cancel()
        activeCodeJob = viewModelScope.launch {
            _codeLabState.update { it.copy(isRunning = true, appliedSummary = null, errorMessage = null) }
            try {
                val result = when (snapshot.runtimeMode) {
                    CodeRuntimeMode.LOCAL_JS -> codeExecutionEngine.runLocalJavaScript(code)
                    CodeRuntimeMode.CLOUD_PYTHON -> codeExecutionEngine.executePythonTask(code, isRawPythonCode = true)
                }
                _codeLabState.update {
                    it.copy(isRunning = false, lastResult = result)
                }
                appendCodeEventLog(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Code execution failed", e)
                _codeLabState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Code execution failed."
                    )
                }
            }
        }
    }

    fun generateAndRunCodeLabTask() {
        val snapshot = _codeLabState.value
        val task = snapshot.taskPrompt.trim()
        if (task.isEmpty() || snapshot.isRunning) return

        activeCodeJob?.cancel()
        activeCodeJob = viewModelScope.launch {
            _codeLabState.update { it.copy(isRunning = true, appliedSummary = null, errorMessage = null) }
            try {
                val result = when (snapshot.runtimeMode) {
                    CodeRuntimeMode.LOCAL_JS -> codeExecutionEngine.generateAndRunLocalJavaScript(task)
                    CodeRuntimeMode.CLOUD_PYTHON -> codeExecutionEngine.executePythonTask(task, isRawPythonCode = false)
                }
                _codeLabState.update {
                    it.copy(
                        isRunning = false,
                        sourceCode = result.code.ifBlank { it.sourceCode },
                        lastResult = result
                    )
                }
                appendCodeEventLog(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI code write & execution failed", e)
                _codeLabState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "AI code generation & execution failed."
                    )
                }
            }
        }
    }

    fun shareCodeResultToChat(result: CodeRunResult) {
        val summaryPrompt = buildString {
            append("I just executed ${result.language} code (${result.outcome}, ${result.elapsedMs}ms). ")
            append("Here is the verified real output:\n")
            if (result.stdout.isNotBlank()) append("Output: ${result.stdout.take(400)}\n")
            if (result.returnValue.isNotBlank()) append("Return value: ${result.returnValue.take(200)}\n")
            append("Summarize what this real execution proved in 2 concise spoken sentences.")
        }
        submitUserTurn(summaryPrompt)
    }

    private fun appendCodeEventLog(result: CodeRunResult) {
        appendEventLog(
            "code_execution",
            JSONObject()
                .put("type", "code_execution")
                .put("language", result.language)
                .put("outcome", result.outcome)
                .put("succeeded", result.succeeded)
                .put("elapsed_ms", result.elapsedMs)
                .put("output_preview", result.stdout.take(160))
        )
    }

    // --- Identity, Memory, Skills & Steady Evolution Checkpoints ---

    fun saveIdentity(updated: IdentityProfile) {
        viewModelScope.launch {
            val result = repository.saveIdentityProfile(updated)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to save identity settings.")
                }
            }.onSuccess {
                appendEventLog(
                    "identity",
                    JSONObject()
                        .put("type", "identity_saved")
                        .put("mode", updated.companionMode)
                        .put("name", updated.avatarName)
                        .put("evolution_count", updated.evolutionCount)
                )
            }
        }
    }

    fun trainMemory(fact: String, category: MemoryCategory) {
        viewModelScope.launch {
            val result = repository.addMemory(
                fact = fact,
                category = category,
                source = MemorySource.TRAINED,
                confidence = 95
            )
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to store trained memory.")
                }
            }.onSuccess {
                appendEventLog(
                    "memory_trained",
                    JSONObject().put("category", category.name).put("fact", fact.take(120))
                )
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            val result = repository.deleteMemory(memoryId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to delete memory.")
                }
            }
        }
    }

    fun addSkill(title: String, instruction: String, category: SkillCategory) {
        viewModelScope.launch {
            val result = repository.addSkill(
                title = title,
                instruction = instruction,
                category = category
            )
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to add custom skill.")
                }
            }.onSuccess {
                appendEventLog(
                    "skill_added",
                    JSONObject().put("title", title).put("category", category.name)
                )
            }
        }
    }

    fun toggleSkill(skillId: String, active: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleSkillActive(skillId, active)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to update skill.")
                }
            }
        }
    }

    fun deleteSkill(skillId: String) {
        viewModelScope.launch {
            val result = repository.deleteSkill(skillId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to delete skill.")
                }
            }
        }
    }

    fun createManualCheckpoint(customLabel: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val activeSkills = state.skills.count { it.active }
            val progression = computeEvolutionProgression(
                evolutionCount = state.identity.evolutionCount,
                memoryCount = state.memories.size,
                activeSkillCount = activeSkills
            )
            val label = customLabel.trim().ifBlank { "Checkpoint #${state.identity.evolutionCount}" }
            val summary = "Traits W:${state.identity.warmthLevel} C:${state.identity.curiosityLevel} " +
                "D:${state.identity.directnessLevel} H:${state.identity.humorLevel}"
            val result = repository.createCheckpoint(
                label = label,
                stageTitle = progression.stageTitle,
                identity = state.identity,
                memoryCount = state.memories.size,
                activeSkillCount = activeSkills,
                summary = summary
            )
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to create evolution checkpoint.")
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(latestGrowthNote = "Saved checkpoint \"$label\" (${progression.stageTitle}).")
                }
                appendEventLog(
                    "checkpoint",
                    JSONObject()
                        .put("type", "checkpoint_created")
                        .put("label", label)
                        .put("stage", progression.stageTitle)
                        .put("evolution_count", state.identity.evolutionCount)
                )
            }
        }
    }

    fun restoreCheckpoint(checkpoint: EvolutionCheckpoint) {
        viewModelScope.launch {
            val current = _uiState.value.identity
            // Maintain steady monotonic progression count even when restoring a trait snapshot.
            val steadyCount = maxOf(current.evolutionCount, checkpoint.evolutionCount)
            val restored = current.copy(
                companionMode = checkpoint.companionMode,
                avatarName = checkpoint.avatarName,
                communicationStyle = checkpoint.communicationStyle,
                warmthLevel = checkpoint.warmthLevel,
                curiosityLevel = checkpoint.curiosityLevel,
                directnessLevel = checkpoint.directnessLevel,
                humorLevel = checkpoint.humorLevel,
                evolutionCount = steadyCount
            )
            val result = repository.saveIdentityProfile(restored)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to restore checkpoint.")
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(latestGrowthNote = "Restored snapshot \"${checkpoint.label}\" (steady Evo #$steadyCount preserved).")
                }
                appendEventLog(
                    "checkpoint",
                    JSONObject()
                        .put("type", "checkpoint_restored")
                        .put("label", checkpoint.label)
                        .put("steady_evolution_count", steadyCount)
                )
            }
        }
    }

    fun deleteCheckpoint(checkpointId: String) {
        viewModelScope.launch {
            val result = repository.deleteCheckpoint(checkpointId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Unable to delete checkpoint.")
                }
            }
        }
    }

    fun dismissGrowthNote() {
        _uiState.update { it.copy(latestGrowthNote = null) }
    }

    fun updateDraftInput(text: String) {
        _uiState.update { it.copy(draftInput = text) }
    }

    fun selectPersona(persona: AvatarPersona) {
        stopCurrentTurn()
        speechEngine.configureVoice(persona.speechRate, persona.pitch)
        _uiState.update { current ->
            val updatedAppearance = if (current.appearance.isFromPhoto) {
                current.appearance
            } else {
                current.appearance.copy(
                    displayName = persona.name,
                    rimLightHex = persona.defaultRimLightHex,
                    landmarks = persona.defaultLandmarks,
                    vibeSummary = "Vidu 85mm Cinema · ${persona.name}"
                )
            }
            current.copy(
                selectedPersona = persona,
                humanDesign = persona.defaultHumanDesign,
                appearance = updatedAppearance,
                speechRate = persona.speechRate,
                errorMessage = null
            )
        }
    }

    fun setRenderMode(mode: RenderMode) {
        _uiState.update { it.copy(renderMode = mode) }
    }

    fun toggleRenderMode() {
        _uiState.update {
            val next = if (it.renderMode == RenderMode.VIDU_CINEMA) {
                RenderMode.PARAMETRIC_RIG
            } else {
                RenderMode.VIDU_CINEMA
            }
            it.copy(renderMode = next)
        }
    }

    fun setCameraMotion(motion: ViduCameraMotion) {
        _uiState.update { it.copy(cameraMotion = motion) }
    }

    fun cycleCameraMotion() {
        _uiState.update { state ->
            val list = ViduCameraMotion.entries
            val next = list[(list.indexOf(state.cameraMotion) + 1) % list.size]
            state.copy(cameraMotion = next)
        }
    }

    fun selectVoice(voiceId: String) {
        speechEngine.selectVoice(voiceId)
    }

    fun updateSpeechRate(newRate: Float) {
        val clamped = newRate.coerceIn(0.75f, 1.5f)
        speechEngine.configureVoice(clamped, _uiState.value.selectedPersona.pitch)
        _uiState.update { it.copy(speechRate = clamped) }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        speechEngine.setMuted(nextMuted)
        _uiState.update { it.copy(isMuted = nextMuted) }
    }

    fun toggleSoulShield() {
        val next = !_uiState.value.soulShieldEnabled
        _uiState.update { state ->
            state.copy(
                soulShieldEnabled = next,
                telemetry = state.telemetry.copy(
                    shieldStatus = if (next) "ACTIVE" else "TRUTH-CORE"
                )
            )
        }
        appendEventLog(
            "soul_shield",
            JSONObject()
                .put("type", "soul_shield")
                .put("enabled", next)
                .put("truthfulness_core", "always_locked_on")
        )
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissPhotoError() {
        _uiState.update { it.copy(photoGenState = PhotoGenState.Idle) }
    }

    fun resetAvatarToDefault() {
        activePhotoJob?.cancel()
        val persona = _uiState.value.selectedPersona
        _uiState.update {
            it.copy(
                appearance = AvatarAppearance(
                    displayName = persona.name,
                    rimLightHex = persona.defaultRimLightHex,
                    landmarks = persona.defaultLandmarks
                ),
                sourcePhotoBitmap = null,
                studioPortraitBitmap = null,
                renderMode = RenderMode.VIDU_CINEMA,
                photoGenState = PhotoGenState.Idle
            )
        }
        appendEventLog(
            "avatar_rig",
            JSONObject().put("type", "avatar_rig").put("source", "default_vidu_cast")
        )
    }

    fun onPhotoPicked(uri: Uri) {
        activePhotoJob?.cancel()
        activePhotoJob = viewModelScope.launch {
            _uiState.update {
                it.copy(photoGenState = PhotoGenState.Loading("Decoding photo & extracting Vidu facial landmarks…"))
            }
            try {
                val bitmap = photoGenerator.decodeDownscaledBitmap(application, uri)
                    ?: throw IllegalArgumentException("Could not read selected image.")
                _uiState.update { it.copy(sourcePhotoBitmap = bitmap, studioPortraitBitmap = null) }

                val rig = photoGenerator.extractRigFromPhoto(bitmap)
                _uiState.update {
                    it.copy(
                        appearance = rig,
                        renderMode = RenderMode.VIDU_CINEMA,
                        photoGenState = PhotoGenState.Idle
                    )
                }
                appendEventLog(
                    "avatar_rig",
                    JSONObject()
                        .put("type", "avatar_rig")
                        .put("source", "photo_multimodal_landmarks")
                        .put("name", rig.displayName)
                        .put("hair_style", rig.hairStyle.name)
                        .put("glasses", rig.hasGlasses)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Photo-to-avatar generation failed", e)
                _uiState.update {
                    it.copy(
                        photoGenState = PhotoGenState.Error(
                            e.localizedMessage ?: "Failed to generate avatar from photo."
                        )
                    )
                }
            }
        }
    }

    fun generateAiStudioPortraitFromCurrentPhoto(look: ViduStudioLook = ViduStudioLook.CINEMA_OBSIDIAN) {
        val photo = _uiState.value.sourcePhotoBitmap ?: return
        activePhotoJob?.cancel()
        activePhotoJob = viewModelScope.launch {
            _uiState.update {
                it.copy(photoGenState = PhotoGenState.Loading("Synthesizing ${look.label} Vidu portrait (30–60s)…"))
            }
            try {
                val portrait = photoGenerator.generateStudioPortrait(photo, look)
                _uiState.update {
                    it.copy(
                        studioPortraitBitmap = portrait,
                        renderMode = RenderMode.VIDU_CINEMA,
                        photoGenState = PhotoGenState.Idle
                    )
                }
                appendEventLog(
                    "studio_portrait",
                    JSONObject()
                        .put("type", "studio_portrait")
                        .put("look", look.label)
                        .put("model", "gemini-nano-banana-2.1")
                )
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(photoGenState = PhotoGenState.Error("Studio portrait generation timed out after 60s."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Studio portrait generation failed", e)
                _uiState.update {
                    it.copy(
                        photoGenState = PhotoGenState.Error(
                            e.localizedMessage ?: "Studio portrait generation failed."
                        )
                    )
                }
            }
        }
    }

    fun onVoiceListeningChanged(listening: Boolean) {
        if (!listening) _dictationRms.value = 0f
        _uiState.update { current ->
            val nextAvatarState = when {
                listening -> AvatarState.LISTENING
                current.avatarState == AvatarState.LISTENING -> AvatarState.IDLE
                else -> current.avatarState
            }
            current.copy(isListening = listening, avatarState = nextAvatarState)
        }
    }

    fun onVoiceRmsLevel(level: Float) {
        _dictationRms.value = level
    }

    fun onVoicePartial(partial: String) {
        _uiState.update { it.copy(draftInput = partial) }
    }

    fun onVoiceFinal(spokenText: String) {
        _dictationRms.value = 0f
        _uiState.update { it.copy(draftInput = "", isListening = false) }
        submitUserTurn(spokenText)
    }

    fun onVoiceError(message: String) {
        _dictationRms.value = 0f
        _uiState.update { current ->
            val nextAvatarState = if (current.avatarState == AvatarState.LISTENING) {
                AvatarState.IDLE
            } else {
                current.avatarState
            }
            current.copy(
                isListening = false,
                avatarState = nextAvatarState,
                errorMessage = message
            )
        }
    }

    fun startVoiceNoteRecording() {
        stopCurrentTurn()
        val started = voiceRecorder.startRecording()
        if (started) {
            _uiState.update {
                it.copy(
                    isRecordingVoiceNote = true,
                    avatarState = AvatarState.LISTENING,
                    errorMessage = null
                )
            }
        } else {
            _uiState.update {
                it.copy(errorMessage = "Unable to access microphone for voice recording.")
            }
        }
    }

    fun cancelVoiceNoteRecording() {
        voiceRecorder.cancel()
        _uiState.update { current ->
            current.copy(
                isRecordingVoiceNote = false,
                avatarState = if (current.avatarState == AvatarState.LISTENING) AvatarState.IDLE else current.avatarState
            )
        }
    }

    fun stopAndSendVoiceNoteRecording() {
        val note = voiceRecorder.stopAndBuildWav()
        _uiState.update { it.copy(isRecordingVoiceNote = false) }
        if (note == null) {
            _uiState.update {
                it.copy(
                    avatarState = AvatarState.IDLE,
                    errorMessage = "Recording was too short. Hold or speak for at least 1 second."
                )
            }
            return
        }
        submitAudioTurn(note.wavBytes, note.durationSec)
    }

    fun clearConversation() {
        stopCurrentTurn()
        conversationHistory.clear()
        _uiState.update {
            it.copy(
                messages = emptyList(),
                latestGrowthNote = null,
                telemetry = PipelineTelemetry(
                    activeVoiceName = it.telemetry.activeVoiceName,
                    shieldStatus = if (it.soulShieldEnabled) "ACTIVE" else "TRUTH-CORE"
                ),
                eventLogs = emptyList(),
                errorMessage = null
            )
        }
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    fun stopCurrentTurn() {
        activeTurnJob?.cancel()
        activeTurnJob = null
        speechEngine.stop()
        _uiState.update { current ->
            val finalizedMessages = current.messages.map { msg ->
                if (msg.isStreaming && msg.text.isBlank()) {
                    msg.copy(text = "(Interrupted)", isStreaming = false)
                } else {
                    msg.copy(isStreaming = false)
                }
            }
            current.copy(
                avatarState = AvatarState.IDLE,
                messages = finalizedMessages,
                telemetry = current.telemetry.copy(queuedSentences = 0)
            )
        }
        appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
    }

    fun submitUserTurn(rawPrompt: String? = null) {
        val userText = (rawPrompt ?: _uiState.value.draftInput).trim()
        if (userText.isEmpty()) return

        val shieldEnabled = _uiState.value.soulShieldEnabled
        val shieldCheck = SoulShieldPolicy.inspectInput(userText, shieldEnabled)
        appendEventLog(
            "soul_shield",
            JSONObject()
                .put("type", "soul_shield")
                .put("result", shieldCheck.statusLabel)
                .put("allowed", shieldCheck.allowed)
        )

        if (!shieldCheck.allowed) {
            val blockMsg = shieldCheck.blockReason ?: "Request blocked by Truthfulness Core."
            _uiState.update { current ->
                current.copy(
                    draftInput = if (rawPrompt == null) "" else current.draftInput,
                    messages = current.messages +
                        ChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = userText) +
                        ChatMessage(id = UUID.randomUUID().toString(), isUser = false, text = blockMsg)
                )
            }
            return
        }

        val stateSnapshot = _uiState.value
        val historySnapshot = conversationHistory.toList()

        executeTurn(
            displayUserText = userText,
            evolutionUserPrompt = userText,
            clearDraft = rawPrompt == null,
            historyRecordContent = content("user") { text(userText) }
        ) { turnStartMs ->
            sentenceStreamer.streamLlmSentences(
                history = historySnapshot,
                userText = userText,
                persona = stateSnapshot.selectedPersona,
                identity = stateSnapshot.identity,
                humanDesign = stateSnapshot.humanDesign,
                memories = stateSnapshot.memories,
                skills = stateSnapshot.skills,
                shieldEnabled = shieldEnabled,
                turnStartMs = turnStartMs
            )
        }
    }

    private fun submitAudioTurn(wavBytes: ByteArray, durationSec: Int) {
        val stateSnapshot = _uiState.value
        val shieldEnabled = stateSnapshot.soulShieldEnabled
        val historySnapshot = conversationHistory.toList()
        val label = "Voice message (${durationSec}s · ${(wavBytes.size / 1024)} KB)"

        executeTurn(
            displayUserText = label,
            evolutionUserPrompt = "[User sent a ${durationSec}s spoken voice message]",
            clearDraft = false,
            historyRecordContent = content("user") { text("[Spoken voice message, ${durationSec}s]") }
        ) { turnStartMs ->
            sentenceStreamer.streamLlmSentencesFromAudio(
                history = historySnapshot,
                audioBytes = wavBytes,
                mimeType = "audio/wav",
                persona = stateSnapshot.selectedPersona,
                identity = stateSnapshot.identity,
                humanDesign = stateSnapshot.humanDesign,
                memories = stateSnapshot.memories,
                skills = stateSnapshot.skills,
                shieldEnabled = shieldEnabled,
                turnStartMs = turnStartMs
            )
        }
    }

    private fun executeTurn(
        displayUserText: String,
        evolutionUserPrompt: String,
        clearDraft: Boolean,
        historyRecordContent: Content,
        streamFactory: (Long) -> Flow<StreamEvent>
    ) {
        activeTurnJob?.cancel()
        speechEngine.stop()

        val userMsgId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        val activeRate = _uiState.value.speechRate
        val shieldEnabled = _uiState.value.soulShieldEnabled

        _uiState.update { current ->
            current.copy(
                draftInput = if (clearDraft) "" else current.draftInput,
                avatarState = AvatarState.THINKING,
                errorMessage = null,
                messages = current.messages +
                    ChatMessage(id = userMsgId, isUser = true, text = displayUserText) +
                    ChatMessage(id = assistantMsgId, isUser = false, text = "", isStreaming = true),
                telemetry = current.telemetry.copy(
                    ttftMs = null,
                    ttfsMs = null,
                    ttfaMs = null,
                    activeModel = "gemini-4-hydrogen",
                    shieldStatus = if (shieldEnabled) "VERIFIED" else "TRUTH-CORE",
                    shieldVerifiedTurns = current.telemetry.shieldVerifiedTurns + 1,
                    queuedSentences = 0,
                    totalChunksSent = 0
                )
            )
        }

        appendEventLog("state", JSONObject().put("type", "state").put("state", "thinking"))

        activeTurnJob = viewModelScope.launch {
            val turnStartMs = System.currentTimeMillis()
            var finalAssistantText = ""
            var firstSentenceLogged = false
            var firstAudioLogged = false

            try {
                coroutineScope {
                    val sentenceChannel = Channel<String>(Channel.UNLIMITED)
                    val playbackChannel = Channel<SpeechChunkPayload>(Channel.UNLIMITED)

                    val synthJob = launch {
                        try {
                            for (sentence in sentenceChannel) {
                                val baseChunk = VisemeGenerator.buildSpeechChunk(sentence, activeRate)
                                val realAudioChunk = speechEngine.synthesizeChunkAudio(baseChunk)
                                _uiState.update { state ->
                                    state.copy(
                                        telemetry = state.telemetry.copy(
                                            queuedSentences = state.telemetry.queuedSentences + 1,
                                            totalChunksSent = state.telemetry.totalChunksSent + 1
                                        )
                                    )
                                }
                                appendSpeechChunkLog(realAudioChunk)
                                playbackChannel.send(realAudioChunk)
                            }
                        } finally {
                            playbackChannel.close()
                        }
                    }

                    val consumerJob = launch {
                        for (chunk in playbackChannel) {
                            _uiState.update { state ->
                                state.copy(
                                    telemetry = state.telemetry.copy(
                                        queuedSentences = (state.telemetry.queuedSentences - 1).coerceAtLeast(0)
                                    )
                                )
                            }
                            speechEngine.playChunk(chunk) {
                                if (!firstAudioLogged) {
                                    firstAudioLogged = true
                                    val ttfa = System.currentTimeMillis() - turnStartMs
                                    _uiState.update { state ->
                                        state.copy(
                                            avatarState = AvatarState.SPEAKING,
                                            telemetry = state.telemetry.copy(ttfaMs = ttfa)
                                        )
                                    }
                                    appendEventLog(
                                        "state",
                                        JSONObject().put("type", "state").put("state", "speaking")
                                    )
                                }
                            }
                        }
                    }

                    try {
                        streamFactory(turnStartMs).collect { event ->
                            when (event) {
                                is StreamEvent.ModelSelected -> {
                                    _uiState.update { state ->
                                        state.copy(
                                            telemetry = state.telemetry.copy(activeModel = event.modelName)
                                        )
                                    }
                                }

                                is StreamEvent.FirstToken -> {
                                    _uiState.update { state ->
                                        state.copy(
                                            telemetry = state.telemetry.copy(ttftMs = event.elapsedMs)
                                        )
                                    }
                                }

                                is StreamEvent.PartialText -> {
                                    updateAssistantMessage(assistantMsgId, event.fullTextSoFar, isStreaming = true)
                                }

                                is StreamEvent.SentenceReady -> {
                                    if (!firstSentenceLogged) {
                                        firstSentenceLogged = true
                                        _uiState.update { state ->
                                            state.copy(
                                                telemetry = state.telemetry.copy(ttfsMs = event.elapsedMs)
                                            )
                                        }
                                    }
                                    sentenceChannel.send(event.sentence)
                                }

                                is StreamEvent.CodeExecutionObserved -> {
                                    val resultObj = CodeRunResult(
                                        language = event.language,
                                        code = event.code,
                                        stdout = event.output,
                                        returnValue = "",
                                        outcome = event.outcome,
                                        succeeded = event.outcome.contains("OK", ignoreCase = true)
                                    )
                                    _codeLabState.update {
                                        it.copy(
                                            runtimeMode = CodeRuntimeMode.CLOUD_PYTHON,
                                            sourceCode = event.code.ifBlank { it.sourceCode },
                                            lastResult = resultObj
                                        )
                                    }
                                    appendCodeEventLog(resultObj)
                                }

                                is StreamEvent.LoopGuardTriggered -> {
                                    appendEventLog(
                                        "anti_loop",
                                        JSONObject()
                                            .put("type", "anti_loop_guard")
                                            .put("action", "terminated_repetition")
                                            .put("reason", event.reason)
                                    )
                                }

                                is StreamEvent.Completed -> {
                                    finalAssistantText = event.fullText
                                }
                            }
                        }
                    } finally {
                        sentenceChannel.close()
                    }

                    synthJob.join()
                    consumerJob.join()
                }

                if (finalAssistantText.isNotBlank()) {
                    conversationHistory.add(historyRecordContent)
                    conversationHistory.add(content("model") { text(finalAssistantText) })
                    if (conversationHistory.size > 24) {
                        repeat(2) { if (conversationHistory.isNotEmpty()) conversationHistory.removeAt(0) }
                    }
                    updateAssistantMessage(assistantMsgId, finalAssistantText, isStreaming = false)

                    triggerBackgroundEvolution(evolutionUserPrompt, finalAssistantText)
                } else {
                    removeEmptyAssistantBubble(assistantMsgId)
                    _uiState.update {
                        it.copy(errorMessage = "Model returned an empty response. Please try again.")
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        avatarState = AvatarState.IDLE,
                        telemetry = state.telemetry.copy(queuedSentences = 0)
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Streaming turn timed out", e)
                speechEngine.stop()
                removeEmptyAssistantBubble(assistantMsgId)
                _uiState.update {
                    it.copy(
                        avatarState = AvatarState.IDLE,
                        errorMessage = "Response timed out. Check your connection and try again."
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Digital human turn failed", e)
                speechEngine.stop()
                removeEmptyAssistantBubble(assistantMsgId)
                _uiState.update {
                    it.copy(
                        avatarState = AvatarState.IDLE,
                        errorMessage = e.localizedMessage ?: "Failed to generate response."
                    )
                }
                appendEventLog("state", JSONObject().put("type", "state").put("state", "idle"))
            }
        }
    }

    private fun triggerBackgroundEvolution(userMessage: String, assistantReply: String) {
        val currentSnapshot = _uiState.value
        val identity = currentSnapshot.identity
        if (!identity.autoEvolveMemory) return

        activeEvolutionJob?.cancel()
        activeEvolutionJob = viewModelScope.launch {
            val delta = memoryEvolutionEngine.evolveFromTurn(
                userMessage = userMessage,
                assistantReply = assistantReply,
                identity = identity,
                existingMemories = currentSnapshot.memories
            ) ?: return@launch

            var storedNewMemory = false
            if (!delta.newMemoryFact.isNullOrBlank()) {
                val memResult = repository.addMemory(
                    fact = delta.newMemoryFact,
                    category = delta.memoryCategory,
                    source = MemorySource.EVOLVED,
                    confidence = delta.confidence
                )
                if (memResult.isSuccess) {
                    storedNewMemory = true
                }
            }

            val nextEvoCount = identity.evolutionCount + 1L
            val updatedIdentity = identity.copy(
                warmthLevel = (identity.warmthLevel + delta.warmthDelta).coerceIn(0, 100),
                curiosityLevel = (identity.curiosityLevel + delta.curiosityDelta).coerceIn(0, 100),
                directnessLevel = (identity.directnessLevel + delta.directnessDelta).coerceIn(0, 100),
                humorLevel = (identity.humorLevel + delta.humorDelta).coerceIn(0, 100),
                evolutionCount = nextEvoCount
            )
            if (storedNewMemory || delta.warmthDelta != 0 || delta.curiosityDelta != 0 ||
                delta.directnessDelta != 0 || delta.humorDelta != 0
            ) {
                repository.saveIdentityProfile(updatedIdentity)

                val newMemCount = currentSnapshot.memories.size + if (storedNewMemory) 1 else 0
                val activeSkillCount = currentSnapshot.skills.count { it.active }
                val progression = computeEvolutionProgression(
                    evolutionCount = nextEvoCount,
                    memoryCount = newMemCount,
                    activeSkillCount = activeSkillCount
                )

                val note = delta.growthNote ?: delta.newMemoryFact ?: "Steady evolutionary trait adjustment."

                // Steady progression auto-checkpoint on milestone #1 and every 3 evolutions thereafter
                if (nextEvoCount == 1L || nextEvoCount % 3L == 0L) {
                    repository.createCheckpoint(
                        label = "Auto Milestone #$nextEvoCount",
                        stageTitle = progression.stageTitle,
                        identity = updatedIdentity,
                        memoryCount = newMemCount,
                        activeSkillCount = activeSkillCount,
                        summary = note
                    )
                }

                _uiState.update { it.copy(latestGrowthNote = note) }
                appendEventLog(
                    "evolution",
                    JSONObject()
                        .put("type", "steady_self_evolution")
                        .put("cycle", nextEvoCount)
                        .put("stage", progression.stageTitle)
                        .put("new_memory", delta.newMemoryFact ?: "")
                        .put("note", note)
                )
            }
        }
    }

    private fun updateAssistantMessage(id: String, text: String, isStreaming: Boolean) {
        _uiState.update { current ->
            val updated = current.messages.map { msg ->
                if (msg.id == id) msg.copy(text = text, isStreaming = isStreaming) else msg
            }
            current.copy(messages = updated)
        }
    }

    private fun removeEmptyAssistantBubble(id: String) {
        _uiState.update { current ->
            val updated = current.messages.mapNotNull { msg ->
                if (msg.id == id && msg.text.isBlank()) null
                else if (msg.id == id) msg.copy(isStreaming = false)
                else msg
            }
            current.copy(messages = updated)
        }
    }

    private fun appendSpeechChunkLog(chunk: SpeechChunkPayload) {
        val visemeSample = JSONArray()
        chunk.visemes.take(6).forEach { frame ->
            visemeSample.put(
                JSONObject()
                    .put("t", frame.t)
                    .put("viseme", frame.viseme.code)
                    .put("weight", frame.weight.toDouble())
            )
        }
        val payload = JSONObject()
            .put("type", "speech_chunk")
            .put("text", chunk.text)
            .put("audio_bytes", chunk.audioByteCount)
            .put("pcm_active", chunk.synthesizedWav != null)
            .put("viseme_count", chunk.visemes.size)
            .put("visemes_preview", visemeSample)
        appendEventLog("speech_chunk", payload)
    }

    private fun appendEventLog(eventType: String, json: JSONObject) {
        val entry = PipelineEventLog(
            id = logSequence.incrementAndGet(),
            timestampLabel = timeFormatter.format(Date()),
            eventType = eventType,
            jsonPayload = json.toString(2)
        )
        _uiState.update { current ->
            current.copy(eventLogs = (listOf(entry) + current.eventLogs).take(40))
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeTurnJob?.cancel()
        activePhotoJob?.cancel()
        activeEvolutionJob?.cancel()
        activeCodeJob?.cancel()
        voiceRecorder.destroy()
        speechEngine.shutdown()
    }
}
