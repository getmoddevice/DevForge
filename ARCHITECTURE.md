# DevForge System Architecture

**Project:** DevForge (`v2.0.0`, `versionCode = 3`)  
**Maintainer:** GETMODDEVICE — Md Jubair (`getmoddeviceofficial@gmail.com`)  
**Official Repository:** https://github.com/getmoddevice/DevForge

DevForge is architected as an **offline-first modular monolith** on Android. Every cryptographic primitive, binary wire parser, sandboxed script evaluator, MCP tool bridge, network probe, embedded server, and on-device LLM runtime executes inside the application sandbox without third-party telemetry, cloud relays, or background tracking services.

---

## 1. Layered Package Boundaries

```text
app/src/main/java/
├── com/example/
│   ├── DevForgeApplication.kt         # Hilt @HiltAndroidApp entry point
│   └── MainActivity.kt                # Single-activity host, edge-to-edge, devforge://pipe handler
└── com/devforge/app/
    ├── ui/                            # Unidirectional Compose UI + Hilt ViewModels
    │   ├── navigation/                # Type-safe @Serializable routes & Navigation Compose host
    │   ├── dashboard/                 # Bento workspace, QuickPipeBar, Web-Bridge strip, Macros
    │   ├── module1/                   # Networking & API tools (Tools #1–#6)
    │   ├── module2/                   # Data, Parsing & Code engines (Tools #7–#12)
    │   ├── module3/                   # Security, Crypto & Auth Vault (Tools #13–#18)
    │   ├── module4/                   # System, Git, UI & Utilities (Tools #19–#24)
    │   ├── tools/net/                 # gRPC & GraphQL Lab (Tool #27)
    │   ├── tools/ai/                  # Local AI Co-Pilot + Agentic MCP UI (Tool #25)
    │   ├── tools/plugins/             # Community Plugin Hub + Script Sandbox (Tool #26)
    │   ├── diagnostics/               # SelfTestScreen & SelfTestViewModel (32 checks)
    │   ├── about/                     # AboutBrandScreen (Attribution, Privacy, Terms, Security)
    │   ├── components/                # DevForgeToolScaffold, DevCodeEditor, PipeTargetSheet
    │   └── theme/                     # Material 3 AMOLED palette, JetBrains Mono & tnum styles
    ├── core/                          # Pure engines, buses & hardware wrappers
    │   ├── ai/                        # McpToolBridge (Offline Agentic MCP Host + @tool router)
    │   ├── net/                       # ProtobufWireDecoder (Schema-less Protobuf & gRPC 5B frame AST)
    │   ├── pipe/                      # ToolPipeEngine, PipePayload, DevToolId, PipeRecipeCodec
    │   ├── macro/                     # MacroEngine & MacroWorkflow models
    │   ├── plugins/                   # CommunityPluginEngine & SandboxedScriptEngine (DSL/JSONPath)
    │   ├── bridge/                    # LocalWebBridgeServer (:9090 HTTP LAN companion)
    │   ├── security/                  # KeystoreCryptoManager & BiometricVaultManager
    │   └── diagnostics/               # DevForgeSelfTestRunner (32 live self-checks)
    ├── data/
    │   ├── local/                     # DevForgeDatabase (Room v3), DAO & Entities
    │   └── repository/                # DevForgeRepository (SSOT + Keystore-encrypted prefs)
    └── service/
        └── DevForgeTileService.kt     # Android Quick Settings Tile integration
```

### Dependency & State Rules
- **UI -> ViewModel -> Core/Repository:** Composables collect immutable `StateFlow` instances via `collectAsStateWithLifecycle()`. Screens never directly touch `DevForgeDao`, `KeystoreCryptoManager`, or raw `ServerSocket`s.
- **No Upstream Dependencies from `core/` to `ui/`:** Core engines expose Kotlin `Flow`/`StateFlow` contracts or pure `Result<T>` transforms injected as `@Singleton`s via Hilt.

---

## 2. Inter-Tool Dataflow: `ToolPipeEngine`, `MacroEngine` & `PipeRecipeCodec`

### `ToolPipeEngine` (Unix-Style MIME Payload Bus)
All 27 tools interoperate over a reactive in-memory bus using typed `PipePayload(data, mimeType, sourceToolId, timestamp)`:
- Supported MIME types: `text/plain`, `application/json`, `text/uri-list`, `text/x-host`, `text/markdown`, `application/jwt`, `text/x-code`.
- `stageOutput()` updates `_activePayload` (`StateFlow<PipePayload?>`) and maintains a 16-entry `_pipeHistory` ring buffer.
- `dispatchPipe(targetTool, payload)` pushes an entry into `ConcurrentHashMap<String, PipePayload>` keyed by `DevToolId.id`; target tools pop their staged input in `ViewModel.init` via `consumeStagedPayload()`.
- `compatibleTargets()` ranks destination tools with matching `acceptedMimeTypes` first.
- `stageSamplePipelinePreset()` + `samplePipelineWorkflow()` provide a one-tap first-run demonstration chaining Raw JSON -> Pretty JSON -> Typed Kotlin `@Serializable` model.

### `MacroEngine` & `PipeRecipeCodec` (`devforge://` Deep Links)
- `MacroEngine.executeMacro(macro, initialInput)` runs synchronously in order on `Dispatchers.Default`, transforming `PipePayload` step-by-step and staging the final result onto `ToolPipeEngine`.
- `PipeRecipeCodec` encodes `PipeRecipe(v, name, description, steps)` using compact JSON -> `GZIPOutputStream` -> `Base64.URL_SAFE | NO_WRAP | NO_PADDING` into `devforge://pipe?recipe=<token>`.

---

## 3. v2.0 Engines: Agentic MCP, Script Sandbox & Protobuf/GraphQL Lab

### Offline Agentic MCP Host (`McpToolBridge`)
- Augments **Local AI Co-Pilot (#25)** with structured `@tool {"tool":"...","args":{...}}` orchestration across 6 deterministic native capabilities: `dns_ssl_lookup`, `jwt_decode`, `cron_next_run`, `base58_hash`, `regex_match`, and `uuid_ulid`.
- When a local MediaPipe `.task`/`.bin`/`.litertlm` model is active, `buildMcpSystemPrompt()` injects tool schemas and `processLlmResponseWithMcp()` intercepts emitted `@tool` calls and attaches verified JSON telemetry.
- When **Agentic MCP Mode** is enabled with no model weight loaded, `routeOfflinePrompt()` deterministically routes explicit `@tool` invocations or natural-language queries locally without network access.

### Sandboxed Script Runner & Community Plugins (`SandboxedScriptEngine` + `CommunityPluginEngine`)
- Preserves strict Google Play compliance with zero Dynamic Code Loading (no `.dex`, `.jar`, JNI bytecode, reflection, `ProcessBuilder`, `File`, or `Socket` access).
- **`SandboxedScriptEngine`** evaluates pure value pipelines (`|>`), `let`/`const` bindings, fluent string/array/JSON/crypto methods, bitwise arithmetic (`& | ^ << >> >>> ~`), `xorHex()`, `crc32Hex()`, and `jsonPath()` queries under strict safety quotas (`MAX_SCRIPT_CHARS = 16,384`, `MAX_INPUT_CHARS = 262,144`, `MAX_OUTPUT_CHARS = 524,288`, `MAX_EXECUTION_STEPS = 2,000`, `MAX_AST_DEPTH = 32`).
- **`CommunityPluginEngine`** supports declarative JSON manifests (`PluginStepType` including `SCRIPT_EVAL`, `BASE58_*`, `BECH32_*`, `REGEX_*`, `TEMPLATE_FORMAT`) wired directly into `ToolPipeEngine`.

### gRPC Wire Decoder & GraphQL Lab (`ProtobufWireDecoder` + `GrpcGraphqlScreen`)
- **Schema-less Protobuf & gRPC Frame Inspector:** Automatically detects and strips 5-byte gRPC length-prefixed framing headers (`compressedFlag + 4B big-endian length`) and recursively decodes Wire Types `0` (varint + ZigZag `sint`), `1` (`fixed64`/double), `2` (`length-delimited` UTF-8 & nested sub-messages up to `MAX_DEPTH = 16`), and `5` (`fixed32`/float) into an inspectable JSON AST.
- **GraphQL Client:** Executes queries, mutations, and full `__schema` introspection over the hardened `OkHttpClient`, piping JSON responses straight into **JSON/YAML Formatter (#7)** or **JSON to Code (#8)**.

---

## 4. Threat Model & Trust Boundaries

| Trust Boundary | Control / Mechanism | Enforcement Details |
|---|---|---|
| **At-Rest Secrets** | `KeystoreCryptoManager` | 256-bit `AES/GCM/NoPadding` master key in `AndroidKeyStore`. Attempts `setIsStrongBoxBacked(true)` on API 28+, falls back gracefully to TEE hardware or software keystore. 128-bit GCM auth tag + randomized IV per encryption (`[1B ivLen \| iv \| ciphertext+tag]`). |
| **Vault Access Gate** | `BiometricVaultManager` | Gates TOTP 2FA and SSH/RSA Keypair screens using `BiometricPrompt` with hardware-bound `BIOMETRIC_STRONG` `CryptoObject` (`setUserAuthenticationRequired(true)`), falling back to device credential when hardware strong biometrics are absent. |
| **Backup Leakage** | `AndroidManifest.xml` | `android:allowBackup="false"` prevents ADB/cloud extraction of Room database (`devforge.db`) or encrypted `SharedPreferences`. |
| **LAN Companion Bridge** | `LocalWebBridgeServer` | Binds `0.0.0.0:9090` only when explicitly toggled ON. Requires a per-session randomized 6-character alphanumeric `SecureRandom` PIN (`X-DevForge-Pin` header or `?pin=` query) by default (`requirePin = true`). Reads only public snippets (`isEncrypted == false`) and never exposes TOTP secrets, private keys, or GitHub PATs. |
| **Script & Plugin Sandbox** | `SandboxedScriptEngine` / `CommunityPluginEngine` | Rejects forbidden JVM/OS symbols (`SecurityException`), bounds AST recursion (`32`), execution steps (`2,000`), and string memory (`256 KB` input / `512 KB` output). |
| **Deep-Link Recipe DoS** | `PipeRecipeCodec` | Rejects tokens `> 32,768` chars; GZIP decompression streams into a bounded buffer throwing `IOException` above `65,536` bytes; enforces `1..16` valid `DevToolId` steps. |
| **Permissions** | Least-Privilege Manifest | Declares only `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, and `USE_BIOMETRIC`. File, SQLite, plugin manifest, and LLM imports use Android Storage Access Framework (SAF). |

---

## 5. Concurrency & Memory Discipline

- **Main Thread Protection:** UI renders on `Dispatchers.Main.immediate`. Heavy CPU routines—LCS line diffing, 525,600-minute Cron lookahead, Protobuf recursive decoding, Script Sandbox evaluation, MCP invocations, macro chains, and all 32 diagnostic checks (`DevForgeSelfTestRunner`)—execute on `Dispatchers.Default` with stale-job cancellation.
- **I/O Isolation:** `LocalWebBridgeServer` uses `CoroutineScope(SupervisorJob() + Dispatchers.IO)`. OkHttp REST/WS/DoH/GraphQL/Gist calls and Room queries execute on `Dispatchers.IO`.
- **Native LLM Memory Lifecycle (`LocalAiCopilotViewModel`):**
  - Model weights copy via 256 KB buffered streams into `filesDir/local_models/`, pruning stale previous models.
  - `LlmInference.Backend.GPU` automatically falls back to `CPU` if delegate initialization fails on unsupported GPUs.
  - `releaseEngineInternal()` cancels in-flight async responses, closes `LlmInferenceSession`, and closes `LlmInference` handles cleanly in `onCleared()`, `removeLocalModel()`, and backend switches.

---

## 6. Verification Strategy

1. **In-App Live Diagnostics (`DevForgeSelfTestRunner`):** Streams 32 real, non-destructive functional checks across all 27 tools, `McpToolBridge`, `SandboxedScriptEngine`, `PipeRecipeCodec`, `ToolPipeEngine`, and `KeystoreCryptoManager`/`BiometricVaultManager` via `Flow<DiagnosticProgressUpdate>` on `Dispatchers.Default`.
2. **JVM / Robolectric Suite (`:app:testDebugUnitTest`):**
   - `DevForgeSelfTestRunnerTest`: Executes all 32 checks end-to-end under Robolectric `@Config(sdk = [34])`.
   - `V2EnginesUnitTest`: Validates `McpToolBridge` (`@tool` parse/invoke & offline fallback routing), `SandboxedScriptEngine` (JSONPath, bitwise XOR, forbidden API `SecurityException`), and `ProtobufWireDecoder` (varint, nested sub-messages, 5-byte gRPC frame stripping, truncated input rejection).
   - `CommunityPluginAndRecipeTest`: Validates Base58, BIP-173 Bech32, declarative plugin pipelines, GZIP-bounded `devforge://pipe` deep links, and malformed/oversized payload rejection.
3. **Static Analysis & Build (`:app:lintDebug`, `:app:assembleDebug`):** Enforces Compose, manifest, and Android Lint compliance locally and in `.github/workflows/build_apk.yml`.

---

## 7. Architecture Decision Records (ADRs)

| ADR | Decision | Rationale |
|---|---|---|
| **ADR-01** | Modular Monolith (`core/` + feature `ui/` packages) instead of 27 Gradle modules | Keeps compile times fast and enables atomic refactoring over `ToolPipeEngine` while maintaining strict package boundaries via Hilt. |
| **ADR-02** | In-memory `ToolPipeEngine` MIME bus + `Room` v3 only for durable collections | Prevents disk bloat from transient debug payloads while persisting HTTP collections, TOTP vault, snippets, and macros safely. |
| **ADR-03** | Pure-Kotlin Sandboxed DSL + Declarative JSON Plugins over `.dex`/V8 native blobs | Eliminates Google Play Dynamic Code Loading policy risk and native `.so` bloat while supporting JSONPath, bitwise math, and regex transforms. |
| **ADR-04** | Offline `McpToolBridge` with `@tool` schema + deterministic fallback router | Gives developers verifiable, structured agentic workflows even without multi-GB on-device GGUF weights loaded. |
| **ADR-05** | Schema-less `ProtobufWireDecoder` + GraphQL lab wired to `ToolPipeEngine` | Enables immediate inspection of binary gRPC/Protobuf traffic without `.proto` compilation pipelines. |
