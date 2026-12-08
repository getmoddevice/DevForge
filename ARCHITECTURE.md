# DevForge System Architecture

**Project:** DevForge (`v1.1.0`, `versionCode = 2`)  
**Maintainer:** GETMODDEVICE — Md Jubair (`getmoddeviceofficial@gmail.com`)  
**Official Repository:** https://github.com/getmoddevice/DevForge

DevForge is architected as an **offline-first modular monolith** on Android. Every cryptographic primitive, parser, network probe, embedded server, and on-device LLM runtime executes inside the application sandbox without third-party telemetry, cloud relays, or background tracking services.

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
    │   ├── tools/ai/                  # Local AI Co-Pilot (Tool #25, MediaPipe GenAI)
    │   ├── tools/plugins/             # Community Plugin Hub (Tool #26)
    │   ├── diagnostics/               # SelfTestScreen & SelfTestViewModel (29 checks)
    │   ├── about/                     # AboutBrandScreen (Attribution, Privacy, Terms, Security)
    │   ├── components/                # DevForgeToolScaffold, DevCodeEditor, PipeTargetSheet
    │   └── theme/                     # Material 3 AMOLED palette, JetBrains Mono & tnum styles
    ├── core/                          # Pure engines, buses & hardware wrappers
    │   ├── pipe/                      # ToolPipeEngine, PipePayload, DevToolId, PipeRecipeCodec
    │   ├── macro/                     # MacroEngine & MacroWorkflow models
    │   ├── plugins/                   # CommunityPluginEngine (Base58/Bech32/Regex sandbox)
    │   ├── bridge/                    # LocalWebBridgeServer (:9090 HTTP LAN companion)
    │   ├── security/                  # KeystoreCryptoManager & BiometricVaultManager
    │   └── diagnostics/               # DevForgeSelfTestRunner (29 live self-checks)
    ├── data/
    │   ├── local/                     # DevForgeDatabase (Room v3), DAO & Entities
    │   └── repository/                # DevForgeRepository (SSOT + Keystore-encrypted prefs)
    └── service/
        └── DevForgeTileService.kt     # Android Quick Settings Tile integration
```

### Dependency & State Rules
- **UI -> ViewModel -> Core/Repository:** Composables collect immutable `StateFlow` instances via `collectAsStateWithLifecycle()`. Screens never directly touch `DevForgeDao`, `KeystoreCryptoManager`, or raw `ServerSocket`s.
- **No Upstream Dependencies from `core/` to `ui/`:** Core engines expose Kotlin `Flow`/`StateFlow` contracts injected as `@Singleton`s via Hilt.

---

## 2. Inter-Tool Dataflow: `ToolPipeEngine`, `MacroEngine` & `PipeRecipeCodec`

### `ToolPipeEngine` (Unix-Style MIME Payload Bus)
All 26 tools interoperate over a reactive in-memory bus using typed `PipePayload(data, mimeType, sourceToolId, timestamp)`:
- Supported MIME types: `text/plain`, `application/json`, `text/uri-list`, `text/x-host`, `text/markdown`, `application/jwt`, `text/x-code`.
- `stageOutput()` updates `_activePayload` (`StateFlow<PipePayload?>`) and maintains a 16-entry `_pipeHistory` ring buffer.
- `dispatchPipe(targetTool, payload)` pushes an entry into `ConcurrentHashMap<String, PipePayload>` keyed by `DevToolId.id`; target tools pop their staged input in `ViewModel.init` via `consumeStagedPayload()`.
- `compatibleTargets()` ranks destination tools with matching `acceptedMimeTypes` first.
- `stageSamplePipelinePreset()` + `samplePipelineWorkflow()` provide a one-tap first-run demonstration chaining Raw JSON -> Pretty JSON -> Typed Kotlin `@Serializable` model.

### `MacroEngine` (Batch Pipeline Executor)
`MacroEngine.executeMacro(macro, initialInput)` runs synchronously in order on `Dispatchers.Default`, transforming `PipePayload` step-by-step across supported tool IDs (`JSON_YAML_FORMATTER`, `JSON_TO_CODE`, `UNIVERSAL_ENCODER`, `CRYPTO_HASH_LAB`, `JWT_DEBUGGER`, `URL_PARSER_BUILDER`, `SECRET_LEAK_SCANNER`, `UUID_PASSWORD_GEN`, `MARKDOWN_PREVIEWER`) and staging the final result back onto `ToolPipeEngine`.

### `PipeRecipeCodec` (`devforge://` Deep Links)
- Encodes `PipeRecipe(v, name, description, steps)` using compact JSON -> `GZIPOutputStream` -> `Base64.URL_SAFE | NO_WRAP | NO_PADDING` into `devforge://pipe?recipe=<token>`.
- `MainActivity` registers an `ACTION_VIEW` intent filter (`android:scheme="devforge"`, `android:host="pipe"`), forwarding links via `MutableStateFlow` to `DevForgeNavHost` -> `DashboardViewModel.importPipeRecipe()`.

---

## 3. Sandboxed Community Plugin Architecture (`CommunityPluginEngine`)

To preserve Google Play integrity and prevent Dynamic Code Loading (DCL), Tool #26 (**Plugin Hub**) executes purely declarative JSON manifests (`PluginManifest`) rather than `.dex`, `.jar`, or native shared objects:
- **Supported Step Primitives (`PluginStepType`):** `REGEX_REPLACE`, `REGEX_EXTRACT`, `BASE58_ENCODE`, `BASE58_DECODE`, `BECH32_ENCODE`, `BECH32_DECODE` (BIP-173 checksum), `BASE64_ENCODE`, `BASE64_DECODE`, `JSON_PRETTY`, `JSON_MINIFY`, `TEMPLATE_FORMAT`, `SPLIT_LINES_UNIQUE`.
- **Execution Bounds:** Enforces `MAX_INPUT_CHARS = 262,144`, `MAX_MANIFEST_CHARS = 524,288`, `MAX_REGEX_CHARS = 2,048`, and `MAX_STEPS = 24`.
- **Storage & Sync:** Imported manifests persist to `filesDir/community_plugins.json`. Remote sync is strictly opt-in and user-triggered.

---

## 4. Threat Model & Trust Boundaries

| Trust Boundary | Control / Mechanism | Enforcement Details |
|---|---|---|
| **At-Rest Secrets** | `KeystoreCryptoManager` | 256-bit `AES/GCM/NoPadding` master key in `AndroidKeyStore`. Attempts `setIsStrongBoxBacked(true)` on API 28+, falls back gracefully to TEE hardware or software keystore. 128-bit GCM auth tag + randomized IV per encryption (`[1B ivLen \| iv \| ciphertext+tag]`). |
| **Vault Access Gate** | `BiometricVaultManager` | Gates TOTP 2FA and SSH/RSA Keypair screens using `BiometricPrompt` with hardware-bound `BIOMETRIC_STRONG` `CryptoObject` (`setUserAuthenticationRequired(true)`), falling back to device credential when hardware strong biometrics are absent. |
| **Backup Leakage** | `AndroidManifest.xml` | `android:allowBackup="false"` prevents ADB/cloud extraction of Room database (`devforge.db`) or encrypted `SharedPreferences`. |
| **LAN Companion Bridge** | `LocalWebBridgeServer` | Binds `0.0.0.0:9090` only when explicitly toggled ON. Requires a per-session randomized 6-character alphanumeric `SecureRandom` PIN (`X-DevForge-Pin` header or `?pin=` query) by default (`requirePin = true`). Reads only public snippets (`isEncrypted == false`) and never exposes TOTP secrets, private keys, or GitHub PATs. HTTP request headers bounded to 32 KB; socket read timeout 5,000 ms; request body capped by `MAX_BODY_BYTES`. |
| **Deep-Link Recipe DoS** | `PipeRecipeCodec` | Rejects tokens `> 32,768` chars; GZIP decompression streams into a bounded buffer throwing `IOException` above `65,536` bytes (zip-bomb protection); enforces `1..16` valid `DevToolId` steps. |
| **SQLite Inspection** | `SqliteInspectorViewModel` | Opens imported `.db`/`.sqlite` copies strictly read-only and restricts queries to read-only `SELECT`/`PRAGMA`/`EXPLAIN` inspection. |
| **Permissions** | Least-Privilege Manifest | Declares only `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, and `USE_BIOMETRIC`. File, SQLite, plugin manifest, and LLM imports use Android Storage Access Framework (SAF) with zero broad storage permissions. |

---

## 5. Concurrency & Memory Discipline

- **Main Thread Protection:** UI renders on `Dispatchers.Main.immediate`. Heavy CPU routines—LCS line diffing (`TextDiffViewModel`), 525,600-minute Cron lookahead (`CronParserViewModel`), Keystore probes (`DashboardViewModel`), macro chains (`MacroEngine`), and all 29 diagnostic checks (`DevForgeSelfTestRunner`)—execute on `Dispatchers.Default` with stale-job cancellation on rapid user edits.
- **I/O Isolation:** `LocalWebBridgeServer` uses `CoroutineScope(SupervisorJob() + Dispatchers.IO)` with suspending `handleClient(Socket)` coroutines (no `runBlocking` starvation). OkHttp REST/WS/DoH/Gist calls, Socket port scans, and Room queries execute on `Dispatchers.IO`.
- **Native LLM Memory Lifecycle (`LocalAiCopilotViewModel`):**
  - Model weights (`.task`, `.bin`, `.litertlm`) copy cleanly via 256 KB buffered streams into `filesDir/local_models/`, pruning stale previous models.
  - `LlmInference.Backend.GPU` automatically falls back to `CPU` if delegate initialization fails on unsupported GPUs.
  - `releaseEngineInternal()` cancels in-flight async responses, closes `LlmInferenceSession`, and closes `LlmInference` native C++ handles deterministically in `onCleared()`, `removeLocalModel()`, and backend switches.

---

## 6. Verification Strategy

1. **In-App Live Diagnostics (`DevForgeSelfTestRunner`):** Streams 29 real, non-destructive functional checks across all 26 tools, `PipeRecipeCodec`, `ToolPipeEngine`, and `KeystoreCryptoManager`/`BiometricVaultManager` via `Flow<DiagnosticProgressUpdate>` on `Dispatchers.Default`.
2. **JVM / Robolectric Suite (`:app:testDebugUnitTest`):**
   - `DevForgeSelfTestRunnerTest`: Executes all 29 checks end-to-end under Robolectric `@Config(sdk = [34])`.
   - `CommunityPluginAndRecipeTest`: Validates Base58, BIP-173 Bech32, declarative plugin pipelines, GZIP-bounded `devforge://pipe` deep links, and malformed/oversized payload rejection.
3. **Static Analysis & Build (`:app:lintDebug`, `:app:assembleDebug`):** Enforces Compose, manifest, and Android Lint compliance locally and in `.github/workflows/build_apk.yml`.

---

## 7. Architecture Decision Records (ADRs)

| ADR | Decision | Rationale |
|---|---|---|
| **ADR-01** | Modular Monolith (`core/` + feature `ui/` packages) instead of 26 Gradle modules | Keeps compile times fast and enables atomic refactoring over `ToolPipeEngine` while maintaining strict package boundaries via Hilt. |
| **ADR-02** | In-memory `ToolPipeEngine` MIME bus + `Room` v3 only for durable collections | Prevents disk bloat from transient debug payloads while persisting HTTP collections, TOTP vault, snippets, and macros safely. |
| **ADR-03** | Declarative JSON Micro-Plugins (`CommunityPluginEngine`) over `.dex`/scripting engines | Complies strictly with Google Play Dynamic Code Loading policy while supporting expressive Regex, Base58/Bech32, and template workflows. |
| **ADR-04** | MediaPipe Tasks GenAI (`.task`/`.bin`) over bundled weights or cloud LLM APIs | Keeps APK footprint lightweight and upholds DevForge's 100% offline, zero-telemetry guarantee. |
| **ADR-05** | GZIP + Base64Url `PipeRecipeCodec` with 64 KB decompression cap | Keeps `devforge://pipe?recipe=...` links compact enough for QR codes and chat sharing while neutralizing compressed payload bombs. |
