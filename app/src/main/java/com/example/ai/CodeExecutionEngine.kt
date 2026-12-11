package com.example.ai

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.WebView
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.CodeExecutionResultPart
import com.google.firebase.ai.type.ExecutableCodePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

private const val CODE_TAG = "CodeExecutionEngine"
private const val PRIMARY_CODE_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_CODE_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_CODE_TIMEOUT_MS = 25_000L
private const val FALLBACK_CODE_TIMEOUT_MS = 35_000L
private const val LOCAL_JS_TIMEOUT_MS = 3_000L

enum class CodeRuntimeMode(val label: String) {
    LOCAL_JS("Local JS Sandbox"),
    CLOUD_PYTHON("Cloud Python (Gemini)")
}

data class CodeRunResult(
    val language: String,
    val code: String,
    val stdout: String,
    val returnValue: String,
    val outcome: String,
    val succeeded: Boolean,
    val explanation: String = "",
    val elapsedMs: Long = 0L
)

/**
 * Dual real code execution engine:
 * 1) Cloud Python Sandbox via Firebase AI Logic `Tool.codeExecution()` (returns actual ExecutableCodePart & CodeExecutionResultPart).
 * 2) Local On-Device JavaScript Sandbox via an isolated offscreen WebView (zero DCL, zero network, strict timeout).
 */
class CodeExecutionEngine(private val appContext: Context) {

    private val pythonPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_CODE_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(Tool.codeExecution()),
            systemInstruction = content {
                text(
                    "You are a strictly truthful coding assistant. " +
                        "Always use the code_execution tool to run Python code and observe the exact real output. " +
                        "Never fabricate or guess execution results."
                )
            }
        )
    }

    private val pythonFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_CODE_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            tools = listOf(Tool.codeExecution()),
            systemInstruction = content {
                text(
                    "You are a strictly truthful coding assistant. " +
                        "Always use the code_execution tool to run Python code and observe the exact real output."
                )
            }
        )
    }

    private val jsCodeGenSchema = Schema.obj(
        properties = mapOf(
            "code" to Schema.string(description = "Clean, self-contained ES6 JavaScript code using console.log() for output and optional return value. Must avoid infinite loops."),
            "summary" to Schema.string(description = "1-sentence honest description of what the JavaScript code computes.")
        )
    )

    private val jsWriterPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_CODE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = jsCodeGenSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val jsWriterFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_CODE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = jsCodeGenSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                "unavailable" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_CODE_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(CODE_TAG, "Primary code model timed out; failing over to $FALLBACK_CODE_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(CODE_TAG, "Primary code model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_CODE_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Generates and runs real Python code in Gemini's cloud code_execution sandbox.
     */
    suspend fun executePythonTask(promptOrCode: String, isRawPythonCode: Boolean): CodeRunResult {
        val started = System.currentTimeMillis()
        val prompt = if (isRawPythonCode) {
            "Execute this exact Python code using your code execution tool and return the exact output without altering or fabricating results:\n```python\n$promptOrCode\n```"
        } else {
            "Write and execute Python code using your code execution tool to solve this task accurately. Report only verified execution results:\n$promptOrCode"
        }

        val response = runWithFallback(pythonPrimaryModel, pythonFallbackModel) { model ->
            model.generateContent(prompt)
        }

        val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
        val textParts = StringBuilder()
        val executedCode = StringBuilder()
        val resultOutputs = StringBuilder()
        var lastOutcome = "UNKNOWN"
        var hasExecution = false

        for (part in parts) {
            when (part) {
                is TextPart -> {
                    if (part.text.isNotBlank()) {
                        if (textParts.isNotEmpty()) textParts.append('\n')
                        textParts.append(part.text.trim())
                    }
                }
                is ExecutableCodePart -> {
                    if (executedCode.isNotEmpty()) executedCode.append("\n\n")
                    executedCode.append(part.code.trim())
                }
                is CodeExecutionResultPart -> {
                    hasExecution = true
                    lastOutcome = part.outcome
                    val out = part.output?.trim().orEmpty()
                    if (out.isNotEmpty()) {
                        if (resultOutputs.isNotEmpty()) resultOutputs.append('\n')
                        resultOutputs.append(out)
                    }
                }
            }
        }

        val elapsed = System.currentTimeMillis() - started
        val ok = hasExecution && lastOutcome.contains("OK", ignoreCase = true)
        return CodeRunResult(
            language = "Python",
            code = executedCode.toString().ifBlank { if (isRawPythonCode) promptOrCode else "" },
            stdout = resultOutputs.toString().ifBlank {
                if (hasExecution) "(No stdout emitted)" else "Code execution tool was not invoked by model."
            },
            returnValue = "",
            outcome = if (hasExecution) lastOutcome else "NOT_EXECUTED",
            succeeded = ok,
            explanation = textParts.toString(),
            elapsedMs = elapsed
        )
    }

    /**
     * Generates JavaScript code via Gemini structured JSON and then executes it locally on-device.
     */
    suspend fun generateAndRunLocalJavaScript(taskPrompt: String): CodeRunResult {
        val jsonText = runWithFallback(jsWriterPrimaryModel, jsWriterFallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Write clean, bounded, side-effect-free JavaScript (ES6) for this task:\n$taskPrompt\n" +
                    "Use console.log(...) to print clear results and avoid infinite loops."
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val parsed = JSONObject(jsonText)
        val generatedCode = parsed.getString("code")
        val summary = parsed.optString("summary", "")
        val execResult = runLocalJavaScript(generatedCode)
        return execResult.copy(explanation = summary)
    }

    /**
     * Executes JavaScript locally inside an isolated, network-free WebView sandbox.
     * No external .dex/.jar/.so loading; captures console output, return value, and errors verbatim.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun runLocalJavaScript(sourceCode: String): CodeRunResult {
        val started = System.currentTimeMillis()
        val encodedSource = JSONObject.quote(sourceCode)
        val harnessJs = """
            (function() {
                var __logs = [];
                var __push = function(prefix, args) {
                    try {
                        var parts = [];
                        for (var i = 0; i < args.length; i++) {
                            var v = args[i];
                            parts.push(typeof v === 'object' ? JSON.stringify(v) : String(v));
                        }
                        __logs.push(prefix + parts.join(' '));
                    } catch (e) {
                        __logs.push(prefix + '[unserializable]');
                    }
                };
                var console = {
                    log: function() { __push('', arguments); },
                    info: function() { __push('', arguments); },
                    warn: function() { __push('[warn] ', arguments); },
                    error: function() { __push('[error] ', arguments); }
                };
                try {
                    var __fn = new Function('console', $encodedSource);
                    var __ret = __fn(console);
                    var __retStr = '';
                    if (__ret !== undefined) {
                        __retStr = (typeof __ret === 'object') ? JSON.stringify(__ret, null, 2) : String(__ret);
                    }
                    return JSON.stringify({
                        ok: true,
                        logs: __logs,
                        returnValue: __retStr,
                        error: ''
                    });
                } catch (err) {
                    return JSON.stringify({
                        ok: false,
                        logs: __logs,
                        returnValue: '',
                        error: String(err && err.stack ? err.stack : err)
                    });
                }
            })();
        """.trimIndent()

        return try {
            val rawJson = withTimeout(LOCAL_JS_TIMEOUT_MS) {
                withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine<String> { cont ->
                        val webView = WebView(appContext.applicationContext).apply {
                            settings.javaScriptEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.domStorageEnabled = false
                            settings.databaseEnabled = false
                            loadDataWithBaseURL(null, "<!doctype html><html><body></body></html>", "text/html", "UTF-8", null)
                        }
                        cont.invokeOnCancellation {
                            webView.stopLoading()
                            webView.destroy()
                        }
                        webView.evaluateJavascript(harnessJs) { rawResult ->
                            webView.destroy()
                            if (cont.isActive) {
                                cont.resume(rawResult ?: "{}")
                            }
                        }
                    }
                }
            }

            val unwrapped = if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
                JSONObject("{\"v\":$rawJson}").getString("v")
            } else {
                rawJson
            }
            val obj = JSONObject(unwrapped)
            val ok = obj.optBoolean("ok", false)
            val logsArray = obj.optJSONArray("logs") ?: JSONArray()
            val logs = (0 until logsArray.length()).joinToString("\n") { logsArray.getString(it) }
            val retVal = obj.optString("returnValue", "")
            val err = obj.optString("error", "")
            val elapsed = System.currentTimeMillis() - started

            CodeRunResult(
                language = "JavaScript",
                code = sourceCode,
                stdout = if (ok) {
                    logs.ifBlank { if (retVal.isBlank()) "(Executed with no output)" else "" }
                } else {
                    listOf(logs, err).filter { it.isNotBlank() }.joinToString("\n")
                },
                returnValue = retVal,
                outcome = if (ok) "OUTCOME_OK" else "RUNTIME_ERROR",
                succeeded = ok,
                elapsedMs = elapsed
            )
        } catch (e: TimeoutCancellationException) {
            CodeRunResult(
                language = "JavaScript",
                code = sourceCode,
                stdout = "Execution aborted after ${LOCAL_JS_TIMEOUT_MS}ms (anti-loop timeout guard).",
                returnValue = "",
                outcome = "TIMEOUT_GUARD",
                succeeded = false,
                elapsedMs = System.currentTimeMillis() - started
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CodeRunResult(
                language = "JavaScript",
                code = sourceCode,
                stdout = e.localizedMessage ?: "Sandbox execution failed.",
                returnValue = "",
                outcome = "ERROR",
                succeeded = false,
                elapsedMs = System.currentTimeMillis() - started
            )
        }
    }
}
