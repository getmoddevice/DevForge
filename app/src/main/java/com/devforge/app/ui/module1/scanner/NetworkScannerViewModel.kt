package com.devforge.app.ui.module1.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URI
import javax.inject.Inject

enum class ScanTab { PORT_SCAN, SUBNET_DISCOVERY }

enum class PortProfile(val label: String, val ports: List<Int>) {
    DEV_COMMON("Dev Common", listOf(21, 22, 53, 80, 443, 3000, 3306, 5000, 5432, 6379, 8000, 8080, 8443, 9000, 27017)),
    WEB_API("Web & Proxy", listOf(80, 443, 3000, 3001, 4200, 5173, 8000, 8080, 8081, 8443, 8888, 9090)),
    DATABASES("Databases", listOf(1433, 1521, 3306, 5432, 5984, 6379, 9042, 9200, 11211, 27017)),
    CUSTOM("Custom Range", emptyList())
}

data class OpenPortResult(
    val port: Int,
    val service: String,
    val rttMs: Long
)

data class DiscoveredHost(
    val ip: String,
    val hostname: String,
    val rttMs: Long,
    val openHintPorts: List<Int>
)

data class NetworkScannerUiState(
    val activeTab: ScanTab = ScanTab.PORT_SCAN,
    val localIp: String = "127.0.0.1",
    val localInterfaceName: String = "lo",
    val subnetPrefix: String = "192.168.1",
    val targetHost: String = "127.0.0.1",
    val selectedProfile: PortProfile = PortProfile.DEV_COMMON,
    val rangeStart: String = "1",
    val rangeEnd: String = "1024",
    val timeoutMsText: String = "350",
    val isScanning: Boolean = false,
    val progress: Float = 0f,
    val openPorts: List<OpenPortResult> = emptyList(),
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val reportJson: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class NetworkScannerViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkScannerUiState())
    val uiState: StateFlow<NetworkScannerUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null

    init {
        refreshLocalNetworkInfo()
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.NETWORK_PORT_SCANNER)
        if (staged != null) {
            applyPipePayload(staged)
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun refreshLocalNetworkInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val detected = detectLocalIpv4()
            if (detected != null) {
                val (iface, ip) = detected
                val prefix = ip.split('.').take(3).joinToString(".")
                _uiState.update {
                    it.copy(
                        localIp = ip,
                        localInterfaceName = iface,
                        subnetPrefix = prefix
                    )
                }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        val raw = payload.data.trim()
        val host = runCatching {
            val uri = URI(if ("://" in raw) raw else "http://$raw")
            uri.host ?: raw.substringBefore('/').substringBefore(':')
        }.getOrDefault(raw.substringBefore('/').substringBefore(':'))
        if (host.isNotBlank()) {
            _uiState.update { it.copy(targetHost = host, error = null) }
        }
    }

    fun setTab(tab: ScanTab) = _uiState.update { it.copy(activeTab = tab, error = null) }
    fun setTargetHost(host: String) = _uiState.update { it.copy(targetHost = host, error = null) }
    fun setProfile(profile: PortProfile) = _uiState.update { it.copy(selectedProfile = profile, error = null) }
    fun setRangeStart(v: String) = _uiState.update { it.copy(rangeStart = v.filter { c -> c.isDigit() }) }
    fun setRangeEnd(v: String) = _uiState.update { it.copy(rangeEnd = v.filter { c -> c.isDigit() }) }
    fun setTimeoutMs(v: String) = _uiState.update { it.copy(timeoutMsText = v.filter { c -> c.isDigit() }) }

    fun selectHostForPortScan(ip: String) {
        _uiState.update { it.copy(targetHost = ip, activeTab = ScanTab.PORT_SCAN, error = null) }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanning = false) }
    }

    fun startPortScan() {
        val state = _uiState.value
        val host = state.targetHost.trim()
        if (host.isBlank()) {
            _uiState.update { it.copy(error = "Target host or IP is required") }
            return
        }
        val timeout = state.timeoutMsText.toIntOrNull()?.coerceIn(100, 3000) ?: 350

        val ports: List<Int> = if (state.selectedProfile == PortProfile.CUSTOM) {
            val start = state.rangeStart.toIntOrNull()?.coerceIn(1, 65535) ?: 1
            val end = state.rangeEnd.toIntOrNull()?.coerceIn(1, 65535) ?: 1024
            if (start > end) {
                _uiState.update { it.copy(error = "Start port must be <= end port") }
                return
            }
            if (end - start > 2048) {
                _uiState.update { it.copy(error = "Range capped at 2048 ports per scan for responsiveness") }
                return
            }
            (start..end).toList()
        } else {
            state.selectedProfile.ports
        }

        scanJob?.cancel()
        _uiState.update {
            it.copy(
                isScanning = true,
                progress = 0f,
                openPorts = emptyList(),
                error = null
            )
        }

        scanJob = viewModelScope.launch(Dispatchers.IO) {
            val resolvedIp = runCatching { InetAddress.getByName(host).hostAddress ?: host }.getOrDefault(host)
            val semaphore = Semaphore(48)
            val total = ports.size.coerceAtLeast(1)
            var completed = 0
            val found = mutableListOf<OpenPortResult>()

            coroutineScope {
                ports.map { port ->
                    async {
                        semaphore.withPermit {
                            if (!isActive) return@withPermit
                            val startNs = System.nanoTime()
                            val isOpen = runCatching {
                                Socket().use { socket ->
                                    socket.connect(InetSocketAddress(resolvedIp, port), timeout)
                                }
                                true
                            }.getOrDefault(false)
                            val rtt = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                            synchronized(found) {
                                completed++
                                if (isOpen) {
                                    found.add(OpenPortResult(port, knownService(port), rtt))
                                    found.sortBy { it.port }
                                }
                                val snapshot = found.toList()
                                _uiState.update {
                                    it.copy(
                                        progress = completed.toFloat() / total.toFloat(),
                                        openPorts = snapshot
                                    )
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            val json = JSONObject().apply {
                put("target", host)
                put("resolvedIp", resolvedIp)
                put("openPorts", JSONArray().apply {
                    found.forEach { p ->
                        put(JSONObject().apply {
                            put("port", p.port)
                            put("service", p.service)
                            put("rttMs", p.rttMs)
                        })
                    }
                })
            }.toString(2)

            _uiState.update { it.copy(isScanning = false, progress = 1f, reportJson = json) }
            toolPipeEngine.stageOutput(PipePayload(json, PipePayload.MIME_JSON, DevToolId.NETWORK_PORT_SCANNER.id))
        }
    }

    fun startSubnetScan() {
        val state = _uiState.value
        val prefix = state.subnetPrefix.trim()
        if (!Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$").matches(prefix)) {
            _uiState.update { it.copy(error = "Invalid /24 subnet prefix (e.g. 192.168.1)") }
            return
        }
        val timeout = state.timeoutMsText.toIntOrNull()?.coerceIn(100, 2000) ?: 300

        scanJob?.cancel()
        _uiState.update {
            it.copy(
                isScanning = true,
                progress = 0f,
                discoveredHosts = emptyList(),
                error = null
            )
        }

        scanJob = viewModelScope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(32)
            val probePorts = listOf(80, 443, 22, 8080)
            val total = 254
            var completed = 0
            val hosts = mutableListOf<DiscoveredHost>()

            coroutineScope {
                (1..254).map { lastOctet ->
                    async {
                        semaphore.withPermit {
                            if (!isActive) return@withPermit
                            val ip = "$prefix.$lastOctet"
                            val startNs = System.nanoTime()
                            val addr = runCatching { InetAddress.getByName(ip) }.getOrNull()
                            val reachable = addr?.let { runCatching { it.isReachable(timeout) }.getOrDefault(false) } ?: false
                            val openProbe = mutableListOf<Int>()
                            for (p in probePorts) {
                                if (!isActive) break
                                val ok = runCatching {
                                    Socket().use { s -> s.connect(InetSocketAddress(ip, p), timeout / 2) }
                                    true
                                }.getOrDefault(false)
                                if (ok) openProbe.add(p)
                            }
                            val rtt = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                            synchronized(hosts) {
                                completed++
                                if (reachable || openProbe.isNotEmpty() || ip == state.localIp) {
                                    val hostName = addr?.canonicalHostName?.takeIf { it != ip } ?: "LAN Host"
                                    hosts.add(DiscoveredHost(ip, hostName, rtt, openProbe))
                                    hosts.sortBy { it.ip.substringAfterLast('.').toIntOrNull() ?: 0 }
                                }
                                val snapshot = hosts.toList()
                                _uiState.update {
                                    it.copy(
                                        progress = completed.toFloat() / total.toFloat(),
                                        discoveredHosts = snapshot
                                    )
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            val json = JSONObject().apply {
                put("subnet", "$prefix.0/24")
                put("hosts", JSONArray().apply {
                    hosts.forEach { h ->
                        put(JSONObject().apply {
                            put("ip", h.ip)
                            put("hostname", h.hostname)
                            put("rttMs", h.rttMs)
                            put("ports", JSONArray(h.openHintPorts))
                        })
                    }
                })
            }.toString(2)

            _uiState.update { it.copy(isScanning = false, progress = 1f, reportJson = json) }
            toolPipeEngine.stageOutput(PipePayload(json, PipePayload.MIME_JSON, DevToolId.NETWORK_PORT_SCANNER.id))
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val json = _uiState.value.reportJson
        return if (json.isBlank()) null else PipePayload(json, PipePayload.MIME_JSON, DevToolId.NETWORK_PORT_SCANNER.id)
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
    }

    private fun detectLocalIpv4(): Pair<String, String>? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        return iface.name to ip
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun knownService(port: Int): String = when (port) {
        21 -> "FTP"
        22 -> "SSH"
        25 -> "SMTP"
        53 -> "DNS"
        80 -> "HTTP"
        443 -> "HTTPS"
        1433 -> "MSSQL"
        3000, 3001 -> "Node/Dev"
        3306 -> "MySQL"
        4200 -> "Angular"
        5000 -> "Flask/Dev"
        5173 -> "Vite"
        5432 -> "PostgreSQL"
        6379 -> "Redis"
        8000 -> "HTTP-Dev"
        8080, 8081 -> "HTTP-Alt"
        8443 -> "HTTPS-Alt"
        9000 -> "Sonar/PHP"
        9200 -> "Elasticsearch"
        27017 -> "MongoDB"
        else -> "TCP"
    }
}
