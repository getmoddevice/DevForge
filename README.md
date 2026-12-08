# DevForge

**Offline-First Android Engineering Workbench • 27 Local Developer Tools • Agentic MCP Host • Sandboxed Script DSL • gRPC/GraphQL Lab**

**Project:** DevForge (`v2.0.0`)  
**Brand & Lead Developer:** **GETMODDEVICE — Md Jubair**  
**Official Repository:** https://github.com/getmoddevice/DevForge  
**Contact:** `getmoddeviceofficial@gmail.com`

---

## Overview

DevForge turns an Android device into a self-contained, zero-telemetry developer workbench built with **Kotlin**, **Jetpack Compose (Material 3 AMOLED `#000000`)**, **Hilt**, **Room**, **AndroidKeyStore AES-256-GCM**, and **MediaPipe GenAI**. Every utility runs locally on-device—from HTTP/WebSocket, schema-less Protobuf wire decoding, GraphQL introspection, and AST code generation to an offline **Agentic MCP Tool-Calling Bridge**, a **Sandboxed Script Runner**, and hardware-backed cryptographic vaults.

For full system internals, trust boundaries, and ADRs, see [`ARCHITECTURE.md`](./ARCHITECTURE.md).

---

## Visual Preview

| Dashboard & Pipe Bus | Cross-Tool Pipeline & Macros | System Diagnostics (32 Checks) |
|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![ToolPipe](docs/screenshots/toolpipe.png) | ![Self-Test](docs/screenshots/selftest.png) |

> *Screenshot slots are tracked in `docs/screenshots/` for release captures.*

---

## 30-Second Quick Start

1. **Explore the Dashboard:** Inspect live header status indicators for your device's **Hardware Keystore** (`STRONGBOX` / `TEE VAULT` / `KEYSTORE`) and **System Diagnostics** (`32 CHECKS`).
2. **Try Cross-Tool Piping in One Tap:** Tap **`Sample Pipe`** inside the **UNIX PIPE BUS** card to execute the built-in **Sample Pipeline Preset** (`Raw JSON -> Pretty JSON -> Typed Kotlin @Serializable Model`).
3. **Run Agentic MCP Tools Offline:** Open **Local AI Co-Pilot (#25)** with **Agentic MCP Mode** enabled and tap any `@tool` preset chip (`jwt_decode`, `cron_next_run`, `dns_ssl_lookup`, `base58_hash`, `regex_match`, `uuid_ulid`)—or ask in natural language even without loading GGUF/MediaPipe weights.
4. **Execute Sandboxed DSL Scripts & Decode Wire Frames:** Run JSONPath and bitwise/hex transforms in **Plugin Hub (#26 -> Script Sandbox)** or inspect schema-less gRPC/Protobuf binary frames and GraphQL schemas in **gRPC & GraphQL Lab (#27)**.
5. **Verify Every Engine On-Device:** Tap **`32 CHECKS`** in the Dashboard header (or open **About & Legal -> System Diagnostics**) and tap **`RUN ALL ENGINE TESTS (32)`**.

---

## Concrete Multi-Tool Workflows

1. **GraphQL Introspection / Protobuf Wire Tree -> JSON/YAML -> Kotlin Models**
   - Decode binary gRPC/Protobuf wire hex (or run a GraphQL `__schema` query) in **gRPC & GraphQL Lab (#27)** -> tap **`Format JSON`** or **`To Code`** to pipe directly into **JSON/YAML Formatter (#7)** or **JSON to Code (#8)**.
2. **Shareable Deep-Link Automation (`devforge://pipe`)**
   - Open **Macros & QS Tile** -> record or compose a chain -> tap **Share** to generate a compressed `devforge://pipe?recipe=...` deep link or QR-ready JSON -> tapping the link launches `MainActivity` and imports the workflow automatically.
3. **PC-to-Phone LAN Transfer + Script Sandbox + Secret Audit**
   - Toggle **PC Web-Bridge (`:9090`)** -> enter the randomized 6-character session PIN in your desktop browser -> push a payload -> run a **Script Sandbox** pipeline (`jsonPath` + `xorHex` / redaction) and pipe into **Secret Leak Scan (#18)**.

---

## Complete Tool & Engine Inventory

### Module 1 — Networking & API Lab (`M1`)
| # | Tool | Capabilities |
|---|---|---|
| 1 | **REST & WebSocket** | `GET`/`POST`/`PUT`/`PATCH`/`DELETE`, dynamic headers, cURL import/export, 1-tap `Sample`, live WebSocket frame log |
| 2 | **Local Mock Server** | Embedded `ServerSocket` HTTP stub on `localhost:8080` with custom status, headers, body, and loopback probe |
| 3 | **DNS, RDAP & SSL** | DNS record lookup, RDAP metadata inspection, and live TLS certificate chain dump |
| 4 | **Subnet & Port Scan** | Asynchronous LAN host discovery and TCP port reachability scanner |
| 5 | **URL Query Builder** | Bidirectional decomposition of scheme, host, port, path, fragment, and percent-encoded parameters |
| 6 | **Latency Monitor** | Real-time TCP/HTTP RTT canvas telemetry with min, avg, max, jitter, and loss counters |
| 27 | **gRPC & GraphQL Lab** | Schema-less Protobuf & 5B gRPC frame wire decoder (varint, fixed32/64, nested trees) + GraphQL query/`__schema` client |

### Module 2 — Data, Parsing & Code Engines (`M2`)
| # | Tool | Capabilities |
|---|---|---|
| 7 | **JSON/YAML Formatter** | Validation, 2/4-space pretty print, minification, key sorting, JSON <-> YAML conversion, 1-tap `Sample` |
| 8 | **JSON to Code** | AST-driven model generation for Kotlin, TypeScript, Dart, and Rust |
| 9 | **Regex Tester** | Live pattern evaluation, named/indexed capture group extraction, presets, flags (`i`/`m`/`s`), 1-tap `Sample` |
| 10 | **Code Diff Checker** | Background `Dispatchers.Default` LCS diffing with line numbers and unified patch export, 1-tap `Sample` |
| 11 | **Encoder / Decoder** | UTF-8 Base64, URL encoding, HTML entities, Hex, and Binary transforms |
| 12 | **SQLite Inspector** | SAF `.db`/`.sqlite` table browser with read-only `SELECT` query execution |

### Module 3 — Security, Crypto & Auth Vault (`M3`)
| # | Tool | Capabilities |
|---|---|---|
| 13 | **JWT Debugger** | Header/claims decoding, expiration status, HS256/HS512 signing, constant-time verification, 1-tap `Sample` |
| 14 | **Crypto & Hash Lab** | MD5, SHA-1/256/512, HMAC signatures, and local AES-256-GCM encryption/decryption |
| 15 | **Keypair Generator** | 2048/4096-bit RSA keypair and X.509/PKCS#8 PEM generation |
| 16 | **Dev 2FA (TOTP)** | RFC-6238 6-digit tokens encrypted in `AndroidKeyStore` and gated by `BiometricPrompt` |
| 17 | **UUID / ULID / Pass** | Bulk UUID v4, Crockford Base32 ULIDs, and `SecureRandom` passwords |
| 18 | **Secret Leak Scan** | Offline regex audit for AWS Access Keys, GitHub PATs, PEM private keys, and Bearer tokens |

### Module 4 — Android System, Git, UI, AI & Ecosystem (`M4`)
| # | Tool | Capabilities |
|---|---|---|
| 19 | **APK & App Analyzer** | Installed package audit (`PackageManager` permissions, SDK targets, signing SHA-256 digest) |
| 20 | **Hardware & Sensors** | CPU cores, RAM telemetry, live sensor feeds, and Keystore security level (`STRONGBOX` / `TEE_HARDWARE`) |
| 21 | **Cron Simulator** | 5-field Cron parser, English summary, next 10 run timestamps offloaded to `Dispatchers.Default`, 1-tap `Sample` |
| 22 | **Color & WCAG 2.1** | HEX/RGB/HSL/CMYK conversions and WCAG AA/AAA contrast ratios |
| 23 | **Markdown Studio** | Live Markdown previewer with fenced code blocks and table formatting |
| 24 | **GitHub Gist Sync** | Optional user-triggered Gist backup with Keystore-encrypted PAT storage |
| 25 | **Local AI Co-Pilot** | Offline `.task` / `.bin` / `.litertlm` MediaPipe LLM inference + **Agentic MCP Mode** (`@tool` schemas & offline fallback router) |
| 26 | **Plugin Hub (Community)** | Declarative JSON micro-plugins (Base58, BIP-173 Bech32, Regex chains) + **Sandboxed Script Runner** (`|>` pipelines, bitwise/hex, JSONPath) |

### Core Engines
- **`ToolPipeEngine`**: Reactive MIME payload bus + 16-entry ring buffer + macro chain recorder + Sample Pipeline preset.
- **`McpToolBridge`**: Offline Model Context Protocol host parsing `@tool` JSON invocations across 6 native engines with deterministic offline prompt routing.
- **`SandboxedScriptEngine`**: Deterministic, step- and memory-bounded DSL interpreter isolated from Android OS filesystem/network APIs.
- **`ProtobufWireDecoder`**: Schema-less recursive binary wire parser and gRPC 5-byte length-prefixed frame detector.
- **`MacroEngine` & `PipeRecipeCodec`**: Multi-step workflow executor + GZIP-bounded Base64Url codec for `devforge://pipe?recipe=...`.
- **`LocalWebBridgeServer`**: PIN-gated local Wi-Fi companion server (`0.0.0.0:9090`).
- **`KeystoreCryptoManager` & `BiometricVaultManager`**: AES-256-GCM StrongBox/TEE encryption and `BIOMETRIC_STRONG` vault gating.
- **`DevForgeSelfTestRunner`**: 32 automated non-destructive checks covering all 27 tools and core infrastructure.

---

## Local AI Co-Pilot Model Setup

1. Download any compatible MediaPipe Tasks GenAI weight file (e.g., Gemma `.task`, `.bin`, or `.litertlm`) to your Android device—or enable **Agentic MCP Mode** to run built-in local tool calls immediately with zero model download.
2. Open **Local AI Co-Pilot (#25)** and import the model via Android's Storage Access Framework (`Open File`).
3. Models are copied into app-private storage (`filesDir/local_models/`), run strictly offline on GPU or CPU fallback, and release native memory cleanly when cleared or exited.

---

## Build, Verification & CI/CD

### Prerequisites
- JDK 17, Android SDK 36 (`minSdk = 24`, `targetSdk = 36`)

### Local Commands
```bash
# Run Robolectric & unit test suite (32-check diagnostics + v2.0 MCP/Script/Protobuf + plugin/recipe tests)
gradle :app:testDebugUnitTest

# Run Android Lint verification
gradle :app:lintDebug

# Assemble debug APK
gradle :app:assembleDebug
```

### GitHub Actions Release Signing
`.github/workflows/build_apk.yml` verifies and builds `DevForge-debug.apk` on pushes to `main`. Configuring these repository secrets enables signed `DevForge-release.apk` artifacts:

| Secret Name | Purpose |
|---|---|
| `SIGNING_KEY_BASE64` | Base64-encoded `.jks` release keystore |
| `KEYSTORE_PASSWORD` | Release keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

---

## Legal, Privacy & Mandatory Attribution

- **Developer & Brand Owner:** **GETMODDEVICE — Md Jubair**
- **Official Repository:** https://github.com/getmoddevice/DevForge
- **Contact:** `getmoddeviceofficial@gmail.com`

> **Attribution Requirement:** Per [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) and [`LICENSE`](./LICENSE), any fork, redistribution, or modified build of DevForge **must retain prominent credit to GETMODDEVICE — Md Jubair** and link back to `https://github.com/getmoddevice/DevForge`. The **GETMODDEVICE** name and official release identity may not be used to endorse modified builds without written permission.

- [`ARCHITECTURE.md`](./ARCHITECTURE.md) — System design, threat model, and ADRs
- [`PRIVACY_POLICY.md`](./PRIVACY_POLICY.md) — Zero-telemetry & on-device data guarantees
- [`LEGAL_NOTICE.md`](./LEGAL_NOTICE.md) — Attribution, brand protection, and EULA
- [`CONTRIBUTING.md`](./CONTRIBUTING.md) — Engineering guidelines
- [`LICENSE`](./LICENSE) — MIT License with GETMODDEVICE brand reservation