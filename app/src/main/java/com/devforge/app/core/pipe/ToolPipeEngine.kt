package com.devforge.app.core.pipe

import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reactive Unix-style in-memory payload bus connecting all 26 developer tools.
 * Tracks the active staged [PipePayload], bounded execution history, per-tool staged inputs,
 * macro workflow step recording, and first-run sample pipeline presets.
 */
@Singleton
class ToolPipeEngine @Inject constructor() {

    private val _activePayload = MutableStateFlow<PipePayload?>(null)
    val activePayload: StateFlow<PipePayload?> = _activePayload.asStateFlow()

    private val _pipeHistory = MutableStateFlow<List<PipePayload>>(emptyList())
    val pipeHistory: StateFlow<List<PipePayload>> = _pipeHistory.asStateFlow()

    private val _isRecordingMacro = MutableStateFlow(false)
    val isRecordingMacro: StateFlow<Boolean> = _isRecordingMacro.asStateFlow()

    private val _recordedToolChain = MutableStateFlow<List<DevToolId>>(emptyList())
    val recordedToolChain: StateFlow<List<DevToolId>> = _recordedToolChain.asStateFlow()

    private val stagedPayloads = ConcurrentHashMap<String, PipePayload>()

    /** Publishes [payload] onto the global bus and prepends it to the 16-entry history ring. */
    fun stageOutput(payload: PipePayload) {
        if (payload.data.isBlank()) return
        _activePayload.value = payload
        _pipeHistory.update { current ->
            (listOf(payload) + current).take(16)
        }
    }

    /** Routes [payload] to [targetTool], stages it globally, and appends to active macro recording. */
    fun dispatchPipe(targetTool: DevToolId, payload: PipePayload) {
        stageOutput(payload)
        stagedPayloads[targetTool.id] = payload
        if (_isRecordingMacro.value) {
            _recordedToolChain.update { chain ->
                val sourceTool = DevToolId.fromId(payload.sourceToolId)
                val updated = chain.toMutableList()
                if (updated.isEmpty() && sourceTool != null) {
                    updated.add(sourceTool)
                }
                if (updated.lastOrNull() != targetTool) {
                    updated.add(targetTool)
                }
                updated
            }
        }
    }

    /** Stages a compact raw JSON telemetry payload so first-time users can test cross-tool piping immediately. */
    fun stageSamplePipelinePreset(): PipePayload {
        val sample = PipePayload(
            data = SAMPLE_RAW_JSON,
            mimeType = PipePayload.MIME_JSON,
            sourceToolId = "sample_preset"
        )
        stageOutput(sample)
        return sample
    }

    /** Returns the ready-to-run Sample Pipeline workflow (Raw JSON -> Pretty JSON -> Typed Kotlin Model). */
    fun samplePipelineWorkflow(): MacroWorkflow = MacroWorkflow(
        id = 0L,
        name = "Sample: Raw JSON -> Pretty JSON -> Typed Model",
        description = "Format compact API JSON and generate a Kotlin @Serializable model",
        steps = listOf(
            MacroStep(toolId = DevToolId.JSON_YAML_FORMATTER.id, operation = "pretty"),
            MacroStep(toolId = DevToolId.JSON_TO_CODE.id, operation = "kotlin")
        ),
        isFavorite = false
    )

    /** Begins capturing dispatched tool hops into [recordedToolChain], seeded by [initialTool]. */
    fun startRecordingChain(initialTool: DevToolId? = null) {
        _recordedToolChain.value = if (initialTool != null) listOf(initialTool) else emptyList()
        _isRecordingMacro.value = true
    }

    fun stopRecordingChain() {
        _isRecordingMacro.value = false
    }

    fun clearRecordedChain() {
        _recordedToolChain.value = emptyList()
    }

    /** Pops and returns any payload explicitly routed to [toolId]. */
    fun consumeStagedPayload(toolId: DevToolId): PipePayload? {
        return stagedPayloads.remove(toolId.id)
    }

    fun peekStagedPayload(toolId: DevToolId): PipePayload? {
        return stagedPayloads[toolId.id] ?: _activePayload.value
    }

    fun clearActivePipe() {
        _activePayload.value = null
    }

    /** Orders implemented destination tools with MIME-compatible targets prioritized first. */
    fun compatibleTargets(sourcePayload: PipePayload, excludeTool: DevToolId? = null): List<DevToolId> {
        val implemented = DevToolId.entries.filter { it.isImplemented && it != excludeTool }
        val exact = implemented.filter { sourcePayload.mimeType in it.acceptedMimeTypes }
        val fallback = implemented.filter { it !in exact }
        return exact + fallback
    }

    /** Serializes the active recorded chain into a shareable `devforge://pipe?recipe=...` deep link. */
    fun exportRecordedChainDeepLink(name: String = "Recorded Pipe"): String? {
        val chain = _recordedToolChain.value
        if (chain.isEmpty()) return null
        val recipe = PipeRecipe(
            name = name.ifBlank { "Recorded Pipe" },
            description = chain.joinToString(" -> ") { it.title },
            steps = chain.map { MacroStep(toolId = it.id) }
        )
        return PipeRecipeCodec.encodeToDeepLink(recipe)
    }

    /** Decodes a shared `devforge://pipe?recipe=...` deep link or QR JSON recipe. */
    fun decodeRecipe(rawInput: String): Result<PipeRecipe> = PipeRecipeCodec.decode(rawInput)

    companion object {
        const val SAMPLE_RAW_JSON =
            "{\"service\":\"devforge-edge\",\"version\":\"1.1.0\",\"healthy\":true,\"latencyMs\":14,\"nodes\":[\"ap-south-1\",\"eu-central-1\"]}"
    }
}
