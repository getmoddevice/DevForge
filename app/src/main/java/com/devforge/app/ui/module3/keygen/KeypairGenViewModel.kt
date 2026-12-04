package com.devforge.app.ui.module3.keygen

import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import javax.inject.Inject

enum class KeySizeOption(val bits: Int, val label: String) {
    RSA_2048(2048, "RSA 2048"),
    RSA_4096(4096, "RSA 4096")
}

data class KeypairGenUiState(
    val keySize: KeySizeOption = KeySizeOption.RSA_2048,
    val comment: String = "devforge@android",
    val isGenerating: Boolean = false,
    val sshPublicKey: String = "",
    val publicPem: String = "",
    val privatePem: String = "",
    val fingerprintSha256: String = "",
    val error: String? = null
)

@HiltViewModel
class KeypairGenViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(KeypairGenUiState())
    val uiState: StateFlow<KeypairGenUiState> = _uiState.asStateFlow()

    init {
        generateKeypair()
    }

    fun setKeySize(option: KeySizeOption) = _uiState.update { it.copy(keySize = option) }
    fun setComment(comment: String) = _uiState.update { it.copy(comment = comment) }

    fun generateKeypair() {
        val s = _uiState.value
        _uiState.update { it.copy(isGenerating = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val gen = KeyPairGenerator.getInstance("RSA")
                    gen.initialize(s.keySize.bits)
                    val pair = gen.generateKeyPair()

                    val pubPem = toPem("PUBLIC KEY", pair.public.encoded)
                    val privPem = toPem("PRIVATE KEY", pair.private.encoded)

                    val rsaPub = pair.public as RSAPublicKey
                    val wireBlob = encodeSshRsaBlob(rsaPub.publicExponent, rsaPub.modulus)
                    val sshPub = "ssh-rsa ${Base64.encodeToString(wireBlob, Base64.NO_WRAP)} ${s.comment.trim()}"
                    val fp = "SHA256:" + Base64.encodeToString(
                        MessageDigest.getInstance("SHA-256").digest(wireBlob),
                        Base64.NO_WRAP or Base64.NO_PADDING
                    )
                    listOf(sshPub, pubPem, privPem, fp)
                }
            }

            result.fold(
                onSuccess = { (ssh, pubPem, privPem, fp) ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            sshPublicKey = ssh,
                            publicPem = pubPem,
                            privatePem = privPem,
                            fingerprintSha256 = fp
                        )
                    }
                    toolPipeEngine.stageOutput(PipePayload(ssh, PipePayload.MIME_TEXT_PLAIN, DevToolId.SSH_RSA_KEYGEN.id))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGenerating = false, error = err.message ?: "Keygen failed") }
                }
            )
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val ssh = _uiState.value.sshPublicKey
        return if (ssh.isBlank()) null else PipePayload(ssh, PipePayload.MIME_TEXT_PLAIN, DevToolId.SSH_RSA_KEYGEN.id)
    }

    private fun toPem(type: String, derBytes: ByteArray): String {
        val b64 = Base64.encodeToString(derBytes, Base64.NO_WRAP).chunked(64).joinToString("\n")
        return "-----BEGIN $type-----\n$b64\n-----END $type-----"
    }

    private fun encodeSshRsaBlob(e: BigInteger, n: BigInteger): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        writeSshBytes(dos, "ssh-rsa".toByteArray(Charsets.US_ASCII))
        writeSshBytes(dos, e.toByteArray())
        writeSshBytes(dos, n.toByteArray())
        dos.flush()
        return baos.toByteArray()
    }

    private fun writeSshBytes(dos: DataOutputStream, data: ByteArray) {
        dos.writeInt(data.size)
        dos.write(data)
    }
}
