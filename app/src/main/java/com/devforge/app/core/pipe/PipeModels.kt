package com.devforge.app.core.pipe

import kotlinx.serialization.Serializable

@Serializable
data class PipePayload(
    val data: String,
    val mimeType: String = MIME_TEXT_PLAIN,
    val sourceToolId: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    val byteSize: Int get() = data.toByteArray(Charsets.UTF_8).size

    companion object {
        const val MIME_TEXT_PLAIN = "text/plain"
        const val MIME_JSON = "application/json"
        const val MIME_URL = "text/uri-list"
        const val MIME_HOST = "text/x-host"
        const val MIME_MARKDOWN = "text/markdown"
        const val MIME_JWT = "application/jwt"
        const val MIME_CODE = "text/x-code"
    }
}

enum class DevModule(
    val number: Int,
    val title: String,
    val shortLabel: String
) {
    NETWORKING(1, "Networking & API Lab", "NET"),
    DATA_PARSING(2, "Data, Parsing & Code Engines", "DATA"),
    SECURITY_CRYPTO(3, "Security, Crypto & Auth Vault", "SEC"),
    SYSTEM_UTILITIES(4, "Android System, Git & UI", "SYS")
}

enum class DevToolId(
    val id: String,
    val module: DevModule,
    val title: String,
    val subtitle: String,
    val badge: String,
    val producesMimeType: String,
    val acceptedMimeTypes: Set<String>,
    val isImplemented: Boolean = true
) {
    REST_WS_CLIENT(
        id = "rest_ws_client",
        module = DevModule.NETWORKING,
        title = "REST & WebSocket",
        subtitle = "HTTP methods, headers, cURL & live WS",
        badge = "HTTP/WS",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_URL, PipePayload.MIME_JSON, PipePayload.MIME_TEXT_PLAIN)
    ),
    MOCK_HTTP_SERVER(
        id = "mock_http_server",
        module = DevModule.NETWORKING,
        title = "Local Mock Server",
        subtitle = "ServerSocket stub on localhost:8080",
        badge = "SERVER",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_JSON, PipePayload.MIME_TEXT_PLAIN)
    ),
    DNS_SSL_INSPECTOR(
        id = "dns_ssl_inspector",
        module = DevModule.NETWORKING,
        title = "DNS, RDAP & SSL",
        subtitle = "DoH records, WHOIS/RDAP & TLS cert chain",
        badge = "TLS/DNS",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_HOST, PipePayload.MIME_URL, PipePayload.MIME_TEXT_PLAIN)
    ),
    NETWORK_PORT_SCANNER(
        id = "network_port_scanner",
        module = DevModule.NETWORKING,
        title = "Subnet & Port Scan",
        subtitle = "LAN host discovery & async TCP port probe",
        badge = "TCP",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_HOST, PipePayload.MIME_URL, PipePayload.MIME_TEXT_PLAIN)
    ),
    URL_PARSER_BUILDER(
        id = "url_parser_builder",
        module = DevModule.NETWORKING,
        title = "URL Query Builder",
        subtitle = "Decompose scheme, host, path & query params",
        badge = "URI",
        producesMimeType = PipePayload.MIME_URL,
        acceptedMimeTypes = setOf(PipePayload.MIME_URL, PipePayload.MIME_TEXT_PLAIN)
    ),
    PING_LATENCY_MONITOR(
        id = "ping_latency_monitor",
        module = DevModule.NETWORKING,
        title = "Latency Monitor",
        subtitle = "Real-time TCP/HTTP RTT canvas telemetry",
        badge = "RTT",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_HOST, PipePayload.MIME_URL, PipePayload.MIME_TEXT_PLAIN)
    ),
    GRPC_GRAPHQL_LAB(
        id = "grpc_graphql_lab",
        module = DevModule.NETWORKING,
        title = "gRPC & GraphQL Lab",
        subtitle = "Schema-less Protobuf wire decoder & GraphQL client",
        badge = "GRPC/GQL",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_JSON, PipePayload.MIME_URL, PipePayload.MIME_TEXT_PLAIN)
    ),

    JSON_YAML_FORMATTER(
        id = "json_yaml_formatter",
        module = DevModule.DATA_PARSING,
        title = "JSON/YAML Formatter",
        subtitle = "Pretty-print, minify, sort keys & validate",
        badge = "JSON",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_JSON, PipePayload.MIME_TEXT_PLAIN)
    ),
    JSON_TO_CODE(
        id = "json_to_code",
        module = DevModule.DATA_PARSING,
        title = "JSON to Code",
        subtitle = "Generate Kotlin, TypeScript, Dart & Rust models",
        badge = "AST",
        producesMimeType = PipePayload.MIME_CODE,
        acceptedMimeTypes = setOf(PipePayload.MIME_JSON, PipePayload.MIME_TEXT_PLAIN)
    ),
    REGEX_TESTER(
        id = "regex_tester",
        module = DevModule.DATA_PARSING,
        title = "Regex Tester",
        subtitle = "Live capture groups, indices & cheatsheet",
        badge = "REGEX",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON, PipePayload.MIME_CODE)
    ),
    TEXT_DIFF_CHECKER(
        id = "text_diff_checker",
        module = DevModule.DATA_PARSING,
        title = "Code Diff Checker",
        subtitle = "Line-by-line diff with unified patch export",
        badge = "DIFF",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON, PipePayload.MIME_CODE)
    ),
    UNIVERSAL_ENCODER(
        id = "universal_encoder",
        module = DevModule.DATA_PARSING,
        title = "Encoder / Decoder",
        subtitle = "Base64, URL, HTML entities, Hex & Binary",
        badge = "B64/HEX",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON, PipePayload.MIME_URL)
    ),
    SQLITE_INSPECTOR(
        id = "sqlite_inspector",
        module = DevModule.DATA_PARSING,
        title = "SQLite Inspector",
        subtitle = "Open .db/.sqlite files, browse & SELECT query",
        badge = "SQL",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),

    JWT_DEBUGGER(
        id = "jwt_debugger",
        module = DevModule.SECURITY_CRYPTO,
        title = "JWT Debugger",
        subtitle = "Decode claims, check expiry & sign HS256/512",
        badge = "JWT",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_JWT, PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON)
    ),
    CRYPTO_HASH_LAB(
        id = "crypto_hash_lab",
        module = DevModule.SECURITY_CRYPTO,
        title = "Crypto & Hash Lab",
        subtitle = "MD5/SHA hashes, HMAC & AES-256-GCM cipher",
        badge = "AES/SHA",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON, PipePayload.MIME_CODE)
    ),
    SSH_RSA_KEYGEN(
        id = "ssh_rsa_keygen",
        module = DevModule.SECURITY_CRYPTO,
        title = "Keypair Generator",
        subtitle = "Local RSA 2048/4096 PEM & SSH keypair gen",
        badge = "RSA/PEM",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    TOTP_AUTHENTICATOR(
        id = "totp_authenticator",
        module = DevModule.SECURITY_CRYPTO,
        title = "Dev 2FA (TOTP)",
        subtitle = "Offline RFC-6238 tokens in Android Keystore",
        badge = "TOTP",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_URL)
    ),
    UUID_PASSWORD_GEN(
        id = "uuid_password_gen",
        module = DevModule.SECURITY_CRYPTO,
        title = "UUID / ULID / Pass",
        subtitle = "Bulk UUID v4, ULID & SecureRandom passwords",
        badge = "CSPRNG",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    SECRET_LEAK_SCANNER(
        id = "secret_leak_scanner",
        module = DevModule.SECURITY_CRYPTO,
        title = "Secret Leak Scan",
        subtitle = "Detect AWS, GitHub PAT, PEM & Bearer leaks",
        badge = "AUDIT",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_JSON, PipePayload.MIME_CODE)
    ),

    APK_MANIFEST_ANALYZER(
        id = "apk_manifest_analyzer",
        module = DevModule.SYSTEM_UTILITIES,
        title = "APK & App Analyzer",
        subtitle = "Inspect permissions, SDKs & signing SHA-256",
        badge = "APK",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    HARDWARE_PROFILER(
        id = "hardware_profiler",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Hardware & Sensors",
        subtitle = "CPU, RAM, TEE level & live sensor streams",
        badge = "SYS/TEE",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    CRON_PARSER(
        id = "cron_parser",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Cron Simulator",
        subtitle = "Human schedule & next 10 run timestamps",
        badge = "CRON",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    COLOR_WCAG_CHECKER(
        id = "color_wcag_checker",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Color & WCAG 2.1",
        subtitle = "HEX/RGB/HSL/CMYK & AA/AAA contrast ratio",
        badge = "WCAG",
        producesMimeType = PipePayload.MIME_JSON,
        acceptedMimeTypes = setOf(PipePayload.MIME_TEXT_PLAIN)
    ),
    MARKDOWN_PREVIEWER(
        id = "markdown_previewer",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Markdown Studio",
        subtitle = "Live preview renderer & table generator",
        badge = "MD",
        producesMimeType = PipePayload.MIME_MARKDOWN,
        acceptedMimeTypes = setOf(PipePayload.MIME_MARKDOWN, PipePayload.MIME_TEXT_PLAIN, PipePayload.MIME_CODE)
    ),
    GITHUB_GIST_SYNC(
        id = "github_gist_sync",
        module = DevModule.SYSTEM_UTILITIES,
        title = "GitHub Gist Sync",
        subtitle = "Backup snippets to private Gists (Keystore PAT)",
        badge = "GIST",
        producesMimeType = PipePayload.MIME_URL,
        acceptedMimeTypes = setOf(
            PipePayload.MIME_TEXT_PLAIN,
            PipePayload.MIME_JSON,
            PipePayload.MIME_CODE,
            PipePayload.MIME_MARKDOWN
        )
    ),
    LOCAL_AI_COPILOT(
        id = "local_ai_copilot",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Local AI Co-Pilot",
        subtitle = "Offline MediaPipe LLM (.bin/.task) on NPU/GPU",
        badge = "ON-DEVICE AI",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(
            PipePayload.MIME_TEXT_PLAIN,
            PipePayload.MIME_JSON,
            PipePayload.MIME_CODE,
            PipePayload.MIME_MARKDOWN,
            PipePayload.MIME_JWT
        )
    ),
    PLUGIN_HUB(
        id = "plugin_hub",
        module = DevModule.SYSTEM_UTILITIES,
        title = "Plugin Hub (Community)",
        subtitle = "Sandboxed JSON plugins, Base58 & Bech32",
        badge = "PLUGINS",
        producesMimeType = PipePayload.MIME_TEXT_PLAIN,
        acceptedMimeTypes = setOf(
            PipePayload.MIME_TEXT_PLAIN,
            PipePayload.MIME_JSON,
            PipePayload.MIME_CODE,
            PipePayload.MIME_MARKDOWN,
            PipePayload.MIME_URL
        )
    );

    companion object {
        fun fromId(id: String?): DevToolId? = entries.firstOrNull { it.id == id }
    }
}
