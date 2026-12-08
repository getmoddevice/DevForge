package com.devforge.app.ui.module3.jwt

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
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject

enum class JwtAlg(val label: String, val macAlg: String) {
    HS256("HS256", "HmacSHA256"),
    HS512("HS512", "HmacSHA512")
}

data class JwtUiState(
    val tokenInput: String = "",
    val headerJson: String = "{\n  \"alg\": \"HS256\",\n  \"typ\": \"JWT\"\n}",
    val payloadJson: String = "{\n  \"iss\": \"https://auth.getmoddevice.dev\",\n  \"sub\": \"usr_9f8a2c10\",\n  \"aud\": \"devforge-cli\",\n  \"scope\": \"read:diagnostics write:snippets\",\n  \"iat\": 1733280000,\n  \"exp\": 1999999999\n}",
    val secret: String = "signing-key-256bit-local-devforge",
    val selectedAlg: JwtAlg = JwtAlg.HS256,
    val signatureVerified: Boolean? = null,
    val isExpired: Boolean? = null,
    val expFormatted: String? = null,
    val iatFormatted: String? = null,
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class JwtDebuggerViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(JwtUiState())
    val uiState: StateFlow<JwtUiState> = _uiState.asStateFlow()

    init {
        signJwt()
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.JWT_DEBUGGER)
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
        val raw = payload.data.trim().removePrefix("Bearer ").trim()
        if (raw.count { it == '.' } == 2) {
            setTokenInput(raw)
        } else if (raw.startsWith("{")) {
            setPayloadJson(raw)
        }
    }

    fun setTokenInput(token: String) {
        _uiState.update { it.copy(tokenInput = token, error = null) }
        decodeAndVerify(token.trim(), _uiState.value.secret)
    }

    fun setSecret(secret: String) {
        _uiState.update { it.copy(secret = secret) }
        decodeAndVerify(_uiState.value.tokenInput.trim(), secret)
    }

    fun setPayloadJson(json: String) {
        _uiState.update { it.copy(payloadJson = json, error = null) }
    }

    fun setAlg(alg: JwtAlg) {
        _uiState.update {
            it.copy(
                selectedAlg = alg,
                headerJson = "{\n  \"alg\": \"${alg.label}\",\n  \"typ\": \"JWT\"\n}"
            )
        }
    }

    fun loadSampleJwt() {
        val nowSec = System.currentTimeMillis() / 1000L
        _uiState.update {
            it.copy(
                selectedAlg = JwtAlg.HS256,
                secret = "devforge-hs256-sample-secret-2026",
                payloadJson = "{\n  \"iss\": \"https://auth.getmoddevice.dev\",\n  \"sub\": \"dev_engineer_01\",\n  \"aud\": \"devforge-mobile\",\n  \"role\": \"maintainer\",\n  \"iat\": $nowSec,\n  \"exp\": ${nowSec + 86400}\n}",
                error = null
            )
        }
        signJwt()
    }

    fun signJwt() {
        val s = _uiState.value
        runCatching {
            val payloadObj = JSONObject(s.payloadJson)
            val headerObj = JSONObject().apply {
                put("alg", s.selectedAlg.label)
                put("typ", "JWT")
            }
            val headerB64 = b64UrlEncode(headerObj.toString().toByteArray(Charsets.UTF_8))
            val payloadB64 = b64UrlEncode(payloadObj.toString().toByteArray(Charsets.UTF_8))
            val signingInput = "$headerB64.$payloadB64"
            val sigBytes = computeHmac(s.selectedAlg.macAlg, signingInput, s.secret)
            val sigB64 = b64UrlEncode(sigBytes)
            val jwt = "$signingInput.$sigB64"
            _uiState.update {
                it.copy(
                    tokenInput = jwt,
                    headerJson = headerObj.toString(2),
                    payloadJson = payloadObj.toString(2),
                    error = null
                )
            }
            decodeAndVerify(jwt, s.secret)
            toolPipeEngine.stageOutput(PipePayload(jwt, PipePayload.MIME_JWT, DevToolId.JWT_DEBUGGER.id))
        }.onFailure { err ->
            _uiState.update { it.copy(error = err.message ?: "Invalid payload JSON") }
        }
    }

    private fun decodeAndVerify(token: String, secret: String) {
        val parts = token.split('.')
        if (parts.size != 3) {
            _uiState.update {
                it.copy(
                    signatureVerified = null,
                    isExpired = null,
                    expFormatted = null,
                    iatFormatted = null,
                    error = if (token.isBlank()) null else "JWT must contain 3 dot-separated segments"
                )
            }
            return
        }

        runCatching {
            val headerStr = String(b64UrlDecode(parts[0]), Charsets.UTF_8)
            val payloadStr = String(b64UrlDecode(parts[1]), Charsets.UTF_8)
            val headerObj = JSONObject(headerStr)
            val payloadObj = JSONObject(payloadStr)

            val algName = headerObj.optString("alg", "HS256")
            val macAlg = when (algName.uppercase(Locale.US)) {
                "HS512" -> "HmacSHA512"
                "HS256" -> "HmacSHA256"
                else -> null
            }

            val verified = if (macAlg != null && secret.isNotEmpty()) {
                val expected = computeHmac(macAlg, "${parts[0]}.${parts[1]}", secret)
                val actual = b64UrlDecode(parts[2])
                MessageDigest.isEqual(expected, actual)
            } else null

            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val nowSec = System.currentTimeMillis() / 1000L
            val exp = if (payloadObj.has("exp")) payloadObj.optLong("exp", -1L) else -1L
            val iat = if (payloadObj.has("iat")) payloadObj.optLong("iat", -1L) else -1L

            _uiState.update {
                it.copy(
                    headerJson = headerObj.toString(2),
                    payloadJson = payloadObj.toString(2),
                    selectedAlg = if (algName.equals("HS512", true)) JwtAlg.HS512 else JwtAlg.HS256,
                    signatureVerified = verified,
                    isExpired = if (exp > 0) nowSec > exp else null,
                    expFormatted = if (exp > 0) fmt.format(Date(exp * 1000L)) else null,
                    iatFormatted = if (iat > 0) fmt.format(Date(iat * 1000L)) else null,
                    error = null
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    signatureVerified = false,
                    error = err.message ?: "Failed to decode JWT"
                )
            }
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val payload = _uiState.value.payloadJson
        return if (payload.isBlank()) null else PipePayload(payload, PipePayload.MIME_JSON, DevToolId.JWT_DEBUGGER.id)
    }

    private fun computeHmac(macAlg: String, data: String, secret: String): ByteArray {
        val mac = Mac.getInstance(macAlg)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), macAlg))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8))
    }

    private fun b64UrlEncode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun b64UrlDecode(text: String): ByteArray =
        Base64.decode(text, Base64.URL_SAFE or Base64.NO_PADDING)
}
