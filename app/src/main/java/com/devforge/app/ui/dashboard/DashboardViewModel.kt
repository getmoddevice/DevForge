package com.devforge.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.bridge.LocalWebBridgeServer
import com.devforge.app.core.bridge.WebBridgeState
import com.devforge.app.core.macro.MacroEngine
import com.devforge.app.core.macro.MacroExecutionResult
import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import com.devforge.app.core.pipe.DevModule
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.PipeRecipeCodec
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.core.security.KeystoreCryptoManager
import com.devforge.app.core.security.KeystoreSecurityLevel
import com.devforge.app.data.repository.DevForgeRepository
import com.devforge.app.data.repository.QuickTileActionMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class DashboardUiState(
    val searchQuery: String = "",
    val selectedModule: DevModule? = null,
    val pinnedTools: List<DevToolId> = emptyList(),
    val pinnedIdsSet: Set<String> = emptySet(),
    val implementedTools: List<DevToolId> = DevToolId.entries.filter { it.isImplemented },
    val activePipePayload: PipePayload? = null,
    val keystoreLevel: KeystoreSecurityLevel = KeystoreSecurityLevel.SOFTWARE,
    val bridgeState: WebBridgeState = WebBridgeState(),
    val macros: List<MacroWorkflow> = emptyList(),
    val isRecordingMacro: Boolean = false,
    val recordedChain: List<DevToolId> = emptyList(),
    val lastMacroResult: MacroExecutionResult? = null,
    val tileActionMode: QuickTileActionMode = QuickTileActionMode.WEB_BRIDGE,
    val recipeFeedback: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: DevForgeRepository,
    val toolPipeEngine: ToolPipeEngine,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    val webBridgeServer: LocalWebBridgeServer,
    private val macroEngine: MacroEngine
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedModule = MutableStateFlow<DevModule?>(null)
    private val _keystoreLevel = MutableStateFlow(KeystoreSecurityLevel.SOFTWARE)
    private val _lastMacroResult = MutableStateFlow<MacroExecutionResult?>(null)
    private val _tileActionMode = MutableStateFlow(repository.getTileActionMode())
    private val _recipeFeedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        combine(_searchQuery, _selectedModule, repository.pinnedToolIds, toolPipeEngine.activePayload, _keystoreLevel) {
            query, selectedModule, pinnedIds, activePipe, securityLevel ->
            listOf(query, selectedModule, pinnedIds, activePipe, securityLevel)
        },
        combine(
            webBridgeServer.state,
            repository.savedMacros,
            toolPipeEngine.isRecordingMacro,
            toolPipeEngine.recordedToolChain,
            _lastMacroResult,
            _tileActionMode,
            _recipeFeedback
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            DashboardExtras(
                bridgeState = arr[0] as WebBridgeState,
                macros = arr[1] as List<MacroWorkflow>,
                isRecording = arr[2] as Boolean,
                recordedChain = arr[3] as List<DevToolId>,
                lastMacroResult = arr[4] as MacroExecutionResult?,
                tileActionMode = arr[5] as QuickTileActionMode,
                recipeFeedback = arr[6] as String?
            )
        }
    ) { base, extras ->
        val query = base[0] as String
        val selectedModule = base[1] as DevModule?
        @Suppress("UNCHECKED_CAST")
        val pinnedIds = base[2] as List<String>
        val activePipe = base[3] as PipePayload?
        val securityLevel = base[4] as KeystoreSecurityLevel

        val allImplemented = DevToolId.entries.filter { it.isImplemented }
        val moduleFiltered = if (selectedModule == null) {
            allImplemented
        } else {
            allImplemented.filter { it.module == selectedModule }
        }
        val filtered = if (query.isBlank()) {
            moduleFiltered
        } else {
            val q = query.trim().lowercase()
            moduleFiltered.filter {
                it.title.lowercase().contains(q) ||
                    it.subtitle.lowercase().contains(q) ||
                    it.badge.lowercase().contains(q) ||
                    it.module.title.lowercase().contains(q) ||
                    it.module.shortLabel.lowercase().contains(q)
            }
        }
        val pinnedTools = pinnedIds.mapNotNull { DevToolId.fromId(it) }.filter { it.isImplemented }
        DashboardUiState(
            searchQuery = query,
            selectedModule = selectedModule,
            pinnedTools = pinnedTools,
            pinnedIdsSet = pinnedIds.toSet(),
            implementedTools = filtered,
            activePipePayload = activePipe,
            keystoreLevel = securityLevel,
            bridgeState = extras.bridgeState,
            macros = extras.macros,
            isRecordingMacro = extras.isRecording,
            recordedChain = extras.recordedChain,
            lastMacroResult = extras.lastMacroResult,
            tileActionMode = extras.tileActionMode,
            recipeFeedback = extras.recipeFeedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    private data class DashboardExtras(
        val bridgeState: WebBridgeState,
        val macros: List<MacroWorkflow>,
        val isRecording: Boolean,
        val recordedChain: List<DevToolId>,
        val lastMacroResult: MacroExecutionResult?,
        val tileActionMode: QuickTileActionMode,
        val recipeFeedback: String?
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultPins()
            repository.ensureDefaultMacros()
            _keystoreLevel.value = withContext(Dispatchers.Default) {
                keystoreCryptoManager.detectSecurityLevel()
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSelectModule(module: DevModule?) {
        _selectedModule.value = module
    }

    fun togglePin(toolId: DevToolId, currentlyPinned: Boolean) {
        viewModelScope.launch {
            repository.togglePin(toolId.id, currentlyPinned)
        }
    }

    fun stageQuickPipeText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val mime = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("ws://") || trimmed.startsWith("wss://") ->
                PipePayload.MIME_URL
            trimmed.startsWith("{") || trimmed.startsWith("[") -> PipePayload.MIME_JSON
            !trimmed.contains(" ") && trimmed.contains(".") -> PipePayload.MIME_HOST
            else -> PipePayload.MIME_TEXT_PLAIN
        }
        toolPipeEngine.stageOutput(
            PipePayload(
                data = trimmed,
                mimeType = mime,
                sourceToolId = "clipboard"
            )
        )
    }

    fun clearActivePipe() {
        toolPipeEngine.clearActivePipe()
    }

    fun runSamplePipelinePreset() {
        viewModelScope.launch {
            toolPipeEngine.stageSamplePipelinePreset()
            val workflow = toolPipeEngine.samplePipelineWorkflow()
            val result = macroEngine.executeMacro(workflow, ToolPipeEngine.SAMPLE_RAW_JSON)
            _lastMacroResult.value = result
            _recipeFeedback.value = if (result.success) {
                "Sample Pipeline executed: Raw JSON -> Pretty JSON -> Typed Kotlin Model"
            } else {
                "Sample Pipeline error: ${result.error ?: "Execution failed"}"
            }
        }
    }

    fun toggleWebBridge() {
        webBridgeServer.toggle()
    }

    fun setBridgeRequirePin(require: Boolean) {
        webBridgeServer.setRequirePin(require)
    }

    fun setTileActionMode(mode: QuickTileActionMode) {
        repository.setTileActionMode(mode)
        _tileActionMode.value = mode
    }

    fun startRecordingMacro() {
        toolPipeEngine.startRecordingChain()
    }

    fun stopRecordingMacro() {
        toolPipeEngine.stopRecordingChain()
    }

    fun saveCustomMacro(name: String, steps: List<DevToolId>, makeFavorite: Boolean = false) {
        if (steps.isEmpty()) return
        viewModelScope.launch {
            val macroSteps = steps.map { MacroStep(toolId = it.id, operation = MacroStep.DEFAULT_OP) }
            repository.saveMacro(
                name = name.ifBlank { steps.joinToString(" -> ") { it.title } },
                description = steps.joinToString(" -> ") { it.title },
                steps = macroSteps,
                isFavorite = makeFavorite
            )
            toolPipeEngine.stopRecordingChain()
            toolPipeEngine.clearRecordedChain()
        }
    }

    fun runMacro(macro: MacroWorkflow) {
        viewModelScope.launch {
            _lastMacroResult.value = macroEngine.executeMacro(macro)
        }
    }

    fun clearMacroResult() {
        _lastMacroResult.value = null
    }

    fun setFavoriteMacro(id: Long) {
        viewModelScope.launch {
            repository.setFavoriteMacro(id)
        }
    }

    fun deleteMacro(id: Long) {
        viewModelScope.launch {
            repository.deleteMacro(id)
        }
    }

    fun exportMacroRecipeLink(macro: MacroWorkflow): String = PipeRecipeCodec.encodeToDeepLink(macro)

    fun exportMacroQrJson(macro: MacroWorkflow): String = PipeRecipeCodec.encodeToQrJson(macro)

    fun importPipeRecipe(rawInput: String) {
        PipeRecipeCodec.decode(rawInput).fold(
            onSuccess = { recipe ->
                viewModelScope.launch {
                    val desc = recipe.description.ifBlank {
                        recipe.steps.mapNotNull { DevToolId.fromId(it.toolId)?.title }.joinToString(" -> ")
                    }
                    repository.saveMacro(
                        name = recipe.name,
                        description = desc,
                        steps = recipe.steps,
                        isFavorite = false
                    )
                    _recipeFeedback.value = "Imported recipe '${recipe.name}' (${recipe.steps.size} steps)"
                }
            },
            onFailure = { err ->
                _recipeFeedback.value = "Recipe import failed: ${err.message ?: "Invalid format"}"
            }
        )
    }

    fun clearRecipeFeedback() {
        _recipeFeedback.value = null
    }
}
