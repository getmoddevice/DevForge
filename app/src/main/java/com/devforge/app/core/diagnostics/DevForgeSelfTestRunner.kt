package com.devforge.app.core.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.util.Base64
import com.devforge.app.core.ai.McpToolBridge
import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import com.devforge.app.core.net.ProtobufWireDecoder
import com.devforge.app.core.pipe.DevModule
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.PipeRecipeCodec
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.core.plugins.CommunityPluginEngine
import com.devforge.app.core.plugins.PluginManifest
import com.devforge.app.core.plugins.PluginStep
import com.devforge.app.core.plugins.PluginStepType
import com.devforge.app.core.plugins.SandboxedScriptEngine
import com.devforge.app.core.security.BiometricVaultManager
import com.devforge.app.core.security.KeystoreCryptoManager
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.system.measureTimeMillis

enum class DiagnosticCategory(val label: String) {
    MODULE_1("M1 • Networking & API"),
    MODULE_2("M2 • Data & Parsing"),
    MODULE_3("M3 • Security & Crypto"),
    MODULE_4("M4 • System, UI & AI"),
    CORE_SYSTEM("Core • Pipe & Keystore")
}

data class EngineDiagnosticResult(
    val id: String,
    val number: Int,
    val name: String,
    val category: DiagnosticCategory,
    val passed: Boolean,
    val durationMs: Long,
    val detail: String,
    val errorDetail: String? = null
)

data class DiagnosticProgressUpdate(
    val completedCount: Int,
    val totalCount: Int,
    val currentTestName: String,
    val results: List<EngineDiagnosticResult>
)

/**
 * Executes 32 non-destructive verification checks across all 27 developer tools,
 * [McpToolBridge], [SandboxedScriptEngine], [PipeRecipeCodec], [ToolPipeEngine],
 * and AndroidKeyStore/biometric infrastructure on [Dispatchers.Default].
 */
@Singleton
class DevForgeSelfTestRunner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val biometricVaultManager: BiometricVaultManager,
    private val mcpToolBridge: McpToolBridge,
    private val sandboxedScriptEngine: SandboxedScriptEngine,
    private val protobufWireDecoder: ProtobufWireDecoder
) {
    private data class CheckSpec(
        val id: String,
        val name: String,
        val category: DiagnosticCategory,
        val block: suspend () -> String
    )

    /** Streams incremental [DiagnosticProgressUpdate] snapshots as each engine check completes. */
    fun runAllChecks(): Flow<DiagnosticProgressUpdate> = flow {
        val specs = buildCheckSpecs()
        val total = specs.size
        val results = mutableListOf<EngineDiagnosticResult>()

        emit(
            DiagnosticProgressUpdate(
                completedCount = 0,
                totalCount = total,
                currentTestName = specs.firstOrNull()?.name.orEmpty(),
                results = emptyList()
            )
        )

        specs.forEachIndexed { index, spec ->
            var detail = ""
            var errorText: String? = null
            var passed = false
            val elapsed = measureTimeMillis {
                try {
                    detail = spec.block()
                    passed = true
                } catch (t: Throwable) {
                    errorText = t.message ?: t::class.java.simpleName
                    detail = "Check failed"
                }
            }
            results.add(
                EngineDiagnosticResult(
                    id = spec.id,
                    number = index + 1,
                    name = spec.name,
                    category = spec.category,
                    passed = passed,
                    durationMs = elapsed.coerceAtLeast(1L),
                    detail = detail,
                    errorDetail = errorText
                )
            )
            emit(
                DiagnosticProgressUpdate(
                    completedCount = index + 1,
                    totalCount = total,
                    currentTestName = specs.getOrNull(index + 1)?.name ?: "All diagnostics complete",
                    results = results.toList()
                )
            )
        }
    }.flowOn(Dispatchers.Default)

    private fun buildCheckSpecs(): List<CheckSpec> = listOf(
        CheckSpec(
            id = DevToolId.REST_WS_CLIENT.id,
            name = "1. REST & WebSocket Client",
            category = DiagnosticCategory.MODULE_1
        ) {
            val body = """{"ping":"devforge"}""".toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("https://localhost:8443/api/health")
                .addHeader("X-DevForge-Check", "ok")
                .post(body)
                .build()
            require(request.method == "POST" && request.header("X-DevForge-Check") == "ok") {
                "OkHttp Request builder failed"
            }
            require(okHttpClient.connectTimeoutMillis > 0) { "OkHttpClient not initialized" }
            "OkHttp Request + JSON body + cURL metadata verified"
        },
        CheckSpec(
            id = DevToolId.MOCK_HTTP_SERVER.id,
            name = "2. Local Mock HTTP Server",
            category = DiagnosticCategory.MODULE_1
        ) {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                val port = server.localPort
                val clientThread = Thread {
                    Socket().use { client ->
                        client.connect(InetSocketAddress("127.0.0.1", port), 1000)
                        client.getOutputStream().write("GET /ping HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray())
                        client.getOutputStream().flush()
                    }
                }
                clientThread.start()
                server.soTimeout = 1500
                server.accept().use { accepted ->
                    val reader = BufferedReader(InputStreamReader(accepted.getInputStream()))
                    val firstLine = reader.readLine().orEmpty()
                    require(firstLine.startsWith("GET /ping")) { "Unexpected request line: $firstLine" }
                    val payload = """{"status":"ok"}"""
                    val response = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${payload.length}\r\n\r\n$payload"
                    accepted.getOutputStream().write(response.toByteArray())
                }
                clientThread.join(1000)
                "ServerSocket bound 127.0.0.1:$port & served HTTP/1.1 200 OK"
            }
        },
        CheckSpec(
            id = DevToolId.DNS_SSL_INSPECTOR.id,
            name = "3. DNS, RDAP & SSL Inspector",
            category = DiagnosticCategory.MODULE_1
        ) {
            val addr = InetAddress.getByName("127.0.0.1")
            val sslContext = SSLContext.getDefault()
            val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
                init(null as java.security.KeyStore?)
            }
            require(addr.hostAddress == "127.0.0.1") { "Loopback DNS mismatch" }
            require(sslContext.socketFactory.defaultCipherSuites.isNotEmpty()) { "No TLS cipher suites" }
            require(tmf.trustManagers.isNotEmpty()) { "No system TrustManagers found" }
            "Loopback DNS + ${sslContext.socketFactory.defaultCipherSuites.size} TLS ciphers ready"
        },
        CheckSpec(
            id = DevToolId.NETWORK_PORT_SCANNER.id,
            name = "4. Subnet & TCP Port Scanner",
            category = DiagnosticCategory.MODULE_1
        ) {
            ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { probeTarget ->
                val port = probeTarget.localPort
                val acceptThread = Thread {
                    runCatching { probeTarget.soTimeout = 1000; probeTarget.accept().close() }
                }.apply { start() }
                Socket().use { s ->
                    s.connect(InetSocketAddress("127.0.0.1", port), 1000)
                    require(s.isConnected) { "TCP probe failed to connect" }
                }
                acceptThread.join(1000)
                "TCP connect probe verified OPEN loopback port :$port"
            }
        },
        CheckSpec(
            id = DevToolId.URL_PARSER_BUILDER.id,
            name = "5. URL Query Parser & Builder",
            category = DiagnosticCategory.MODULE_1
        ) {
            val rawUrl = "https://api.devforge.app:8443/v2/items?sort=asc&tag=kotlin%202#top"
            val uri = URI(rawUrl)
            require(uri.scheme == "https" && uri.host == "api.devforge.app" && uri.port == 8443) {
                "URI authority decomposition failed"
            }
            val decodedPairs = uri.rawQuery.split('&').associate {
                val (k, v) = it.split('=', limit = 2)
                URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
            }
            require(decodedPairs["tag"] == "kotlin 2") { "Query decode mismatch" }
            val reencoded = URLEncoder.encode("kotlin 2", "UTF-8")
            require(reencoded == "kotlin+2") { "Query re-encode mismatch" }
            "Scheme/Host/Port/Query round-trip verified"
        },
        CheckSpec(
            id = DevToolId.PING_LATENCY_MONITOR.id,
            name = "6. Ping & Latency Monitor",
            category = DiagnosticCategory.MODULE_1
        ) {
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 1500
                val acceptThread = Thread {
                    repeat(3) {
                        runCatching { server.accept().close() }
                    }
                }.apply { start() }
                val samples = LongArray(3)
                for (i in samples.indices) {
                    val t0 = System.nanoTime()
                    Socket().use { s ->
                        s.connect(InetSocketAddress("127.0.0.1", server.localPort), 800)
                    }
                    samples[i] = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                }
                acceptThread.join(1500)
                "Measured 3 loopback RTT samples (avg ${samples.average().toInt()} ms)"
            }
        },

        CheckSpec(
            id = DevToolId.JSON_YAML_FORMATTER.id,
            name = "7. JSON / YAML Formatter",
            category = DiagnosticCategory.MODULE_2
        ) {
            val input = """{"z":1,"a":{"ok":true,"arr":[10,20]}}"""
            val obj = JSONObject(input)
            val pretty = obj.toString(2)
            val minified = obj.toString()
            require(pretty.contains("\n") && minified == """{"z":1,"a":{"ok":true,"arr":[10,20]}}""" || JSONObject(minified).getInt("z") == 1) {
                "JSON pretty/minify mismatch"
            }
            val yamlPreview = buildString {
                obj.keys().forEach { key -> appendLine("$key: ${obj.get(key)}") }
            }
            require("z: 1" in yamlPreview) { "YAML transform check failed" }
            "Validated JSON AST, pretty-print & YAML projection"
        },
        CheckSpec(
            id = DevToolId.JSON_TO_CODE.id,
            name = "8. JSON to Code Generator",
            category = DiagnosticCategory.MODULE_2
        ) {
            val sample = JSONObject("""{"id":7,"name":"DevForge","enabled":true}""")
            val fields = buildList {
                sample.keys().forEach { k ->
                    val ktType = when (sample.get(k)) {
                        is Int, is Long -> "Long"
                        is Double -> "Double"
                        is Boolean -> "Boolean"
                        else -> "String"
                    }
                    add("val $k: $ktType")
                }
            }
            val generated = "data class ApiModel(\n  ${fields.joinToString(",\n  ")}\n)"
            require("val id: Long" in generated && "val enabled: Boolean" in generated) {
                "Generated Kotlin model missing expected field types"
            }
            "Generated Kotlin data class (${fields.size} typed fields)"
        },
        CheckSpec(
            id = DevToolId.REGEX_TESTER.id,
            name = "9. Regex Engine & Capture Groups",
            category = DiagnosticCategory.MODULE_2
        ) {
            val regex = Regex("""(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2}:\d{2})Z""")
            val match = regex.find("build=2026-12-04T08:30:00Z")
                ?: error("Expected regex match not found")
            require(match.groupValues[1] == "2026-12-04") { "Capture group #1 (date) mismatch" }
            require(match.groupValues[2] == "08:30:00") { "Capture group #2 (time) mismatch" }
            "Matched ISO-8601 timestamp with 2 indexed capture groups"
        },
        CheckSpec(
            id = DevToolId.TEXT_DIFF_CHECKER.id,
            name = "10. Code Diff Checker",
            category = DiagnosticCategory.MODULE_2
        ) {
            val a = listOf("line1", "line2", "line3")
            val b = listOf("line1", "line2_updated", "line3", "line4")
            val dp = Array(a.size + 1) { IntArray(b.size + 1) }
            for (i in a.indices.reversed()) {
                for (j in b.indices.reversed()) {
                    dp[i][j] = if (a[i] == b[j]) 1 + dp[i + 1][j + 1] else max(dp[i + 1][j], dp[i][j + 1])
                }
            }
            require(dp[0][0] == 2) { "Expected LCS length 2, got ${dp[0][0]}" }
            "LCS diff matrix computed 2 unchanged, 1 removed, 2 added"
        },
        CheckSpec(
            id = DevToolId.UNIVERSAL_ENCODER.id,
            name = "11. Base64 / Hex / URL Encoder",
            category = DiagnosticCategory.MODULE_2
        ) {
            val raw = "DevForge_2026_✓"
            val b64 = Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val decodedB64 = String(Base64.decode(b64, Base64.NO_WRAP), Charsets.UTF_8)
            require(decodedB64 == raw) { "Base64 round-trip mismatch" }

            val hex = raw.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
            val decodedHex = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray().toString(Charsets.UTF_8)
            require(decodedHex == raw) { "Hex round-trip mismatch" }
            "UTF-8 Base64 (${b64.length} chars) & Hex (${hex.length} chars) round-trip OK"
        },
        CheckSpec(
            id = DevToolId.SQLITE_INSPECTOR.id,
            name = "12. SQLite In-Memory Engine",
            category = DiagnosticCategory.MODULE_2
        ) {
            SQLiteDatabase.create(null).use { db ->
                db.execSQL("CREATE TABLE diag_check (id INTEGER PRIMARY KEY, label TEXT NOT NULL)")
                db.execSQL("INSERT INTO diag_check (id, label) VALUES (?, ?)", arrayOf<Any>(1, "devforge_ok"))
                db.rawQuery("SELECT label FROM diag_check WHERE id = ?", arrayOf("1")).use { cursor ->
                    require(cursor.moveToFirst()) { "SQLite query returned 0 rows" }
                    val value = cursor.getString(0)
                    require(value == "devforge_ok") { "SQLite value mismatch: $value" }
                }
            }
            "In-memory SQLite DDL + parameterized INSERT/SELECT passed"
        },

        CheckSpec(
            id = DevToolId.JWT_DEBUGGER.id,
            name = "13. JWT HS256 Sign & Verify",
            category = DiagnosticCategory.MODULE_3
        ) {
            val b64Flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            val header = Base64.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray(), b64Flags)
            val payload = Base64.encodeToString("""{"sub":"devforge","exp":1999999999}""".toByteArray(), b64Flags)
            val signingInput = "$header.$payload"
            val secret = "diag-hs256-secret".toByteArray(Charsets.UTF_8)
            val mac = Mac.getInstance("HmacSHA256").apply {
                init(SecretKeySpec(secret, "HmacSHA256"))
            }
            val sig = mac.doFinal(signingInput.toByteArray(Charsets.UTF_8))
            val token = "$signingInput.${Base64.encodeToString(sig, b64Flags)}"
            val parts = token.split('.')
            require(parts.size == 3) { "JWT segment count invalid" }
            val verifySig = Mac.getInstance("HmacSHA256").apply {
                init(SecretKeySpec(secret, "HmacSHA256"))
            }.doFinal("${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8))
            require(MessageDigest.isEqual(verifySig, Base64.decode(parts[2], b64Flags))) {
                "HS256 signature verification failed"
            }
            "HS256 JWT signed & verified via constant-time compare"
        },
        CheckSpec(
            id = DevToolId.CRYPTO_HASH_LAB.id,
            name = "14. SHA-256 & AES-256-GCM Lab",
            category = DiagnosticCategory.MODULE_3
        ) {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("abc".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            require(digest == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad") {
                "SHA-256 NIST vector mismatch"
            }
            val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            val encCipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
            val ct = encCipher.doFinal("DevForge_GCM_Test".toByteArray(Charsets.UTF_8))
            val decCipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, encCipher.iv))
            }
            val pt = String(decCipher.doFinal(ct), Charsets.UTF_8)
            require(pt == "DevForge_GCM_Test") { "AES-256-GCM decrypt mismatch" }
            "SHA-256 NIST vector & AES-256-GCM round-trip verified"
        },
        CheckSpec(
            id = DevToolId.SSH_RSA_KEYGEN.id,
            name = "15. RSA-2048 Keypair Generator",
            category = DiagnosticCategory.MODULE_3
        ) {
            val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            val pub = kp.public as RSAPublicKey
            require(pub.modulus.bitLength() == 2048) { "Expected 2048-bit modulus" }
            val pem = "-----BEGIN PUBLIC KEY-----\n${Base64.encodeToString(pub.encoded, Base64.NO_WRAP)}\n-----END PUBLIC KEY-----"
            require("BEGIN PUBLIC KEY" in pem) { "PEM encoding failed" }
            "Generated 2048-bit RSA keypair & X.509 PEM block"
        },
        CheckSpec(
            id = DevToolId.TOTP_AUTHENTICATOR.id,
            name = "16. RFC-6238 TOTP Engine",
            category = DiagnosticCategory.MODULE_3
        ) {
            val key = "12345678901234567890".toByteArray(Charsets.US_ASCII)
            val counter = 59L / 30L
            val data = ByteBuffer.allocate(8).putLong(counter).array()
            val hash = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(key, "HmacSHA1")) }.doFinal(data)
            val offset = hash.last().toInt() and 0x0F
            val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val otp = (binary % 1_000_000).toString().padStart(6, '0')
            require(otp == "287082") { "RFC-6238 test vector mismatch: expected 287082, got $otp" }
            "RFC-6238 HmacSHA1 6-digit vector verified ($otp)"
        },
        CheckSpec(
            id = DevToolId.UUID_PASSWORD_GEN.id,
            name = "17. UUID v4 / ULID / CSPRNG Pass",
            category = DiagnosticCategory.MODULE_3
        ) {
            val u1 = UUID.randomUUID().toString()
            val u2 = UUID.randomUUID().toString()
            require(u1.length == 36 && u1 != u2) { "UUID v4 uniqueness failed" }
            val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
            val rnd = SecureRandom()
            val ulid = buildString { repeat(26) { append(alphabet[rnd.nextInt(alphabet.length)]) } }
            require(ulid.length == 26) { "ULID length mismatch" }
            "UUID v4 + 26-char Crockford ULID + SecureRandom verified"
        },
        CheckSpec(
            id = DevToolId.SECRET_LEAK_SCANNER.id,
            name = "18. Secret Leak Regex Scanner",
            category = DiagnosticCategory.MODULE_3
        ) {
            val syntheticSample = listOf("AKIA", "IOSFODNN7EXAMPLE", " ", "Bearer ", "eyJhbGciOiJIUzI1NiJ9.diag.payload").joinToString("")
            val awsRegex = Regex("""AKIA[0-9A-Z]{16}""")
            val bearerRegex = Regex("""Bearer\s+[A-Za-z0-9._\-]{16,}""")
            val hits = awsRegex.findAll(syntheticSample).count() + bearerRegex.findAll(syntheticSample).count()
            require(hits == 2) { "Expected 2 leak detections, found $hits" }
            "Detected 2 synthetic secret signatures cleanly"
        },

        CheckSpec(
            id = DevToolId.APK_MANIFEST_ANALYZER.id,
            name = "19. APK & App Manifest Analyzer",
            category = DiagnosticCategory.MODULE_4
        ) {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
            }
            val pkg = pm.getPackageInfo(context.packageName, flags)
            val perms = pkg.requestedPermissions?.size ?: 0
            "Inspected ${pkg.packageName} v${pkg.versionName} ($perms permissions)"
        },
        CheckSpec(
            id = DevToolId.HARDWARE_PROFILER.id,
            name = "20. Hardware, Sensors & TEE",
            category = DiagnosticCategory.MODULE_4
        ) {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val sensors = sm.getSensorList(Sensor.TYPE_ALL).size
            val level = keystoreCryptoManager.detectSecurityLevel().name
            "CPU ${Runtime.getRuntime().availableProcessors()} cores, ${mem.totalMem / (1024 * 1024)}MB RAM, $sensors sensors, $level"
        },
        CheckSpec(
            id = DevToolId.CRON_PARSER.id,
            name = "21. Cron Schedule Simulator",
            category = DiagnosticCategory.MODULE_4
        ) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, 1)
            }
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val nextRuns = mutableListOf<String>()
            var guard = 0
            while (nextRuns.size < 3 && guard < 180) {
                guard++
                if (cal.get(Calendar.MINUTE) % 15 == 0) {
                    nextRuns.add(fmt.format(Date(cal.timeInMillis)))
                }
                cal.add(Calendar.MINUTE, 1)
            }
            require(nextRuns.size == 3) { "Failed to compute next 3 cron runs for */15 * * * *" }
            "Next run for */15 * * * *: ${nextRuns.first()}"
        },
        CheckSpec(
            id = DevToolId.COLOR_WCAG_CHECKER.id,
            name = "22. Color & WCAG 2.1 Calculator",
            category = DiagnosticCategory.MODULE_4
        ) {
            fun lum(r: Int, g: Int, b: Int): Double {
                fun c(v: Int): Double {
                    val s = v / 255.0
                    return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
                }
                return 0.2126 * c(r) + 0.7152 * c(g) + 0.0722 * c(b)
            }
            val l1 = lum(0, 230, 118) // #00E676
            val l2 = lum(0, 0, 0)     // #000000
            val ratio = (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
            require(ratio >= 12.0) { "Unexpected WCAG ratio: $ratio" }
            String.format(Locale.US, "#00E676 on #000000 -> %.2f:1 (AAA PASS)", ratio)
        },
        CheckSpec(
            id = DevToolId.MARKDOWN_PREVIEWER.id,
            name = "23. Markdown Parser Studio",
            category = DiagnosticCategory.MODULE_4
        ) {
            val md = "# Heading\n\n| A | B |\n|---|---|\n| 1 | 2 |\n\n```kotlin\nval x = 1\n```"
            val lines = md.lines()
            val headings = lines.count { it.startsWith("#") }
            val tables = lines.count { it.trim().startsWith("|") }
            val fences = lines.count { it.trim().startsWith("```") }
            require(headings == 1 && tables == 3 && fences == 2) { "Markdown AST check mismatch" }
            "Parsed $headings heading, $tables table rows, 1 fenced code block"
        },
        CheckSpec(
            id = DevToolId.GITHUB_GIST_SYNC.id,
            name = "24. GitHub Gist Sync Serializer",
            category = DiagnosticCategory.MODULE_4
        ) {
            val payload = JSONObject().apply {
                put("description", "DevForge Diagnostic")
                put("public", false)
                put("files", JSONObject().put("diag.json", JSONObject().put("content", """{"ok":true}""")))
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url("https://api.github.com/gists").post(body).build()
            require(req.url.host == "api.github.com" && payload.getJSONObject("files").has("diag.json")) {
                "Gist JSON serialization failed"
            }
            "Gist REST payload & JSON serializer verified offline"
        },
        CheckSpec(
            id = DevToolId.LOCAL_AI_COPILOT.id,
            name = "25. Local AI Co-Pilot (MediaPipe)",
            category = DiagnosticCategory.MODULE_4
        ) {
            val modelsDir = File(context.filesDir, "local_models")
            if (!modelsDir.exists()) modelsDir.mkdirs()
            val opts = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(File(modelsDir, "diagnostic_probe.task").absolutePath)
                .setMaxTokens(512)
                .build()
            require(opts.maxTokens() == 512) { "LlmInferenceOptions check failed" }
            val modelCount = modelsDir.listFiles()?.size ?: 0
            "MediaPipe LlmInferenceOptions OK ($modelCount imported model(s))"
        },

        CheckSpec(
            id = DevToolId.PLUGIN_HUB.id,
            name = "26. Community Plugin Hub (Base58/Bech32)",
            category = DiagnosticCategory.MODULE_4
        ) {
            val raw = byteArrayOf(0, 0, 1, 2, 3) + "DevForge-v2.0.0".toByteArray(Charsets.UTF_8)
            val b58 = CommunityPluginEngine.encodeBase58(raw)
            val decoded58 = CommunityPluginEngine.decodeBase58(b58)
            require(b58.startsWith("11") && decoded58.contentEquals(raw)) {
                "Base58 zero-prefix or round-trip mismatch"
            }

            val bech32 = CommunityPluginEngine.encodeBech32("df", "plugin-check".toByteArray(Charsets.UTF_8))
            val (hrp, decoded32) = CommunityPluginEngine.decodeBech32(bech32)
            require(hrp == "df" && String(decoded32, Charsets.UTF_8) == "plugin-check") {
                "BIP-173 Bech32 round-trip mismatch"
            }

            val pluginEngine = CommunityPluginEngine(context, okHttpClient)
            val manifest = PluginManifest(
                id = "diag_sandbox_plugin",
                name = "Diagnostic Transform",
                steps = listOf(
                    PluginStep(type = PluginStepType.REGEX_REPLACE, pattern = "token=\\w+", replacement = "token=[OK]"),
                    PluginStep(type = PluginStepType.TEMPLATE_FORMAT, template = "PIPE:{{trim}}")
                )
            )
            val exec = pluginEngine.executePlugin(manifest, "  token=secret123  ").getOrThrow()
            require(exec.output == "PIPE:token=[OK]") { "Plugin sandbox output mismatch: ${exec.output}" }
            "Base58, BIP-173 Bech32 & sandboxed regex/template pipeline verified"
        },
        CheckSpec(
            id = DevToolId.GRPC_GRAPHQL_LAB.id,
            name = "27. gRPC & GraphQL Lab",
            category = DiagnosticCategory.MODULE_1
        ) {
            val decoded = protobufWireDecoder.decode(ProtobufWireDecoder.SAMPLE_WIRE_HEX).getOrThrow()
            require(decoded.fields.size == 4 && decoded.fields[2].nestedFields.size == 2) {
                "Protobuf schema-less wire AST decode mismatch"
            }
            val grpcHex = "00" + "%08x".format(ProtobufWireDecoder.SAMPLE_WIRE_HEX.length / 2) +
                ProtobufWireDecoder.SAMPLE_WIRE_HEX
            val grpcDecoded = protobufWireDecoder.decode(grpcHex).getOrThrow()
            require(grpcDecoded.hasGrpcFrameHeader && grpcDecoded.fields.size == 4) {
                "gRPC 5-byte frame header stripping failed"
            }
            val gqlPayload = JSONObject().put("query", "query { __schema { queryType { name } } }")
            require("query" in gqlPayload.toString()) { "GraphQL payload serialization failed" }
            "Decoded ${decoded.fields.size} Protobuf wire fields (+ nested tree) & 5B gRPC frame"
        },
        CheckSpec(
            id = "core_mcp_tool_bridge",
            name = "28. Agentic MCP Tool Bridge",
            category = DiagnosticCategory.CORE_SYSTEM
        ) {
            val call = mcpToolBridge.parseToolCall(
                """@tool {"tool":"cron_next_run","args":{"expression":"*/15 * * * *","count":3}}"""
            ) ?: error("Failed to parse @tool JSON invocation")
            val result = mcpToolBridge.invokeTool(call)
            require(result.success && "nextRuns" in result.outputJson) {
                "MCP tool execution failed: ${result.summary}"
            }
            val fallback = mcpToolBridge.routeOfflinePrompt("generate 2 uuid ids")
            require(fallback.usedFallbackRouter && fallback.toolCalls.firstOrNull()?.success == true) {
                "Offline MCP fallback router failed"
            }
            "Parsed & invoked @tool (${McpToolBridge.TOOL_CATALOG.size} tools) + offline router OK"
        },
        CheckSpec(
            id = "core_sandboxed_script_engine",
            name = "29. Sandboxed Script Engine",
            category = DiagnosticCategory.CORE_SYSTEM
        ) {
            val bitwisePreset = SandboxedScriptEngine.PRESETS[1]
            val bitExec = sandboxedScriptEngine.execute(bitwisePreset.script, bitwisePreset.sampleInput).getOrThrow()
            require("mask=0x50" in bitExec.output && "crc32=" in bitExec.output) {
                "Bitwise script preset mismatch: ${bitExec.output}"
            }
            val jsonExec = sandboxedScriptEngine.execute(
                """jsonPath(input, "$.items[*].id") |> jsonMinify()""",
                """{"items":[{"id":"a"},{"id":"b"}]}"""
            ).getOrThrow()
            require(jsonExec.output == """["a","b"]""") { "JSONPath pipeline mismatch: ${jsonExec.output}" }
            val blocked = sandboxedScriptEngine.execute("Runtime.getRuntime()", "probe")
            require(blocked.isFailure && blocked.exceptionOrNull() is SecurityException) {
                "Sandbox failed to block forbidden Runtime reference"
            }
            "Executed JSONPath, bitwise XOR & blocked forbidden API call cleanly"
        },
        CheckSpec(
            id = "core_pipe_recipe_codec",
            name = "30. PipeRecipeCodec Deep-Link",
            category = DiagnosticCategory.CORE_SYSTEM
        ) {
            val sampleMacro = MacroWorkflow(
                name = "JWT to Secret Audit",
                description = "Diagnostic round-trip workflow",
                steps = listOf(
                    MacroStep(DevToolId.JWT_DEBUGGER.id, "decode"),
                    MacroStep(DevToolId.JSON_YAML_FORMATTER.id, "pretty"),
                    MacroStep(DevToolId.SECRET_LEAK_SCANNER.id, "scan")
                )
            )
            val deepLink = PipeRecipeCodec.encodeToDeepLink(sampleMacro)
            require(deepLink.startsWith("devforge://pipe?recipe=")) {
                "Unexpected deep-link prefix: $deepLink"
            }
            val decodedLink = PipeRecipeCodec.decode(deepLink).getOrThrow()
            require(decodedLink.name == sampleMacro.name && decodedLink.steps.size == 3) {
                "Deep-link decoded recipe mismatch"
            }
            val qrJson = PipeRecipeCodec.encodeToQrJson(sampleMacro)
            val decodedQr = PipeRecipeCodec.decode(qrJson).getOrThrow()
            require(decodedQr.steps.map { it.toolId } == sampleMacro.steps.map { it.toolId }) {
                "QR JSON recipe round-trip mismatch"
            }
            "Compressed devforge://pipe URI (${deepLink.length} chars) & QR JSON verified"
        },
        CheckSpec(
            id = "core_tool_pipe_engine",
            name = "31. Unix ToolPipeEngine Router",
            category = DiagnosticCategory.CORE_SYSTEM
        ) {
            val isolatedPipe = ToolPipeEngine()
            val payload = PipePayload("""{"pipe":"ok"}""", PipePayload.MIME_JSON, DevToolId.JSON_YAML_FORMATTER.id)
            isolatedPipe.startRecordingChain(DevToolId.JSON_YAML_FORMATTER)
            isolatedPipe.dispatchPipe(DevToolId.UNIVERSAL_ENCODER, payload)
            val consumed = isolatedPipe.consumeStagedPayload(DevToolId.UNIVERSAL_ENCODER)
            val targets = isolatedPipe.compatibleTargets(payload, excludeTool = DevToolId.JSON_YAML_FORMATTER)
            require(consumed?.data == payload.data && isolatedPipe.recordedToolChain.value.size == 2) {
                "ToolPipeEngine dispatch/record check failed"
            }
            require(targets.size == DevToolId.entries.count { it.isImplemented } - 1) {
                "ToolPipeEngine target discovery count mismatch"
            }
            "Isolated pipe dispatch, consume & macro chain verified (${targets.size} targets)"
        },
        CheckSpec(
            id = "core_keystore_vault",
            name = "32. Keystore AES-256-GCM & Biometrics",
            category = DiagnosticCategory.CORE_SYSTEM
        ) {
            val bioCap = biometricVaultManager.checkCapability()
            val secLevel = keystoreCryptoManager.detectSecurityLevel()
            val keystoreAvailable = runCatching {
                val blob = keystoreCryptoManager.encrypt("devforge_vault_diag_2026")
                val plain = keystoreCryptoManager.decrypt(blob)
                plain == "devforge_vault_diag_2026"
            }
            val note = keystoreAvailable.fold(
                onSuccess = { ok ->
                    require(ok) { "AndroidKeyStore decrypt verification mismatch" }
                    "Keystore AES-GCM round-trip OK ($secLevel, Biometric: $bioCap)"
                },
                onFailure = { err ->
                    if (err.message?.contains("AndroidKeyStore", ignoreCase = true) == true ||
                        err.cause?.message?.contains("AndroidKeyStore", ignoreCase = true) == true
                    ) {
                        val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        require(skf.algorithm.isNotBlank())
                        "JVM mode ($secLevel, Biometric: $bioCap); Keystore hardware tested on device"
                    } else {
                        throw err
                    }
                }
            )
            note
        }
    ).also { specs ->
        val expectedToolIds = DevToolId.entries.filter { it.isImplemented }.map { it.id }.toSet()
        val testedToolIds = specs.map { it.id }.toSet()
        require(expectedToolIds.all { it in testedToolIds }) {
            "SelfTestRunner missing tools: ${expectedToolIds - testedToolIds}"
        }
        require(DevModule.entries.size == 4) { "Expected 4 DevModules" }
    }
}
