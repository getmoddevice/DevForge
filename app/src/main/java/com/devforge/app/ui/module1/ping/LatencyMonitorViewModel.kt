package com.devforge.app.ui.module1.ping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import javax.inject.Inject
import kotlin.math.abs

enum class ProbeProtocol { TCP, HTTP }

data class LatencySample(
    val seq: Int,
    val rttMs: Long,
    val success: Boolean
)

data class LatencyMonitorUiState(
    val protocol: ProbeProtocol = ProbeProtocol.TCP,
    val targetInput: String = "1.1.1.1",
    val portText: String = "443",
    val intervalMs: Long = 1000L,
    val isRunning: Boolean = false,
    val samples: List<LatencySample> = emptyList(),
    val latestMs: Long? = null,
    val minMs: Long? = null,
    val avgMs: Long? = null,
    val maxMs: Long? = null,
    val jitterMs: Long? = null,
    val lossPercent: Int = 0,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class LatencyMonitorViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(LatencyMonitorUiState())
    val uiState: StateFlow<LatencyMonitorUiState> = _uiState.asStateFlow()

    private var monitorJob: Job? = null

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.PING_LATENCY_MONITOR)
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
        val raw = payload.data.trim()
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            _uiState.update { it.copy(protocol = ProbeProtocol.HTTP, targetInput = raw) }
        } else {
            val host = runCatching { URI("https://$raw").host }.getOrNull() ?: raw.substringBefore('/')
            _uiState.update { it.copy(protocol = ProbeProtocol.TCP, targetInput = host) }
        }
    }

    fun setProtocol(protocol: ProbeProtocol) = _uiState.update { it.copy(protocol = protocol) }
    fun setTargetInput(target: String) = _uiState.update { it.copy(targetInput = target) }
    fun setPortText(port: String) = _uiState.update { it.copy(portText = port.filter { c -> c.isDigit() }) }
    fun setIntervalMs(ms: Long) = _uiState.update { it.copy(intervalMs = ms) }

    fun resetSamples() {
        _uiState.update {
            it.copy(
                samples = emptyList(),
                latestMs = null,
                minMs = null,
                avgMs = null,
                maxMs = null,
                jitterMs = null,
                lossPercent = 0
            )
        }
    }

    fun toggleMonitor() {
        if (_uiState.value.isRunning) {
            stopMonitor()
        } else {
            startMonitor()
        }
    }

    private fun startMonitor() {
        monitorJob?.cancel()
        _uiState.update { it.copy(isRunning = true) }

        monitorJob = viewModelScope.launch(Dispatchers.IO) {
            var seq = (_uiState.value.samples.lastOrNull()?.seq ?: 0) + 1
            while (isActive) {
                val cfg = _uiState.value
                val target = cfg.targetInput.trim()
                val port = cfg.portText.toIntOrNull()?.coerceIn(1, 65535) ?: 443

                val startNs = System.nanoTime()
                val ok = if (cfg.protocol == ProbeProtocol.TCP) {
                    runCatching {
                        Socket().use { s -> s.connect(InetSocketAddress(target, port), 2500) }
                        true
                    }.getOrDefault(false)
                } else {
                    val url = if (target.startsWith("http://") || target.startsWith("https://")) target else "https://$target"
                    runCatching {
                        val req = Request.Builder().url(url).head().build()
                        okHttpClient.newCall(req).execute().use { it.code < 500 }
                    }.getOrDefault(false)
                }
                val rttMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                val sample = LatencySample(seq = seq++, rttMs = if (ok) rttMs else 0L, success = ok)
                _uiState.update { state ->
                    val updated = (state.samples + sample).takeLast(40)
                    val successes = updated.filter { it.success }.map { it.rttMs }
                    val min = successes.minOrNull()
                    val max = successes.maxOrNull()
                    val avg = if (successes.isNotEmpty()) successes.sum() / successes.size else null
                    val jitter = if (successes.size >= 2) {
                        val diffs = successes.zipWithNext { a, b -> abs(a - b) }
                        diffs.sum() / diffs.size
                    } else null
                    val loss = if (updated.isNotEmpty()) {
                        ((updated.count { !it.success }.toFloat() / updated.size) * 100).toInt()
                    } else 0

                    state.copy(
                        samples = updated,
                        latestMs = if (ok) rttMs else null,
                        minMs = min,
                        avgMs = avg,
                        maxMs = max,
                        jitterMs = jitter,
                        lossPercent = loss
                    )
                }

                delay(cfg.intervalMs)
            }
        }
    }

    fun stopMonitor() {
        monitorJob?.cancel()
        monitorJob = null
        _uiState.update { it.copy(isRunning = false) }
    }

    fun buildOutputPayload(): PipePayload? {
        val state = _uiState.value
        if (state.samples.isEmpty()) return null
        val json = JSONObject().apply {
            put("protocol", state.protocol.name)
            put("target", state.targetInput)
            put("minMs", state.minMs ?: 0)
            put("avgMs", state.avgMs ?: 0)
            put("maxMs", state.maxMs ?: 0)
            put("jitterMs", state.jitterMs ?: 0)
            put("lossPercent", state.lossPercent)
            put("samples", JSONArray().apply {
                state.samples.forEach { s ->
                    put(JSONObject().apply {
                        put("seq", s.seq)
                        put("rttMs", s.rttMs)
                        put("ok", s.success)
                    })
                }
            })
        }.toString(2)
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.PING_LATENCY_MONITOR.id)
    }

    override fun onCleared() {
        super.onCleared()
        stopMonitor()
    }
}
