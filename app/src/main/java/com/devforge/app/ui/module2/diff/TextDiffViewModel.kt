package com.devforge.app.ui.module2.diff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class DiffType { SAME, ADDED, REMOVED }

data class DiffLine(
    val type: DiffType,
    val oldLineNum: Int?,
    val newLineNum: Int?,
    val content: String
)

data class TextDiffUiState(
    val originalText: String = "suspend fun fetchConfig(id: String): Config {\n    return apiClient.get(id)\n}",
    val modifiedText: String = "suspend fun fetchConfig(id: String): Config {\n    return withTimeout(5_000L) {\n        apiClient.get(id)\n    }\n}",
    val diffLines: List<DiffLine> = emptyList(),
    val addedCount: Int = 0,
    val removedCount: Int = 0,
    val unifiedPatch: String = "",
    val activePipe: PipePayload? = null
)

@HiltViewModel
class TextDiffViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(TextDiffUiState())
    val uiState: StateFlow<TextDiffUiState> = _uiState.asStateFlow()

    private var diffJob: Job? = null

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.TEXT_DIFF_CHECKER)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            recompute()
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { it.copy(modifiedText = payload.data) }
        recompute()
    }

    fun setOriginalText(text: String) {
        _uiState.update { it.copy(originalText = text) }
        recompute()
    }

    fun setModifiedText(text: String) {
        _uiState.update { it.copy(modifiedText = text) }
        recompute()
    }

    fun swapSides() {
        _uiState.update { it.copy(originalText = it.modifiedText, modifiedText = it.originalText) }
        recompute()
    }

    fun loadSampleDiff() {
        _uiState.update {
            it.copy(
                originalText = "class TokenStore {\n    private val map = HashMap<String, String>()\n    fun save(k: String, v: String) {\n        map[k] = v\n    }\n}",
                modifiedText = "class TokenStore(\n    private val crypto: KeystoreCryptoManager\n) {\n    private val map = ConcurrentHashMap<String, String>()\n    fun save(k: String, v: String) {\n        map[k] = crypto.encrypt(v)\n    }\n}"
            )
        }
        recompute()
    }

    private fun recompute() {
        val origSnapshot = _uiState.value.originalText
        val modSnapshot = _uiState.value.modifiedText
        diffJob?.cancel()
        diffJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                val diff = computeLcsDiff(origSnapshot.lines(), modSnapshot.lines())
                val added = diff.count { it.type == DiffType.ADDED }
                val removed = diff.count { it.type == DiffType.REMOVED }
                val patch = diff.joinToString("\n") { d ->
                    when (d.type) {
                        DiffType.SAME -> "  ${d.content}"
                        DiffType.ADDED -> "+ ${d.content}"
                        DiffType.REMOVED -> "- ${d.content}"
                    }
                }
                Triple(diff, added to removed, patch)
            }
            val (diff, counts, patch) = computed
            _uiState.update {
                it.copy(
                    diffLines = diff,
                    addedCount = counts.first,
                    removedCount = counts.second,
                    unifiedPatch = patch
                )
            }
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val patch = _uiState.value.unifiedPatch
        return if (patch.isBlank()) null else PipePayload(patch, PipePayload.MIME_TEXT_PLAIN, DevToolId.TEXT_DIFF_CHECKER.id)
    }

    private fun computeLcsDiff(a: List<String>, b: List<String>): List<DiffLine> {
        val n = a.size
        val m = b.size
        if (n * m > 250_000) {
            val out = mutableListOf<DiffLine>()
            val maxLen = maxOf(n, m)
            for (i in 0 until maxLen) {
                val la = a.getOrNull(i)
                val lb = b.getOrNull(i)
                when {
                    la == lb && la != null -> out.add(DiffLine(DiffType.SAME, i + 1, i + 1, la))
                    else -> {
                        if (la != null) out.add(DiffLine(DiffType.REMOVED, i + 1, null, la))
                        if (lb != null) out.add(DiffLine(DiffType.ADDED, null, i + 1, lb))
                    }
                }
            }
            return out
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val result = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    result.add(DiffLine(DiffType.SAME, i + 1, j + 1, a[i]))
                    i++; j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    result.add(DiffLine(DiffType.REMOVED, i + 1, null, a[i]))
                    i++
                }
                else -> {
                    result.add(DiffLine(DiffType.ADDED, null, j + 1, b[j]))
                    j++
                }
            }
        }
        while (i < n) {
            result.add(DiffLine(DiffType.REMOVED, i + 1, null, a[i]))
            i++
        }
        while (j < m) {
            result.add(DiffLine(DiffType.ADDED, null, j + 1, b[j]))
            j++
        }
        return result
    }
}
