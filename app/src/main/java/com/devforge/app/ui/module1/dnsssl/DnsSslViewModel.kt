package com.devforge.app.ui.module1.dnsssl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection

enum class DohProvider(val label: String, val endpoint: String) {
    CLOUDFLARE("Cloudflare 1.1.1.1", "https://cloudflare-dns.com/dns-query"),
    GOOGLE("Google 8.8.8.8", "https://dns.google/resolve")
}

data class DnsRecordItem(
    val type: String,
    val name: String,
    val ttl: Int,
    val value: String
)

data class SslCertificateInfo(
    val subject: String,
    val issuer: String,
    val serialHex: String,
    val validFrom: String,
    val validUntil: String,
    val daysRemaining: Long,
    val signatureAlgorithm: String,
    val sha256Fingerprint: String,
    val sans: List<String>
)

data class RdapInfo(
    val registrar: String,
    val statuses: List<String>,
    val registeredAt: String,
    val expiresAt: String,
    val nameservers: List<String>
)

data class DnsSslUiState(
    val hostInput: String = "github.com",
    val dohProvider: DohProvider = DohProvider.CLOUDFLARE,
    val isLoading: Boolean = false,
    val error: String? = null,
    val dnsRecords: List<DnsRecordItem> = emptyList(),
    val sslInfo: SslCertificateInfo? = null,
    val rdapInfo: RdapInfo? = null,
    val reportJson: String = "",
    val activePipe: PipePayload? = null
)

@HiltViewModel
class DnsSslViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(DnsSslUiState())
    val uiState: StateFlow<DnsSslUiState> = _uiState.asStateFlow()

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.DNS_SSL_INSPECTOR)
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
        val host = extractHost(payload.data)
        if (host.isNotBlank()) {
            _uiState.update { it.copy(hostInput = host, error = null) }
        }
    }

    fun setHostInput(input: String) = _uiState.update { it.copy(hostInput = input, error = null) }
    fun setDohProvider(provider: DohProvider) = _uiState.update { it.copy(dohProvider = provider) }

    fun inspectDomain() {
        val host = extractHost(_uiState.value.hostInput)
        if (!isValidHost(host)) {
            _uiState.update { it.copy(error = "Enter a valid domain name (e.g. github.com)") }
            return
        }

        val provider = _uiState.value.dohProvider
        _uiState.update { it.copy(hostInput = host, isLoading = true, error = null) }

        viewModelScope.launch {
            val (records, ssl, rdap) = withContext(Dispatchers.IO) {
                coroutineScope {
                    val dnsDeferred = async { fetchAllDnsRecords(host, provider) }
                    val sslDeferred = async { fetchSslCertificate(host) }
                    val rdapDeferred = async { fetchRdap(host) }
                    Triple(dnsDeferred.await(), sslDeferred.await(), rdapDeferred.await())
                }
            }

            val jsonReport = buildReportJson(host, records, ssl, rdap)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    dnsRecords = records,
                    sslInfo = ssl,
                    rdapInfo = rdap,
                    reportJson = jsonReport,
                    error = if (records.isEmpty() && ssl == null && rdap == null) {
                        "Unable to reach DoH, TLS, or RDAP endpoints for $host"
                    } else null
                )
            }
            if (jsonReport.isNotBlank()) {
                toolPipeEngine.stageOutput(
                    PipePayload(jsonReport, PipePayload.MIME_JSON, DevToolId.DNS_SSL_INSPECTOR.id)
                )
            }
        }
    }

    private suspend fun fetchAllDnsRecords(host: String, provider: DohProvider): List<DnsRecordItem> =
        coroutineScope {
            val types = listOf("A", "AAAA", "MX", "TXT", "CNAME", "NS")
            types.map { recordType ->
                async(Dispatchers.IO) {
                    runCatching {
                        val encodedName = URLEncoder.encode(host, "UTF-8")
                        val url = "${provider.endpoint}?name=$encodedName&type=$recordType"
                        val req = Request.Builder()
                            .url(url)
                            .addHeader("Accept", "application/dns-json")
                            .build()
                        okHttpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList<DnsRecordItem>()
                            val body = resp.body?.string().orEmpty()
                            val json = JSONObject(body)
                            val answers = json.optJSONArray("Answer") ?: return@use emptyList<DnsRecordItem>()
                            (0 until answers.length()).map { idx ->
                                val item = answers.getJSONObject(idx)
                                DnsRecordItem(
                                    type = recordType,
                                    name = item.optString("name", host),
                                    ttl = item.optInt("TTL", 0),
                                    value = item.optString("data", "")
                                )
                            }
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }

    private fun fetchSslCertificate(host: String): SslCertificateInfo? {
        return runCatching {
            val conn = (URL("https://$host").openConnection() as HttpsURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "HEAD"
            }
            try {
                conn.connect()
                val cert = conn.serverCertificates.firstOrNull() as? X509Certificate ?: return null
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val now = System.currentTimeMillis()
                val daysLeft = TimeUnit.MILLISECONDS.toDays(cert.notAfter.time - now)
                val sha256 = MessageDigest.getInstance("SHA-256")
                    .digest(cert.encoded)
                    .joinToString(":") { "%02X".format(it) }

                val sans = runCatching {
                    cert.subjectAlternativeNames?.mapNotNull { entry ->
                        entry.getOrNull(1)?.toString()
                    } ?: emptyList()
                }.getOrDefault(emptyList())

                SslCertificateInfo(
                    subject = cert.subjectX500Principal.name,
                    issuer = cert.issuerX500Principal.name,
                    serialHex = cert.serialNumber.toString(16).uppercase(Locale.US),
                    validFrom = fmt.format(Date(cert.notBefore.time)),
                    validUntil = fmt.format(Date(cert.notAfter.time)),
                    daysRemaining = daysLeft,
                    signatureAlgorithm = cert.sigAlgName,
                    sha256Fingerprint = sha256,
                    sans = sans.take(12)
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchRdap(host: String): RdapInfo? {
        val parts = host.split('.')
        val apex = if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
        return runCatching {
            val req = Request.Builder()
                .url("https://rdap.org/domain/${URLEncoder.encode(apex, "UTF-8")}")
                .addHeader("Accept", "application/rdap+json, application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val statuses = mutableListOf<String>()
                json.optJSONArray("status")?.let { arr ->
                    for (i in 0 until arr.length()) statuses.add(arr.optString(i))
                }

                var registered = "Unknown"
                var expires = "Unknown"
                json.optJSONArray("events")?.let { events ->
                    for (i in 0 until events.length()) {
                        val ev = events.getJSONObject(i)
                        when (ev.optString("eventAction")) {
                            "registration" -> registered = ev.optString("eventDate").take(10)
                            "expiration" -> expires = ev.optString("eventDate").take(10)
                        }
                    }
                }

                var registrar = "Unavailable"
                json.optJSONArray("entities")?.let { entities ->
                    for (i in 0 until entities.length()) {
                        val ent = entities.getJSONObject(i)
                        val roles = ent.optJSONArray("roles")?.toString().orEmpty()
                        if ("registrar" in roles) {
                            val vcard = ent.optJSONArray("vcardArray")?.optJSONArray(1)
                            if (vcard != null) {
                                for (j in 0 until vcard.length()) {
                                    val prop = vcard.optJSONArray(j)
                                    if (prop?.optString(0) == "fn") {
                                        registrar = prop.optString(3, registrar)
                                    }
                                }
                            }
                        }
                    }
                }

                val nameservers = mutableListOf<String>()
                json.optJSONArray("nameservers")?.let { nsArr ->
                    for (i in 0 until nsArr.length()) {
                        nsArr.optJSONObject(i)?.optString("ldhName")?.let { nameservers.add(it) }
                    }
                }

                RdapInfo(
                    registrar = registrar,
                    statuses = statuses.take(5),
                    registeredAt = registered,
                    expiresAt = expires,
                    nameservers = nameservers.take(6)
                )
            }
        }.getOrNull()
    }

    private fun buildReportJson(
        host: String,
        records: List<DnsRecordItem>,
        ssl: SslCertificateInfo?,
        rdap: RdapInfo?
    ): String {
        val root = JSONObject().apply {
            put("host", host)
            put("dnsRecords", JSONArray().apply {
                records.forEach { rec ->
                    put(JSONObject().apply {
                        put("type", rec.type)
                        put("ttl", rec.ttl)
                        put("value", rec.value)
                    })
                }
            })
            if (ssl != null) {
                put("ssl", JSONObject().apply {
                    put("subject", ssl.subject)
                    put("issuer", ssl.issuer)
                    put("validUntil", ssl.validUntil)
                    put("daysRemaining", ssl.daysRemaining)
                    put("sha256", ssl.sha256Fingerprint)
                })
            }
            if (rdap != null) {
                put("rdap", JSONObject().apply {
                    put("registrar", rdap.registrar)
                    put("registeredAt", rdap.registeredAt)
                    put("expiresAt", rdap.expiresAt)
                    put("nameservers", JSONArray(rdap.nameservers))
                })
            }
        }
        return root.toString(2)
    }

    fun buildOutputPayload(): PipePayload? {
        val json = _uiState.value.reportJson
        return if (json.isBlank()) null else PipePayload(json, PipePayload.MIME_JSON, DevToolId.DNS_SSL_INSPECTOR.id)
    }

    private fun extractHost(raw: String): String {
        val trimmed = raw.trim()
        return runCatching {
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            URI(withScheme).host ?: trimmed.substringBefore('/').substringBefore(':')
        }.getOrDefault(trimmed.substringBefore('/').substringBefore(':'))
            .lowercase(Locale.US)
    }

    private fun isValidHost(host: String): Boolean {
        if (host.isBlank() || host.length > 253) return false
        return Regex("^[a-z0-9.-]+\\.[a-z]{2,}$").matches(host)
    }
}
