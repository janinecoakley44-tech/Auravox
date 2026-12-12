package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.ai.HumanDesignCodeEngine
import com.example.model.ChatMessage
import com.example.model.PipelineEventLog
import com.example.ui.DigitalHumanUiState
import com.example.ui.components.CodeLabUiState
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DataExportHelper {

    fun copyToClipboard(
        context: Context,
        label: String,
        text: String,
        showToast: Boolean = true
    ): Boolean {
        if (text.isBlank()) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        if (showToast) {
            Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
        }
        return true
    }

    fun shareTextExport(
        context: Context,
        subject: String,
        text: String
    ) {
        if (text.isBlank()) return
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Retrieve & Export AuraVox Data").apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun buildTranscriptText(
        messages: List<ChatMessage>,
        assistantLabel: String
    ): String {
        if (messages.isEmpty()) return "No messages in current session."
        return messages.joinToString("\n\n") { msg ->
            val speaker = if (msg.isUser) "YOU" else assistantLabel
            "$speaker:\n${msg.text.ifBlank { "(Empty)" }}"
        }
    }

    fun buildLogsText(eventLogs: List<PipelineEventLog>): String {
        if (eventLogs.isEmpty()) return "No pipeline logs recorded yet."
        return eventLogs.joinToString("\n") { log ->
            "[${log.timestampLabel}] ${log.eventType.uppercase()}: ${log.jsonPayload}"
        }
    }

    fun buildFullAppDataJson(
        uiState: DigitalHumanUiState,
        codeLabState: CodeLabUiState,
        userEmail: String?
    ): String {
        val activeSkills = uiState.skills.count { it.active }
        val progression = computeEvolutionProgression(
            evolutionCount = uiState.identity.evolutionCount,
            memoryCount = uiState.memories.size,
            activeSkillCount = activeSkills
        )
        val hdEngine = HumanDesignCodeEngine()
        val hdJsCode = hdEngine.serializeToExecutableCode(
            identity = uiState.identity,
            humanDesign = uiState.humanDesign,
            appearance = uiState.appearance,
            renderMode = uiState.renderMode,
            cameraMotion = uiState.cameraMotion,
            speechRate = uiState.speechRate
        )
        val exportedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date())

        val root = JSONObject()
        root.put("app", "AuraVox")
        root.put("exportedAt", exportedAt)
        root.put("accountEmail", userEmail ?: "")

        root.put(
            "identity",
            JSONObject().apply {
                put("companionMode", uiState.identity.companionMode)
                put("avatarName", uiState.identity.avatarName)
                put("identityBio", uiState.identity.identityBio)
                put("communicationStyle", uiState.identity.communicationStyle)
                put("warmthLevel", uiState.identity.warmthLevel)
                put("curiosityLevel", uiState.identity.curiosityLevel)
                put("directnessLevel", uiState.identity.directnessLevel)
                put("humorLevel", uiState.identity.humorLevel)
                put("autoEvolveMemory", uiState.identity.autoEvolveMemory)
                put("evolutionCount", uiState.identity.evolutionCount)
                put("growthStage", progression.stageTitle)
                put("growthScore", progression.score)
                put("nextThreshold", progression.nextThreshold)
            }
        )

        root.put(
            "humanDesign",
            JSONObject().apply {
                put("energyType", uiState.humanDesign.energyType)
                put("strategy", uiState.humanDesign.strategy)
                put("innerAuthority", uiState.humanDesign.innerAuthority)
                put("profileLine", uiState.humanDesign.profileLine)
                put("definedCenters", JSONArray(uiState.humanDesign.definedCenters))
                put("signatureTheme", uiState.humanDesign.signatureTheme)
                put("designNotes", uiState.humanDesign.designNotes)
                put("executableJsCode", hdJsCode)
            }
        )

        root.put(
            "viduRig",
            JSONObject().apply {
                put("personaId", uiState.selectedPersona.id)
                put("personaName", uiState.selectedPersona.name)
                put("renderMode", uiState.renderMode.name)
                put("cameraMotion", uiState.cameraMotion.name)
                put("hairStyle", uiState.appearance.hairStyle.name)
                put("hasGlasses", uiState.appearance.hasGlasses)
                put(
                    "rimLightHex",
                    "#" + (uiState.appearance.rimLightHex and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()
                )
                put("speechRate", uiState.speechRate.toDouble())
                put("soulShieldEnabled", uiState.soulShieldEnabled)
            }
        )

        val memArray = JSONArray()
        uiState.memories.forEach { mem ->
            memArray.put(
                JSONObject().apply {
                    put("id", mem.id)
                    put("category", mem.category)
                    put("source", mem.source)
                    put("confidence", mem.confidence)
                    put("fact", mem.fact)
                }
            )
        }
        root.put("memories", memArray)

        val skillArray = JSONArray()
        uiState.skills.forEach { skill ->
            skillArray.put(
                JSONObject().apply {
                    put("id", skill.id)
                    put("title", skill.title)
                    put("category", skill.category)
                    put("active", skill.active)
                    put("instruction", skill.instruction)
                }
            )
        }
        root.put("skills", skillArray)

        val cpArray = JSONArray()
        uiState.checkpoints.forEach { cp ->
            cpArray.put(
                JSONObject().apply {
                    put("id", cp.id)
                    put("label", cp.label)
                    put("stageTitle", cp.stageTitle)
                    put("evolutionCount", cp.evolutionCount)
                    put("memoryCount", cp.memoryCount)
                    put("activeSkillCount", cp.activeSkillCount)
                    put("companionMode", cp.companionMode)
                    put("avatarName", cp.avatarName)
                    put("communicationStyle", cp.communicationStyle)
                    put("warmthLevel", cp.warmthLevel)
                    put("curiosityLevel", cp.curiosityLevel)
                    put("directnessLevel", cp.directnessLevel)
                    put("humorLevel", cp.humorLevel)
                    put("summary", cp.summary)
                }
            )
        }
        root.put("checkpoints", cpArray)

        val msgArray = JSONArray()
        uiState.messages.forEach { msg ->
            msgArray.put(
                JSONObject().apply {
                    put("speaker", if (msg.isUser) "user" else uiState.appearance.displayName)
                    put("text", msg.text)
                }
            )
        }
        root.put("conversationTranscript", msgArray)

        root.put(
            "codeLab",
            JSONObject().apply {
                put("runtimeMode", codeLabState.runtimeMode.name)
                put("taskPrompt", codeLabState.taskPrompt)
                put("sourceCode", codeLabState.sourceCode)
                put("appliedSummary", codeLabState.appliedSummary ?: "")
                codeLabState.lastResult?.let { res ->
                    put(
                        "lastResult",
                        JSONObject().apply {
                            put("language", res.language)
                            put("outcome", res.outcome)
                            put("succeeded", res.succeeded)
                            put("elapsedMs", res.elapsedMs)
                            put("explanation", res.explanation)
                            put("stdout", res.stdout)
                            put("returnValue", res.returnValue)
                        }
                    )
                }
            }
        )

        val logArray = JSONArray()
        uiState.eventLogs.forEach { log ->
            logArray.put(
                JSONObject().apply {
                    put("timestamp", log.timestampLabel)
                    put("eventType", log.eventType)
                    put("payload", log.jsonPayload)
                }
            )
        }
        root.put("pipelineEventLogs", logArray)

        return root.toString(2)
    }

    fun buildFullAppDataReport(
        uiState: DigitalHumanUiState,
        codeLabState: CodeLabUiState,
        userEmail: String?
    ): String {
        val activeSkills = uiState.skills.count { it.active }
        val progression = computeEvolutionProgression(
            evolutionCount = uiState.identity.evolutionCount,
            memoryCount = uiState.memories.size,
            activeSkillCount = activeSkills
        )
        val hdEngine = HumanDesignCodeEngine()
        val hdJsCode = hdEngine.serializeToExecutableCode(
            identity = uiState.identity,
            humanDesign = uiState.humanDesign,
            appearance = uiState.appearance,
            renderMode = uiState.renderMode,
            cameraMotion = uiState.cameraMotion,
            speechRate = uiState.speechRate
        )
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        return buildString {
            appendLine("=== AURAVOX DATA RETRIEVAL REPORT ===")
            appendLine("Exported: $dateStr")
            if (!userEmail.isNullOrBlank()) appendLine("Account: $userEmail")
            appendLine()

            appendLine("## 1. COMPANION IDENTITY & EVOLUTION")
            appendLine("Name: ${uiState.identity.avatarName} (${CompanionMode.safeValueOf(uiState.identity.companionMode).label})")
            appendLine("Bio: ${uiState.identity.identityBio}")
            appendLine("Style: ${uiState.identity.communicationStyle}")
            appendLine("Traits: Warmth=${uiState.identity.warmthLevel}, Curiosity=${uiState.identity.curiosityLevel}, Directness=${uiState.identity.directnessLevel}, Humor=${uiState.identity.humorLevel}")
            appendLine("Stage: ${progression.stageTitle} | Evolutions=${uiState.identity.evolutionCount} | Score=${progression.score}/${progression.nextThreshold}")
            appendLine()

            appendLine("## 2. HUMAN DESIGN BLUEPRINT & CODE")
            appendLine("Type: ${uiState.humanDesign.energyType} (${uiState.humanDesign.profileLine})")
            appendLine("Strategy: ${uiState.humanDesign.strategy} | Authority: ${uiState.humanDesign.innerAuthority}")
            appendLine("Defined Centers: ${uiState.humanDesign.definedCenters.joinToString(", ")}")
            appendLine("Signature: ${uiState.humanDesign.signatureTheme}")
            appendLine("Notes: ${uiState.humanDesign.designNotes}")
            appendLine("Executable JS Code:")
            appendLine(hdJsCode)
            appendLine()

            appendLine("## 3. RETAINED MEMORIES (${uiState.memories.size})")
            if (uiState.memories.isEmpty()) {
                appendLine("(None saved)")
            } else {
                uiState.memories.forEachIndexed { idx, mem ->
                    appendLine("${idx + 1}. [${MemoryCategory.safeValueOf(mem.category).label} · ${MemorySource.safeValueOf(mem.source).label}] ${mem.fact}")
                }
            }
            appendLine()

            appendLine("## 4. CUSTOM SKILLS (${uiState.skills.size})")
            if (uiState.skills.isEmpty()) {
                appendLine("(None saved)")
            } else {
                uiState.skills.forEachIndexed { idx, skill ->
                    val status = if (skill.active) "ACTIVE" else "PAUSED"
                    appendLine("${idx + 1}. [$status · ${SkillCategory.safeValueOf(skill.category).label}] ${skill.title}: ${skill.instruction}")
                }
            }
            appendLine()

            appendLine("## 5. EVOLUTION CHECKPOINTS (${uiState.checkpoints.size})")
            if (uiState.checkpoints.isEmpty()) {
                appendLine("(None saved)")
            } else {
                uiState.checkpoints.forEachIndexed { idx, cp ->
                    appendLine("${idx + 1}. ${cp.label} (${cp.stageTitle}, Evo #${cp.evolutionCount}) — ${cp.summary}")
                }
            }
            appendLine()

            appendLine("## 6. CONVERSATION TRANSCRIPT (${uiState.messages.size})")
            appendLine(buildTranscriptText(uiState.messages, uiState.appearance.displayName.uppercase()))
            appendLine()

            appendLine("## 7. CODE LAB STATE")
            appendLine("Runtime: ${codeLabState.runtimeMode.label}")
            if (codeLabState.taskPrompt.isNotBlank()) appendLine("Prompt: ${codeLabState.taskPrompt}")
            appendLine("Editor Source:")
            appendLine(codeLabState.sourceCode)
            codeLabState.lastResult?.let { res ->
                appendLine("Last Execution (${res.language} · ${res.outcome} · ${res.elapsedMs}ms):")
                if (res.stdout.isNotBlank()) appendLine(res.stdout)
                if (res.returnValue.isNotBlank()) appendLine("=> ${res.returnValue}")
            }
        }
    }
}
