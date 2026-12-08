package com.devforge.app.ui.tools.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.ai.McpInvocationResult
import com.devforge.app.core.ai.McpToolBridge
import com.devforge.app.core.ai.McpToolDescriptor
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.repository.DevForgeRepository
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.google.mediapipe.tasks.genai.llminference.ProgressListener
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutionException
import javax.inject.Inject

enum class CopilotPreset(
    val label: String,
    val systemHint: String,
    val samplePrompt: String
) {
    REGEX(
        label = "Regex",
        systemHint = "Generate a concise regular expression and explain each capture group briefly.",
        samplePrompt = "Write a regex to match ISO-8601 UTC timestamps and extract date, time, and offset."
    ),
    STACKTRACE(
        label = "Stack Trace",
        systemHint = "Analyze this stack trace, identify the root cause, and provide a concrete Kotlin/Java fix.",
        samplePrompt = "java.lang.IllegalStateException: Cannot perform this action after onSaveInstanceState"
    ),
    SQL_OPT(
        label = "Optimize SQL",
        systemHint = "Optimize this SQLite query, suggest composite indexes, and explain any full-table scans.",
        samplePrompt = "SELECT * FROM logs WHERE level = 'ERROR' AND created_at > 1700000000 ORDER BY created_at DESC;"
    ),
    CODE_REVIEW(
        label = "Code Audit",
        systemHint = "Review this snippet for concurrency bugs, security flaws, or memory leaks.",
        samplePrompt = "Inspect the attached payload for potential issues."
    )
}

data class LocalAiCopilotUiState(
    val modelName: String? = null,
    val modelPath: String? = null,
    val modelSizeMb: Long = 0L,
    val isImportingModel: Boolean = false,
    val importProgressText: String = "",
    val isInitializingEngine: Boolean = false,
    val isEngineReady: Boolean = false,
    val mcpAgentMode: Boolean = true,
    val availableMcpTools: List<McpToolDescriptor> = McpToolBridge.TOOL_CATALOG,
    val mcpToolTrace: List<McpInvocationResult> = emptyList(),
    val useGpuBackend: Boolean = true,
    val activeBackendLabel: String = "AUTO",
    val maxTokens: Int = 1024,
    val temperature: Float = 0.4f,
    val selectedPreset: CopilotPreset = CopilotPreset.REGEX,
    val promptText: String = McpToolBridge.TOOL_CATALOG[1].sampleCallJson,
    val isGenerating: Boolean = false,
    val outputText: String = "",
    val metricsLabel: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class LocalAiCopilotViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DevForgeRepository,
    val toolPipeEngine: ToolPipeEngine,
    private val mcpToolBridge: McpToolBridge
) : ViewModel() {

    private val _uiState = MutableStateFlow(LocalAiCopilotUiState())
    val uiState: StateFlow<LocalAiCopilotUiState> = _uiState.asStateFlow()

    private var llmInference: LlmInference? = null
    @Volatile
    private var activeSession: LlmInferenceSession? = null
    private var generationStartMs: Long = 0L

    init {
        repository.getLocalModelPath()?.let { (path, name) ->
            val file = File(path)
            if (file.exists() && file.length() > 0L) {
                _uiState.update {
                    it.copy(
                        modelPath = path,
                        modelName = name,
                        modelSizeMb = file.length() / (1024L * 1024L)
                    )
                }
            } else {
                repository.clearLocalModelPath()
            }
        }

        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.LOCAL_AI_COPILOT)
        if (staged != null) {
            applyPipePayload(staged)
        }

        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { state ->
            state.copy(
                promptText = "${state.selectedPreset.systemHint}\n\nInput:\n${payload.data}",
                error = null
            )
        }
    }

    fun selectPreset(preset: CopilotPreset) {
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                promptText = preset.samplePrompt,
                error = null
            )
        }
    }

    fun setPromptText(text: String) {
        _uiState.update { it.copy(promptText = text, error = null) }
    }

    fun setMcpAgentMode(enabled: Boolean) {
        _uiState.update { it.copy(mcpAgentMode = enabled, error = null) }
    }

    fun loadMcpSampleCall(descriptor: McpToolDescriptor) {
        _uiState.update {
            it.copy(
                mcpAgentMode = true,
                promptText = descriptor.sampleCallJson,
                error = null
            )
        }
    }

    fun setUseGpuBackend(useGpu: Boolean) {
        if (_uiState.value.useGpuBackend != useGpu) {
            releaseEngine()
            _uiState.update { it.copy(useGpuBackend = useGpu, isEngineReady = false) }
        }
    }

    fun setMaxTokens(tokens: Int) {
        if (_uiState.value.maxTokens != tokens) {
            releaseEngine()
            _uiState.update { it.copy(maxTokens = tokens, isEngineReady = false) }
        }
    }

    fun importModelUri(uri: Uri) {
        if (_uiState.value.isImportingModel || _uiState.value.isGenerating) return
        _uiState.update {
            it.copy(
                isImportingModel = true,
                importProgressText = "Preparing local model import...",
                error = null
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = resolveDisplayName(uri)
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .ifBlank { "local_llm_model.task" }
                    val lower = displayName.lowercase()
                    require(
                        lower.endsWith(".task") ||
                            lower.endsWith(".bin") ||
                            lower.endsWith(".litertlm") ||
                            lower.endsWith(".tflite")
                    ) {
                        "Select a MediaPipe LLM file (.task, .bin, or .litertlm)"
                    }

                    val modelsDir = File(context.filesDir, "local_models").apply { mkdirs() }
                    modelsDir.listFiles()?.forEach { oldFile ->
                        if (oldFile.name != displayName) oldFile.delete()
                    }
                    val destFile = File(modelsDir, displayName)
                    val inputStream = context.contentResolver.openInputStream(uri)
                        ?: error("Unable to open selected model file")

                    var copiedBytes = 0L
                    inputStream.use { input ->
                        FileOutputStream(destFile).use { output ->
                            val buffer = ByteArray(1024 * 256)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                copiedBytes += bytesRead
                                val mb = copiedBytes / (1024L * 1024L)
                                _uiState.update {
                                    it.copy(importProgressText = "Importing $displayName ($mb MB)...")
                                }
                            }
                            output.flush()
                        }
                    }

                    Triple(destFile.absolutePath, displayName, copiedBytes / (1024L * 1024L))
                }
            }

            result.fold(
                onSuccess = { (path, name, sizeMb) ->
                    releaseEngine()
                    repository.saveLocalModelPath(path, name)
                    _uiState.update {
                        it.copy(
                            modelPath = path,
                            modelName = name,
                            modelSizeMb = sizeMb,
                            isImportingModel = false,
                            importProgressText = "",
                            isEngineReady = false,
                            error = null
                        )
                    }
                    initializeEngine()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isImportingModel = false,
                            importProgressText = "",
                            error = err.message ?: "Failed to import model file"
                        )
                    }
                }
            )
        }
    }

    fun initializeEngine() {
        val state = _uiState.value
        val path = state.modelPath
        if (path.isNullOrBlank() || !File(path).exists()) {
            _uiState.update { it.copy(error = "Pick a local .task or .bin model file first.") }
            return
        }
        if (state.isInitializingEngine) return

        _uiState.update { it.copy(isInitializingEngine = true, error = null) }
        viewModelScope.launch {
            val initResult = withContext(Dispatchers.IO) {
                releaseEngineInternal()
                val preferredBackend = if (state.useGpuBackend) {
                    LlmInference.Backend.GPU
                } else {
                    LlmInference.Backend.CPU
                }
                val gpuAttempt = runCatching {
                    val opts = buildOptions(path, state.maxTokens, preferredBackend)
                    LlmInference.createFromOptions(context, opts) to preferredBackend.name
                }
                if (gpuAttempt.isSuccess) {
                    gpuAttempt
                } else if (state.useGpuBackend) {
                    runCatching {
                        val cpuOpts = buildOptions(path, state.maxTokens, LlmInference.Backend.CPU)
                        LlmInference.createFromOptions(context, cpuOpts) to "CPU (Fallback)"
                    }
                } else {
                    gpuAttempt
                }
            }

            initResult.fold(
                onSuccess = { (engine, backendName) ->
                    llmInference = engine
                    _uiState.update {
                        it.copy(
                            isInitializingEngine = false,
                            isEngineReady = true,
                            activeBackendLabel = backendName,
                            error = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isInitializingEngine = false,
                            isEngineReady = false,
                            error = "MediaPipe init error: ${err.message ?: "Incompatible model or device backend"}"
                        )
                    }
                }
            )
        }
    }

    private fun buildOptions(
        modelPath: String,
        maxTokens: Int,
        backend: LlmInference.Backend
    ): LlmInference.LlmInferenceOptions {
        return LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelPath)
            .setMaxTokens(maxTokens)
            .setPreferredBackend(backend)
            .build()
    }

    fun generateResponse() {
        val s = _uiState.value
        val prompt = s.promptText.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(error = "Enter a prompt, @tool invocation, or piped payload first.") }
            return
        }
        if (s.isGenerating) return

        val engine = llmInference
        val engineAvailable = engine != null && s.isEngineReady

        if (!engineAvailable && !s.mcpAgentMode) {
            _uiState.update {
                it.copy(error = "Load a local .task/.bin model or enable Agentic MCP Mode.")
            }
            return
        }

        if (!engineAvailable && s.mcpAgentMode) {
            generationStartMs = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    outputText = "",
                    mcpToolTrace = emptyList(),
                    metricsLabel = "Routing offline via MCP Host...",
                    error = null
                )
            }
            viewModelScope.launch {
                val trace = mcpToolBridge.routeOfflinePrompt(prompt)
                val elapsedMs = (System.currentTimeMillis() - generationStartMs).coerceAtLeast(1L)
                val toolSummary = "${trace.toolCalls.size} MCP tool(s) in ${elapsedMs}ms"
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        outputText = trace.synthesizedAnswer,
                        mcpToolTrace = trace.toolCalls,
                        metricsLabel = toolSummary,
                        error = null
                    )
                }
                if (trace.synthesizedAnswer.isNotBlank()) {
                    toolPipeEngine.stageOutput(
                        PipePayload(
                            data = trace.synthesizedAnswer,
                            mimeType = PipePayload.MIME_TEXT_PLAIN,
                            sourceToolId = DevToolId.LOCAL_AI_COPILOT.id
                        )
                    )
                }
            }
            return
        }

        val activeEngine = engine ?: return
        val formattedPrompt = if (s.mcpAgentMode) {
            "${mcpToolBridge.buildMcpSystemPrompt()}\n${s.selectedPreset.systemHint}\n\n$prompt"
        } else {
            "${s.selectedPreset.systemHint}\n\n$prompt"
        }

        generationStartMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                isGenerating = true,
                outputText = "",
                mcpToolTrace = emptyList(),
                metricsLabel = "Running on-device inference...",
                error = null
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            var session: LlmInferenceSession? = null
            try {
                val sessionOptions = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                    .setTemperature(s.temperature)
                    .setTopK(40)
                    .build()
                session = LlmInferenceSession.createFromOptions(activeEngine, sessionOptions)
                activeSession = session
                session.addQueryChunk(formattedPrompt)

                val progressListener = ProgressListener<String> { partialResult, done ->
                    val chunk = partialResult ?: ""
                    _uiState.update { current ->
                        val appended = current.outputText + chunk
                        val elapsedMs = (System.currentTimeMillis() - generationStartMs).coerceAtLeast(1L)
                        val metrics = if (done) {
                            val approxTokens = (appended.length / 4).coerceAtLeast(1)
                            val tps = (approxTokens * 1000.0) / elapsedMs
                            "Completed in ${elapsedMs}ms (~${"%.1f".format(tps)} tok/s)"
                        } else {
                            "Streaming tokens (${elapsedMs}ms)..."
                        }
                        current.copy(
                            outputText = appended,
                            isGenerating = !done,
                            metricsLabel = metrics
                        )
                    }
                }

                val fullOutput = session.generateResponseAsync(progressListener).get().orEmpty()
                val rawOutput = _uiState.value.outputText.ifBlank { fullOutput }
                val trace = if (s.mcpAgentMode) {
                    mcpToolBridge.processLlmResponseWithMcp(rawOutput)
                } else null
                val finalOutput = trace?.synthesizedAnswer ?: rawOutput
                val elapsedMs = (System.currentTimeMillis() - generationStartMs).coerceAtLeast(1L)
                val approxTokens = (finalOutput.length / 4).coerceAtLeast(1)
                val tps = (approxTokens * 1000.0) / elapsedMs
                val mcpSuffix = if (trace != null && trace.toolCalls.isNotEmpty()) {
                    " • ${trace.toolCalls.size} MCP call"
                } else ""

                _uiState.update {
                    it.copy(
                        outputText = finalOutput,
                        mcpToolTrace = trace?.toolCalls ?: emptyList(),
                        isGenerating = false,
                        metricsLabel = "Completed in ${elapsedMs}ms (~${"%.1f".format(tps)} tok/s)$mcpSuffix"
                    )
                }
                if (finalOutput.isNotBlank()) {
                    toolPipeEngine.stageOutput(
                        PipePayload(
                            data = finalOutput,
                            mimeType = PipePayload.MIME_TEXT_PLAIN,
                            sourceToolId = DevToolId.LOCAL_AI_COPILOT.id
                        )
                    )
                }
            } catch (err: ExecutionException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = "Inference error: ${err.cause?.message ?: err.message ?: "Execution failed"}"
                    )
                }
            } catch (err: InterruptedException) {
                Thread.currentThread().interrupt()
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = "Inference cancelled"
                    )
                }
            } catch (err: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = "Session state error: ${err.message ?: "Reinitialize model"}"
                    )
                }
            } catch (err: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = "Invalid prompt or parameters: ${err.message ?: "Check token limit"}"
                    )
                }
            } finally {
                runCatching { session?.close() }
                if (activeSession === session) {
                    activeSession = null
                }
            }
        }
    }

    fun removeLocalModel() {
        releaseEngine()
        val path = _uiState.value.modelPath
        viewModelScope.launch(Dispatchers.IO) {
            if (!path.isNullOrBlank()) {
                runCatching { File(path).delete() }
            }
            repository.clearLocalModelPath()
        }
        _uiState.update {
            it.copy(
                modelPath = null,
                modelName = null,
                modelSizeMb = 0L,
                isEngineReady = false,
                outputText = "",
                metricsLabel = "",
                error = null
            )
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val out = _uiState.value.outputText
        return if (out.isBlank()) null else PipePayload(
            data = out,
            mimeType = PipePayload.MIME_TEXT_PLAIN,
            sourceToolId = DevToolId.LOCAL_AI_COPILOT.id
        )
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx) ?: "model.task"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "model.task"
    }

    private fun releaseEngine() {
        viewModelScope.launch(Dispatchers.IO) {
            releaseEngineInternal()
        }
    }

    private fun releaseEngineInternal() {
        runCatching { activeSession?.cancelGenerateResponseAsync() }
        runCatching { activeSession?.close() }
        activeSession = null
        runCatching { llmInference?.close() }
        llmInference = null
    }

    override fun onCleared() {
        super.onCleared()
        releaseEngineInternal()
    }
}
