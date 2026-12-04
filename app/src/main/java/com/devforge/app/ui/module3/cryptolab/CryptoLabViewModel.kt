package com.devforge.app.ui.module3.cryptolab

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
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject

enum class CryptoLabTab { HASH_HMAC, AES_256_GCM }

data class CryptoLabUiState(
    val tab: CryptoLabTab = CryptoLabTab.HASH_HMAC,
    val inputText: String = "DevForge Zero-Trust Local Payload",
    val hmacKey: String = "local-hmac-secret",
    val md5: String = "",
    val sha1: String = "",
    val sha256: String = "",
    val sha512: String = "",
    val hmacSha256: String = "",
    val aesPassphrase: String = "strong-local-passphrase",
    val aesOutput: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class CryptoLabViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(CryptoLabUiState())
    val uiState: StateFlow<CryptoLabUiState> = _uiState.asStateFlow()

    private val secureRandom = SecureRandom()

    init {
        recomputeHashes()
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.CRYPTO_HASH_LAB)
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
        _uiState.update { it.copy(inputText = payload.data, error = null) }
        recomputeHashes()
    }

    fun setTab(tab: CryptoLabTab) = _uiState.update { it.copy(tab = tab, error = null) }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text, error = null) }
        recomputeHashes()
    }

    fun setHmacKey(key: String) {
        _uiState.update { it.copy(hmacKey = key) }
        recomputeHashes()
    }

    fun setAesPassphrase(pass: String) = _uiState.update { it.copy(aesPassphrase = pass, error = null) }

    private fun recomputeHashes() {
        val s = _uiState.value
        val bytes = s.inputText.toByteArray(Charsets.UTF_8)
        val hmac = if (s.hmacKey.isNotEmpty()) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(s.hmacKey.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            mac.doFinal(bytes).toHex()
        } else ""

        _uiState.update {
            it.copy(
                md5 = digest("MD5", bytes),
                sha1 = digest("SHA-1", bytes),
                sha256 = digest("SHA-256", bytes),
                sha512 = digest("SHA-512", bytes),
                hmacSha256 = hmac
            )
        }
    }

    fun encryptAes256Gcm() {
        val s = _uiState.value
        if (s.aesPassphrase.isBlank()) {
            _uiState.update { it.copy(error = "Passphrase is required for AES-256-GCM") }
            return
        }
        runCatching {
            val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
            val key = deriveAesKey(s.aesPassphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(s.inputText.toByteArray(Charsets.UTF_8))

            val packed = ByteArray(salt.size + iv.size + encrypted.size)
            System.arraycopy(salt, 0, packed, 0, salt.size)
            System.arraycopy(iv, 0, packed, salt.size, iv.size)
            System.arraycopy(encrypted, 0, packed, salt.size + iv.size, encrypted.size)

            "v1:" + Base64.encodeToString(packed, Base64.NO_WRAP)
        }.fold(
            onSuccess = { cipherText ->
                _uiState.update { it.copy(aesOutput = cipherText, error = null) }
                toolPipeEngine.stageOutput(PipePayload(cipherText, PipePayload.MIME_TEXT_PLAIN, DevToolId.CRYPTO_HASH_LAB.id))
            },
            onFailure = { err ->
                _uiState.update { it.copy(error = err.message ?: "Encryption failed") }
            }
        )
    }

    fun decryptAes256Gcm() {
        val s = _uiState.value
        if (s.aesPassphrase.isBlank()) {
            _uiState.update { it.copy(error = "Passphrase is required for decryption") }
            return
        }
        runCatching {
            val raw = s.inputText.trim().removePrefix("v1:")
            val packed = Base64.decode(raw, Base64.DEFAULT)
            require(packed.size > 29) { "Ciphertext blob is too short or malformed" }
            val salt = packed.copyOfRange(0, 16)
            val iv = packed.copyOfRange(16, 28)
            val cipherBytes = packed.copyOfRange(28, packed.size)
            val key = deriveAesKey(s.aesPassphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.fold(
            onSuccess = { plaintext ->
                _uiState.update { it.copy(aesOutput = plaintext, error = null) }
                toolPipeEngine.stageOutput(PipePayload(plaintext, PipePayload.MIME_TEXT_PLAIN, DevToolId.CRYPTO_HASH_LAB.id))
            },
            onFailure = {
                _uiState.update { it.copy(error = "Authentication failed: wrong passphrase or corrupted ciphertext") }
            }
        )
    }

    fun buildOutputPayload(): PipePayload? {
        val s = _uiState.value
        val content = if (s.tab == CryptoLabTab.AES_256_GCM && s.aesOutput.isNotBlank()) {
            s.aesOutput
        } else {
            s.sha256
        }
        return if (content.isBlank()) null else PipePayload(content, PipePayload.MIME_TEXT_PLAIN, DevToolId.CRYPTO_HASH_LAB.id)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val secretBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(secretBytes, "AES")
    }

    private fun digest(alg: String, bytes: ByteArray): String =
        MessageDigest.getInstance(alg).digest(bytes).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
