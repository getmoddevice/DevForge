package com.devforge.app.ui.module3.totp

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.repository.DevForgeRepository
import com.devforge.app.data.repository.TotpAccountDecrypted
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import kotlin.math.pow

data class TotpLiveItem(
    val id: Long,
    val issuer: String,
    val accountName: String,
    val code: String,
    val remainingSeconds: Int,
    val progress: Float
)

data class TotpUiState(
    val issuerInput: String = "",
    val accountInput: String = "",
    val secretInput: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class TotpViewModel @Inject constructor(
    private val repository: DevForgeRepository,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _formState = MutableStateFlow(TotpUiState())
    val formState: StateFlow<TotpUiState> = _formState.asStateFlow()

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis() / 1000L)
            delay(1000L)
        }
    }

    val liveItems: StateFlow<List<TotpLiveItem>> = combine(
        repository.totpAccounts,
        tickerFlow
    ) { accounts, nowSec ->
        accounts.map { acc -> computeLiveTotp(acc, nowSec) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.TOTP_AUTHENTICATOR)
        if (staged != null) {
            applyPipePayload(staged)
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _formState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        val raw = payload.data.trim()
        if (raw.startsWith("otpauth://totp/", ignoreCase = true)) {
            parseOtpAuthUri(raw)
        } else {
            _formState.update { it.copy(secretInput = raw.replace(" ", "").uppercase(Locale.US)) }
        }
    }

    fun setIssuer(v: String) = _formState.update { it.copy(issuerInput = v, error = null) }
    fun setAccount(v: String) = _formState.update { it.copy(accountInput = v, error = null) }
    fun setSecret(v: String) {
        val trimmed = v.trim()
        if (trimmed.startsWith("otpauth://totp/", ignoreCase = true)) {
            parseOtpAuthUri(trimmed)
        } else {
            _formState.update { it.copy(secretInput = v, error = null) }
        }
    }

    private fun parseOtpAuthUri(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            val label = uri.path?.trim('/') ?: ""
            val issuerParam = uri.getQueryParameter("issuer")
            val secretParam = uri.getQueryParameter("secret") ?: ""
            val (labelIssuer, labelAccount) = if (":" in label) {
                label.substringBefore(":") to label.substringAfter(":")
            } else {
                "" to label
            }
            _formState.update {
                it.copy(
                    issuerInput = issuerParam ?: labelIssuer,
                    accountInput = labelAccount,
                    secretInput = secretParam,
                    error = null
                )
            }
        }
    }

    fun addAccount() {
        val s = _formState.value
        val normalizedSecret = s.secretInput.replace(Regex("[\\s-]"), "").uppercase(Locale.US)
        if (normalizedSecret.isBlank()) {
            _formState.update { it.copy(error = "Base32 secret is required") }
            return
        }
        val decoded = runCatching { decodeBase32(normalizedSecret) }.getOrNull()
        if (decoded == null || decoded.isEmpty()) {
            _formState.update { it.copy(error = "Invalid Base32 secret (use A-Z and 2-7)") }
            return
        }

        viewModelScope.launch {
            repository.addTotpAccount(
                issuer = s.issuerInput.trim().ifBlank { "GitHub" },
                accountName = s.accountInput.trim().ifBlank { "dev@local" },
                secretBase32 = normalizedSecret
            )
            _formState.update {
                it.copy(issuerInput = "", accountInput = "", secretInput = "", error = null)
            }
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch { repository.deleteTotpAccount(id) }
    }

    fun buildOutputPayload(): PipePayload? {
        val first = liveItems.value.firstOrNull() ?: return null
        return PipePayload(first.code, PipePayload.MIME_TEXT_PLAIN, DevToolId.TOTP_AUTHENTICATOR.id)
    }

    private fun computeLiveTotp(acc: TotpAccountDecrypted, nowSeconds: Long): TotpLiveItem {
        val period = acc.periodSeconds.coerceAtLeast(1)
        val counter = nowSeconds / period
        val elapsed = (nowSeconds % period).toInt()
        val remaining = period - elapsed
        val progress = remaining.toFloat() / period.toFloat()

        val code = runCatching {
            val key = decodeBase32(acc.secretBase32)
            val data = ByteBuffer.allocate(8).putLong(counter).array()
            val mac = Mac.getInstance("HmacSHA1")
            mac.init(SecretKeySpec(key, "HmacSHA1"))
            val hash = mac.doFinal(data)
            val offset = hash[hash.size - 1].toInt() and 0x0F
            val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val mod = 10.0.pow(acc.digits).toInt()
            (binary % mod).toString().padStart(acc.digits, '0')
        }.getOrDefault("------")

        return TotpLiveItem(
            id = acc.id,
            issuer = acc.issuer,
            accountName = acc.accountName,
            code = code,
            remainingSeconds = remaining,
            progress = progress
        )
    }

    private fun decodeBase32(input: String): ByteArray {
        val clean = input.trim().trimEnd('=').uppercase(Locale.US)
        if (clean.isEmpty()) return ByteArray(0)
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (ch in clean) {
            val valIdx = alphabet.indexOf(ch)
            require(valIdx >= 0) { "Invalid Base32 char: $ch" }
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
