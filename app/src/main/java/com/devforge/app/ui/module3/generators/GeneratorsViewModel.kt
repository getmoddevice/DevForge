package com.devforge.app.ui.module3.generators

import androidx.lifecycle.ViewModel
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.SecureRandom
import java.util.UUID
import javax.inject.Inject
import kotlin.math.log2

enum class GenType(val label: String) {
    UUID_V4("UUID v4"),
    ULID("ULID"),
    PASSWORD("Password")
}

data class GeneratorsUiState(
    val type: GenType = GenType.UUID_V4,
    val countText: String = "5",
    val passwordLength: Int = 24,
    val includeUpper: Boolean = true,
    val includeLower: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val entropyBits: Double = 0.0,
    val generatedOutput: String = ""
)

@HiltViewModel
class GeneratorsViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorsUiState())
    val uiState: StateFlow<GeneratorsUiState> = _uiState.asStateFlow()

    private val secureRandom = SecureRandom()

    init {
        generate()
    }

    fun setType(type: GenType) {
        _uiState.update { it.copy(type = type) }
        generate()
    }

    fun setCountText(v: String) {
        _uiState.update { it.copy(countText = v.filter { c -> c.isDigit() }) }
    }

    fun setPasswordLength(len: Int) {
        _uiState.update { it.copy(passwordLength = len.coerceIn(8, 64)) }
        generate()
    }

    fun toggleOption(upper: Boolean? = null, lower: Boolean? = null, digits: Boolean? = null, symbols: Boolean? = null) {
        _uiState.update {
            it.copy(
                includeUpper = upper ?: it.includeUpper,
                includeLower = lower ?: it.includeLower,
                includeDigits = digits ?: it.includeDigits,
                includeSymbols = symbols ?: it.includeSymbols
            )
        }
        generate()
    }

    fun generate() {
        val s = _uiState.value
        val count = s.countText.toIntOrNull()?.coerceIn(1, 50) ?: 5
        val (lines, entropy) = when (s.type) {
            GenType.UUID_V4 -> (1..count).map { UUID.randomUUID().toString() } to 122.0
            GenType.ULID -> (1..count).map { generateUlid() } to 80.0
            GenType.PASSWORD -> {
                val charset = buildString {
                    if (s.includeUpper) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
                    if (s.includeLower) append("abcdefghijklmnopqrstuvwxyz")
                    if (s.includeDigits) append("0123456789")
                    if (s.includeSymbols) append("!@#\$%^&*()-_=+[]{}|;:,.<>?")
                }.ifEmpty { "abcdefghijklmnopqrstuvwxyz0123456789" }

                val bits = s.passwordLength * log2(charset.length.toDouble())
                val pwds = (1..count).map {
                    buildString(s.passwordLength) {
                        repeat(s.passwordLength) {
                            append(charset[secureRandom.nextInt(charset.length)])
                        }
                    }
                }
                pwds to bits
            }
        }
        val output = lines.joinToString("\n")
        _uiState.update { it.copy(generatedOutput = output, entropyBits = entropy) }
        toolPipeEngine.stageOutput(PipePayload(output, PipePayload.MIME_TEXT_PLAIN, DevToolId.UUID_PASSWORD_GEN.id))
    }

    fun buildOutputPayload(): PipePayload? {
        val out = _uiState.value.generatedOutput
        return if (out.isBlank()) null else PipePayload(out, PipePayload.MIME_TEXT_PLAIN, DevToolId.UUID_PASSWORD_GEN.id)
    }

    private fun generateUlid(): String {
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        var time = System.currentTimeMillis()
        val chars = CharArray(26)
        for (i in 9 downTo 0) {
            chars[i] = alphabet[(time % 32).toInt()]
            time /= 32
        }
        for (i in 10 until 26) {
            chars[i] = alphabet[secureRandom.nextInt(32)]
        }
        return String(chars)
    }
}
