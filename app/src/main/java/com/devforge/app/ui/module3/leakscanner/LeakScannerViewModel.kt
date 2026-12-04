package com.devforge.app.ui.module3.leakscanner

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
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

enum class FindingSeverity { CRITICAL, HIGH, MEDIUM }

data class LeakFinding(
    val ruleName: String,
    val severity: FindingSeverity,
    val lineNumber: Int,
    val maskedPreview: String
)

data class LeakScannerUiState(
    val sourceText: String = "# Paste config, env, or source snippet to audit locally\nAPP_ENV=production\nAPI_BASE=https://api.example.com",
    val findings: List<LeakFinding> = emptyList(),
    val redactedText: String = "",
    val reportJson: String = "",
    val activePipe: PipePayload? = null
)

@HiltViewModel
class LeakScannerViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private data class SecretRule(
        val name: String,
        val severity: FindingSeverity,
        val regex: Regex
    )

    private val rules = listOf(
        SecretRule("Private Key Header", FindingSeverity.CRITICAL, Regex("""-----BEGIN (?:RSA |EC |OPENSSH |PGP )?PRIVATE KEY-----""")),
        SecretRule("AWS Access Key ID", FindingSeverity.CRITICAL, Regex("""\b(AKIA|ASIA)[0-9A-Z]{16}\b""")),
        SecretRule("GitHub PAT", FindingSeverity.CRITICAL, Regex("""\b(ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\b""")),
        SecretRule("GitHub Fine-Grained Token", FindingSeverity.CRITICAL, Regex("""\bgithub_pat_[A-Za-z0-9_]{20,}\b""")),
        SecretRule("Google API Key", FindingSeverity.HIGH, Regex("""\bAIza[0-9A-Za-z_-]{35}\b""")),
        SecretRule("Bearer Token", FindingSeverity.HIGH, Regex("""Bearer\s+[A-Za-z0-9._\-]{16,}""")),
        SecretRule("JWT Token", FindingSeverity.MEDIUM, Regex("""\beyJ[A-Za-z0-9_-]{8,}\.eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b""")),
        SecretRule("Secret Assignment", FindingSeverity.MEDIUM, Regex("""(?i)(api_key|secret|password|token)\s*[:=]\s*["']?[A-Za-z0-9_\-+/=]{12,}["']?"""))
    )

    private val _uiState = MutableStateFlow(LeakScannerUiState())
    val uiState: StateFlow<LeakScannerUiState> = _uiState.asStateFlow()

    init {
        scanText(_uiState.value.sourceText)
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.SECRET_LEAK_SCANNER)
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
        scanText(payload.data)
    }

    fun scanText(input: String) {
        val found = mutableListOf<LeakFinding>()
        val lines = input.lines()
        var redacted = input

        lines.forEachIndexed { idx, line ->
            rules.forEach { rule ->
                rule.regex.findAll(line).forEach { match ->
                    val raw = match.value
                    val masked = if (raw.length > 10) {
                        "${raw.take(4)}****${raw.takeLast(4)}"
                    } else {
                        "****"
                    }
                    found.add(
                        LeakFinding(
                            ruleName = rule.name,
                            severity = rule.severity,
                            lineNumber = idx + 1,
                            maskedPreview = masked
                        )
                    )
                }
            }
        }

        rules.forEach { rule ->
            redacted = rule.regex.replace(redacted) { "[REDACTED:${rule.name.uppercase()}]" }
        }

        val json = JSONObject().apply {
            put("findingCount", found.size)
            put("findings", JSONArray().apply {
                found.forEach { f ->
                    put(JSONObject().apply {
                        put("rule", f.ruleName)
                        put("severity", f.severity.name)
                        put("line", f.lineNumber)
                        put("preview", f.maskedPreview)
                    })
                }
            })
        }.toString(2)

        _uiState.update {
            it.copy(
                sourceText = input,
                findings = found,
                redactedText = redacted,
                reportJson = json
            )
        }
    }

    fun applyRedaction() {
        val redacted = _uiState.value.redactedText
        scanText(redacted)
        toolPipeEngine.stageOutput(PipePayload(redacted, PipePayload.MIME_TEXT_PLAIN, DevToolId.SECRET_LEAK_SCANNER.id))
    }

    fun buildOutputPayload(): PipePayload? {
        val s = _uiState.value
        val content = if (s.findings.isNotEmpty()) s.redactedText else s.reportJson
        return if (content.isBlank()) null else PipePayload(content, PipePayload.MIME_TEXT_PLAIN, DevToolId.SECRET_LEAK_SCANNER.id)
    }
}
