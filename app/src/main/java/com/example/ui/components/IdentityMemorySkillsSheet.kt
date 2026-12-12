package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CompanionMode
import com.example.data.CustomSkill
import com.example.data.DataExportHelper
import com.example.data.EvolutionCheckpoint
import com.example.data.IdentityProfile
import com.example.data.MemoryCategory
import com.example.data.MemorySource
import com.example.data.RetainedMemory
import com.example.data.SkillCategory
import com.example.data.computeEvolutionProgression
import com.example.model.HumanDesignProfile
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.RoseError
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAura
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

private val STYLE_PRESETS = listOf(
    "Warm & Direct",
    "Reflective Self-Mirror",
    "Crisp Executive",
    "Playful & Curious",
    "Calm Mentor"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentityMemorySkillsSheet(
    identity: IdentityProfile,
    humanDesign: HumanDesignProfile,
    memories: List<RetainedMemory>,
    skills: List<CustomSkill>,
    checkpoints: List<EvolutionCheckpoint>,
    userEmail: String?,
    onSaveIdentity: (IdentityProfile) -> Unit,
    onOpenHumanDesignCode: () -> Unit,
    onOpenExportData: () -> Unit,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onAddSkill: (String, String, SkillCategory) -> Unit,
    onToggleSkill: (String, Boolean) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onCreateCheckpoint: (String) -> Unit,
    onRestoreCheckpoint: (EvolutionCheckpoint) -> Unit,
    onDeleteCheckpoint: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    val progression = remember(identity.evolutionCount, memories.size, skills) {
        computeEvolutionProgression(
            evolutionCount = identity.evolutionCount,
            memoryCount = memories.size,
            activeSkillCount = skills.count { it.active }
        )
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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Companion & Self-Mirror Studio",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${progression.stageTitle} · ${identity.evolutionCount} evolutions (ongoing)",
                        style = MaterialTheme.typography.labelMedium,
                        color = VioletAura
                    )
                }
                TextButton(
                    onClick = onOpenExportData,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_export_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Retrieve and export all app data",
                        tint = CyanPulse,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export All", style = MaterialTheme.typography.labelMedium, color = CyanPulse)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progression.progressFraction },
                color = VioletAura,
                trackColor = StudioSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(10.dp))

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = StudioSurfaceElevated,
                contentColor = CyanPulse,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Identity") },
                    icon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_identity")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Mem (${memories.size})") },
                    icon = { Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_memory")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Skills (${skills.count { it.active }})") },
                    icon = { Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_skills")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Evo (${checkpoints.size})") },
                    icon = { Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("studio_tab_checkpoints")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> IdentityTabContent(
                    identity = identity,
                    humanDesign = humanDesign,
                    userEmail = userEmail,
                    onSaveIdentity = onSaveIdentity,
                    onOpenHumanDesignCode = onOpenHumanDesignCode,
                    onSignOut = onSignOut
                )
                1 -> MemoryTabContent(
                    memories = memories,
                    onAddMemory = onAddMemory,
                    onDeleteMemory = onDeleteMemory
                )
                2 -> SkillsTabContent(
                    skills = skills,
                    onAddSkill = onAddSkill,
                    onToggleSkill = onToggleSkill,
                    onDeleteSkill = onDeleteSkill
                )
                else -> CheckpointsTabContent(
                    progressionLabel = progression.stageTitle,
                    score = progression.score,
                    nextThreshold = progression.nextThreshold,
                    checkpoints = checkpoints,
                    onCreateCheckpoint = onCreateCheckpoint,
                    onRestoreCheckpoint = onRestoreCheckpoint,
                    onDeleteCheckpoint = onDeleteCheckpoint
                )
            }
        }
    }
}

@Composable
private fun IdentityTabContent(
    identity: IdentityProfile,
    humanDesign: HumanDesignProfile,
    userEmail: String?,
    onSaveIdentity: (IdentityProfile) -> Unit,
    onOpenHumanDesignCode: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var companionMode by remember(identity.companionMode) {
        mutableStateOf(CompanionMode.safeValueOf(identity.companionMode))
    }
    var avatarName by remember(identity.avatarName) { mutableStateOf(identity.avatarName) }
    var identityBio by remember(identity.identityBio) { mutableStateOf(identity.identityBio) }
    var commStyle by remember(identity.communicationStyle) { mutableStateOf(identity.communicationStyle) }
    var warmth by remember(identity.warmthLevel) { mutableIntStateOf(identity.warmthLevel) }
    var curiosity by remember(identity.curiosityLevel) { mutableIntStateOf(identity.curiosityLevel) }
    var directness by remember(identity.directnessLevel) { mutableIntStateOf(identity.directnessLevel) }
    var humor by remember(identity.humorLevel) { mutableIntStateOf(identity.humorLevel) }
    var autoEvolve by remember(identity.autoEvolveMemory) { mutableStateOf(identity.autoEvolveMemory) }
    var savedToast by remember { mutableStateOf(false) }

    LaunchedEffect(savedToast) {
        if (savedToast) {
            kotlinx.coroutines.delay(1800)
            savedToast = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = EmeraldReady,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Truthfulness Core LOCKED ON · Cannot lie or fabricate results · Anti-loop guard active",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldReady
                )
            }
        }

        // Active Human Design Blueprint + programmable Human Design Code jump
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f))
        ) {
            val blueprintSummary = buildString {
                appendLine("HUMAN DESIGN CODE · ${humanDesign.energyType.uppercase()} (${humanDesign.profileLine})")
                appendLine("Strategy: ${humanDesign.strategy} · Authority: ${humanDesign.innerAuthority}")
                appendLine("Defined Centers: ${humanDesign.definedCenters.joinToString(" · ")}")
                appendLine("Signature: ${humanDesign.signatureTheme}")
                append("Notes: ${humanDesign.designNotes}")
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HUMAN DESIGN CODE · ${humanDesign.energyType.uppercase()} (${humanDesign.profileLine})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            DataExportHelper.copyToClipboard(
                                context = context,
                                label = "Human Design Blueprint",
                                text = blueprintSummary
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_human_design_blueprint_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Human Design Blueprint",
                            tint = CyanPulse,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Strategy: ${humanDesign.strategy} · Authority: ${humanDesign.innerAuthority}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Defined Centers: ${humanDesign.definedCenters.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenHumanDesignCode,
                    border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("open_human_design_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = VioletAura,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit & Execute Human Design Code", color = VioletAura)
                }
            }
        }

        Text(
            text = "IDENTITY ADAPTATION MODE",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompanionMode.entries.forEach { mode ->
                val selected = companionMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { companionMode = mode },
                    label = {
                        Text(
                            text = if (mode == CompanionMode.DIGITAL_TWIN) "Digital You · Mirror" else mode.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = TextSecondary,
                        selectedContainerColor = CyanDeep,
                        selectedLabelColor = CyanGlow
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_chip_${mode.name.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = avatarName,
            onValueChange = { avatarName = it.take(30) },
            label = { Text("Companion / Digital You Name") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("identity_name_input")
        )

        OutlinedTextField(
            value = identityBio,
            onValueChange = { identityBio = it.take(300) },
            label = { Text("Identity Mirror & Worldview Bio") },
            maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("identity_bio_input")
        )

        Text(
            text = "COMMUNICATION CADENCE",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            STYLE_PRESETS.forEach { preset ->
                FilterChip(
                    selected = commStyle == preset,
                    onClick = { commStyle = preset },
                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = TextSecondary,
                        selectedContainerColor = CyanDeep,
                        selectedLabelColor = CyanGlow
                    )
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "EVOLVING PERSONALITY WEIGHTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletAura
                )
                TraitSlider("Warmth", warmth) { warmth = it }
                TraitSlider("Curiosity", curiosity) { curiosity = it }
                TraitSlider("Directness", directness) { directness = it }
                TraitSlider("Humor", humor) { humor = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Steady Continuous Evolution",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Never finished: retains verified insights & auto-checkpoints every 3 evolutions",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = autoEvolve,
                        onCheckedChange = { autoEvolve = it },
                        modifier = Modifier.testTag("auto_evolve_switch")
                    )
                }
            }
        }

        Button(
            onClick = {
                onSaveIdentity(
                    identity.copy(
                        companionMode = companionMode.name,
                        avatarName = avatarName.trim().ifBlank { "Aura" },
                        identityBio = identityBio.trim(),
                        communicationStyle = commStyle.trim().ifBlank { "Warm & Direct" },
                        warmthLevel = warmth,
                        curiosityLevel = curiosity,
                        directnessLevel = directness,
                        humorLevel = humor,
                        autoEvolveMemory = autoEvolve
                    )
                )
                savedToast = true
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanPulse,
                contentColor = StudioObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_identity_button")
        ) {
            Text(
                text = if (savedToast) "Identity & Personality Saved" else "Save Identity & Personality",
                style = MaterialTheme.typography.titleSmall
            )
        }

        OutlinedButton(
            onClick = onSignOut,
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = RoseError,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = userEmail?.let { "Sign out ($it)" } ?: "Sign out",
                color = RoseError
            )
        }
    }
}

@Composable
private fun CheckpointsTabContent(
    progressionLabel: String,
    score: Long,
    nextThreshold: Long,
    checkpoints: List<EvolutionCheckpoint>,
    onCreateCheckpoint: (String) -> Unit,
    onRestoreCheckpoint: (EvolutionCheckpoint) -> Unit,
    onDeleteCheckpoint: (String) -> Unit
) {
    val context = LocalContext.current
    var checkpointLabel by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.US) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, VioletAura.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = progressionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = VioletAura
                )
                Text(
                    text = "Growth Score $score -> Next Horizon $nextThreshold (continuous & unbounded)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        OutlinedTextField(
            value = checkpointLabel,
            onValueChange = { checkpointLabel = it.take(80) },
            placeholder = { Text("Checkpoint label (optional, e.g., Post-Code-Skill Milestone)") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkpoint_label_input")
        )

        Button(
            onClick = {
                onCreateCheckpoint(checkpointLabel.trim())
                checkpointLabel = ""
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanPulse,
                contentColor = StudioObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("create_checkpoint_button")
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Evolution Checkpoint")
        }

        if (checkpoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No checkpoints saved yet. Milestones auto-save at steady intervals or tap above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(checkpoints, key = { it.id }) { cp ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cp.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = cp.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${cp.stageTitle} · Evo #${cp.evolutionCount} · ${cp.memoryCount} mem · ${cp.activeSkillCount} skills",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VioletAura
                                    )
                                    Text(
                                        text = "Traits W:${cp.warmthLevel} C:${cp.curiosityLevel} D:${cp.directnessLevel} H:${cp.humorLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    if (cp.summary.isNotBlank()) {
                                        Text(
                                            text = cp.summary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val cpText = buildString {
                                            appendLine("Checkpoint: ${cp.label}")
                                            appendLine("Stage: ${cp.stageTitle} · Evo #${cp.evolutionCount} · ${cp.memoryCount} mem · ${cp.activeSkillCount} skills")
                                            appendLine("Name: ${cp.avatarName} (${cp.companionMode}) · Style: ${cp.communicationStyle}")
                                            appendLine("Traits: W=${cp.warmthLevel}, C=${cp.curiosityLevel}, D=${cp.directnessLevel}, H=${cp.humorLevel}")
                                            if (cp.summary.isNotBlank()) append("Summary: ${cp.summary}")
                                        }
                                        DataExportHelper.copyToClipboard(context, "Checkpoint", cpText)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_checkpoint_${cp.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy checkpoint",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TextButton(
                                    onClick = { onRestoreCheckpoint(cp) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = "Restore checkpoint traits",
                                        tint = CyanPulse,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore Snapshot", color = CyanPulse)
                                }
                                IconButton(
                                    onClick = { onDeleteCheckpoint(cp.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete checkpoint",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TraitSlider(
    label: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("$value / 100", style = MaterialTheme.typography.labelMedium, color = CyanPulse)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = CyanPulse,
                activeTrackColor = CyanPulse
            )
        )
    }
}

@Composable
private fun MemoryTabContent(
    memories: List<RetainedMemory>,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    val context = LocalContext.current
    var newFact by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MemoryCategory.PREFERENCE) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Train explicit memories or inspect insights your companion self-evolved without circular duplicates.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        OutlinedTextField(
            value = newFact,
            onValueChange = { newFact = it.take(280) },
            placeholder = { Text("e.g., I'm a product builder who prefers direct morning briefs") },
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("train_memory_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MemoryCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = TextSecondary,
                        selectedContainerColor = CyanDeep,
                        selectedLabelColor = CyanGlow
                    )
                )
            }
        }

        Button(
            onClick = {
                val trimmed = newFact.trim()
                if (trimmed.isNotEmpty()) {
                    onAddMemory(trimmed, selectedCategory)
                    newFact = ""
                }
            },
            enabled = newFact.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanPulse,
                contentColor = StudioObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_memory_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Train Memory")
        }

        if (memories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No retained memories yet. Train one above or chat to self-evolve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(memories, key = { it.id }) { mem ->
                    val isEvolved = MemorySource.safeValueOf(mem.source) == MemorySource.EVOLVED
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isEvolved) VioletAura.copy(alpha = 0.5f) else StudioOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isEvolved) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = VioletAura,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = "${MemoryCategory.safeValueOf(mem.category).label.uppercase()} · ${MemorySource.safeValueOf(mem.source).label.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isEvolved) VioletAura else CyanPulse,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                SelectionContainer {
                                    Text(
                                        text = mem.fact,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    DataExportHelper.copyToClipboard(context, "Memory", mem.fact)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_memory_${mem.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy memory",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(mem.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete memory",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillsTabContent(
    skills: List<CustomSkill>,
    onAddSkill: (String, String, SkillCategory) -> Unit,
    onToggleSkill: (String, Boolean) -> Unit,
    onDeleteSkill: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SkillCategory.PRODUCTIVITY) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Equip modular skills to extend what your Digital You or Companion can do.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(60) },
            placeholder = { Text("Skill name (e.g., Socratic Decision Coach)") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("skill_title_input")
        )

        OutlinedTextField(
            value = instruction,
            onValueChange = { instruction = it.take(400) },
            placeholder = { Text("Instruction (e.g., Challenge assumptions gently with 1 sharp follow-up question)") },
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPulse,
                unfocusedBorderColor = StudioOutline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("skill_instruction_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SkillCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceElevated,
                        labelColor = TextSecondary,
                        selectedContainerColor = CyanDeep,
                        selectedLabelColor = CyanGlow
                    )
                )
            }
        }

        Button(
            onClick = {
                val safeTitle = title.trim()
                val safeInst = instruction.trim()
                if (safeTitle.isNotEmpty() && safeInst.isNotEmpty()) {
                    onAddSkill(safeTitle, safeInst, category)
                    title = ""
                    instruction = ""
                }
            },
            enabled = title.isNotBlank() && instruction.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanPulse,
                contentColor = StudioObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_skill_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Custom Skill")
        }

        if (skills.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No custom skills added yet. Create one above to equip it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 230.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(skills, key = { it.id }) { skill ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (skill.active) EmeraldReady.copy(alpha = 0.55f) else StudioOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SelectionContainer {
                                    Column {
                                        Text(
                                            text = "${skill.title} · ${SkillCategory.safeValueOf(skill.category).label}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (skill.active) EmeraldReady else TextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = skill.instruction,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    DataExportHelper.copyToClipboard(
                                        context = context,
                                        label = "Skill",
                                        text = "${skill.title} (${SkillCategory.safeValueOf(skill.category).label}): ${skill.instruction}"
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_skill_${skill.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy skill",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Switch(
                                checked = skill.active,
                                onCheckedChange = { onToggleSkill(skill.id, it) }
                            )
                            IconButton(
                                onClick = { onDeleteSkill(skill.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete skill",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
