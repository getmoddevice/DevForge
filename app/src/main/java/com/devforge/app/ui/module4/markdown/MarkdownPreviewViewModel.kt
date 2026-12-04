package com.devforge.app.ui.module4.markdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MarkdownViewMode(val label: String) {
    SPLIT("Split"),
    EDITOR("Editor"),
    PREVIEW("Preview")
}

data class MarkdownUiState(
    val viewMode: MarkdownViewMode = MarkdownViewMode.SPLIT,
    val markdownText: String = """
# DevForge Release Notes

Offline-first **developer toolkit** with *Unix-style piping*.

## Supported Endpoints
| Method | Endpoint | Status |
| :--- | :--- | :--- |
| GET | `/api/health` | `200 OK` |
| POST | `/api/keys` | `201 Created` |

```kotlin
fun pipe(input: PipePayload): PipePayload {
    return input.copy(data = input.data.trim())
}
```

> Zero telemetry. Hardware-backed Keystore encryption.

- REST & WebSocket Client
- AES-256-GCM Crypto Lab
    """.trimIndent(),
    val activePipe: PipePayload? = null
)

@HiltViewModel
class MarkdownPreviewViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(MarkdownUiState())
    val uiState: StateFlow<MarkdownUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.MARKDOWN_PREVIEWER)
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
        _uiState.update { it.copy(markdownText = payload.data) }
    }

    fun setViewMode(mode: MarkdownViewMode) = _uiState.update { it.copy(viewMode = mode) }
    fun setMarkdownText(text: String) = _uiState.update { it.copy(markdownText = text) }

    fun insertTableSnippet() {
        val snippet = "\n\n| Column A | Column B | Column C |\n| :--- | :---: | ---: |\n| Value 1 | Value 2 | Value 3 |\n| Value 4 | Value 5 | Value 6 |\n"
        _uiState.update { it.copy(markdownText = it.markdownText + snippet) }
    }

    fun insertCodeBlockSnippet() {
        val snippet = "\n\n```kotlin\nfun main() {\n    println(\"DevForge\")\n}\n```\n"
        _uiState.update { it.copy(markdownText = it.markdownText + snippet) }
    }

    fun buildOutputPayload(): PipePayload? {
        val md = _uiState.value.markdownText
        return if (md.isBlank()) null else PipePayload(md, PipePayload.MIME_MARKDOWN, DevToolId.MARKDOWN_PREVIEWER.id)
    }
}
