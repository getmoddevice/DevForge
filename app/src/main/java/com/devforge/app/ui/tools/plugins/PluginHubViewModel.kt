package com.devforge.app.ui.tools.plugins

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.core.plugins.CommunityPluginEngine
import com.devforge.app.core.plugins.PluginExecutionResult
import com.devforge.app.core.plugins.PluginManifest
import com.devforge.app.core.plugins.SandboxedScriptEngine
import com.devforge.app.core.plugins.ScriptExecutionResult
import com.devforge.app.core.plugins.ScriptPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

enum class PluginHubTab(val label: String) {
    SANDBOX("Plugins"),
    SCRIPT("Script Sandbox"),
    REGISTRY("Registry & Import")
}

data class PluginHubUiState(
    val selectedTab: PluginHubTab = PluginHubTab.SANDBOX,
    val plugins: List<PluginManifest> = CommunityPluginEngine.builtInPlugins(),
    val selectedPluginId: String = "base58_encoder",
    val inputText: String = "DevForge-v2.0.0-node",
    val lastResult: PluginExecutionResult? = null,
    val scriptPresets: List<ScriptPreset> = SandboxedScriptEngine.PRESETS,
    val selectedScriptPresetId: String = SandboxedScriptEngine.PRESETS.first().id,
    val scriptSource: String = SandboxedScriptEngine.PRESETS.first().script,
    val scriptInput: String = SandboxedScriptEngine.PRESETS.first().sampleInput,
    val scriptResult: ScriptExecutionResult? = null,
    val registryUrl: String = CommunityPluginEngine.DEFAULT_REGISTRY_URL,
    val manifestJsonInput: String = SAMPLE_CUSTOM_MANIFEST,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
    val activePipe: PipePayload? = null
) {
    val selectedPlugin: PluginManifest?
        get() = plugins.firstOrNull { it.id == selectedPluginId } ?: plugins.firstOrNull()

    companion object {
        val SAMPLE_CUSTOM_MANIFEST = """
            {
              "id": "slugify_uppercase",
              "name": "Slugify & Base58 Tag",
              "version": "1.0.0",
              "author": "Community",
              "description": "Normalizes spaces to hyphens and appends a formatted tag.",
              "badge": "SLUG",
              "sampleInput": "DevForge Release v2.0.0",
              "steps": [
                {
                  "type": "REGEX_REPLACE",
                  "pattern": "\\s+",
                  "replacement": "-"
                },
                {
                  "type": "TEMPLATE_FORMAT",
                  "template": "slug={{lower}} (len={{length}})"
                }
              ]
            }
        """.trimIndent()
    }
}

@HiltViewModel
class PluginHubViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pluginEngine: CommunityPluginEngine,
    private val scriptEngine: SandboxedScriptEngine,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(PluginHubUiState())
    val uiState: StateFlow<PluginHubUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            pluginEngine.plugins.collect { list ->
                _uiState.update { state ->
                    val resolvedId = if (list.any { it.id == state.selectedPluginId }) {
                        state.selectedPluginId
                    } else {
                        list.firstOrNull()?.id.orEmpty()
                    }
                    state.copy(plugins = list, selectedPluginId = resolvedId)
                }
            }
        }

        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.PLUGIN_HUB)
        if (staged != null) {
            applyPipePayload(staged)
        }

        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun selectTab(tab: PluginHubTab) {
        _uiState.update { it.copy(selectedTab = tab, error = null) }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update {
            it.copy(
                inputText = payload.data,
                scriptInput = payload.data,
                error = null,
                statusMessage = "Loaded ${payload.byteSize} B from Pipe"
            )
        }
    }

    fun selectScriptPreset(preset: ScriptPreset) {
        _uiState.update {
            it.copy(
                selectedScriptPresetId = preset.id,
                scriptSource = preset.script,
                scriptInput = preset.sampleInput,
                scriptResult = null,
                error = null
            )
        }
    }

    fun setScriptSource(source: String) {
        _uiState.update { it.copy(scriptSource = source, error = null) }
    }

    fun setScriptInput(input: String) {
        _uiState.update { it.copy(scriptInput = input, error = null) }
    }

    fun executeSandboxedScript() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.Default) {
                scriptEngine.execute(snapshot.scriptSource, snapshot.scriptInput)
            }
            outcome.fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            scriptResult = res,
                            error = null,
                            statusMessage = "Sandbox executed ${res.stepCount} steps in ${res.durationMs}ms"
                        )
                    }
                    if (res.output.isNotBlank()) {
                        toolPipeEngine.stageOutput(
                            PipePayload(
                                data = res.output,
                                mimeType = res.outputMime,
                                sourceToolId = DevToolId.PLUGIN_HUB.id
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            scriptResult = null,
                            error = err.message ?: "Script sandbox error"
                        )
                    }
                }
            )
        }
    }

    fun selectPlugin(plugin: PluginManifest) {
        _uiState.update { state ->
            val currentPluginSample = state.selectedPlugin?.sampleInput.orEmpty()
            val shouldSwapSample = state.inputText.isBlank() || state.inputText == currentPluginSample
            state.copy(
                selectedPluginId = plugin.id,
                inputText = if (shouldSwapSample && plugin.sampleInput.isNotBlank()) plugin.sampleInput else state.inputText,
                lastResult = null,
                error = null
            )
        }
    }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text, error = null) }
    }

    fun setRegistryUrl(url: String) {
        _uiState.update { it.copy(registryUrl = url, error = null) }
    }

    fun setManifestJsonInput(json: String) {
        _uiState.update { it.copy(manifestJsonInput = json, error = null) }
    }

    fun executeSelectedPlugin() {
        val state = _uiState.value
        val plugin = state.selectedPlugin ?: run {
            _uiState.update { it.copy(error = "No plugin selected") }
            return
        }
        pluginEngine.executePlugin(plugin, state.inputText).fold(
            onSuccess = { res ->
                _uiState.update {
                    it.copy(
                        lastResult = res,
                        error = null,
                        statusMessage = "Executed '${res.pluginName}' in ${res.durationMs}ms"
                    )
                }
                if (res.output.isNotBlank()) {
                    toolPipeEngine.stageOutput(
                        PipePayload(
                            data = res.output,
                            mimeType = res.outputMime,
                            sourceToolId = DevToolId.PLUGIN_HUB.id
                        )
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        lastResult = null,
                        error = err.message ?: "Plugin execution failed"
                    )
                }
            }
        )
    }

    fun importManifestFromText() {
        val raw = _uiState.value.manifestJsonInput
        pluginEngine.importManifestJson(raw).fold(
            onSuccess = { installed ->
                val first = installed.firstOrNull()
                _uiState.update {
                    it.copy(
                        selectedPluginId = first?.id ?: it.selectedPluginId,
                        inputText = first?.sampleInput?.ifBlank { it.inputText } ?: it.inputText,
                        selectedTab = PluginHubTab.SANDBOX,
                        error = null,
                        statusMessage = "Installed ${installed.size} plugin(s): ${installed.joinToString { p -> p.name }}"
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(error = err.message ?: "Failed to parse plugin JSON") }
            }
        )
    }

    fun importManifestUri(uri: Uri) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                try {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: return@withContext Result.failure(IOException("Unable to open selected JSON file"))
                    val text = stream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buf = CharArray(524_289)
                        val count = reader.read(buf)
                        if (count <= 0) "" else String(buf, 0, count)
                    }
                    Result.success(text)
                } catch (e: IOException) {
                    Result.failure(e)
                } catch (e: SecurityException) {
                    Result.failure(e)
                }
            }

            readResult.fold(
                onSuccess = { jsonText ->
                    pluginEngine.importManifestJson(jsonText).fold(
                        onSuccess = { installed ->
                            val first = installed.firstOrNull()
                            _uiState.update {
                                it.copy(
                                    manifestJsonInput = jsonText.take(64_000),
                                    selectedPluginId = first?.id ?: it.selectedPluginId,
                                    inputText = first?.sampleInput?.ifBlank { it.inputText } ?: it.inputText,
                                    selectedTab = PluginHubTab.SANDBOX,
                                    error = null,
                                    statusMessage = "Loaded ${installed.size} plugin(s) from file"
                                )
                            }
                        },
                        onFailure = { err ->
                            _uiState.update { it.copy(error = err.message ?: "Invalid plugin JSON file") }
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.update { it.copy(error = err.message ?: "Failed to read file") }
                }
            )
        }
    }

    fun syncFromRegistry() {
        val url = _uiState.value.registryUrl
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true, error = null, statusMessage = null) }

        viewModelScope.launch {
            pluginEngine.syncFromRegistry(url).fold(
                onSuccess = { synced ->
                    val first = synced.firstOrNull()
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            selectedPluginId = first?.id ?: it.selectedPluginId,
                            error = null,
                            statusMessage = "Synced ${synced.size} plugin(s) from registry"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            error = "Registry sync failed: ${err.message ?: "Network error"}"
                        )
                    }
                }
            )
        }
    }

    fun removeCustomPlugin(pluginId: String) {
        pluginEngine.removeCustomPlugin(pluginId)
        _uiState.update { it.copy(statusMessage = "Removed plugin '$pluginId'") }
    }

    fun buildOutputPayload(): PipePayload? {
        val state = _uiState.value
        if (state.selectedTab == PluginHubTab.SCRIPT) {
            val sRes = state.scriptResult
            if (sRes != null && sRes.output.isNotBlank()) {
                return PipePayload(
                    data = sRes.output,
                    mimeType = sRes.outputMime,
                    sourceToolId = DevToolId.PLUGIN_HUB.id
                )
            }
        }
        val res = state.lastResult ?: state.scriptResult?.let {
            return if (it.output.isBlank()) null else PipePayload(
                data = it.output,
                mimeType = it.outputMime,
                sourceToolId = DevToolId.PLUGIN_HUB.id
            )
        } ?: return null
        if (res.output.isBlank()) return null
        return PipePayload(
            data = res.output,
            mimeType = res.outputMime,
            sourceToolId = DevToolId.PLUGIN_HUB.id
        )
    }
}
