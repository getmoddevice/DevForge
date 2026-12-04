package com.devforge.app.ui.module2.encoder

import android.util.Base64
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
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject

enum class CodecMode(val label: String) {
    BASE64("Base64"),
    BASE64_URL("Base64URL"),
    URL("URL"),
    HTML("HTML Entities"),
    HEX("Hex"),
    BINARY("Binary")
}

data class EncoderUiState(
    val mode: CodecMode = CodecMode.BASE64,
    val encodeDirection: Boolean = true,
    val inputText: String = "DevForge :: Zero-Budget Tool Pipe",
    val outputText: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class EncoderDecoderViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(EncoderUiState())
    val uiState: StateFlow<EncoderUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.UNIVERSAL_ENCODER)
        if (staged != null) {
            applyPipePayload(staged)
        } else {
            transform()
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        _uiState.update { it.copy(inputText = payload.data, error = null) }
        transform()
    }

    fun setMode(mode: CodecMode) {
        _uiState.update { it.copy(mode = mode) }
        transform()
    }

    fun setDirection(encode: Boolean) {
        _uiState.update { it.copy(encodeDirection = encode) }
        transform()
    }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
        transform()
    }

    fun swapInputOutput() {
        val s = _uiState.value
        if (s.outputText.isBlank()) return
        _uiState.update {
            it.copy(
                inputText = s.outputText,
                encodeDirection = !s.encodeDirection
            )
        }
        transform()
    }

    private fun transform() {
        val s = _uiState.value
        val input = s.inputText
        if (input.isEmpty()) {
            _uiState.update { it.copy(outputText = "", error = null) }
            return
        }

        val outcome = runCatching {
            if (s.encodeDirection) encode(s.mode, input) else decode(s.mode, input)
        }

        outcome.fold(
            onSuccess = { result ->
                _uiState.update { it.copy(outputText = result, error = null) }
                toolPipeEngine.stageOutput(
                    PipePayload(result, PipePayload.MIME_TEXT_PLAIN, DevToolId.UNIVERSAL_ENCODER.id)
                )
            },
            onFailure = { err ->
                _uiState.update { it.copy(error = err.message ?: "Conversion failed") }
            }
        )
    }

    fun buildOutputPayload(): PipePayload? {
        val out = _uiState.value.outputText
        return if (out.isBlank()) null else PipePayload(out, PipePayload.MIME_TEXT_PLAIN, DevToolId.UNIVERSAL_ENCODER.id)
    }

    private fun encode(mode: CodecMode, input: String): String = when (mode) {
        CodecMode.BASE64 -> Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        CodecMode.BASE64_URL -> Base64.encodeToString(
            input.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        CodecMode.URL -> URLEncoder.encode(input, "UTF-8")
        CodecMode.HTML -> buildString {
            for (ch in input) {
                when (ch) {
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '&' -> append("&amp;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }
        CodecMode.HEX -> input.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
        CodecMode.BINARY -> input.toByteArray(Charsets.UTF_8).joinToString(" ") { b ->
            Integer.toBinaryString(b.toInt() and 0xFF).padStart(8, '0')
        }
    }

    private fun decode(mode: CodecMode, input: String): String = when (mode) {
        CodecMode.BASE64 -> String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
        CodecMode.BASE64_URL -> String(Base64.decode(input.trim(), Base64.URL_SAFE or Base64.NO_PADDING), Charsets.UTF_8)
        CodecMode.URL -> URLDecoder.decode(input, "UTF-8")
        CodecMode.HTML -> input
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
        CodecMode.HEX -> {
            val clean = input.replace(Regex("\\s+"), "")
            require(clean.length % 2 == 0) { "Hex string must have even length" }
            val bytes = ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            String(bytes, Charsets.UTF_8)
        }
        CodecMode.BINARY -> {
            val tokens = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val bytes = ByteArray(tokens.size) { i ->
                require(tokens[i].all { it == '0' || it == '1' }) { "Invalid binary token: ${tokens[i]}" }
                tokens[i].toInt(2).toByte()
            }
            String(bytes, Charsets.UTF_8)
        }
    }
}
